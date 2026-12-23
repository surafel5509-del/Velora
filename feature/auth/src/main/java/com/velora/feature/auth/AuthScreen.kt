package com.velora.feature.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraLogo
import com.velora.core.designsystem.components.VeloraPasswordField
import com.velora.core.designsystem.components.VeloraSecondaryButton
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraTextField
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * The whole auth flow: welcome, sign in, sign up, phone code and password
 * reset. Which one shows is driven by [AuthUiState.step]; the app shell takes
 * over as soon as [AuthUiState.signedIn] flips.
 *
 * Google sign-in opens the system browser on Supabase's authorise endpoint;
 * the `velora://login-callback` deep link returns to the app and completes it.
 */
@Composable
fun AuthScreen(
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    if (state.backendNotConfigured) {
        BackendNotConfiguredScreen(
            setupGuidePath = setupGuidePath,
            onOpenSetup = onOpenSetup,
            modifier = modifier,
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        VeloraPrimary.copy(alpha = 0.22f),
                        VeloraBackground,
                        VeloraBackground,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = VeloraSpacing.XLarge, vertical = VeloraSpacing.XXLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.step != AuthStep.WELCOME) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    VeloraGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = viewModel::back,
                        contentDescription = "Back",
                    )
                }
                Spacer(Modifier.height(VeloraSpacing.Large))
            }

            VeloraLogo()
            Spacer(Modifier.height(VeloraSpacing.Small))
            Text(
                text = "Stories that light you up",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(VeloraSpacing.XLarge))

            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label = "auth-step",
            ) { step ->
                when (step) {
                    AuthStep.WELCOME -> WelcomeStep(
                        onSignIn = { viewModel.goTo(AuthStep.SIGN_IN) },
                        onSignUp = { viewModel.goTo(AuthStep.SIGN_UP) },
                        onPhone = { viewModel.goTo(AuthStep.PHONE) },
                        onGoogle = {
                            viewModel.requestGoogleSignIn { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    viewModel.clearMessage()
                                }
                            }
                        },
                    )

                    AuthStep.SIGN_IN -> SignInStep(
                        state = state,
                        onEmailChange = viewModel::onEmailChange,
                        onPasswordChange = viewModel::onPasswordChange,
                        onSubmit = viewModel::signIn,
                        onForgotPassword = { viewModel.goTo(AuthStep.RESET_PASSWORD) },
                        onCreateAccount = { viewModel.goTo(AuthStep.SIGN_UP) },
                    )

                    AuthStep.SIGN_UP -> SignUpStep(
                        state = state,
                        onNameChange = viewModel::onDisplayNameChange,
                        onEmailChange = viewModel::onEmailChange,
                        onPasswordChange = viewModel::onPasswordChange,
                        onSubmit = viewModel::signUp,
                        onSignIn = { viewModel.goTo(AuthStep.SIGN_IN) },
                    )

                    AuthStep.PHONE -> PhoneStep(
                        state = state,
                        onPhoneChange = viewModel::onPhoneChange,
                        onSubmit = viewModel::sendPhoneCode,
                    )

                    AuthStep.VERIFY_OTP -> VerifyOtpStep(
                        state = state,
                        onCodeChange = viewModel::onCodeChange,
                        onSubmit = viewModel::verifyPhoneCode,
                        onResend = viewModel::resendPhoneCode,
                    )

                    AuthStep.RESET_PASSWORD -> ResetPasswordStep(
                        state = state,
                        onEmailChange = viewModel::onEmailChange,
                        onSubmit = viewModel::sendPasswordReset,
                    )

                    AuthStep.CHECK_EMAIL -> CheckEmailStep(
                        state = state,
                        onBackToSignIn = { viewModel.goTo(AuthStep.SIGN_IN) },
                    )
                }
            }

            state.message?.let { message ->
                Spacer(Modifier.height(VeloraSpacing.Large))
                AuthBanner(message = message, isError = state.messageIsError)
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    onSignIn: () -> Unit,
    onSignUp: () -> Unit,
    onPhone: () -> Unit,
    onGoogle: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Text(
            text = "Your seat is waiting",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Sign in to keep your list, your progress and your profiles in step across every device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        VeloraButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
        VeloraSecondaryButton(onClick = onSignUp, modifier = Modifier.fillMaxWidth()) {
            Text("Create account")
        }
        DividerWithLabel("or")
        VeloraSecondaryButton(
            onClick = onGoogle,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Filled.Public,
        ) { Text("Continue with Google") }
        VeloraSecondaryButton(
            onClick = onPhone,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Filled.Phone,
        ) { Text("Continue with phone") }
    }
}

