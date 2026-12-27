package com.kutchmuslim.enterprise.features.shared

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read only for an already-rendered directory row. Never place a call automatically. */
@Composable
internal fun directoryContact(feature: String, subject: String, livePhone: String?): String? {
    val viewer = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val disconnected by OfflinePortraitNetwork.disconnected.collectAsState()
    val revision by OfflineContactGrants.revision.collectAsState()
    val offline = !JobsPhotoConnectivity.hasNetwork()
    return key(viewer, feature, subject, offline, disconnected, revision) {
        val cached by produceState<String?>(null) {
            if (!offline || viewer.isBlank()) return@produceState
            val grant = withContext(Dispatchers.IO) { OfflineContactGrants.read(viewer, feature, subject) } ?: return@produceState
            value = grant.phone
        }
        if (FirebaseAuth.getInstance().currentUser?.uid != viewer) null
        else if (offline && !JobsPhotoConnectivity.hasNetwork()) cached
        else if (!offline && !disconnected && JobsPhotoConnectivity.hasNetwork()) livePhone
        else null
    }
}
internal fun contactTag(feature: String, phone: String?): Modifier = Modifier.directoryBenchmarkTag(
    "kmc_contact_rendered_$feature".takeIf { phone != null })
