package com.kutchmuslim.enterprise.features.auth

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR

private val RecoveryBlue = Color(0xFF3F51B5)
private val RecoveryPurple = Color(0xFF5E35B1)
private val RecoveryDarkBlue = Color(0xFF283593)
private val RecoveryText = Color(0xFF212121)
private val RecoveryGrey = Color(0xFF424242)
private val RecoveryErrorRed = Color(0xFF7B1113)
private val RecoveryWhite = Color.White

private object RecoveryDobTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text.take(8)

        val formatted = buildString {
            raw.forEachIndexed { index, digit ->
                if (index == 2 || index == 4) append('/')
                append(digit)
            }
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safe = offset.coerceIn(0, raw.length)
                var position = 0

                for (index in 0 until safe) {
                    if (index == 2 || index == 4) position++
                    position++
                }

                return position.coerceAtMost(formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                return formatted
                    .take(offset.coerceIn(0, formatted.length))
                    .count { it in '0'..'9' }
                    .coerceAtMost(raw.length)
            }
        }

        return TransformedText(
            AnnotatedString(formatted),
            mapping
        )
    }
}

/**
 * Pure Compose presentation for password recovery.
 * Does not reference Firebase, invoke repositories, or change account state.
 * Preserve the established Login-family blue/purple theme and localized copy.
 */
@Composable
internal fun RecoveryUi(
    state: RecoveryUiState,
    onMemberIdChange: (String) -> Unit,
    onDobChange: (String) -> Unit,
    onMobileChange: (String) -> Unit,
    onOtpChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onResendOtp: () -> Unit,
    onStartOver: () -> Unit,
    onPrimaryAction: () -> Unit,
    onClose: () -> Unit
) {
    val stage = state.stage
    val memberId = state.memberId
    val dobDigits = state.dobDigits
    val mobile = state.mobile
    val otp = state.otp
    val newPassword = state.newPassword
    val confirmPassword = state.confirmPassword
    val passwordVisible = state.passwordVisible
    val busy = state.busy
    val remainingSeconds = state.remainingSeconds
    val resendSeconds = state.resendSeconds
    val errorId = state.errorId
    val errorCode = state.errorCode

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(RecoveryBlue, RecoveryPurple)
                )
            )
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = RecoveryWhite,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            enabled = !busy
                        ) {
                            Icon(
                                painter = painterResource(
                                    R.drawable.ic_kmc_back
                                ),
                                contentDescription = kmcStringResource(
                                    LocalizedR.string.kmc_back
                                ),
                                tint = RecoveryDarkBlue
                            )
                        }

                        Text(
                            text = kmcStringResource(
                                LocalizedR.string.kmc_recovery_title
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = RecoveryDarkBlue,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(Modifier.width(48.dp))
                    }

                    Text(
                        text = if (stage == RecoveryStage.Details) {
                            kmcStringResource(
                                LocalizedR.string.kmc_recovery_v2_intro
                            )
                        } else if (stage == RecoveryStage.Otp) {
                            kmcStringResource(
                                LocalizedR.string.kmc_recovery_otp_intro
                            )
                        } else {
                            kmcStringResource(
                                LocalizedR.string.kmc_recovery_password_intro
                            )
                        },
                        color = RecoveryGrey,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (
                        stage != RecoveryStage.Details &&
                        state.hasExpiry
                    ) {
                        Text(
                            text = "%02d:%02d".format(java.util.Locale.ROOT,
                                remainingSeconds / 60,
                                remainingSeconds % 60
                            ),
                            color = RecoveryGrey,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }

                    when (stage) {
                        RecoveryStage.Details -> {
                            RecoveryInput(
                                value = memberId,
                                onValueChange = onMemberIdChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_member_id
                                ),
                                keyboardType = KeyboardType.Number,
                                enabled = !busy
                            )

                            RecoveryInput(
                                value = dobDigits,
                                onValueChange = onDobChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_dob
                                ),
                                placeholder = "DD/MM/YYYY",
                                transformation = RecoveryDobTransformation,
                                keyboardType = KeyboardType.Number,
                                enabled = !busy
                            )

                            RecoveryInput(
                                value = mobile,
                                onValueChange = onMobileChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_v2_mobile
                                ),
                                placeholder = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_v2_mobile_hint
                                ),
                                keyboardType = KeyboardType.Phone,
                                enabled = !busy
                            )
                        }

                        RecoveryStage.Otp -> {
                            Text(
                                text = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_sent_to,
                                    state.maskedMobile
                                ),
                                color = RecoveryGrey
                            )

                            RecoveryInput(
                                value = otp,
                                onValueChange = onOtpChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_otp
                                ),
                                keyboardType = KeyboardType.NumberPassword,
                                enabled = !busy
                            )

                            if (state.autoCodeAvailable) {
                                Text(
                                    text = kmcStringResource(
                                        LocalizedR.string.kmc_recovery_v2_auto_code
                                    ),
                                    color = RecoveryDarkBlue,
                                    fontSize = 13.sp
                                )
                            }

                            TextButton(
                                onClick = onResendOtp,
                                enabled = !busy && resendSeconds == 0
                            ) {
                                Text(
                                    text = kmcStringResource(
                                        LocalizedR.string.kmc_recovery_v2_resend
                                    ) + if (resendSeconds > 0) {
                                        " (${resendSeconds}s)"
                                    } else {
                                        ""
                                    },
                                    color = if (resendSeconds > 0) {
                                        RecoveryGrey
                                    } else {
                                        RecoveryDarkBlue
                                    }
                                )
                            }

                            TextButton(
                                onClick = onStartOver,
                                enabled = !busy
                            ) {
                                Text(
                                    text = kmcStringResource(
                                        LocalizedR.string.kmc_recovery_start_over
                                    ),
                                    color = RecoveryDarkBlue
                                )
                            }
                        }

                        RecoveryStage.NewPassword -> {
                            RecoveryInput(
                                value = newPassword,
                                onValueChange = onNewPasswordChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_new_password
                                ),
                                keyboardType = KeyboardType.Password,
                                transformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                enabled = !busy
                            )

                            TextButton(
                                onClick = onTogglePasswordVisibility,
                                enabled = !busy
                            ) {
                                Text(
                                    text = kmcStringResource(
                                        if (passwordVisible) {
                                            LocalizedR.string.kmc_hide_password
                                        } else {
                                            LocalizedR.string.kmc_show_password
                                        }
                                    ),
                                    color = RecoveryDarkBlue
                                )
                            }

                            RecoveryInput(
                                value = confirmPassword,
                                onValueChange = onConfirmPasswordChange,
                                label = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_confirm_password
                                ),
                                keyboardType = KeyboardType.Password,
                                transformation =
                                    PasswordVisualTransformation(),
                                enabled = !busy
                            )

                            Text(
                                text = kmcStringResource(
                                    LocalizedR.string.kmc_recovery_v2_password_rules
                                ),
                                color = RecoveryGrey,
                                fontSize = 12.sp
                            )
                        }
                    }

                    errorId?.let { id ->
                        Text(
                            text = kmcStringResource(id),
                            color = RecoveryErrorRed,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }

                    errorCode?.let { code ->
                        Text(
                            text = "Code: $code",
                            color = RecoveryGrey,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = onPrimaryAction,
                        enabled = !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RecoveryBlue,
                            contentColor = RecoveryWhite,
                            disabledContainerColor =
                                RecoveryBlue.copy(alpha = 0.6f),
                            disabledContentColor = RecoveryWhite
                        )
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                color = RecoveryWhite,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = when (stage) {
                                    RecoveryStage.Details ->
                                        kmcStringResource(
                                            LocalizedR.string.kmc_recovery_send_otp
                                        )

                                    RecoveryStage.Otp ->
                                        kmcStringResource(
                                            LocalizedR.string.kmc_recovery_verify
                                        )

                                    RecoveryStage.NewPassword ->
                                        kmcStringResource(
                                            LocalizedR.string.kmc_recovery_reset
                                        )
                                },
                                color = RecoveryWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    TextButton(
                        onClick = onClose,
                        enabled = !busy,
                        modifier = Modifier.align(
                            Alignment.CenterHorizontally
                        )
                    ) {
                        Text(
                            text = kmcStringResource(
                                LocalizedR.string.kmc_cancel
                            ),
                            color = RecoveryGrey
                        )
                    }

                    // Language switches only at Login and
                    // the Home hamburger menu.
                }
            }
        }
    }
}

