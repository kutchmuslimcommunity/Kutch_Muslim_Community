package com.kutchmuslim.enterprise.features.profile

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp

@Composable
internal fun MemberProfileQuickPreferencesUi(
    gu: Boolean,
    editing: Boolean,
    quickSaving: Boolean,
    canShowMarriage: Boolean,
    canShowJobs: Boolean,
    canShowBlood: Boolean,
    bloodDonationIntervalDays: Int,
    showUnknownBloodGroup: Boolean,
    showOverSixtyWarning: Boolean,
    onQuickSet: (String, String) -> Unit,
    onOpenProfile: (String) -> Unit,
    savedValue: (String) -> String,
    displayValue: (String) -> String,
    pending: (String) -> Boolean,
    canSave: Boolean,
    canChooseProfession: Boolean
) {
    fun label(en: String, guText: String) = if (gu) guText else en

    QuickPreferencesSection(label("Quick Preferences", "ઝડપી પસંદગીઓ")) {
        if (editing) Text(label("Save or cancel your current edit before changing quick preferences.",
            "ઝડપી પસંદગી બદલતાં પહેલાં હાલનું સંપાદન સાચવો અથવા રદ કરો."), color = Muted, fontSize = 12.sp)
        if (canShowMarriage || savedValue("interestedInMarriage") == "Yes") {
            CompactQuickPreference(
                title = label("Interested in Marriage", "લગ્નમાં રસ છે"),
                description = label("Yes lists your eligible details and mobile number. Informed photo uploads and Matrimonial Profile saves share photos. No hides your listing.", "હા કરતાં તમારી પાત્ર વિગતો અને મોબાઇલ નંબર દેખાશે. જાણકારી સાથે ફોટો અપલોડ અથવા લગ્ન પ્રોફાઇલ સાચવતાં ફોટા દેખાશે. ના કરતાં યાદી છુપાશે."),
                value = displayValue("interestedInMarriage"), gu = gu,
                enabled = canSave, loading = pending("interestedInMarriage"),
                onChange = { onQuickSet("interestedInMarriage", it) }, yesAllowed = canShowMarriage
            )
            if (savedValue("interestedInMarriage") == "Yes") RapidProfileOpenButton("matrimonial", gu, !quickSaving, onOpenProfile)
        }

        if (canShowJobs || savedValue("lookingForJob") == "Yes") {
            CompactQuickPreference(
                title = label("Looking for Job", "નોકરીની શોધમાં"),
                description = label(
                    "Yes lists your candidate details and mobile number in Jobs. No removes the listing.",
                    "હા કરતાં તમારી ઉમેદવાર વિગતો અને મોબાઇલ નંબર નોકરી વિભાગમાં દેખાશે. ના કરતાં યાદીમાંથી દૂર થશે."
                ),
                value = displayValue("lookingForJob"), gu = gu,
                enabled = canSave, loading = pending("lookingForJob"),
                onChange = { onQuickSet("lookingForJob", it) }, yesAllowed = canShowJobs
            )
            if (canShowJobs) RapidProfileOpenButton("career", gu, !quickSaving, onOpenProfile)
        }

        if (canShowBlood || savedValue("contactForBloodDonation") == "Yes") {
            CompactQuickPreference(
                title = label("Contact for Blood Donation", "રક્તદાન માટે સંપર્ક કરો"),
                description = label("Yes shares your basic details, mobile and current profile photo with verified members in Emergency. No hides the listing. Whole blood · $bloodDonationIntervalDays-day minimum interval.",
                    "હા કરતાં પાત્ર સભ્યોને કટોકટી વિભાગમાં તમારી મૂળભૂત વિગતો, મોબાઇલ અને હાલનો પ્રોફાઇલ ફોટો દેખાશે. ના કરતાં યાદી છુપાશે. સંપૂર્ણ રક્તદાન · ઓછામાં ઓછા $bloodDonationIntervalDays દિવસનું અંતર."),
                value = displayValue("contactForBloodDonation"), gu = gu,
                enabled = canSave, loading = pending("contactForBloodDonation"),
                onChange = { onQuickSet("contactForBloodDonation", it) }, yesAllowed = canShowBlood, allowReselectYes = true
            )
            if (savedValue("contactForBloodDonation") == "Yes") RapidProfileOpenButton("blood", gu, !quickSaving, onOpenProfile)
        } else if (showUnknownBloodGroup) {
            Text(label("Select a known blood group to enable the blood-donation preference.",
                "રક્તદાનનો વિકલ્પ મેળવવા બ્લડ ગ્રુપ પસંદ કરો."),
                color = Muted, fontSize = 12.sp)
        }

        RapidSpecializedChoicesUi(gu, canSave, quickSaving, canChooseProfession,
            savedValue, displayValue, pending, onQuickSet, onOpenProfile)

        if (showOverSixtyWarning) {
            Text(label("First-time donors over 60 require additional eligibility review.",
                "60 વર્ષથી ઉપર પ્રથમ વખત રક્તદાન માટે વધારાની ચકાસણી જરૂરી છે."),
                color = Muted, fontSize = 11.sp)
        }
    }
}
