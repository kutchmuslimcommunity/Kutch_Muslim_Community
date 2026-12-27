package com.kutchmuslim.enterprise.features.help

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.localizedText
import com.kutchmuslim.enterprise.features.shared.localizedFirst

/** All ambulance booking transport and authentication checks live outside Compose UI. */
internal class HelpRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun requestAmbulance(
        verifiedUid: String,
        serviceId: String,
        draft: AmbulanceRequestDraft,
        bilingualDrafts: Map<String, BilingualText>,
        requestId: String,
        onSuccess: () -> Unit,
        onFailure: () -> Unit
    ) {
        if (verifiedUid.isBlank() || auth.currentUser?.uid != verifiedUid ||
            serviceId.isBlank() || !HelpRequestPolicy.valid(draft)) {
            onFailure()
            return
        }
        val bilingualPayload = AmbulanceBilingualPolicy.payload(draft, bilingualDrafts)
        if (bilingualPayload == null) { onFailure(); return }
        val payload = mutableMapOf<String, Any>(
                "serviceId" to serviceId,
                "requestId" to requestId,
                "patientName" to draft.patientName.trim(),
                "mobile" to draft.mobile,
                "pickupLocation" to draft.pickupLocation.trim(),
                "dropLocation" to draft.destination.trim(),
                "requiredDateTime" to draft.requiredDateTime.trim(),
                "notes" to draft.notes.trim()
            )
        if (bilingualPayload.isNotEmpty()) payload["bilingualFields"] = bilingualPayload
        functions.getHttpsCallable("requestCommunityAmbulanceV2").call(payload)
            .addOnSuccessListener { onSuccess() }.addOnFailureListener { onFailure() }
    }

    fun newRequestId(): String = UUID.randomUUID().toString()
}

/** Converts server-approved directory DTOs into stable UI-only models. */
internal fun PublicRecord.asHelpDirectoryItem(tab: Int, language: String = "en"): HelpDirectoryItem {
    val name = when (tab) {
        0 -> listOf(localizedText("name", language), localizedText("surname", language))
            .filter(String::isNotBlank).joinToString(" ")
        1 -> localizedFirst(language, "name", "serviceName", "providerName")
        else -> localizedFirst(language, "name", "fullName")
    }
    val location = if (tab == 1) localizedFirst(language, "location", "cityVillage", "taluka") else
        listOf(localizedText("taluka", language), localizedFirst(language, "cityVillage", "village"))
            .filter(String::isNotBlank).joinToString(", ")
    return HelpDirectoryItem(
        id = id, name = name, bloodGroup = text("bloodGroup"),
        gender = text("gender"), age = text("age"), location = location,
        // Phone, blood group, and verification status must remain canonical, never translated.
        phone = first("phone", "mobile", "contact", "workPhone"),
        service = localizedFirst(language, "ambulanceType", "type", "description"),
        specialization = localizedFirst(language, "speciality", "specialization", "serviceName"),
        organisation = localizedFirst(language, "organisation", "businessName", "clinicName"),
        timings = text("timings"), verified = fields["verified"] == true
    )
}
