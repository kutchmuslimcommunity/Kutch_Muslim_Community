
package com.kutchmuslim.enterprise.features.registration

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.Job

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.widget.LinearLayout
import android.widget.NumberPicker
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.authentication.*
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.shared.KmcErrorNotice
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseCode
import com.kutchmuslim.enterprise.features.shared.kmcFirebaseErrorNotice
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LR
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KmcRegistrationScreen(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    onLanguageChange: (String) -> Unit
) {
    val context = LocalContext.current
    val language = LocalKmcLanguage.current
    val scope = rememberCoroutineScope()
    val repository = remember { RegistrationRepository() }
    val form = remember { RegForm() }
    val bilingualService = remember { BilingualConversionRepository() }
    val translationJobs = remember { mutableMapOf<String, Job>() }
    val remoteOptions = remember {
        mutableStateListOf<SharedRegistrationOption>()
    }

    val state = rememberRegistrationScreenState()
    var step by state.step
    var busy by state.busy
    var lookupBusy by state.lookupBusy
    var errorId by state.errorId
    var externalError by state.externalError
    var validationStep by state.validationStep
    var accepted by state.accepted
    var success by state.success
    var showPhotoChoices by state.showPhotoChoices
    var editingPhoto by state.editingPhoto
    var photoError by state.photoError
    var showDobWheel by state.showDobWheel
    var centerMessage by state.centerMessage
    var messageSuccess by state.messageSuccess
    var cameraFile by state.cameraFile

    /** Keep Dependents linked to the exact name/spelling already entered above.
     * This is an in-memory copy, not a server lookup or new transliteration.
     */
    fun syncDependentFamilyNames() {
        form.dependentIds.forEachIndexed { index, id ->
            val relation = form.dependentRelations.getOrNull(index).orEmpty()
            if (form.isChildDependent(index)) {
                form.inheritChildSurname(index)
                return@forEachIndexed
            }
            val family = form.localRelativeByRelation(relation) ?: return@forEachIndexed
            if (family.memberId.isNotBlank() && family.memberId != id) return@forEachIndexed
            val parts = form.familyDependentParts(relation) ?: return@forEachIndexed
            form.applyDependentNameParts(index, parts)
            if (id.matches(Regex("^[0-9]{8}$")) && id != form.memberId &&
                form.dependentIds.count { it == id } == 1 &&
                form.dependentStatus[id] != "registered") {
                form.dependentStatus[id] = "local"
            }
        }
    }

    // Translation is asynchronous and debounced. Never overwrite manually reviewed text.
    fun updateBilingualName(key: String, input: String) {
        val trimmed = capitaliseEnglishName(input.take(100))
        when (key) {
            "name" -> form.name = trimmed
            "surname" -> {
                form.surname = trimmed
                if (form.husbandSurnameSuggested) form.husbandSurname = trimmed
            }
            "fatherName" -> form.fatherName = trimmed
            "fatherSurname" -> form.fatherSurname = trimmed
            "motherName" -> form.motherName = trimmed
            "husbandName" -> form.husbandName = trimmed
            "husbandSurname" -> {
                form.husbandSurname = trimmed
                form.husbandSurnameSuggested = false
            }
            "wifeName" -> form.wifeName = trimmed
            "wifeSurname" -> form.wifeSurname = trimmed
            "brotherName" -> form.brotherName = trimmed
            else -> {
                val surname = key.startsWith("dependentSurname:")
                if (!surname && !key.startsWith("dependent:")) return
                val index = key.substringAfter(':').toIntOrNull() ?: return
                if (index !in form.dependentIds.indices) return
                if (surname && form.isChildDependent(index)) {
                    form.inheritChildSurname(index)
                    return
                }
                if (surname) form.dependentSurnames[index] = trimmed
                else form.dependentGivenNames[index] = trimmed
                form.updateDependentPayloadName(index)
            }
        }
        translationJobs.remove(key)?.cancel()
        val draft = BilingualText.fromInput(trimmed)
        form.bilingualFields[key] = draft
        if (key == "surname" && form.husbandSurnameSuggested)
            form.bilingualFields["husbandSurname"] = draft
        if (!key.startsWith("dependent:") && !key.startsWith("dependentSurname:"))
            syncDependentFamilyNames()
        if (draft.sourceLanguage !in setOf("en", "gu")) return
        translationJobs[key] = scope.launch {
            delay(650)
            val converted = bilingualService.suggest(draft.originalText, "name")
            // Discard stale suggestions after the member types again or edits the preview.
            val current = form.bilingualFields[key]
            if (current == draft) {
                form.bilingualFields[key] = if (converted == null)
                    draft.copy(counterpartStatus = "unavailable")
                else draft.withSuggestion(
                    if (draft.sourceLanguage == "gu") capitaliseEnglishName(converted)
                    else converted
                )
                if (key == "surname" && form.husbandSurnameSuggested)
                    form.bilingualFields["husbandSurname"] = form.bilingualFields[key]!!
                if (!key.startsWith("dependent:") && !key.startsWith("dependentSurname:"))
                    syncDependentFamilyNames()
            }
        }
    }

    fun updateBilingualCounterpart(key: String, text: String) {
        if (key.startsWith("dependentSurname:")) {
            val index = key.substringAfter(':').toIntOrNull()
            if (index != null && form.isChildDependent(index)) {
                form.inheritChildSurname(index)
                return
            }
        }
        translationJobs.remove(key)?.cancel()
        val current = form.bilingualFields[key] ?: return
        form.bilingualFields[key] = current.withManualCounterpart(
            if (current.sourceLanguage == "gu") capitaliseEnglishName(text.take(100))
            else text.take(100)
        )
        if (key == "husbandSurname") form.husbandSurnameSuggested = false
        if (key == "surname" && form.husbandSurnameSuggested)
            form.bilingualFields["husbandSurname"] = form.bilingualFields[key]!!
        if (!key.startsWith("dependent:") && !key.startsWith("dependentSurname:"))
            syncDependentFamilyNames()
    }

    LaunchedEffect(form.selected("gender"), form.selected("maritalStatus"),
        form.surname, form.fatherSurname) {
        syncDependentFamilyNames()
    }

    val age = ageFromDob(form.dob)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0

    val localizedContext = remember(context, language) {
        val config = Configuration(
            context.resources.configuration
        )
        config.setLocale(Locale.forLanguageTag(language + "-u-nu-latn"))
        context.createConfigurationContext(config)
    }

    val invalid = if (validationStep == step) {
        invalidFields(localizedContext, step, form, age)
    } else {
        emptySet()
    }

    fun flash(
        message: String,
        success: Boolean = false
    ) {
        state.displayIssue.value = null
        centerMessage = message
        messageSuccess = success
    }

    // Progressive registration prefill. Only existing references with an exact
    // matching name may suggest family relations. No account is auto-activated.
    var lastReverseLookup by remember { mutableStateOf("") }
    LaunchedEffect(form.memberId, form.name, form.surname) {
        val memberId = form.memberId.trim()
        val name = form.name.trim()
        val surname = form.surname.trim()
        if (!memberId.matches(Regex("^[0-9]{8}$")) || name.length < 2 || surname.length < 2 ||
            memberId == "10527658") return@LaunchedEffect
        val key = "$memberId|$name|$surname"
        if (lastReverseLookup == key) return@LaunchedEffect
        delay(850)
        lastReverseLookup = key
        val suggestion = try {
            repository.lookupReversePrefill(memberId, name, surname)
        } catch (_: Exception) {
            // Do not interrupt an ordinary new registration if suggestions
            // are unavailable. The manual form remains fully functional.
            null
        } ?: return@LaunchedEffect
        if (form.memberId != memberId || form.name.trim() != name ||
            form.surname.trim() != surname) return@LaunchedEffect
        if (form.selected("gender").isNotBlank() &&
            form.selected("gender") != suggestion.gender) {
            flash(if (language == "gu")
                "અગાઉની પરિવાર નોંધ અને દાખલ કરેલા લિંગમાં તફાવત છે. કૃપા કરીને તપાસો."
            else "Earlier family records conflict with the entered gender. Please review.")
            return@LaunchedEffect
        }
        if (form.selected("gender").isBlank()) form.choose("gender", suggestion.gender)
        suggestion.givenDraft?.let { draft ->
            if (form.bilingualFields["name"]?.originalText == name &&
                draft.counterpart.isNotBlank() &&
                form.bilingualFields["name"]?.counterpartStatus != "manual") {
                form.bilingualFields["name"] = draft
            }
        }
        suggestion.surnameDraft?.let { draft ->
            if (form.bilingualFields["surname"]?.originalText == surname &&
                draft.counterpart.isNotBlank() &&
                form.bilingualFields["surname"]?.counterpartStatus != "manual") {
                form.bilingualFields["surname"] = draft
            }
        }
        if (suggestion.maritalStatus == "Married") {
            if (form.selected("maritalStatus").isNotBlank() &&
                form.selected("maritalStatus") != "Married") {
                flash(if (language == "gu")
                    "લગ્નની સ્થિતિ અગાઉની પરિવાર નોંધ સાથે મળતી નથી. તપાસો."
                else "Marital status differs from an earlier family reference. Please review.")
                return@LaunchedEffect
            }
            if (form.selected("maritalStatus").isBlank()) form.choose("maritalStatus", "Married")
        }
        for (relative in suggestion.relatives) {
            val raw = relative.givenName
            if (raw.isBlank()) continue
            when (relative.relation) {
                "Father" -> if (form.fatherId.isBlank() && form.fatherName.isBlank()) {
                    form.fatherId = relative.memberId
                    form.fatherName = raw
                    form.bilingualFields["fatherName"] = relative.givenDraft
                    if (form.needsFatherSurnameInput() && form.fatherSurname.isBlank()) {
                        form.fatherSurname = relative.surname
                        form.bilingualFields["fatherSurname"] = relative.surnameDraft
                    }
                }
                "Mother" -> if (form.motherId.isBlank() && form.motherName.isBlank()) {
                    form.motherId = relative.memberId
                    form.motherName = raw
                    form.bilingualFields["motherName"] = relative.givenDraft
                }
                "Husband" -> if (suggestion.gender == "Female" &&
                    form.husbandId.isBlank() && form.husbandName.isBlank()) {
                    form.husbandId = relative.memberId
                    form.husbandName = raw
                    form.bilingualFields["husbandName"] = relative.givenDraft
                    if (form.husbandSurnameSuggested || form.husbandSurname.isBlank()) {
                        form.husbandSurname = relative.surname
                        form.husbandSurnameSuggested = false
                        form.bilingualFields["husbandSurname"] = relative.surnameDraft
                    }
                }
                "Wife" -> if (suggestion.gender == "Male" &&
                    form.wifeId.isBlank() && form.wifeName.isBlank()) {
                    form.wifeId = relative.memberId
                    form.wifeName = raw
                    form.bilingualFields["wifeName"] = relative.givenDraft
                }
            }
        }
        syncDependentFamilyNames()
        flash(if (language == "gu")
            "અગાઉની પરિવાર નોંધમાંથી સૂચનો ભરાયા છે (ચકાસાયેલ નથી). કૃપા કરીને તપાસો અને સુધારો."
        else "Suggestions copied from earlier family records (unverified). Please review and edit.", true)
    }

    LaunchedEffect(centerMessage) {
        if (centerMessage != null) {
            delay(3300)
            centerMessage = null
        }
    }

    LaunchedEffect(Unit) {
        remoteOptions.addAll(repository.listSharedOptions())
    }

    LaunchedEffect(step) {
        scroll.scrollTo(0)
        errorId = null
        externalError = null
    }

    fun options(
        key: String,
        taluka: String = ""
    ): List<RegOption> {
        val builtIn = when (key) {
            "education" -> educationOptions(age)
            "islamicQualification" -> islamicOptions(age)
            "occupation" ->
                occupationOptions(age, form.selected("gender"))
            "monthlyIncome" -> listOf(
                RegOption(
                    "Do Not Want to Disclose",
                    "Do Not Want to Disclose",
                    "આવક જાહેર કરવા માંગતા નથી"
                )
            ) + RegistrationCatalog.income
            else -> RegistrationCatalog.category(key, taluka)
        }

        val allowRemote = key !in setOf(
            "education", "islamicQualification", "occupation"
        ) || (age ?: -1) >= 18

        val extras = if (allowRemote) {
            remoteOptions.filter {
                it.category == key &&
                        (key != "cityVillage" || it.scope == taluka)
            }.map {
                RegOption(
                    it.id, it.en, it.gu, it.scope, it.verified
                )
            }
        } else {
            emptyList()
        }

        val seen = mutableSetOf<String>()
        val joined = (
                builtIn.filter { it.id != "Other" } + extras
                ).filter {
                seen.add(RegistrationCatalog.normalized(it.en))
            }

        return if (builtIn.any { it.id == "Other" }) {
            joined + builtIn.first { it.id == "Other" }
        } else joined
    }

    LaunchedEffect(age, form.selected("gender")) {
        val valid = mapOf(
            "education" to educationOptions(age),
            "islamicQualification" to islamicOptions(age),
            "occupation" to occupationOptions(
                age, form.selected("gender")
            )
        )
        valid.forEach { (key, allowed) ->
            val selected = form.selected(key)
            if (selected.isNotBlank() &&
                allowed.none { it.id == selected } &&
                !((age ?: -1) >= 18 &&
                        selected.startsWith("custom_"))
            ) {
                form.choose(key, "")
            }
        }
        if ((age ?: -1) < 18) {
            form.choose("monthlyIncome", "")
            form.choose("job", "")
            form.choose("dependentCount", "")
            form.dependentIds.clear()
            form.dependentGivenNames.clear()
            form.dependentSurnames.clear()
            form.dependentNames.clear()
            form.dependentStatus.clear()
            form.dependentRelations.clear()
            form.bilingualFields.keys.filter {
                it.startsWith("dependent:") || it.startsWith("dependentSurname:")
            }
                .forEach { form.bilingualFields.remove(it) }
        }
    }

    fun displayChoice(
        key: String,
        taluka: String = ""
    ): String {
        if (form.selected(key) == "Other") {
            val text = form.custom[key].orEmpty()
            val alternate = form.alternate[key].orEmpty()
            return if (alternate.isNotBlank() &&
                alternate != text
            ) "$text / $alternate" else text
        }

        val id = form.selected(key)
        val entries = when (key) {
            "gender" -> RegistrationCatalog.gender
            "bloodGroup" -> RegistrationCatalog.blood
            "contactForBloodDonation",
            "hasDisability", "fatherAlive", "motherAlive",
            "interestedInMarriage", "showPhotoInMatrimonial",
            "job" -> RegistrationCatalog.yesNo
            "maritalStatus" ->
                if (form.selected("gender") == "Male") {
                    RegistrationCatalog.maleStatus
                } else RegistrationCatalog.femaleStatus
            "disabilityPercentage" ->
                RegistrationCatalog.disabilityPercent
            "taluka" -> RegistrationCatalog.taluka
            else -> options(key, taluka)
        }
        return entries.firstOrNull {
            it.id == id
        }?.label(language) ?: id
    }

    fun submitValue(
        key: String,
        taluka: String = ""
    ): String {
        if (form.selected(key) == "Other") {
            val entered = form.custom[key].orEmpty().trim()
            val match = options(key, taluka).firstOrNull {
                it.id != "Other" &&
                        (RegistrationCatalog.normalized(it.en) ==
                                RegistrationCatalog.normalized(entered) ||
                                RegistrationCatalog.normalized(it.gu) ==
                                RegistrationCatalog.normalized(entered) ||
                                (key == "samaj" && it.en == "Kumbhar" &&
                                        RegistrationCatalog.normalized(entered) in
                                        setOf("kumbar", "kumbhar", "કુંભાર")))
            }
            return match?.en ?: entered
        }

        val selected = form.selected(key)
        return options(key, taluka).firstOrNull {
            it.id == selected
        }?.en ?: selected
    }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            editingPhoto = try {
                decodePhoto(uri, context)
            } catch (_: Exception) {
                null
            }
            photoError = editingPhoto == null
            if (photoError) {
                flash(
                    if (language == "gu")
                        "ફોટો ખોલી શકાયો નથી"
                    else "Could not open photo"
                )
            }
        }
    }

    val camera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val file = cameraFile
        if (saved && file != null) {
            editingPhoto = try {
                decodePhoto(Uri.fromFile(file), context)
            } catch (_: Exception) {
                null
            }
            photoError = editingPhoto == null
        }
        file?.delete()
        cameraFile = null
    }

    fun capturePhoto() {
        try {
            val folder = File(
                context.cacheDir, "registration_camera"
            ).apply { mkdirs() }
            val file = File.createTempFile(
                "kmc_profile_", ".jpg", folder
            )
            cameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            camera.launch(uri)
        } catch (_: Exception) {
            cameraFile?.delete()
            cameraFile = null
            flash(
                if (language == "gu")
                    "કેમેરો ખોલી શકાયો નથી"
                else "Unable to open camera"
            )
        }
    }

    /** Preserve the exact original and Gujarati spelling returned by census data. */
    fun applyLookupName(key: String, value: String, bilingual: BilingualText) {
        updateBilingualName(key, value)
        translationJobs.remove(key)?.cancel()
        if (bilingual.originalText == value.trim()) {
            form.bilingualFields[key] = bilingual
        }
        syncDependentFamilyNames()
    }

    /** Preserve SDK errors and translations; do not expose another member's details. */
    fun lookupFailureNotice(failure: Exception): KmcErrorNotice {
        if (failure is ConflictingFamilyReferenceException) {
            return KmcErrorNotice(
                "FAMILY_REFERENCE_CONFLICT",
                "Conflicting family references were found for this ID. Verify the record manually.",
                "આ ID માટે પરિવારની નોંધો વચ્ચે વિસંગતતા છે. કૃપા કરીને જાતે ચકાસો.",
                "FAMILY_LOOKUP"
            )
        }
        return kmcFirebaseErrorNotice(failure, "FAMILY_LOOKUP", "FAMILY_LOOKUP")
    }

    fun fetchRelative(
        memberId: String,
        role: String
    ) {
        if (lookupBusy) return

        val roleName = when (role) {
            "father" ->
                if (language == "gu") "પિતા" else "Father"
            "mother" ->
                if (language == "gu") "માતા" else "Mother"
            "wife" ->
                if (language == "gu") "પત્ની" else "Wife"
            else ->
                if (language == "gu") "પતિ" else "Husband"
        }

        if (!memberId.matches(Regex("^[0-9]{8}$"))) {
            flash(
                if (language == "gu")
                    "$roleName નો 8 અંકનો ID દાખલ કરો"
                else "Enter an 8-digit $roleName Member ID"
            )
            return
        }

        val familyIds = listOf(
            form.memberId,
            form.fatherId,
            form.motherId,
            form.husbandId,
            form.wifeId
        )

        if (memberId == form.memberId ||
            familyIds.count { it == memberId } > 1
        ) {
            flash(
                if (language == "gu")
                    "આ સભ્ય ID ફરી ઉપયોગ કરી શકાતો નથી"
                else "This Member ID is already used"
            )
            return
        }

        lookupBusy = true
        scope.launch {
            try {
                val result = repository.lookupMember(memberId, form.memberId,
                    role.replaceFirstChar { it.uppercaseChar() })
                val currentId = when (role) {
                    "father" -> form.fatherId
                    "mother" -> form.motherId
                    "wife" -> form.wifeId
                    else -> form.husbandId
                }
                if (currentId != memberId) return@launch

                if (result == null) {
                    flash(
                        if (language == "gu")
                            "સભ્યની વિગતો ઉપલબ્ધ નથી. જાતે દાખલ કરો."
                        else "Member details unavailable. Enter manually."
                    )
                    return@launch
                }

                val expected =
                    if (role == "mother" || role == "wife") "Female" else "Male"
                if (result.gender != expected) {
                    flash(
                        if (language == "gu")
                            "આ સંબંધ માટે યોગ્ય લિંગ ધરાવતા સભ્યનો ID જરૂરી છે"
                        else "$roleName must be a verified $expected member"
                    )
                    return@launch
                }

                val relativeAge = result.age
                if (relativeAge != null && relativeAge < 18) {
                    flash(
                        if (language == "gu")
                            "આ સભ્યની ઉંમર ઓછામાં ઓછી 18 વર્ષ હોવી જોઈએ"
                        else "$roleName must be an adult member"
                    )
                    return@launch
                }

                val fullName = result.fullName.trim()
                if (result.givenName.isBlank()) {
                    flash(if (language == "gu") "સભ્યનું નામ ઉપલબ્ધ નથી" else "Member name unavailable")
                    return@launch
                }
                when (role) {
                    "father" -> {
                        applyLookupName("fatherName", result.givenName, result.givenDraft)
                        if (form.needsFatherSurnameInput() && result.surname.isNotBlank())
                            applyLookupName("fatherSurname", result.surname, result.surnameDraft)
                        if (result.lifeStatus == "deceased" && form.selected("fatherAlive") != "Yes")
                            form.choose("fatherAlive", "No")
                    }
                    "mother" -> {
                        applyLookupName("motherName", result.givenName, result.givenDraft)
                        if (result.lifeStatus == "deceased" && form.selected("motherAlive") != "Yes")
                            form.choose("motherAlive", "No")
                    }
                    "wife" -> applyLookupName("wifeName", result.givenName, result.givenDraft)
                    "husband" -> {
                        applyLookupName("husbandName", result.givenName, result.givenDraft)
                        if ((form.husbandSurnameSuggested || form.husbandSurname.isBlank()) &&
                            result.surname.isNotBlank())
                            applyLookupName("husbandSurname", result.surname, result.surnameDraft)
                    }
                }
                val isReference = result.source == "familyReference"
                flash(
                    if (isReference) {
                        if (language == "gu") "અન્ય પરિવારની નોંધમાંથી નામ મળ્યું (ચકાસાયેલું નથી). વિગતો તપાસો."
                        else "Suggested from another family's record (unverified). Please confirm."
                    } else if (result.lifeStatus == "deceased") {
                        if (language == "gu") "$roleName નો ઐતિહાસિક રેકોર્ડ મળ્યો (અવસાન પામેલ)."
                        else "$roleName is recorded as deceased; family-history use only."
                    } else "$roleName: $fullName — $memberId", true
                )
            } catch (failure: Exception) {
                val issue = lookupFailureNotice(failure)
                flash(issue.text(language))
                state.displayIssue.value = issue
            } finally {
                lookupBusy = false
            }
        }
    }

    /** Selecting a relative already listed on this form autofills locally and immediately. */
    fun changeDependentRelation(index: Int, relation: String) {
        if (index !in form.dependentIds.indices) return
        if (!relationAllowedForRegistrant(form.selected("gender"), relation)) {
            flash(if (language == "gu") "આ સંબંધ પસંદ કરી શકાતો નથી" else "This relationship is not valid for the registering member")
            return
        }
        if (form.isLocallyDeceasedDependent("", relation)) {
            flash(localizedContext.getString(LR.string.kmc_reg_deceased_dependent))
            return
        }
        val oldId = form.dependentIds[index]
        form.dependentStatus.remove(oldId)
        form.dependentNames.remove(oldId)
        form.clearDependentNameParts(index)
        form.dependentRelations[index] = relation
        if (form.isChildDependent(index)) form.inheritChildSurname(index)

        val relative = form.localRelativeByRelation(relation)
        if (relative != null) {
            val knownId = relative.memberId.takeIf { it.matches(Regex("^[0-9]{8}$")) }
            if (knownId != null && (knownId == form.memberId ||
                    form.dependentIds.withIndex().any { (other, id) -> other != index && id == knownId })) {
                form.dependentIds[index] = ""
                flash(if (language == "gu") "આ સભ્ય ID પહેલેથી વપરાયેલ છે" else "This Member ID is already used")
                return
            }
            form.dependentIds[index] = knownId.orEmpty()
            translationJobs.remove("dependent:$index")?.cancel()
            translationJobs.remove("dependentSurname:$index")?.cancel()
            form.familyDependentParts(relation)?.let { form.applyDependentNameParts(index, it) }
            if (knownId != null) {
                form.dependentStatus[knownId] = "local"
            } else {
                flash(if (language == "gu")
                    "પરિવારની વિગતોમાંથી નામ મળ્યું. હવે આ વ્યક્તિનો 8 અંકનો સભ્ય ID દાખલ કરો."
                else "Name found in Family Details. Enter this person's 8-digit Member ID.", true)
            }
            return
        }
        // An unrelated/new dependent keeps a separately entered ID only if
        // no previous relationship was chosen; switching never reuses stale details.
        form.dependentIds[index] = ""
    }

    fun changeDependentId(index: Int, memberId: String) {
        if (index !in form.dependentIds.indices) return
        val previous = form.dependentIds[index]
        val relation = form.dependentRelations.getOrElse(index) { "" }
        if (previous != memberId) {
            form.dependentStatus.remove(previous)
            form.dependentNames.remove(previous)
            val local = form.localRelativeByRelation(relation)
            if (previous.matches(Regex("^[0-9]{8}$")) &&
                (local == null || (local.memberId.isNotBlank() && local.memberId != memberId))) {
                form.clearDependentNameParts(index)
            }
        }
        form.dependentIds[index] = memberId
        if (form.isChildDependent(index)) form.inheritChildSurname(index)
        if (!memberId.matches(Regex("^[0-9]{8}$"))) return
        if (form.isLocallyDeceasedDependent(memberId, relation)) {
            flash(localizedContext.getString(LR.string.kmc_reg_deceased_dependent))
            return
        }
        if (form.localRelationConflict(memberId, relation)) {
            flash(if (language == "gu") "સભ્ય ID અને પસંદ કરેલો સંબંધ મેળ ખાતા નથી"
                else "Member ID does not match the selected family relationship")
            return
        }
        val relative = form.localRelativeByRelation(relation)
        if (relative != null && (relative.memberId.isBlank() || relative.memberId == memberId) &&
            form.dependentIds.count { it == memberId } == 1 && memberId != form.memberId) {
            translationJobs.remove("dependent:$index")?.cancel()
            translationJobs.remove("dependentSurname:$index")?.cancel()
            form.familyDependentParts(relation)?.let { form.applyDependentNameParts(index, it) }
            form.dependentStatus[memberId] = "local"
        } else {
            form.updateDependentPayloadName(index)
        }
    }

    fun fetchDependent(
        index: Int,
        memberId: String
    ) {
        if (lookupBusy) return
        if (!memberId.matches(Regex("^[0-9]{8}$")) ||
            memberId == form.memberId ||
            form.dependentIds.count { it == memberId } > 1
        ) {
            flash(
                if (language == "gu")
                    "અમાન્ય અથવા ફરી વપરાયેલ સભ્ય ID"
                else "Invalid or duplicate dependent Member ID"
            )
            return
        }

        // A deceased parent is never eligible, even if an earlier lookup succeeded.
        if (form.isLocallyDeceasedDependent(
                memberId, form.dependentRelations.getOrElse(index) { "" }
            )) {
            form.dependentStatus.remove(memberId)
            flash(localizedContext.getString(LR.string.kmc_reg_deceased_dependent))
            return
        }

        val selectedRelation = form.dependentRelations.getOrElse(index) { "" }
        if (!relationAllowedForRegistrant(form.selected("gender"), selectedRelation) ||
            form.localRelationConflict(memberId, selectedRelation)) {
            flash(if (language == "gu") "સભ્ય ID અને પસંદ કરેલો સંબંધ મેળ ખાતા નથી"
                else "Member ID and selected relationship are incompatible")
            return
        }

        // Unsaved Family Details are available immediately on this phone.
        // A local match is NOT proof that this person is a registered server member.
        val localById = form.localRelativeById(memberId)
        val local = localById ?: form.localRelativeByRelation(selectedRelation)
            ?.takeIf { it.memberId.isBlank() }
        if (local != null && (selectedRelation.isBlank() || selectedRelation == local.relation)) {
            translationJobs.remove("dependent:$index")?.cancel()
            translationJobs.remove("dependentSurname:$index")?.cancel()
            form.familyDependentParts(local.relation)?.let { form.applyDependentNameParts(index, it) }
            form.dependentStatus[memberId] = "local"
            form.dependentRelations[index] = local.relation
            flash(
                if (language == "gu") "પરિવારની વિગતોમાંથી નામ ભરાયું — ${local.name}"
                else "Filled from Family Details — ${local.name}",
                true
            )
            return
        }

        lookupBusy = true
        scope.launch {
            try {
                val member = repository.lookupMember(memberId, form.memberId,
                    selectedRelation)
                if (form.dependentIds.getOrNull(index) != memberId)
                    return@launch
                val relationNow = form.dependentRelations.getOrElse(index) { "" }
                if (form.isLocallyDeceasedDependent(memberId, relationNow)) {
                    form.dependentStatus.remove(memberId)
                    flash(localizedContext.getString(LR.string.kmc_reg_deceased_dependent))
                    return@launch
                }
                if (!relationAllowedForRegistrant(form.selected("gender"), relationNow) ||
                    form.localRelationConflict(memberId, relationNow)) {
                    form.dependentStatus.remove(memberId)
                    flash(if (language == "gu") "સભ્ય ID અને પસંદ કરેલો સંબંધ મેળ ખાતા નથી"
                        else "Member ID and selected relationship are incompatible")
                    return@launch
                }
                if (member?.lifeStatus == "deceased") {
                    form.dependentStatus.remove(memberId)
                    form.clearDependentNameParts(index)
                    flash(localizedContext.getString(LR.string.kmc_reg_deceased_dependent))
                    return@launch
                }
                val expectedGender = expectedDependentGender(relationNow)
                if (member != null && expectedGender != null && member.gender != expectedGender) {
                    form.dependentStatus.remove(memberId)
                    form.dependentNames.remove(memberId)
                    form.clearDependentNameParts(index)
                    flash(if (language == "gu")
                        "આ સભ્ય ID નું લિંગ પસંદ કરેલા સંબંધ સાથે મેળ ખાતું નથી અથવા ચકાસી શકાયું નથી"
                    else "Member ID gender does not match or cannot be verified for this relationship")
                    return@launch
                }

                if (member == null) {
                    form.dependentStatus[memberId] = "unverified"
                    // Preserve names already entered on this form when the server
                    // has no record; only mark the lookup as unverified.
                    form.updateDependentPayloadName(index)
                    flash(
                        if (language == "gu")
                            "$memberId ની વિગતો ઉપલબ્ધ નથી. નામ દાખલ કરો."
                        else "$memberId details unavailable. Enter their name."
                    )
                } else {
                    val fullName = member.fullName.trim()
                    if (fullName.isBlank()) {
                        flash(
                            if (language == "gu")
                                "સભ્યનું નામ ઉપલબ્ધ નથી"
                            else "Member name unavailable"
                        )
                    } else {
                        val displaySurname = if (form.isChildDependent(index)) form.surname.trim()
                            else member.surname
                        val surnameDraft = if (form.isChildDependent(index))
                            form.bilingualFields["surname"]?.takeIf { it.originalText == displaySurname }
                                ?: BilingualText.fromInput(displaySurname)
                            else member.surnameDraft
                        translationJobs.remove("dependent:$index")?.cancel()
                        translationJobs.remove("dependentSurname:$index")?.cancel()
                        form.applyDependentNameParts(index, DependentNameParts(
                            member.givenName, displaySurname, member.givenDraft, surnameDraft
                        ))
                        form.dependentStatus[memberId] =
                            if (member.source == "familyReference") "reference" else "registered"
                        flash(if (member.source == "familyReference") {
                            if (language == "gu") "અન્ય પરિવારની નોંધમાંથી નામ મળ્યું (ચકાસાયેલું નથી). વિગતો તપાસો."
                            else "Suggested from another family's record (unverified). Please confirm."
                        } else "$memberId — $fullName", true)
                    }
                }
            } catch (failure: Exception) {
                // A failed/unauthorized private lookup is not a proof of non-membership.
                // Basic census registration must remain possible without app sign-in.
                if (form.dependentIds.getOrNull(index) == memberId) {
                    form.dependentStatus[memberId] = "unverified"
                    form.dependentNames.putIfAbsent(memberId, "")
                }
                val issue = lookupFailureNotice(failure)
                flash(issue.text(language))
                state.displayIssue.value = issue
            } finally {
                lookupBusy = false
            }
        }
    }

    fun submit() {
        if (busy) return

        val problem = (0..3)
            .firstNotNullOfOrNull { page ->
                firstError(page, form, age)?.let {
                    page to it
                }
            }

        if (problem != null) {
            step = problem.first
            validationStep = problem.first
            errorId = problem.second
            flash(localizedContext.getString(problem.second))
            return
        }

        if (!accepted) {
            flash(
                localizedContext.getString(
                    LR.string.kmc_reg_required
                )
            )
            return
        }

        // Manual counterpart text must use the opposite script. Do not submit
        // conflicting language pairs that the staging backend would reject.
        val wrongScript = form.bilingualFields.values.any { draft ->
            val expected = if (draft.sourceLanguage == "en") "gu" else "en"
            draft.sourceLanguage in setOf("en", "gu") &&
                draft.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(draft.counterpart) != expected
        }
        if (wrongScript) {
            flash(if (language == "gu")
                "અન્ય ભાષાની જોડણી તપાસો. અંગ્રેજી અને ગુજરાતી અલગ લખો."
            else "Please check the other-language spelling. Use English and Gujarati separately.")
            return
        }

        val catalogKeys = listOf(
            "samaj", "cityVillage", "education",
            "islamicQualification", "occupation",
            "disabilityType"
        )

        val newlyEntered = catalogKeys.mapNotNull { key ->
            val item = newCatalogOption(
                form, key, language,
                if (key == "cityVillage")
                    form.selected("taluka") else ""
            ) ?: return@mapNotNull null

            val duplicates = options(
                key,
                if (key == "cityVillage")
                    form.selected("taluka") else ""
            ).any {
                it.id != "Other" &&
                        (RegistrationCatalog.normalized(it.en) ==
                                RegistrationCatalog.normalized(
                                    item.originalText
                                ) ||
                                RegistrationCatalog.normalized(it.gu) ==
                                RegistrationCatalog.normalized(
                                    item.originalText
                                ) ||
                                (key == "samaj" && it.en == "Kumbhar" &&
                                        RegistrationCatalog.normalized(
                                            item.originalText
                                        ) in setOf(
                                    "kumbar", "kumbhar", "કુંભાર"
                                )))
            }

            if (duplicates) null else key to item
        }.toMap()

        val data = buildRegistrationData(
            form = form,
            age = age,
            newlyEntered = newlyEntered,
            selectedCatalogIds = catalogKeys.mapNotNull { key ->
                form.selected(key).takeIf { it.startsWith("custom_") }?.let { key to it }
            }.toMap(),
            submitValue = { key, taluka -> submitValue(key, taluka) }
        )

        busy = true
        errorId = null
        externalError = null

        scope.launch {
            try {
                success = repository.register(data)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val reason = classifyRegistrationFailure(error)
                // Never log form data, identifiers, names, or the raw exception message.
                val code = kmcFirebaseCode(error)
                android.util.Log.w("KMCRegistration", "submit failed: ${reason.name}; code=$code; type=${error.javaClass.simpleName}")
                val diagnostic = KmcErrorNotice(
                    kmcFirebaseCode(error),
                    registrationFailureMessage(reason, "en"),
                    registrationFailureMessage(reason, "gu"),
                    "REGISTRATION"
                )
                externalError = diagnostic.text(language)
                flash(externalError.orEmpty())
                state.displayIssue.value = diagnostic
            } finally {
                busy = false
            }
        }
    }

    RegistrationUi(
        form = form,
        state = state,
        language = language,
        age = age,
        scroll = scroll,
        keyboardOpen = keyboardOpen,
        localizedContext = localizedContext,
        invalid = invalid,
        actions = RegistrationUiActions(
            onBack = onBack,
            onRegistered = onRegistered,
            onLanguageChange = onLanguageChange,
            onChoosePhoto = { gallery.launch("image/*") },
            onCapturePhoto = ::capturePhoto,
            onFetchRelative = ::fetchRelative,
            onFetchDependent = ::fetchDependent,
            onDependentRelationChanged = ::changeDependentRelation,
            onDependentIdChanged = ::changeDependentId,
            onSubmit = ::submit,
            onFlash = ::flash,
            options = ::options,
            displayChoice = ::displayChoice,
            onBilingualTextChanged = ::updateBilingualName,
            onBilingualCounterpartChanged = ::updateBilingualCounterpart
        )
    )
}
