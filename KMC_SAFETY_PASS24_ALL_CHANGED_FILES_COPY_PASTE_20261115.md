# KMC Safety Pass 24 — Complete changed/new source files

Baseline: Pass 23 original parity full source. Copy the entire file for each path. Only the 6 files below changed or were newly added. No production deployment.

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyOfflineQueue.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * AES-GCM encrypted, app-private, bounded queue. Fail closed if Android Keystore
 * is unavailable: no unencrypted GPS files, logs, backups or network retries.
 * Never uploads after a session stops, expires or loses consent.
 */
internal class SafetyOfflineQueue(private val context: Context, private val owner: String,
    private val session: String) {
    data class Sample(val id: String, val atMs: Long, val latitude: Double,
        val longitude: Double, val accuracyMeters: Double, val batteryPercent: Int?,
        val charging: Boolean?, val transportMode: String, val modeConfidence: Int,
        val timezoneOffsetMinutes: Int) {
        fun payload(): Map<String,Any> = mutableMapOf<String,Any>(
            "id" to id,"sampledAtMs" to atMs,"latitude" to latitude,
            "longitude" to longitude,"accuracyMeters" to accuracyMeters,
            "transportMode" to transportMode,"modeConfidence" to modeConfidence,
            "timezoneOffsetMinutes" to timezoneOffsetMinutes).apply {
            if (batteryPercent != null && charging != null) {
                put("batteryPercent",batteryPercent);put("charging",charging)
            }
        }
    }
    companion object {
        private const val STORE="kmc_safety_queue_v4"
        private const val KEY="kmc_safety_offline_key_v4"
        const val MAX_SAMPLES=180
        const val MAX_AGE_MS=90*60*1000L
        /** Explicit Stop also purges queues left by interrupted or killed services. */
        fun clearAll(context: Context): Boolean =
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                .edit().clear().commit()
        private fun secret():SecretKey {
            val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing=store.getKey(KEY,null) as? SecretKey
            if (existing!=null) return existing
            val keygen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
            keygen.init(KeyGenParameterSpec.Builder(KEY,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            return keygen.generateKey()
        }
    }
    private val pref=context.getSharedPreferences(STORE,Context.MODE_PRIVATE)
    private val slot="queue_${owner.hashCode()}" // no raw owner UID in preference key
    private fun encrypt(clear: ByteArray):String {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,secret())
        val joined=cipher.iv + cipher.doFinal(clear)
        return Base64.encodeToString(joined,Base64.NO_WRAP)
    }
    private fun decrypt(value:String):ByteArray {
        val blob=Base64.decode(value,Base64.NO_WRAP)
        require(blob.size>28)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,blob.copyOfRange(0,12)))
        return cipher.doFinal(blob.copyOfRange(12,blob.size))
    }
    fun read(now:Long=System.currentTimeMillis()):List<Sample> {
        val encoded=pref.getString(slot,null) ?: return emptyList()
        return try {
            val root=JSONObject(String(decrypt(encoded),Charsets.UTF_8))
            if (root.optString("owner")!=owner || root.optString("session")!=session) {
                clear(); emptyList()
            } else {
                val arr=root.getJSONArray("samples")
                (0 until arr.length()).mapNotNull { i ->
                    val o=arr.optJSONObject(i) ?: return@mapNotNull null
                    val at=o.optLong("sampledAtMs",0)
                    if (at<=0 || at>now+10000 || now-at>MAX_AGE_MS) null else Sample(
                        o.getString("id"),at,o.getDouble("latitude"),o.getDouble("longitude"),
                        o.getDouble("accuracyMeters"),
                        if(o.has("batteryPercent"))o.getInt("batteryPercent") else null,
                        if(o.has("charging"))o.getBoolean("charging") else null,
                        o.optString("transportMode","unknown"),o.optInt("modeConfidence",0),
                        o.optInt("timezoneOffsetMinutes",0))
                }
            }
        } catch (_:Exception) {clear();emptyList()}
    }
    fun append(atMs:Long,latitude:Double,longitude:Double,accuracy:Double,
               battery:Int?,charging:Boolean?,mode:SafetyMotionRecognition.Mode):Boolean {
        if(!latitude.isFinite() || !longitude.isFinite() || accuracy !in 0.0..2500.0 ||
            atMs>System.currentTimeMillis()+10000 ||
            System.currentTimeMillis()-atMs>MAX_AGE_MS) return false
        val now=System.currentTimeMillis()
        val retained=read(now).filter { it.atMs<atMs }.takeLast(MAX_SAMPLES-1)
        val result=retained+Sample(UUID.randomUUID().toString(),atMs,latitude,longitude,
            accuracy,battery,charging,mode.value,mode.confidence,
            java.util.TimeZone.getDefault().getOffset(atMs)/60000)
        return save(result)
    }
    fun acknowledge(ids:Set<String>):Boolean=save(read().filterNot { it.id in ids })
    private fun save(rows:List<Sample>):Boolean = try {
        val arr=JSONArray()
        rows.takeLast(MAX_SAMPLES).forEach { row -> arr.put(JSONObject(row.payload())) }
        val root=JSONObject().put("owner",owner).put("session",session).put("samples",arr)
        pref.edit().putString(slot,encrypt(root.toString().toByteArray())).commit()
    }catch (_:Exception){false}
    fun clear() {pref.edit().remove(slot).commit()}
}

