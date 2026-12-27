package com.kutchmuslim.enterprise.features.profile

/** Existing political fields; stored keys and choices are unchanged. */
internal fun politicalLeaderProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("participationType", "Political involvement", "રાજકીય જોડાણ", "role", SpecialInput.DROPDOWN,
            opts(choice("Volunteer", "સ્વયંસેવક"), choice("Party Member", "પક્ષ સભ્ય"),
                choice("Committee Member", "સમિતિ સભ્ય"), choice("Party Office Bearer", "પક્ષના હોદ્દેદાર"),
                choice("Elected Representative", "ચૂંટાયેલા પ્રતિનિધિ"),
                choice("Independent", "અપક્ષ")), requiredForReview = true),
        SpecialSpec("organization", "Party / organization", "પક્ષ / સંસ્થા", "role", requiredForReview = true),
        SpecialSpec("designation", "Role / designation", "હોદ્દો / પદ", "role", requiredForReview = true),
        SpecialSpec("level", "Position level", "હોદ્દાનો સ્તર", "role", SpecialInput.DROPDOWN,
            opts(choice("Local", "સ્થાનિક"), choice("Taluka", "તાલુકો"), choice("District", "જિલ્લો"),
                choice("State", "રાજ્ય"), choice("National", "રાષ્ટ્રીય"))),
        SpecialSpec("area", "Constituency / area", "મતવિસ્તાર / વિસ્તાર", "role"),
        SpecialSpec("servingSince", "Since (year)", "કયા વર્ષથી", "role", SpecialInput.NUMBER),
        SpecialSpec("electionYear", "Election year (if elected)", "ચૂંટણી વર્ષ (ચૂંટાયેલા હોય તો)", "role", SpecialInput.NUMBER),
        SpecialSpec("responsibilities", "Work / responsibilities", "કામ / જવાબદારી", "role", SpecialInput.PARAGRAPH, maxLength = 900),
        SpecialSpec("publicIntroduction", "Brief introduction", "ટૂંકો પરિચય", "role", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Request role verification", "હોદ્દાની ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
