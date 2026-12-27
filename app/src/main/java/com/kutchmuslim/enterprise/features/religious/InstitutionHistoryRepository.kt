package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.functions.FirebaseFunctions

/** Owner-only callable transport; never reads private submissions from client Firestore. */
internal object InstitutionHistoryRepository {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    internal data class ContactConsent(
        val publicConsent: Boolean,
        val verifiedContact: Boolean,
        val hasContact: Boolean,
        val revision: Int
    )

    fun getConsent(category: String, id: String, finished: (ContactConsent?, Boolean) -> Unit) {
        if (category !in setOf("masjids", "madresas") || id.isBlank()) {
            finished(null, false)
            return
        }
        functions.getHttpsCallable("getMyInstitutionContactConsentV2")
            .call(mapOf("category" to category, "id" to id))
            .addOnSuccessListener { response ->
                val item = response.data as? Map<*, *>
                val revision = item?.get("consentRevision") as? Number
                if (revision == null) {
                    finished(null, false)
                } else {
                    finished(ContactConsent(
                        publicConsent = item["publicConsent"] == true,
                        verifiedContact = item["verifiedContact"] == true,
                        hasContact = item["hasContact"] == true,
                        revision = revision.toInt()
                    ), true)
                }
            }
            .addOnFailureListener { finished(null, false) }
    }

    fun saveConsent(
        category: String,
        id: String,
        consent: ContactConsent,
        publish: Boolean,
        finished: (Boolean) -> Unit
    ) {
        if (category !in setOf("masjids", "madresas") || id.isBlank() ||
            (publish && !consent.verifiedContact)) {
            finished(false)
            return
        }
        functions.getHttpsCallable("setMyInstitutionContactConsentV2")
            .call(mapOf("category" to category, "id" to id,
                "publicConsent" to publish, "consentRevision" to consent.revision))
            .addOnSuccessListener { finished(true) }
            .addOnFailureListener { finished(false) }
    }
}
