package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.authentication.RegistrationFailureReason

/** User-facing messages, independent of Firebase exceptions and the screen widget. */
internal fun registrationFailureMessage(reason: RegistrationFailureReason, language: String): String {
    val gu = language == "gu"
    return when (reason) {
        RegistrationFailureReason.INTAKE_DISABLED -> if (gu)
            "આ Firebase પ્રોજેક્ટમાં નોંધણી સેવા બંધ છે. સર્વર સેટિંગ્સ ચકાસો."
        else "Registration is disabled for this Firebase project. Check the Firebase function configuration."
        RegistrationFailureReason.ALREADY_REGISTERED -> if (gu)
            "આ સભ્ય ID પહેલેથી નોંધાયેલ છે. વિગતો સુધારવા સહાયનો સંપર્ક કરો."
        else "This Member ID is already registered. Contact support to correct the record."
        RegistrationFailureReason.DECEASED_DEPENDENT -> if (gu)
            "અવસાન પામેલા પરિવારના સભ્યોને આશ્રિત તરીકે ઉમેરી શકાતા નથી."
        else "Deceased family members cannot be added as dependents."
        RegistrationFailureReason.INVALID_DETAILS -> if (gu)
            "સર્વરે નોંધણીની વિગતો સ્વીકારી નથી. ફરજિયાત માહિતી અને પરિવારના સંબંધો તપાસો. વિગત માટે KMCRegistration લોગ જુઓ."
        else "The server rejected the registration details. Check required fields and family relationships. Check the KMCRegistration log for the error code."
        RegistrationFailureReason.PHOTO_STORAGE -> if (gu)
            "ખાનગી ફોટો સંગ્રહ ઉપલબ્ધ નથી. નોંધણી સાચવાઈ નથી. ફોટો સર્વિસ તપાસો અને ફરી પ્રયાસ કરો."
        else "Private photo storage is unavailable. Registration was not saved. Check the photo service and retry."
        RegistrationFailureReason.APP_CHECK_OR_PERMISSION -> if (gu)
            "સર્વરે વિનંતીની ચકાસણી નકારી. Firebase App Check અને ઍક્સેસ સેટિંગ્સ તપાસો."
        else "The server rejected verification or permission. Check Firebase App Check and access settings."
        RegistrationFailureReason.SERVICE_NOT_DEPLOYED -> if (gu)
            "આ Firebase પ્રોજેક્ટમાં નોંધણી સેવા ઉપલબ્ધ નથી. asia-south1 માં V3 સર્વર ફંક્શન ડિપ્લોય કરવું જરૂરી છે."
        else "Registration server is not deployed for this Firebase project (asia-south1). Deploy the V3 endpoint with field-wise V4 storage before testing; Android changes alone cannot fix this."
        RegistrationFailureReason.RATE_LIMIT -> if (gu)
            "નોંધણીની વિનંતીઓની મર્યાદા પૂરી થઈ. પછીથી ફરી પ્રયાસ કરો."
        else "Registration rate limit reached. Try again later."
        RegistrationFailureReason.NETWORK -> if (gu)
            "ઇન્ટરનેટ કનેક્શન ઉપલબ્ધ નથી. કનેક્શન તપાસીને ફરી પ્રયાસ કરો."
        else "No network connection. Check your internet and try again."
        RegistrationFailureReason.SERVER_UNAVAILABLE -> if (gu)
            "નોંધણી સર્વર હાલમાં જવાબ આપતું નથી. થોડા સમય પછી ફરી પ્રયાસ કરો."
        else "The registration server is not responding. Try again later."
        RegistrationFailureReason.STORAGE_NOT_CONFIRMED -> if (gu)
            "સર્વરે દરેક ફીલ્ડ અલગ સાચવાયાનું પુષ્ટિ આપી નથી. નવી V3 Firebase સેવા ડિપ્લોય કરો અને નોંધણીની સ્થિતિ ચકાસો."
        else "The server has not confirmed separate storage of every field. Deploy the updated V3 Firebase backend and check the saved registration before retrying."
        RegistrationFailureReason.UNKNOWN -> if (gu)
            "નોંધણી પૂર્ણ થઈ નથી. વધુ વિગતો માટે KMCRegistration લોગ તપાસો."
        else "Registration could not be completed. Check the KMCRegistration log for the failure category."
    }
}