```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyLocationService.kt`

```kotlin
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

```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyBatchAcknowledgement.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

/**
 * Pure contract for the encrypted location queue: a successful callable must
 * acknowledge every submitted sample exactly once. A partial, malformed or
 * unexpected acknowledgement cannot authorize deletion of private GPS data.
 */
internal object SafetyBatchAcknowledgement {
    fun matches(sentIds: List<String>, rawAcknowledgements: List<*>?): Boolean {
        if (sentIds.isEmpty() || rawAcknowledgements == null ||
            rawAcknowledgements.size != sentIds.size) return false
        if (sentIds.any { it.isBlank() } || sentIds.distinct().size != sentIds.size) return false
        val acknowledged = mutableSetOf<String>()
        for (item in rawAcknowledgements) {
            val id = item as? String ?: return false
            if (id.isBlank() || !acknowledged.add(id)) return false
        }
        return acknowledged == sentIds.toSet()
    }
}

```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyLocationRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.UUID

/** Network-only; all authority/consent checks are made again by the backend. */
internal object SafetyLocationRepository {
    data class Position(val latitude: Double, val longitude: Double,
        val accuracyMeters: Double, val atMs: Long,
        val batteryPercent: Int? = null, val charging: Boolean? = null,
        val speedKmh: Double? = null)
    data class Checkpoint(val place: String, val kind: String, val durationMs: Long? = null)
    data class History(val point: Position, val events: List<Checkpoint>,
        val speedKmh: Double? = null, val speedAlert: Boolean = false,
        val transportMode: String = "unknown")
    data class Place(val id: String, val name: String, val latitude: Double,
        val longitude: Double, val radiusMeters: Int, val address: String = "")
    data class ExpectedRoute(val waypoints: List<Position>, val corridorMeters: Int)
    data class Session(val active: Boolean, val id: String = "", val expiresAtMs: Long = 0L,
        val precision: String = "approximate", val last: Position? = null,
        val speedLimitKmh: Int? = null, val distanceMeters: Double = 0.0,
        val movingMs: Long = 0L, val stationaryMs: Long = 0L,
        val maxSpeedKmh: Double = 0.0, val currentSpeedKmh: Double? = null,
        val expectedRoute: ExpectedRoute? = null)
    data class Mine(val session: Session, val history: List<History>,
        val places: List<Place>, val historyLimited: Boolean)
    data class Started(val id: String, val expiresAtMs: Long)
    data class HistoryPage(val history: List<History>, val nextBeforeAtMs: Long?)
    data class Journey(
        val available: Boolean, val history: List<History>, val more: Boolean,
        val nextBeforeAtMs: Long?, val distanceMeters: Double? = null,
        val maxSpeedKmh: Double? = null, val movingMs: Long? = null,
        val stationaryMs: Long? = null
    )
    enum class SendResult { ACCEPTED, RETRY, STOP }
    data class SendFeedback(val result: SendResult, val speedKmh: Double? = null,
        val speedAlert: Boolean = false, val events: List<Checkpoint> = emptyList(),
        val acknowledgedIds: Set<String> = emptySet(),
        val alerts: Set<String> = emptySet())

    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun owner(uid: String): Boolean = uid.isNotBlank() &&
        FirebaseAuth.getInstance().currentUser?.uid == uid
    private fun call(uid: String, name: String, data: Map<String, Any>, done: (Map<*, *>?) -> Unit) {
        if (!owner(uid)) { done(null); return }
        functions.getHttpsCallable(name).call(data)
            .addOnSuccessListener { result ->
                done(if (owner(uid)) result.data as? Map<*, *> else null)
            }.addOnFailureListener { done(null) }
    }
    private fun position(data: Map<*, *>?): Position? {
        val row = data ?: return null
        val latitude = (row["latitude"] as? Number)?.toDouble() ?: return null
        val longitude = (row["longitude"] as? Number)?.toDouble() ?: return null
        val accuracy = (row["accuracyMeters"] as? Number)?.toDouble() ?: return null
        val at = (row["atMs"] ?: row["latestAtMs"]) as? Number ?: return null
        if (!latitude.isFinite() || !longitude.isFinite() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0 ||
            !accuracy.isFinite() || accuracy !in 0.0..2500.0) return null
        return Position(latitude, longitude, accuracy, at.toLong(),
            batteryPercent = (row["batteryPercent"] as? Number)?.toInt()?.takeIf { it in 0..100 },
            charging = row["charging"] as? Boolean,
            speedKmh = (row["speedKmh"] as? Number)?.toDouble())
    }
    /** Atomic, idempotent bounded sync; server rechecks consent and expiry. */
    fun sync(uid: String, sessionId: String, samples: List<SafetyOfflineQueue.Sample>,
             done: (SendFeedback) -> Unit) {
        if (!owner(uid) || samples.isEmpty() || samples.size > 10) {
            done(SendFeedback(SendResult.STOP)); return
        }
        functions.getHttpsCallable("syncSafetyLocationBatchV4")
            .call(mapOf("sessionId" to sessionId, "samples" to samples.map { it.payload() }))
            .addOnSuccessListener { response ->
                if (!owner(uid)) { done(SendFeedback(SendResult.STOP)); return@addOnSuccessListener }
                val row=response.data as? Map<*, *>
                val rawAck = row?.get("acknowledgedIds") as? List<*>
                if (!SafetyBatchAcknowledgement.matches(samples.map { it.id }, rawAck)) {
                    // Never interpret a malformed success response as synced;
                    // halt sharing and wipe the queue rather than spin forever.
                    done(SendFeedback(SendResult.STOP))
                    return@addOnSuccessListener
                }
                val ack=rawAck!!.filterIsInstance<String>().toSet()
                val alerts=(row?.get("alerts") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                done(SendFeedback(SendResult.ACCEPTED,
                    speedAlert="overspeed" in alerts,
                    alerts=alerts.toSet(),acknowledgedIds=ack))
            }.addOnFailureListener { error ->
                val code=(error as? FirebaseFunctionsException)?.code
                val fatal=!owner(uid) || code in setOf(
                    FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                    FirebaseFunctionsException.Code.UNAUTHENTICATED,
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT)
                done(SendFeedback(if(fatal)SendResult.STOP else SendResult.RETRY))
            }
    }
    fun configureRoute(uid: String, sessionId: String, waypoints: List<Position>?,
                       corridorMeters: Int, done: (Boolean) -> Unit) {
        val args=if (waypoints==null) mapOf<String,Any>(
            "action" to "clear","sessionId" to sessionId)
        else {
            if (waypoints.size !in 2..12 || corridorMeters !in 100..1000) {
                done(false);return
            }
            mapOf<String,Any>("action" to "set","sessionId" to sessionId,
                "waypoints" to waypoints.map { mapOf(
                    "latitude" to it.latitude,"longitude" to it.longitude) },
                "corridorMeters" to corridorMeters)
        }
        call(uid,"configureSafetyExpectedRouteV4",args) {
            done(it?.get("configured") == (waypoints != null))
        }
    }
    fun start(uid: String, minutes: Int, precision: String, speedLimitKmh: Int?,
              done: (Started?) -> Unit) {
        if (minutes !in listOf(15, 30, 60, 120) ||
            precision !in listOf("approximate", "precise") ||
            (speedLimitKmh != null && (speedLimitKmh !in listOf(40, 60, 80, 100, 120) ||
                precision != "precise"))) {
            done(null); return
        }
        val values = mutableMapOf<String, Any>("minutes" to minutes, "precision" to precision)
        if (speedLimitKmh != null) values["speedLimitKmh"] = speedLimitKmh
        call(uid, "startSafetyLocationShareV3", values) {
            val id = it?.get("sessionId") as? String
            val expires = (it?.get("expiresAtMs") as? Number)?.toLong()
            done(if (id != null && expires != null) Started(id, expires) else null)
        }
    }
    fun stop(uid: String, sessionId: String, done: (Boolean) -> Unit = {}) =
        call(uid, "stopSafetyLocationShareV3", mapOf("sessionId" to sessionId)) {
            done(it?.get("stopped") == true)
        }
    fun send(uid: String, sessionId: String, latitude: Double, longitude: Double,
             accuracyMeters: Double, sampledAtMs: Long, batteryPercent: Int? = null,
             charging: Boolean? = null, done: (SendFeedback) -> Unit) {
        if (!owner(uid) || !latitude.isFinite() || !longitude.isFinite() ||
            !accuracyMeters.isFinite() || accuracyMeters > 2500.0) {
            done(SendFeedback(SendResult.STOP)); return
        }
        val input = mutableMapOf<String, Any>(
            "sessionId" to sessionId, "latitude" to latitude, "longitude" to longitude,
            "accuracyMeters" to accuracyMeters, "sampledAtMs" to sampledAtMs)
        if (batteryPercent != null && batteryPercent in 0..100 && charging != null) {
            input["batteryPercent"] = batteryPercent
            input["charging"] = charging
        }
        functions.getHttpsCallable("publishSafetyLocationV3").call(input).addOnSuccessListener { response ->
            val result = response.data as? Map<*, *>
            if (!owner(uid) || result?.get("recorded") != true) {
                done(SendFeedback(SendResult.STOP))
            } else {
                val events = (result["events"] as? List<*>)?.mapNotNull { raw ->
                    checkpoint(raw)
                }.orEmpty()
                done(SendFeedback(SendResult.ACCEPTED,
                    speedKmh = (result["speedKmh"] as? Number)?.toDouble(),
                    speedAlert = result["speedAlert"] == true, events = events))
            }
        }.addOnFailureListener { error ->
            val code = (error as? FirebaseFunctionsException)?.code
            val fatal = !owner(uid) || code == FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                code == FirebaseFunctionsException.Code.FAILED_PRECONDITION ||
                code == FirebaseFunctionsException.Code.UNAUTHENTICATED ||
                code == FirebaseFunctionsException.Code.INVALID_ARGUMENT
            done(SendFeedback(if (fatal) SendResult.STOP else SendResult.RETRY))
        }
    }
    private fun checkpoint(raw: Any?): Checkpoint? {
        val row = raw as? Map<*, *> ?: return null
        val kind = row["kind"] as? String ?: return null
        val name = row["place"] as? String ?: return null
        if (kind !in setOf("arrival", "departure", "warning") || name.length > 80) return null
        val duration = (row["durationMs"] as? Number)?.toLong()?.takeIf { it >= 0 }
        return Checkpoint(name, kind, duration)
    }
    fun load(uid: String, done: (Mine?) -> Unit) = call(uid, "listMySafetyLocationV3", emptyMap()) { data ->
        if (data == null) { done(null); return@call }
        val item = data["session"] as? Map<*, *> ?: emptyMap<String, Any>()
        val active = item["active"] == true
        val routeData=item["expectedRoute"] as? Map<*, *>
        val routePoints=(routeData?.get("waypoints") as? List<*>)?.mapNotNull { raw ->
            val map=raw as? Map<*, *> ?: return@mapNotNull null
            val lat=(map["latitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            val lon=(map["longitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
            Position(lat,lon,0.0,0L)
        }
        val route=if (routePoints!=null && routePoints.size in 2..12)
            ExpectedRoute(routePoints,(routeData["corridorMeters"] as? Number)?.toInt()?:250)
            else null
        val session = Session(active,
            id = item["sessionId"] as? String ?: "",
            expiresAtMs = (item["expiresAtMs"] as? Number)?.toLong() ?: 0L,
            precision = item["precision"] as? String ?: "approximate",
            last = position(item),
            speedLimitKmh = (item["speedLimitKmh"] as? Number)?.toInt(),
            distanceMeters = (item["distanceMeters"] as? Number)?.toDouble() ?: 0.0,
            movingMs = (item["movingMs"] as? Number)?.toLong() ?: 0L,
            stationaryMs = (item["stationaryMs"] as? Number)?.toLong() ?: 0L,
            maxSpeedKmh = (item["maxSpeedKmh"] as? Number)?.toDouble() ?: 0.0,
            currentSpeedKmh = (item["currentSpeedKmh"] as? Number)?.toDouble(),
            expectedRoute=route)
        val history = (data["history"] as? List<*>)?.mapNotNull { raw ->
            val row = raw as? Map<*, *> ?: return@mapNotNull null
            val point = position(row) ?: return@mapNotNull null
            val events = (row["events"] as? List<*>)?.mapNotNull(::checkpoint).orEmpty()
            History(point, events, (row["speedKmh"] as? Number)?.toDouble(),
                row["speedAlert"] == true, row["transportMode"] as? String ?: "unknown")
        }.orEmpty()
        val places = (data["places"] as? List<*>)?.mapNotNull { raw ->
            val row = raw as? Map<*, *> ?: return@mapNotNull null
            val id = row["placeId"] as? String ?: return@mapNotNull null
            val name = row["name"] as? String ?: return@mapNotNull null
            val latitude = (row["latitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            val longitude = (row["longitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            val radius = (row["radiusMeters"] as? Number)?.toInt() ?: return@mapNotNull null
            Place(id, name, latitude, longitude, radius, row["address"] as? String ?: "")
        }.orEmpty()
        done(Mine(session, history, places, data["historyLimited"] == true))
    }
    private fun parseHistory(data: Map<*, *>?): List<History> =
        (data?.get("history") as? List<*>)?.mapNotNull { raw ->
            val row = raw as? Map<*, *> ?: return@mapNotNull null
            val point = position(row) ?: return@mapNotNull null
            val events = (row["events"] as? List<*>)?.mapNotNull(::checkpoint).orEmpty()
            History(point, events, (row["speedKmh"] as? Number)?.toDouble(),
                row["speedAlert"] == true, row["transportMode"] as? String ?: "unknown")
        }.orEmpty()
    fun loadOlder(uid: String, beforeAtMs: Long, done: (HistoryPage?) -> Unit) {
        if (beforeAtMs <= 0) { done(null); return }
        call(uid, "listSafetyLocationHistoryV3", mapOf("beforeAtMs" to beforeAtMs)) { response ->
            if (response == null) { done(null); return@call }
            val before = (response["nextBeforeAtMs"] as? Number)?.toLong()
            done(HistoryPage(parseHistory(response), before))
        }
    }
    fun view(uid: String, memberId: String, done: (Position?) -> Unit) {
        if (!Regex("[0-9]{8}").matches(memberId)) { done(null); return }
        call(uid, "viewSafetyLocationV3", mapOf("targetMemberId" to memberId)) { response ->
            done(if (response?.get("available") == true) position(response) else null)
        }
    }
    /** A watcher sees only an actively shared session, reauthorized server-side. */
    fun journey(uid: String, memberId: String, beforeAtMs: Long? = null,
                done: (Journey?) -> Unit) {
        if (!Regex("[0-9]{8}").matches(memberId) ||
            (beforeAtMs != null && beforeAtMs <= 0)) { done(null); return }
        val args = mutableMapOf<String, Any>("targetMemberId" to memberId)
        if (beforeAtMs != null) args["beforeAtMs"] = beforeAtMs
        call(uid, "viewSafetyJourneyV4", args) { data ->
            if (data == null) { done(null); return@call }
            val available = data["available"] == true
            val stats = data["session"] as? Map<*, *> ?: emptyMap<String, Any>()
            done(Journey(available, if (available) parseHistory(data) else emptyList(),
                more = available && data["more"] == true,
                nextBeforeAtMs = (data["nextBeforeAtMs"] as? Number)?.toLong(),
                distanceMeters = (stats["distanceMeters"] as? Number)?.toDouble(),
                maxSpeedKmh = (stats["maxSpeedKmh"] as? Number)?.toDouble(),
                movingMs = (stats["movingMs"] as? Number)?.toLong(),
                stationaryMs = (stats["stationaryMs"] as? Number)?.toLong()))
        }
    }
    fun savePlace(uid: String, name: String, address: String, point: Position, radiusMeters: Int,
                  done: (Boolean) -> Unit) {
        if (radiusMeters !in 10..1000) { done(false); return }
        val placeId = UUID.randomUUID().toString().take(36)
        call(uid, "manageSafetyPlaceV3", mapOf("action" to "set", "placeId" to placeId,
            "name" to name.take(45), "address" to address.take(160), "latitude" to point.latitude,
            "longitude" to point.longitude, "radiusMeters" to radiusMeters)) {
            done(it?.get("saved") == true)
        }
    }
    fun updatePlace(uid: String, placeId: String, name: String, address: String, point: Position,
                    radiusMeters: Int, done: (Boolean) -> Unit) {
        if (!Regex("[a-z0-9-]{1,40}").matches(placeId) ||
            radiusMeters !in 10..1000) { done(false); return }
        call(uid, "manageSafetyPlaceV3", mapOf("action" to "set", "placeId" to placeId,
            "name" to name.take(45), "address" to address.take(160), "latitude" to point.latitude,
            "longitude" to point.longitude, "radiusMeters" to radiusMeters)) {
            done(it?.get("saved") == true)
        }
    }
    fun deletePlace(uid: String, id: String, done: (Boolean) -> Unit) {
        call(uid, "manageSafetyPlaceV3", mapOf("action" to "delete", "placeId" to id)) {
            done(it?.get("saved") == true)
        }
    }
    fun clear(uid: String, done: (Boolean, Boolean) -> Unit) {
        call(uid, "clearSafetyLocationHistoryV3", emptyMap()) {
            done(it?.get("deleted") is Number, it?.get("more") == true)
        }
    }
}

```

