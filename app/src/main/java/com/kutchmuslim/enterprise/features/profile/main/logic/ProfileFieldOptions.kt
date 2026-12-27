package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog

internal fun options(
    category: String,
    age: Int?,
    gender: String,
    taluka: String = ""
): List<RegOption> {
    fun item(id: String, en: String, gu: String) =
        RegOption(id, en, gu)

    val other = item("Other", "Other", "અન્ય")

    return when (category) {
        "yesNo" -> RegistrationCatalog.yesNo
        "gender" -> RegistrationCatalog.gender
        "bloodGroup" -> RegistrationCatalog.blood
        "maritalStatus" ->
            if (gender == "Male") {
                RegistrationCatalog.maleStatus
            } else {
                RegistrationCatalog.femaleStatus
            }
        "taluka" -> RegistrationCatalog.taluka
        "disabilityPercentage" ->
            RegistrationCatalog.disabilityPercent
        "monthlyIncome" -> {
            listOf(
                item(
                    "Do Not Want to Disclose",
                    "Do Not Want to Disclose",
                    "આવક જાહેર કરવા માંગતા નથી"
                ),
                item("No Income", "No Income", "આવક નથી")
            ) + RegistrationCatalog.income.filter {
                it.id !in setOf(
                    "Do Not Want to Disclose",
                    "No Income"
                )
            }
        }
        "education" -> {
            if (age == null || age < 3) {
                emptyList()
            } else {
                buildList {
                    add(item("Uneducated", "Uneducated", "અભણ"))
                    add(item("Pre-Primary", "Pre-Primary", "પૂર્વ પ્રાથમિક"))
                    if (age >= 6) add(item(
                        "Primary", "Primary", "પ્રાથમિક"
                    ))
                    if (age >= 13) add(item(
                        "Secondary", "Secondary", "માધ્યમિક"
                    ))
                    if (age >= 16) {
                        add(item(
                            "Higher Secondary",
                            "Higher Secondary",
                            "ઉચ્ચતર માધ્યમિક"
                        ))
                        add(item("ITI", "ITI", "આઈ.ટી.આઈ."))
                    }
                    if (age >= 18) add(item(
                        "Graduation", "Graduation", "સ્નાતક"
                    ))
                    if (age >= 21) add(item(
                        "Masters", "Master's Degree", "અનુસ્નાતક"
                    ))
                    if (age >= 24) add(item(
                        "Ph.D.", "PhD", "પીએચડી"
                    ))
                    add(other)
                }
            }
        }
        "islamicQualification" -> {
            if (age == null || age < 3) {
                emptyList()
            } else buildList {
                add(item(
                    "No", "No Islamic Qualification",
                    "ઇસ્લામિક શિક્ષણ નથી"
                ))
                add(item(
                    "Basic Islamic Studies",
                    "Basic Islamic Studies",
                    "પ્રાથમિક દીની શિક્ષણ"
                ))
                if (age >= 5) add(item(
                    "Quran Reading",
                    "Quran Reading",
                    "કુરઆન વાંચન"
                ))
                if (age >= 8) add(item(
                    "Hafiz / Hafiza (حافظ / حافظة)",
                    "Hafiz / Hafiza",
                    "હાફિઝ / હાફિઝા"
                ))
                if (age >= 12) add(item(
                    "Qari / Qariyah (قاريء / قارية)",
                    "Qari / Qariyah",
                    "કારી / કારિયા"
                ))
                if (age >= 16) add(item(
                    "Alim / Alimah (عالم / عالمة)",
                    "Alim / Alimah",
                    "આલિમ / આલિમા"
                ))
                if (age >= 21) add(item(
                    "Mufti (مفتي)",
                    "Mufti", "મુફ્તી"
                ))
                add(other)
            }
        }
        "occupation" -> {
            if (age == null || age < 18) {
                emptyList()
            } else {
                buildList {
                    add(item("Unemployed", "Unemployed", "બેરોજગાર"))
                    add(item("Student", "Student", "વિદ્યાર્થી"))
                    if (gender == "Female") add(item(
                        "Housewife", "Housewife", "ગૃહિણી"
                    ))
                    if (age >= 40) add(item(
                        "Retired", "Retired", "નિવૃત્ત"
                    ))
                    add(item("Agriculture", "Agriculture", "ખેતી"))

                    addAll(
                        RegistrationCatalog.category(
                            "occupation"
                        ).filter {
                            it.id !in listOf(
                                "Unemployed",
                                "Student",
                                "Housewife",
                                "Retired",
                                "Agriculture",
                                "Other"
                            )
                        }
                    )
                    add(other)
                }.distinctBy { it.id }
            }
        }
        else -> RegistrationCatalog.category(
            category, taluka
        )
    }
}
