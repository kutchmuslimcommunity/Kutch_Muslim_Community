package com.kutchmuslim.enterprise.features.registration

import android.content.Context
import com.kutchmuslim.enterprise.core.localization.R as LR
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Validation and field eligibility only: no Compose UI or Firebase access. */
internal fun parseDob(text: String): Calendar? {
    return try {
        val parser = SimpleDateFormat(
            "dd/MM/yyyy", Locale.ROOT
        ).apply { isLenient = false }
        val date = parser.parse(text) ?: return null
        Calendar.getInstance().apply {
            time = date
            if (get(Calendar.YEAR) < 1900 ||
                after(Calendar.getInstance())
            ) return null
        }
    } catch (_: Exception) {
        null
    }
}

internal fun ageFromDob(dob: String): Int? {
    val birth = parseDob(dob) ?: return null
    val now = Calendar.getInstance()
    var age = now.get(Calendar.YEAR) -
            birth.get(Calendar.YEAR)
    if (now.get(Calendar.MONTH) < birth.get(Calendar.MONTH) ||
        (now.get(Calendar.MONTH) == birth.get(Calendar.MONTH) &&
                now.get(Calendar.DAY_OF_MONTH) <
                birth.get(Calendar.DAY_OF_MONTH))
    ) age--
    return age.takeIf { it in 0..126 }
}

internal fun educationOptions(age: Int?): List<RegOption> {
    if (age == null || age < 3) return emptyList()

    val items = mutableListOf(
        RegOption("Uneducated", "Uneducated",
            "અભણ / શાળામાં ભણ્યા નથી"),
        RegOption("Pre-Primary", "Pre-Primary / Kindergarten",
            "પૂર્વ પ્રાથમિક / બાલમંદિર")
    )
    if (age >= 6) items += RegOption(
        "Primary", "Primary (Class 1–8)",
        "પ્રાથમિક (ધોરણ 1–8)"
    )
    if (age >= 13) items += RegOption(
        "Secondary", "Secondary (Class 9–10)",
        "માધ્યમિક (ધોરણ 9–10)"
    )
    if (age >= 16) {
        items += RegOption("Higher Secondary",
            "Higher Secondary (Class 11–12)",
            "ઉચ્ચતર માધ્યમિક (ધોરણ 11–12)")
        items += RegOption("ITI",
            "ITI / Vocational Training",
            "આઈ.ટી.આઈ. / વ્યાવસાયિક તાલીમ")
    }
    if (age >= 18) {
        items += RegOption("Graduation",
            "Graduation / Bachelor's Degree",
            "સ્નાતક / બેચલર ડિગ્રી")
        items += RegistrationCatalog.education.filter {
            it.id in setOf("B.A.", "B.Com.", "B.Sc.", "B.E.")
        }
    }
    if (age >= 21) {
        items += RegOption("Masters",
            "Master's Degree / Post Graduation",
            "અનુસ્નાતક / માસ્ટર ડિગ્રી")
        items += RegistrationCatalog.education.filter {
            it.id in setOf("M.A.", "M.Com.", "M.Sc.")
        }
    }
    if (age >= 24) {
        items += RegistrationCatalog.education.filter {
            it.id == "Ph.D."
        }
    }
    items += RegOption("Other", "Other", "અન્ય")
    return items
}

internal fun islamicOptions(age: Int?): List<RegOption> {
    if (age == null || age < 3) return emptyList()
    val items = mutableListOf(
        RegOption("No", "No Islamic Qualification (نہیں)",
            "ઇસ્લામિક અભ્યાસ નથી (نہیں)"),
        RegOption("Basic Islamic Studies",
            "Basic Islamic Studies (بنیادی دینی تعلیم)",
            "પ્રાથમિક દીની શિક્ષણ (بنیادی دینی تعلیم)")
    )
    if (age >= 5) items += RegOption(
        "Quran Reading", "Quran Reading (قرآن ناظرہ)",
        "કુરઆન વાંચન (قرآن ناظرہ)"
    )
    if (age >= 7) items += RegOption(
        "Hifz in Progress", "Memorizing Quran (حفظ جاری)",
        "કુરઆન હિફ્ઝ ચાલુ (حفظ جاری)"
    )
    if (age >= 8) items += RegOption(
        "Hafiz / Hafiza (حافظ / حافظة)",
        "Hafiz / Hafiza (حافظ / حافظة)",
        "હાફિઝ / હાફિઝા (حافظ / حافظة)"
    )
    if (age >= 12) items += RegOption(
        "Qari / Qariyah (قاريء / قارية)",
        "Qari / Qariyah (قاريء / قارية)",
        "કારી / કારિયા (قاريء / قارية)"
    )
    if (age >= 16) items += RegOption(
        "Alim / Alimah (عالم / عالمة)",
        "Alim / Alimah (عالم / عالمة)",
        "આલિમ / આલિમા (عالم / عالمة)"
    )
    if (age >= 21) items += RegOption(
        "Mufti (مفتي)", "Mufti (مفتي)",
        "મુફ્તી (مفتي)"
    )
    items += RegOption("Other", "Other (دیگر)",
        "અન્ય (دیگر)")
    return items
}

