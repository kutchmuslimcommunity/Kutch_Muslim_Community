package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog

/** Stable stored IDs; existing fields are retained. New directory fields are optional. */
internal fun matrimonialNumberChoices(range: IntRange): List<SpecialChoice> =
    range.map { value -> SpecialChoice(value.toString(), value.toString(), value.toString()) }

internal fun matrimonialProfileSpecs(): List<SpecialSpec> = listOf(
        SpecialSpec("currentlyEarning", "Currently earning?", "હાલ આવક છે?", "details", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("incomeRange", "Monthly income (optional)", "માસિક આવક (વૈકલ્પિક)", "details", SpecialInput.DROPDOWN,
            opts(choice("Do Not Want to Disclose", "જાહેર કરવાનું પસંદ નથી", "Prefer not to disclose"),
                choice("Below ₹15,000", "₹15,000થી ઓછું"), choice("₹15,000–₹30,000", "₹15,000–₹30,000"),
                choice("₹30,000–₹50,000", "₹30,000–₹50,000"), choice("₹50,000–₹1 Lakh", "₹50,000–₹1 લાખ"),
                choice("₹1 Lakh+", "₹1 લાખથી વધુ"), choice("Other", "અન્ય")) +
                RegistrationCatalog.income.filter { it.id != "No Income" }.map { SpecialChoice(it.id, it.en, it.gu) }),
        SpecialSpec("incomeOther", "Specify income range", "આવકની વિગતો", "details"),
        SpecialSpec("heightUnit", "Height unit", "ઊંચાઈનું માપ", "details", SpecialInput.DROPDOWN,
            opts(choice("cm", "સેન્ટિમીટર", "Centimetres"), choice("ft", "ફૂટ / ઇંચ", "Feet / inches"))),
        SpecialSpec("heightCm", "Height (cm)", "ઊંચાઈ (સેમી)", "details", SpecialInput.DROPDOWN, matrimonialNumberChoices(90..250)),
        SpecialSpec("heightFeet", "Feet", "ફૂટ", "details", SpecialInput.DROPDOWN, matrimonialNumberChoices(3..8)),
        SpecialSpec("heightInches", "Inches", "ઇંચ", "details", SpecialInput.DROPDOWN, matrimonialNumberChoices(0..11)),
        SpecialSpec("weightKg", "Weight (kg, private)", "વજન (કિગ્રા, ખાનગી)", "details", SpecialInput.NUMBER, maxLength = 8),
        SpecialSpec("hasChildren", "Do you have children?", "સંતાન છે?", "family", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("childrenCount", "Number of children", "સંતાનોની સંખ્યા", "family", SpecialInput.NUMBER),
        SpecialSpec("childrenLivingWith", "Children currently live with", "સંતાન કોની સાથે રહે છે", "family", SpecialInput.DROPDOWN,
            opts(choice("Self", "મારી સાથે"), choice("Other parent", "બીજા માતા / પિતા સાથે"),
                choice("Other family", "અન્ય પરિવાર સાથે"), choice("Shared", "બંને સાથે"))),
        SpecialSpec("maritalDetails", "Additional marriage / family details", "લગ્ન / પરિવાર વિશે વિગતો", "family", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("familyIntroduction", "Family background (optional)", "પરિવારનો પરિચય (વૈકલ્પિક)", "family", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("about", "Previous private introduction", "અગાઉનો ખાનગી પરિચય", "privateNotes", SpecialInput.PARAGRAPH,
            maxLength = 800),
        SpecialSpec("publicAbout", "About me (visible in listing)", "મારો પરિચય (લગ્નસંબંધની યાદીમાં દેખાશે)", "intro", SpecialInput.PARAGRAPH, maxLength = 400),
        SpecialSpec("partnerEmployment", "Preferred employment status", "જીવનસાથીની રોજગાર સ્થિતિ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Employed", "નોકરી"), choice("Self-employed", "સ્વરોજગાર"), choice("Student", "વિદ્યાર્થી"), choice("Not employed", "હાલ રોજગાર નથી", "Not currently employed"))),
        SpecialSpec("partnerChildrenPreference", "Open to a partner with children?", "સંતાન ધરાવતા જીવનસાથી માટે તૈયાર છો?", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Yes", "હા"), choice("No", "ના"), choice("Discuss", "પરસ્પર ચર્ચા મુજબ", "Open to discussion"))),
        SpecialSpec("willingToRelocate", "Willing to relocate after marriage?", "લગ્ન પછી સ્થળ બદલવા તૈયાર?", "match", SpecialInput.DROPDOWN,
            opts(choice("Yes", "હા"), choice("No", "ના"), choice("Discuss", "પરસ્પર ચર્ચા મુજબ", "Open to discussion"))),
        SpecialSpec("partnerAgeMin", "Partner minimum age", "જીવનસાથીની ઓછામાં ઓછી ઉંમર", "match", SpecialInput.DROPDOWN, matrimonialNumberChoices(18..85)),
        SpecialSpec("partnerAgeMax", "Partner maximum age", "જીવનસાથીની વધુમાં વધુ ઉંમર", "match", SpecialInput.DROPDOWN, matrimonialNumberChoices(18..85)),
        SpecialSpec("partnerEducation", "Partner education", "જીવનસાથીનું શિક્ષણ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Secondary", "માધ્યમિક"),
                choice("Higher Secondary", "ઉચ્ચતર માધ્યમિક"), choice("Graduate", "સ્નાતક"),
                choice("Postgraduate", "અનુસ્નાતક"), choice("Professional", "વ્યાવસાયિક"),
                choice("Islamic Education", "ઇસ્લામિક શિક્ષણ"), choice("Other", "અન્ય"))),
        SpecialSpec("partnerEducationOther", "Specify education (private note)", "શિક્ષણ જણાવો (ખાનગી નોંધ)", "match"),
        SpecialSpec("partnerLocationScope", "Preferred location region", "પસંદગીનો પ્રદેશ", "match", SpecialInput.DROPDOWN,
            opts(choice("Kutch", "કચ્છ"), choice("Gujarat", "ગુજરાત"), choice("Anywhere in India", "ભારતમાં ક્યાંય"),
                choice("Overseas", "વિદેશ"), choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"))),
        SpecialSpec("partnerLocation", "Preferred Taluka / location", "પસંદગીનો તાલુકો / સ્થળ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Same Taluka", "પોતાના તાલુકામાં"),
                choice("Abdasa", "અબડાસા"), choice("Anjar", "અંજાર"), choice("Bhachau", "ભચાઉ"),
                choice("Bhuj", "ભુજ"), choice("Gandhidham", "ગાંધીધામ"), choice("Lakhpat", "લખપત"),
                choice("Mandvi", "માંડવી"), choice("Mundra", "મુન્દ્રા"), choice("Nakhatrana", "નખત્રાણા"),
                choice("Rapar", "રાપર"), choice("Other", "અન્ય"))),
        SpecialSpec("partnerLocationOther", "Specify location (private note)", "સ્થળ જણાવો (ખાનગી નોંધ)", "match"),
        SpecialSpec("partnerMaritalStatus", "Partner marital status", "જીવનસાથીની વૈવાહિક સ્થિતિ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Single", "અપરિણીત"),
                choice("Divorced", "છૂટાછેડા થયેલા"), choice("Widowed", "વિધવા"),
                choice("Widower", "વિધુર"))),
        SpecialSpec("publicExpectations", "Partner expectations (visible in listing)", "જીવનસાથીની અપેક્ષાઓ (લગ્નસંબંધની યાદીમાં દેખાશે)", "match", SpecialInput.PARAGRAPH, maxLength = 400),
        SpecialSpec("expectations", "Previous private expectations", "અગાઉની ખાનગી અપેક્ષાઓ", "privateNotes", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("preferredContactMethod", "Preferred contact method", "પસંદગીનો સંપર્ક", "privacy", SpecialInput.DROPDOWN,
            opts(choice("Via App", "એપ દ્વારા"), choice("Phone", "ફોન"), choice("WhatsApp", "વોટ્સએપ"),
                choice("Family Contact", "પરિવાર દ્વારા"))),
        SpecialSpec("photoConsent", "Share photos after contact approval?", "સંપર્ક મંજૂરી પછી ફોટા બતાવો?", "privacy", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("contactVisibility", "Contact sharing", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN,
            opts(choice("Private", "સંપર્ક ખાનગી"), choice("After Approval", "પરસ્પર સંમતિ પછી", "After mutual consent"))),
        SpecialSpec("selfNamaz", "Namaz (daily prayers)", "નમાઝની નિયમિતતા", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Five daily prayers", "5 વક્તની નમાઝ", "All 5 daily prayers"), choice("Regularly", "નિયમિત નમાઝ", "Prays regularly"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not currently", "હાલ નમાઝ અદા કરતા નથી", "Does not currently pray"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfIslamicEducation", "Islamic education", "ઇસ્લામિક શિક્ષણ", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("No formal education", "ઔપચારિક દીની શિક્ષણ નથી", "No formal Islamic education"), choice("Basic Islamic studies", "પ્રાથમિક દીની શિક્ષણ", "Basic Islamic education"), choice("Maktab / Madresa", "મક્તબ / મદરસાનું શિક્ષણ", "Maktab / Madrasa education"), choice("Hafiz / Hafiza", "હાફિઝ / હાફિઝા"), choice("Alim / Alima", "આલિમ / આલિમા", "Alim / Alima"), choice("Other", "અન્ય"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfIslamicKnowledge", "Islamic knowledge", "ઇસ્લામિક જ્ઞાન", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Learning", "દીની જ્ઞાન મેળવી રહ્યા છે", "Currently learning"), choice("Basic", "પ્રાથમિક જ્ઞાન", "Basic knowledge"), choice("Intermediate", "મધ્યમ સ્તરનું જ્ઞાન", "Intermediate knowledge"), choice("Advanced", "ઊંડાણપૂર્વકનું જ્ઞાન", "Advanced knowledge"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfBeard", "Beard", "દાઢી", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Full beard", "સંપૂર્ણ દાઢી", "Full beard"), choice("Trimmed beard", "ટૂંકી દાઢી", "Trimmed beard"), choice("Clean-shaven", "દાઢી રાખતા નથી", "Clean-shaven"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfSalwarKurta", "Salwar / Kurta", "સલવાર / કુર્તો", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfHijab", "Hijab", "હિજાબ", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("selfBurqa", "Burqa", "બુરખો", "faithSelf", SpecialInput.DROPDOWN,
            opts(choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerNamaz", "Preferred Namaz practice", "જીવનસાથીની નમાઝની નિયમિતતા", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Five daily prayers", "5 વક્તની નમાઝ", "All 5 daily prayers"), choice("Regularly", "નિયમિત નમાઝ", "Prays regularly"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not currently", "હાલ નમાઝ અદા કરતા નથી", "Does not currently pray"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerIslamicEducation", "Preferred Islamic education", "જીવનસાથીનું દીની શિક્ષણ", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("No formal education", "ઔપચારિક દીની શિક્ષણ નથી", "No formal Islamic education"), choice("Basic Islamic studies", "પ્રાથમિક દીની શિક્ષણ", "Basic Islamic education"), choice("Maktab / Madresa", "મક્તબ / મદરસાનું શિક્ષણ", "Maktab / Madrasa education"), choice("Hafiz / Hafiza", "હાફિઝ / હાફિઝા"), choice("Alim / Alima", "આલિમ / આલિમા", "Alim / Alima"), choice("Other", "અન્ય"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerIslamicKnowledge", "Preferred Islamic knowledge", "જીવનસાથીનું દીની જ્ઞાન", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Learning", "દીની જ્ઞાન મેળવી રહ્યા છે", "Currently learning"), choice("Basic", "પ્રાથમિક જ્ઞાન", "Basic knowledge"), choice("Intermediate", "મધ્યમ સ્તરનું જ્ઞાન", "Intermediate knowledge"), choice("Advanced", "ઊંડાણપૂર્વકનું જ્ઞાન", "Advanced knowledge"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerBeard", "Beard preference", "દાઢી અંગે પસંદગી", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Full beard", "સંપૂર્ણ દાઢી", "Full beard"), choice("Trimmed beard", "ટૂંકી દાઢી", "Trimmed beard"), choice("Clean-shaven", "દાઢી રાખતા નથી", "Clean-shaven"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerSalwarKurta", "Salwar / Kurta preference", "સલવાર / કુર્તા અંગે પસંદગી", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerHijab", "Hijab preference", "હિજાબ અંગે પસંદગી", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("partnerBurqa", "Burqa preference", "બુરખા અંગે પસંદગી", "faithMatch", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈ ખાસ પસંદગી નથી", "No specific preference"), choice("Usually", "નિયમિત રીતે પહેરે છે", "Usually wears"), choice("Sometimes", "ક્યારેક", "Occasionally"), choice("Not usually", "સામાન્ય રીતે પહેરતા નથી", "Does not usually wear"), choice("Prefer not to say", "જણાવવાનું પસંદ નથી", "Prefer not to disclose"))),
        SpecialSpec("listingRequest", "Matrimonial listing", "લગ્ન પ્રોફાઇલની નોંધણી", "privacy", SpecialInput.DROPDOWN, listing)
    )

/** Copy the original registration income only into an uninitialised matrimonial form. */
internal fun matrimonialIncomeDefaults(member: Map<String, Any?>, saved: Map<String, Any?>): Map<String, Any?> {
    if (saved["incomeDefaultInitialized"] == "Yes" || saved["currentlyEarning"]?.toString().orEmpty().isNotBlank() || saved["incomeRange"]?.toString().orEmpty().isNotBlank()) return saved
    val income = member.str("monthlyIncome")
    if (income == "No Income") return saved + ("currentlyEarning" to "No")
    if (income == "Do Not Want to Disclose") return saved + ("incomeRange" to income)
    if (RegistrationCatalog.income.any { it.id == income }) return saved + mapOf("currentlyEarning" to "Yes", "incomeRange" to income)
    return saved
}
