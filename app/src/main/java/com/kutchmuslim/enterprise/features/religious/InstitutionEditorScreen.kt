package com.kutchmuslim.enterprise.features.religious

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import com.kutchmuslim.enterprise.features.shared.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Holds temporary form state and calls one validated, authorized server save. */
@Composable
internal fun InstitutionEditor(
    uid: String, collection: String, existing: PublicRecord?, gu: Boolean,
    close: () -> Unit, onHome: () -> Unit, saved: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val conversion = remember { BilingualConversionRepository() }
    val jobs = remember { mutableMapOf<String, Job>() }
    val requestId = remember(collection, existing?.id) { UUID.randomUUID().toString() }
    val fields = institutionCommonFields.filter { collection != "trusts" || it.key != "waqfNo" } + when (collection) {
        "masjids" -> institutionMasjidFields
        "madresas" -> institutionMadresaFields
        "trusts" -> institutionTrustFields
        else -> emptyList()
    }
    val keys = listOf("name", "taluka", "cityVillage") + fields.map { it.key } +
        (if (collection == "masjids") institutionPrayers.flatMap { listOf("${it}Azan", "${it}Jamat") }
        else emptyList())
    val values = remember(existing?.id, collection) {
        mutableStateMapOf<String, String>().apply {
            keys.forEach { put(it, existing?.text(it).orEmpty()) }
        }
    }
    val drafts = remember(existing?.id, collection) {
        mutableStateMapOf<String, BilingualText>().apply {
            for (key in keys) if (InstitutionBilingualFields.allows(collection, key)) {
                put(key, BilingualText.fromDocument(existing?.fields.orEmpty(), key))
            }
        }
    }
    DisposableEffect(collection, existing?.id) {
        onDispose { jobs.values.forEach { it.cancel() }; jobs.clear() }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var requestedTime by remember { mutableStateOf<String?>(null) }
    fun value(key: String) = values[key].orEmpty()
    fun onChange(key: String, text: String) {
        values[key] = text
        if (key == "taluka") { values["cityVillage"] = ""; drafts.remove("cityVillage"); jobs.remove("cityVillage")?.cancel() }
        if (!InstitutionBilingualFields.allows(collection, key)) return
        jobs.remove(key)?.cancel()
        val original = BilingualText.fromInput(text)
        drafts[key] = original
        val spec = InstitutionBilingualFields.spec(key) ?: return
        if (original.sourceLanguage !in setOf("en", "gu") || original.originalText.length < 2 ||
            original.originalText.length > spec.second) return
        jobs[key] = coroutineScope.launch {
            delay(650)
            val suggestion = conversion.suggest(original.originalText, spec.first)
            if (drafts[key] == original) {
                drafts[key] = if (suggestion == null) original.copy(counterpartStatus = "unavailable")
                else original.withSuggestion(suggestion)
            }
        }
    }
    val context = LocalContext.current
    var locating by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    fun fetchLocation() {
        if (locating || busy) return
        locating = true; error = ""
        coroutineScope.launch {
            try {
                val point = InstitutionLocation.fetch(context)
                if (point == null) error = bilingual(gu, "Enable precise location and try again. [INSTITUTION_GPS]", "ચોક્કસ સ્થાન ચાલુ કરી ફરી પ્રયાસ કરો. [INSTITUTION_GPS]")
                else { values["latitude"] = point.first.toString(); values["longitude"] = point.second.toString() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = bilingual(gu, "Unable to obtain location. [INSTITUTION_GPS]", "સ્થાન મળી શક્યું નથી. [INSTITUTION_GPS]") }
            finally { locating = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (InstitutionLocation.permitted(context)) fetchLocation()
        else error = bilingual(gu, "Precise location permission is required; or enter coordinates manually.", "ચોક્કસ સ્થાનની પરવાનગી આપો અથવા સ્થાન જાતે દાખલ કરો.")
    }
    fun save() {
        if (busy || locating) return
        if (!InstitutionSubmissionRepository.isCurrentMember(uid)) {
            error = bilingual(gu, "Sign in again", "ફરી લૉગિન કરો"); return
        }
        institutionValidationError(values, gu)?.let { error = it; return }
        val bilingualPairs = mutableMapOf<String, Map<String, String>>()
        for ((key, draft) in drafts) {
            if (value(key).isBlank() || draft.originalText != value(key).trim()) continue
            val target = if (draft.sourceLanguage == "en") "gu" else "en"
            if (draft.counterpart.isNotBlank() && BilingualText.detectLanguage(draft.counterpart) != target) {
                error = bilingual(gu, "Check the other-language spelling", "બીજી ભાષાની જોડણી તપાસો"); return
            }
            if (draft.sourceLanguage in setOf("en", "gu")) bilingualPairs[key] = draft.toPayload()
        }
        busy = true
        error = ""
        val payload = mutableMapOf<String, Any>(
            "category" to collection,
            "requestId" to requestId,
            "values" to values.filter { (key, v) ->
                // An omitted private field in the public projection is not an instruction to erase it.
                (existing == null || key !in setOf("contactNo", "email") || existing.fields["canEditContact"] == true) &&
                    (existing == null || key in setOf("name", "taluka", "cityVillage", "latitude", "longitude") ||
                    v.isNotBlank() || existing.fields.containsKey(key))
            }.mapValues { it.value.trim() },
            "bilingualFields" to bilingualPairs
        )
        if (existing != null) {
            payload["institutionId"] = existing.id
            payload["baseRevision"] = existing.text("revision").toIntOrNull() ?: 0
        }
        InstitutionSubmissionRepository.submit(uid, payload) { failure ->
            busy = false
            if (failure == null) saved()
            else error = failure.ifBlank { bilingual(gu, "Unable to save", "સાચવવામાં સમસ્યા") }
        }
    }
    InstitutionEditorUi(collection, existing, gu, values, drafts, busy, locating, error,
        onValueChange = ::onChange,
        onCounterpartChange = { key, counterpart ->
            val existingDraft = drafts[key] ?: BilingualText.fromInput(value(key))
            drafts[key] = existingDraft.withManualCounterpart(counterpart)
            jobs.remove(key)?.cancel()
        },
        onTime = { requestedTime = it },
        onLocation = {
            if (InstitutionLocation.permitted(context)) fetchLocation()
            else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        },
        onSave = { confirmSave = true },
        onClose = close, onHome = onHome)
    if (confirmSave) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmSave = false },
        title = { androidx.compose.material3.Text(bilingual(gu, "Save institution details?", "સંસ્થાની વિગતો સાચવવી?")) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmSave = false; save() }) { androidx.compose.material3.Text(bilingual(gu, "Save", "સાચવો")) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmSave = false }) { androidx.compose.material3.Text(bilingual(gu, "Cancel", "રદ કરો")) } }
    )
    InstitutionTimePickerUi(
        field = requestedTime, gu = gu,
        initialMinute = requestedTime?.let { prayerMinute(value(it)) } ?: 360,
        onPicked = { field, formatted -> values[field] = formatted; requestedTime = null },
        onDismiss = { requestedTime = null }
    )
}
