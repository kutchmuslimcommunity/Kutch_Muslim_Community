package com.kutchmuslim.enterprise.features.admin

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.kutchmuslim.enterprise.features.shared.isGujarati
import com.kutchmuslim.enterprise.features.shared.bilingual

private fun Context.adminActivity(): Activity? {
    var current: Context = this
    while (true) {
        when (current) {
            is Activity -> return current
            is ContextWrapper -> current = current.baseContext
            else -> return null
        }
    }
}

/** State and OTP coordinator. The UI remains in AdminRoleUi.kt, Firebase in repositories. */
@Composable
internal fun KmcAdminRoleScreen(uid: String, me: AdminDeskRepository.Assignment,
    visible: List<AdminDeskRepository.Assignment>, onBack: () -> Unit, onHome: () -> Unit
) {
    val gu = isGujarati()
    val activity = LocalContext.current.adminActivity()
    var memberId by remember(uid) { mutableStateOf("") }
    var role by remember(uid, me) { mutableStateOf(if (me.role == "admin") "subadmin" else "admin") }
    var level by remember(uid, me) { mutableStateOf(me.level) }
    var samaj by remember(uid, me) { mutableStateOf(me.samaj) }
    var taluka by remember(uid, me) { mutableStateOf(me.taluka) }
    var village by remember(uid, me) { mutableStateOf(me.village) }
    var queue by remember(uid) { mutableStateOf(emptyList<AdminRoleRepository.Proposal>()) }
    var cursor by remember(uid) { mutableStateOf<String?>(null) }
    var busy by remember(uid) { mutableStateOf(false) }
    var loading by remember(uid) { mutableStateOf(false) }
    var failure by remember(uid) { mutableStateOf(false) }
    var notice by remember(uid) { mutableStateOf("") }
    var selected by remember(uid) { mutableStateOf<AdminRoleRepository.Proposal?>(null) }
    var generation by remember(uid) { mutableIntStateOf(0) }

    var challenge by remember(uid) { mutableStateOf<AdminOtpStepUpRepository.Challenge?>(null) }
    var verificationId by remember(uid) { mutableStateOf("") }
    var otp by remember(uid) { mutableStateOf("") }
    var otpBusy by remember(uid) { mutableStateOf(false) }
    var proofAction by remember(uid) {
        mutableStateOf<((AdminOtpStepUpRepository.Proof) -> Unit)?>(null)
    }
    var otpGeneration by remember(uid) { mutableIntStateOf(0) }

    fun dismissOtp() {
        otpGeneration++
        AdminOtpStepUpRepository.cancel()
        challenge = null
        verificationId = ""
        otp = ""
        otpBusy = false
        proofAction = null
        busy = false
    }
    DisposableEffect(uid) {
        onDispose { AdminOtpStepUpRepository.cancel() }
    }

    fun load(refresh: Boolean) {
        if (loading && !refresh) return
        if (refresh) { queue = emptyList(); cursor = null }
        val id = ++generation
        loading = true
        AdminRoleRepository.pending(uid, cursor) { page, ok ->
            if (id == generation) {
                loading = false; failure = !ok
                if (page != null) {
                    queue = (queue + page.rows).distinctBy { it.requestId }
                    cursor = page.cursor
                }
            }
        }
    }
    LaunchedEffect(uid) { load(true) }

    fun finishOtp(credential: PhoneAuthCredential) {
        val c = challenge ?: return
        if (otpBusy && verificationId.isNotEmpty()) return
        val seq = otpGeneration
        otpBusy = true
        AdminOtpStepUpRepository.verify(uid, c, credential) { proof ->
            if (seq != otpGeneration) return@verify
            val operation = proofAction
            dismissOtp()
            if (proof == null || operation == null) {
                notice = bilingual(gu, "OTP verification failed; start again.",
                    "OTP ચકાસણી નિષ્ફળ; ફરી શરૂ કરો.")
            } else {
                operation(proof)
            }
        }
    }

    fun startStepUp(action: String, after: (AdminOtpStepUpRepository.Proof) -> Unit) {
        if (busy || challenge != null) return
        if (activity == null) {
            notice = bilingual(gu, "Phone verification needs an Android activity.",
                "ફોન ચકાસણી માટે Android એક્ટિવિટી જરૂરી છે.")
            return
        }
        busy = true
        otpBusy = true
        notice = ""
        val seq = ++otpGeneration
        AdminOtpStepUpRepository.begin(uid, action) { created ->
            if (seq != otpGeneration) return@begin
            if (created == null) {
                dismissOtp()
                notice = bilingual(gu, "Link your verified phone to Firebase Auth and check staging access.",
                    "ચકાસાયેલ ફોન Firebase Auth સાથે જોડો અને સ્ટેજિંગ પ્રવેશ તપાસો.")
                return@begin
            }
            challenge = created
            proofAction = after
            try {
                val sent = AdminOtpStepUpRepository.sendCode(activity, uid,
                    object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                        override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                            if (seq == otpGeneration) { verificationId = id; otpBusy = false }
                        }
                        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                            if (seq == otpGeneration) {
                                otpBusy = false
                                finishOtp(credential)
                            }
                        }
                        override fun onVerificationFailed(error: FirebaseException) {
                            if (seq == otpGeneration) {
                                dismissOtp()
                                notice = bilingual(gu, "Unable to send or verify OTP.",
                                    "OTP મોકલી અથવા ચકાસી શક્યા નથી.")
                            }
                        }
                    })
                if (!sent) {
                    dismissOtp()
                    notice = bilingual(gu, "Verified phone is unavailable.", "ચકાસાયેલ ફોન ઉપલબ્ધ નથી.")
                }
            } catch (_: Exception) {
                dismissOtp()
                notice = bilingual(gu, "Could not start phone verification.", "ફોન ચકાસણી શરૂ થઈ નથી.")
            }
        }
    }

    fun request(kind: String, target: AdminDeskRepository.Assignment? = null) {
        val chosenLevel = target?.level ?: level
        val chosenMember = target?.memberId ?: memberId
        val chosenRole = target?.role ?: role
        val chosenSamaj = target?.samaj ?: if (chosenLevel == "community") "" else samaj.trim()
        val chosenTaluka = target?.taluka ?: if (chosenLevel in setOf("community", "samaj")) "" else taluka.trim()
        val chosenVillage = target?.village ?: if (chosenLevel != "village") "" else village.trim()
        startStepUp("propose") { proof ->
            busy = true
            AdminRoleRepository.propose(uid, kind, chosenMember, chosenRole, chosenLevel,
                chosenSamaj, chosenTaluka, chosenVillage, proof) { ok ->
                busy = false
                notice = if (ok) bilingual(gu, "Submitted for independent approval", "સ્વતંત્ર મંજૂરી માટે મોકલ્યું")
                    else bilingual(gu, "Request rejected; refresh scope or OTP.", "વિનંતી નકારી; વિસ્તાર અથવા OTP ફરી તપાસો.")
                if (ok) { memberId = ""; load(true) }
            }
        }
    }

    AdminRoleUi(gu, me, visible, memberId, role, level, samaj, taluka, village,
        queue, cursor != null, busy, loading, failure, notice,
        onMemberId = { memberId = it.filter(Char::isDigit).take(8) },
        onRole = { role = it }, onLevel = { level = it },
        onSamaj = { samaj = it }, onTaluka = { taluka = it }, onVillage = { village = it },
        onGrant = { request("grant") }, onRevoke = { request("revoke", it) },
        onRefresh = { load(true) }, onMore = { load(false) },
        onReview = { selected = it },
        onBack = { dismissOtp(); onBack() }, onHome = { dismissOtp(); onHome() })

    selected?.let { p ->
        AdminRoleDecisionUi(gu, p, busy, onDismiss = { selected = null }) { approve ->
            selected = null
            startStepUp("decide") { proof ->
                busy = true
                AdminRoleRepository.decide(uid, p.requestId, approve, proof) { ok, status ->
                    busy = false
                    notice = if (ok) bilingual(gu, "Decision recorded: $status", "નિર્ણય નોંધાયો: $status")
                        else bilingual(gu, "Decision failed; refresh authorization and OTP.",
                            "નિર્ણય નિષ્ફળ; અધિકાર અને OTP ફરી તપાસો.")
                    if (ok) load(true)
                }
            }
        }
    }
    challenge?.let { _ ->
        AlertDialog(
            onDismissRequest = { if (!otpBusy) dismissOtp() },
            title = { Text(bilingual(gu, "Admin phone verification", "એડમિન ફોન ચકાસણી")) },
            text = {
                Column {
                    Text(bilingual(gu,
                        "Enter the SMS OTP for your verified linked phone. Each admin change needs a fresh OTP.",
                        "ચકાસાયેલ જોડાયેલા ફોનનો SMS OTP દાખલ કરો. દરેક એડમિન ફેરફાર માટે નવો OTP જરૂરી છે."))
                    OutlinedTextField(
                        value = otp, onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        label = { Text("OTP") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        enabled = !otpBusy
                    )
                    if (otpBusy) CircularProgressIndicator(Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = !otpBusy && otp.length == 6 && verificationId.isNotBlank(),
                    onClick = {
                        finishOtp(PhoneAuthProvider.getCredential(verificationId, otp))
                    }) { Text(bilingual(gu, "Verify & continue", "ચકાસો અને આગળ વધો")) }
            },
            dismissButton = {
                TextButton(enabled = !otpBusy, onClick = ::dismissOtp) {
                    Text(bilingual(gu, "Cancel", "રદ કરો"))
                }
            }
        )
    }
}
