package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

internal fun specializedPageTitle(type: String, gu: Boolean): String = when (type) {
    "career" -> if (gu) "કારકિર્દી પ્રોફાઇલ" else "Career Profile"
    "matrimonial" -> if (gu) "લગ્ન પ્રોફાઇલ" else "Matrimonial Profile"
    "doctor" -> if (gu) "ડૉક્ટર પ્રોફાઇલ" else "Doctor Profile"
    "lawyer" -> if (gu) "વકીલ પ્રોફાઇલ" else "Lawyer / Advocate Profile"
    "political" -> if (gu) "રાજકીય આગેવાન પ્રોફાઇલ" else "Political Leader Profile"
    "samajik" -> if (gu) "સામાજિક આગેવાન પ્રોફાઇલ" else "Samajik Leader Profile"
    "blood" -> if (gu) "રક્તદાન પ્રોફાઇલ" else "Blood Donation Profile"
    "other" -> if (gu) "અન્ય પ્રોફાઇલ" else "Other Profile"
    else -> if (gu) "વિશિષ્ટ પ્રોફાઇલ" else "Specialized Profile"
}

@Composable
internal fun MemberProfileController.SpecializedProfilePage(type: String, onBrowse: ((String) -> Unit)?) {
    when (type) {
        "career" -> CareerProfileScreen(onBrowse)
        "matrimonial" -> MatrimonialProfileScreen(onBrowse)
        "doctor" -> DoctorProfileScreen(onBrowse)
        "lawyer" -> LawyerProfileScreen(onBrowse)
        "political" -> PoliticalLeaderProfileScreen(onBrowse)
        "samajik" -> SamajikLeaderProfileScreen(onBrowse)
        "blood" -> BloodDonationProfileScreen()
        "other" -> OtherProfileScreen(onBrowse)
        else -> SpecializedProfilesMenuUi(gu, categories, ::openSpecialized)
    }
}
