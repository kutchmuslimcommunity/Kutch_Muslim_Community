package com.kutchmuslim.enterprise.features.profile

internal data class SpecialCategory(
    val id: String,
    val en: String,
    val gu: String
)

internal data class SpecialField(
    val key: String,
    val en: String,
    val gu: String,
    val multiline: Boolean = false
)

internal val specialCategories = listOf(
    SpecialCategory("career", "Career", "કારકિર્દી"),
    SpecialCategory("matrimonial", "Matrimonial", "લગ્ન"),
    SpecialCategory("samajik", "Samajik Leader", "સામાજિક આગેવાન"),
    SpecialCategory("doctor", "Doctor", "ડૉક્ટર"),
    SpecialCategory("lawyer", "Lawyer", "વકીલ"),
    SpecialCategory("political", "Political", "રાજકીય"),
    SpecialCategory("blood", "Blood Donation", "રક્તદાન"),
    SpecialCategory("other", "Other", "અન્ય")
)
