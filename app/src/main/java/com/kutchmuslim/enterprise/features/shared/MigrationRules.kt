package com.kutchmuslim.enterprise.features.shared

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal object MigrationRules {
    fun memberId(value:String)=value.length==8&&value.all(Char::isDigit)
    fun validPhone(value:String)=value.filter(Char::isDigit).length==10
    fun nonBlank(value:String,max:Int=500)=value.trim().isNotBlank()&&value.trim().length<=max
    fun canOpenDial(value:String)=value.count(Char::isDigit)>=10
    fun pageSize(size:Int)=size.coerceIn(1,25)
    fun validEmail(value:String)=value.isBlank()||(value.contains('@')&&value.length<=120)
    fun isSameMember(a:String,b:String)=a.isNotBlank()&&a==b

    private fun date(value:String):Long? {
        if(!Regex("""\d{2}/\d{2}/\d{4}""").matches(value))return null
        val fmt=SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).apply {isLenient=false}
        val year=value.takeLast(4).toIntOrNull() ?: return null
        if(year<1900)return null
        return try {fmt.parse(value)?.time} catch(_:Exception){null}
    }
    fun validDate(value:String):Boolean=date(value)?.let{it<=System.currentTimeMillis()}?:false
    fun validEventDate(value:String):Boolean {
        val milliseconds=date(value)?:return false
        val today=Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0)
            set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
        }
        return milliseconds>=today.timeInMillis
    }
}
