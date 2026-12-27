package com.kutchmuslim.enterprise.features.profile

/** Existing other fields; stored keys and choices are unchanged. */
internal fun otherProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("category", "Profile category", "પ્રોફાઇલનો પ્રકાર", "intro", SpecialInput.DROPDOWN,
            opts(choice("Business Services", "વ્યવસાયિક સેવાઓ"), choice("Education", "શિક્ષણ"),
                choice("Skilled Trade", "કુશળ કારીગરી"), choice("Art & Culture", "કલા અને સંસ્કૃતિ"),
                choice("Sports", "રમતગમત"), choice("Volunteering", "સ્વયંસેવા"), choice("Other", "અન્ય")),
            requiredForReview = true),
        SpecialSpec("categoryOther", "Specify category", "પ્રકારનું નામ", "intro", requiredForReview = true),
        SpecialSpec("profileTitle", "Profile / service title", "પ્રોફાઇલ / સેવાનું શીર્ષક", "intro", requiredForReview = true),
        SpecialSpec("description", "About this profile", "પ્રોફાઇલ વિશે", "intro", SpecialInput.PARAGRAPH, requiredForReview = true, maxLength = 1000),
        SpecialSpec("services", "Services / skills", "સેવાઓ / કુશળતા", "services", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("serviceScope", "Service coverage", "સેવાનો વિસ્તાર", "services", SpecialInput.DROPDOWN,
            opts(choice("Local", "સ્થાનિક"), choice("Taluka", "તાલુકો"), choice("Kutch", "કચ્છ"),
                choice("Gujarat", "ગુજરાત"), choice("Pan India", "સમગ્ર ભારત"), choice("Online", "ઓનલાઇન"))),
        SpecialSpec("area", "Specific service area (optional)", "ચોક્કસ વિસ્તાર (વૈકલ્પિક)", "services"),
        SpecialSpec("availability", "Availability", "ઉપલબ્ધતા", "services", SpecialInput.DROPDOWN,
            opts(choice("By appointment", "મુલાકાત નક્કી કરીને"), choice("Weekdays", "કાર્યદિવસો"),
                choice("Weekends", "સપ્તાહના અંતે"), choice("Flexible", "અનુકૂળતા મુજબ"))),
        SpecialSpec("contact", "Contact number (optional)", "સંપર્ક નંબર (વૈકલ્પિક)", "services", SpecialInput.NUMBER, maxLength = 10),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Community directory listing", "સમાજ ડિરેક્ટરીમાં નોંધણી", "privacy", SpecialInput.DROPDOWN, listing)
    )
