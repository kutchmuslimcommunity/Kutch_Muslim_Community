package com.kutchmuslim.enterprise.features.home

/** Pure UI navigation definitions. No Firebase or business logic belongs here. */
internal data class HomeFeature(
    val id: String,
    val emoji: String,
    val en: String,
    val gu: String,
    val tintArgb: Long,
    val subtitleEn: String = "",
    val subtitleGu: String = "",
    val deferred: Boolean = false
)

/** Product-approved Home feature order. Kept separate from Compose and routing code. */
internal object HomeFeatureCatalog {
    val all: List<HomeFeature> = listOf(
        HomeFeature("jobs", "💼", "Job", "નોકરી", 0xFFFFE8DB),
        HomeFeature("matrimonial", "💍", "Matrimony", "લગ્નસંબંધ", 0xFFFCE5F1),
        HomeFeature("emergency", "🚨", "Emergency", "કટોકટી", 0xFFFFE8E4,
            "Blood · Ambulance", "રક્ત · એમ્બ્યુલન્સ"),
        HomeFeature("assistance", "🤝", "Assistance", "સહાય", 0xFFE2F4F2,
            "Doctors · Lawyers · Legal", "ડૉક્ટર · વકીલ · કાનૂની"),
        HomeFeature("family", "👨‍👩‍👧‍👦", "Family Tree", "કુટુંબ વૃક્ષ", 0xFFE8F4E0),
        HomeFeature("publish", "📢", "Publish", "પ્રકાશિત કરો", 0xFFFFF0DB,
            "Death · Job · Event", "અવસાન · નોકરી · કાર્યક્રમ"),
        HomeFeature("masjid", "🕌", "Masjid / Madresa / Trust", "મસ્જિદ / મદ્રેસા / ટ્રસ્ટ",
            0xFFFFF0D6),
        HomeFeature("members", "👥", "Members", "સભ્યો", 0xFFE6EBFC),
        HomeFeature("loans", "💳", "Loan", "લોન", 0xFFE9F2E8, deferred = true),
        HomeFeature("donation", "❤️", "Donations", "દાન", 0xFFF9E6EC, deferred = true)
    )

    // Group once; the Home LazyColumn renders only visible rows.
    val rows: List<List<HomeFeature>> = all.chunked(2)
}
