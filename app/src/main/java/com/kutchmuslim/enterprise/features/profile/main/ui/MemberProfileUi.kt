package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Compose presentation, with actions delegated to the controller. */
@Composable
internal fun MemberProfileController.MemberProfileUi(
    onBack: () -> Unit,
    onHome: () -> Unit,
    onBrowseSpecialized: ((String) -> Unit)?,
    photoActions: MemberProfilePhotoActions
) {
    val scroll = rememberScrollState()
    val shown = remember(profile, pendingMainSave) { pendingProfileDisplay(profile, pendingMainSave) }
    val pendingPhoto = pendingMainSave?.main?.get("profilePhotoJpeg") as? String
    val localPhoto by produceState<android.graphics.Bitmap?>(null, pendingPhoto, verifiedUid) {
        value = null
        if (pendingPhoto != null && authenticated) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { decodeProfileThumbnail(android.util.Base64.decode(pendingPhoto, android.util.Base64.NO_WRAP)) }.getOrNull()
        }
    }
    fun shownField(key: String) = if (editing) field(key) else shown.str(key)

    LaunchedEffect(selectedTab, selectedSpecial, specializedPageOpen) {
        scroll.scrollTo(0)
    }

    // Field widgets render controller state; edits are delegated to the controller.
    @Composable
    fun Field(
        key: String,
        en: String,
        guLabel: String,
        number: Boolean = false,
        multiline: Boolean = false,
        limit: Int = 160
    ) {
        MainProfileTextFieldUi(
            key = key, title = label(en, guLabel), value = shownField(key),
            editing = editing, language = language, profile = shown,
            bilingualText = bilingualDraft["main.$key"],
            numeric = number, multiline = multiline, limit = limit,
            onChange = { next ->
                change(key, next)
                ProfileBilingualFields.mainSpec(key)?.let { spec ->
                    updateBilingualDraft("main.$key", next, spec.first)
                }
            },
            onCounterpartChange = { next -> updateCounterpart("main.$key", next) }
        )
    }

    @Composable
    fun Select(
        key: String,
        en: String,
        guLabel: String,
        category: String = key,
        taluka: String = ""
    ) {
        val allowed = remember(category, age, gender, taluka) { options(category, age, gender, taluka) }
        if (key in profileCustomCatalogKeys) {
            val value = shownField(key)
            if (editing) {
                val customExisting = value.isNotBlank() && allowed.none { it.id == value || it.en == value } && allowed.any { it.id == "Other" }
                val selection = if (customExisting) "Other" else value
                SelectField(label(en, guLabel), selection, allowed, language) { next ->
                    if (next == "Other" && value != "Other") {
                        if (customExisting) {
                            draft["other.$key"] = value
                            bilingualDraft["catalog.$key"] = catalogBilingual(profile, key)
                        } else {
                            draft.remove("other.$key")
                            bilingualDraft.remove("catalog.$key")
                        }
                    }
                    change(key, next)
                }
                if (selection == "Other") {
                    val raw = draft["other.$key"] ?: if (customExisting) value else ""
                    val text = bilingualDraft["catalog.$key"] ?: if (customExisting) catalogBilingual(profile, key) else BilingualText.fromInput(raw)
                    BilingualProfileInput(label("Specify $en", "$guLabel લખો"), raw, text, language, false, 80,
                        { next -> draft["other.$key"] = next; change(key, "Other"); updateBilingualDraft("catalog.$key", next, "name") },
                        { next -> if (customExisting) { draft["other.$key"] = raw; change(key, "Other") }; bilingualDraft["catalog.$key"] = text; updateCounterpart("catalog.$key", next) })
                }
            } else {
                val displayed = allowed.firstOrNull { it.id == value || it.en == value }?.label(language)
                    ?: com.kutchmuslim.enterprise.features.registration.RegistrationDisplayCatalog.display(shown, key, language)
                MainProfileReadLine(label(en, guLabel), displayed)
            }
            return
        }
        MainProfileSelectFieldUi(
            title = label(en, guLabel),
            otherTitle = label("Specify $en", "$guLabel લખો"),
            selected = shownField(key),
            customOther = draft["other.$key"].orEmpty(),
            editing = editing, language = language,
            allowed = allowed,
            onSelected = { change(key, it) },
            onCustomOther = { draft["other.$key"] = it }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainProfilePalette.Canvas)
            .imePadding()
    ) {
        // Visual chrome is isolated from Firebase and coordinator state.
        MemberProfileTopBarUi(
            gu = gu,
            loading = loading,
            hasError = error != null,
            editing = editing,
            canEdit = !cachedReadOnly && outboxReady && !saving && pendingMainSave == null && !quickSaving && !uploadingPhoto &&
                (!(selectedTab == 3 && specializedPageOpen && selectedSpecial in setOf("career", "matrimonial")) || selectedSpecial in specialDocuments),
            onToggleEdit = { if (editing) cancelEdit() else beginEdit() },
            onBack = { if (saving) message = label("Saving in progress.", "સાચવણી ચાલુ છે.") else if (selectedTab == 3 && specializedPageOpen) closeSpecialized() else onBack() },
            title = if (selectedTab == 3 && specializedPageOpen) specializedPageTitle(selectedSpecial, gu) else null,
            onHome = { if (saving) message = label("Saving in progress.", "સાચવણી ચાલુ છે.") else onHome() }
        )

        if (loading) {
            Box(
                modifier = Modifier.weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Blue)
            }
        } else if (error != null) {
            Box(
                modifier = Modifier.weight(1f)
                    .fillMaxWidth()
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    error.orEmpty(),
                    color = ErrorRed
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(
                        horizontal = 14.dp,
                        vertical = 14.dp
                    ),
                verticalArrangement =
                    Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> MemberProfilePersonalTabUi(
                        gu = gu, editing = editing, age = age,
                        memberName = if (editing) "${field("name")} ${field("surname")}".trim()
                            else listOf("name", "surname").map {
                                BilingualText.fromDocument(shown, it).display(language)
                            }.filter { it.isNotBlank() }.joinToString(" "),
                        memberId = profile.str("memberId"),
                        avatar = if (pendingPhoto != null) localPhoto ?: avatar else avatar, uploadingPhoto = uploadingPhoto || photoLoading, fromCache = fromCache,
                        value = ::shownField,
                        onPhotoClick = {
                            if (!cachedReadOnly && !photoLoading && !uploadingPhoto && authenticated) {
                                if (!outboxReady || editing || saving || pendingMainSave != null || quickSaving) message = label(
                                    "Finish editing before changing the photo.",
                                    "ફોટો બદલતા પહેલાં સંપાદન પૂરું કરો.")
                                else photoPicker = true
                            }
                        },
                        quickPreferences = {
                            MemberProfileQuickPreferencesUi(
                            gu = gu, editing = editing, quickSaving = quickSaving,
                            canShowMarriage = canShowMarriage, canShowJobs = canShowJobs,
                            canShowBlood = canShowBlood,
                            bloodDonationIntervalDays = if (gender == "Male") 90 else 120,
                            showUnknownBloodGroup = (age ?: -1) in 18..65 &&
                                bloodGroup in listOf("Don't Know", "Unknown", ""),
                            showOverSixtyWarning = (age ?: -1) in 61..65,
                            onQuickSet = ::quickSet,
                            onOpenProfile = { openSpecialized(it) },
                            savedValue = { profile.str(it) },
                            displayValue = ::quickValue,
                            pending = ::quickPending,
                            canSave = !cachedReadOnly && authenticated && !editing && !saving && pendingMainSave == null && !uploadingPhoto,
                            canChooseProfession = (age ?: -1) >= 18
                        )
                        },
                        renderField = { key, en, guLabel, number, multiline, limit ->
                            Field(key, en, guLabel, number, multiline, limit)
                        },
                        renderSelect = { key, en, guLabel, category, taluka ->
                            Select(key, en, guLabel, category, taluka)
                        }
                    )

                    1 -> MemberProfileFamilyTabUi(
                        gu = gu, gender = gender, maritalStatus = maritalStatus,
                        editing = editing,
                        dependents = if (editing) dependentDraft.toList() else getDependents(profile),
                        loadingDependentId = loadingDependentId,
                        relationOptions = MemberProfileDependentLogic.options(dependentContext()),
                        canAddDependent = MemberProfileDependentLogic.eligible(dependentContext()),
                        memberSurname = field("surname"),
                        displayValue = { key ->
                            if (key == "wifeName" || key == "wifeSurname") {
                                BilingualText.fromDocument(profile, key).display(language)
                            } else if (editing || ProfileBilingualFields.mainSpec(key) == null) field(key)
                            else BilingualText.fromDocument(profile, key).display(language)
                        },
                        onDependentRelationChange = ::changeDependentRelation,
                        onDependentIdChange = ::changeDependentId,
                        onDependentChange = { index, value -> if (!saving && loadingDependentId == null && index in dependentDraft.indices) dependentDraft[index] = value },
                        onDependentFetch = ::fetchDependent,
                        onDependentRemove = { index -> if (!saving && loadingDependentId == null && index in dependentDraft.indices) dependentDraft.removeAt(index) },
                        onAddDependent = { if (!saving && loadingDependentId == null && dependentDraft.size < 20) dependentDraft.add(Dependent()) },
                        renderField = { key, en, guLabel, number, multiline, limit ->
                            Field(key, en, guLabel, number, multiline, limit)
                        },
                        renderSelect = { key, en, guLabel, category, taluka ->
                            Select(key, en, guLabel, category, taluka)
                        },
                        renderSpouseCorrection = { role, id ->
                            SpouseCorrectionUi(role, id)
                        },
                        renderParentCorrection = { role, id ->
                            SpouseCorrectionUi(role, id)
                        }
                    )

                    2 -> MemberProfileEducationTabUi(
                        gu = gu, age = age,
                        renderSelect = { key, en, guLabel, category, taluka ->
                            Select(key, en, guLabel, category, taluka)
                        }
                    )

                    3 -> if (cachedReadOnly && specializedPageOpen && (selectedSpecial == "blood" || (selectedSpecial == specialCacheMissing && selectedSpecial !in specialDocuments))) {
                        Text(label("No saved details. Connect once to load this profile.", "સંગ્રહિત વિગતો નથી. એકવાર ઇન્ટરનેટ જોડો."))
                    } else if (specializedPageOpen) {
                        SpecializedProfilePage(selectedSpecial, onBrowseSpecialized)
                    } else {
                        SpecializedProfilesMenuUi(gu, categories, ::openSpecialized)
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }

        // The pending banner owns failure feedback; do not also display a stale waiting message.
        if (message != null && !(pendingMainSave != null && pendingSaveIssue != null)) {
            Text(
                message.orEmpty(),
                modifier = Modifier.padding(
                    horizontal = 13.dp,
                    vertical = 5.dp
                ),
                color = when {
                    pendingSaveIssue != null -> ErrorRed
                    pendingMainSave != null -> androidx.compose.ui.graphics.Color(0xFFB45309)
                    quickSaving -> Blue
                    message in setOf("Profile updated successfully", "પ્રોફાઇલ સફળતાપૂર્વક અપડેટ થઈ", "Filled from Family Details", "પરિવારની વિગતોમાંથી ભરાયું") -> Green
                    message in setOf("No changes to save", "સાચવવા માટે કોઈ ફેરફાર નથી", "Saving in progress.", "સાચવણી ચાલુ છે.") -> Blue
                    else -> ErrorRed
                },
                fontSize = 12.sp
            )
        }

        if (pendingMainSave != null) {
            Surface(color = MainProfilePalette.Canvas) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(pendingSaveIssue ?: if (pendingWorkerRunning) label("Synchronizing…", "સિંક થઈ રહ્યું છે…") else label("Pending sync • saved on this device", "સિંક બાકી • આ ઉપકરણમાં સાચવ્યું"),
                        modifier = Modifier.weight(1f), color = if (pendingSaveIssue != null) ErrorRed else if (pendingWorkerRunning) Blue else androidx.compose.ui.graphics.Color(0xFFB45309), fontSize = 12.sp)
                    if (!pendingWorkerRunning) TextButton(enabled = !saving, onClick = ::retryPendingMainSave) { Text(label("Retry", "ફરી પ્રયાસ")) }
                    TextButton(enabled = !saving && !pendingWorkerRunning, onClick = ::cancelPendingMainSave) { Text(label("Discard", "રદ કરો")) }
                }
            }
        }
        // Save / Cancel and bottom navigation are pure presentation.
        if (editing && !loading && error == null) {
            MemberProfileEditActionsUi(
                gu = gu,
                saving = saving,
                onCancel = ::cancelEdit,
                onSave = ::saveAll
            )
        }

        if (!(selectedTab == 3 && specializedPageOpen)) {
            MemberProfileBottomNavigationUi(
                gu = gu,
                selectedTab = selectedTab,
                onSelect = { selectedTab = it; specializedPageOpen = false }
            )
        }
    }

    if (pickingDateFor != null) {
        val fieldName = pickingDateFor!!

        DateWheel(
            initialValue = field(fieldName),
            gu = gu,
            onCancel = {
                pickingDateFor = null
            },
            onConfirm = {
                if (!editing) {
                    beginEdit()
                }

                if (editing && !saving) draft[fieldName] = it
                pickingDateFor = null
            }
        )
    }

    if (photoPicker) {
        AlertDialog(
            onDismissRequest = {
                photoPicker = false
            },
            title = {
                Text(
                    label(
                        "Profile Photo",
                        "પ્રોફાઇલ ફોટો"
                    )
                )
            },
            text = {
                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    Text(label("If Looking for Job is Yes, your saved photo will be visible to eligible signed-in members in Jobs. Turn Looking for Job off to stop sharing. If Interested in Marriage is Yes, this photo will also be visible in Matrimonial. Turn off marriage interest to stop sharing. If Contact for Blood Donation is Yes, this photo is also shared in Emergency; turn that preference off to hide the listing.", "જો નોકરીની શોધ માટે હા પસંદ કરી હોય, તો સાચવેલો ફોટો નોકરી વિભાગમાં પાત્ર લૉગિન સભ્યોને દેખાશે. શેરિંગ બંધ કરવા નોકરીની શોધ માટે ના પસંદ કરો. લગ્નમાં રસ માટે હા હોય તો ફોટો લગ્ન વિભાગમાં પણ દેખાશે. શેરિંગ બંધ કરવા લગ્નમાં રસ માટે ના પસંદ કરો. રક્તદાન માટે સંપર્ક કરવા હા હોય તો ફોટો કટોકટી વિભાગમાં પણ દેખાશે; યાદી છુપાવવા ના પસંદ કરો."))
                    OutlinedButton(
                        onClick = {
                            photoPicker = false
                            photoActions.takePhoto()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            label(
                                "Take Photo",
                                "કેમેરાથી ફોટો લો"
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            photoPicker = false
                            photoActions.openGallery()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            label(
                                "Choose from Gallery",
                                "ગેલેરીમાંથી ફોટો પસંદ કરો"
                            )
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        photoPicker = false
                    }
                ) {
                    Text(
                        label("Cancel", "રદ કરો")
                    )
                }
            }
        )
    }

    photoEditor?.let { bitmap ->
        PhotoCropDialog(
            bitmap = bitmap,
            gu = gu,
            onCancel = {
                photoEditor = null
            },
            onSave = { bytes ->
                photoEditor = null
                savePhoto(bytes)
            }
        )
    }
}
