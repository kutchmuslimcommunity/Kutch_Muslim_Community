package com.kutchmuslim.enterprise.features.safety

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID

/** Network transport only. Safety membership and consent are authorized on the server. */
internal object SafetyRepository {
    data class Relationship(
        val id: String,
        val direction: String,
        val memberId: String,
        val status: String,
        val mode: String = "Standard",
        val signal: String? = null,
        val signalAtMs: Long? = null,
        val sosLocation: SafetyLocationRepository.Position? = null,
        val sosAcknowledged: Boolean = false
    )

    data class SosDelivery(val atMs: Long, val approved: Int, val fcmAccepted: Int,
        val deviceReceived: Int, val acknowledged: Int)
    data class Snapshot(val relationships: List<Relationship>, val truncated: Boolean,
        val pushEnabled: Boolean, val mySosStatus: SosDelivery? = null)

    val TRACKING_MODES = listOf("Standard", "Child", "Elderly", "Emergency")
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun signedIn(uid: String) = uid.isNotBlank() &&
        FirebaseAuth.getInstance().currentUser?.uid == uid

    private fun invoke(uid: String, name: String, args: Map<String, Any>,
        callback: (Map<*, *>?) -> Unit) {
        if (!signedIn(uid)) { callback(null); return }
        val callable = when (name) {
            "listMySafetyTrackingV2" -> functions.getHttpsCallable("listMySafetyTrackingV2")
            "requestSafetyTrackingV2" -> functions.getHttpsCallable("requestSafetyTrackingV2")
            "decideSafetyTrackingV2" -> functions.getHttpsCallable("decideSafetyTrackingV2")
            "revokeSafetyTrackingV2" -> functions.getHttpsCallable("revokeSafetyTrackingV2")
            "publishSafetySignalV2" -> functions.getHttpsCallable("publishSafetySignalV2")
            "setSafetyPushOptInV2" -> functions.getHttpsCallable("setSafetyPushOptInV2")
            "acknowledgeSafetySosV3" -> functions.getHttpsCallable("acknowledgeSafetySosV3")
            "confirmSafetyPushReceivedV4" -> functions.getHttpsCallable("confirmSafetyPushReceivedV4")
            else -> { callback(null); return }
        }
        callable.call(args)
            .addOnSuccessListener { response ->
                callback(if (signedIn(uid)) response.data as? Map<*, *> else null)
            }
            .addOnFailureListener { callback(null) }
    }

    fun load(uid: String, done: (Snapshot?) -> Unit) {
        invoke(uid, "listMySafetyTrackingV2", emptyMap()) { data ->
            val rows = data?.get("relationships") as? List<*>
            if (rows == null) { done(null); return@invoke }
            done(Snapshot(rows.mapNotNull { item ->
                val row = item as? Map<*, *> ?: return@mapNotNull null
                val id = row["requestId"] as? String ?: return@mapNotNull null
                val memberId = row["memberId"] as? String ?: return@mapNotNull null
                val direction = row["direction"] as? String ?: return@mapNotNull null
                val status = row["status"] as? String ?: return@mapNotNull null
                if (!Regex("[0-9]{8}").matches(memberId) ||
                    !Regex("[a-fA-F0-9-]{36}").matches(id) ||
                    direction !in setOf("incoming", "outgoing") ||
                    status !in setOf("pending", "accepted", "rejected", "revoked", "expired"))
                    return@mapNotNull null
                val loc = row["sosLocation"] as? Map<*, *>
                val sosPoint = if (loc == null) null else {
                    val lat = (loc["latitude"] as? Number)?.toDouble()
                    val lon = (loc["longitude"] as? Number)?.toDouble()
                    val accuracy = (loc["accuracyMeters"] as? Number)?.toDouble()
                    val at = (loc["atMs"] as? Number)?.toLong()
                    if (lat != null && lon != null && accuracy != null && at != null &&
                        lat in -90.0..90.0 && lon in -180.0..180.0)
                        SafetyLocationRepository.Position(lat,lon,accuracy,at,
                            batteryPercent = (loc["batteryPercent"] as? Number)?.toInt(),
                            speedKmh = (loc["speedKmh"] as? Number)?.toDouble())
                    else null
                }
                Relationship(id, direction, memberId, status,
                    (row["mode"] as? String)?.takeIf { it in TRACKING_MODES } ?: "Standard",
                    (row["signal"] as? String)?.takeIf { it in setOf("SAFE", "HELP", "SOS") },
                    (row["signalAtMs"] as? Number)?.toLong(), sosPoint,
                    row["sosAcknowledged"] == true)
            }, data["truncated"] == true, data["pushEnabled"] == true,
                (data["mySosStatus"] as? Map<*, *>)?.let { status ->
                    val at=(status["atMs"] as? Number)?.toLong() ?: return@let null
                    SosDelivery(at, (status["approvedCount"] as? Number)?.toInt() ?: 0,
                        (status["pushAcceptedCount"] as? Number)?.toInt() ?: 0,
                        (status["deviceReceivedCount"] as? Number)?.toInt() ?: 0,
                        (status["acknowledgedCount"] as? Number)?.toInt() ?: 0)
                }))
        }
    }

