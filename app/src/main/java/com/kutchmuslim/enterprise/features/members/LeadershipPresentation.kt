package com.kutchmuslim.enterprise.features.members

import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Display strings only. Stable scope IDs remain unchanged in Room and Firebase. */
internal val leadershipLevels = listOf(
    RegOption("district", "District Level", "જિલ્લા સ્તર"),
    RegOption("taluka", "Taluka Level", "તાલુકા સ્તર"),
    RegOption("city", "City/Village Level", "શહેર/ગામ સ્તર")
)

internal fun leadershipDiagnosticText(gu: Boolean, code: String, saving: Boolean = false): String {
    val (en, gj) = when (code) {
        "MEMBER_SIGN_IN_REQUIRED", "MEMBER_CALLABLE_UNAUTHENTICATED" ->
            "Your member session could not be verified. Reconnect and refresh; sign in again if required." to "તમારા સભ્ય સત્રની ચકાસણી થઈ શકી નથી. ઇન્ટરનેટ જોડીને ફરી પ્રયાસ કરો; જરૂર પડે તો ફરી લૉગિન કરો."
        "MEMBER_AUTH_TOKEN_UNAVAILABLE" ->
            "The sign-in token could not be obtained. Check the network and try again." to "લૉગિન ટોકન મેળવી શકાયું નથી. ઇન્ટરનેટ તપાસીને ફરી પ્રયાસ કરો."
        "MEMBER_APP_CHECK_UNAVAILABLE" ->
            "App verification could not be completed. Check the connection and use the registered KMC app." to "એપની ચકાસણી પૂર્ણ થઈ શકી નથી. ઇન્ટરનેટ તપાસો અને નોંધાયેલ KMC એપ વાપરો."
        "MEMBER_ACCESS_DENIED", "MEMBER_CALLABLE_PERMISSION_DENIED" ->
            "This account is not authorized for this directory. Contact support if access should be available." to "આ ખાતાને આ સભ્ય સૂચિની પરવાનગી નથી. પરવાનગી હોવી જોઈએ તો સહાય મેળવો."
        "MEMBER_DIRECTORY_NOT_ENABLED" ->
            "The Members service is not enabled on the server. Contact support." to "સર્વર પર સભ્યોની સેવા સક્રિય નથી. સહાય મેળવો."
        "MEMBER_SCOPE_UNAVAILABLE" ->
            "The selected organization or geographical area is unavailable. Check your registered Samaj and area." to "પસંદ કરેલો સમાજ અથવા વિસ્તાર ઉપલબ્ધ નથી. નોંધાયેલ સમાજ અને વિસ્તાર તપાસો."
        "MEMBER_INVALID_POSITIONS", "MEMBER_INVALID_REQUEST", "MEMBER_CALLABLE_INVALID_ARGUMENT" ->
            "The server rejected the selected position or area. Check the organization, level and post." to "સર્વરે પસંદ કરેલો હોદ્દો અથવા વિસ્તાર નકાર્યો છે. સમાજ, સ્તર અને હોદ્દો તપાસો."
        "MEMBER_POSITIONS_CHANGED", "MEMBER_CALLABLE_ABORTED" ->
            "Your positions changed on the server. Refresh before saving again." to "સર્વર પર તમારા હોદ્દા બદલાયા છે. ફરી સાચવતાં પહેલાં તાજી માહિતી મેળવો."
        "MEMBER_CALLABLE_UNAVAILABLE", "MEMBER_CALLABLE_DEADLINE_EXCEEDED", "MEMBER_NETWORK_UNAVAILABLE" ->
            "The network or Members service is unavailable. Reconnect and retry." to "ઇન્ટરનેટ અથવા સભ્યોની સેવા ઉપલબ્ધ નથી. ફરી જોડાઈને પ્રયાસ કરો."
        "MEMBER_CALLABLE_RESOURCE_EXHAUSTED" ->
            "The Members service has reached its request limit. Try again later." to "સભ્યોની સેવાની વિનંતી મર્યાદા પૂરી થઈ છે. થોડા સમય પછી પ્રયાસ કરો."
        "MEMBER_CALLABLE_NOT_FOUND", "MEMBER_CALLABLE_UNIMPLEMENTED" ->
            "The Members service was not found on the server. Contact support." to "સર્વર પર સભ્યોની સેવા મળી નથી. સહાય મેળવો."
        "MEMBER_CACHE_COMMIT_FAILED" ->
            "The downloaded records could not be read from local storage. Refresh to retry." to "ડાઉનલોડ થયેલી નોંધ સ્થાનિક સંગ્રહમાંથી વાંચી શકાઈ નથી. ફરી પ્રયાસ કરો."
        "MEMBER_INVALID_RESPONSE", "MEMBER_INVALID_ROW" ->
            "The Members service returned incompatible data. Contact support with this code." to "સભ્યોની સેવાએ અસંગત માહિતી મોકલી છે. આ કોડ સાથે સહાય મેળવો."
        "MEMBER_PHOTO_UNAVAILABLE" ->
            "The authorized profile photo is unavailable." to "અધિકૃત પ્રોફાઇલ ફોટો ઉપલબ્ધ નથી."
        "MEMBER_CACHE_MISS" ->
            "Connect once to download this group." to "આ જૂથ ડાઉનલોડ કરવા એકવાર ઇન્ટરનેટ જોડો."
        else -> if (saving) "The server did not confirm the save. Refresh your positions before retrying." to "સર્વરે માહિતી સાચવવાની પુષ્ટિ કરી નથી. ફરી પ્રયાસ પહેલાં તમારા હોદ્દા તાજા કરો."
            else "The Members operation could not be completed; the cause was not identified. Retry or contact support with this code." to "સભ્યોની પ્રક્રિયા પૂર્ણ થઈ નથી; ચોક્કસ કારણ મળ્યું નથી. ફરી પ્રયાસ કરો અથવા આ કોડ સાથે સહાય મેળવો."
    }
    return bilingual(gu, en, gj) + " [$code]"
}
