package com.kutchmuslim.enterprise.features.profile

/** Existing lawyer fields; stored keys and choices are unchanged. */
internal fun lawyerProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("qualification", "Law qualification", "કાયદાની લાયકાત", "intro", requiredForReview = true),
        SpecialSpec("registrationNumber", "Bar council registration", "બાર કાઉન્સિલ નોંધણી", "intro", requiredForReview = true),
        SpecialSpec("practiceArea", "Area of practice", "કાયદાની વિશેષતા", "services", SpecialInput.DROPDOWN,
            opts(choice("Civil", "દીવાની"), choice("Criminal", "ફોજદારી"), choice("Family", "પરિવાર"),
                choice("Property", "મિલકત"), choice("Corporate", "કોર્પોરેટ"), choice("Multiple", "એકથી વધુ"))),
        SpecialSpec("experience", "Years of experience", "અનુભવના વર્ષ", "services", SpecialInput.NUMBER),
        SpecialSpec("officeAddress", "Office address", "ઓફિસનું સરનામું", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("services", "Legal services", "કાનૂની સેવાઓ", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("contact", "Professional contact", "સંપર્ક નંબર", "services", SpecialInput.NUMBER),
        SpecialSpec("listingRequest", "Request professional verification", "વ્યાવસાયિક ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