---

## `tools/safety_pass24_ack_smoke.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

/** JVM-only regression harness: no Android SDK, Firebase, or network needed. */
fun main() {
    val first = "6b267678-82df-46f0-a5a2-aaebcf117ecd"
    val second = "16e9ec71-2f65-46b0-a93d-7c49e857558e"
    val expected = listOf(first, second)
    val cases = listOf(
        "complete batch" to (expected to listOf(first, second)),
        "reordered complete batch" to (expected to listOf(second, first)),
        "partial acknowledgement" to (expected to listOf(first)),
        "duplicated acknowledgement" to (expected to listOf(first, first)),
        "unexpected acknowledgement" to (expected to listOf(first, "other-id")),
        "non-string acknowledgement" to (expected to listOf(first, 4)),
        "missing acknowledgement" to (expected to null),
        "empty submitted batch" to (emptyList<String>() to emptyList<String>()),
        "duplicate submitted IDs" to (listOf(first, first) to listOf(first, first)),
        "blank acknowledgement" to (expected to listOf(first, ""))
    )
    for ((index, item) in cases.withIndex()) {
        val (label, parts) = item
        val (sent, received) = parts
        val shouldPass = index <= 1
        val actual = SafetyBatchAcknowledgement.matches(sent, received)
        check(actual == shouldPass) { "$label: expected $shouldPass but got $actual" }
        println("PASS: $label")
    }
}

