package com.nuvi.staylynf.owner.ui.auth

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.network.StayLynfApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AuthStep {
    PHONE_INPUT,
    OTP_VERIFY,
}

enum class AuthDestination {
    PROPERTY_SETUP,
    MAIN_SHELL,
}

data class ManagerAuthUiState(
    val step: AuthStep = AuthStep.PHONE_INPUT,
    val phoneDigits: String = "",
    val otpCode: String = "",
    val verificationId: String? = null,
    val resendSecondsRemaining: Int = 0,
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val isSigningInWithGoogle: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val authenticatedDestination: AuthDestination? = null,
)

class ManagerAuthViewModel(
    private val authManager: StayLynfAuthManager,
    private val apiService: StayLynfApiService,
    private val database: StayLynfDatabase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManagerAuthUiState())
    val uiState: StateFlow<ManagerAuthUiState> = _uiState.asStateFlow()

    private var resendTimerJob: Job? = null

    fun onPhoneDigitsChanged(raw: String) {
        val filtered = raw.filter(Char::isDigit).take(10)
        _uiState.update { it.copy(phoneDigits = filtered, errorMessage = null) }
    }

    fun onOtpCodeChanged(raw: String) {
        val filtered = raw.filter(Char::isDigit).take(6)
        _uiState.update { it.copy(otpCode = filtered, errorMessage = null) }
    }

    fun onChangePhoneNumber() {
        resendTimerJob?.cancel()
        _uiState.update {
            it.copy(
                step = AuthStep.PHONE_INPUT,
                otpCode = "",
                verificationId = null,
                resendSecondsRemaining = 0,
                isSendingOtp = false,
                isVerifyingOtp = false,
                errorMessage = null,
                infoMessage = null,
            )
        }
    }

    fun sendOtp(activity: Activity, isResend: Boolean = false) {
        val digits = _uiState.value.phoneDigits
        if (digits.length != 10) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid 10-digit mobile number") }
            return
        }

        _uiState.update {
            it.copy(
                isSendingOtp = true,
                errorMessage = null,
                infoMessage = null,
            )
        }

        authManager.sendPhoneOtp(
            activity = activity,
            phoneNumberE164 = "+91$digits",
            isResend = isResend,
            onCodeSent = { verificationId ->
                _uiState.update {
                    it.copy(
                        step = AuthStep.OTP_VERIFY,
                        verificationId = verificationId,
                        isSendingOtp = false,
                        errorMessage = null,
                        infoMessage = if (isResend) "New OTP sent to +91 $digits" else null,
                    )
                }
                startResendCountdown()
            },
            onAutoVerified = {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSendingOtp = false, isVerifyingOtp = true) }
                    val result = authManager.completeAutoVerification()
                    result.fold(
                        onSuccess = { bootstrapBackendAndNavigate() },
                        onFailure = { err ->
                            _uiState.update {
                                it.copy(
                                    isVerifyingOtp = false,
                                    errorMessage = err.message ?: "Auto-verification failed",
                                )
                            }
                        },
                    )
                }
            },
            onError = { friendlyError ->
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        errorMessage = friendlyError,
                    )
                }
            },
        )
    }

    fun verifyOtp() {
        val state = _uiState.value
        val verificationId = state.verificationId
        if (verificationId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "OTP session expired. Please request a new OTP.") }
            return
        }
        if (state.otpCode.length != 6) {
            _uiState.update { it.copy(errorMessage = "Please enter the 6-digit OTP") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingOtp = true, errorMessage = null) }
            val result = authManager.verifyPhoneOtp(verificationId, state.otpCode)
            result.fold(
                onSuccess = { bootstrapBackendAndNavigate() },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isVerifyingOtp = false,
                            errorMessage = err.message ?: "Invalid OTP. Please try again.",
                        )
                    }
                },
            )
        }
    }

    fun continueWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSigningInWithGoogle = true,
                    errorMessage = null,
                    infoMessage = null,
                )
            }

            // Resolved dynamically from google-services.json generated resource so CI builds without it still compile
            val resId = activity.resources.getIdentifier(
                "default_web_client_id",
                "string",
                activity.packageName,
            )
            val webClientId = if (resId != 0) activity.getString(resId) else ""

            val result = authManager.signInWithGoogle(activity, webClientId)
            result.fold(
                onSuccess = { bootstrapBackendAndNavigate() },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSigningInWithGoogle = false,
                            errorMessage = err.message ?: "Google Sign-In failed.",
                        )
                    }
                },
            )
        }
    }

    fun consumeNavigation() {
        _uiState.update { it.copy(authenticatedDestination = null) }
    }

    /**
     * Calls GET /api/v1/auth/me (registers/fetches user in Cloudflare D1 using real Firebase JWT)
     * and pulls existing properties so returning owners go straight to Dashboard while new owners
     * go to Set Up Your PG.
     */
    private suspend fun bootstrapBackendAndNavigate() {
        val syncResult = runCatching {
            apiService.getMe()
            val remoteProps = apiService.getProperties().properties
            // Always replace stale local cache with the signed-in account's real server properties
            withContext(Dispatchers.IO) {
                database.clearAllTables()
            }
            if (remoteProps.isNotEmpty()) {
                remoteProps.forEach { dto ->
                    database.propertyDao().upsertProperty(
                        PropertyEntity(
                            id = dto.id,
                            ownerId = dto.ownerId,
                            name = dto.name,
                            address = dto.address,
                            city = dto.city,
                            upiId = dto.upiId,
                            electricityRatePerUnit = dto.electricityRatePerUnit,
                            billingDay = dto.billingDay,
                            billingCycleType = dto.billingCycleType,
                            wifiName = dto.wifiName,
                            wifiPassword = dto.wifiPassword,
                            houseRules = dto.houseRules,
                            currentUserRole = dto.role,
                        ),
                    )
                }
            }
            remoteProps.isNotEmpty()
        }

        syncResult.fold(
            onSuccess = { hasProperties ->
                val destination = if (hasProperties) {
                    AuthDestination.MAIN_SHELL
                } else {
                    AuthDestination.PROPERTY_SETUP
                }
                resendTimerJob?.cancel()
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        isSigningInWithGoogle = false,
                        errorMessage = null,
                        authenticatedDestination = destination,
                    )
                }
            },
            onFailure = { err ->
                // Surface the real backend/network error clearly instead of silently opening stale data
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        isSigningInWithGoogle = false,
                        errorMessage = "Signed in, but couldn't sync with server: ${err.localizedMessage ?: "Check your internet connection and tap again."}",
                    )
                }
            },
        )
    }

    private fun startResendCountdown() {
        resendTimerJob?.cancel()
        resendTimerJob = viewModelScope.launch {
            for (seconds in 60 downTo 1) {
                _uiState.update { it.copy(resendSecondsRemaining = seconds) }
                delay(1_000L)
            }
            _uiState.update { it.copy(resendSecondsRemaining = 0) }
        }
    }

    class Factory(
        private val authManager: StayLynfAuthManager,
        private val apiService: StayLynfApiService,
        private val database: StayLynfDatabase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ManagerAuthViewModel(authManager, apiService, database) as T
        }
    }
}
