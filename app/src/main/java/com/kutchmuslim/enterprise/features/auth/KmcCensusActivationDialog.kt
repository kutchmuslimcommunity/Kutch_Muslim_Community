package com.kutchmuslim.enterprise.features.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.kutchmuslim.enterprise.core.authentication.ApprovedCensusActivation
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.shared.KmcErrorNotice
import com.kutchmuslim.enterprise.features.shared.kmcErrorNotice
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseErrorNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun activationActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> activationActivity(context.baseContext)
    else -> null
}

/** Opens from the existing Login Help dialog, leaving Login layout unchanged. */
@Composable
internal fun KmcCensusActivationDialog(
    initialMemberId: String,
    initialMobile: String = "",
    onActivated: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { activationActivity(context) }
    val gujarati = LocalKmcLanguage.current == "gu"
    val activation = remember { ApprovedCensusActivation() }
    val scope = rememberCoroutineScope()
    var memberId by remember { mutableStateOf(initialMemberId) }
    var mobile by remember(initialMobile) { mutableStateOf(initialMobile) }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf<ApprovedCensusActivation.Challenge?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var busy by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<KmcErrorNotice?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }

    fun verify(credential: PhoneAuthCredential) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val uid = activation.verifyAndActivate(memberId, mobile, credential)
                onActivated(uid)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                val activationFailure = failure as? ApprovedCensusActivation.ActivationFailure
                error = if (activationFailure != null) {
                    kmcErrorNotice("ACTIVATION", activationFailure.code, activationFailure.stage)
                } else kmcFirebaseErrorNotice(failure, "ACTIVATION")
            } finally {
                busy = false
            }
        }
    }

    fun requestOtp(forceResend: Boolean) {
        if (busy || (forceResend && cooldown > 0)) return
        if (!Regex("^[0-9]{8}$").matches(memberId) || memberId == "10527658" ||
            !Regex("^[6-9][0-9]{9}$").matches(mobile)) {
            error = kmcErrorNotice("OTP_SEND", "INPUT_INVALID_MEMBER_MOBILE")
            return
        }
        val host = activity
        if (host == null) {
            error = kmcErrorNotice("OTP_SEND", "ACTIVITY_UNAVAILABLE")
            return
        }
        attempted = true
        busy = true
        error = null
        try {
            activation.sendOtp(host, mobile, { event ->
                when (event) {
                    is ApprovedCensusActivation.Event.CodeSent -> {
                        challenge = event.challenge
                        resendToken = event.challenge.resendToken
                        cooldown = 60
                        busy = false
                    }
                    is ApprovedCensusActivation.Event.AutomaticVerification -> {
                        busy = false
                        verify(event.credential)
                    }
                    is ApprovedCensusActivation.Event.Failed -> {
                        busy = false
                        error = kmcFirebaseErrorNotice(event.cause, "OTP_SEND")
                        android.util.Log.w("KMCActivation", "OTP_SEND_FAILED code=${error?.code ?: "UNKNOWN"}")
                    }
                }
            }, if (forceResend) resendToken else null)
        } catch (failure: Exception) {
            busy = false
            error = kmcFirebaseErrorNotice(failure, "OTP_SEND")
        }
    }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(if (gujarati) "પ્રથમ વખત ખાતું સક્રિય કરો" else "Activate your account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (gujarati)
                    "નોંધણી મંજૂર થયા પછી તમારા નોંધાયેલા મોબાઇલ પર એક વખત OTP ચકાસો. પછી સભ્ય ID અને પાસવર્ડથી લૉગિન કરો."
                else "After your registration is approved, verify your registered mobile once. Future logins need only Member ID and password.")
                OutlinedTextField(
                    value = memberId,
                    onValueChange = { memberId = it.filter(Char::isDigit).take(8) },
                    label = { Text(if (gujarati) "સભ્ય ID" else "Member ID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, enabled = !busy && !attempted, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter(Char::isDigit).take(10) },
                    label = { Text(if (gujarati) "નોંધાયેલો મોબાઇલ" else "Registered mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true, enabled = !busy && !attempted, modifier = Modifier.fillMaxWidth()
                )
                if (!attempted) {
                    Button(onClick = { requestOtp(false) }, enabled = !busy) {
                        Text(if (gujarati) "OTP મોકલો" else "Send OTP")
                    }
                } else {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.filter(Char::isDigit).take(6) },
                        label = { Text(if (gujarati) "6 અંકનો OTP" else "6-digit OTP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { requestOtp(true) }, enabled = !busy && cooldown == 0) {
                        Text(if (cooldown > 0) {
                            if (gujarati) "ફરી મોકલો (${cooldown}s)" else "Resend in ${cooldown}s"
                        } else if (gujarati) "OTP ફરી મોકલો" else "Resend OTP")
                    }
                }
                if (busy) CircularProgressIndicator()
                error?.let { Text(it.text(if (gujarati) "gu" else "en")) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val current = challenge ?: return@Button
                try { verify(activation.credential(current, code)) }
                catch (_: IllegalArgumentException) {
                    error = kmcErrorNotice("OTP_VERIFY", "INPUT_INVALID_OTP")
                }
            }, enabled = !busy && challenge != null && code.length == 6) {
                Text(if (gujarati) "ચકાસો" else "Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !busy) {
                Text(if (gujarati) "રદ કરો" else "Cancel")
            }
        }
    )
}