@Composable
private fun SignInStep(
    state: AuthUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onCreateAccount: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        StepTitle("Welcome back", "Sign in to pick up where you left off.")
        VeloraTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = "Email",
            enabled = !state.isSubmitting,
            error = state.errors.email,
            leadingIcon = { Icon(Icons.Filled.Mail, contentDescription = null) },
            keyboardType = KeyboardType.Email,
        )
        VeloraPasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = "Password",
            enabled = !state.isSubmitting,
            error = state.errors.password,
        )
        VeloraButton(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isSubmitting,
        ) { Text("Sign in") }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            VeloraTextButton(onClick = onForgotPassword) { Text("Forgot password?") }
            VeloraTextButton(onClick = onCreateAccount) { Text("Create account") }
        }
    }
}

@Composable
private fun SignUpStep(
    state: AuthUiState,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        StepTitle("Create your account", "Free, always. No subscription, no ads in the way.")
        VeloraTextField(
            value = state.displayName,
            onValueChange = onNameChange,
            label = "Your name",
            enabled = !state.isSubmitting,
            error = state.errors.displayName,
            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
        )
        VeloraTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = "Email",
            enabled = !state.isSubmitting,
            error = state.errors.email,
            leadingIcon = { Icon(Icons.Filled.Mail, contentDescription = null) },
            keyboardType = KeyboardType.Email,
        )
        VeloraPasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = "Password",
            enabled = !state.isSubmitting,
            error = state.errors.password,
        )
        VeloraButton(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isSubmitting,
        ) { Text("Create account") }
        VeloraTextButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
            Text("I already have an account")
        }
    }
}

@Composable
private fun PhoneStep(
    state: AuthUiState,
    onPhoneChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        StepTitle("Sign in with your phone", "We'll text you a one-time code. Standard rates apply.")
        VeloraTextField(
            value = state.phone,
            onValueChange = onPhoneChange,
            label = "Phone number",
            placeholder = "+251 9…",
            enabled = !state.isSubmitting,
            error = state.errors.phone,
            leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Done,
        )
        VeloraButton(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isSubmitting,
        ) { Text("Send code") }
    }
}

@Composable
private fun VerifyOtpStep(
    state: AuthUiState,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        StepTitle("Enter your code", "Sent to ${state.phone}")
        VeloraTextField(
            value = state.code,
            onValueChange = onCodeChange,
            label = "${AuthValidation.OTP_LENGTH}-digit code",
            enabled = !state.isSubmitting,
            error = state.errors.code,
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done,
        )
        VeloraButton(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isSubmitting,
        ) { Text("Verify and sign in") }
        val cooldown = state.resendCooldownSeconds
        VeloraTextButton(
            onClick = onResend,
            modifier = Modifier.fillMaxWidth(),
            enabled = cooldown == 0 && !state.isSubmitting,
        ) {
            Text(if (cooldown == 0) "Send a new code" else "Resend in ${cooldown}s")
        }
    }
}

@Composable
private fun ResetPasswordStep(
    state: AuthUiState,
    onEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        StepTitle("Reset your password", "We'll email you a secure link to set a new one.")
        VeloraTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = "Email",
            enabled = !state.isSubmitting,
            error = state.errors.email,
            leadingIcon = { Icon(Icons.Filled.Mail, contentDescription = null) },
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done,
        )
        VeloraButton(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isSubmitting,
        ) { Text("Send reset link") }
    }
}

@Composable
private fun CheckEmailStep(
    state: AuthUiState,
    onBackToSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Icon(
            imageVector = Icons.Filled.Mail,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        StepTitle("Check your email", state.message ?: "We sent you a link.")
        VeloraButton(onClick = onBackToSignIn, modifier = Modifier.fillMaxWidth()) {
            Text("Back to sign in")
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.XSmall),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AuthBanner(message: String, isError: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(VeloraSpacing.Large),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DividerWithLabel(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = VeloraSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = VeloraSpacing.Medium),
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun BackendNotConfiguredScreen(
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VeloraBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            VeloraLogo()
            Spacer(Modifier.height(VeloraSpacing.Large))
            VeloraBackendNotConfigured(
                setupGuidePath = setupGuidePath,
                onOpenSetup = onOpenSetup,
            )
        }
    }
}

