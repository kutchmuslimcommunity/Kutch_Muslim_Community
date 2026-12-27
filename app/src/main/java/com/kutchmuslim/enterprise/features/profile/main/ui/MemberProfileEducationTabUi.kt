package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Education and work only. Positions belong to specialized profiles. */
@Composable
internal fun MemberProfileEducationTabUi(
    gu: Boolean,
    age: Int?,
    renderSelect: @Composable (String, String, String, String, String) -> Unit
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    @Composable
    fun Select(key: String, en: String, guLabel: String, category: String = key,
               taluka: String = "") = renderSelect(key, en, guLabel, category, taluka)
    MainProfileTabBanner(
        label("Professional", "વ્યવસાયિક"),
        label("Education & work", "શિક્ષણ અને વ્યવસાય"),
        MainProfileTone.Education
    )
    MainProfileSection(label("Education & Work", "શિક્ષણ અને વ્યવસાય"), MainProfileTone.Education) {
        if ((age ?: -1) >= 3) {
            Select(
                "education",
                "Education",
                "શિક્ષણ"
            )
            Select(
                "islamicQualification",
                "Islamic Education",
                "ઇસ્લામિક શિક્ષણ"
            )
        }

        if ((age ?: -1) >= 18) {
            Select(
                "occupation",
                "Occupation",
                "વ્યવસાય"
            )
            Select(
                "monthlyIncome",
                "Monthly Income",
                "માસિક આવક"
            )
        } else {
            MainProfileReadLine(
                label(
                    "Occupation",
                    "વ્યવસાય"
                ),
                if ((age ?: -1) < 3) {
                    label(
                        "Infant",
                        "નાનું બાળક"
                    )
                } else {
                    label(
                        "Student",
                        "વિદ્યાર્થી"
                    )
                }
            )
        }
    }
}