    fun invite(uid: String, memberId: String, mode: String, done: (Boolean) -> Unit) {
        if (!Regex("[0-9]{8}").matches(memberId) || mode !in TRACKING_MODES) { done(false); return }
        invoke(uid, "requestSafetyTrackingV2", mapOf(
            "requestId" to UUID.randomUUID().toString(), "targetMemberId" to memberId, "mode" to mode
        )) { done(it?.get("submitted") == true) }
    }

    fun decide(uid: String, id: String, accept: Boolean, done: (Boolean) -> Unit) {
        invoke(uid, "decideSafetyTrackingV2",
            mapOf("requestId" to id, "decision" to if (accept) "accept" else "reject")) {
            done(it?.get("status") == if (accept) "accepted" else "rejected")
        }
    }

    fun revoke(uid: String, id: String, done: (Boolean) -> Unit) {
        invoke(uid, "revokeSafetyTrackingV2", mapOf("requestId" to id)) {
            done(it?.get("revoked") == true)
        }
    }

    fun pushOptIn(uid: String, enabled: Boolean, done: (Boolean) -> Unit) {
        if (!enabled) {
            invoke(uid, "setSafetyPushOptInV2", mapOf("enabled" to false)) {
                done(it?.get("enabled") == false)
            }
            return
        }
        if (!signedIn(uid)) { done(false); return }
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (!signedIn(uid) || token.length !in 80..2048) { done(false); return@addOnSuccessListener }
                invoke(uid, "setSafetyPushOptInV2", mapOf("enabled" to true, "token" to token)) {
                    done(it?.get("enabled") == true)
                }
            }.addOnFailureListener { done(false) }
    }

    fun signal(uid: String, kind: String,
               location: SafetyLocationRepository.Position? = null,
               done: (Boolean) -> Unit) {
        if (kind !in setOf("SAFE", "HELP", "SOS")) { done(false); return }
        val args = mutableMapOf<String, Any>("kind" to kind)
        if (kind == "SOS" && location != null &&
            System.currentTimeMillis() - location.atMs in 0L..120000L &&
            location.accuracyMeters in 0.0..1000.0) {
            val point = mutableMapOf<String, Any>(
                "latitude" to location.latitude, "longitude" to location.longitude,
                "accuracyMeters" to location.accuracyMeters, "sampledAtMs" to location.atMs)
            if (location.batteryPercent?.let { it in 0..100 } == true && location.speedKmh != null &&
                location.speedKmh in 0.0..180.0) {
                point["batteryPercent"] = requireNotNull(location.batteryPercent)
                point["speedKmh"] = location.speedKmh
            }
            args["location"] = point
        }
        invoke(uid, "publishSafetySignalV2", args) {
            done(it?.get("recorded") == true && it["deliveryConfirmed"] == false)
        }
    }
    fun confirmPushReceived(uid: String, receiptId: String) {
        if (!Regex("[a-fA-F0-9-]{36}").matches(receiptId)) return
        invoke(uid, "confirmSafetyPushReceivedV4", mapOf("receiptId" to receiptId)) { }
    }
    fun acknowledgeSos(uid: String, targetMemberId: String, atMs: Long,
                       done: (Boolean) -> Unit) {
        if (!Regex("[0-9]{8}").matches(targetMemberId) || atMs <= 0) {
            done(false); return
        }
        invoke(uid, "acknowledgeSafetySosV3", mapOf(
            "targetMemberId" to targetMemberId, "sosAtMs" to atMs)) {
            done(it?.get("acknowledged") == true)
        }
    }
}
