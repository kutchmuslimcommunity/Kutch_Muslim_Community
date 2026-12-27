package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

@Composable
internal fun CareerDirectoryContent(
    gu: Boolean, editing: Boolean, member: Map<String, Any?>, saved: Map<String, Any?>,
    draft: Map<String, String>, uid: String, memberId: String, photo: Bitmap?,
    recordsDraft: Map<String, List<Map<String, String>>>, bilingualDraft: Map<String, BilingualText>,
    onCounterpart: (String, String) -> Unit, onRecords: (String, List<Map<String, String>>) -> Unit,
    onAttachment: (Map<String, Any?>) -> Unit, onChange: (String, String) -> Unit
) {
    val language = if (gu) "gu" else "en"
    val shared = remember(uid) { CareerSharedCatalog(uid) }
    LaunchedEffect(shared) { shared.refresh() }
    val specs = remember { careerProfileSpecs().associateBy { it.key } }
    val values = specs.mapValues { (key, _) -> specialValue("career", key, saved, draft) }
    fun v(key: String) = values[key].orEmpty()
    fun label(en: String, gj: String) = if (gu) gj else en
    val status = v("employmentStatus")
    val current = status in setOf("Employed", "Self-employed")
    val fresher = status in setOf("Fresher", "Student") || (status.isBlank() && v("isFresher") == "Yes")
    val showEmployer = !fresher && (editing || listOf("designation", "currentEmployer", "employerStartDate", "employerEndDate", "employerLocation", "department", "currentRole", "employerIndustry", "currentAnnualCtc").any { v(it).isNotBlank() })
    val hasCv = SpecializedMediaPaths.cv(uid, saved["cvUrl"]?.toString().orEmpty())
    val field: @Composable (String, String?, String?) -> Unit = { key, en, gj ->
        val spec = specs.getValue(key)
        val value = v(key)
        val title = label(en ?: spec.en, gj ?: spec.gu)
        val group = when (key) {
            "jobTitle", "designation", "currentRole" -> "roles"
            "department" -> "departments"
            "employerLocation" -> "employerLocations"
            "highestQualification" -> "qualifications"
            "employerIndustry" -> "industries"
            else -> null
        }
        val baseCatalog = when (key) {
            "jobTitle", "designation", "currentRole" -> careerRoles
            "preferredLocation" -> careerPreferredLocations
            "employerLocation" -> careerLocations
            "department" -> careerDepartmentChoices
            "highestQualification", "employerIndustry" -> spec.choices
            else -> emptyList()
        }
        val catalog = mergeCareerChoices(baseCatalog, group?.let { shared.entries[it] }.orEmpty())
        val multiple = key in setOf("jobTitle", "preferredLocation")
        if (!editing) {
            if (value.isNotBlank() && key == "professionalIntroduction") {
                Text(title, color = Color(0xFF111827), fontSize = 12.sp)
                Text(BilingualText.fromDocument(saved, key).display(language).ifBlank { value }, color = Ink, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            } else if (value.isNotBlank()) ReadLine(title, when {
                catalog.isNotEmpty() -> {
                    val chosen = careerSelection(value, multiple)
                    val matches = chosen.map { entry -> catalog.firstOrNull { careerChoiceSelected(listOf(entry), it) } }
                    if (matches.all { it != null }) matches.filterNotNull().joinToString(", ") { if (gu) it.gu else it.en }
                    else BilingualText.fromDocument(saved, key).display(language).ifBlank { value }.removePrefix("Custom: ")
                }
                ProfileBilingualFields.specializedSpec("career", key) != null -> BilingualText.fromDocument(saved, key).display(language).ifBlank { value }
                else -> specialChoiceLabel(spec, value, gu)
            })
        } else if (spec.input == SpecialInput.DROPDOWN && group == null) {
            CareerSuggestedInput(title, value, gu, spec.choices, false, spec.maxLength, allowCustom = false) { next ->
                onChange(key, next)
                if (key == "employmentStatus") {
                    if (next != "Fresher" && next != "Student" && next.isNotBlank()) onChange("isFresher", "No")
                    if (next in setOf("Employed", "Self-employed")) onChange("employerEndDate", "")
                }
            }
        } else {
            val bi = ProfileBilingualFields.specializedSpec("career", key)
            val limit = minOf(spec.maxLength, bi?.second ?: spec.maxLength)
            if (key == "professionalIntroduction") {
                OutlinedTextField(value = value, onValueChange = { onChange(key, it.take(200)) },
                    label = { Text(title) }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 2,
                    supportingText = { Text(label("Keep it to two short lines (200 characters)", "બે ટૂંકી લાઇન લખો (200 અક્ષર)"), color = Color(0xFF111827)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF111827), unfocusedTextColor = Color(0xFF111827), focusedLabelColor = Color(0xFF111827), unfocusedLabelColor = Color(0xFF111827), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, unfocusedBorderColor = Color(0xFF9CA3AF)))
            } else if (catalog.isNotEmpty()) CareerSuggestedInput(title, value, gu, catalog, multiple, limit,
                shared = if (group != null) shared else null, group = group, allowCustom = key != "preferredLocation") { next ->
                onChange(key, next)
                // Known options already have authoritative labels; reuse them rather than requesting a translation.
                val chosen = careerSelection(next, multiple)
                if (bi != null && chosen.isNotEmpty()) {
                    val matches = chosen.map { entry -> (baseCatalog + group?.let { shared.entries[it] }.orEmpty()).firstOrNull { careerChoiceSelected(listOf(entry), it) } }
                    if (matches.all { it != null }) {
                        val counterpart = matches.filterNotNull().joinToString(", ") { it.gu }
                        if (counterpart.length <= limit) onCounterpart(key, counterpart)
                    }
                }
            }
            else EditField(title, value, { onChange(key, it) }, numeric = spec.input == SpecialInput.NUMBER, limit = limit)
            if (bi != null && (catalog.isEmpty() || careerSelection(value, multiple).any { entry -> catalog.none { careerChoiceSelected(listOf(entry), it) } })) CareerTranslationOption(value, bilingualDraft["special.career.$key"] ?: BilingualText.fromDocument(saved, key),
                gu, key == "professionalIntroduction", limit) { onCounterpart(key, it) }
        }
    }
    Section(label("1. Personal Details", "1. વ્યક્તિગત વિગતો")) {
        if (editing) Text(
            label("Saving this Career Profile turns Looking for Job on and shares your entered professional details and records, mobile, Career email, Career photo (or Main Profile photo if no Career photo is set) and CV (including existing Career uploads) with eligible signed-in members in Jobs. Turn Looking for Job off to stop sharing.",
                "આ કારકિર્દી પ્રોફાઇલ સાચવવાથી નોકરી શોધો હા થશે અને તમે ઉમેરેલી વ્યાવસાયિક વિગતો તથા નોંધો, મોબાઇલ, કારકિર્દી ઈમેલ, કારકિર્દી ફોટો (ન હોય તો મુખ્ય પ્રોફાઇલનો ફોટો) અને CV (અગાઉ અપલોડ કરેલી કારકિર્દી ફાઇલો સહિત) નોકરી વિભાગમાં પાત્ર લૉગિન થયેલા સભ્યોને દેખાશે. શેરિંગ બંધ કરવા નોકરી શોધો ના કરો."),
            color = Color(0xFF111827), fontSize = 12.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val careerPhoto = saved["careerPhotoPath"]?.toString().orEmpty()
            if (!LocalOfflineOwnerRead.current && SpecializedMediaPaths.careerPhoto(uid, careerPhoto)) PrivateProfileThumbnail(uid, careerPhoto, gu)
            else if (photo != null) Image(photo.asImageBitmap(), label("Profile photo", "પ્રોફાઇલ ફોટો"),
                Modifier.size(76.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            else Surface(shape = CircleShape, color = Border) { Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) { Text("+", color = Blue, fontSize = 26.sp) } }
            Column(Modifier.weight(1f)) {
                Text(listOf("name", "surname").map { BilingualText.fromDocument(member, it).display(language) }.filter { it.isNotBlank() }.joinToString(" "), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (editing) Text(label("Career photo only. Main Profile stays unchanged.", "માત્ર કારકિર્દીનો ફોટો. મુખ્ય પ્રોફાઇલ બદલાશે નહીં."), color = Color(0xFF111827), fontSize = 12.sp)
            }
        }
        if (editing && member.str("lookingForJob") == "Yes") CareerPhotoEditor(uid, gu, saved, onAttachment)
        else if (editing) Text(label("Save your Career Profile first to enable photo and CV uploads.", "ફોટો અને CV ઉમેરવા પહેલાં કારકિર્દી પ્રોફાઇલ સાચવો."), color = Ink, fontSize = 12.sp)
        val identity = listOf(label("Date of birth", "જન્મ તારીખ") to member.str("dob"), label("Mobile number", "મોબાઇલ નંબર") to member.str("mobile"), label("City / village and taluka", "શહેર / ગામ અને તાલુકો") to listOf(member.str("cityVillage"), member.str("taluka")).filter { it.isNotBlank() }.joinToString(" / "))
        identity.forEach { (title, value) -> if (editing || value.isNotBlank()) ReadLine(title, value) }
        if (editing) Text(label("Identity details come from Main Profile.", "ઓળખની વિગતો મુખ્ય પ્રોફાઇલમાંથી આવે છે."), color = Color(0xFF111827), fontSize = 11.sp)
        field("careerEmail", "Email ID", "ઈમેલ આઈડી")
        if (v("highestQualification").isBlank() && member.str("education").isNotBlank()) ReadLine(label("Registered education", "નોંધાયેલ શિક્ષણ"), member.str("education"))
        field("highestQualification", null, null)
        field("professionalIntroduction", "About Me", "મારા વિશે")
        if (editing || hasCv) {
            if (editing && (saved["ownerUid"] != uid || member.str("lookingForJob") != "Yes")) Text(label("Save the profile once to enable CV upload.", "CV ઉમેરવા પહેલાં પ્રોફાઇલ એકવાર સાચવો."), color = Color(0xFF111827), fontSize = 12.sp)
            else SpecializedMediaContent("career", uid, memberId, gu, editing, saved, photo, onAttachment)
        }
    }
    if (editing || showEmployer || status.isNotBlank()) Section(label("2. Employer Details", "2. નોકરીદાતાની વિગતો")) {
        field("employmentStatus", "Employment status", "રોજગાર સ્થિતિ")
        if (showEmployer) {
            field("designation", "Designation", "હોદ્દો")
            field("currentEmployer", "Employer name", "સંસ્થાનું નામ")
            field("employerIndustry", null, null)
            if (v("employerIndustry") == "Other") field("employerIndustryOther", null, null)
            field("department", "Department", "વિભાગ")
            field("currentRole", "Role", "કામગીરી")
            field("employerLocation", "Location", "સ્થળ")
            if (editing) {
                CareerMonthYear(label("Joining", "જોડાયા"), v("employerStartDate"), gu) { onChange("employerStartDate", it) }
                if (!current) CareerMonthYear(label("Leaving", "છોડ્યું"), v("employerEndDate"), gu) { onChange("employerEndDate", it) }
                else Text(label("Currently working · Present", "હાલ કાર્યરત"), color = Blue, fontSize = 12.sp)
            } else {
                if (v("employerStartDate").isNotBlank()) ReadLine(label("Joining", "જોડાયા"), careerMonthYearLabel(v("employerStartDate"), gu))
                if (current || v("employerEndDate").isNotBlank()) ReadLine(label("Leaving", "છોડ્યું"), if (current) label("Present", "હાલ") else careerMonthYearLabel(v("employerEndDate"), gu))
            }
            val duration = careerEmployerDuration(v("employerStartDate"), v("employerEndDate"), current)
            if (duration != null) ReadLine(label("Duration", "સમયગાળો"), durationLabel(duration, gu))
            if (current || status.isBlank()) {
                field("currentAnnualCtc", "Current annual CTC (₹, private)", "હાલનું વાર્ષિક CTC (₹, ખાનગી)")
                if (v("currentAnnualCtc").isBlank() && v("currentPayAmount").isNotBlank()) ReadLine(label("Previously saved pay", "અગાઉનો પગાર"), "₹" + v("currentPayAmount") + " / " + v("currentPayUnit"))
            }
        }
    }
    if (editing || listOf("preferredLocation", "jobTitle", "expectedAnnualCtc", "preferredContract", "employmentType", "careerTrack").any { v(it).isNotBlank() }) Section(label("3. Career Preferences", "3. કારકિર્દીની પસંદગીઓ")) {
        field("preferredLocation", "Preferred locations", "પસંદગીનાં સ્થળો")
        field("jobTitle", "Preferred roles / jobs", "પસંદગીની નોકરી / પદ")
        field("expectedAnnualCtc", null, null)
        if (v("expectedAnnualCtc").isBlank() && v("expectedPayAmount").isNotBlank()) ReadLine(label("Previously saved expected pay", "અગાઉનો અપેક્ષિત પગાર"), "₹" + v("expectedPayAmount") + " / " + v("expectedPayUnit"))
        field("preferredContract", "Employment type", "રોજગારનો પ્રકાર")
        field("employmentType", "Job type", "નોકરીનો પ્રકાર")
        field("careerTrack", "Type of work", "કામનો પ્રકાર")
        if (v("careerTrack") == "Other") field("careerTrackOther", null, null)
    }
}
