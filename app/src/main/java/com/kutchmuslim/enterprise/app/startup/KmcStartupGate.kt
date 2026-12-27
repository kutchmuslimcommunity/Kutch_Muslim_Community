package com.kutchmuslim.enterprise.app.startup

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.authentication.MemberLoginError
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.home.CommunityFilters
import com.kutchmuslim.enterprise.features.home.HomeOfflineCache
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** No feature navigation, Firestore listeners, GPS, private data or mutation entry points here. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun KmcStartupGate(
    uid: String, repository: MemberLoginRepository, store: OfflineHomeLeaseStore,
    onVerified: (String) -> Unit, onSignOut: () -> Unit, modifier: Modifier = Modifier
) {
    val app = LocalContext.current.applicationContext
    val gu = LocalKmcLanguage.current == "gu"
    fun t(en: String, gj: String) = if (gu) gj else en
    val online by remember(app) { StartupConnectivity.observe(app) }.collectAsState(initial = false)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.STARTED)
    var retry by remember(uid) { mutableIntStateOf(0) }
    var total by remember(uid) { mutableStateOf<Long?>(null) }
    var allowed by remember(uid) { mutableStateOf(false) }
    var checking by remember(uid) { mutableStateOf(false) }
    var failed by remember(uid) { mutableStateOf(false) }
    var denied by remember(uid) { mutableStateOf(false) }

    LaunchedEffect(uid, foreground, denied) {
        allowed = false
        total = null
        if (!foreground || denied) return@LaunchedEffect
        val saved = withContext(Dispatchers.IO) {
            val authorized = store.hasGrant(uid)
            val cached = if (authorized) HomeOfflineCache.readStatistics(app, uid, CommunityFilters()) else null
            store.hasGrant(uid) to cached?.takeIf { OfflineHomeLease.permitsSnapshot(authorized, it.savedAt) }?.value?.total
        }
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@LaunchedEffect
        if (saved.first && !denied) {
            allowed = true
            total = saved.second
        }
    }
    LaunchedEffect(uid, online, foreground, retry) {
        checking = false
        failed = false
        if (!foreground || !online) return@LaunchedEffect
        checking = true
        val result = try { withTimeoutOrNull(12_000L) { repository.restoreVerifiedSession() } }
            finally { checking = false }
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@LaunchedEffect
        if (result is MemberLoginResult.Success && result.uid == uid) {
            onVerified(uid)
        } else {
            val reason = (result as? MemberLoginResult.Failure)?.reason
            if (reason != null && confirmedOfflineRevocation(reason)) {
                denied = true
                allowed = false
                total = null
                store.clear()
                onSignOut()
                return@LaunchedEffect
            }
            failed = true
        }
    }
    // Retry a transient verification failure only while the startup gate is visible.
    LaunchedEffect(failed, online, foreground, denied) {
        if (failed && online && foreground && !denied) { delay(30_000); retry++ }
    }
    val count = total.takeIf { allowed && foreground && !denied && FirebaseAuth.getInstance().currentUser?.uid == uid }
    ReportDrawnWhen { count != null }
    Column(modifier.fillMaxSize().semantics { testTagsAsResourceId = true }
        .padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Kutch Muslim Community", "કચ્છ મુસ્લિમ સમુદાય"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(20.dp))
        if (count != null) {
            Text(t("Saved Home preview", "સંગ્રહિત હોમ માહિતી"), modifier = Modifier.testTag("kmc_home_preview_ready"))
            Text(count.toString(), style = MaterialTheme.typography.headlineMedium)
            Text(t("Last saved community total — not live", "છેલ્લે સંગ્રહિત સમુદાયની કુલ સંખ્યા — વર્તમાન નહીં"))
        }
        Spacer(Modifier.height(12.dp))
        if (checking) {
            CircularProgressIndicator(Modifier.size(24.dp))
            Text(t("Verifying your account…", "તમારા ખાતાની ચકાસણી થઈ રહી છે…"))
        } else {
            Text(if (online) t("Verification unavailable. Please retry (SESSION-VERIFY).", "ચકાસણી ઉપલબ્ધ નથી. ફરી પ્રયાસ કરો (SESSION-VERIFY).")
                else t("Connect to the internet to verify your account (SESSION-OFFLINE).", "ખાતાની ચકાસણી માટે ઇન્ટરનેટ જોડો (SESSION-OFFLINE)."))
        }
        Text(t("Other features require verification.", "અન્ય સુવિધાઓ માટે ચકાસણી જરૂરી છે."))
        Spacer(Modifier.height(16.dp))
        Button(onClick = { retry++ }, enabled = !checking) { Text(t("Retry", "ફરી પ્રયાસ કરો")) }
        TextButton(onClick = onSignOut) { Text(t("Sign out", "લૉગઆઉટ")) }
    }
}
