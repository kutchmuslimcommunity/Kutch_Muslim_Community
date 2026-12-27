
package com.kutchmuslim.enterprise.features.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.google.firebase.FirebaseException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.authentication.MemberPhoneActivation
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.shared.KmcErrorNotice
import com.kutchmuslim.enterprise.features.shared.kmcErrorNotice
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseErrorNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val OTP_LOG_TAG = "KMCFirstLoginOTP"
private val MOBILE_PATTERN = Regex("^[6-9][0-9]{9}$")

private fun findOtpActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findOtpActivity(context.baseContext)
    else -> null
}

/**
 * First-login OTP screen.
 *
 * Preserves the existing Firebase email/password UID.
 * Phone verification is linked, never signed in as a new UID.
 */
@Composable
internal fun KmcFirstLoginOtpDialog(
    pending: MemberLoginResult.ActivationRequired,
    onActivated: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) {
        findOtpActivity(context)
    }

    val gujarati = LocalKmcLanguage.current == "gu"
    val coordinator = remember { MemberPhoneActivation() }
    val scope = rememberCoroutineScope()

    var enteredMobile by remember(pending.uid) {
        mutableStateOf(pending.mobilePrefill)
    }

    var challenge by remember(pending.uid) {
        mutableStateOf<MemberPhoneActivation.Challenge?>(null)
    }

    var resendToken by remember(pending.uid) {
        mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null)
    }

    var code by remember(pending.uid) {
        mutableStateOf("")
    }

    var busy by remember(pending.uid) {
        mutableStateOf(false)
    }

    var error by remember(pending.uid) {
        mutableStateOf<KmcErrorNotice?>(null)
    }

    var secondsToResend by remember(pending.uid) {
        mutableIntStateOf(0)
    }

    fun submitCredential(credential: PhoneAuthCredential) {
        if (busy) return

        busy = true
        error = null

        scope.launch {
            try {
                coordinator.verifyAndActivate(
                    pending.uid,
                    pending.memberId,
                    enteredMobile,
                    credential
                )

                onActivated(pending.uid)

            } catch (cancel: CancellationException) {
                throw cancel

            } catch (exception: Exception) {
                error = kmcFirebaseErrorNotice(exception, "OTP_VERIFY")
                Log.w(OTP_LOG_TAG, "OTP_ACTIVATION_FAILED code=${error?.code ?: "UNKNOWN"}")

            } finally {
                busy = false
            }
        }
    }

    fun requestOtp(forceResend: Boolean) {
        if (busy || (forceResend && secondsToResend > 0)) {
            return
        }

        if (!MOBILE_PATTERN.matches(enteredMobile)) {
            error = kmcErrorNotice("OTP_SEND", "ERROR_INVALID_PHONE_NUMBER")
            return
        }

        val host = activity

        if (host == null) {
            error = kmcErrorNotice("OTP_SEND", "ACTIVITY_UNAVAILABLE")
            return
        }

        error = null
        busy = true
        challenge = null
        code = ""

        try {
            coordinator.sendOtp(
                activity = host,
                expectedUid = pending.uid,
                registeredMobile = enteredMobile,

                onEvent = { event ->
                    when (event) {
                        is MemberPhoneActivation.Event.CodeSent -> {
                            challenge = event.challenge
                            resendToken = event.challenge.resendToken
                            secondsToResend = 60
                            busy = false
                        }

                        is MemberPhoneActivation.Event.AutomaticVerification -> {
                            busy = false
                            submitCredential(event.credential)
                        }

                        is MemberPhoneActivation.Event.Failed -> {
                            challenge = null
                            resendToken = null
                            secondsToResend = 0
                            busy = false

                            error = kmcFirebaseErrorNotice(event.exception, "OTP_SEND")
                            Log.w(OTP_LOG_TAG, "OTP_SEND_FAILED code=${error?.code ?: "UNKNOWN"}")
                        }
                    }
                },

                resendToken = if (forceResend) {
                    resendToken
                } else {
                    null
                }
            )

        } catch (exception: Exception) {
            Log.w(
                OTP_LOG_TAG,
                "Could not start OTP: ${exception.javaClass.simpleName}"
            )

            busy = false
            challenge = null
            resendToken = null
            secondsToResend = 0

            error = kmcFirebaseErrorNotice(exception, "OTP_SEND")
        }
    }

    LaunchedEffect(secondsToResend) {
        if (secondsToResend > 0) {
            delay(1000)
            secondsToResend -= 1
        }
    }

    AlertDialog(
        onDismissRequest = {
            // Pending authentication must be cancelled explicitly.
        },

        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),

        title = {
            Text(
                if (gujarati) {
                    "પ્રથમ લૉગિન ચકાસણી"
                } else {
                    "Verify your first login"
                }
            )
        },

        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (gujarati) {
                        "નોંધાયેલા મોબાઇલ પર એક વખત OTP ચકાસો. " +
                                "પછી સભ્ય ID અને પાસવર્ડથી લૉગિન કરો."
                    } else {
                        "Verify your registered mobile once. " +
                                "Future logins use Member ID and password."
                    }
                )

                OutlinedTextField(
                    value = enteredMobile,

                    onValueChange = {
                        enteredMobile = it.filter(Char::isDigit).take(10)
                        error = null
                    },

                    label = {
                        Text(
                            if (gujarati) {
                                "નોંધાયેલો મોબાઇલ નંબર"
                            } else {
                                "Registered mobile number"
                            }
                        )
                    },

                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone
                    ),

                    enabled = !busy && challenge == null,
                    modifier = Modifier.fillMaxWidth()
                )

                if (challenge == null) {
                    Button(
                        onClick = {
                            requestOtp(false)
                        },

                        enabled = !busy &&
                                MOBILE_PATTERN.matches(enteredMobile)
                    ) {
                        Text(
                            if (gujarati) "OTP મોકલો" else "Send OTP"
                        )
                    }
                }

                OutlinedTextField(
                    value = code,

                    onValueChange = {
                        code = it.filter(Char::isDigit).take(6)
                    },

                    label = {
                        Text(
                            if (gujarati) {
                                "6 અંકનો OTP"
                            } else {
                                "6-digit OTP"
                            }
                        )
                    },

                    singleLine = true,

                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword
                    ),

                    enabled = !busy && challenge != null,
                    modifier = Modifier.fillMaxWidth()
                )

                if (challenge == null && !busy) {
                    Text(
                        if (gujarati) {
                            "OTP મોકલ્યા પછી ચકાસો બટન સક્રિય થશે."
                        } else {
                            "Verify becomes available after Firebase " +
                                    "successfully sends an OTP."
                        }
                    )
                }

                if (busy) {
                    CircularProgressIndicator()
                }

                if (error != null) {
                    Text(error!!.text(if (gujarati) "gu" else "en"))
                }

                if (challenge != null) {
                    TextButton(
                        onClick = {
                            requestOtp(true)
                        },

                        enabled = !busy && secondsToResend == 0
                    ) {
                        Text(
                            if (secondsToResend > 0) {
                                if (gujarati) {
                                    "ફરી મોકલો (${secondsToResend}s)"
                                } else {
                                    "Resend in ${secondsToResend}s"
                                }
                            } else {
                                if (gujarati) {
                                    "OTP ફરી મોકલો"
                                } else {
                                    "Resend OTP"
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
            }
        },

        confirmButton = {
            Button(
                onClick = {
                    val current = challenge ?: return@Button

                    try {
                        submitCredential(
                            coordinator.otpCredential(current, code)
                        )
                    } catch (_: IllegalArgumentException) {
                        error = kmcErrorNotice("OTP_VERIFY", "INPUT_INVALID_OTP")
                    }
                },

                enabled = !busy &&
                        challenge != null &&
                        code.length == 6
            ) {
                Text(
                    if (gujarati) "ચકાસો" else "Verify"
                )
            }
        },

        dismissButton = {
            TextButton(
                onClick = onCancel,
                enabled = !busy
            ) {
                Text(
                    if (gujarati) "રદ કરો" else "Cancel"
                )
            }
        }
    )
}
