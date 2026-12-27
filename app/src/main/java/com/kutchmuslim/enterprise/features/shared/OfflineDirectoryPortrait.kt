package com.kutchmuslim.enterprise.features.shared

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.jobs.JobPhotoDisk
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoWorkState
import com.kutchmuslim.enterprise.features.matrimonial.MatrimonialPhotoDisk
import com.kutchmuslim.enterprise.features.emergency.blood.BloodPhotoDisk
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal object OfflinePortraitNetwork {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val disconnected = JobsPhotoConnectivity.observe().map { it.work == JobsPhotoWorkState.OFFLINE }
        .stateIn(scope, SharingStarted.WhileSubscribed(0, 0), false)
}
internal fun renderedPortraitTag(feature: String): Modifier = Modifier.directoryBenchmarkTag("kmc_photo_rendered_$feature")

/** Called only from an already authorized visible directory record, never a standalone UID lookup. */
@Composable
internal fun OfflineDirectoryPortrait(feature: String, subject: String, index: Int, description: String): Boolean {
    val viewer = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val disconnected by OfflinePortraitNetwork.disconnected.collectAsState()
    val grantRevision by OfflinePortraitGrants.revision.collectAsState()
    val offline = disconnected && !JobsPhotoConnectivity.hasNetwork()
    return key(viewer, feature, subject, index, offline, if (offline) grantRevision else 0L) {
        val image by produceState<Bitmap?>(null) {
            if (viewer.isBlank() || !offline) return@produceState
            val grant = withContext(Dispatchers.IO) { OfflinePortraitGrants.read(feature, viewer, subject, index) } ?: return@produceState
            val bitmap = when (feature) {
                "jobs" -> JobPhotoDisk.readOffline(viewer, subject, index)
                "matrimonial" -> MatrimonialPhotoDisk.readOffline(viewer, subject, index)
                "blood" -> BloodPhotoDisk.readOffline(viewer, subject, index)
                else -> null
            } ?: return@produceState
            val current = withContext(Dispatchers.IO) { OfflinePortraitGrants.read(feature, viewer, subject, index) } ?: return@produceState
            if (current.version != grant.version) return@produceState
            value = bitmap
        }
        val bitmap = image
        if (bitmap != null && offline && FirebaseAuth.getInstance().currentUser?.uid == viewer && !JobsPhotoConnectivity.hasNetwork()) {
            Image(bitmap.asImageBitmap(), description, Modifier.fillMaxSize().then(renderedPortraitTag(feature)), contentScale = ContentScale.Crop)
            true
        } else false
    }
}
