package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.registrationAsciiDigits
import com.kutchmuslim.enterprise.features.registration.capitaliseEnglishName

/** Same bilingual input pattern as the profile form; manual or fetched reference. */
@Composable
internal fun MemberProfileController.SpouseCorrectionUi(role: String, currentId: String) {
    val baseline = editBaseline
    val parent = role in setOf("Father", "Mother")
    val prefix = role.lowercase()
    val roleLabel = when (role) {
        "Father" -> label("Father", "પિતા")
        "Mother" -> label("Mother", "માતા")
        else -> label("Spouse", "જીવનસાથી")
    }
    val dependent = getDependents(profile).singleOrNull { it.memberId == currentId && currentId.isNotBlank() && it.relation == role }
    val motherSplit = role == "Mother" && profile.str("motherGivenName").isNotBlank()
    val nameKey = if (motherSplit) "motherGivenName" else "${prefix}Name"
    val rawName = BilingualText.fromDocument(profile, nameKey)
    val rawSurname = BilingualText.fromDocument(profile, "${prefix}Surname")
    val fatherSurname = BilingualText.fromDocument(profile, "fatherSurname")
    val ownerSurname = BilingualText.fromDocument(profile, "surname")
    val inherited = if (role == "Mother" && fatherSurname.originalText.isNotBlank()) fatherSurname else ownerSurname
    val surnameInitial = rawSurname.takeIf { it.originalText.isNotBlank() }
        ?: dependent?.surnameDraft?.takeIf { it.originalText.isNotBlank() }
        ?: if (role in setOf("Father", "Mother", "Wife")) inherited else BilingualText.fromInput(dependent?.surname.orEmpty())
    val nameInitial = if (role == "Mother" && !motherSplit && surnameInitial.originalText.isNotBlank() &&
        rawName.originalText.endsWith(" ${surnameInitial.originalText}", ignoreCase = true)) {
        val original = rawName.originalText.dropLast(surnameInitial.originalText.length + 1)
        val base = BilingualText.fromInput(original)
        val suffix = surnameInitial.counterpart
        if (suffix.isNotBlank() && rawName.counterpart.endsWith(" $suffix", ignoreCase = true))
            base.withManualCounterpart(rawName.counterpart.dropLast(suffix.length + 1)) else base
    } else rawName.takeIf { it.originalText.isNotBlank() } ?: dependent?.givenDraft ?: BilingualText.fromInput(dependent?.givenName.orEmpty())
    var entered by remember(role, currentId, baseline) { mutableStateOf(currentId) }
    var given by remember(role, currentId, baseline) { mutableStateOf(nameInitial) }
    var surname by remember(role, currentId, baseline) { mutableStateOf(surnameInitial) }
    var givenRaw by remember(role, currentId, baseline) { mutableStateOf(nameInitial.originalText) }
    var surnameRaw by remember(role, currentId, baseline) { mutableStateOf(surnameInitial.originalText) }
    var busy by remember(role, baseline) { mutableStateOf(false) }
    var notice by remember(role, baseline) { mutableStateOf<String?>(null) }
    var lookupFailed by remember(role, baseline) { mutableStateOf(false) }
    var alive by remember(role, baseline) { mutableStateOf(if (parent) field("is${role}Alive") else "") }
    var fatherMobile by remember(role, baseline) { mutableStateOf(if (role == "Father") field("fatherMobile") else "") }
    val scope = rememberCoroutineScope()
    val available = authenticated && editing && !saving && !quickSaving && !uploadingPhoto && loadingDependentId == null && !busy
    val valid = entered.matches(Regex("^[0-9]{8}$")) && entered != profile.str("memberId")
    // Same conversion service as other bilingual profile fields. Never replace a manual counterpart.
    LaunchedEffect(given.originalText) {
        val snapshot=given
        if (snapshot.originalText.length>=2 && snapshot.counterpart.isBlank() && snapshot.sourceLanguage in setOf("en","gu")) {
            delay(650)
            val suggested=conversionRepository.suggest(snapshot.originalText, "name")
            if (given==snapshot && suggested!=null) given=snapshot.withSuggestion(suggested)
        }
    }
    LaunchedEffect(surname.originalText) {
        val snapshot=surname
        if (snapshot.originalText.length>=2 && snapshot.counterpart.isBlank() && snapshot.sourceLanguage in setOf("en","gu")) {
            delay(650)
            val suggested=conversionRepository.suggest(snapshot.originalText, "name")
            if (surname==snapshot && suggested!=null) surname=snapshot.withSuggestion(suggested)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label("Edit and save one family member at a time. Other unsaved edits are not included.", "એક સમયે એક પરિવાર સભ્યની વિગતો બદલીને સાચવો. અન્ય અસાચવેલા ફેરફારો સામેલ નથી."), style=MaterialTheme.typography.bodySmall)
        if (fromCache) Text(label("Offline: enter details manually; Fetch needs a connection.", "ઓફલાઇન: વિગતો જાતે દાખલ કરો; મેળવવા માટે જોડાણ જરૂરી છે."), style=MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = entered, onValueChange = { value ->
                val next = registrationAsciiDigits(value, 8)
                if (next != entered) { entered=next; notice=null; lookupFailed=false }
            }, enabled = available, singleLine = true,
                label = { Text(label("Member ID (optional)", "સભ્ય ID (વૈકલ્પિક)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedButton(enabled = available && valid && !fromCache, onClick = {
                val requested = entered
                busy = true; notice = null; lookupFailed=false
                scope.launch {
                    try {
                        val match = MemberProfileRepository.lookupDependent(requested, profile.str("memberId"), role)
                        if (!authenticated || !editing || editBaseline !== baseline || entered != requested) return@launch
                        val gender = if (role in setOf("Father", "Husband")) "Male" else "Female"
                        if (match != null && match.memberId == requested && match.gender == gender) {
                            given=match.givenDraft; surname=match.surnameDraft
                            givenRaw=given.originalText; surnameRaw=surname.originalText
                            if (parent && match.lifeStatus == "deceased") alive="No"
                            notice=label("Details fetched. You can correct the spelling in either language.", "વિગતો મળી. બંને ભાષામાં જોડણી સુધારી શકો છો.")
                        } else if (match != null) {
                            lookupFailed=true
                            notice=label("Member does not match the relationship. Check the ID.", "સભ્ય સંબંધને અનુરૂપ નથી. ID તપાસો.")
                        } else notice=label("No member found. Check the ID or enter your family details manually.", "સભ્ય મળ્યો નથી. ID તપાસો અથવા પરિવારની વિગતો જાતે લખો.")
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { notice = label("Lookup failed. Check the ID and connection.", "વિગતો મળી નથી. ID અને જોડાણ તપાસો.") }
                    finally { busy = false }
                }
            }) { Text(if (busy) label("Fetching…", "મેળવી રહ્યા છીએ…") else label("Fetch", "મેળવો")) }
        }
        BilingualProfileInput(if (gu) "$roleLabel નું નામ" else "$roleLabel Name", givenRaw, given, language, false, 100,
            { if (available) { givenRaw=capitaliseEnglishName(it); given=BilingualText.fromInput(givenRaw) } },
            { if (available) given=given.withManualCounterpart(it) })
        BilingualProfileInput(if (gu) "$roleLabel ની અટક" else "$roleLabel Surname", surnameRaw, surname, language, false, 100,
            { if (available) { surnameRaw=capitaliseEnglishName(it); surname=BilingualText.fromInput(surnameRaw) } },
            { if (available) surname=surname.withManualCounterpart(it) })
        if (parent) {
            SelectField(label("Is $role Alive?", "$roleLabel હયાત છે?"), alive, options("yesNo", age, gender, ""), language) { next ->
                if (available) alive = next
            }
        }
        if (role=="Father" && alive=="Yes") EditField(label("Father Mobile", "પિતાનો મોબાઇલ"), fatherMobile,
            { if (available) fatherMobile=registrationAsciiDigits(it,10) }, numeric=true, limit=10)
        if (parent && alive == "No") Text(label("This changes only your family record. A matching active dependent will be removed.", "માત્ર તમારી પરિવાર નોંધ બદલાશે. મેળ ખાતો સક્રિય આશ્રિત દૂર થશે."), style=MaterialTheme.typography.bodySmall)
        if (entered.isBlank() && currentId.isNotBlank()) Text(label("Clearing the ID removes the matching dependent link, if present.", "ID ખાલી રાખવાથી મેળ ખાતી આશ્રિત કડી દૂર થશે."), style=MaterialTheme.typography.bodySmall)
        notice?.let { Text(it, color = if(lookupFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
        Button(enabled = available && !lookupFailed && (entered.isBlank() || valid) && given.originalText.isNotBlank() &&
            (!parent || alive in setOf("Yes","No")) && MemberProfileDependentLogic.validDraft(given) && MemberProfileDependentLogic.validDraft(surname), onClick = {
            saveFamilyReference(role, entered, given, surname, alive, fatherMobile) { success ->
                if (!success) { notice = message; lookupFailed=false }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) label("Saving…", "સાચવી રહ્યા છીએ…") else label("Save details", "વિગતો સાચવો")) }
    }
}
