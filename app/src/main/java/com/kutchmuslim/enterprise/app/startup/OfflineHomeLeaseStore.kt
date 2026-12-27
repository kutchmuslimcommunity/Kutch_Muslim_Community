package com.kutchmuslim.enterprise.app.startup

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.authentication.MemberLoginError
import java.security.MessageDigest

/** Private app preferences, no credentials or raw UID. Not a server access token. */
internal class OfflineHomeLeaseStore(context: Context) {
    private val app = context.applicationContext
    private val prefs by lazy { app.getSharedPreferences("kmc_offline_home_lease_v61_1b", Context.MODE_PRIVATE) }
    private fun key(uid: String) = MessageDigest.getInstance("SHA-256")
        .digest("kmc-v61.1b-home:$uid".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun boot() = runCatching { Settings.Global.getInt(app.contentResolver, "boot_count", -1) }.getOrDefault(-1)
    fun issue(uid: String) {
        val bootCount = boot()
        if (uid.isBlank() || FirebaseAuth.getInstance().currentUser?.uid != uid) return
        prefs.edit().clear().putString("account", key(uid))
            .putLong("wall", System.currentTimeMillis()).putLong("elapsed", SystemClock.elapsedRealtime())
            .putInt("boot", bootCount).commit()
    }
    fun hasGrant(uid: String): Boolean = runCatching {
        uid.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == uid &&
            OfflineHomeLease(prefs.getString("account", "").orEmpty(), prefs.getLong("wall", 0),
                prefs.getLong("elapsed", -1), prefs.getInt("boot", -1)).permits(key(uid))
    }.getOrDefault(false)
    fun clear() {
        prefs.edit().clear().commit()
        com.kutchmuslim.enterprise.features.members.LeadershipRepository.revokeLocal()
        com.kutchmuslim.enterprise.features.shared.OfflinePortraitGrants.clearAll()
        com.kutchmuslim.enterprise.features.shared.OfflineContactGrants.clearAll()
        com.kutchmuslim.enterprise.features.family.FamilyOfflineSnapshot.clearAll(app)
    }
}

internal fun confirmedOfflineRevocation(reason: MemberLoginError): Boolean = reason in setOf(
    MemberLoginError.ACCOUNT_DISABLED, MemberLoginError.PROFILE_NOT_VERIFIED,
    MemberLoginError.ACTIVATION_UNAVAILABLE, MemberLoginError.SIGNED_OUT
)

