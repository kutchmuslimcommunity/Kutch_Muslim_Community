package com.kutchmuslim.enterprise.features.profile

internal fun specialFields(type: String): List<SpecialField> =
    when (type) {
        "career" -> listOf(
            SpecialField("jobTitle", "Desired Job / Role", "ઇચ્છિત નોકરી"),
            SpecialField("skills", "Skills", "કુશળતા", true),
            SpecialField("experience", "Work Experience", "અનુભવ", true),
            SpecialField("qualifications", "Qualifications", "લાયકાત"),
            SpecialField("preferredLocation", "Work Location", "કામનું સ્થળ"),
            SpecialField("expectedSalary", "Expected Salary", "અપેક્ષિત પગાર"),
            SpecialField("availability", "Availability", "ઉપલબ્ધતા"),
            SpecialField("portfolio", "Resume / Portfolio Link", "રિઝ્યૂમે લિંક")
        )
        "matrimonial" -> listOf(
            SpecialField("height", "Height", "ઊંચાઈ"),
            SpecialField("maritalDetails", "Marital / Children Details", "લગ્ન / સંતાન", true),
            SpecialField("about", "About Myself", "મારા વિશે", true),
            SpecialField("partnerAge", "Preferred Partner Age", "જીવનસાથીની ઉંમર"),
            SpecialField("partnerEducation", "Partner Education", "શિક્ષણ"),
            SpecialField("partnerLocation", "Preferred Location", "પસંદગીનું સ્થળ"),
            SpecialField("partnerMaritalStatus", "Partner Marital Status", "વૈવાહિક સ્થિતિ"),
            SpecialField("expectations", "Partner Expectations", "અપેક્ષાઓ", true)
        )
        "samajik" -> listOf(
            SpecialField("organization", "Samaj / Organization", "સમાજ / સંસ્થા"),
            SpecialField("designation", "Samajik Position", "સામાજિક હોદ્દો"),
            SpecialField("scope", "Area / Taluka / District", "વિસ્તાર / તાલુકો"),
            SpecialField("servingSince", "Serving Since", "સેવા શરૂ કર્યાનું વર્ષ"),
            SpecialField("responsibilities", "Responsibilities", "જવાબદારીઓ", true),
            SpecialField("contribution", "Community Contribution", "સમાજમાં યોગદાન", true)
        )
        "doctor" -> listOf(
            SpecialField("qualification", "Medical Qualification", "તબીબી લાયકાત"),
            SpecialField("specialization", "Specialization", "વિશેષતા"),
            SpecialField("registrationNumber", "Medical Registration Number", "મેડિકલ નોંધણી"),
            SpecialField("clinicName", "Hospital / Clinic", "હોસ્પિટલ"),
            SpecialField("clinicAddress", "Address", "સરનામું", true),
            SpecialField("experience", "Experience", "અનુભવ"),
            SpecialField("timings", "Timings", "સમય"),
            SpecialField("contact", "Professional Contact", "સંપર્ક")
        )
        "lawyer" -> listOf(
            SpecialField("qualification", "Law Qualification", "કાયદાની લાયકાત"),
            SpecialField("registrationNumber", "Bar Council Registration", "બાર કાઉન્સિલ નોંધણી"),
            SpecialField("practiceArea", "Practice Area", "કાયદાની વિશેષતા"),
            SpecialField("experience", "Experience", "અનુભવ"),
            SpecialField("officeAddress", "Office Address", "ઓફિસનું સરનામું", true),
            SpecialField("services", "Legal Services", "કાનૂની સેવાઓ", true),
            SpecialField("contact", "Professional Contact", "સંપર્ક")
        )
        "political" -> listOf(
            SpecialField("organization", "Organization", "સંસ્થા"),
            SpecialField("designation", "Political Position", "રાજકીય હોદ્દો"),
            SpecialField("area", "Constituency / Area", "મતવિસ્તાર"),
            SpecialField("servingSince", "Position Since", "હોદ્દાનું વર્ષ"),
            SpecialField("responsibilities", "Responsibilities", "જવાબદારીઓ", true)
        )
        else -> listOf(
            SpecialField("profileTitle", "Profile Title", "શીર્ષક"),
            SpecialField("category", "Category", "પ્રકાર"),
            SpecialField("description", "Description", "વિગતો", true),
            SpecialField("services", "Skills / Services", "કુશળતા / સેવાઓ", true),
            SpecialField("contact", "Contact", "સંપર્ક")
        )
    }
