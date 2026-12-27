package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable
import java.util.Calendar

/** Uses the existing member donation fields, not a duplicate health record. */
@Composable
internal fun MemberProfileController.BloodDonationProfileScreen() {
    Section(label("Blood Donation Details", "રક્તદાનની વિગતો")) {
        ReadLine(label("Blood Group", "રક્ત જૂથ"), field("bloodGroup"))
        BloodDonationDetailsUi(gu, editing, ::field, nextBloodDate?.let(::printDate),
            nextBloodDate?.let { !it.after(Calendar.getInstance()) },
            { change("lastBloodDonationDate", it) },
            { pickingDateFor = "lastBloodDonationDate" }, ::beginEdit)
    }
}
