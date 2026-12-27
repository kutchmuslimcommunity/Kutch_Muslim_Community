package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/** Registers safe zones only for a user-approved, expiring location-sharing session. */
internal object SafetyGeofenceManager {
    const val ACTION_EVENT = "com.kutchmuslim.enterprise.SAFETY_GEOFENCE_EVENT"
    const val EXTRA_OWNER = "ownerUid"
    const val EXTRA_SESSION = "sessionId"
    const val EXTRA_EXPIRES = "expiresAtMs"

    fun hasBackgroundPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val background = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        return fine && background
    }
    private fun intent(context: Context, uid: String = "", sessionId: String = "",
                       expiresAtMs: Long = 0L): PendingIntent {
        val message = Intent(context, SafetyGeofenceReceiver::class.java).apply {
            action = ACTION_EVENT
            putExtra(EXTRA_OWNER, uid)
            putExtra(EXTRA_SESSION, sessionId)
            putExtra(EXTRA_EXPIRES, expiresAtMs)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, 5308, message, flags)
    }
    fun register(context: Context, uid: String, sessionId: String,
                 expiresAtMs: Long, places: List<SafetyLocationRepository.Place>,
                 done: (Boolean) -> Unit) {
        val remaining = expiresAtMs - System.currentTimeMillis()
        if (!hasBackgroundPermission(context) || uid.isBlank() ||
            !Regex("[a-fA-F0-9-]{36}").matches(sessionId) ||
            remaining !in 1000L..(120*60000L) || places.isEmpty()) {
            done(false); return
        }
        val fences = places.take(3).filter { it.radiusMeters in 10..1000 &&
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
            .map { p -> Geofence.Builder()
                .setRequestId(p.id)
                .setCircularRegion(p.latitude, p.longitude, p.radiusMeters.toFloat())
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or
                    Geofence.GEOFENCE_TRANSITION_EXIT or Geofence.GEOFENCE_TRANSITION_DWELL)
                .setLoiteringDelay(60000)
                .setExpirationDuration(remaining)
                .build() }
        if (fences.isEmpty()) { done(false); return }
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofences(fences).build()
        try {
            LocationServices.getGeofencingClient(context)
                .addGeofences(request, intent(context, uid, sessionId, expiresAtMs))
                .addOnSuccessListener { done(true) }
                .addOnFailureListener { done(false) }
        } catch (_: SecurityException) { done(false) }
    }
    fun unregister(context: Context) {
        runCatching { LocationServices.getGeofencingClient(context)
            .removeGeofences(intent(context)) }
    }
}
