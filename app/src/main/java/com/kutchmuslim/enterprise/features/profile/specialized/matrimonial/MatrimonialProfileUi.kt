package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog

@Composable
internal fun MemberProfileController.MatrimonialProfileUi(onBrowse: ((String) -> Unit)?) {
    val record = specialDocuments["matrimonial"]
    val issue = matrimonialReadIssue
    if (issue != null) {
        MatrimonialSection(label("Matrimonial loading issue", "લગ્ન પ્રોફાઇલ લોડ કરવાની સમસ્યા"), MainProfileTone.Health) {
            val detail = when (issue) {
                CareerReadIssue.TIMEOUT -> label("Server confirmation timed out. Check your connection.", "સર્વરની પુષ્ટિ સમયસર મળી નથી. જોડાણ તપાસો.")
                CareerReadIssue.ACCESS_DENIED -> label("Access denied. Check account permissions.", "પ્રવેશ નકારાયો. એકાઉન્ટની પરવાનગી તપાસો.")
                CareerReadIssue.SIGN_IN -> label("Sign in again.", "ફરી લૉગિન કરો.")
                CareerReadIssue.UNAVAILABLE -> label("Service unavailable. Retry when connected.", "સેવા ઉપલબ્ધ નથી. જોડાણ થયા પછી ફરી પ્રયાસ કરો.")
                CareerReadIssue.READ_FAILED -> label("Unable to read details. Retry or report the code.", "વિગતો વાંચી શકાઈ નથી. ફરી પ્રયાસ કરો અથવા કોડ જણાવો.")
            }
            Text("$detail [MATRIMONIAL_READ_${issue.name}]", color = ErrorRed)
            if (record != null) Text(label("Showing previously loaded details.", "પહેલાં લોડ કરેલી વિગતો દેખાય છે."), color = Ink)
            OutlinedButton(onClick = { specialReloadNonce++ }) { Text(label("Retry", "ફરી પ્રયાસ કરો")) }
        }
    }
    if (record == null) {
        if (issue == null) MatrimonialSection(label("Loading details", "વિગતો લોડ થઈ રહી છે"), MainProfileTone.Personal) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(onClick = { specialReloadNonce++ }) { Text(label("Retry", "ફરી પ્રયાસ કરો")) }
        }
        return
    }
    val member = profile.toMutableMap().apply { if (editing) draft.forEach { (k,v) -> this[k] = v } }
    val pending = pendingMainSave?.specialized?.firstOrNull { it["type"] == "matrimonial" }?.get("values") as? Map<*, *>
    val displayed = if (!editing && pending != null) record.toMutableMap().apply {
        pending.forEach { (k,v) -> if (k is String && k != "bilingualFields") this[k] = v }
        val combined = (record["bilingualFields"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }?.toMutableMap() ?: mutableMapOf<String, Any?>()
        (pending["bilingualFields"] as? Map<*, *>)?.forEach { (k,v) -> if (k is String) combined[k] = v }
        this["bilingualFields"] = combined
    } else record
    val language = if (gu) "gu" else "en"
    val specs = remember { matrimonialProfileSpecs() }
    val defaulted = matrimonialIncomeDefaults(member, displayed)
    val values = specs.associate { it.key to specialValue("matrimonial", it.key, defaulted, if (editing) specialDraft else emptyMap()) }
    val dark = MainProfilePalette.Text
    MatrimonialSection(label("Personal Details", "વ્યક્તિગત વિગતો"), MainProfileTone.Personal) {
        SpecializedMediaContent("matrimonial", verifiedUid, profile.str("memberId"), gu, editing, record, null) { refreshSpecialAttachment("matrimonial", it) }
        fun identityValue(key: String) = RegistrationDisplayCatalog.display(member, key, language)
        MainProfileReadLine(label("Name", "નામ"), identityValue("name"))
        MainProfileReadLine(label("Surname", "અટક"), identityValue("surname"))
        MainProfileReadLine(label("Current Age", "હાલની ઉંમર"), currentAge(member.str("dob"))?.let { "$it ${label("years", "વર્ષ")}" }.orEmpty())
        val gender = RegistrationDisplayCatalog.display(member, "gender", language)
        val status = when (val value = member.str("maritalStatus")) { "Single" -> label("Single", "અપરિણીત"); "Married" -> label("Married", "પરિણીત"); "Divorced" -> label("Divorced", "છૂટાછેડા થયેલા"); "Widowed", "Widow" -> label("Widowed", "વિધવા"); "Widower" -> label("Widower", "વિધુર"); else -> value }
        MainProfileReadLine(label("Gender", "લિંગ"), gender)
        MainProfileReadLine(label("Marital Status", "વૈવાહિક સ્થિતિ"), status)
        MainProfileReadLine(label("Education", "શિક્ષણ"), identityValue("education"))
        MainProfileReadLine(label("Occupation", "વ્યવસાય"), identityValue("occupation"))
        MatrimonialMeasurements(gu, editing, values, record) { key, value -> changeSpecialField("matrimonial", record, key, value) }
        for (spec in specs.filter { it.key in setOf("currentlyEarning", "incomeRange", "incomeOther") && isSpecialVisible("matrimonial", it.key, values, member) }) key(spec.key) {
            val value = values[spec.key].orEmpty()
            val fieldName = if (spec.key == "incomeRange") label("Monthly Income (Private)", "માસિક આવક (ખાનગી)") else if (gu) spec.gu else spec.en
            if (!editing) MatrimonialReadField(fieldName, specialChoiceLabel(spec, value, gu))
            else if (spec.input == SpecialInput.DROPDOWN) MatrimonialChoiceField(fieldName, value, gu, spec.choices) { changeSpecialField("matrimonial", record, spec.key, it) }
            else EditField(fieldName, value, { changeSpecialField("matrimonial", record, spec.key, it) }, limit = spec.maxLength)
        }
        if (!editing && values["currentlyEarning"] == "No") MainProfileReadLine(label("Monthly Income (Private)", "માસિક આવક (ખાનગી)"), label("No Income", "આવક નથી"))
        if (pending != null) {
            Text(label("Pending server confirmation", "સર્વરની પુષ્ટિ બાકી"), color = Color(0xFFD97706), fontSize = 13.sp)
        }
        if (editing) Text(label("Saving shares your Matrimonial listing, registered mobile number, main photo and all uploaded Matrimonial photos with signed-in eligible members. If no current photo is available, your registration photo may be shown. Remove any photo you do not want to share before saving. Turn off marriage interest to hide.", "સાચવવાથી લગ્ન પ્રોફાઇલ, નોંધાયેલ મોબાઇલ નંબર, મુખ્ય ફોટો અને અપલોડ કરેલા તમામ લગ્ન ફોટા પાત્ર લૉગિન સભ્યોને દેખાશે. હાલનો ફોટો ન હોય તો નોંધણીનો ફોટો દેખાઈ શકે છે. શેર ન કરવા હોય તે ફોટા સાચવતાં પહેલાં દૂર કરો. છુપાવવા લગ્નમાં રસ માટે ના પસંદ કરો."), color = MainProfilePalette.Secondary, fontSize = 11.sp)
    }
    MatrimonialSection(label("Residence", "રહેઠાણ"), MainProfileTone.Location) {
        MainProfileReadLine(label("Taluka", "તાલુકો"), RegistrationDisplayCatalog.display(member, "taluka", language))
        MainProfileReadLine(label("City / Village", "શહેર / ગામ"), RegistrationDisplayCatalog.display(member, "cityVillage", language))
        MainProfileReadLine(label("Samaj", "સમાજ"), RegistrationDisplayCatalog.display(member, "samaj", language))
    }
    val groups = listOf(
        Triple("intro", label("About Me", "મારો પરિચય"), MainProfileTone.About),
        Triple("faithSelf", label("Islamic Lifestyle & Education", "ઇસ્લામિક જીવનશૈલી અને શિક્ષણ"), MainProfileTone.Community),
        Triple("match", label("Partner Preferences", "જીવનસાથીની પસંદગી"), MainProfileTone.Spouse),
        Triple("faithMatch", label("Partner Islamic Preferences", "જીવનસાથીની દીની જીવનશૈલી અંગે પસંદગી"), MainProfileTone.Spouse),
        Triple("family", label("Family Details (Private)", "પરિવારની વિગતો (ખાનગી)"), MainProfileTone.Family),
        Triple("privacy", label("Contact Details", "સંપર્ક વિગતો"), MainProfileTone.Position),
        Triple("privateNotes", label("Private Notes", "ખાનગી નોંધ"), MainProfileTone.Community)
    )
    // Presentation order only. Keep stored field IDs and conditional rules unchanged.
    val fieldOrder = listOf("heightUnit", "heightCm", "heightFeet", "heightInches", "currentlyEarning", "incomeRange", "incomeOther",
        "partnerAgeMin", "partnerAgeMax", "partnerMaritalStatus", "partnerEducation", "partnerEducationOther",
        "partnerEmployment", "partnerLocationScope", "partnerLocation", "partnerLocationOther", "willingToRelocate",
        "partnerChildrenPreference", "publicExpectations")
    for ((group, title, tone) in groups) {
        val shown = specs.filter { it.group == group && it.key !in setOf("listingRequest", "photoConsent", "contactVisibility", "childrenCount", "partnerAgeMin", "partnerAgeMax") && isSpecialVisible("matrimonial", it.key, values, member) && (editing || values[it.key].orEmpty().isNotBlank()) }
            .sortedBy { fieldOrder.indexOf(it.key).let { position -> if (position < 0) Int.MAX_VALUE else position } }
        if (group == "privateNotes" && shown.none { values[it.key].orEmpty().isNotBlank() }) continue
        key(group) {
            MatrimonialSection(title, tone, familyStyle = group == "family" || group == "match") {
                // Public text requires a concise warning; other privacy is signalled by field/section labels.
                if (editing && group in setOf("intro", "match")) {
                    Text(label("Listing text: no phone numbers, IDs or children's details.", "યાદીના લખાણમાં ફોન નંબર, ID કે સંતાનની વિગતો ન લખો."), color = MainProfilePalette.Secondary, fontSize = 11.sp)
                }
                if (editing && group in setOf("faithSelf", "faithMatch")) Text(label("Optional: selected answers are visible in your Matrimonial listing.", "વૈકલ્પિક: પસંદ કરેલા જવાબો લગ્ન યાદીમાં દેખાશે."), color = MainProfilePalette.Secondary, fontSize = 11.sp)
                val legacyAge = group == "match" && !editing && values["partnerAgeMin"].isNullOrBlank() && !record["partnerAge"]?.toString().isNullOrBlank()
                if (shown.isEmpty() && group != "privacy" && group != "match" && !legacyAge) Text("—", color = dark)
                if (group == "privacy") {
                    MainProfileReadLine(label("Registered mobile", "નોંધાયેલ મોબાઇલ"), profile.str("mobile"))
                    Text(label("Your registered mobile and eligible photos are visible after an informed save; no contact approval is required.", "સાચવ્યા પછી નોંધાયેલ મોબાઇલ અને પાત્ર ફોટા દેખાશે; અલગ સંપર્ક મંજૂરીની જરૂર નથી."), color = dark, fontSize = 12.sp)
                }
                if (group == "match") MatrimonialAgeRange(gu, editing, values) { key, value -> changeSpecialField("matrimonial", record, key, value) }
                for (spec in shown) key(spec.key) {
                    val value = values[spec.key].orEmpty()
                    val fieldName = when (spec.key) {
                        "incomeRange" -> label("Monthly Income (Private)", "માસિક આવક (ખાનગી)")
                        "incomeOther" -> label("Income Details (Private)", "આવકની વિગતો (ખાનગી)")
                        else -> if (gu) spec.gu else spec.en
                    }
                    when {
                        !editing -> MatrimonialReadField(fieldName, if (ProfileBilingualFields.specializedSpec("matrimonial", spec.key) != null) BilingualText.fromDocument(displayed, spec.key).display(language).ifBlank { value } else specialChoiceLabel(spec, value, gu))
                        spec.input == SpecialInput.DROPDOWN -> {
                            val options = spec.choices.filterNot { choice ->
                                (spec.key == "partnerMaritalStatus" && ((member.str("gender") == "Female" && choice.id == "Widowed") || (member.str("gender") == "Male" && choice.id == "Widower"))) ||
                                (spec.key == "partnerAgeMin" && values["partnerAgeMax"]?.toIntOrNull()?.let { max -> choice.id.toIntOrNull()?.let { it > max } } == true) ||
                                (spec.key == "partnerAgeMax" && values["partnerAgeMin"]?.toIntOrNull()?.let { min -> choice.id.toIntOrNull()?.let { it < min } } == true)
                            }
                            MatrimonialChoiceField(fieldName, value, gu, options) { next ->
                                changeSpecialField("matrimonial", record, spec.key, next)
                                if (spec.key == "hasChildren" && next == "Yes" && recordsFor("matrimonial", "childrenDetails", record, structuredDraft).isEmpty()) {
                                    changeSpecialRecords("matrimonial", "childrenDetails", listOf(mapOf("gender" to "", "age" to "")))
                                }
                            }
                        }
                        ProfileBilingualFields.specializedSpec("matrimonial", spec.key) != null -> BilingualProfileInput(label = fieldName, value = value, text = bilingualDraft["special.matrimonial.${spec.key}"] ?: BilingualText.fromDocument(record, spec.key), language = language, multiline = spec.input == SpecialInput.PARAGRAPH, maxLength = minOf(spec.maxLength, ProfileBilingualFields.specializedSpec("matrimonial", spec.key)!!.second), onOriginalChanged = { changeSpecialField("matrimonial", record, spec.key, it) }, onCounterpartChanged = { changeSpecialCounterpart("matrimonial", record, spec.key, it) })
                        else -> EditField(fieldName, value, { changeSpecialField("matrimonial", record, spec.key, it) }, numeric = spec.input == SpecialInput.NUMBER, multiline = spec.input == SpecialInput.PARAGRAPH, limit = spec.maxLength)
                    }
                    if (spec.key == "hasChildren" && value == "Yes") MatrimonialChildrenContent(gu, editing, displayed, if (editing) structuredDraft else emptyMap()) { key, rows -> changeSpecialRecords("matrimonial", key, rows) }
                }
                if (legacyAge) MatrimonialReadField(label("Partner age", "જીવનસાથીની ઉંમર"), record["partnerAge"].toString())
            }
        }
    }
}

/** Reuse the exact Personal and Family tab section components. */
@Composable
private fun MatrimonialSection(title: String, tone: MainProfileTone, familyStyle: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (familyStyle) {
        FamilyDirectorySection(title, tone) { FamilyDirectoryDetails(content = content) }
    } else {
        MainProfileSection(title, tone, content)
    }
}

@Composable
private fun MatrimonialReadField(title: String, value: String) {
    if (value.isBlank()) return
    MainProfileReadLine(title, value)
}
