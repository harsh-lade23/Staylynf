package com.nuvi.staylynf.core.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class AuthUser(
    val uid: String,
    val phoneNumber: String?,
    val email: String?,
    val displayName: String?,
)

/**
 * Production Firebase Auth + AndroidX Credential Manager wrapper.
 * Implements [AuthTokenProvider] so :core:network attaches real Firebase RS256 JWTs
 * verified by the Cloudflare Worker JWKS middleware.
 */
class StayLynfAuthManager(
    private val appContext: Context,
) : AuthTokenProvider {

    private val isConfigured: Boolean
        get() = runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)

    private val firebaseAuth: FirebaseAuth?
        get() = if (isConfigured) FirebaseAuth.getInstance() else null

    private val _currentUser = MutableStateFlow<AuthUser?>(firebaseAuth?.currentUser?.toAuthUser())
    val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    private var lastResendToken: PhoneAuthProvider.ForceResendingToken? = null

    init {
        firebaseAuth?.addAuthStateListener { auth ->
            _currentUser.value = auth.currentUser?.toAuthUser()
        }
    }

    val isSignedIn: Boolean
        get() = _currentUser.value != null

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        val user = firebaseAuth?.currentUser ?: return null
        return runCatching {
            user.getIdToken(forceRefresh).await().token
        }.getOrNull()
    }

    /**
     * Initiates Firebase Phone Auth OTP verification for an E.164 phone number (e.g. "+919876543210").
     */
    fun sendPhoneOtp(
        activity: Activity,
        phoneNumberE164: String,
        isResend: Boolean = false,
        onCodeSent: (verificationId: String) -> Unit,
        onAutoVerified: (onResult: (Result<AuthUser>) -> Unit) -> Unit,
        onError: (friendlyMessage: String) -> Unit,
    ) {
        val auth = firebaseAuth
        if (auth == null) {
            onError("Firebase is not configured. Add google-services.json to enable login.")
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                pendingAutoCredential = credential
                onAutoVerified { }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                onError(mapFirebaseError(e))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken,
            ) {
                lastResendToken = token
                onCodeSent(verificationId)
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumberE164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        val tokenToUse = if (isResend) lastResendToken else null
        if (tokenToUse != null) {
            optionsBuilder.setForceResendingToken(tokenToUse)
        }

        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    private var pendingAutoCredential: PhoneAuthCredential? = null

    suspend fun completeAutoVerification(): Result<AuthUser> {
        val credential = pendingAutoCredential
            ?: return Result.failure(IllegalStateException("No pending auto-verification credential."))
        pendingAutoCredential = null
        return signInWithPhoneCredential(credential)
    }

    suspend fun verifyPhoneOtp(
        verificationId: String,
        smsCode: String,
    ): Result<AuthUser> {
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
        return signInWithPhoneCredential(credential)
    }

    suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): Result<AuthUser> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException("Firebase is not configured."))
        return try {
            val result = auth.signInWithCredential(credential).await()
            val user = result.user?.toAuthUser()
                ?: return Result.failure(IllegalStateException("Sign-in succeeded but user is null."))
            _currentUser.value = user
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirebaseError(e), e))
        }
    }

    /**
     * Native Google Sign-In via AndroidX Credential Manager (replaces deprecated GoogleSignInClient).
     */
    suspend fun signInWithGoogle(
        activity: Activity,
        webClientId: String,
    ): Result<AuthUser> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException("Firebase is not configured."))
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Google Sign-In Web Client ID missing in google-services.json."),
            )
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val response = try {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                credentialManager.getCredential(request = request, context = activity)
            } catch (_: NoCredentialException) {
                // Fallback for fresh devices/emulators with no signed-in Google account yet (BUG-02)
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()
                credentialManager.getCredential(request = fallbackRequest, context = activity)
            }

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(
                    googleIdTokenCredential.idToken,
                    null,
                )
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user?.toAuthUser()
                    ?: return Result.failure(IllegalStateException("Google sign-in returned no user."))
                _currentUser.value = user
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential type returned."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google Sign-In was cancelled."))
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException("No Google account found on this device. Add one in Android Settings."),
            )
        } catch (e: GetCredentialException) {
            Result.failure(IllegalStateException(e.errorMessage?.toString() ?: "Google Sign-In failed.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirebaseError(e), e))
        }
    }

    suspend fun signOut() {
        firebaseAuth?.signOut()
        _currentUser.value = null
        runCatching {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        phoneNumber = phoneNumber,
        email = email,
        displayName = displayName,
    )

    private fun mapFirebaseError(e: Exception): String = when (e) {
        is FirebaseAuthInvalidCredentialsException -> {
            "Invalid phone number or verification code. Please check and try again."
        }
        is FirebaseTooManyRequestsException -> {
            "Too many OTP attempts from this device. Please wait a few minutes or use Google Sign-In."
        }
        is FirebaseNetworkException -> {
            "No internet connection. Please connect to sign in."
        }
        is FirebaseAuthException -> {
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phone OTP sign-in is temporarily unavailable. Please continue with Google."
                "ERROR_SESSION_EXPIRED" ->
                    "OTP expired. Please request a new code."
                "ERROR_INVALID_PHONE_NUMBER" ->
                    "Please enter a valid 10-digit Indian mobile number."
                else -> "Sign-in failed (${e.errorCode}). Please try again."
            }
        }
        else -> {
            "Authentication failed. Please check your connection and try again."
        }
    }
}
