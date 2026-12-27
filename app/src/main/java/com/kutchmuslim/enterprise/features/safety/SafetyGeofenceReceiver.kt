package com.kutchmuslim.enterprise.features.safety

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.GeofencingEvent
import com.google.firebase.auth.FirebaseAuth

/**
 * OS geofences are hints. Every location is verified again by the server and
 * no private data is shown until the owner's active session/consent passes.
 */
class SafetyGeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SafetyGeofenceManager.ACTION_EVENT ||
            !SafetyGeofenceManager.hasBackgroundPermission(context)) return
        val uid = intent.getStringExtra(SafetyGeofenceManager.EXTRA_OWNER).orEmpty()
        val sessionId = intent.getStringExtra(SafetyGeofenceManager.EXTRA_SESSION).orEmpty()
        val expiresAt = intent.getLongExtra(SafetyGeofenceManager.EXTRA_EXPIRES, 0L)
        if (FirebaseAuth.getInstance().currentUser?.uid != uid || uid.isBlank() ||
            System.currentTimeMillis() >= expiresAt ||
            !Regex("[a-fA-F0-9-]{36}").matches(sessionId)) return
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError() || event.triggeringGeofences.isNullOrEmpty()) return
        val location = event.triggeringLocation ?: return
        if (!location.hasAccuracy() || location.accuracy !in 0f..60f ||
            !location.latitude.isFinite() || !location.longitude.isFinite()) return
        val result = goAsync()
        val sampledAtMs = location.time.takeIf { it > 0 } ?: System.currentTimeMillis()
        SafetyLocationRepository.send(uid, sessionId,
            location.latitude, location.longitude, location.accuracy.toDouble(),
            sampledAtMs) { _ ->
            // A rejected or stale fix is never treated as an arrival or departure.
            result.finish()
        }
    }
}
