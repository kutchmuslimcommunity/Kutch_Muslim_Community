package com.kutchmuslim.enterprise.features.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** State and OS integration only. No direct member-data writes. */
@Composable
fun KmcSettingsScreen(
    verifiedUid: String,
    onProfile: () -> Unit,
    onSafety: () -> Unit,
    onAdminDesk: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    localOnly: Boolean = false
) {
    val gu = isGujarati()
    val context = LocalContext.current
    var logoutConfirm by remember { mutableStateOf(false) }
    var canOpenAdmin by remember(verifiedUid) { mutableStateOf(false) }
    LaunchedEffect(verifiedUid) {
        canOpenAdmin = false
        if (localOnly) return@LaunchedEffect
        FirebaseAuth.getInstance().currentUser?.takeIf { it.uid == verifiedUid }
            ?.getIdToken(true)?.addOnSuccessListener { result ->
                if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                    canOpenAdmin = result.claims["communityAdminDeskV2"] == true
                }
            }
    }
    var notice by remember { mutableStateOf("") }

    SettingsUi(
        gu = gu,
        canOpenAdmin = canOpenAdmin,
        onAdminDesk = onAdminDesk,
        onSafety = onSafety,
        notificationNotice = notice,
        showLogoutConfirmation = logoutConfirm,
        onProfile = {
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) onProfile()
        },
        onNotifications = {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"))
            }
            val opened = runCatching { context.startActivity(intent) }.isSuccess
            notice = if (opened) "" else bilingual(gu,
                "Android settings could not be opened.",
                "એન્ડ્રોઇડ સેટિંગ્સ ખોલી શકાયાં નથી.")
        },
        onRequestLogout = { logoutConfirm = true },
        onCancelLogout = { logoutConfirm = false },
        onConfirmLogout = {
            logoutConfirm = false
            onSignOut()
        },
        onBack = onBack,
        onHome = onHome
    )
}
