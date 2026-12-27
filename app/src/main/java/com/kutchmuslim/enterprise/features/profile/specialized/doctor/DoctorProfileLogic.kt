package com.kutchmuslim.enterprise.features.profile

/** Existing doctor fields; stored keys and choices are unchanged. */
internal fun doctorProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("qualification", "Medical qualification", "મેડિકલ લાયકાત", "intro", requiredForReview = true),
        SpecialSpec("specialization", "Specialization", "વિશેષતા", "intro", requiredForReview = true),
        SpecialSpec("registrationNumber", "Medical council registration", "મેડિકલ કાઉન્સિલ નોંધણી", "intro", requiredForReview = true),
        SpecialSpec("clinicName", "Hospital / clinic", "હોસ્પિટલ / ક્લિનિક", "services"),
        SpecialSpec("clinicAddress", "Clinic address", "ક્લિનિકનું સરનામું", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("experience", "Years of experience", "અનુભવના વર્ષ", "services", SpecialInput.NUMBER),
        SpecialSpec("timings", "Consultation timings", "મુલાકાતનો સમય", "services"),
        SpecialSpec("contact", "Professional contact", "સંપર્ક નંબર", "services", SpecialInput.NUMBER),
        SpecialSpec("listingRequest", "Request professional verification", "વ્યાવસાયિક ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
