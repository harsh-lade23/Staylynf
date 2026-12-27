package com.nuvi.staylynf.owner.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.R as DesignR
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

@Composable
fun ManagerLoginRoute(
    viewModel: ManagerAuthViewModel,
    onAuthenticated: (AuthDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.authenticatedDestination) {
        val dest = uiState.authenticatedDestination
        if (dest != null) {
            viewModel.consumeNavigation()
            onAuthenticated(dest)
        }
    }

    ManagerLoginScreen(
        uiState = uiState,
        onPhoneDigitsChanged = viewModel::onPhoneDigitsChanged,
        onOtpCodeChanged = viewModel::onOtpCodeChanged,
        onSendOtp = {
            context.findActivity()?.let { viewModel.sendOtp(it, isResend = false) }
        },
        onResendOtp = {
            context.findActivity()?.let { viewModel.sendOtp(it, isResend = true) }
        },
        onVerifyOtp = viewModel::verifyOtp,
        onChangePhoneNumber = viewModel::onChangePhoneNumber,
        onContinueWithGoogle = {
            context.findActivity()?.let { viewModel.continueWithGoogle(it) }
        },
        modifier = modifier,
    )
}

/**
 * Figma Frame `1:3` — Login & Role Welcome for StayLynf Manager.
 * Supports real Firebase Phone OTP verification (with 60s resend timer) and Google Sign-In.
 */
@Composable
fun ManagerLoginScreen(
    uiState: ManagerAuthUiState,
    onPhoneDigitsChanged: (String) -> Unit,
    onOtpCodeChanged: (String) -> Unit,
    onSendOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onChangePhoneNumber: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isBusy = uiState.isSendingOtp || uiState.isVerifyingOtp || uiState.isSigningInWithGoogle

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StayLynfTheme.spacing.pageMargin, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Branding Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(StayLynfTheme.semanticColors.mintTeal)
                    .border(
                        width = 1.dp,
                        color = StayLynfTheme.semanticColors.cardBorder,
                        shape = RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = DesignR.drawable.ic_staylynf_logo),
                    contentDescription = "StayLynf Logo",
                    modifier = Modifier.size(32.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "StayLynf Manager",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Manage rooms, rent, electricity & tenants —\neven offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Center White Auth Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
            shadowElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (uiState.step == AuthStep.PHONE_INPUT) {
                    PhoneInputStep(
                        phoneDigits = uiState.phoneDigits,
                        hasError = uiState.errorMessage != null,
                        isBusy = isBusy,
                        isSendingOtp = uiState.isSendingOtp,
                        onPhoneDigitsChanged = onPhoneDigitsChanged,
                        onSendOtp = onSendOtp,
                    )
                } else {
                    OtpVerificationStep(
                        phoneDigits = uiState.phoneDigits,
                        otpCode = uiState.otpCode,
                        resendSecondsRemaining = uiState.resendSecondsRemaining,
                        isBusy = isBusy,
                        isVerifyingOtp = uiState.isVerifyingOtp,
                        onOtpCodeChanged = onOtpCodeChanged,
                        onVerifyOtp = onVerifyOtp,
                        onResendOtp = onResendOtp,
                        onChangePhoneNumber = onChangePhoneNumber,
                    )
                }

                if (!uiState.infoMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = StayLynfTheme.semanticColors.paidBg,
                    ) {
                        Text(
                            text = uiState.infoMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = StayLynfTheme.semanticColors.paid,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = StayLynfTheme.semanticColors.overdueBg,
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = StayLynfTheme.semanticColors.overdue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                // Separator: or continue with
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = StayLynfTheme.semanticColors.cardBorder,
                    )
                    Text(
                        text = "or continue with",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = StayLynfTheme.semanticColors.cardBorder,
                    )
                }

                // Secondary Outlined Google Button
                OutlinedButton(
                    onClick = onContinueWithGoogle,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = StayLynfTheme.spacing.touchMin),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    if (uiState.isSigningInWithGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Signing in...",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        Image(
                            painter = painterResource(id = DesignR.drawable.ic_google_g),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Bottom Trust Badges Row
        Row(
            modifier = Modifier.padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "Works Offline  •  100% Free Ledger  •  No Hidden Fees",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhoneInputStep(
    phoneDigits: String,
    hasError: Boolean,
    isBusy: Boolean,
    isSendingOtp: Boolean,
    onPhoneDigitsChanged: (String) -> Unit,
    onSendOtp: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Mobile number",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val borderColor = if (hasError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+91",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                VerticalDivider(
                    thickness = 1.dp,
                    color = StayLynfTheme.semanticColors.cardBorder,
                )

                BasicTextField(
                    value = phoneDigits,
                    onValueChange = onPhoneDigitsChanged,
                    enabled = !isBusy,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    decorationBox = { innerTextField ->
                        if (phoneDigits.isEmpty()) {
                            Text(
                                text = "Enter 10-digit mobile number",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    },
                )
            }
        }

        StayLynfPrimaryButton(
            text = if (isSendingOtp) "Sending OTP..." else "Send OTP",
            onClick = onSendOtp,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OtpVerificationStep(
    phoneDigits: String,
    otpCode: String,
    resendSecondsRemaining: Int,
    isBusy: Boolean,
    isVerifyingOtp: Boolean,
    onOtpCodeChanged: (String) -> Unit,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onChangePhoneNumber: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Verify OTP",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Sent to +91 $phoneDigits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Change",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isBusy, onClick = onChangePhoneNumber)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        BasicTextField(
            value = otpCode,
            onValueChange = onOtpCodeChanged,
            enabled = !isBusy,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                letterSpacing = 8.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (otpCode.isEmpty()) {
                        Text(
                            text = "• • • • • •",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                    innerTextField()
                }
            },
        )

        StayLynfPrimaryButton(
            text = if (isVerifyingOtp) "Verifying..." else "Verify & Sign In",
            onClick = onVerifyOtp,
            enabled = !isBusy && otpCode.length == 6,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (resendSecondsRemaining > 0) {
                Text(
                    text = "Resend OTP in ${resendSecondsRemaining}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Didn't receive it? ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Resend OTP",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = !isBusy, onClick = onResendOtp)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun ManagerLoginScreenPreview() {
    StayLynfTheme {
        ManagerLoginScreen(
            uiState = ManagerAuthUiState(),
            onPhoneDigitsChanged = {},
            onOtpCodeChanged = {},
            onSendOtp = {},
            onResendOtp = {},
            onVerifyOtp = {},
            onChangePhoneNumber = {},
            onContinueWithGoogle = {},
        )
    }
}
