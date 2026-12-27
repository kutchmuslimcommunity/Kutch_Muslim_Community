package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth

/** Explicitly started foreground-only location sharing; never silently restarts. */
class SafetyLocationService : Service(), LocationListener {
    companion object {
        const val ACTION_START = "com.kutchmuslim.enterprise.SAFETY_LOCATION_START"
        const val ACTION_STOP = "com.kutchmuslim.enterprise.SAFETY_LOCATION_STOP"
        const val EXTRA_OWNER = "ownerUid"
        const val EXTRA_SESSION = "sessionId"
        const val EXTRA_EXPIRES = "expiresAtMs"
        private const val CHANNEL = "kmc_safety_location"
        private const val NOTIFICATION_ID = 4108
        private const val ALERT_CHANNEL = "kmc_safety_events"
        private const val ALERT_NOTIFICATION_ID = 4109
        fun stop(context: Context) {
            // The service may have been killed already. Purge any pending GPS
            // samples even when onDestroy() cannot run for the old instance.
            SafetyOfflineQueue.clearAll(context)
            SafetyGeofenceManager.unregister(context)
            SafetyMotionRecognition.unregister(context)
            context.stopService(Intent(context, SafetyLocationService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val auth = FirebaseAuth.getInstance()
    private val locationManager by lazy { getSystemService(LOCATION_SERVICE) as LocationManager }
    private var ownerUid = ""
    private var sessionId = ""
    private var expiresAtMs = 0L
    private var subscribed = false
    private var lastSendElapsed = 0L
    private var sending = false
    private var failedSends = 0
    private var queue: SafetyOfflineQueue? = null
    private val retryTask = Runnable { drain() }
    private val identityListener = FirebaseAuth.AuthStateListener { current ->
        if (ownerUid.isNotBlank() && current.currentUser?.uid != ownerUid) endSession(false)
    }
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        auth.addAuthStateListener(identityListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            endSession(true)
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        val uid = intent.getStringExtra(EXTRA_OWNER).orEmpty()
        val id = intent.getStringExtra(EXTRA_SESSION).orEmpty()
        val expiry = intent.getLongExtra(EXTRA_EXPIRES, 0L)
        if (uid.isBlank() || !Regex("[a-fA-F0-9-]{36}").matches(id) ||
            auth.currentUser?.uid != uid || expiry <= System.currentTimeMillis() ||
            expiry - System.currentTimeMillis() > 120 * 60 * 1000L || !hasPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (subscribed && (ownerUid != uid || sessionId != id)) {
            // A superseding session must replace location listeners, not silently
            // leave a backend-approved session without any location service.
            runCatching { locationManager.removeUpdates(this) }
            subscribed = false
            sending = false
            lastSendElapsed = 0L
            failedSends = 0
            queue?.clear()
            queue = null
        }
        ownerUid = uid
        sessionId = id
        expiresAtMs = expiry
        queue = SafetyOfflineQueue(this,uid,id)
        createNotificationChannel()
        try {
            val notification = notification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else startForeground(NOTIFICATION_ID, notification)
            if (!subscribed) {
                subscribe()
                SafetyMotionRecognition.register(this,uid,id,expiry)
            }
            drain()
            handler.removeCallbacks(expiryTask)
            handler.postDelayed(expiryTask, (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(1L))
        } catch (_: SecurityException) { endSession(true) }
        catch (_: RuntimeException) { endSession(true) }
        return START_NOT_STICKY
    }
    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun subscribe() {
        if (!hasPermission()) { endSession(true); return }
        var listening = false
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.requestLocationUpdates(provider, 30000L, 0f, this,
                        Looper.getMainLooper())
                    listening = true
                }
            } catch (_: SecurityException) { /* may have coarse location only */ }
            catch (_: IllegalArgumentException) { /* provider unavailable */ }
        }
        subscribed = listening
        if (!listening) endSession(true)
    }

    override fun onLocationChanged(location: Location) {
        if (!subscribed || !hasPermission() || auth.currentUser?.uid != ownerUid ||
            expiresAtMs <= System.currentTimeMillis()) {
            if (!hasPermission() || auth.currentUser?.uid != ownerUid ||
                expiresAtMs <= System.currentTimeMillis()) endSession(true)
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (lastSendElapsed != 0L && now - lastSendElapsed < 30000L) return
        val sampleAgeMs = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1000000L
        if (sampleAgeMs < 0 || sampleAgeMs > 120000L || !location.hasAccuracy() ||
            location.accuracy < 0f || location.accuracy > 2500f) return
        if (!location.latitude.isFinite() || !location.longitude.isFinite()) return
        lastSendElapsed = now
        val capturedAtMs = System.currentTimeMillis() - sampleAgeMs
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val mode = SafetyMotionRecognition.read(this,ownerUid,sessionId)
        if (queue?.append(capturedAtMs, location.latitude, location.longitude,
                location.accuracy.toDouble(), percent, charging, mode) != true) {
            // No unencrypted fallback when keystore or private storage fails.
            showEventNotification("Location paused", "Private offline storage is unavailable. Sharing was stopped.")
            endSession(true)
            return
        }
        drain()
    }

    private fun drain() {
        if (sending || sessionId.isBlank() || !subscribed ||
            auth.currentUser?.uid != ownerUid || expiresAtMs <= System.currentTimeMillis()) return
        val pending=queue?.read().orEmpty().take(10)
        if (pending.isEmpty()) return
        sending=true
        val currentSession=sessionId
        val currentUid=ownerUid
        SafetyLocationRepository.sync(currentUid,currentSession,pending) { feedback ->
            if (sessionId != currentSession || ownerUid != currentUid) return@sync
            sending=false
            handler.removeCallbacks(retryTask)
            when(feedback.result) {
                SafetyLocationRepository.SendResult.ACCEPTED -> {
                    failedSends=0
                    if (!queue!!.acknowledge(feedback.acknowledgedIds)) {
                        endSession(true);return@sync
                    }
                    if (feedback.speedAlert) showEventNotification("Speed warning",
                        "Your estimated speed exceeded your chosen threshold. Do not view while driving.")
                    if ("route_deviation" in feedback.alerts) showEventNotification(
                        "Expected route change", "Movement appeared outside your selected route corridor. Check safely.")
                    if ("night_travel" in feedback.alerts) showEventNotification(
                        "Night travel notice", "Movement was detected during your configured device nighttime hours.")
                    if ("low_battery" in feedback.alerts) showEventNotification(
                        "Low battery warning", "Battery below 15%; live location may become unavailable.")
                    if (queue?.read()?.isNotEmpty()==true) handler.postDelayed(retryTask,1500L)
                }
                SafetyLocationRepository.SendResult.STOP -> endSession(true)
                SafetyLocationRepository.SendResult.RETRY -> {
                    failedSends++
                    if (failedSends == 3) showEventNotification("Location temporarily offline",
                        "GPS samples are encrypted on this device and will retry only while sharing is approved.")
                    // Transient connectivity is not interpreted as revoked consent.
                    // Samples older than 90 minutes are discarded by the queue.
                    handler.postDelayed(retryTask,30000L)
                }
            }
        }
    }

    private val expiryTask = Runnable { endSession(true) }
    private fun endSession(callServer: Boolean) {
        SafetyGeofenceManager.unregister(this)
        SafetyMotionRecognition.unregister(this)
        handler.removeCallbacks(retryTask)
        handler.removeCallbacks(expiryTask)
        runCatching { locationManager.removeUpdates(this) }
        subscribed = false
        val uid = ownerUid
        val id = sessionId
        ownerUid = ""
        sessionId = ""
        queue?.clear()
        queue=null
        if (callServer && uid.isNotBlank() && auth.currentUser?.uid == uid && id.isNotBlank()) {
            SafetyLocationRepository.stop(uid, id)
        }
        stopSelf()
    }
    override fun onDestroy() {
        handler.removeCallbacks(expiryTask)
        handler.removeCallbacks(retryTask)
        SafetyGeofenceManager.unregister(this)
        SafetyMotionRecognition.unregister(this)
        runCatching { locationManager.removeUpdates(this) }
        // An unexpected Android service shutdown is not the same as an
        // explicit Stop. Preserve ONLY the encrypted queue for manual Resume
        // within this same, still-approved session. Explicit Stop clears it
        // synchronously in stop(); expired/revoked sessions clear it in endSession().
        queue = null
        ownerUid = ""
        sessionId = ""
        subscribed = false
        sending = false
        auth.removeAuthStateListener(identityListener)
        super.onDestroy()
    }
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "KMC location sharing",
                NotificationManager.IMPORTANCE_LOW)
            channel.description = "Visible while your approved safety circle can see your location"
            val alerts = NotificationChannel(ALERT_CHANNEL, "KMC location event alerts",
                NotificationManager.IMPORTANCE_DEFAULT)
            alerts.description = "Optional warnings during explicitly enabled sharing"
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).apply {
                createNotificationChannel(channel)
                createNotificationChannel(alerts)
            }
        }
    }
    private fun showEventNotification(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) return
        val note = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, ALERT_CHANNEL) else Notification.Builder(this)
        note.setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title).setContentText(message)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
        runCatching {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .notify(ALERT_NOTIFICATION_ID, note.build())
        }
    }
    private fun notification(): Notification {
        val stopIntent = Intent(this, SafetyLocationService::class.java).apply { action = ACTION_STOP }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val stop = PendingIntent.getService(this, 4108, stopIntent, flags)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("KMC location sharing is ON")
            .setContentText("Approved members can see a recent location. Tap Stop to end.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop sharing", stop).build())
            .build()
    }
}
