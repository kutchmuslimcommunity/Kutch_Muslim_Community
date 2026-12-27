package com.kutchmuslim.enterprise.features.profile

internal fun careerV33Issue(values: Map<String, String>): String? {
    fun bounded(key: String, max: Int): Boolean = values[key].orEmpty().let { it.isEmpty() || (it.all { c -> c in '0'..'9' } && (it.toIntOrNull() ?: -1) in 0..max) }
    for (prefix in listOf("expected", "current")) {
        if (!bounded(prefix + "PayAmount", 999999999) ||
            (values[prefix + "PayAmount"].orEmpty().isNotBlank() && values[prefix + "PayUnit"].orEmpty() in listOf("", "Negotiable"))) return "CAREER_INVALID_PAY"
    }
    if (!bounded("experienceYears", 70) || !bounded("experienceMonths", 11)) return "CAREER_INVALID_EXPERIENCE"
    if (values["isFresher"] == "Yes" && ((values["experienceYears"]?.toIntOrNull() ?: 0) != 0 || (values["experienceMonths"]?.toIntOrNull() ?: 0) != 0)) return "CAREER_FRESHER_EXPERIENCE"
    if (!bounded("currentAnnualCtc", 999999999) || !bounded("expectedAnnualCtc", 999999999)) return "CAREER_INVALID_PAY"
    val start = values["employerStartDate"].orEmpty()
    val end = values["employerEndDate"].orEmpty()
    val now = java.util.Calendar.getInstance()
    fun validDate(raw: String): Boolean = raw.isBlank() || (Regex("^[0-9]{2}/[0-9]{2}/[0-9]{4}$").matches(raw) && parseDate(raw)?.let { !it.after(now) && it.get(java.util.Calendar.YEAR) >= 1900 } == true)
    if (!validDate(start) || !validDate(end) || (end.isNotBlank() && (start.isBlank() || careerEmployerDuration(start, end, false) == null)) ||
        (end.isNotBlank() && values["employmentStatus"] in setOf("Employed", "Self-employed"))) return "CAREER_INVALID_EMPLOYER_DATE"
    val email = values["careerEmail"].orEmpty()
    if (email.isNotBlank() && (email.length > 254 || !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email))) return "CAREER_INVALID_EMAIL"
    return null
}

internal fun careerIssueText(code: String?, gu: Boolean): String? {
    val text = when (code) {
        "CAREER_INVALID_PREFERRED_LOCATION" -> "Select only the listed preferred locations. Remove old locations before changing this field." to "માત્ર દર્શાવેલા પસંદગીનાં સ્થળો પસંદ કરો. બદલતા પહેલાં જૂનાં સ્થળો દૂર કરો."
        "CAREER_CATALOG_OPTION_MISSING" -> "The selected shared option no longer exists. Reopen the list and select again." to "પસંદ કરેલો વહેંચાયેલ વિકલ્પ ઉપલબ્ધ નથી. યાદી ફરી ખોલીને પસંદ કરો."
        "CAREER_INVALID_PAY" -> "Enter a valid annual CTC or pay amount (up to 9 digits), or leave it blank. Existing nonannual pay must keep its pay period." to "માન્ય વાર્ષિક CTC અથવા પગાર (વધુમાં વધુ 9 અંક) દાખલ કરો અથવા ખાલી રાખો. અગાઉના પગારનો સમયગાળો જાળવો."
        "CAREER_INVALID_EXPERIENCE" -> "Enter experience from 0–70 years and 0–11 months." to "અનુભવ 0–70 વર્ષ અને 0–11 મહિના દાખલ કરો."
        "CAREER_FRESHER_EXPERIENCE" -> "A fresher must have zero experience. Select experienced if you have worked before." to "નવા ઉમેદવારનો અનુભવ શૂન્ય હોવો જોઈએ. અનુભવ હોય તો અનુભવી પસંદ કરો."
        "CAREER_INVALID_EMAIL" -> "Enter a valid email address or leave it blank." to "માન્ય ઈમેલ દાખલ કરો અથવા ખાલી રાખો."
        "CAREER_INVALID_PREFERENCES_LENGTH" -> "Select fewer preferred roles or locations." to "પસંદગીની નોકરી અથવા સ્થળ ઓછાં પસંદ કરો."
        "CAREER_INVALID_HIGHEST_QUALIFICATION" -> "Choose a valid highest qualification." to "માન્ય ઉચ્ચતમ લાયકાત પસંદ કરો."
        "CAREER_INVALID_EMPLOYER_INDUSTRY" -> "Choose a valid employer industry." to "સંસ્થાનો માન્ય ઉદ્યોગ પસંદ કરો."
        "CAREER_INVALID_EMPLOYER_DATE" -> "Check joining and leaving dates. Current employment cannot have a leaving date." to "જોડાવાની અને છોડવાની તારીખ તપાસો. હાલની નોકરીમાં છોડવાની તારીખ ન હોવી જોઈએ."
        "CAREER_INVALID_PROJECT_DATE" -> "Check project dates: the end must follow the start and dates cannot be in the future." to "પ્રોજેક્ટની તારીખ તપાસો: અંત શરૂઆત પછી અને તારીખ ભવિષ્યની ન હોવી જોઈએ."
        "CAREER_INVALID_EDUCATION_YEAR" -> "Check education start and passing years." to "શિક્ષણની શરૂઆત અને પાસ થવાનું વર્ષ તપાસો."
        "CAREER_INVALID_IT_EXPERIENCE" -> "Check IT skill experience and last-used year." to "આઈટી કુશળતાનો અનુભવ અને છેલ્લું વર્ષ તપાસો."
        "CAREER_TOO_MANY_RECORDS" -> "A section accepts at most 12 additional records." to "વિભાગમાં વધુમાં વધુ 12 વધારાની નોંધ ઉમેરી શકાય છે."
        "CAREER_INVALID_PROFICIENCY", "CAREER_INVALID_LANGUAGE", "CAREER_INVALID_PROJECT_STATUS", "CAREER_INVALID_COURSE_TYPE", "CAREER_INVALID_CAREERTRACK", "CAREER_INVALID_PREFERREDCONTRACT", "CAREER_INVALID_PREFERREDSHIFT", "CAREER_INVALID_EXPECTEDPAYUNIT", "CAREER_INVALID_CURRENTPAYUNIT" -> "Select a valid option in the indicated Career field." to "કારકિર્દીની દર્શાવેલી વિગતોમાં માન્ય વિકલ્પ પસંદ કરો."
        "CAREER_INVALID_RECORD" -> "Check the added Career records and try again." to "ઉમેરેલી કારકિર્દીની નોંધો તપાસીને ફરી પ્રયત્ન કરો."
        "CAREER_JOB_OPT_IN_NOT_ELIGIBLE", "CAREER_DIRECTORY_NOT_ELIGIBLE" -> "Your membership or directory settings do not allow a Jobs listing. Check your eligibility or contact support." to "તમારી સભ્યપદ અથવા ડિરેક્ટરીની સેટિંગ્સ નોકરીની નોંધ માટે માન્ય નથી. પાત્રતા તપાસો અથવા સહાયનો સંપર્ક કરો."
        "CAREER_PROFILE_DISABLED" -> "Career saving is disabled on the server. Your pending changes are retained. Retry after support enables Career saving." to "સર્વર પર કારકિર્દી સાચવવાની સેવા બંધ છે. બાકી ફેરફારો જળવાયા છે. સેવા ચાલુ થયા પછી ફરી પ્રયત્ન કરો."
        else -> return null
    }
    return (if (gu) text.second else text.first) + " [$code]"
}
