package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityRecognitionResult
import com.google.android.gms.location.DetectedActivity

/** Optional motion recognition, only while a user-started, timed sharing session is active. */
internal object SafetyMotionRecognition {
    data class Mode(val value: String = "unknown", val confidence: Int = 0)
    private const val PREF = "kmc_safety_motion_session"
    private fun intent(context: Context) = PendingIntent.getBroadcast(context, 811,
        Intent(context, SafetyActivityReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            PendingIntent.FLAG_MUTABLE else 0))
    fun permitted(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
        PackageManager.PERMISSION_GRANTED
    fun register(context: Context, owner: String, session: String, expiry: Long) {
        if (!permitted(context)) return
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("owner",owner).putString("session",session)
            .putLong("expires",expiry).remove("mode").remove("observed").apply()
        ActivityRecognition.getClient(context).requestActivityUpdates(30000L, intent(context))
            .addOnFailureListener { /* unknown is safer than guessing mode */ }
    }
    fun unregister(context: Context) {
        ActivityRecognition.getClient(context).removeActivityUpdates(intent(context))
            .addOnFailureListener { }
        context.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().clear().apply()
    }
    fun read(context: Context, owner: String, session: String): Mode {
        val prefs=context.getSharedPreferences(PREF,Context.MODE_PRIVATE)
        if (prefs.getString("owner",null)!=owner || prefs.getString("session",null)!=session ||
            prefs.getLong("expires",0L)<=System.currentTimeMillis() ||
            SystemClock.elapsedRealtime()-prefs.getLong("observed",0L)>120000L) return Mode()
        return Mode(prefs.getString("mode","unknown") ?: "unknown",
            prefs.getInt("confidence",0).coerceIn(0,100))
    }
    fun mapActivity(type: Int): String = when(type) {
        DetectedActivity.WALKING,DetectedActivity.ON_FOOT -> "walking"
        DetectedActivity.RUNNING -> "running"
        DetectedActivity.ON_BICYCLE -> "cycling"
        DetectedActivity.IN_VEHICLE -> "in_vehicle"
        DetectedActivity.STILL -> "still"
        else -> "unknown"
    }
    fun update(context: Context, type: Int, confidence: Int) {
        val prefs=context.getSharedPreferences(PREF,Context.MODE_PRIVATE)
        if (prefs.getLong("expires",0L)<=System.currentTimeMillis()) return
        val mode=mapActivity(type)
        prefs.edit().putString("mode", if (confidence>=65) mode else "unknown")
            .putInt("confidence",confidence.coerceIn(0,100))
            .putLong("observed",SystemClock.elapsedRealtime()).apply()
    }
}

/** Explicit PendingIntent receiver. Never starts tracking or a foreground service. */
class SafetyActivityReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!SafetyMotionRecognition.permitted(context) ||
            !ActivityRecognitionResult.hasResult(intent)) return
        val result=ActivityRecognitionResult.extractResult(intent) ?: return
        val best=result.probableActivities.maxByOrNull { it.confidence } ?: return
        SafetyMotionRecognition.update(context,best.type,best.confidence)
    }
}
