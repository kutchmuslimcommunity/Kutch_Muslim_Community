package com.kutchmuslim.enterprise.features.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR

private val Brand = Color(0xFF3F51B5)
private val DeepPurple = Color(0xFF5E35B1)
private val White = Color.White
private val InputGrey = Color(0xFFE0E0E0)
private val TextGrey = Color(0xFF616161)
private val HintGrey = Color(0xFFBDBDBD)
private val ErrorRed = Color(0xFFD32F2F)
private val LoginFont = FontFamily.SansSerif

/**
 * Pure login presentation: no Firebase, shared preferences, navigation, or Android intents.
 * Screen-owned callbacks allow future redesigns without changing authentication behavior.
 * This file preserves the finalized login layout and responsive breakpoints.
 */
@Composable
internal fun LoginUi(
    memberId: String,
    password: String,
    passwordVisible: Boolean,
    rememberMe: Boolean,
    isLoading: Boolean,
    errorId: Int?,
    firebaseErrorCode: String? = null,
    isGujarati: Boolean,
    onMemberIdChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onRememberMeChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onForgotPassword: () -> Unit,
    onLoginHelp: () -> Unit,
    onRegister: () -> Unit,
    onLanguageChange: (String) -> Unit
) {
    // RESPONSIVE LOGIN LAYOUT

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Brand.copy(alpha = 0.90f),
                        Brand,
                        DeepPurple
                    )
                )
            )
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {

        // Measure the usable screen area, not the physical
        // screen size. This also adapts when the keyboard opens.

        val availableHeight = maxHeight
        val availableWidth = maxWidth

        val compact = availableHeight < 800.dp
        val tight = availableHeight < 700.dp
        val extraTight = availableHeight < 610.dp

        val narrow = availableWidth < 360.dp

        // Adaptive card dimensions

        val horizontalCardPadding = when {
            extraTight -> 12.dp
            tight -> 14.dp
            compact -> 16.dp
            else -> 24.dp
        }

        val verticalCardPadding = when {
            extraTight -> 10.dp
            tight -> 12.dp
            compact -> 16.dp
            else -> 24.dp
        }

        // Preserve the full map without cropping.

        val mapWidth = when {
            extraTight -> 115.dp
            tight -> 145.dp
            compact -> 165.dp
            else -> 180.dp
        }

        val mapHeight = when {
            extraTight -> 56.dp
            tight -> 74.dp
            compact -> 94.dp
            else -> 130.dp
        }

        // Adaptive spacing

        val mapTitleGap = when {
            extraTight -> 4.dp
            tight -> 6.dp
            compact -> 10.dp
            else -> 16.dp
        }

        val titleTaglineGap = if (compact) 2.dp else 4.dp

        val inputTopGap = when {
            extraTight -> 6.dp
            tight -> 8.dp
            compact -> 14.dp
            else -> 24.dp
        }

        val fieldGap = when {
            extraTight -> 6.dp
            tight -> 8.dp
            compact -> 12.dp
            else -> 16.dp
        }

        val signInGap = when {
            extraTight -> 6.dp
            tight -> 10.dp
            compact -> 16.dp
            else -> 24.dp
        }

        val languageGap = when {
            extraTight -> 2.dp
            tight -> 4.dp
            compact -> 8.dp
            else -> 16.dp
        }

        val footerGap = when {
            extraTight -> 4.dp
            tight -> 6.dp
            compact -> 12.dp
            else -> 20.dp
        }

        val headingFontSize = when {
            narrow -> 18.sp
            extraTight -> 19.sp
            compact -> 20.sp
            else -> 22.sp
        }

        val taglineFontSize = if (compact) 13.sp else 14.sp

        val actionFontSize = if (compact) 13.sp else 14.sp

        val footerFontSize = when {
            extraTight -> 10.sp
            tight -> 11.sp
            else -> 12.sp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (narrow) 8.dp else 16.dp,
                    vertical = if (compact) 4.dp else 12.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Surface(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                color = White,
                shape = RoundedCornerShape(
                    if (compact) 20.dp else 24.dp
                ),
                shadowElevation = if (compact) 6.dp else 10.dp
            ) {

                Column(
                    modifier = Modifier.padding(
                        horizontal = horizontalCardPadding,
                        vertical = verticalCardPadding
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    // FULL KUTCH MAP

                    Image(
                        painter = painterResource(
                            R.drawable.kmc_login_logo
                        ),
                        contentDescription = kmcStringResource(
                            LocalizedR.string.kmc_app_name
                        ),
                        modifier = Modifier
                            .width(mapWidth)
                            .height(mapHeight),
                        contentScale = ContentScale.Fit
                    )

                    Spacer(Modifier.height(mapTitleGap))

                    // BRAND NAME

                    Text(
                        text = kmcStringResource(
                            LocalizedR.string.kmc_login_brand_name
                        ),
                        fontFamily = LoginFont,
                        fontSize = headingFontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (compact) 0.sp else 0.5.sp,
                        color = Brand,
                        textAlign = TextAlign.Center,
                        lineHeight = if (compact) 24.sp else 28.sp
                    )

                    Spacer(Modifier.height(titleTaglineGap))

                    // TAGLINE

                    Text(
                        text = kmcStringResource(
                            LocalizedR.string.kmc_login_tagline
                        ),
                        fontFamily = LoginFont,
                        fontSize = taglineFontSize,
                        fontStyle = FontStyle.Italic,
                        color = Brand,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(inputTopGap))

                    val inputColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextGrey,
                        unfocusedTextColor = TextGrey,
                        focusedBorderColor = Brand,
                        unfocusedBorderColor = InputGrey,
                        focusedLabelColor = TextGrey,
                        unfocusedLabelColor = TextGrey,
                        cursorColor = Brand,
                        focusedContainerColor = White,
                        unfocusedContainerColor = White
                    )

                    // MEMBER ID

                    OutlinedTextField(
                        value = memberId,
                        onValueChange = {

                            onMemberIdChange(it)
                        },
                        label = {
                            Text(
                                kmcStringResource(
                                    LocalizedR.string.kmc_member_id
                                )
                            )
                        },
                        placeholder = {
                            Text(
                                text = kmcStringResource(
                                    LocalizedR.string.kmc_login_member_hint
                                ),
                                color = HintGrey,
                                fontSize = if (narrow) 12.sp else 14.sp,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    R.drawable.ic_kmc_login_user
                                ),
                                contentDescription = null,
                                tint = Brand,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = inputColors,
                        textStyle = TextStyle(
                            fontFamily = LoginFont,
                            fontSize = 16.sp,
                            color = TextGrey
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(fieldGap))

                    // PASSWORD

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            onPasswordChange(it)
                        },
                        label = {
                            Text(
                                kmcStringResource(
                                    LocalizedR.string.kmc_password
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    R.drawable.ic_kmc_login_lock
                                ),
                                contentDescription = null,
                                tint = Brand,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    onTogglePasswordVisibility()
                                },
                                enabled = !isLoading
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (passwordVisible) {
                                            R.drawable.ic_kmc_login_eye
                                        } else {
                                            R.drawable.ic_kmc_login_eye_off
                                        }
                                    ),
                                    contentDescription = kmcStringResource(
                                        if (passwordVisible) {
                                            LocalizedR.string.kmc_hide_password
                                        } else {
                                            LocalizedR.string.kmc_show_password
                                        }
                                    ),
                                    tint = Color(0xFF42454E)
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        enabled = !isLoading,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = inputColors,
                        textStyle = TextStyle(
                            fontFamily = LoginFont,
                            fontSize = 16.sp,
                            color = TextGrey
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onSignIn()
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // FORGOT PASSWORD

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        TextButton(
                            onClick = onForgotPassword,
                            enabled = !isLoading,
                            contentPadding = PaddingValues(
                                horizontal = 4.dp,
                                vertical = 0.dp
                            )
                        ) {
                            Text(
                                text = kmcStringResource(
                                    LocalizedR.string.kmc_forgot_password
                                ),
                                fontFamily = LoginFont,
                                fontSize = actionFontSize,
                                fontWeight = FontWeight.SemiBold,
                                color = Brand
                            )
                        }
                    }

                    // REMEMBER ME

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Checkbox(
                            checked = rememberMe,
                            onCheckedChange = {
                                onRememberMeChange(it)
                            },
                            enabled = !isLoading,
                            colors = CheckboxDefaults.colors(
                                checkedColor = Brand,
                                uncheckedColor = TextGrey
                            )
                        )

                        Text(
                            text = kmcStringResource(
                                LocalizedR.string.kmc_remember_me
                            ),
                            fontFamily = LoginFont,
                            color = TextGrey,
                            fontSize = actionFontSize
                        )
                    }

                    // LOGIN ERRORS

                    if (errorId != null) {

                        Text(
                            text = kmcStringResource(errorId!!),
                            color = ErrorRed,
                            fontSize = 13.sp,
                            fontFamily = LoginFont,
                            textAlign = TextAlign.Center
                        )
                    }

                    firebaseErrorCode?.let { diagnostic ->
                        Text(
                            text = if (isGujarati) "Firebase ભૂલ કોડ: $diagnostic"
                                   else "Firebase error code: $diagnostic",
                            color = ErrorRed,
                            fontSize = 12.sp,
                            fontFamily = LoginFont,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(signInGap))

                    // SIGN IN BUTTON

                    Button(
                        onClick = {
                            onSignIn()
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                min = if (compact) 48.dp else 50.dp
                            ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(
                            horizontal = 12.dp,
                            vertical = if (compact) 10.dp else 16.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Brand,
                            contentColor = White,
                            disabledContainerColor = Brand.copy(
                                alpha = 0.55f
                            ),
                            disabledContentColor = White
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 2.dp
                        )
                    ) {

                        if (isLoading) {

                            CircularProgressIndicator(
                                color = White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )

                        } else {

                            Text(
                                text = kmcStringResource(
                                    LocalizedR.string.kmc_login_sign_in
                                ),
                                fontFamily = LoginFont,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // LOGIN HELP — shows support contacts without leaving the app.

                    TextButton(
                        enabled = !isLoading,
                        onClick = onLoginHelp,
                        contentPadding = PaddingValues(
                            horizontal = 4.dp,
                            vertical = 0.dp
                        )
                    ) {
                        Text(
                            text = if (isGujarati) {
                                "લોગિન કરવામાં મુશ્કેલી છે? અહીં ક્લિક કરો"
                            } else {
                                "Having trouble with login? Click here"
                            },
                            fontFamily = LoginFont,
                            fontSize = actionFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = Brand,
                            textAlign = TextAlign.Center
                        )
                    }

                    // REGISTRATION

                    val newMemberText = kmcStringResource(
                        LocalizedR.string.kmc_login_new_member
                    )

                    val registerHereText = kmcStringResource(
                        LocalizedR.string.kmc_login_register_here
                    )

                    TextButton(
                        onClick = onRegister,
                        enabled = !isLoading,
                        contentPadding = PaddingValues(
                            horizontal = 4.dp,
                            vertical = 0.dp
                        )
                    ) {
                        Text(
                            text = buildAnnotatedString {

                                withStyle(
                                    SpanStyle(
                                        color = TextGrey,
                                        fontWeight = FontWeight.Normal
                                    )
                                ) {
                                    append(newMemberText)
                                }

                                append(" ")

                                withStyle(
                                    SpanStyle(
                                        color = Brand,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                ) {
                                    append(registerHereText)
                                }

                            },
                            fontFamily = LoginFont,
                            fontSize = actionFontSize,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(languageGap))

                    // INSTANT LANGUAGE SWITCH

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(
                            if (compact) 10.dp else 16.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        KmcLanguageButton(
                            label = "English",
                            selected = !isGujarati,
                            enabled = !isLoading,
                            compact = compact,
                            onClick = {
                                onLanguageChange("en")
                            }
                        )

                        KmcLanguageButton(
                            label = "ગુજરાતી",
                            selected = isGujarati,
                            enabled = !isLoading,
                            compact = compact,
                            onClick = {
                                onLanguageChange("gu")
                            }
                        )
                    }

                    Spacer(Modifier.height(footerGap))

                    // FOUNDER FOOTER

                    Text(
                        text = kmcStringResource(
                            LocalizedR.string.kmc_login_founder
                        ),
                        fontFamily = LoginFont,
                        fontSize = footerFontSize,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFF757575),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

}

@Composable
private fun KmcLanguageButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(
            horizontal = if (compact) 12.dp else 16.dp,
            vertical = if (compact) 6.dp else 8.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) {
                Brand
            } else {
                Color(0xFFEEEEEE)
            },
            contentColor = if (selected) {
                White
            } else {
                Color(0xFF616161)
            }
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp
        )
    ) {

        Text(
            text = label,
            fontFamily = LoginFont,
            fontSize = if (compact) 13.sp else 14.sp,
            fontWeight = if (selected) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            }
        )
    }
}
// Previews render without creating a Firebase user or issuing any network request.
@Preview(name = "Login · English · Compact Phone", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LoginEnglishPreview() {
    CompositionLocalProvider(LocalKmcLanguage provides "en") {
        LoginUiPreviewContent(isGujarati = false)
    }
}

@Preview(name = "Login · Gujarati · Compact Phone", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LoginGujaratiPreview() {
    CompositionLocalProvider(LocalKmcLanguage provides "gu") {
        LoginUiPreviewContent(isGujarati = true)
    }
}

@Composable
private fun LoginUiPreviewContent(isGujarati: Boolean) {
    LoginUi(
        memberId = "",
        password = "",
        passwordVisible = false,
        rememberMe = true,
        isLoading = false,
        errorId = null,
        isGujarati = isGujarati,
        onMemberIdChange = {},
        onPasswordChange = {},
        onTogglePasswordVisibility = {},
        onRememberMeChange = {},
        onSignIn = {},
        onForgotPassword = {},
        onLoginHelp = {},
        onRegister = {},
        onLanguageChange = {}
    )
}
