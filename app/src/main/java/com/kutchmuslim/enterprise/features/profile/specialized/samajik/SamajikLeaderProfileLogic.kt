package com.kutchmuslim.enterprise.features.profile

/** Existing samajik fields; stored keys and choices are unchanged. */
internal fun samajikLeaderProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("membershipType", "Type of involvement", "જોડાણનો પ્રકાર", "community", SpecialInput.DROPDOWN,
            opts(choice("General Member", "સામાન્ય સભ્ય"), choice("Volunteer", "સ્વયંસેવક"),
                choice("Committee Member", "સમિતિ સભ્ય"), choice("Office Bearer", "હોદ્દેદાર"),
                choice("Advisory", "સલાહકાર")), requiredForReview = true),
        SpecialSpec("organization", "Samaj / organization", "સમાજ / સંસ્થા", "community", requiredForReview = true),
        SpecialSpec("designation", "Position / responsibility", "હોદ્દો / જવાબદારી", "role", requiredForReview = true),
        SpecialSpec("scope", "Area of responsibility", "જવાબદારીનો વિસ્તાર", "role", SpecialInput.DROPDOWN,
            opts(choice("Village / City", "ગામ / શહેર"), choice("Taluka", "તાલુકો"),
                choice("Samaj", "સમાજ"), choice("District", "જિલ્લો"),
                choice("Entire Kutch", "સમગ્ર કચ્છ"))),
        SpecialSpec("areaName", "Village / Taluka / Samaj name", "ગામ / તાલુકા / સમાજનું નામ", "role"),
        SpecialSpec("memberSince", "Member since (year)", "સભ્ય બન્યાનું વર્ષ", "community", SpecialInput.NUMBER, maxLength = 4),
        SpecialSpec("servingSince", "Serving since (year)", "સેવા શરૂ કર્યાનું વર્ષ", "role", SpecialInput.NUMBER, maxLength = 4),
        SpecialSpec("appointmentReference", "Appointment / election reference", "નિમણૂક / ચૂંટણી સંદર્ભ", "role"),
        SpecialSpec("responsibilities", "Responsibilities", "જવાબદારીઓ", "role", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("contribution", "Community contributions", "સમાજમાં યોગદાન", "role", SpecialInput.PARAGRAPH, maxLength = 1000),
        SpecialSpec("publicIntroduction", "Member introduction", "સભ્યનો પરિચય", "community", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Request position verification", "હોદ્દાની ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
