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