internal fun occupationOptions(
    age: Int?, gender: String
): List<RegOption> {
    if (age == null || age < 18) return emptyList()
    val items = mutableListOf(
        RegOption("Unemployed", "Unemployed", "બેરોજગાર"),
        RegOption("Student", "Student", "વિદ્યાર્થી")
    )
    if (gender == "Female") items += RegOption(
        "Housewife", "Housewife / Homemaker", "ગૃહિણી"
    )
    if (age >= 40) items += RegOption(
        "Retired", "Retired", "નિવૃત્ત"
    )
    items += listOf(
        RegOption("Agriculture", "Agriculture / Farming",
            "ખેતી / કૃષિ"),
        RegOption("Service", "Salaried Job / Service", "નોકરી"),
        RegOption("Business", "Business / Self Employed",
            "વેપાર / સ્વરોજગાર"),
        RegOption("Labour", "Labour / Daily Wage",
            "મજૂરી / દૈનિક રોજગાર"),
        RegOption("Skilled Worker", "Skilled Worker / Artisan",
            "કુશળ કારીગર"),
        RegOption("Teacher", "Teacher", "શિક્ષક"),
        RegOption("Doctor", "Doctor / Healthcare",
            "ડૉક્ટર / આરોગ્ય સેવા"),
        RegOption("Engineer", "Engineer", "ઇજનેર"),
        RegOption("IT Professional", "IT Professional",
            "આઈટી વ્યવસાયી"),
        RegOption("Government Employee", "Government Employee",
            "સરકારી કર્મચારી"),
        RegOption("Driver", "Driver / Transport",
            "ડ્રાઇવર / પરિવહન"),
        RegOption("Other", "Other", "અન્ય")
    )
    return items
}

internal fun eligibleForDependents(
    f: RegForm, age: Int?
): Boolean =
    (age ?: -1) >= 18 &&
            f.selected("monthlyIncome").isNotBlank() &&
            f.selected("monthlyIncome") != "No Income" &&
            f.selected("occupation") !in
            setOf("Unemployed", "Student", "Housewife")

