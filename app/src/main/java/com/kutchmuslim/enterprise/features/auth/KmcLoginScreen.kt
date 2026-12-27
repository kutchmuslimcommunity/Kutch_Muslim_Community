package com.kutchmuslim.enterprise.features.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.core.authentication.MemberLoginError
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseCode
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val SupportEmail = "kutchmuslimcommunity@gmail.com"
private const val SupportPhone = "+919925500914"

@Composable
fun KmcLoginScreen(
    onSignedIn: (String) -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onLanguageChange: (String) -> Unit
) {

    val context = LocalContext.current
    val language = LocalKmcLanguage.current
    val isGujarati = language == "gu"

    val preferences = remember(context) {
        context.getSharedPreferences(
            "kmc_member_login",
            Context.MODE_PRIVATE
        )
    }

    val repository = remember {
        MemberLoginRepository()
    }

    val scope = rememberCoroutineScope()

    val savedRememberMe = remember(preferences) {
        preferences.getBoolean("rememberMe", true)
    }

    var rememberMe by rememberSaveable {
        mutableStateOf(savedRememberMe)
    }

    var memberId by rememberSaveable {
        mutableStateOf(
            if (savedRememberMe) {
                preferences.getString("memberId", "").orEmpty()
            } else {
                ""
            }
        )
    }

    // Password is never saved in local preferences.
    var password by remember {
        mutableStateOf("")
    }

    var passwordVisible by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var errorId by remember {
        mutableStateOf<Int?>(null)
    }
    var firebaseErrorCode by remember { mutableStateOf<String?>(null) }

    var pendingActivation by remember { mutableStateOf<MemberLoginResult.ActivationRequired?>(null) }
    var showCensusActivation by remember { mutableStateOf(false) }
    var censusActivationMobile by remember { mutableStateOf("") }

    var showLoginHelp by rememberSaveable {
        mutableStateOf(false)
    }

    // EXISTING FIREBASE LOGIN LOGIC

    fun signIn() {

        if (isLoading) return

        if (!Regex("^[0-9]{8}$").matches(memberId)) {
            errorId = LocalizedR.string.kmc_login_invalid_member_id
            return
        }

        if (password.isEmpty()) {
            errorId = LocalizedR.string.kmc_login_empty_password
            return
        }

        errorId = null
        firebaseErrorCode = null
        isLoading = true

        scope.launch {

            try {

                when (
                    val result = repository.signIn(
                        memberId = memberId,
                        password = password
                    )
                ) {

                    is MemberLoginResult.Success -> {

                        preferences.edit().apply {

                            putBoolean(
                                "rememberMe",
                                rememberMe
                            )

                            if (rememberMe) {
                                putString("memberId", memberId)
                            } else {
                                remove("memberId")
                            }

                        }.apply()

                        password = ""

                        onSignedIn(result.uid)
                    }

                    is MemberLoginResult.Failure -> {
                        firebaseErrorCode = result.firebaseCode
                        // A census-only member has no Firebase email account yet.
                        // If a valid mobile number was used as the initial password,
                        // offer the existing OTP activation flow. The backend, not
                        // the client, determines whether this ID/phone is eligible.
                        if (result.reason == MemberLoginError.INVALID_CREDENTIALS &&
                            Regex("^[6-9][0-9]{9}$").matches(password)
                        ) {
                            censusActivationMobile = password
                            password = ""
                            errorId = null
                            firebaseErrorCode = null
                            showCensusActivation = true
                        } else {
                            errorId = when (result.reason) {

                                MemberLoginError.INVALID_MEMBER_ID ->
                                    LocalizedR.string.kmc_login_invalid_member_id

                                MemberLoginError.EMPTY_PASSWORD ->
                                    LocalizedR.string.kmc_login_empty_password

                                MemberLoginError.INVALID_CREDENTIALS ->
                                    LocalizedR.string.kmc_login_invalid_credentials

                                MemberLoginError.ACCOUNT_DISABLED ->
                                    LocalizedR.string.kmc_login_disabled

                                MemberLoginError.TOO_MANY_REQUESTS ->
                                    LocalizedR.string.kmc_login_throttled

                                MemberLoginError.NETWORK_ERROR ->
                                    LocalizedR.string.kmc_login_network_error

                                MemberLoginError.PROFILE_NOT_VERIFIED ->
                                    LocalizedR.string.kmc_login_profile_error

                                MemberLoginError.VERIFICATION_BACKEND_MISSING ->
                                    LocalizedR.string.kmc_login_backend_missing

                                MemberLoginError.ACTIVATION_UNAVAILABLE ->
                                    LocalizedR.string.kmc_login_activation_unavailable

                                MemberLoginError.APP_CHECK_TOKEN_UNAVAILABLE ->
                                    LocalizedR.string.kmc_login_app_check_unavailable

                                MemberLoginError.AUTH_TOKEN_UNAVAILABLE ->
                                    LocalizedR.string.kmc_login_auth_token_unavailable

                                MemberLoginError.VERIFICATION_REQUEST_REJECTED ->
                                    LocalizedR.string.kmc_login_verification_rejected

                                else ->
                                    LocalizedR.string.kmc_login_generic_error
                            }
                        }
                    }

                    is MemberLoginResult.ActivationRequired -> {
                        pendingActivation = result
                    }

                    MemberLoginResult.MfaRequired -> {
                        errorId = LocalizedR.string.kmc_login_mfa_required
                    }
                }

            } catch (cancel: CancellationException) {
                throw cancel

            } catch (failure: Exception) {

                firebaseErrorCode = kmcFirebaseCode(failure)
                errorId = LocalizedR.string.kmc_login_generic_error

            } finally {

                isLoading = false
            }
        }
    }

    LoginUi(
        memberId = memberId,
        password = password,
        passwordVisible = passwordVisible,
        rememberMe = rememberMe,
        isLoading = isLoading,
        errorId = errorId,
        firebaseErrorCode = firebaseErrorCode,
        isGujarati = isGujarati,
        onMemberIdChange = { entered ->
            memberId = entered.filter { it in '0'..'9' }.take(8)
            errorId = null
            firebaseErrorCode = null
        },
        onPasswordChange = { entered ->
            password = entered
            errorId = null
            firebaseErrorCode = null
        },
        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
        onRememberMeChange = { rememberMe = it },
        onSignIn = { signIn() },
        onForgotPassword = onForgotPassword,
        onLoginHelp = { showLoginHelp = true },
        onRegister = onRegister,
        onLanguageChange = onLanguageChange
    )

    pendingActivation?.let { pending ->
        KmcFirstLoginOtpDialog(
            pending = pending,
            onActivated = { uid ->
                pendingActivation = null
                password = ""
                onSignedIn(uid)
            },
            onCancel = {
                repository.signOut()
                pendingActivation = null
                password = ""
            }
        )
    }

    if (showCensusActivation) {
        KmcCensusActivationDialog(
            initialMemberId = memberId,
            initialMobile = censusActivationMobile,
            onActivated = { uid ->
                showCensusActivation = false
                censusActivationMobile = ""
                password = ""
                onSignedIn(uid)
            },
            onCancel = {
                showCensusActivation = false
                censusActivationMobile = ""
                repository.signOut()
            }
        )
    }

    if (showLoginHelp) {
        val unavailableLabel = if (isGujarati) {
            "આ ઉપકરણમાં યોગ્ય એપ ઉપલબ્ધ નથી."
        } else {
            "No suitable app found on this device."
        }
        val copiedLabel = if (isGujarati) "કૉપી થયું" else "Copied"

        fun openSupportApp(intent: Intent) {
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, unavailableLabel, Toast.LENGTH_SHORT).show()
            }
        }

        LoginSupportUi(
            isGujarati = isGujarati,
            supportEmail = SupportEmail,
            supportPhone = SupportPhone,
            onEmail = {
                val email = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:$SupportEmail")
                    putExtra(Intent.EXTRA_SUBJECT, "Kutch Muslim Community - Login Help")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Hello, I am having trouble logging in. Member ID: " +
                            (memberId.takeIf { it.length == 8 } ?: "Not entered")
                    )
                }
                openSupportApp(email)
            },
            onCall = {
                openSupportApp(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$SupportPhone")))
            },
            onCopy = { value ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                    as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("KMC Support", value))
                Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
            },
            onActivate = {
                showLoginHelp = false
                censusActivationMobile = ""
                showCensusActivation = true
            },
            onDismiss = { showLoginHelp = false }
        )
    }
}
