package com.velora.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.repository.AuthRepository
import com.velora.core.domain.repository.SignUpOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the whole auth flow. All validation happens here so the screens stay
 * declarative, and every failure comes back as a readable message rather than
 * an exception.
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    // -- navigation between steps -------------------------------------------

    fun goTo(step: AuthStep) {
        _uiState.value = _uiState.value.copy(
            step = step,
            errors = AuthFormErrors(),
            message = null,
            messageIsError = false,
            isSubmitting = false,
        )
    }

    fun back() {
        val previous = when (_uiState.value.step) {
            AuthStep.SIGN_IN, AuthStep.SIGN_UP, AuthStep.PHONE -> AuthStep.WELCOME
            AuthStep.VERIFY_OTP -> AuthStep.PHONE
            AuthStep.RESET_PASSWORD, AuthStep.CHECK_EMAIL -> AuthStep.SIGN_IN
            AuthStep.WELCOME -> AuthStep.WELCOME
        }
        goTo(previous)
    }

    // -- field edits ---------------------------------------------------------

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(
            email = value,
            errors = _uiState.value.errors.copy(email = null),
        )
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(
            password = value,
            errors = _uiState.value.errors.copy(password = null),
        )
    }

    fun onDisplayNameChange(value: String) {
        _uiState.value = _uiState.value.copy(
            displayName = value,
            errors = _uiState.value.errors.copy(displayName = null),
        )
    }

    fun onPhoneChange(value: String) {
        _uiState.value = _uiState.value.copy(
            phone = value,
            errors = _uiState.value.errors.copy(phone = null),
        )
    }

    fun onCodeChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(AuthValidation.OTP_LENGTH)
        _uiState.value = _uiState.value.copy(
            code = digits,
            errors = _uiState.value.errors.copy(code = null),
        )
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, messageIsError = false)
    }

    // -- actions -------------------------------------------------------------

    fun signIn() {
        val state = _uiState.value
        val emailError = AuthValidation.emailError(state.email)
        val passwordError = AuthValidation.signInPasswordError(state.password)
        if (emailError != null || passwordError != null) {
            _uiState.value = state.copy(
                errors = state.errors.copy(email = emailError, password = passwordError),
            )
            return
        }
        submit {
            when (val result = authRepository.signInWithEmail(state.email, state.password)) {
                is VeloraResult.Success -> markSignedIn()
                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun signUp() {
        val state = _uiState.value
        val errors = AuthFormErrors(
            email = AuthValidation.emailError(state.email),
            password = AuthValidation.passwordError(state.password),
            displayName = AuthValidation.displayNameError(state.displayName),
        )
        if (!errors.isEmpty) {
            _uiState.value = state.copy(errors = errors)
            return
        }
        submit {
            when (val result = authRepository.signUp(state.email, state.password, state.displayName)) {
                is VeloraResult.Success -> when (result.data) {
                    is SignUpOutcome.SignedIn -> markSignedIn()

                    SignUpOutcome.EmailConfirmationRequired -> {
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            step = AuthStep.CHECK_EMAIL,
                            message = "We sent a confirmation link to ${state.email}. " +
                                "Open it, then sign in.",
                            messageIsError = false,
                        )
                    }
                }

                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun sendPhoneCode() {
        val state = _uiState.value
        val phoneError = AuthValidation.phoneError(state.phone)
        if (phoneError != null) {
            _uiState.value = state.copy(errors = state.errors.copy(phone = phoneError))
            return
        }
        val phone = AuthValidation.normalizePhone(state.phone)
        submit {
            when (val result = authRepository.requestPhoneOtp(phone)) {
                is VeloraResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        step = AuthStep.VERIFY_OTP,
                        phone = phone,
                        code = "",
                        message = "We texted a ${AuthValidation.OTP_LENGTH}-digit code to $phone.",
                        messageIsError = false,
                    )
                    startResendCooldown()
                }

                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun resendPhoneCode() {
        val state = _uiState.value
        if (state.resendCooldownSeconds > 0) return
        submit {
            when (val result = authRepository.requestPhoneOtp(state.phone)) {
                is VeloraResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        message = "New code sent.",
                        messageIsError = false,
                    )
                    startResendCooldown()
                }

                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun verifyPhoneCode() {
        val state = _uiState.value
        val codeError = AuthValidation.otpError(state.code)
        if (codeError != null) {
            _uiState.value = state.copy(errors = state.errors.copy(code = codeError))
            return
        }
        submit {
            when (val result = authRepository.verifyPhoneOtp(state.phone, state.code)) {
                is VeloraResult.Success -> markSignedIn()
                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun sendPasswordReset() {
        val state = _uiState.value
        val emailError = AuthValidation.emailError(state.email)
        if (emailError != null) {
            _uiState.value = state.copy(errors = state.errors.copy(email = emailError))
            return
        }
        submit {
            when (val result = authRepository.sendPasswordReset(state.email)) {
                is VeloraResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        step = AuthStep.CHECK_EMAIL,
                        message = "If an account exists for ${state.email}, a reset link is on its way.",
                        messageIsError = false,
                    )
                }

                is VeloraResult.Error -> showError(result)
                VeloraResult.Loading -> Unit
            }
        }
    }

    /**
     * Google sign-in happens in the system browser. The ViewModel only reports
     * the URL to open; the screen launches it, and the
     * `velora://login-callback` deep link finishes the job in the app shell.
     */
    fun requestGoogleSignIn(onUrl: (String) -> Unit) {
        when (val result = authRepository.googleAuthorizeUrl()) {
            is VeloraResult.Success -> onUrl(result.data)
            is VeloraResult.Error -> showError(result)
            VeloraResult.Loading -> Unit
        }
    }

    private fun submit(block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, message = null)
            block()
        }
    }

    private fun markSignedIn() {
        _uiState.value = _uiState.value.copy(isSubmitting = false, signedIn = true, message = null)
    }

    private fun showError(error: VeloraResult.Error) {
        _uiState.value = _uiState.value.copy(
            isSubmitting = false,
            message = error.message,
            messageIsError = true,
            backendNotConfigured = error.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
        )
    }

    private fun startResendCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (remaining in RESEND_COOLDOWN_SECONDS downTo 0) {
                _uiState.value = _uiState.value.copy(resendCooldownSeconds = remaining)
                if (remaining == 0) break
                delay(1000)
            }
        }
    }

    private companion object {
        const val RESEND_COOLDOWN_SECONDS = 30
    }
}
