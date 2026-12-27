
package com.kutchmuslim.enterprise.features.emergency.ambulance

import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/**
 * Ambulance Firebase layer.
 *
 * Listings:
 * listCommunityPublicListingsV2
 *
 * Requests:
 * requestCommunityAmbulanceV2
 *
 * The backend owns Firestore reads, consent checks and writes.
 */
internal class AmbulanceRepository(
    private val verifiedUid: String,
    private val localOnly: Boolean = false,
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance("asia-south1")
) {
    val ambulances = mutableStateListOf<AmbulanceListing>()

    var loading by mutableStateOf(false)
        private set

    var loaded by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var hasMore by mutableStateOf(true)
        private set

    private var cursor: String? = null
    private var generation = 0
    private var forceNext = false

    private fun authenticated(): Boolean =
        verifiedUid.isNotBlank() &&
                FirebaseAuth.getInstance().currentUser?.uid == verifiedUid

    fun refresh() {
        forceNext = true
        generation++
        cursor = null
        hasMore = true
        loaded = false
        loading = false
        error = null
        load()
    }

    fun load() {
        if (loading || !hasMore) return

        if (!authenticated()) {
            error = "Please sign in to view ambulances."
            loaded = true
            hasMore = false
            return
        }

        loading = true
        error = null

        val serial = ++generation
        val previousCursor = cursor

        val request = buildMap<String, Any> {
            put("category", "ambulance")
            put("limit", 20)

            if (!previousCursor.isNullOrBlank()) {
                put("cursor", previousCursor)
            }
        }

        val force = forceNext
        forceNext = false
        com.kutchmuslim.enterprise.features.shared.OfflineDirectoryLoader.request(
            callable = "listCommunityPublicListingsV2",
            args = request,
            force = force,
            localOnly = localOnly,
            onSuccess = success@{ data ->
                if (
                    serial != generation ||
                    !authenticated()
                ) return@success

                loading = false
                loaded = true

                val items = data["records"] as? List<*>

                if (items == null) {
                    error = "Invalid ambulance directory response."
                    return@success
                }

                if (previousCursor == null) ambulances.clear()
                val existing = ambulances.map { it.id }.toHashSet()

                items.forEach { item ->
                    val fields = item as? Map<*, *>
                        ?: return@forEach

                    val listing = fields.toAmbulanceListing()
                        ?: return@forEach

                    if (existing.add(listing.id)) {
                        ambulances.add(listing)
                    }
                }

                val next = data["cursor"] as? String
                hasMore = !next.isNullOrBlank() &&
                        next != previousCursor
                cursor = next
                error = null
            },
            onFailure = { message ->
                if (serial == generation && authenticated()) {
                    loading = false
                    loaded = true
                    error = message
                }
            }
        )
    }

    /**
     * Reuses one request UUID for retries of the same booking.
     * The server enforces idempotency and rate limits.
     */
    fun submitBooking(
        serviceId: String,
        requestId: String,
        draft: AmbulanceDraft,
        bilingual: Map<String, BilingualText>,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (!authenticated()) {
            onFailure("Please sign in again.")
            return
        }

        if (
            serviceId.isBlank() ||
            requestId.isBlank() ||
            !AmbulancePolicy.valid(draft)
        ) {
            onFailure("Please check the booking details.")
            return
        }

        val translations = AmbulancePolicy.bilingualPayload(
            draft,
            bilingual
        )

        if (translations == null) {
            onFailure("Please review the bilingual fields.")
            return
        }

        val request = mutableMapOf<String, Any>(
            "serviceId" to serviceId,
            "requestId" to requestId,
            "patientName" to draft.patientName.trim(),
            "mobile" to draft.mobile,
            "pickupLocation" to draft.pickupLocation.trim(),
            "dropLocation" to draft.destination.trim(),
            "requiredDateTime" to draft.requiredDateTime.trim(),
            "notes" to draft.notes.trim()
        )

        if (translations.isNotEmpty()) {
            request["bilingualFields"] = translations
        }

        functions.getHttpsCallable(
            "requestCommunityAmbulanceV2"
        ).call(request)
            .addOnSuccessListener { result ->
                if (!authenticated()) return@addOnSuccessListener

                val data = result.data as? Map<*, *>
                val confirmedId = data?.get("requestId") as? String
                val status = data?.get("status") as? String

                if (
                    confirmedId == requestId &&
                    status.equals("Pending", ignoreCase = true)
                ) {
                    onSuccess()
                } else {
                    onFailure("Invalid booking response.")
                }
            }
            .addOnFailureListener { failure ->
                if (!authenticated()) return@addOnFailureListener
                onFailure(ambulanceError(failure))
            }
    }
}

private fun Map<*, *>.toAmbulanceListing(): AmbulanceListing? {
    fun value(key: String): String =
        this[key]?.toString()?.trim().orEmpty()

    val id = value("id")

    if (
        id.isBlank() ||
        value("category") != "ambulance" ||
        !value("status").equals("Approved", true)
    ) return null

    val name = value("name").ifBlank {
        value("serviceName")
    }

    val location = value("location").ifBlank {
        listOf(
            value("cityVillage"),
            value("taluka")
        ).filter(String::isNotBlank)
            .distinct()
            .joinToString(", ")
    }

    return AmbulanceListing(
        id = id,
        name = name,
        location = location,
        type = value("ambulanceType").ifBlank {
            value("serviceName")
        },
        phone = value("phone")
    )
}

private fun ambulanceError(error: Exception): String {
    return when (
        (error as? FirebaseFunctionsException)?.code
    ) {
        FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
            "Ambulance service is not enabled or is no longer available."

        FirebaseFunctionsException.Code.UNAUTHENTICATED ->
            "Please sign in again."

        FirebaseFunctionsException.Code.PERMISSION_DENIED ->
            "An active, verified account is required."

        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
            "Too many requests. Please try later."

        FirebaseFunctionsException.Code.NOT_FOUND ->
            "The selected ambulance listing is unavailable."

        FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
            "Please check the booking details."

        FirebaseFunctionsException.Code.UNAVAILABLE ->
            "Ambulance service is temporarily unavailable."

        else -> "Ambulance request failed. Please retry."
    }
}
