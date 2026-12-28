package com.nuvi.staylynf.tenant.ui.join

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.network.dto.JoinByInviteResponseDto
import com.nuvi.staylynf.tenant.data.TenantSyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResidentJoinUiState(
    val isSignedIn: Boolean = false,
    val signedInLabel: String? = null,
    val inviteCode: String = "",
    val isSigningIn: Boolean = false,
    val isJoining: Boolean = false,
    val errorMessage: String? = null,
    val joinedPreview: JoinByInviteResponseDto? = null,
    val navigateToHome: Boolean = false,
)

class ResidentJoinViewModel(
    private val authManager: StayLynfAuthManager,
    private val syncRepository: TenantSyncRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ResidentJoinUiState(
            isSignedIn = authManager.isSignedIn,
            signedInLabel = authManager.currentUser.value?.email
                ?: authManager.currentUser.value?.phoneNumber,
        ),
    )
    val uiState: StateFlow<ResidentJoinUiState> = _uiState.asStateFlow()

    fun onInviteCodeChanged(raw: String) {
        val digits = raw.filter(Char::isDigit).take(6)
        _uiState.update { it.copy(inviteCode = digits, errorMessage = null) }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
            val resId = activity.resources.getIdentifier(
                "default_web_client_id",
                "string",
                activity.packageName,
            )
            val webClientId = if (resId != 0) activity.getString(resId) else ""
            val result = authManager.signInWithGoogle(activity, webClientId)
            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            isSignedIn = true,
                            signedInLabel = user.email ?: user.phoneNumber ?: "Signed in",
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = err.message ?: "Google Sign-In failed.",
                        )
                    }
                },
            )
        }
    }

    fun confirmAndJoin() {
        val code = _uiState.value.inviteCode
        if (code.length != 6) {
            _uiState.update { it.copy(errorMessage = "Please enter the 6-digit invite code from your PG owner.") }
            return
        }
        if (!authManager.isSignedIn) {
            _uiState.update { it.copy(errorMessage = "Please sign in with Google first so we can link your stay securely.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isJoining = true, errorMessage = null) }
            val result = syncRepository.joinByInviteCode(code)
            result.fold(
                onSuccess = { joined ->
                    _uiState.update {
                        it.copy(
                            isJoining = false,
                            joinedPreview = joined,
                            navigateToHome = true,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isJoining = false,
                            errorMessage = err.localizedMessage
                                ?: "Invalid or expired invite code. Please check with your PG owner and retry.",
                        )
                    }
                },
            )
        }
    }

    fun consumeNavigation() {
        _uiState.update { it.copy(navigateToHome = false) }
    }

    class Factory(
        private val authManager: StayLynfAuthManager,
        private val syncRepository: TenantSyncRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ResidentJoinViewModel(authManager, syncRepository) as T
        }
    }
}
