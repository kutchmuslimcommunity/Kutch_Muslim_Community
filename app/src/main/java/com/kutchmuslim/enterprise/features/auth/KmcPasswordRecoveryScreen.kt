package com.kutchmuslim.enterprise.features.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.KmcApplication
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.kutchmuslim.enterprise.core.authentication.PasswordRecoveryRepository
import com.kutchmuslim.enterprise.core.authentication.PasswordRecoveryTarget
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun Context.findRecoveryActivity(): Activity? {
    var current: Context = this

    while (true) {
        when (current) {
            is Activity -> return current
            is ContextWrapper -> current = current.baseContext
            else -> return null
        }
    }
}

@Composable
fun KmcPasswordRecoveryScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current

    val activity = remember(context) {
        context.findRecoveryActivity()
    }

    val repository = remember {
        KmcApplication.ensureRecoveryApp()
        PasswordRecoveryRepository()
    }

    val otpTransport = remember(repository) { RecoveryOtpCoordinator(repository) }

    val scope = rememberCoroutineScope()
    val alive = remember { AtomicBoolean(true) }

    var stage by remember {
        mutableStateOf(RecoveryStage.Details)
    }
    // Ignore PhoneAuth callbacks from a flow the user already cancelled.
    var flowVersion by remember { mutableIntStateOf(0) }

    var memberId by remember { mutableStateOf("") }
    var dobDigits by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var target by remember {
        mutableStateOf<PasswordRecoveryTarget?>(null)
    }

    var verificationId by remember {
        mutableStateOf<String?>(null)
    }

    var resendToken by remember {
        mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null)
    }

    var automaticCredential by remember {
        mutableStateOf<PhoneAuthCredential?>(null)
    }

    var phoneSessionActive by remember {
        mutableStateOf(false)
    }

    var busy by remember { mutableStateOf(false) }
    var errorId by remember { mutableStateOf<Int?>(null) }
    var errorCode by remember { mutableStateOf<String?>(null) }

    var expiresAt by remember {
        mutableLongStateOf(0L)
    }

    var resendAt by remember {
        mutableLongStateOf(0L)
    }

    var clock by remember {
        mutableLongStateOf(SystemClock.elapsedRealtime())
    }

    val latestPhoneSession by rememberUpdatedState(
        phoneSessionActive
    )

    val successMessage = kmcStringResource(
        LocalizedR.string.kmc_recovery_success
    )

    val resendSeconds = (
            (resendAt - clock + 999L) / 1000L
            ).coerceAtLeast(0L).toInt()

    val remainingSeconds = (
            (expiresAt - clock + 999L) / 1000L
            ).coerceAtLeast(0L).toInt()

    fun clearError() {
        errorId = null
        errorCode = null
    }

    fun showError(error: Throwable) {
        errorId = recoveryErrorResource(error)
        errorCode = recoveryDiagnosticCode(error)
    }

    fun resetFlow() {
        flowVersion += 1
        if (phoneSessionActive) {
            repository.cancelRecovery()
            phoneSessionActive = false
        }

        target = null
        verificationId = null
        resendToken = null
        automaticCredential = null
        otp = ""
        newPassword = ""
        confirmPassword = ""
        expiresAt = 0L
        resendAt = 0L
        stage = RecoveryStage.Details
    }

    DisposableEffect(Unit) {
        alive.set(true)

        onDispose {
            alive.set(false)

            if (latestPhoneSession) {
                repository.cancelRecovery()
            }
        }
    }

    LaunchedEffect(stage, expiresAt) {
        while (
            stage != RecoveryStage.Details &&
            expiresAt > 0L
        ) {
            clock = SystemClock.elapsedRealtime()

            if (clock >= expiresAt && !busy) {
                resetFlow()
                errorId = LocalizedR.string.kmc_recovery_expired
                errorCode = null
                break
            }

            delay(1000L)
        }
    }

    fun close() {
        if (busy) return
        resetFlow()
        onBack()
    }

    fun sendPhoneOtp(
        currentTarget: PasswordRecoveryTarget,
        resending: Boolean
    ) {
        val currentActivity = activity
        val capturedFlowVersion = flowVersion

        if (currentActivity == null) {
            busy = false
            errorId = LocalizedR.string.kmc_recovery_no_activity
            return
        }

        busy = true
        clearError()

        resendAt = SystemClock.elapsedRealtime() + 60_000L

        try {
            otpTransport.send(
                activity = currentActivity,
                target = currentTarget,
                token = if (resending) resendToken else null
            ) { event ->
                if (!alive.get() || capturedFlowVersion != flowVersion ||
                    stage == RecoveryStage.NewPassword) return@send
                when (event) {
                    is RecoveryOtpEvent.CodeSent -> {
                        verificationId = event.id
                        resendToken = event.token
                        stage = RecoveryStage.Otp
                        busy = false
                        clearError()
                    }
                    is RecoveryOtpEvent.AutoVerified -> {
                        automaticCredential = event.credential
                        stage = RecoveryStage.Otp
                        busy = false
                        clearError()
                    }
                    is RecoveryOtpEvent.Failed -> {
                        busy = false
                        showError(event.error)
                    }
                    is RecoveryOtpEvent.TimedOut -> {
                        if (verificationId.isNullOrBlank()) verificationId = event.id
                        stage = RecoveryStage.Otp
                        busy = false
                    }
                }
            }
        } catch (error: Exception) {
            busy = false
            showError(error)
        }
    }

    fun startRecovery() {
        if (busy) return

        val issue = RecoveryInputRules.details(memberId, dobDigits, mobile)
        if (issue != null) {
            errorId = when (issue) {
                RecoveryInputIssue.MEMBER_ID -> LocalizedR.string.kmc_recovery_invalid_id
                RecoveryInputIssue.DOB -> LocalizedR.string.kmc_recovery_invalid_dob
                RecoveryInputIssue.MOBILE -> LocalizedR.string.kmc_recovery_v2_invalid_mobile
                else -> LocalizedR.string.kmc_recovery_generic
            }
            errorCode = null
            return
        }

        busy = true
        clearError()

        scope.launch {
            try {
                val result = repository.initiateRecovery(
                    memberId = memberId,
                    dob = formattedDob(dobDigits),
                    mobile = mobile
                )

                if (!alive.get()) return@launch

                target = result
                verificationId = null
                resendToken = null
                automaticCredential = null

                clock = SystemClock.elapsedRealtime()
                expiresAt = clock +
                        (result.expiresInSeconds * 1000L)

                stage = RecoveryStage.Otp
                sendPhoneOtp(result, resending = false)

            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                if (alive.get()) {
                    busy = false

                    if (error is IllegalArgumentException) {
                        errorId =
                            LocalizedR.string.kmc_recovery_invalid_dob
                        errorCode = null
                    } else {
                        showError(error)
                    }
                }
            }
        }
    }

    fun resendOtp() {
        if (busy || resendSeconds > 0) return

        val currentTarget = target

        if (
            currentTarget == null ||
            expiresAt <= SystemClock.elapsedRealtime()
        ) {
            resetFlow()
            errorId = LocalizedR.string.kmc_recovery_expired
            return
        }

        sendPhoneOtp(currentTarget, resending = true)
    }

    fun verifyOtp() {
        if (busy) return

        val currentTarget = target

        if (
            currentTarget == null ||
            expiresAt <= SystemClock.elapsedRealtime()
        ) {
            resetFlow()
            errorId = LocalizedR.string.kmc_recovery_expired
            return
        }

        val id = verificationId
        val auto = automaticCredential

        val manualCodeIsValid = RecoveryInputRules.canVerifyManualOtp(otp, id)

        if (!manualCodeIsValid && auto == null) {
            errorId = LocalizedR.string.kmc_recovery_invalid_otp
            errorCode = null
            return
        }

        busy = true
        clearError()

        scope.launch {
            try {
                val verified = if (manualCodeIsValid) {
                    repository.verifyOtp(
                        verificationId = id!!,
                        otp = otp,
                        target = currentTarget
                    )
                } else {
                    repository.verifyAutomaticCredential(
                        credential = auto!!,
                        target = currentTarget
                    )
                }

                if (!alive.get()) {
                    if (verified) repository.cancelRecovery()
                    return@launch
                }

                if (verified) {
                    phoneSessionActive = true
                    automaticCredential = null
                    otp = ""
                    stage = RecoveryStage.NewPassword
                } else {
                    errorId = LocalizedR.string.kmc_recovery_invalid_otp
                }

            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                if (alive.get()) showError(error)
            } finally {
                if (alive.get()) busy = false
            }
        }
    }

    fun resetPassword() {
        if (busy) return

        val currentTarget = target

        if (
            currentTarget == null ||
            !phoneSessionActive ||
            expiresAt <= SystemClock.elapsedRealtime()
        ) {
            resetFlow()
            errorId = LocalizedR.string.kmc_recovery_expired
            return
        }

        when (RecoveryInputRules.password(
            newPassword, confirmPassword, currentTarget.memberId, currentTarget.mobile
        )) {
            RecoveryInputIssue.PASSWORD -> {
                errorId = LocalizedR.string.kmc_recovery_v2_password_rules
                errorCode = null
                return
            }
            RecoveryInputIssue.MISMATCH -> {
                errorId = LocalizedR.string.kmc_recovery_mismatch
                errorCode = null
                return
            }
            else -> Unit
        }

        busy = true
        clearError()

        scope.launch {
            try {
                val success = repository.updatePassword(
                    currentTarget,
                    newPassword
                )

                if (!alive.get()) return@launch

                if (success) {
                    phoneSessionActive = false
                    newPassword = ""
                    confirmPassword = ""

                    Toast.makeText(
                        context,
                        successMessage,
                        Toast.LENGTH_LONG
                    ).show()

                    onCompleted()
                } else {
                    errorId = LocalizedR.string.kmc_recovery_generic
                }

            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                if (alive.get()) showError(error)
            } finally {
                if (alive.get()) busy = false
            }
        }
    }

    RecoveryUi(
        state = RecoveryUiState(
            stage = stage,
            memberId = memberId,
            dobDigits = dobDigits,
            mobile = mobile,
            otp = otp,
            newPassword = newPassword,
            confirmPassword = confirmPassword,
            passwordVisible = passwordVisible,
            maskedMobile = target?.maskedMobile.orEmpty(),
            autoCodeAvailable = automaticCredential != null,
            busy = busy,
            hasExpiry = expiresAt > 0L,
            remainingSeconds = remainingSeconds,
            resendSeconds = resendSeconds,
            errorId = errorId,
            errorCode = errorCode
        ),
        onMemberIdChange = { entered ->
            memberId = entered.filter { it in '0'..'9' }.take(8)
            clearError()
        },
        onDobChange = { entered ->
            dobDigits = entered.filter { it in '0'..'9' }.take(8)
            clearError()
        },
        onMobileChange = { entered ->
            mobile = entered.filter { it in '0'..'9' }.take(10)
            clearError()
        },
        onOtpChange = { entered ->
            otp = entered.filter { it in '0'..'9' }.take(6)
            clearError()
        },
        onNewPasswordChange = {
            newPassword = it
            clearError()
        },
        onConfirmPasswordChange = {
            confirmPassword = it
            clearError()
        },
        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
        onResendOtp = { resendOtp() },
        onStartOver = {
            if (!busy) {
                resetFlow()
                clearError()
            }
        },
        onPrimaryAction = {
            when (stage) {
                RecoveryStage.Details -> startRecovery()
                RecoveryStage.Otp -> verifyOtp()
                RecoveryStage.NewPassword -> resetPassword()
            }
        },
        onClose = { close() }
    )
}
