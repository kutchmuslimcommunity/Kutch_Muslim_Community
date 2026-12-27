package com.kutchmuslim.enterprise.features.religious

internal val institutionPrayers = listOf("fajr", "zuhr", "asr", "maghrib", "isha", "juma")
internal data class InstitutionField(val key: String, val en: String, val gu: String, val numeric: Boolean = false)
internal val institutionCommonFields = listOf(
    InstitutionField("waqfNo", "Waqf number", "વકફ નંબર"),
    InstitutionField("contactNo", "Contact number", "સંપર્ક નંબર"),
    InstitutionField("latitude", "Latitude", "અક્ષાંશ"),
    InstitutionField("longitude", "Longitude", "રેખાંશ")
)
internal val institutionMasjidFields = listOf(
    InstitutionField("area", "Area", "વિસ્તાર"),
    InstitutionField("imamName", "Imam", "ઇમામ"),
    InstitutionField("mutawalliName", "Mutawalli", "મુતવલ્લી"),
    InstitutionField("capacity", "Capacity", "ક્ષમતા", true)
)
internal val institutionTrustFields = listOf(
    InstitutionField("registrationNo", "Trust registration number", "ટ્રસ્ટ નોંધણી નંબર"),
    InstitutionField("trustType", "Trust type", "ટ્રસ્ટનો પ્રકાર"),
    InstitutionField("chairpersonName", "Chairperson", "પ્રમુખ"),
    InstitutionField("secretaryName", "Secretary", "મંત્રી"),
    InstitutionField("address", "Address", "સરનામું"),
    InstitutionField("services", "Services / activities", "સેવાઓ / પ્રવૃત્તિઓ"),
    InstitutionField("email", "Email", "ઇમેઇલ"),
    InstitutionField("website", "Website", "વેબસાઇટ")
)
internal val institutionMadresaFields = listOf(
    InstitutionField("maulanaName", "Maulana", "મૌલાના"),
    InstitutionField("courses", "Courses", "અભ્યાસક્રમ"),
    InstitutionField("totalStudents", "Total students", "કુલ વિદ્યાર્થીઓ", true),
    InstitutionField("madresaType", "Madresa type", "મદ્રેસાનો પ્રકાર"),
    InstitutionField("timings", "Timings", "સમય"),
    InstitutionField("morningTimings", "Morning timings", "સવારનો સમય"),
    InstitutionField("eveningTimings", "Evening timings", "સાંજનો સમય"),
    InstitutionField("email", "Email", "ઇમેઇલ"),
    InstitutionField("website", "Website", "વેબસાઇટ"),
    InstitutionField("facilities", "Facilities", "સુવિધાઓ")
)


internal fun institutionActionLabel(tab: Int, gu: Boolean, edit: Boolean): String =
    if (gu) listOf("મસ્જિદ", "મદ્રેસા", "ટ્રસ્ટ")[tab] + if (edit) " સુધારો" else " ઉમેરો"
    else (if (edit) "Edit " else "Add ") + listOf("Masjid", "Madresa", "Trust")[tab]
