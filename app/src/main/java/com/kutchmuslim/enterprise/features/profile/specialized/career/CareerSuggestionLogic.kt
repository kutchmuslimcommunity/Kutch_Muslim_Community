package com.kutchmuslim.enterprise.features.profile

internal val careerLanguageChoices = opts(choice("Gujarati", "ગુજરાતી"), choice("Hindi", "હિન્દી"),
    choice("English", "અંગ્રેજી"), choice("Kutchi", "કચ્છી"), choice("Urdu", "ઉર્દૂ"),
    choice("Arabic", "અરબી"), choice("Marathi", "મરાઠી"), choice("Sindhi", "સિંધી"))
internal val careerComputerChoices = opts(choice("MS Excel", "એમએસ એક્સેલ"), choice("MS Word", "એમએસ વર્ડ"),
    choice("Tally", "ટેલી"), choice("Data Entry", "ડેટા એન્ટ્રી"), choice("Computer Basics", "કમ્પ્યુટરની મૂળભૂત જાણકારી"),
    choice("Google Sheets", "ગૂગલ શીટ્સ"), choice("PowerPoint", "પાવરપોઇન્ટ"), choice("AutoCAD", "ઓટોકેડ"),
    choice("Photoshop", "ફોટોશોપ"), choice("Python", "પાયથન"), choice("Java", "જાવા"), choice("Kotlin", "કોટલિન"))
internal fun careerSelection(value: String, multiple: Boolean): List<String> =
    (if (multiple) value.split(',') else listOf(value)).map { it.trim() }.filter { it.isNotBlank() }.distinct()
internal fun careerMatchingChoices(options: List<SpecialChoice>, query: String): List<SpecialChoice> {
    val q = query.trim()
    return options.filter { q.isEmpty() || it.en.contains(q, true) || it.gu.contains(q, true) || it.id.contains(q, true) }.distinctBy { it.id }
}
internal fun careerChoiceSelected(selected: List<String>, option: SpecialChoice): Boolean =
    selected.any { it.equals(option.id, true) || it.equals(option.en, true) || it == option.gu }
internal fun careerToggleChoice(selected: List<String>, option: SpecialChoice, multiple: Boolean): List<String> {
    if (!multiple) return listOf(option.id)
    return if (careerChoiceSelected(selected, option)) selected.filterNot { careerChoiceSelected(listOf(it), option) }
        else selected + option.id
}

internal val careerDepartmentChoices = opts(choice("Sales", "વેચાણ"), choice("Operations", "કામગીરી"),
    choice("Accounts & Finance", "હિસાબ અને નાણાં"), choice("Human Resources", "માનવ સંસાધન"),
    choice("IT", "આઈટી"), choice("Administration", "વહીવટ"), choice("Customer Service", "ગ્રાહક સેવા"),
    choice("Production", "ઉત્પાદન"), choice("Maintenance", "સમારકામ"), choice("Logistics", "લોજિસ્ટિક્સ"))
internal val careerCourseChoices = opts(choice("BA", "બીએ"), choice("BCom", "બીકોમ"), choice("BSc", "બીએસસી"),
    choice("BBA", "બીબીએ"), choice("BCA", "બીસીએ"), choice("BE / BTech", "બીઈ / બીટેક"),
    choice("MA", "એમએ"), choice("MCom", "એમકોમ"), choice("MSc", "એમએસસી"), choice("MBA", "એમબીએ"),
    choice("MCA", "એમસીએ"), choice("Diploma", "ડિપ્લોમા"), choice("ITI", "આઈટીઆઈ"),
    choice("Vocational Training", "વ્યવસાયિક તાલીમ"))

/** Built-in labels win if a shared suggestion duplicates a known option. */
internal fun mergeCareerChoices(builtIn: List<SpecialChoice>, shared: List<SpecialChoice>): List<SpecialChoice> {
    val ids = mutableSetOf<String>()
    val en = mutableSetOf<String>()
    val gu = mutableSetOf<String>()
    val standard = builtIn.distinctBy { it.id }
    standard.forEach { option ->
        ids.add(option.id.trim().lowercase(java.util.Locale.ROOT)); en.add(option.en.trim().lowercase(java.util.Locale.ROOT)); gu.add(option.gu.trim())
    }
    return standard + shared.filter { option ->
        val key = option.id.trim().lowercase(java.util.Locale.ROOT)
        val english = option.en.trim().lowercase(java.util.Locale.ROOT)
        val gujarati = option.gu.trim()
        if (key in ids || english in en || gujarati in gu) false
        else { ids.add(key); en.add(english); gu.add(gujarati); true }
    }
}
