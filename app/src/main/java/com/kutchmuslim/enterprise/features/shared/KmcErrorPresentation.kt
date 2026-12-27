package com.kutchmuslim.enterprise.features.shared

/** Safe SDK diagnostic. Only symbolic codes and stages are shown, never user data. */
internal data class KmcErrorNotice(
    val code: String,
    val english: String,
    val gujarati: String,
    val stage: String = ""
) {
    fun text(language: String): String {
        val message = if (language == "gu") gujarati else english
        val suffix = if (code == "UNKNOWN") " [CODE_UNAVAILABLE]"
                     else if (stage.isBlank()) " [$code]" else " [$stage/$code]"
        return message + suffix
    }
}

/** Every known failure branch must be translated in both languages. */
internal fun kmcErrorNotice(context: String, code: String, stage: String = ""): KmcErrorNotice {
    val safeCode = code.uppercase().takeIf { it.matches(Regex("[A-Z0-9_]{1,60}")) } ?: "UNKNOWN"
    val normalized = safeCode.removePrefix("FUNCTION_")
    val (english, gujarati) = when (normalized) {
        "ERROR_TOO_MANY_REQUESTS", "TOO_MANY_REQUESTS" ->
            "Firebase has temporarily blocked SMS or sign-in requests from this device due to unusual activity. Please try later; repeated requests may extend the block." to
            "અસામાન્ય પ્રવૃત્તિને કારણે Firebase એ આ ઉપકરણ પરથી SMS અથવા લૉગિન વિનંતીઓ થોડા સમય માટે રોકી છે. પછીથી પ્રયાસ કરો; વારંવાર વિનંતી ન કરો."
        "ERROR_QUOTA_EXCEEDED", "RESOURCE_EXHAUSTED" ->
            "The Firebase request quota has been reached. Please try later; check SMS usage if sending OTP." to
            "Firebase વિનંતીની મર્યાદા પૂરી થઈ છે. પછીથી પ્રયત્ન કરો; OTP માટે SMS વપરાશ તપાસો."
        "ERROR_NETWORK_REQUEST_FAILED", "NETWORK_ERROR", "UNAVAILABLE", "DEADLINE_EXCEEDED" ->
            "Network or Firebase service unavailable. Check your connection and try again." to
            "નેટવર્ક અથવા Firebase સેવા ઉપલબ્ધ નથી. ઇન્ટરનેટ તપાસીને ફરી પ્રયત્ન કરો."
        "ERROR_MISSING_CLIENT_IDENTIFIER", "ERROR_APP_NOT_AUTHORIZED", "ERROR_INVALID_APP_CREDENTIAL", "ERROR_CAPTCHA_CHECK_FAILED" ->
            "Firebase could not verify this Android app. Check Play Integrity/reCAPTCHA and the registered SHA certificates." to
            "Firebase આ Android એપની ચકાસણી કરી શક્યું નથી. Play Integrity/reCAPTCHA અને નોંધાયેલા SHA પ્રમાણપત્રો તપાસો."
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "This sign-in method is disabled in Firebase Authentication." to
            "Firebase Authentication માં આ લૉગિન પદ્ધતિ બંધ છે."
        "ERROR_INVALID_PHONE_NUMBER", "ERROR_MISSING_PHONE_NUMBER" ->
            "The mobile number is invalid. Enter the registered ten-digit mobile number." to
            "મોબાઇલ નંબર અમાન્ય છે. નોંધાયેલો દસ અંકનો મોબાઇલ નંબર લખો."
        "ERROR_INVALID_VERIFICATION_CODE", "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_CREDENTIALS" ->
            "Verification code or credentials were rejected. Check the code and try again." to
            "ચકાસણી કોડ અથવા લૉગિન વિગતો નકારવામાં આવી છે. કોડ તપાસીને ફરી પ્રયત્ન કરો."
        "ERROR_SESSION_EXPIRED", "ERROR_CODE_EXPIRED", "UNAUTHENTICATED" ->
            "The verification session has expired. Request a new OTP and try again." to
            "ચકાસણી સત્રનો સમય પૂરો થયો છે. નવો OTP મેળવી ફરી પ્રયાસ કરો."
        "ERROR_CREDENTIAL_ALREADY_IN_USE", "ERROR_EMAIL_ALREADY_IN_USE", "ALREADY_EXISTS" ->
            "These credentials are linked to another account. Do not create another member; contact support." to
            "આ ઓળખ વિગતો બીજા ખાતા સાથે જોડાયેલી છે. નવી સભ્ય નોંધણી ન કરો; સહાય મેળવો."
        "ERROR_USER_DISABLED", "USER_DISABLED" ->
            "This account is disabled. Contact support." to
            "આ ખાતું બંધ કરાયેલું છે. સહાય મેળવો."
        "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
            "Member ID or password is incorrect, or the account needs first-time activation." to
            "સભ્ય ID અથવા પાસવર્ડ ખોટો છે, અથવા ખાતું પ્રથમ વખત સક્રિય કરવું જરૂરી છે."
        "NOT_FOUND", "UNIMPLEMENTED" -> if (context == "FAMILY_LOOKUP")
            "The member reference or family lookup endpoint was not found. Check the Member ID and deployed function." to
            "સભ્યની પરિવાર નોંધ અથવા શોધ સેવા મળી નથી. સભ્ય ID અને ડિપ્લોય કરેલી સેવા તપાસો."
        else
            "The required Firebase function was not found in asia-south1. Check the deployed backend." to
            "asia-south1 માં જરૂરી Firebase ફંક્શન મળ્યું નથી. ડિપ્લોય કરેલી સર્વર સેવા તપાસો."
        "PERMISSION_DENIED" ->
            "Firebase denied this request. Check verified phone ownership, App Check and access permissions." to
            "Firebase એ વિનંતી નકારી છે. ચકાસાયેલ મોબાઇલની માલિકી, App Check અને પરવાનગીઓ તપાસો."
        "FAILED_PRECONDITION" -> when (context) {
            "FAMILY_LOOKUP" -> "Family lookup is disabled, or the selected relationship or member record is incompatible." to
                "પરિવાર શોધ સેવા બંધ છે, અથવા પસંદ કરેલો સંબંધ કે સભ્યનો રેકોર્ડ મેળ ખાતો નથી."
            "ACTIVATION" -> "Account activation is pending or conflicts with an existing identity. Check the account status before retrying." to
                "ખાતાની સક્રિયતા બાકી છે અથવા હાલની ઓળખ સાથે વિસંગતતા છે. ફરી પ્રયાસ પહેલાં ખાતાની સ્થિતિ તપાસો."
            else -> "A required account or registration condition was not satisfied. Check its current server status before retrying." to
                "જરૂરી ખાતાની અથવા નોંધણીની શરત પૂરી થઈ નથી. ફરી પ્રયાસ પહેલાં સર્વરની હાલની સ્થિતિ તપાસો."
        }
        "INVALID_ARGUMENT", "OUT_OF_RANGE" ->
            "The server rejected one or more submitted fields. Review the entered details." to
            "સર્વરે દાખલ કરેલી એક અથવા વધુ વિગતો નકારી છે. માહિતી ફરી તપાસો."
        "ERROR_INVALID_APP_ID" ->
            "Firebase Android application configuration does not match the registered app." to
            "Firebase Android એપની ગોઠવણ નોંધાયેલી એપ સાથે મેળ ખાતી નથી."
        "INPUT_INVALID_MEMBER_MOBILE" ->
            "Enter a valid eight-digit Member ID and registered ten-digit mobile number." to
            "માન્ય આઠ અંકનો સભ્ય ID અને નોંધાયેલો દસ અંકનો મોબાઇલ નંબર દાખલ કરો."
        "INPUT_INVALID_OTP" ->
            "Enter the six-digit verification code." to
            "છ અંકનો OTP દાખલ કરો."
        "ACTIVITY_UNAVAILABLE" ->
            "The Android activity is unavailable for SMS verification. Reopen the app." to
            "SMS ચકાસણી માટે Android સ્ક્રીન ઉપલબ્ધ નથી. એપ ફરી ખોલો."
        "SIGNED_IN_SESSION" ->
            "Sign out of the existing member account before starting first-time activation." to
            "પ્રથમ વખત ખાતું સક્રિય કરતાં પહેલાં હાલના સભ્યના ખાતામાંથી લૉગઆઉટ કરો."
        "USE_EXISTING_MEMBER_PASSWORD" ->
            "This Member ID is already activated. Sign in using your existing Member ID and password. Your password has not been changed." to
            "આ સભ્ય ID પહેલેથી સક્રિય છે. તમારા હાલના સભ્ય ID અને પાસવર્ડથી લૉગિન કરો. તમારો પાસવર્ડ બદલાયો નથી."
        "PHONE_MISMATCH" ->
            "The OTP-verified phone does not match the registered mobile number." to
            "OTP દ્વારા ચકાસાયેલ મોબાઇલ નોંધાયેલા નંબર સાથે મેળ ખાતો નથી."
        "STATE_NOT_CONFIRMED" ->
            "Activation may have changed on the server but could not be confirmed. Check account status; do not register again." to
            "સર્વર પર ખાતાની સ્થિતિ બદલાઈ હોઈ શકે છે પણ પુષ્ટિ થઈ નથી. સ્થિતિ તપાસો; ફરી નોંધણી ન કરો."
        "UNKNOWN" ->
            "Firebase did not supply a diagnostic error code for this operation. Check sanitized device logs." to
            "આ પ્રક્રિયા માટે Firebase એ ચોક્કસ ભૂલ કોડ આપ્યો નથી. ખાનગી માહિતી વગરના ઉપકરણ લોગ તપાસો."
        else ->
            "Operation failed. Review the Firebase diagnostic code shown below." to
            "પ્રક્રિયા નિષ્ફળ ગઈ. નીચે દર્શાવેલો Firebase ભૂલ કોડ તપાસો."
    }
    return KmcErrorNotice(safeCode, english, gujarati, stage)
}
