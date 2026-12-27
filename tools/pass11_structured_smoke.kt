package com.kutchmuslim.enterprise.features.profile

/** Standalone fakes for the Android-only member/date functions. NOT app source. */
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
internal fun Map<String,Any?>.str(key:String):String = this[key]?.toString().orEmpty()
internal fun parseDate(s:String):Calendar? { return try {
    val p=SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).apply { isLenient=false }
    val date = p.parse(s) ?: return null
    Calendar.getInstance().apply { time=date; if(get(Calendar.YEAR)<1900 || after(Calendar.getInstance())) return null }
} catch(e:Exception){null}
}
internal fun currentAge(s:String):Int?=parseDate(s)?.let { Calendar.getInstance().get(Calendar.YEAR)-it.get(Calendar.YEAR) }
internal fun matrimonialChildrenRelevant(member: Map<String,Any?>): Boolean =
    member.str("maritalStatus") in setOf("Divorced","Widowed")

fun main() {
    val member=mapOf<String,Any?>("dob" to "01/01/1990","lookingForJob" to "Yes","maritalStatus" to "Single")
    val blank = validateStructuredSpecial("career",member, emptyMap(),emptyMap(), emptyMap())
    check(blank==null) { "incomplete Career private draft rejected: $blank" }
    val partial=mapOf("career.employmentRecords" to listOf(mapOf("employer" to "A","role" to "", "startDate" to "01/05/2024","currentlyWorkingHere" to "No")))
    check(validateStructuredSpecial("career",member,mapOf("isFresher" to "No"),emptyMap(),partial)==null)
    val bad=mapOf("career.employmentRecords" to listOf(mapOf("startDate" to "01/12/2099")))
    check(validateStructuredSpecial("career",member,mapOf("isFresher" to "No"),emptyMap(),bad)!=null)
    val kids=mapOf("matrimonial.childrenDetails" to listOf(mapOf("gender" to "Female","age" to "5")))
    val adult=member+mapOf("maritalStatus" to "Divorced")
    check(validateStructuredSpecial("matrimonial",adult,mapOf("hasChildren" to "Yes"), emptyMap(),kids)==null)
    check(durationLabel(18,false)=="1 year 6 months")
    check(durationLabel(1,false)=="0 years 1 month")
    println("6 Kotlin specialized structured smoke assertions passed")
}
