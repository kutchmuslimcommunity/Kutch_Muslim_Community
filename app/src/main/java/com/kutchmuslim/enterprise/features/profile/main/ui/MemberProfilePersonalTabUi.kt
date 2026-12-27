package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp

/** Pure personal tab: owner identity and mutations are supplied as callbacks. */
@Composable
internal fun MemberProfilePersonalTabUi(
    gu: Boolean,
    editing: Boolean,
    age: Int?,
    memberName: String,
    memberId: String,
    avatar: Bitmap?,
    uploadingPhoto: Boolean,
    fromCache: Boolean,
    value: (String) -> String,
    onPhotoClick: () -> Unit,
    quickPreferences: @Composable () -> Unit,
    renderField: @Composable (String, String, String, Boolean, Boolean, Int) -> Unit,
    renderSelect: @Composable (String, String, String, String, String) -> Unit
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    @Composable
    fun Field(key: String, en: String, guLabel: String, number: Boolean = false,
              multiline: Boolean = false, limit: Int = 160) =
        renderField(key, en, guLabel, number, multiline, limit)
    @Composable
    fun Select(key: String, en: String, guLabel: String, category: String = key,
               taluka: String = "") = renderSelect(key, en, guLabel, category, taluka)
    // Photo only appears in Personal tab.
    MemberProfileIdentityUi(
            gu = gu,
            name = memberName,
            memberId = memberId,
            avatar = avatar,
            uploadingPhoto = uploadingPhoto,
            cached = fromCache,
            onPhotoClick = onPhotoClick
        )

    MainProfileSection(
        label("Personal Details", "વ્યક્તિગત વિગતો"), MainProfileTone.Personal
    ) {
        Field("name", "Name", "નામ")
        Field("surname", "Surname", "અટક")

        // DOB is identity/statistics data; a separate
        // verified correction workflow is required.
        MainProfileReadLine(
            label("Date of Birth", "જન્મ તારીખ"),
            value("dob")
        )

        MainProfileReadLine(
            label(
                "Current Age",
                "હાલની ઉંમર"
            ),
            age?.let {
                "$it ${label("years", "વર્ષ")}"
            }.orEmpty()
        )

        // Phone ownership must be verified separately.
        MainProfileReadLine(
            label("Mobile Number", "મોબાઇલ નંબર"),
            value("mobile")
        )
        if (editing) {
            Text(
                label(
                    "Mobile and birth-date changes require identity verification.",
                    "મોબાઇલ અને જન્મ તારીખ બદલવા ઓળખ ચકાસણી જરૂરી છે."
                ),
                color = Muted,
                fontSize = 11.sp
            )
        }

        MainProfileReadLine(label("Gender", "લિંગ"), value("gender"))
        if (editing) Text(label("Gender corrections need an identity-safe workflow.", "લિંગ સુધારવા ઓળખ સુરક્ષિત પ્રક્રિયા જરૂરી છે."), color = Muted, fontSize = 11.sp)
    }

    MainProfileSection(label("Health & Personal Status", "આરોગ્ય અને વ્યક્તિગત સ્થિતિ"), MainProfileTone.Health) {
        Select(
            "bloodGroup",
            "Blood Group",
            "બ્લડ ગ્રુપ"
        )

        if ((age ?: -1) >= 18) {
            Select(
                "maritalStatus",
                "Marital Status",
                "વૈવાહિક સ્થિતિ"
            )
        }

        Select(
            "hasDisability",
            "Disability",
            "દિવ્યાંગતા",
            category = "yesNo"
        )

        if (value("hasDisability") == "Yes") {
            Select(
                "disabilityType",
                "Disability Type",
                "દિવ્યાંગતાનો પ્રકાર"
            )
            Select(
                "disabilityPercentage",
                "Disability Percentage",
                "દિવ્યાંગતા ટકાવારી"
            )
        }

    }

    MainProfileSection(label("Residence", "રહેઠાણ"), MainProfileTone.Location) {
        Select(
            "taluka",
            "Taluka",
            "તાલુકો"
        )
        Select(
            "cityVillage",
            "City / Village",
            "શહેર / ગામ",
            taluka = value("taluka")
        )
    }

    quickPreferences()
}
