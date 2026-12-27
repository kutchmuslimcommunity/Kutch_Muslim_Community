package com.kutchmuslim.enterprise.features.profile

/** Stable English IDs are stored in Firestore; Gujarati is presentation-only. */
internal data class SpecialChoice(val id: String, val en: String, val gu: String)

internal enum class SpecialInput { TEXT, NUMBER, PARAGRAPH, DROPDOWN }

internal data class SpecialSpec(
    val key: String,
    val en: String,
    val gu: String,
    val group: String,
    val input: SpecialInput = SpecialInput.TEXT,
    val choices: List<SpecialChoice> = emptyList(),
    val requiredForReview: Boolean = false,
    val maxLength: Int = 160,
    val hintEn: String = "",
    val hintGu: String = ""
)

internal fun opts(vararg entries: Triple<String, String, String>) =
    entries.map { SpecialChoice(it.first, it.second, it.third) }

internal fun choice(id: String, gu: String, en: String = id) = Triple(id, en, gu)

internal val yesNo = opts(choice("Yes", "હા"), choice("No", "ના"))
internal val listing = opts(
    choice("Private", "માત્ર મારા માટે", "Keep private (draft)"),
    choice("Request Review", "સમાજમાં દર્શાવવા મંજૂરી માગો", "Request community review")
)
internal val contact = opts(
    choice("Private", "ખાનગી", "Private"),
    choice("After Approval", "મંજૂરી પછી", "After mutual approval"),
    choice("Verified Members", "ચકાસાયેલા સભ્યો", "Verified members")
)
