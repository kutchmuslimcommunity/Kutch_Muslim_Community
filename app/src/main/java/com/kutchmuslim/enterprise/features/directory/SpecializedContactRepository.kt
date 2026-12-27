package com.kutchmuslim.enterprise.features.directory

import com.google.firebase.functions.FirebaseFunctions

/** All contact and image grants are computed in authenticated Cloud Functions. */
internal data class ContactRequestRecord(
    val id: String,
    val name: String,
    val status: String,
    val mobile: String,
    val canViewPhotos: Boolean
)

internal data class ContactRequestsPage(
    val requests: List<ContactRequestRecord>,
    val nextCursor: String?
)

internal data class ApprovedPhoto(val title: String, val url: String)

internal class SpecializedContactRepository {
    private val functions = FirebaseFunctions.getInstance("asia-south1")

    private fun invoke(
        name: String,
        params: Map<String, Any>,
        complete: (Map<*, *>?, String?) -> Unit
    ) {
        functions.getHttpsCallable(name).call(params)
            .addOnSuccessListener { result ->
                val value = result.data as? Map<*, *>
                if (value != null) complete(value, null)
                else complete(null, "Unexpected response")
            }
            .addOnFailureListener { failure ->
                complete(null, failure.localizedMessage ?: "Request failed")
            }
    }

    fun request(type: String, targetUid: String, complete: (String?) -> Unit) {
        invoke("requestEnterpriseContact", mapOf("type" to type, "targetUid" to targetUid)) {
            _, problem -> complete(problem)
        }
    }

    fun respond(id: String, action: String, complete: (String?) -> Unit) {
        invoke("respondEnterpriseContact", mapOf("requestId" to id, "action" to action)) {
            _, problem -> complete(problem)
        }
    }

    fun list(
        type: String,
        direction: String,
        cursor: String? = null,
        complete: (ContactRequestsPage?, String?) -> Unit
    ) {
        val params = mutableMapOf<String, Any>("type" to type, "direction" to direction)
        if (!cursor.isNullOrBlank()) params["cursor"] = cursor
        invoke("listEnterpriseContactRequests", params) {
            response, problem ->
            if (response == null) {
                complete(null, problem)
                return@invoke
            }
            val values = response["requests"] as? List<*>
            if (values == null) {
                complete(null, "Invalid request list")
                return@invoke
            }
            val items = values.mapNotNull { raw ->
                val record = raw as? Map<*, *> ?: return@mapNotNull null
                val id = record["id"]?.toString().orEmpty()
                if (id.isBlank()) return@mapNotNull null
                ContactRequestRecord(
                    id = id,
                    name = record["name"]?.toString().orEmpty(),
                    status = record["status"]?.toString().orEmpty(),
                    mobile = record["mobile"]?.toString().orEmpty(),
                    canViewPhotos = record["canViewPhotos"] == true
                )
            }
            val nextCursor = (response["nextCursor"] as? String)?.takeIf { it.isNotBlank() }
            complete(ContactRequestsPage(items, nextCursor), null)
        }
    }

    fun approvedPhotosForRequest(
        requestId: String,
        complete: (List<ApprovedPhoto>?, String?) -> Unit
    ) {
        invoke("getEnterpriseApprovedMatrimonialPhotos", mapOf("requestId" to requestId)) {
            response, problem ->
            if (response == null) {
                complete(null, problem)
                return@invoke
            }
            val values = response["photos"] as? List<*>
            if (values == null) {
                complete(null, "Invalid photo response")
                return@invoke
            }
            val items = values.mapNotNull { raw ->
                val record = raw as? Map<*, *> ?: return@mapNotNull null
                val url = record["url"] as? String ?: return@mapNotNull null
                // Accept only signed HTTPS links returned by our authenticated callable.
                if (!url.startsWith("https://")) return@mapNotNull null
                ApprovedPhoto(record["title"]?.toString().orEmpty(), url)
            }
            complete(items, null)
        }
    }
}
