package com.kutchmuslim.enterprise.features.safety

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Presentational consent and confirmation dialogs. No permissions, GPS or Firebase access. */
@Composable
internal fun SafetyLocationSharingConsentUi(
    gu: Boolean, minutes: Int, precision: String, speedLimit: Int?,
    onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bilingual(gu, "Start location sharing?", "સ્થાન શેરિંગ શરૂ કરવું?")) },
        text = { Text(bilingual(gu,
            "KMC will collect your device location while a visible location-sharing service is running, including when the app is not on screen. Your current position and the route recorded during THIS active sharing session are visible to currently approved trackers. You alone can access older private sessions. Sharing stops after $minutes minutes or when you press Stop; the service may stop earlier if Android closes it. Precision: $precision. Speed-warning threshold: ${speedLimit?.toString() ?: "off"} km/h, advisory only. Visit and speed events are saved to your owner-only history for up to 30 days; older points disappear under Firebase TTL. This is not emergency dispatch.",
            "દૃશ્યમાન સ્થાન શેરિંગ સેવા ચાલતી હોય ત્યારે, એપ સ્ક્રીન પર ન હોય ત્યારે પણ KMC તમારા ફોનનું સ્થાન લેશે. આ ચાલુ શેરિંગ સત્રનું સ્થાન અને માર્ગ ફક્ત તમે મંજૂરી આપેલા સભ્યો જોઈ શકે છે. અગાઉના ખાનગી સત્રો ફક્ત તમે જોઈ શકો છો. $minutes મિનિટ પછી અથવા તમે બંધ કરો ત્યારે શેરિંગ અટકશે; Android અગાઉ પણ સેવા બંધ કરી શકે છે. ચોકસાઈ: $precision. સ્થાન કે સ્થળની નોંધ કટોકટી સેવા નથી.")) },
        confirmButton = { TextButton(onClick = onConfirm) {
            Text(bilingual(gu, "Allow & start", "મંજૂરી આપી શરૂ કરો"))
        } },
        dismissButton = { TextButton(onClick = onDismiss) {
            Text(bilingual(gu, "Cancel", "રદ કરો"))
        } }
    )
}

@Composable
internal fun SafetyDeleteHistoryUi(gu: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bilingual(gu, "Delete private location history?", "ખાનગી સ્થાન નોંધો કાઢવી?")) },
        text = { Text(bilingual(gu,
            "Recorded points will be permanently deleted in batches. This does not stop an active sharing session.",
            "સ્થાન નોંધો કાયમ માટે તબક્કાવાર કાઢી નાખવામાં આવશે. ચાલુ શેરિંગ આપમેળે બંધ નહીં થાય.")) },
        confirmButton = { TextButton(onClick = onConfirm) {
            Text(bilingual(gu, "Delete history", "નોંધો કાઢો"))
        } },
        dismissButton = { TextButton(onClick = onDismiss) {
            Text(bilingual(gu, "Cancel", "રદ કરો"))
        } }
    )
}

@Composable
internal fun SafetySignalConfirmationUi(
    gu: Boolean, kind: String, busy: Boolean,
    onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (kind == "SOS")
            bilingual(gu,"Confirm emergency SOS?","એસઓએસ કટોકટીની પુષ્ટિ કરો?")
            else bilingual(gu, "Confirm private status?", "ખાનગી સ્થિતિની પુષ્ટિ કરો?")) },
        text = { Text(if (kind == "SOS") bilingual(gu,
            "SOS will record an emergency alert for approved trackers, attach a fresh available GPS position, and attempt high-priority push for opted-in watchers. Acknowledgement is available. This does not contact emergency services or guarantee delivery. Call 112 if in immediate danger.",
            "SOS મંજૂર ટ્રેકર્સને કટોકટી સૂચના આપશે, નવું GPS સ્થાન ઉપલબ્ધ હોય તો જોડશે અને સંમતિ આપેલ સભ્યોને પુશ મોકલવાનો પ્રયાસ કરશે. પહોંચવાની ખાતરી નથી અને કટોકટી સેવાઓનો સંપર્ક નહીં થાય. તાત્કાલિક જોખમ હોય તો 112 પર કૉલ કરો.") else bilingual(gu,
            "This records a private status in staging. HELP may send a generic push to approved watchers who opted in; delivery is not confirmed. It does not contact emergency services or send SMS. For immediate danger, call 112.",
            "આ સ્થિતિ ખાનગી સ્ટેજિંગમાં નોંધાશે. મદદની સ્થિતિમાં સામાન્ય સૂચના મોકલવાનો પ્રયાસ થશે; પહોંચવાની ખાતરી નથી. કટોકટી સેવાઓ અથવા SMS મોકલાતાં નથી. જોખમમાં 112 પર કૉલ કરો.")) },
        confirmButton = { TextButton(enabled = !busy, onClick = onConfirm) {
            Text(bilingual(gu, "Record status", "સ્થિતિ નોંધો"))
        } },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) {
            Text(bilingual(gu, "Cancel", "રદ કરો"))
        } }
    )
}
