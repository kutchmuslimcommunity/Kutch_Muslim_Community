package com.kutchmuslim.enterprise.features.shared

import android.os.SystemClock
import android.provider.Settings
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLease
import com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore
import com.kutchmuslim.enterprise.features.jobs.JobsPhotoConnectivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local permission to display previously server-authorized immutable image versions.
 * No signed URLs, image data, contact details or raw member identifiers are stored here.
 * A persistent verified account grant AND a version-specific photo grant are required for offline reads. */
internal object OfflinePortraitGrants {
    private val context get() = FirebaseApp.getInstance().applicationContext
    private val prefs by lazy { context.getSharedPreferences("kmc_offline_portrait_grants_v1", android.content.Context.MODE_PRIVATE) }
    private val features = setOf("jobs", "matrimonial", "blood")
    private val versionPattern = Regex("^[a-f0-9]{64}$")
    private val subjectPattern = Regex("^(census|legacy)_[a-f0-9]{24}$")
    private fun boot() = runCatching { Settings.Global.getInt(context.contentResolver, "boot_count", -1) }.getOrDefault(-1)
    private fun account(viewer: String) = DirectoryPhotoWork.hash("portrait:$viewer")
    private fun key(feature: String, subject: String) = "$feature:${DirectoryPhotoWork.hash(subject)}"
    private val revokedAt = mutableMapOf<String, Long>()
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()
    private fun changed() { changes.value++ }
    private var viewer = FirebaseAuth.getInstance().currentUser?.uid
    init {
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            synchronized(this) {
                val next = auth.currentUser?.uid
                if (viewer != next) { clearAll(); viewer = next }
            }
        }
    }
    @Synchronized fun clearAll() {
        features.forEach { revokedAt[it] = SystemClock.elapsedRealtime() }
        prefs.edit().clear().commit(); changed()
    }
    @Synchronized fun clearFeature(feature: String) {
        revokedAt[feature] = SystemClock.elapsedRealtime()
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("$feature:") }.forEach { editor.remove(it) }
        editor.commit()
        changed()
    }
    /** Only a full server photo authorization response may replace a grant. An empty
     * response invalidates the old grant. An inline retry cannot replace gallery ordering. */
    @Synchronized fun reconcile(feature: String, viewerUid: String, subject: String, versions: List<String>, issued: Long) {
        if (feature !in features || !subjectPattern.matches(subject) || FirebaseAuth.getInstance().currentUser?.uid != viewerUid) return
        val now = SystemClock.elapsedRealtime()
        val age = now - issued
        val bootCount = boot()
        if (issued < 0 || issued <= (revokedAt[feature] ?: -1L) || age !in 0..110_000L) return
        val owner = account(viewerUid)
        if (prefs.getString("account", null) != owner) prefs.edit().clear().putString("account", owner).commit()
        val k = key(feature, subject)
        // Reject older in-flight responses for the same subject.
        val prior = prefs.getString(k, null)?.split('|')
        if (bootCount >= 0 && prior != null && prior.getOrNull(2)?.toIntOrNull() == bootCount && (prior.getOrNull(1)?.toLongOrNull() ?: -1L) > issued) return
        val valid = versions.take(6).takeIf { it.all(versionPattern::matches) }.orEmpty()
        val editor = prefs.edit()
        // Retain a negative decision too, so an older response cannot revive it.
        editor.putString(k, "${System.currentTimeMillis() - age}|$issued|$bootCount|${valid.joinToString(",")}")
        editor.commit()
        changed()
    }
    internal data class Grant(val version: String)
    @Synchronized fun read(feature: String, viewerUid: String, subject: String, index: Int): Grant? {
        if (feature !in features || !subjectPattern.matches(subject) || index !in 0..5 ||
            FirebaseAuth.getInstance().currentUser?.uid != viewerUid || JobsPhotoConnectivity.hasNetwork()) return null
        val owner = account(viewerUid)
        if (prefs.getString("account", null) != owner) return null
        val fields = prefs.getString(key(feature, subject), null)?.split('|') ?: return null
        if (fields.size != 4) return null
        val wall = fields[0].toLongOrNull() ?: return null
        val elapsed = fields[1].toLongOrNull() ?: return null
        val bootCount = fields[2].toIntOrNull() ?: return null
        val version = fields[3].split(',').getOrNull(index)?.takeIf(versionPattern::matches) ?: return null
        if (!OfflineHomeLease(owner, wall, elapsed, bootCount).permits(owner) ||
            !OfflineHomeLeaseStore(context).hasGrant(viewerUid)) return null
        return Grant(version)
    }
}
