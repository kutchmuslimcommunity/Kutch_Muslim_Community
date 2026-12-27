package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.registration.RegOption

// The same compact Profile card and field components are used for all categories.
// Only the fields applicable to this member and specialization are displayed.
internal fun specialTabIcon(type: String): String = when (type) {
    "blood" -> "🩸"
    "career" -> "💼"
    "matrimonial" -> "💍"
    "samajik" -> "🤝"
    "political" -> "🏛️"
    "other" -> "✨"
    "doctor" -> "🩺"
    "lawyer" -> "⚖️"
    else -> "👤"
}

@Composable
internal fun SpecializedProfileContent(
    type: String,
    title: String,
    gu: Boolean,
    editing: Boolean,
    member: Map<String, Any?>,
    saved: Map<String, Any?>,
    draft: Map<String, String>,
    uid: String,
    memberId: String,
    primaryPhoto: android.graphics.Bitmap?,
    recordsDraft: Map<String, List<Map<String, String>>>,
    bilingualDraft: Map<String, BilingualText>,
    onBilingualCounterpartChange: (String, String) -> Unit,
    onRecordsChange: (String, List<Map<String, String>>) -> Unit,
    onAttachmentSaved: (Map<String, Any?>) -> Unit,
    onChange: (String, String) -> Unit
) {
    if (type == "career") {
        CareerDirectoryContent(gu, editing, member, saved, draft, uid, memberId, primaryPhoto,
            recordsDraft, bilingualDraft, onBilingualCounterpartChange, onRecordsChange, onAttachmentSaved, onChange)
        return
    }
    val specs = specializedSpecs(type)
    val values = specs.associate { spec ->
        spec.key to specialValue(type, spec.key, saved, draft)
    }
    val applicable = specs.filter { spec ->
        isSpecialVisible(type, spec.key, values, member)
    }
    val shown = (if (editing) applicable else applicable.filter { spec ->
        values[spec.key].orEmpty().isNotBlank()
    }).filterNot { it.key == "childrenCount" || (type == "career" && it.key == "experience") }
    val fresher = values["isFresher"] == "Yes" ||
        (values["isFresher"].isNullOrBlank() && values["employmentStatus"] == "Fresher")
    val language = if (gu) "gu" else "en"

    Section(title) {
        if (type == "matrimonial" || type == "career") {
            ReadLine(if (gu) "નામ" else "Name",
                listOf("name", "surname").map { BilingualText.fromDocument(member, it).display(language) }
                    .filter { it.isNotBlank() }.joinToString(" "))
            ReadLine(if (gu) "ઉંમર" else "Age", currentAge(member.str("dob"))?.toString().orEmpty())
            ReadLine(if (gu) "સભ્ય ID" else "Member ID", member.str("memberId"))
            if (type == "matrimonial") {
                ReadLine(if (gu) "પિતાનું નામ" else "Father's name",
                    listOf("fatherName", "fatherSurname")
                        .map { BilingualText.fromDocument(member, it).display(language) }
                        .filter { it.isNotBlank() }.joinToString(" "))
                ReadLine(if (gu) "જન્મ તારીખ" else "Date of birth", member.str("dob"))
                ReadLine(if (gu) "લિંગ" else "Gender", member.str("gender"))
                ReadLine(if (gu) "વૈવાહિક સ્થિતિ" else "Marital status", member.str("maritalStatus"))
            }
            ReadLine(if (gu) "મોબાઇલ" else "Mobile (private)", member.str("mobile"))
            ReadLine(if (gu) "શિક્ષણ" else "Education", member.str("education"))
            ReadLine(if (gu) "વ્યવસાય" else "Occupation", member.str("occupation"))
            ReadLine(if (gu) "સમાજ" else "Samaj", member.str("samaj"))
            ReadLine(if (gu) "ગામ / તાલુકો" else "Village / Taluka",
                listOf(member.str("cityVillage"), member.str("taluka")).filter { it.isNotBlank() }.joinToString(" / "))
        }
        if (!editing && shown.isEmpty() &&
            saved["height"]?.toString().isNullOrBlank() &&
            saved["partnerAge"]?.toString().isNullOrBlank()
        ) {
            Text("—", color = Muted, fontSize = 13.sp)
        }

        shown.forEach { spec ->
            val fieldName = if (gu) spec.gu else spec.en
            val value = values[spec.key].orEmpty()

            when {
                !editing -> {
                    ReadLine(fieldName,
                        if (ProfileBilingualFields.specializedSpec(type, spec.key) != null)
                            BilingualText.fromDocument(saved, spec.key).display(language)
                        else specialChoiceLabel(spec, value, gu))
                }

                spec.input == SpecialInput.DROPDOWN -> {
                    SelectField(
                        label = fieldName,
                        selected = value,
                        items = spec.choices.filterNot { choice ->
                            type == "matrimonial" && spec.key == "partnerMaritalStatus" &&
                                ((member.str("gender") == "Female" && choice.id == "Widowed") ||
                                 (member.str("gender") == "Male" && choice.id == "Widower"))
                        }.map { choice ->
                            RegOption(choice.id, choice.en, choice.gu)
                        },
                        language = language,
                        onChange = { next -> onChange(spec.key, next) }
                    )
                }

                ProfileBilingualFields.specializedSpec(type, spec.key) != null -> {
                    val bilingual = bilingualDraft["special.$type.${spec.key}"]
                        ?: BilingualText.fromDocument(saved, spec.key)
                    BilingualProfileInput(
                        label = fieldName, value = value, text = bilingual,
                        language = language,
                        multiline = spec.input == SpecialInput.PARAGRAPH,
                        maxLength = minOf(spec.maxLength,
                            ProfileBilingualFields.specializedSpec(type, spec.key)!!.second),
                        onOriginalChanged = { next -> onChange(spec.key, next) },
                        onCounterpartChanged = { next ->
                            onBilingualCounterpartChange(spec.key, next)
                        }
                    )
                }
                else -> {
                    EditField(label = fieldName, value = value,
                        onChange = { next -> onChange(spec.key, next) },
                        numeric = spec.input == SpecialInput.NUMBER,
                        multiline = spec.input == SpecialInput.PARAGRAPH,
                        limit = spec.maxLength)
                }
            }

            if (type == "career" && spec.key == "isFresher") {
                CareerRecordContent(gu, editing, fresher, saved, recordsDraft, onRecordsChange)
            }
            if (type == "matrimonial" && spec.key == "hasChildren" &&
                values["hasChildren"] == "Yes" && matrimonialChildrenRelevant(member)) {
                MatrimonialChildrenContent(gu, editing, saved, recordsDraft, onRecordsChange)
            }
        }

        if (type == "career" && shown.none { it.key == "isFresher" }) {
            CareerRecordContent(gu, editing, fresher, saved, recordsDraft, onRecordsChange)
        }
        if (type == "career" || type == "matrimonial") {
            SpecializedMediaContent(type, uid, memberId, gu, editing, saved,
                primaryPhoto, onAttachmentSaved)
        }

        // Show legacy values within the same card so older member data is not hidden.
        // New editable height/partner-age fields are the existing schema fields above.
        if (!editing && type == "matrimonial") {
            val oldHeight = saved["height"]?.toString().orEmpty()
            val oldAge = saved["partnerAge"]?.toString().orEmpty()
            if (oldHeight.isNotBlank() &&
                values["heightCm"].isNullOrBlank() &&
                values["heightFeet"].isNullOrBlank()
            ) {
                ReadLine(
                    if (gu) "ઊંચાઈ" else "Height",
                    oldHeight
                )
            }
            if (oldAge.isNotBlank() &&
                values["partnerAgeMin"].isNullOrBlank()
            ) {
                ReadLine(
                    if (gu) "જીવનસાથીની ઉંમર" else "Partner age",
                    oldAge
                )
            }
        }
    }
}