```

---

## `tools/safety_pass24_lifecycle.test.cjs`

```javascript
"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..", "app", "src", "main", "java",
  "com", "kutchmuslim", "enterprise", "features", "safety");
const source = file => fs.readFileSync(path.join(root, file), "utf8");

test("explicit local Stop purges encrypted queue even when no running service exists", () => {
  const service = source("SafetyLocationService.kt");
  const queue = source("SafetyOfflineQueue.kt");
  const stop = service.slice(service.indexOf("fun stop(context: Context)"),
    service.indexOf("override fun onBind"));
  assert.match(stop, /SafetyOfflineQueue\.clearAll\(context\)/);
  assert.match(stop, /SafetyGeofenceManager\.unregister\(context\)/);
  assert.match(stop, /SafetyMotionRecognition\.unregister\(context\)/);
  assert.match(stop, /context\.stopService/);
  assert.match(queue, /fun clearAll\(context: Context\): Boolean/);
  assert.match(queue, /\.edit\(\)\.clear\(\)\.commit\(\)/);
});

test("expired, revoked or manually stopped session clears queued samples", () => {
  const service = source("SafetyLocationService.kt");
  const cleanup = service.slice(service.indexOf("private fun endSession("),
    service.indexOf("override fun onDestroy"));
  assert.match(cleanup, /queue\?\.clear\(\)/);
  assert.match(cleanup, /SafetyGeofenceManager\.unregister\(this\)/);
  assert.match(cleanup, /SafetyMotionRecognition\.unregister\(this\)/);
  assert.match(cleanup, /stopSelf\(\)/);
});

