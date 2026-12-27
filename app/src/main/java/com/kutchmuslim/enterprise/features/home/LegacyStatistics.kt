package com.kutchmuslim.enterprise.features.home

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Compatibility calculation for the supplied Flutter CommunityService.
 * Only used on a complete, bounded result; never presents a truncated count as a total.
 */
internal fun legacyStatistics(rows: List<Map<String, Any?>>): CommunityNumbers {
    var poor=0L; var unemployed=0L; var uneducated=0L
    var single=0L; var disabled=0L; var islamic=0L
    rows.forEach { row ->
        fun value(key:String)=row[key]?.toString().orEmpty().trim().lowercase(Locale.ROOT)
        val dob=runCatching {
            SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).apply { isLenient=false }.parse(value("dob"))
        }.getOrNull()
        val age=dob?.let {
            val born=Calendar.getInstance().apply { time=it }
            val now=Calendar.getInstance()
            now.get(Calendar.YEAR)-born.get(Calendar.YEAR)-
                if(now.get(Calendar.MONTH)<born.get(Calendar.MONTH)||
                    (now.get(Calendar.MONTH)==born.get(Calendar.MONTH)&&now.get(Calendar.DAY_OF_MONTH)<born.get(Calendar.DAY_OF_MONTH))) 1 else 0
        }
        val income=value("monthlyIncome").replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
        if(value("gender")=="male" && age!=null && age>=18) {
            if(income>0 && income<=15000) poor++
            if(value("occupation")=="unemployed") unemployed++
        }
        if(value("education")=="uneducated" || value("education").contains("primary")) uneducated++
        if(value("gender")=="female" && age!=null && age>18 && value("maritalStatus") in setOf("single","widowed","divorced")) single++
        if(value("hasDisability")=="yes") disabled++
        // Missing qualification must not be counted as Islamic education.
        if(value("islamicQualification") !in setOf("", "none", "no")) islamic++
    }
    return CommunityNumbers(rows.size.toLong(),poor,unemployed,uneducated,single,disabled,islamic)
}
