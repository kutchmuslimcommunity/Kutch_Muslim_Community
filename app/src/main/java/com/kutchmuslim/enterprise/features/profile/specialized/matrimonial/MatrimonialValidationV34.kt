package com.kutchmuslim.enterprise.features.profile

internal fun matrimonialIssueText(issue: String?, gu: Boolean): String? {
    if (issue == null) return null
    val pair = when (issue) {
        "MATRIMONIAL_PROFILE_DISABLED" -> "Matrimonial server saving is not enabled. Contact support; pending changes are retained." to "લગ્ન પ્રોફાઇલ સર્વર સાચવણી સક્રિય નથી. સહાય મેળવો; બાકી ફેરફારો જળવાયા છે."
        "MATRIMONIAL_PUBLIC_TEXT_PRIVATE" -> "Remove phone numbers, IDs, email addresses and links from public text." to "જાહેર લખાણમાંથી ફોન નંબર, ઓળખ નંબર, ઇમેઇલ અને લિંક દૂર કરો."
        "MATRIMONIAL_INVALID_DETAILS" -> "Check Matrimonial eligibility, height, partner ages, children and privacy choices. Pending changes are retained." to "લગ્નની પાત્રતા, ઊંચાઈ, જીવનસાથીની ઉંમર, સંતાન અને ગોપનીયતાની પસંદગી તપાસો. બાકી ફેરફારો જળવાયા છે."
        "Matrimonial profile is not applicable to this member" -> "Matrimonial requires an eligible adult member." to "લગ્ન પ્રોફાઇલ માટે પાત્ર પુખ્ત સભ્ય જરૂરી છે."
        "Partner age range must be 18–85 and minimum ≤ maximum" -> "Partner ages must be 18–85; minimum cannot exceed maximum." to "જીવનસાથીની ઉંમર 18–85 હોવી જોઈએ; ન્યૂનતમ ઉંમર મહત્તમ કરતાં વધુ ન હોવી જોઈએ."
        "Specify your income range" -> "Enter the selected other income range." to "પસંદ કરેલ અન્ય આવકની વિગતો દાખલ કરો."
        "Specify preferred partner education" -> "Enter the selected other education." to "પસંદ કરેલ અન્ય શિક્ષણ દાખલ કરો."
        "Specify preferred partner location" -> "Enter the selected other location." to "પસંદ કરેલ અન્ય સ્થળ દાખલ કરો."
        "Height must be 90–250 cm" -> "Height must be 90–250 cm." to "ઊંચાઈ 90–250 સેમી હોવી જોઈએ."
        "Enter a valid height in feet and inches" -> "Select feet 3–8 and inches 0–11." to "ફૂટ 3–8 અને ઇંચ 0–11 પસંદ કરો."
        "MATRIMONIAL_FAITH_OPTION" -> "Select an applicable Islamic lifestyle or preference option." to "લાગુ પડતો દીની જીવનશૈલી અથવા પસંદગીનો વિકલ્પ પસંદ કરો."
        "MATRIMONIAL_WEIGHT_RANGE" -> "Enter a weight between 25 and 250 kg." to "25 થી 250 કિગ્રા વચ્ચે વજન દાખલ કરો."
        "Maximum 20 children" -> "Maximum 20 children." to "વધુમાં વધુ 20 સંતાન."
        else -> null
    }
    if (pair != null) {
        val code = when (issue) {
            "MATRIMONIAL_INVALID_DETAILS", "MATRIMONIAL_PUBLIC_TEXT_PRIVATE", "MATRIMONIAL_PROFILE_DISABLED", "MATRIMONIAL_WEIGHT_RANGE", "MATRIMONIAL_FAITH_OPTION" -> issue
            "Matrimonial profile is not applicable to this member" -> "MATRIMONIAL_INELIGIBLE"
            "Partner age range must be 18–85 and minimum ≤ maximum" -> "MATRIMONIAL_PARTNER_AGE"
            "Specify your income range" -> "MATRIMONIAL_INCOME_OTHER"
            "Specify preferred partner education" -> "MATRIMONIAL_EDUCATION_OTHER"
            "Specify preferred partner location" -> "MATRIMONIAL_LOCATION_OTHER"
            "Maximum 20 children" -> "MATRIMONIAL_CHILD_LIMIT"
            else -> "MATRIMONIAL_HEIGHT"
        }
        return (if (gu) pair.second else pair.first) + " [$code]"
    }
    if (issue.startsWith("Child ") && issue.endsWith(": select gender and valid age")) {
        val index = issue.substringAfter("Child ").substringBefore(":")
        return (if (gu) "સંતાન $index: માન્ય લિંગ અને ઉંમર પસંદ કરો." else "Child $index: select gender and valid age.") + " [MATRIMONIAL_CHILD_DETAILS]"
    }
    val field = matrimonialProfileSpecs().firstOrNull { issue.startsWith(it.en + ": ") } ?: return null
    val reason = when (issue.substringAfter(": ")) {
        "too many characters" -> "MATRIMONIAL_FIELD_LENGTH" to (if (gu) "અક્ષરોની મર્યાદા તપાસો" else "Check the character limit")
        "numbers only" -> "MATRIMONIAL_FIELD_NUMBER" to (if (gu) "માત્ર અંકો દાખલ કરો" else "Enter numbers only")
        "select a valid option" -> "MATRIMONIAL_FIELD_OPTION" to (if (gu) "માન્ય વિકલ્પ પસંદ કરો" else "Select a valid option")
        else -> return null
    }
    return (if (gu) field.gu else field.en) + ": " + reason.second + " [${reason.first}]"
}

internal fun matrimonialSafeListingText(value: String): Boolean {
    val normalized = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC).map { c ->
        when (c) { in '૦'..'૯' -> '0' + (c - '૦'); in '٠'..'٩' -> '0' + (c - '٠'); else -> c }
    }.joinToString("")
    return value.length <= 400 && !Regex("(?:\\d[\\s().+\\-]*){7,}|@|https?:|www\\.|\\b(?:wa\\.me|t\\.me)\\b", RegexOption.IGNORE_CASE).containsMatchIn(normalized)
}