@Composable
private fun RecoveryInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    keyboardType: KeyboardType,
    placeholder: String = "",
    transformation: VisualTransformation =
        VisualTransformation.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = {
            if (placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    color = RecoveryGrey
                )
            }
        },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(
            color = RecoveryText,
            fontSize = 16.sp
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType
        ),
        visualTransformation = transformation,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = RecoveryText,
            unfocusedTextColor = RecoveryText,
            disabledTextColor = RecoveryGrey,
            errorTextColor = RecoveryText,
            focusedBorderColor = RecoveryDarkBlue,
            unfocusedBorderColor = Color(0xFF777777),
            focusedLabelColor = RecoveryDarkBlue,
            unfocusedLabelColor = RecoveryGrey,
            focusedPlaceholderColor = RecoveryGrey,
            unfocusedPlaceholderColor = RecoveryGrey,
            focusedContainerColor = RecoveryWhite,
            unfocusedContainerColor = RecoveryWhite,
            cursorColor = RecoveryDarkBlue
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

// Previews are static, local and cannot send SMS, access Firebase or reset a password.
@Preview(name = "Recovery · Details · English", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun RecoveryDetailsEnglishPreview() {
    CompositionLocalProvider(LocalKmcLanguage provides "en") {
        RecoveryPreview(RecoveryUiState())
    }
}

@Preview(name = "Recovery · OTP · Gujarati", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun RecoveryOtpGujaratiPreview() {
    CompositionLocalProvider(LocalKmcLanguage provides "gu") {
        RecoveryPreview(
            RecoveryUiState(
                stage = RecoveryStage.Otp,
                maskedMobile = "•••••••321",
                otp = "",
                hasExpiry = true,
                remainingSeconds = 176,
                resendSeconds = 24
            )
        )
    }
}

@Preview(name = "Recovery · New Password · English", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun RecoveryNewPasswordEnglishPreview() {
    CompositionLocalProvider(LocalKmcLanguage provides "en") {
        RecoveryPreview(
            RecoveryUiState(
                stage = RecoveryStage.NewPassword,
                hasExpiry = true,
                remainingSeconds = 121
            )
        )
    }
}

@Composable
private fun RecoveryPreview(state: RecoveryUiState) {
    RecoveryUi(
        state = state,
        onMemberIdChange = {},
        onDobChange = {},
        onMobileChange = {},
        onOtpChange = {},
        onNewPasswordChange = {},
        onConfirmPasswordChange = {},
        onTogglePasswordVisibility = {},
        onResendOtp = {},
        onStartOver = {},
        onPrimaryAction = {},
        onClose = {}
    )
}
