package com.kutchmuslim.enterprise.features.profile
fun main() {
    var count=0
    fun verify(name:String, ok:Boolean) { check(ok){name}; count++; println("PASS $name") }
    val adult=mapOf<String,Any?>("dob" to "01/01/2000","gender" to "Female","maritalStatus" to "Divorced","lookingForJob" to "Yes")
    for (type in listOf("career","matrimonial","doctor","lawyer","political","samajik","other")) {
        val fields=specializedSpecs(type)
        verify("$type unique schema", fields.isNotEmpty() && fields.distinctBy { it.key }.size==fields.size)
    }
    verify("date valid",parseDate("29/02/2024")!=null)
    verify("date invalid",parseDate("29/02/2023")==null)
    verify("date future",parseDate("01/01/2999")==null)
    verify("date input mask",dateFromDigits("01022000")=="01/02/2000")
    verify("adult",(currentAge("01/01/2000")?:0)>=18)
    verify("marriage eligibility",marriageApplicable(25,"Female","Divorced"))
    verify("donation eligibility",donorApplicable(25,"Female","O+"))
    verify("unknown blood group",!donorApplicable(25,"Female","Unknown"))
    verify("legacy dependent leading zero",getDependents(mapOf("dependentsPendingMemberIds" to listOf("01234567"))).single().memberId=="01234567")
    verify("invalid partner ages",validateSpecialized("matrimonial",adult,emptyMap(),mapOf("matrimonial.partnerAgeMin" to "35","matrimonial.partnerAgeMax" to "25"))!=null)
    verify("hidden election year",!isSpecialVisible("political","electionYear",mapOf("participationType" to "Volunteer"),adult))
    verify("hidden custom category cleared",sanitizedSpecialValues("other",adult,emptyMap(),mapOf("other.category" to "Education","other.categoryOther" to "Old"))["categoryOther"]=="")
    verify("career private draft allowed",validateStructuredSpecial("career",adult,mapOf("isFresher" to "No"),emptyMap(),emptyMap())==null)
    verify("career opt in",validateStructuredSpecial("career",adult+ ("lookingForJob" to "No"),emptyMap(),emptyMap(),emptyMap())!=null)
    val badJobs=mapOf("career.employmentRecords" to listOf(mapOf("startDate" to "01/01/2021","endDate" to "01/01/2020","currentlyWorkingHere" to "No")))
    verify("reversed career dates",validateStructuredSpecial("career",adult,emptyMap(),emptyMap(),badJobs)!=null)
    val jobs=listOf(mapOf("startDate" to "01/01/2021","endDate" to "01/12/2022","currentlyWorkingHere" to "No"),mapOf("startDate" to "01/01/2022","endDate" to "01/12/2023","currentlyWorkingHere" to "No"))
    verify("employment overlap",totalExperienceMonths(jobs)==36)
    val kids=mapOf("matrimonial.childrenDetails" to listOf(mapOf("age" to "8","gender" to "Female")))
    verify("valid children",validateStructuredSpecial("matrimonial",adult,mapOf("hasChildren" to "Yes"),emptyMap(),kids)==null)
    verify("missing children",validateStructuredSpecial("matrimonial",adult,mapOf("hasChildren" to "Yes"),emptyMap(),emptyMap())!=null)
    verify("member uid mismatch",!MemberProfileIdentity.matches("01234567","9876543210","a","b","01234567@kutchmuslim.com","+919876543210"))
    verify("member email matches",MemberProfileIdentity.matches("01234567","9876543210","a","a","01234567@kutchmuslim.com",null))
    val main=adult+mapOf("name" to "Test","surname" to "Member","mobile" to "9876543210","memberId" to "01234567")
    verify("main valid",validateMainProfileDraft(main,emptyList())==null)
    verify("self dependent rejected",validateMainProfileDraft(main,listOf(Dependent("01234567","Test","Son")))!=null)
    println("TOTAL $count checks passed")
}
