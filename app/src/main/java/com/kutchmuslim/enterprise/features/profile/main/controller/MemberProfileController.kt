package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import java.util.Calendar

/** Shared edit transaction coordinator. No composable rendering or Firebase SDK calls. */
internal class MemberProfileController(
    verifiedUid: String,
    context: Context,
    conversionScope: CoroutineScope,
    selectedTabState: MutableIntState,
    selectedSpecialState: MutableState<String>,
    specializedPageState: MutableState<Boolean>,
    languageState: State<String>,
    val cachedReadOnly: Boolean = false
) : MemberProfileState(verifiedUid, context, conversionScope, selectedTabState,
    selectedSpecialState, specializedPageState, languageState) {
    fun openSpecialized(type: String) {
        if ((!cachedReadOnly && !outboxReady) || type !in categories.map { it.id } || saving || pendingMainSave != null || quickSaving || !authenticated) return
        selectedTab = 3
        selectedSpecial = type
        specializedPageOpen = true
    }

    fun closeSpecialized() { specializedPageOpen = false }

    fun label(en: String, guText: String): String =
        if (gu) guText else en

    val authenticated: Boolean get() =
        MemberProfileRepository.currentUid() == verifiedUid

    fun field(key: String): String =
        if (editing) {
            draft[key] ?: profile.str(key)
        } else {
            profile.str(key)
        }

    fun change(key: String, value: String) {
        val previous = field(key)
        draft[key] = value
        if (key == "taluka" && previous != value) {
            draft["cityVillage"] = ""
            draft.remove("other.cityVillage")
        }
        if (key == "gender") {
            draft["maritalStatus"] = ""
        }
    }

    fun updateBilingualDraft(key: String, value: String, kind: String) {
        conversionJobs.remove(key)?.cancel()
        val state = BilingualText.fromInput(value)
        bilingualDraft[key] = state
        if (state.originalText.length < 2 || state.sourceLanguage !in setOf("en", "gu")) return
        conversionJobs[key] = conversionScope.launch {
            delay(650)
            val suggestion = conversionRepository.suggest(state.originalText, kind)
            if (bilingualDraft[key] == state) {
                bilingualDraft[key] = if (suggestion == null)
                    state.copy(counterpartStatus = "unavailable")
                else state.withSuggestion(suggestion)
            }
        }
    }

    fun updateCounterpart(key: String, value: String) {
        conversionJobs.remove(key)?.cancel()
        val current = bilingualDraft[key] ?: return
        bilingualDraft[key] = current.withManualCounterpart(value)
    }

    suspend fun photoFromStorage() {
        if (!authenticated || profile.isEmpty()) return
        val generation = ++photoGeneration
        val path = primaryProfilePhotoPath(verifiedUid, profile.str("profilePhotoPath"))
        val cached = withContext(Dispatchers.IO) {
            runCatching { readProfilePhotoCache(context, verifiedUid, path) }.getOrNull()
        }
        if (!authenticated || generation != photoGeneration) return
        avatar = if (cachedReadOnly) cached?.takeIf {
            com.kutchmuslim.enterprise.app.startup.OfflineHomeLease.permitsSnapshot(
                com.kutchmuslim.enterprise.app.startup.OfflineHomeLeaseStore(context).hasGrant(verifiedUid), it.savedAt)
        }?.bitmap else cached?.bitmap
        if (cachedReadOnly || fromCache || cached?.fresh == true) return
        val startedAt = System.currentTimeMillis()
        MemberProfileRepository.readPhoto(verifiedUid, path) { bytes ->
            if (bytes == null || !authenticated || generation != photoGeneration) return@readPhoto
            conversionScope.launch {
                val decoded = withContext(Dispatchers.IO) { runCatching { decodeProfileThumbnail(bytes) }.getOrNull() }
                if (!authenticated || generation != photoGeneration || decoded == null) return@launch
                avatar = decoded
                // Do not let an old download overwrite a newer cached upload.
                withContext(Dispatchers.IO) {
                    runCatching { writeProfilePhotoCache(context, verifiedUid, bytes, startedAt, path) {
                        generation == photoGeneration && MemberProfileRepository.currentUid() == verifiedUid
                    } }
                }
            }
        }
    }

    fun savePhoto(bytes: ByteArray) {
        if (cachedReadOnly || !outboxReady || !authenticated || uploadingPhoto || saving || pendingMainSave != null || quickSaving || editing || photoLoading) return
        val revision = MemberProfileRepository.revisionMillis(profile["updatedAt"]) ?: run {
            message = label("Load Profile online once before saving a photo.", "ફોટો સાચવતાં પહેલાં પ્રોફાઇલ ઓનલાઇન લોડ કરો."); return
        }
        val baseline = MainProfileEditBaseline.capture(profile, revision)
        uploadingPhoto = true
        conversionScope.launch {
            try {
                val encoded = withContext(Dispatchers.IO) {
                    boundedProfilePhoto(bytes)?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }
                }
                if (!authenticated) return@launch
                if (encoded == null) {
                    message = label("Could not prepare the photo.", "ફોટો તૈયાર થઈ શક્યો નથી."); return@launch
                }
                if (!baseline.matches(profile, MemberProfileRepository.revisionMillis(profile["updatedAt"]))) {
                    message = label("Profile changed. Choose the photo again.", "પ્રોફાઇલ બદલાઈ છે. ફોટો ફરી પસંદ કરો."); return@launch
                }
                enqueueProfileSave(PendingMainProfileSave(baseline, mapOf("profilePhotoJpeg" to encoded, "jobsPhotoDisclosureVersion" to 1, "matrimonialPhotoDisclosureVersion" to 1, "bloodPhotoDisclosureVersion" to 1), emptyMap(), emptyList(), emptyList()))
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = label("Could not prepare the photo.", "ફોટો તૈયાર થઈ શક્યો નથી.") }
            finally { uploadingPhoto = false }
        }
    }

    fun beginEdit() {
        if (selectedTab == 3 && specializedPageOpen && selectedSpecial in setOf("career", "matrimonial") && selectedSpecial !in specialDocuments) return
        if (cachedReadOnly || !outboxReady || editing || saving || pendingMainSave != null || quickSaving || uploadingPhoto || loading || error != null ||
            !authenticated || profile.isEmpty()) return
        editBaseline = MainProfileEditBaseline.capture(
            profile, MemberProfileRepository.revisionMillis(profile["updatedAt"])
        )
        conversionJobs.values.forEach { it.cancel() }
        conversionJobs.clear()
        bilingualDraft.clear()
        for (key in ProfileBilingualFields.main.keys) {
            bilingualDraft["main.$key"] = BilingualText.fromDocument(profile, key)
        }
        for ((type, saved) in specialDocuments) {
            for (key in ProfileBilingualFields.specialized[type].orEmpty().keys) {
                bilingualDraft["special.$type.$key"] = BilingualText.fromDocument(saved, key)
            }
        }
        draft.clear()

        listOf(
            "name", "surname", "dob", "mobile",
            "gender", "bloodGroup", "maritalStatus",
            "hasDisability", "disabilityType",
            "disabilityPercentage",
            "interestedInMarriage",
            "lookingForJob",
            "contactForBloodDonation",
            "lastBloodDonationDate",
            "showPhotoInMatrimonial",
            "fatherName", "fatherSurname",
            "fatherAadhaar", "fatherMobile",
            "isFatherAlive",
            "motherName", "motherAadhaar",
            "isMotherAlive",
            "husbandName", "husbandSurname",
            "husbandAadhaar",
            "brotherName", "brotherMobile",
            "samaj", "taluka", "cityVillage",
            "education", "islamicQualification",
            "occupation", "monthlyIncome"
        ).forEach {
            draft[it] = profile.str(it)
        }

        dependentDraft.clear()
        dependentDraft.addAll(getDependents(profile))
        specialDraft.clear()
        modifiedSpecial.clear()
        structuredDraft.clear()
        editing = true
        message = null
    }

    fun cancelEdit() {
        if (saving || loadingDependentId != null) return
        editBaseline = null
        conversionJobs.values.forEach { it.cancel() }
        conversionJobs.clear()
        bilingualDraft.clear()
        editing = false
        draft.clear()
        dependentDraft.clear()
        specialDraft.clear()
        modifiedSpecial.clear()
        structuredDraft.clear()
        message = null
    }

    val age: Int? get() = currentAge(field("dob"))
    val gender: String get() = field("gender")
    val bloodGroup: String get() = field("bloodGroup")
    val maritalStatus: String get() = field("maritalStatus")

    val canShowMarriage: Boolean get() = marriageApplicable(
        age, gender, maritalStatus
    )
    val canShowJobs: Boolean get() = (age ?: -1) >= 18
    val canShowBlood: Boolean get() = donorApplicable(
        age, gender, bloodGroup
    )

    val nextBloodDate: Calendar? get() = nextPossibleDonation(
        field("lastBloodDonationDate"),
        gender
    )

    fun quickValue(key: String): String = if (pendingMainSave?.main?.get("quickPreferenceKey") == key)
        pendingMainSave?.main?.get("quickPreferenceValue") as? String ?: profile.str(key)
        else quickQueue.value(key, profile.str(key))
    fun quickPending(key: String): Boolean = pendingMainSave?.main?.get("quickPreferenceKey") == key || key in quickQueue.pending

    fun quickSet(key: String, value: String) {
        if (cachedReadOnly || !outboxReady || saving || pendingMainSave != null || uploadingPhoto || editing || loading || error != null) return
        if (!authenticated || !conversionScope.isActive) return
        val revision = MemberProfileRepository.revisionMillis(profile["updatedAt"]) ?: run {
            message = label("Load Profile online once before saving preferences.", "પસંદગી સાચવતાં પહેલાં પ્રોફાઇલ ઓનલાઇન લોડ કરો."); return
        }
        val informedBloodYes = key == "contactForBloodDonation" && value == "Yes"
        if (QuickPreferenceSaveContract.payload(key, value, revision) == null || (value == profile.str(key) && !informedBloodYes)) return
        quickQueue = quickQueue.enqueue(key, value, profile.str(key))
        enqueueProfileSave(PendingMainProfileSave(MainProfileEditBaseline.capture(profile, revision),
            mapOf<String, Any>("quickPreferenceKey" to key, "quickPreferenceValue" to value) + (if (informedBloodYes) mapOf("bloodPhotoDisclosureVersion" to 1) else emptyMap()), emptyMap(), emptyList(), emptyList())) {
            clearQuickPreferences()
        }
    }

    fun reconcileQuickPreferences() { /* durable worker acknowledgement controls the pending slot */ }

    fun clearQuickPreferences(notice: String? = null) {
        quickQueue = QuickPreferenceQueue()
        if (notice != null) message = notice
    }

    val categories: List<SpecialCategory> get() = specialCategories.filter { category ->
        (category.id == "career" && (currentAge(profile.str("dob")) ?: -1) >= 18) ||
            RapidProfileLogic.enabled(category.id) { profile.str(it) }
    }

    fun dependentContext(): Map<String, Any?> = profile.toMutableMap().apply {
        draft.forEach { (key, value) -> this[key] = value }
        val savedBilingual = (profile["bilingualFields"] as? Map<*, *>).orEmpty().toMutableMap()
        bilingualDraft.filterKeys { it.startsWith("main.") }.forEach { (key, value) ->
            savedBilingual[key.removePrefix("main.")] = value.toPayload()
        }
        this["bilingualFields"] = savedBilingual
    }

    fun changeDependentRelation(index: Int, relation: String) {
        if (!editing || saving || loadingDependentId != null || index !in dependentDraft.indices) return
        val data = dependentContext()
        if (MemberProfileDependentLogic.options(data).none { it.id == relation }) return
        val local = MemberProfileDependentLogic.local(data, relation)
        val next = local ?: Dependent(relation = relation,
            surname = if (MemberProfileDependentLogic.inheritsSurname(relation)) data.str("surname") else "")
        val duplicate = next.memberId.isNotBlank() && (next.memberId == data.str("memberId") ||
            dependentDraft.withIndex().any { it.index != index && it.value.memberId == next.memberId })
        dependentDraft[index] = if (duplicate) next.copy(memberId = "") else next
        if (duplicate) message = label("This Member ID is already used", "આ સભ્ય ID પહેલેથી વપરાયેલ છે")
    }

    fun changeDependentId(index: Int, id: String) {
        if (!editing || saving || loadingDependentId != null) return
        val old = dependentDraft.getOrNull(index) ?: return
        if (old.memberId == id) return
        val local = MemberProfileDependentLogic.local(dependentContext(), old.relation)
        val canUseLocal = local != null && (local.memberId.isBlank() || local.memberId == id)
        val next = if (canUseLocal) requireNotNull(local).copy(memberId = id) else Dependent(
            memberId = id, relation = old.relation,
            surname = if (MemberProfileDependentLogic.inheritsSurname(old.relation)) field("surname") else "")
        dependentDraft[index] = next
    }

    fun fetchDependent(index: Int, memberId: String) {
        if (!editing || !authenticated || saving || loadingDependentId != null) return
        val row = dependentDraft.getOrNull(index) ?: return
        val data = dependentContext()
        if (row.memberId != memberId || !MemberProfileDependentLogic.validReference(data, row, dependentDraft)) {
            message = label("Check the 8-digit Member ID and relationship", "8 અંકનો સભ્ય ID અને સંબંધ તપાસો")
            return
        }
        val local = MemberProfileDependentLogic.local(data, row.relation)
        if (local != null && local.memberId == memberId) {
            dependentDraft[index] = local.copy(memberId = memberId)
            message = label("Filled from Family Details", "પરિવારની વિગતોમાંથી ભરાયું")
            return
        }
        if (fromCache) { message = label("Offline: enter dependent details manually or connect to Fetch.", "ઓફલાઇન: આશ્રિતની વિગતો જાતે લખો અથવા મેળવવા જોડાઓ."); return }
        loadingDependentId = memberId
        val baseline = editBaseline
        conversionScope.launch {
            try {
                val match = MemberProfileRepository.lookupDependent(memberId, data.str("memberId"), row.relation)
                if (!authenticated || !editing || editBaseline !== baseline || dependentDraft.getOrNull(index) != row) return@launch
                if (!MemberProfileDependentLogic.validReference(dependentContext(), row, dependentDraft)) return@launch
                if (match == null) {
                    message = label("No member record found. Enter the name manually.", "સભ્યની નોંધ મળી નથી. નામ જાતે દાખલ કરો.")
                    return@launch
                }
                if (!MemberProfileDependentLogic.compatible(row.relation, match.gender, match.lifeStatus)) {
                    dependentDraft[index] = row.copy(name = "", givenName = "", surname = "", registered = false, givenDraft = null, surnameDraft = null)
                    message = label("Deceased member or incompatible relationship", "મૃત સભ્ય અથવા અમાન્ય સંબંધ")
                    return@launch
                }
                val surname = if (MemberProfileDependentLogic.inheritsSurname(row.relation)) field("surname") else match.surname
                val surnameDraft = if (MemberProfileDependentLogic.inheritsSurname(row.relation))
                    BilingualText.fromDocument(dependentContext(), "surname") else match.surnameDraft
                dependentDraft[index] = MemberProfileDependentLogic.withName(row.copy(
                    givenDraft = match.givenDraft, surnameDraft = surnameDraft), match.givenName, surname)
                message = if (match.source == "familyReference") label("Family reference found; identity not verified", "પરિવારની નોંધ મળી; ઓળખ ચકાસાયેલી નથી")
                    else label("Member details found", "સભ્યની વિગતો મળી")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (authenticated && editing && editBaseline === baseline && dependentDraft.getOrNull(index) == row) {
                    message = label("Lookup failed. Check the relationship or connection and retry.", "વિગતો મળી નથી. સંબંધ અથવા જોડાણ તપાસીને ફરી પ્રયત્ન કરો.")
                }
            } finally {
                if (loadingDependentId == memberId) loadingDependentId = null
            }
        }
    }
}
