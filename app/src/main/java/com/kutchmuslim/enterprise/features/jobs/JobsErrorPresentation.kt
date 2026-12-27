package com.kutchmuslim.enterprise.features.jobs

import java.util.Locale

/** Present only reviewed error states; SDK/backend messages never become user-visible text. */
internal fun jobsErrorMessage(error: String, gu: Boolean): String {
    fun text(en: String, translated: String) = if (gu) translated else en
    return when (error.trim().removeSuffix(".").uppercase(Locale.ROOT).replace('-', '_')) {
        "SAVED_DIRECTORY_EXPIRED", "CACHE_EXPIRED" -> text(
            "Saved content has expired. Connect to the internet and refresh.",
            "સાચવેલી માહિતીની મુદત પૂરી થઈ છે. ઇન્ટરનેટ સાથે જોડાઈને રીફ્રેશ કરો.")
        "SAVED_DIRECTORY_MISSING", "NO_SAVED_DIRECTORY", "CACHE_MISS",
        "NO SAVED DIRECTORY. CONNECT ONCE TO LOAD THIS PAGE",
        "CONNECT TO THE INTERNET ONCE TO LOAD THIS DIRECTORY",
        "CONNECT ONCE TO LOAD THIS DIRECTORY" -> text(
            "No saved content is available. Connect to the internet and refresh.",
            "સાચવેલી માહિતી ઉપલબ્ધ નથી. ઇન્ટરનેટ સાથે જોડાઈને રીફ્રેશ કરો.")
        "UNAUTHENTICATED", "SIGNED_OUT", "PLEASE SIGN IN", "SIGN IN REQUIRED",
        "SIGN IN TO VIEW CANDIDATES", "SIGN IN TO VIEW THE DIRECTORY",
        "PLEASE SIGN IN TO VIEW THIS DIRECTORY" -> text(
            "Sign in again to view jobs and candidates.",
            "નોકરીઓ અને ઉમેદવારો જોવા ફરી સાઇન ઇન કરો.")
        "PERMISSION_DENIED", "DIRECTORY ACCESS IS NO LONGER PERMITTED",
        "VERIFIED MEMBER ACCESS IS REQUIRED", "AN ACTIVE VERIFIED MEMBER ACCOUNT IS REQUIRED" -> text(
            "Your account cannot access this directory. Check your member account status before trying again.",
            "તમારા ખાતાને આ સૂચિ જોવાની પરવાનગી નથી. ફરી પ્રયાસ કરતાં પહેલાં તમારા સભ્ય ખાતાની સ્થિતિ તપાસો.")
        "INVALID_RESPONSE", "INVALID DIRECTORY RESPONSE", "UNEXPECTED DIRECTORY RESPONSE" -> text(
            "The directory returned an invalid response. Refresh and try again.",
            "સૂચિમાંથી અમાન્ય જવાબ મળ્યો છે. રીફ્રેશ કરીને ફરી પ્રયાસ કરો.")
        "INVALID_CURSOR", "CURSOR_EXPIRED" -> text(
            "This page cannot be continued. Refresh to reload from the first page.",
            "આ પાનાથી આગળ જઈ શકાતું નથી. પ્રથમ પાનાથી ફરી લોડ કરવા રીફ્રેશ કરો.")
        "INVALID_ARGUMENT", "INVALID DIRECTORY REQUEST" -> text(
            "The directory request is invalid. Reset the filters and refresh.",
            "સૂચિની વિનંતી અમાન્ય છે. ફિલ્ટર રીસેટ કરીને રીફ્રેશ કરો.")
        "NOT_FOUND" -> text(
            "The Jobs service could not be found. Check for an app update and try again.",
            "નોકરી વિભાગની સેવા મળી નથી. એપનું અપડેટ તપાસીને ફરી પ્રયાસ કરો.")
        "FAILED_PRECONDITION", "DIRECTORY IS NOT ENABLED", "CENSUS DIRECTORY IS NOT ENABLED" -> text(
            "This directory is not available yet. Try again later.",
            "આ સૂચિ હજી ઉપલબ્ધ નથી. થોડા સમય પછી ફરી પ્રયાસ કરો.")
        "UNAVAILABLE", "NETWORK_ERROR", "OFFLINE", "DIRECTORY UNAVAILABLE", "JOBS_DIRECTORY_UNAVAILABLE" -> text(
            "Could not reach the Jobs service. Check your connection and retry.",
            "નોકરી વિભાગની સેવા સાથે જોડાઈ શકાયું નથી. ઇન્ટરનેટ જોડાણ તપાસીને ફરી પ્રયાસ કરો.")
        "DEADLINE_EXCEEDED", "TIMEOUT", "TIMED_OUT" -> text(
            "The request took too long. Check your connection and retry.",
            "વિનંતીમાં વધુ સમય લાગ્યો છે. ઇન્ટરનેટ જોડાણ તપાસીને ફરી પ્રયાસ કરો.")
        "RESOURCE_EXHAUSTED", "TOO MANY DIRECTORY REQUESTS. TRY LATER" -> text(
            "Too many requests. Wait a moment and retry.",
            "વધુ પડતી વિનંતીઓ થઈ છે. થોડી વાર રાહ જોઈને ફરી પ્રયાસ કરો.")
        "CANCELLED", "CANCELED" -> text(
            "The request was interrupted. Retry when you are ready.",
            "વિનંતી વચ્ચે અટકી ગઈ છે. તૈયાર હો ત્યારે ફરી પ્રયાસ કરો.")
        else -> text(
            "Could not load this directory. Retry, or reconnect and refresh.",
            "આ સૂચિ લોડ થઈ શકી નથી. ફરી પ્રયાસ કરો અથવા ઇન્ટરનેટ સાથે ફરી જોડાઈને રીફ્રેશ કરો.")
    }
}
