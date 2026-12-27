package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Explicit, independently revocable privacy permissions for activated members. */
@Composable
internal fun MemberPrivacyConsentCard(
    uid: String,
    profile: Map<String, Any?>,
    gu: Boolean,
    enabled: Boolean,
    onMessage: (String) -> Unit
) {
    val options = listOf(
        Triple("memberSearch", "memberSearchConsent",
            if (gu) "સભ્ય ID દ્વારા મારી માહિતી શોધવાની મંજૂરી" else "Find me by Member ID"),
        Triple("familyTree", "familyTreeSharingConsent",
            if (gu) "પરિવારના સંબંધીઓ સાથે માહિતી શેર કરો" else "Share limited Family Tree details"),
        Triple("leadershipListing", "leadershipPublicListingConsent",
            if (gu) "મંજૂર નેતૃત્વની યાદીમાં નામ દર્શાવો" else "Publish my approved leadership listing"),
        Triple("leadershipPhone", "leadershipPublicPhoneConsent",
            if (gu) "નેતૃત્વની યાદીમાં ફોન નંબર દર્શાવો" else "Show my phone in leadership listing"),
        Triple("bloodDonorListing", "bloodDonorListingConsent",
            if (gu) "રક્તદાતાની જાહેર યાદીમાં નામ બતાવો" else "Include me in the blood donor directory"),
        Triple("professionalListing", "professionalListingConsent",
            if (gu) "માન્ય વ્યાવસાયિક સેવાઓમાં મારું નામ બતાવો" else "Include me in approved professional listings"),
        Triple("bloodDonorPhone", "bloodDonorPhoneConsent",
            if (gu) "રક્તદાતા યાદીમાં મારો ફોન નંબર બતાવો" else "Show my phone in the blood donor directory"),
        Triple("professionalPhone", "professionalPhoneConsent",
            if (gu) "માન્ય વ્યાવસાયિક યાદીમાં મારો ફોન નંબર બતાવો" else "Show my phone in approved professional listings")
    )
    val local = remember(uid) { mutableStateMapOf<String, String>() }
    var pending by remember(uid) { mutableStateOf<String?>(null) }

    LaunchedEffect(uid, options.map { it.second }.map { profile[it]?.toString() }) {
        if (pending == null) {
            options.forEach { (_, field, _) ->
                local[field] = (profile[field] as? String).orEmpty()
            }
        }
    }
    val uiOptions = options.map { (kind, field, title) ->
        val isPhone = kind in setOf("leadershipPhone", "bloodDonorPhone", "professionalPhone")
        val parentField = when (kind) {
            "bloodDonorPhone" -> "bloodDonorListingConsent"
            "professionalPhone" -> "professionalListingConsent"
            else -> "leadershipPublicListingConsent"
        }
        val allowPhone = (local[parentField] ?: profile[parentField]) == "Yes"
        val description = when (kind) {
            "memberSearch" -> if (gu) "માત્ર નામ, ઉંમર અને લિંગ; ફોન નંબર નહીં." else "Only name, age and gender; never your mobile number."
            "familyTree" -> if (gu) "માત્ર પરિવારના સંબંધીઓ માટે મર્યાદિત માહિતી." else "Limited details for connected family members."
            "leadershipListing" -> if (gu) "માત્ર માન્ય થયેલી નિમણૂક પ્રસિદ્ધ થશે." else "Only verified appointments can be published."
            else -> if (gu) "અલગ સંમતિ જરૂરી છે." else "Requires separate consent."
        }
        ConsentUiOption(
            kind, field, title, description,
            local[field] ?: (profile[field] as? String).orEmpty(),
            !isPhone || allowPhone
        )
    }
    MemberPrivacyConsentUi(
        gu = gu, enabled = enabled, pending = pending != null, options = uiOptions,
        onChange = { option, value ->
            if (pending == null && enabled && option.allowed) {
                pending = option.field
                MemberPrivacyConsentRepository.update(uid, option.kind, value == "Yes") { saved ->
                    if (saved) {
                        local[option.field] = value
                        if (value == "No") {
                            when (option.kind) {
                                "leadershipListing" -> local["leadershipPublicPhoneConsent"] = "No"
                                "bloodDonorListing" -> local["bloodDonorPhoneConsent"] = "No"
                                "professionalListing" -> local["professionalPhoneConsent"] = "No"
                            }
                        }
                    }
                    pending = null
                    onMessage(
                        if (saved) {
                            if (gu) "ગોપનીયતા પસંદગી સાચવાઈ" else "Privacy preference saved"
                        } else {
                            if (gu) "પસંદગી સાચવી શકાઈ નથી; ફરી પ્રયાસ કરો" else "Unable to update privacy. Please retry."
                        }
                    )
                }
            }
        }
    )
}