internal fun invalidFields(
    context: Context,
    step: Int,
    f: RegForm,
    age: Int?
): Set<String> {
    val errors = mutableSetOf<String>()
    fun mark(id: Int) { errors.add(context.getString(id)) }
    fun choice(key: String, res: Int) {
        if (f.selected(key).isBlank()) mark(res)
    }
    fun custom(key: String) {
        if (f.selected(key) == "Other" &&
            f.custom[key].isNullOrBlank()
        ) mark(LR.string.kmc_reg_other)
    }
    fun validId(value: String) = isEightDigitMemberId(value)
    when (step) {
        0 -> {
            if (!validId(f.memberId) ||
                isReservedRegistrationMemberId(f.memberId)
            ) mark(LR.string.kmc_reg_member_id)
            if (f.name.isBlank()) mark(LR.string.kmc_reg_first_name)
            if (f.surname.isBlank()) mark(LR.string.kmc_reg_surname)
            if (age == null) mark(LR.string.kmc_reg_dob)
            if (!f.mobile.matches(Regex("^[0-9]{10}$")))
                mark(LR.string.kmc_reg_mobile)
            choice("gender", LR.string.kmc_reg_gender)
            choice("bloodGroup", LR.string.kmc_reg_blood)
            choice("hasDisability", LR.string.kmc_reg_disability)
            if (f.selected("hasDisability") == "Yes") {
                choice("disabilityType",
                    LR.string.kmc_reg_disability_type)
                choice("disabilityPercentage",
                    LR.string.kmc_reg_disability_pct)
                custom("disabilityType")
            }
            if ((age ?: 0) >= 18) {
                choice("maritalStatus", LR.string.kmc_reg_marital)
                if (f.selected("gender") == "Male" ||
                    f.selected("maritalStatus") != "Married"
                ) choice("interestedInMarriage",
                    LR.string.kmc_reg_marriage)
                if (f.selected("gender") == "Male" &&
                    f.selected("bloodGroup").isNotBlank() &&
                    f.selected("bloodGroup") != "Don't Know"
                ) choice("contactForBloodDonation",
                    LR.string.kmc_reg_donor)
            }
        }
        1 -> {
            if (f.fatherName.isBlank())
                mark(LR.string.kmc_reg_father_name)
            if (f.needsFatherSurnameInput() && f.fatherSurname.isBlank())
                mark(LR.string.kmc_reg_father_surname)
            if (f.motherName.isBlank())
                mark(LR.string.kmc_reg_mother_name)
            choice("fatherAlive", LR.string.kmc_reg_father_alive)
            choice("motherAlive", LR.string.kmc_reg_mother_alive)
            val ids = listOf(
                f.memberId, f.fatherId, f.motherId, f.husbandId, f.wifeId
            ).filter { it.isNotBlank() }
            for ((id, label) in listOf(
                f.fatherId to LR.string.kmc_reg_father_id,
                f.motherId to LR.string.kmc_reg_mother_id,
                f.husbandId to LR.string.kmc_reg_husband_id
            )) {
                if (id.isNotBlank() &&
                    (!validId(id) || ids.count { it == id } > 1)
                ) mark(label)
            }
            if (f.selected("gender") == "Female" &&
                f.selected("maritalStatus") in
                setOf("Married", "Widowed")
            ) {
                if (f.husbandName.isBlank())
                    mark(LR.string.kmc_reg_husband_name)
                if (f.husbandSurname.isBlank())
                    mark(LR.string.kmc_reg_husband_surname)
            }
            if (f.selected("gender") == "Female" &&
                f.selected("interestedInMarriage") == "Yes"
            ) {
                if (f.selected("fatherAlive") == "Yes" &&
                    f.fatherMobile.length != 10
                ) mark(LR.string.kmc_reg_father_mobile)
                if (f.selected("fatherAlive") == "No") {
                    if (f.brotherName.isBlank())
                        mark(LR.string.kmc_reg_brother_name)
                    if (f.brotherMobile.length != 10)
                        mark(LR.string.kmc_reg_brother_mobile)
                }
            }
        }
        2 -> {
            choice("taluka", LR.string.kmc_reg_taluka)
            choice("cityVillage", LR.string.kmc_reg_village)
            choice("samaj", LR.string.kmc_reg_samaj)
            custom("cityVillage")
            custom("samaj")
        }
        3 -> {
            if ((age ?: -1) >= 3) {
                choice("education", LR.string.kmc_reg_education)
                choice("islamicQualification",
                    LR.string.kmc_reg_islamic)
                custom("education")
                custom("islamicQualification")
            }
            if ((age ?: -1) >= 18) {
                choice("occupation", LR.string.kmc_reg_occupation)
                choice("monthlyIncome", LR.string.kmc_reg_income)
                custom("occupation")
                if (f.selected("occupation") == "Unemployed")
                    choice("job", LR.string.kmc_reg_job)
            }
            if (eligibleForDependents(f, age)) {
                f.dependentIds.forEachIndexed { index, id ->
                    if (!validId(id) ||
                        f.isLocallyDeceasedDependent(
                            id, f.dependentRelations.getOrElse(index) { "" }
                        ) ||
                        f.dependentIds.count { it == id } > 1 ||
                        f.dependentFullName(index).isBlank() ||
                        f.dependentFullName(index).length > 100 ||
                        f.dependentStatus[id] == null ||
                        f.dependentRelations.getOrNull(index).isNullOrBlank()
                    ) errors += context.getString(
                        LR.string.kmc_reg_dependent_id, index + 1
                    )
                }
            }
        }
    }
    return errors
}