test("unexpected Android shutdown keeps encrypted samples for manual authorized Resume", () => {
  const service = source("SafetyLocationService.kt");
  const destruction = service.slice(service.indexOf("override fun onDestroy"),
    service.indexOf("private fun createNotificationChannel"));
  assert.doesNotMatch(destruction, /SafetyOfflineQueue\.clearAll\(this\)|queue\?\.clear\(\)/);
  assert.match(destruction, /SafetyGeofenceManager\.unregister\(this\)/);
  assert.match(destruction, /SafetyMotionRecognition\.unregister\(this\)/);
});

test("malformed or partial backend acknowledgements never complete a batch", () => {
  const repository = source("SafetyLocationRepository.kt");
  const validator = source("SafetyBatchAcknowledgement.kt");
  assert.match(repository, /SafetyBatchAcknowledgement\.matches\(samples\.map \{ it\.id \}, rawAck\)/);
  assert.match(repository, /done\(SendFeedback\(SendResult\.STOP\)\)/);
  assert.match(validator, /rawAcknowledgements\.size != sentIds\.size/);
  assert.match(validator, /acknowledged == sentIds\.toSet\(\)/);
});

```

---

# KMC Safety — Pass 24: stop hygiene and offline acknowledgement

**Date:** 15 November 2026  
**Baseline:** Safety Original Requirements Parity Pass 23 complete source  
**Scope:** Existing Safety module only. Approved UI, consent rules, server functions and original feature requirements were not changed. No live Firebase deployment.

## Changes actually made

1. **Explicit Stop cleans encrypted GPS data even if the tracking service was destroyed earlier.** `SafetyLocationService.stop(context)` now purges the app-private Safety offline queue and unregisters geofences and motion recognition before stopping the service. `SafetyOfflineQueue.clearAll(context)` affects only the dedicated Safety queue preferences, not profile records or unrelated app data.
2. **Unexpected Android termination is handled differently from an explicit Stop.** `onDestroy()` removes local subscriptions, geofences, activity updates and memory references, but does not intentionally erase encrypted queued samples. They can only be retried after a member manually resumes the *same still-active server-authorized sharing session*. No silent restart.
3. **Malformed server acknowledgements fail closed.** A new pure Kotlin `SafetyBatchAcknowledgement` contract requires the backend to acknowledge exactly the IDs sent, one time each. A partial, duplicate, missing or wrong acknowledgement stops local sharing rather than looping, purging or incorrectly treating the batch as delivered.
4. Added a runnable Kotlin/JVM smoke harness and source-level lifecycle regression tests.

## Verification actually executed here

| Check | Result |
|---|---|
| Gradle `:app:compileDebugKotlin --offline` | **Blocked before compilation**: DNS failure for `services.gradle.org` (Gradle 9.6 distribution absent) |
| Backend Node automated suite | **493 passed; 0 failed** |
| Offline Firebase security source checks | **31 passed; 0 failed** |
| Source/tool contracts (including 4 new tests) | **196 passed; 0 failed** |
| New Kotlin acknowledgement smoke scenarios | **10 passed; 0 failed** (standalone JVM compilation only) |
| JS syntax check | **Passed** |
| APK/AAB build, instrumentation, Firebase Emulator and physical GPS tests | **NOT run** |

Logs: `verification/pass24/`.

## Remaining essential release gates

- Run complete Android debug/release compilation and instrumentation on Windows with local **Gradle 9.6, JDK 21 and Android SDK 37**, resolving actual Kotlin/Compose errors from the resulting build log.
- Build isolated Firebase staging; deploy the staging-only functions/rules/indexes and verify two-member approval, revocation, timeline pagination, FCM receipt and SOS human acknowledgement.
- Test on emulator and at least two real Android phones: explicit Stop from app and notification, process kill/manual Resume, queue discard after revocation, offline 5/30/90-min, foreground/background restrictions, geofence radius, route deviation, transport labeling, GPS accuracy, SOS delivery and user confirmation.
- Never treat an FCM send receipt as guaranteed delivery or human acknowledgement; avoid life-safety promises. The app is **NOT production-ready**.

## Windows next action

From the existing project root (do not deploy to production):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Check `verification/pass24/android_compile_attempt.log` for the environment failure observed here. Only Windows/SDK build output can establish Kotlin/Compose compiler readiness.