internal fun firstError(
    step: Int, f: RegForm, age: Int?
): Int? {
    fun validId(id: String) = isEightDigitMemberId(id)
    fun invalidOther(vararg keys: String) =
        keys.any {
            f.selected(it) == "Other" &&
                    f.custom[it].isNullOrBlank()
        }
    when (step) {
        0 -> {
            if (!validId(f.memberId))
                return LR.string.kmc_reg_invalid_id
            if (isReservedRegistrationMemberId(f.memberId))
                return LR.string.kmc_reg_reserved_id
            if (!f.mobile.matches(Regex("^[0-9]{10}$")))
                return LR.string.kmc_reg_invalid_mobile
            if (age == null)
                return LR.string.kmc_reg_invalid_date
            if (f.name.isBlank() || f.surname.isBlank() ||
                f.selected("gender").isBlank() ||
                f.selected("bloodGroup").isBlank() ||
                f.selected("hasDisability").isBlank()
            ) return LR.string.kmc_reg_required
            if (f.selected("hasDisability") == "Yes" &&
                (f.selected("disabilityType").isBlank() ||
                        f.selected("disabilityPercentage").isBlank())
            ) return LR.string.kmc_reg_required
            if (invalidOther("disabilityType"))
                return LR.string.kmc_reg_invalid_other
            if (age >= 18 &&
                f.selected("maritalStatus").isBlank()
            ) return LR.string.kmc_reg_required
            if (age >= 18 &&
                (f.selected("gender") == "Male" ||
                        f.selected("maritalStatus") != "Married") &&
                f.selected("interestedInMarriage").isBlank()
            ) return LR.string.kmc_reg_required
            if (age >= 18 &&
                f.selected("gender") == "Male" &&
                f.selected("bloodGroup") != "Don't Know" &&
                f.selected("contactForBloodDonation").isBlank()
            ) return LR.string.kmc_reg_required
        }
        1 -> {
            if (f.fatherName.isBlank() ||
                (f.needsFatherSurnameInput() && f.fatherSurname.isBlank()) ||
                f.motherName.isBlank() ||
                f.selected("fatherAlive").isBlank() ||
                f.selected("motherAlive").isBlank()
            ) return LR.string.kmc_reg_required
            val ids = listOf(
                f.memberId, f.fatherId, f.motherId, f.husbandId, f.wifeId
            ).filter { it.isNotBlank() }
            if (ids.any { !validId(it) } ||
                ids.distinct().size != ids.size
            ) return LR.string.kmc_reg_invalid_relations
            if (f.selected("gender") == "Female" &&
                f.selected("maritalStatus") in
                setOf("Married", "Widowed") &&
                (f.husbandName.isBlank() || f.husbandSurname.isBlank())
            ) return LR.string.kmc_reg_required
            if (f.selected("gender") == "Female" &&
                f.selected("interestedInMarriage") == "Yes" &&
                f.selected("fatherAlive") == "Yes" &&
                f.fatherMobile.length != 10
            ) return LR.string.kmc_reg_invalid_mobile
            if (f.selected("gender") == "Female" &&
                f.selected("interestedInMarriage") == "Yes" &&
                f.selected("fatherAlive") == "No" &&
                (f.brotherName.isBlank() ||
                        f.brotherMobile.length != 10)
            ) return LR.string.kmc_reg_required
        }
        2 -> {
            if (f.selected("taluka").isBlank() ||
                f.selected("cityVillage").isBlank() ||
                f.selected("samaj").isBlank()
            ) return LR.string.kmc_reg_required
            if (invalidOther("cityVillage", "samaj"))
                return LR.string.kmc_reg_invalid_other
        }
        3 -> {
            if ((age ?: -1) >= 3 &&
                (f.selected("education").isBlank() ||
                        f.selected("islamicQualification").isBlank())
            ) return LR.string.kmc_reg_required
            if ((age ?: -1) >= 3 &&
                invalidOther("education", "islamicQualification")
            ) return LR.string.kmc_reg_invalid_other
            if ((age ?: -1) >= 18 &&
                (f.selected("occupation").isBlank() ||
                        f.selected("monthlyIncome").isBlank())
            ) return LR.string.kmc_reg_required
            if ((age ?: -1) >= 18 &&
                invalidOther("occupation")
            ) return LR.string.kmc_reg_invalid_other
            if ((age ?: -1) >= 18 &&
                f.selected("occupation") == "Unemployed" &&
                f.selected("job").isBlank()
            ) return LR.string.kmc_reg_required
            if (eligibleForDependents(f, age) &&
                f.dependentIds.withIndex().any { (index, id) ->
                    f.isLocallyDeceasedDependent(
                        id, f.dependentRelations.getOrElse(index) { "" }
                    )
                }
            ) return LR.string.kmc_reg_deceased_dependent
            if (eligibleForDependents(f, age) &&
                f.dependentIds.withIndex().any { (index, id) ->
                    val relation = f.dependentRelations.getOrElse(index) { "" }
                    !relationAllowedForRegistrant(f.selected("gender"), relation) ||
                        f.localRelationConflict(id, relation) ||
                        (f.dependentStatus[id] == "local" &&
                            f.localRelativeByRelation(relation)?.memberId
                                ?.takeIf { it.isNotBlank() }?.let { it != id } == true)
                }
            ) return LR.string.kmc_reg_invalid_deps
            if (eligibleForDependents(f, age) &&
                (f.dependentIds.any { !validId(it) } ||
                        f.dependentIds.distinct().size !=
                        f.dependentIds.size ||
                        f.dependentIds.any {
                            it == f.memberId
                        } ||
                        f.dependentIds.withIndex().any { (index, id) ->
                            f.dependentStatus[id] == null ||
                                f.dependentFullName(index).isBlank() ||
                                f.dependentFullName(index).length > 100
                        } ||
                        f.dependentRelations.size != f.dependentIds.size ||
                        f.dependentRelations.any { it.isBlank() }
                        )
            ) return LR.string.kmc_reg_invalid_deps
        }
    }
    return null
}

