# KMC 2.0 — Feature Completion Pass 9

Baseline: Pass 8 complete source. Full replacement content for all changed source/config/test files. Do NOT deploy to production Firebase.

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt`

```kotlin

package com.kutchmuslim.enterprise.features.profile

import android.content.Context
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale


@Composable
fun KmcMemberProfileScreen(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onBrowseSpecialized: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val language = LocalKmcLanguage.current
    val gu = language == "gu"

    fun label(en: String, guText: String): String =
        if (gu) guText else en

    val auth = remember {
        FirebaseAuth.getInstance()
    }

    var profile by remember(verifiedUid) {
        mutableStateOf<Map<String, Any?>>(emptyMap())
    }
    var loading by remember(verifiedUid) {
        mutableStateOf(true)
    }
    var error by remember(verifiedUid) {
        mutableStateOf<String?>(null)
    }
    var fromCache by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var editing by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var saving by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var quickSaving by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var uploadingPhoto by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var message by remember(verifiedUid) {
        mutableStateOf<String?>(null)
    }

    var selectedTab by rememberSaveable(verifiedUid) {
        mutableIntStateOf(0)
    }
    var selectedSpecial by rememberSaveable(verifiedUid) {
        mutableStateOf("samajik")
    }

    val draft = remember(verifiedUid) {
        mutableStateMapOf<String, String>()
    }
    val dependentDraft = remember(verifiedUid) {
        mutableStateListOf<Dependent>()
    }

    val specialDocuments = remember(verifiedUid) {
        mutableStateMapOf<String, Map<String, Any?>>()
    }
    var specialReloadNonce by remember(verifiedUid) { mutableIntStateOf(0) }
    val specialDraft = remember(verifiedUid) {
        mutableStateMapOf<String, String>()
    }
    val modifiedSpecial = remember(verifiedUid) {
        mutableStateMapOf<String, Boolean>()
    }
    val structuredDraft = remember(verifiedUid) {
        mutableStateMapOf<String, List<Map<String, String>>>()
    }
    val bilingualDraft = remember(verifiedUid) { mutableStateMapOf<String, BilingualText>() }
    val conversionJobs = remember(verifiedUid) { mutableMapOf<String, Job>() }
    val conversionScope = rememberCoroutineScope()
    val conversionRepository = remember { BilingualConversionRepository() }
    var publishingMatrimonial by remember(verifiedUid) { mutableStateOf(false) }

    var avatar by remember(verifiedUid) {
        mutableStateOf<Bitmap?>(
            runCatching {
                val file = photoCache(
                    context, verifiedUid
                )
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.path)
                } else null
            }.getOrNull()
        )
    }

    var photoPicker by remember(verifiedUid) {
        mutableStateOf(false)
    }
    var photoEditor by remember(verifiedUid) {
        mutableStateOf<Bitmap?>(null)
    }
    var cameraFile by remember(verifiedUid) {
        mutableStateOf<File?>(null)
    }
    var pickingDateFor by remember(verifiedUid) {
        mutableStateOf<String?>(null)
    }
    var loadingDependentId by remember(verifiedUid) {
        mutableStateOf<String?>(null)
    }

    val authenticated =
        auth.currentUser?.uid == verifiedUid

    fun field(key: String): String =
        if (editing) {
            draft[key] ?: profile.str(key)
        } else {
            profile.str(key)
        }

    fun change(key: String, value: String) {
        draft[key] = value
        if (key == "taluka") {
            draft["cityVillage"] = ""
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

    fun photoFromStorage() {
        if (!authenticated) return
        MemberProfileRepository.readPhoto(verifiedUid) { bytes ->
            if (bytes != null && auth.currentUser?.uid == verifiedUid) {
                avatar = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                runCatching { photoCache(context, verifiedUid).writeBytes(bytes) }
            }
        }
    }

    DisposableEffect(verifiedUid, authenticated, gu) {
        if (!authenticated) {
            profile = emptyMap()
            loading = false
            error = label("Please sign in again", "ફરી લૉગિન કરો")
            onDispose { }
        } else {
            var active = true
            val registration = MemberProfileRepository.observe(verifiedUid) { event ->
                if (!active || auth.currentUser?.uid != verifiedUid) return@observe
                loading = false
                when (event) {
                    MemberProfileRepository.ProfileEvent.Failed -> {
                        error = label("Unable to load profile", "પ્રોફાઇલ લોડ થઈ નથી")
                    }
                    MemberProfileRepository.ProfileEvent.Missing -> {
                        profile = emptyMap()
                        error = label("Member profile not found", "સભ્ય પ્રોફાઇલ મળી નથી")
                    }
                    is MemberProfileRepository.ProfileEvent.Content -> {
                        val saved = event.values
                        val signedIn = auth.currentUser
                        if (!MemberProfileIdentity.matches(
                                profileMemberId = saved["memberId"] as? String,
                                profileMobile = saved["mobile"] as? String,
                                expectedUid = verifiedUid,
                                signedInUid = signedIn?.uid,
                                signedInEmail = signedIn?.email,
                                signedInPhoneNumber = signedIn?.phoneNumber
                            )) {
                            profile = emptyMap()
                            error = label("Member identity mismatch", "સભ્ય ઓળખ મેળ ખાતી નથી")
                        } else {
                            profile = saved
                            fromCache = event.fromCache
                            error = null
                        }
                    }
                }
            }
            photoFromStorage()
            onDispose { active = false; registration.remove() }
        }
    }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            photoEditor = runCatching {
                decodeImage(context, uri)
            }.getOrNull()
            if (photoEditor == null) {
                message = label(
                    "Could not open photo",
                    "ફોટો ખોલી શકાયો નથી"
                )
            }
        }
    }

    val camera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { captured ->
        val file = cameraFile

        if (captured && file != null) {
            photoEditor = runCatching {
                decodeImage(
                    context, Uri.fromFile(file)
                )
            }.getOrNull()
        }

        file?.delete()
        cameraFile = null
    }

    fun takePhoto() {
        runCatching {
            val folder = File(
                context.cacheDir,
                "registration_camera"
            ).apply { mkdirs() }

            val file = File.createTempFile(
                "profile_", ".jpg", folder
            )
            cameraFile = file

            camera.launch(
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            )
        }.onFailure {
            cameraFile?.delete()
            cameraFile = null
            message = label(
                "Could not open camera",
                "કેમેરો ખોલી શકાયો નથી"
            )
        }
    }

    fun savePhoto(bytes: ByteArray) {
        if (!authenticated || uploadingPhoto) return
        uploadingPhoto = true
        MemberProfileRepository.savePhoto(verifiedUid, bytes) finish@{ outcome ->
            if (auth.currentUser?.uid != verifiedUid) return@finish
            uploadingPhoto = false
            when (outcome) {
                MemberProfileRepository.PhotoSaveOutcome.SAVED -> {
                    avatar = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    runCatching { photoCache(context, verifiedUid).writeBytes(bytes) }
                    message = label("Photo saved", "ફોટો સાચવાયો")
                }
                MemberProfileRepository.PhotoSaveOutcome.PROFILE_UPDATE_FAILED ->
                    message = label("Photo uploaded; profile update failed",
                        "ફોટો અપલોડ થયો; પ્રોફાઇલ અપડેટ થઈ નથી")
                MemberProfileRepository.PhotoSaveOutcome.URL_UNAVAILABLE ->
                    message = label("Photo URL unavailable", "ફોટોની લિંક મળી નથી")
                MemberProfileRepository.PhotoSaveOutcome.UPLOAD_FAILED ->
                    message = label("Photo upload failed", "ફોટો અપલોડ થયો નથી")
            }
        }
    }

        fun beginEdit() {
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
            "disabilityPercentage", "isNRI",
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
            "occupation", "monthlyIncome",
            "bio", "samajikPosition",
            "politicalPosition"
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

    val age = currentAge(field("dob"))
    val gender = field("gender")
    val bloodGroup = field("bloodGroup")
    val maritalStatus = field("maritalStatus")

    val canShowMarriage = marriageApplicable(
        age, gender, maritalStatus
    )
    val canShowJobs = (age ?: -1) >= 18
    val canShowBlood = donorApplicable(
        age, gender, bloodGroup
    )

    val nextBloodDate = nextPossibleDonation(
        field("lastBloodDonationDate"),
        gender
    )

    fun quickSet(
        key: String,
        value: String
    ) {
        if (saving || quickSaving) return

        if (editing) {
            change(key, value)
            return
        }

        if (!authenticated) {
            message = label(
                "Sign in again",
                "ફરી લૉગિન કરો"
            )
            return
        }

        quickSaving = true
        message = null

        // Staging-only server endpoint validates member eligibility and ownership.
        MemberProfileRepository.saveQuickPreference(key, value) { success ->
            if (auth.currentUser?.uid != verifiedUid) return@saveQuickPreference
            quickSaving = false
            if (success) {
                profile = profile.toMutableMap().apply { put(key, value) }
                message = label("Preference saved", "પસંદગી સાચવાઈ")
            } else {
                message = label("Could not save preference", "પસંદગી સાચવી શકાયી નથી")
            }
        }
    }

        val categories = buildList {
        if ((age ?: -1) >= 18) {
            add(specialCategories[0])
        }

        if (canShowMarriage &&
            field("interestedInMarriage") == "Yes"
        ) {
            add(specialCategories[1])
        }

        add(specialCategories[2])

        val profession = field("occupation").lowercase(
            Locale.ROOT
        )
        val education = field("education").lowercase(
            Locale.ROOT
        )

        if (
            profession.contains("doctor") ||
            profession.contains("medical") ||
            education.contains("mbbs") ||
            specialDocuments.containsKey("doctor")
        ) add(specialCategories[3])

        if (
            profession.contains("law") ||
            profession.contains("advocate") ||
            education.contains("llb") ||
            specialDocuments.containsKey("lawyer")
        ) add(specialCategories[4])

        if ((age ?: -1) >= 18 ||
            field("politicalPosition").isNotBlank()
        ) add(specialCategories[5])

        add(specialCategories[6])
    }

    LaunchedEffect(categories.map { it.id }) {
        if (categories.none {
                it.id == selectedSpecial
            }
        ) {
            selectedSpecial = categories.first().id
        }
    }

    DisposableEffect(verifiedUid, selectedSpecial, authenticated, specialReloadNonce) {
        var active = true
        val requestedType = selectedSpecial
        if (authenticated && requestedType !in specialDocuments) {
            MemberProfileRepository.readSpecialized(verifiedUid, requestedType) { result ->
                if (!active || auth.currentUser?.uid != verifiedUid) return@readSpecialized
                if (result != null) {
                    // Never write to a different tab if the user switched mid-request.
                    specialDocuments[requestedType] = result
                } else {
                    message = label(
                        "Unable to load specialized details. Tap Retry.",
                        "વિશિષ્ટ વિગતો લોડ થઈ નથી. ફરી પ્રયત્ન કરો."
                    )
                }
            }
        }
        onDispose { active = false }
    }

        fun fetchDependent(
        index: Int,
        memberId: String
    ) {
        if (!Regex("^[0-9]{8}$").matches(memberId)) {
            message = label(
                "Enter an 8-digit Member ID",
                "૮ અંકનો સભ્ય ID દાખલ કરો"
            )
            return
        }

        if (memberId == profile.str("memberId")) {
            message = label(
                "You cannot be your own dependent",
                "પોતે પોતાના આશ્રિત હોઈ શકતા નથી"
            )
            return
        }

        loadingDependentId = memberId

        // Backend exposes only explicitly consented, active adult projections.
        MemberProfileRepository.lookupMember(memberId) { response ->
            if (auth.currentUser?.uid != verifiedUid) return@lookupMember
            if (loadingDependentId == memberId) loadingDependentId = null
            if (dependentDraft.getOrNull(index)?.memberId != memberId) return@lookupMember
            val match = response?.get("member") as? Map<*, *>
            val returnedId = match?.get("memberId") as? String
            val fullName = match?.get("fullName") as? String
            if (returnedId == memberId && !fullName.isNullOrBlank()) {
                val old = dependentDraft[index]
                dependentDraft[index] = old.copy(name = fullName, registered = true)
            } else {
                message = label(
                    "Member details unavailable. Enter the name manually.",
                    "સભ્યની વિગતો ઉપલબ્ધ નથી. નામ જાતે દાખલ કરો."
                )
            }
        }
    }

        fun saveAll() {
        if (!authenticated || saving) return

        val birth = field("dob")
        val currentAge = currentAge(birth)
        val mobile = field("mobile")
        val donationDate = field("lastBloodDonationDate")
        val canDonate = donorApplicable(currentAge, field("gender"), field("bloodGroup"))

        val entered = profile.toMutableMap().apply {
            draft.forEach { (key, value) -> this[key] = value }
        }
        validateMainProfileDraft(entered, dependentDraft.toList())?.let { issue ->
            selectedTab = issue.tab
            message = label(issue.en, issue.gu)
            return
        }
        // The validator above rejects unknown/invalid ages.
        val verifiedAge = requireNotNull(currentAge)

        val marriageAllowed = marriageApplicable(
            verifiedAge,
            field("gender"),
            field("maritalStatus")
        )

        val donorStatus = if (canDonate) {
            field("contactForBloodDonation")
        } else {
            "No"
        }

        val nextDate = if (
            donorStatus == "Yes" &&
            donationDate.isNotBlank()
        ) {
            nextPossibleDonation(
                donationDate,
                field("gender")
            )?.let(::printDate).orEmpty()
        } else {
            ""
        }

        val modifiedTypesForSave = modifiedSpecial
            .filterValues { it }.keys.toList()
        val memberForSpecial = profile.toMutableMap().apply {
            draft.forEach { (key, value) -> this[key] = value }
        }
        for (type in modifiedTypesForSave) {
            val savedSpecial = specialDocuments[type]
            if (savedSpecial == null) {
                selectedTab = 3
                selectedSpecial = type
                message = label("Specialized profile is not loaded. Retry first.",
                    "વિશિષ્ટ પ્રોફાઇલ લોડ થઈ નથી. ફરી પ્રયત્ન કરો.")
                return
            }
            val issue = validateSpecialized(type, memberForSpecial, savedSpecial, specialDraft)
                ?: validateStructuredSpecial(
                    type, memberForSpecial,
                    sanitizedSpecialValues(type, memberForSpecial, savedSpecial, specialDraft),
                    savedSpecial, structuredDraft
                )
            if (issue != null) {
                selectedTab = 3
                selectedSpecial = type
                message = issue
                return
            }
        }

        val dependentIds = dependentDraft.map { it.memberId.trim() }
        val updated = mutableMapOf<String, Any>(
            "name" to field("name").trim(),
            "surname" to field("surname").trim(),
            "dob" to birth,
            "mobile" to mobile,
            "gender" to field("gender"),
            "bloodGroup" to field("bloodGroup"),
            "maritalStatus" to if (verifiedAge < 18)
                "Single" else field("maritalStatus"),
            "hasDisability" to field("hasDisability"),
            "disabilityType" to field("disabilityType"),
            "disabilityPercentage" to
                    field("disabilityPercentage"),
            "isNRI" to field("isNRI"),
            "interestedInMarriage" to if (
                marriageAllowed
            ) field("interestedInMarriage") else "No",
            "lookingForJob" to if (verifiedAge >= 18)
                field("lookingForJob") else "No",
            "contactForBloodDonation" to donorStatus,
            "lastBloodDonationDate" to donationDate,
            "nextWholeBloodDonationDate" to nextDate,
            "showPhotoInMatrimonial" to
                    field("showPhotoInMatrimonial"),
            "fatherName" to field("fatherName").trim(),
            "fatherSurname" to
                    field("fatherSurname").trim(),
            "fatherAadhaar" to field("fatherAadhaar"),
            "fatherMobile" to field("fatherMobile"),
            "isFatherAlive" to field("isFatherAlive"),
            "motherName" to field("motherName").trim(),
            "motherAadhaar" to field("motherAadhaar"),
            "isMotherAlive" to field("isMotherAlive"),
            "husbandName" to field("husbandName").trim(),
            "husbandSurname" to
                    field("husbandSurname").trim(),
            "husbandAadhaar" to field("husbandAadhaar"),
            "brotherName" to field("brotherName").trim(),
            "brotherMobile" to field("brotherMobile"),
            "samaj" to field("samaj").trim(),
            "taluka" to field("taluka"),
            "cityVillage" to field("cityVillage").trim(),
            "education" to if (verifiedAge < 3)
                "Not Applicable (Under 3)"
            else field("education"),
            "islamicQualification" to if (
                verifiedAge < 3
            ) "Not Applicable (Under 3)"
            else field("islamicQualification"),
            "occupation" to when {
                verifiedAge < 3 -> "Infant"
                verifiedAge < 18 -> "Student"
                else -> field("occupation")
            },
            "monthlyIncome" to if (verifiedAge < 18)
                "No Income"
            else field("monthlyIncome"),
            "bio" to field("bio").trim(),
            "samajikPosition" to
                    field("samajikPosition").trim(),
            "politicalPosition" to
                    field("politicalPosition").trim(),
            "dependentDetails" to dependentDraft.map {
                mapOf(
                    "memberId" to it.memberId.trim(),
                    "name" to it.name.trim(),
                    "relation" to it.relation.trim(),
                    "registered" to it.registered,
                    "linkStatus" to "pendingVerification"
                )
            },
            "dependentsPendingMemberIds" to dependentIds
        )

        // Server-owned fields, derived statistics and mobile/DOB cannot be
        // changed via ordinary Profile Save. These require verified workflows.
        if (field("mobile") != profile.str("mobile") ||
            field("dob") != profile.str("dob")) {
            selectedTab = 0
            message = label(
                "Mobile and date of birth need a separate verified change process.",
                "મોબાઇલ નંબર અને જન્મ તારીખ બદલવા અલગ ચકાસણી જરૂરી છે."
            )
            return
        }
        if (fromCache) {
            message = label(
                "Connect to the internet before saving your profile.",
                "પ્રોફાઇલ સાચવવા પહેલાં ઇન્ટરનેટથી જોડાઓ."
            )
            return
        }
        val editableKeys = setOf(
            "name", "surname", "gender", "bloodGroup", "maritalStatus",
            "hasDisability", "disabilityType", "disabilityPercentage", "isNRI",
            "interestedInMarriage", "lookingForJob", "contactForBloodDonation",
            "lastBloodDonationDate", "showPhotoInMatrimonial", "fatherName",
            "fatherSurname", "fatherAadhaar", "fatherMobile", "isFatherAlive",
            "motherName", "motherAadhaar", "isMotherAlive", "husbandName",
            "husbandSurname", "husbandAadhaar", "brotherName", "brotherMobile",
            "samaj", "taluka", "cityVillage", "education",
            "islamicQualification", "occupation", "monthlyIncome", "bio",
            "samajikPosition", "politicalPosition"
        )
        val changedMain = updated.filterKeys { it in editableKeys }
            .filter { (key, value) -> profile.str(key) != value.toString() }
            .toMutableMap<String, Any>()
        // Server controls actual relationship verification and derived IDs.
        if (dependentDraft.toList() != getDependents(profile)) {
            changedMain["dependentDetails"] = updated["dependentDetails"]!!
        }
        val bilingualMainChanges = ProfileBilingualFields.main.keys.mapNotNull { key ->
            val current = bilingualDraft["main.$key"] ?: return@mapNotNull null
            if (current.originalText != field(key).trim()) return@mapNotNull null
            val old = BilingualText.fromDocument(profile, key)
            if (current == old) null else key to current.toPayload()
        }.toMap()
        val invalidBilingual = bilingualDraft.any { (key, value) ->
            val parts = key.split(".")
            val target = if (parts.firstOrNull() == "main" && parts.size == 2) {
                ProfileBilingualFields.mainSpec(parts[1])
            } else if (parts.firstOrNull() == "special" && parts.size == 3) {
                ProfileBilingualFields.specializedSpec(parts[1], parts[2])
            } else null
            val previous = if (parts.firstOrNull() == "main" && parts.size == 2) {
                BilingualText.fromDocument(profile, parts[1])
            } else if (parts.firstOrNull() == "special" && parts.size == 3) {
                BilingualText.fromDocument(specialDocuments[parts[1]].orEmpty(), parts[2])
            } else null
            // Never block an unrelated Save because of historical unconverted content.
            target != null && value != previous && (value.originalText.length > target.second ||
                (value.counterpart.isNotBlank() &&
                    BilingualText.detectLanguage(value.counterpart) !=
                    (if (value.sourceLanguage == "en") "gu" else "en")))
        }
        if (invalidBilingual) {
            message = label("Check the translated spelling or text before saving.",
                "સાચવતા પહેલાં અનુવાદ અથવા જોડણી તપાસો.")
            return
        }
        val modifiedTypes = modifiedTypesForSave
        val specialUpdates = mutableListOf<Map<String, Any>>()
        modifiedTypes.forEach { type ->
            val normalized = sanitizedSpecialValues(
                type, memberForSpecial,
                specialDocuments[type].orEmpty(), specialDraft
            )
            val values = mutableMapOf<String, Any>()
            normalized.forEach { (key, value) -> values[key] = value }
            val translatedSpecial = ProfileBilingualFields.specialized[type].orEmpty().keys.mapNotNull { key ->
                val current = bilingualDraft["special.$type.$key"] ?: return@mapNotNull null
                if (current.originalText != normalized[key].orEmpty().trim()) return@mapNotNull null
                val old = BilingualText.fromDocument(specialDocuments[type].orEmpty(), key)
                if (current == old) null else key to current.toPayload()
            }.toMap()
            if (translatedSpecial.isNotEmpty()) values["bilingualFields"] = translatedSpecial
            if (type == "career") {
                values["educationRecords"] = recordsFor(
                    type, "educationRecords", specialDocuments[type].orEmpty(),
                    structuredDraft
                )
                values["employmentRecords"] = recordsFor(
                    type, "employmentRecords", specialDocuments[type].orEmpty(),
                    structuredDraft
                )
            }
            if (type == "matrimonial") {
                values["childrenDetails"] = if (
                    matrimonialChildrenRelevant(memberForSpecial) &&
                    normalized["hasChildren"] == "Yes"
                ) recordsFor(
                    type, "childrenDetails", specialDocuments[type].orEmpty(),
                    structuredDraft
                ) else emptyList<Map<String, String>>()
            }
            val specialRevision = (specialDocuments[type]?.get("updatedAt")
                as? com.google.firebase.Timestamp)?.toDate()?.time
            specialUpdates.add(mapOf(
                "type" to type,
                "values" to values,
                "revision" to specialRevision
            ))
        }
        if (changedMain.isEmpty() && specialUpdates.isEmpty() && bilingualMainChanges.isEmpty()) {
            editing = false
            message = label("No changes to save", "સાચવવા માટે કોઈ ફેરફાર નથી")
            return
        }
        saving = true
        message = null
        val revision = (profile["updatedAt"] as? com.google.firebase.Timestamp)
            ?.toDate()?.time
        // Backend transaction checks ownership, field allowlists, version,
        // eligibility and specialized profile publication restrictions.
        MemberProfileRepository.saveProfile(
            changedMain, bilingualMainChanges, specialUpdates, revision
        ) { success ->
            if (auth.currentUser?.uid != verifiedUid) return@saveProfile
            if (success) {
                saving = false
                editing = false
                draft.clear()
                conversionJobs.values.forEach { it.cancel() }
                conversionJobs.clear()
                bilingualDraft.clear()
                dependentDraft.clear()
                specialDraft.clear()
                modifiedSpecial.clear()
                structuredDraft.clear()
                modifiedTypes.forEach { specialDocuments.remove(it) }
                if (modifiedTypes.isNotEmpty()) specialReloadNonce++
                message = label(
                    "Profile updated successfully",
                    "પ્રોફાઇલ સફળતાપૂર્વક અપડેટ થઈ"
                )
            } else {
                saving = false
                // Do not disclose internal Firebase paths or private server errors.
                message = label(
                    "Unable to save. Check your entries or reload and try again.",
                    "સાચવી શકાયું નથી. વિગતો તપાસો અથવા ફરી લોડ કરીને પ્રયાસ કરો."
                )
            }
        }
    }

    fun setMatrimonialVisibility(publish: Boolean) {
        if (!authenticated || publishingMatrimonial || editing) return
        val saved = specialDocuments["matrimonial"] ?: return
        if (publish) {
            if (!marriageApplicable(currentAge(profile.str("dob")), profile.str("gender"),
                    profile.str("maritalStatus")) || profile.str("interestedInMarriage") != "Yes") {
                message = label("Enable Interested in Marriage in Personal first",
                    "સૌપ્રથમ Personal માં લગ્નની પસંદગી ચાલુ કરો")
                return
            }
            val consent = saved["photoConsent"]?.toString().orEmpty()
            if (consent !in listOf("Yes", "No")) {
                message = label("Choose Photo Consent: Yes or No, then save",
                    "ફોટાની સંમતિ હા અથવા ના પસંદ કરીને સાચવો")
                return
            }
            val issue = validateSpecialized("matrimonial", profile, saved,
                mapOf("matrimonial.listingRequest" to "Request Review"))
                ?: validateStructuredSpecial("matrimonial", profile,
                    sanitizedSpecialValues("matrimonial", profile, saved, emptyMap()),
                    saved, emptyMap())
            if (issue != null) {
                message = issue
                return
            }
        }
        publishingMatrimonial = true
        message = null
        val existingRevision = (saved["updatedAt"] as? com.google.firebase.Timestamp)
            ?.toDate()?.time
        // The server validates ownership, one-time activation, eligibility,
        // privacy consent and revision before changing directory visibility.
        MemberProfileRepository.changeMatrimonialVisibility(publish, existingRevision) { result ->
            if (auth.currentUser?.uid != verifiedUid) return@changeMatrimonialVisibility
            publishingMatrimonial = false
            if (result == null) {
                message = label("Unable to change visibility. Reload and retry.",
                    "સ્થિતિ બદલી શકાઈ નથી. ફરી લોડ કરીને પ્રયાસ કરો.")
            } else {
                val status = result["status"] as? String
                val millis = (result["updatedAtMillis"] as? Number)?.toLong()
                if (status in listOf("published", "hidden") && millis != null) {
                    specialDocuments["matrimonial"] = saved +
                        ("status" to status) +
                        ("updatedAt" to com.google.firebase.Timestamp(java.util.Date(millis)))
                    message = if (status == "published")
                        label("Matrimonial profile published", "લગ્ન પ્રોફાઇલ પ્રકાશિત થઈ")
                    else label("Matrimonial profile hidden", "લગ્ન પ્રોફાઇલ છુપાવાઈ")
                } else {
                    message = label("Please reload your profile", "કૃપા કરીને પ્રોફાઇલ ફરી લોડ કરો")
                    specialDocuments.remove("matrimonial")
                    specialReloadNonce++
                }
            }
        }
    }

    val scroll = rememberScrollState()

    LaunchedEffect(selectedTab, selectedSpecial) {
        scroll.scrollTo(0)
    }

    // State and Firebase actions stay here; text/select widgets live in MemberProfileFormUi.kt.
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
            key = key, title = label(en, guLabel), value = field(key),
            editing = editing, language = language, profile = profile,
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
        MainProfileSelectFieldUi(
            title = label(en, guLabel),
            otherTitle = label("Specify $en", "$guLabel લખો"),
            selected = field(key),
            customOther = draft["other.$key"].orEmpty(),
            editing = editing, language = language,
            allowed = options(category, age, gender, taluka),
            onSelected = { change(key, it) },
            onCustomOther = { draft["other.$key"] = it }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .imePadding()
    ) {
        // Visual chrome is isolated from Firebase and coordinator state.
        MemberProfileTopBarUi(
            gu = gu,
            loading = loading,
            hasError = error != null,
            editing = editing,
            canEdit = !saving && !quickSaving,
            onToggleEdit = { if (editing) cancelEdit() else beginEdit() },
            onBack = onBack,
            onHome = onHome
        )

        if (selectedTab == 3 && !loading && error == null) {
            MemberProfileSpecializedTabsUi(
                gu = gu,
                categories = categories,
                selectedId = selectedSpecial,
                onSelect = { selectedSpecial = it }
            )
        }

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
                        horizontal = 11.dp,
                        vertical = 10.dp
                    ),
                verticalArrangement =
                    Arrangement.spacedBy(11.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        // Photo only appears in Personal tab.
                        Section(label("Member Identity", "સભ્ય ઓળખ")) {
                            MemberProfileIdentityUi(
                                gu = gu,
                                name = if (editing) "${field("name")} ${field("surname")}".trim()
                                    else listOf("name", "surname").map {
                                        BilingualText.fromDocument(profile, it).display(language)
                                    }.filter { it.isNotBlank() }.joinToString(" "),
                                memberId = profile.str("memberId"),
                                avatar = avatar,
                                uploadingPhoto = uploadingPhoto,
                                cached = fromCache,
                                onPhotoClick = { photoPicker = true }
                            )
                        }

                        Section(
                            label(
                                "Personal Details",
                                "વ્યક્તિગત વિગતો"
                            )
                        ) {
                            Field("name", "Name", "નામ")
                            Field("surname", "Surname", "અટક")

                            // DOB is identity/statistics data; a separate
                            // verified correction workflow is required.
                            ReadLine(
                                label("Date of Birth", "જન્મ તારીખ"),
                                field("dob")
                            )

                            ReadLine(
                                label(
                                    "Current Age",
                                    "હાલની ઉંમર"
                                ),
                                age?.let {
                                    "$it ${label("years", "વર્ષ")}"
                                }.orEmpty()
                            )

                            // Phone ownership must be verified separately.
                            ReadLine(
                                label("Mobile Number", "મોબાઇલ નંબર"),
                                field("mobile")
                            )
                            if (editing) {
                                Text(
                                    label(
                                        "Mobile and birth-date changes require identity verification.",
                                        "મોબાઇલ અને જન્મ તારીખ બદલવા ઓળખ ચકાસણી જરૂરી છે."
                                    ),
                                    color = Muted,
                                    fontSize = 11.sp
                                )
                            }

                            Select("gender", "Gender", "લિંગ")
                            Select(
                                "bloodGroup",
                                "Blood Group",
                                "બ્લડ ગ્રુપ"
                            )

                            if ((age ?: -1) >= 18) {
                                Select(
                                    "maritalStatus",
                                    "Marital Status",
                                    "વૈવાહિક સ્થિતિ"
                                )
                            }

                            Select(
                                "hasDisability",
                                "Disability",
                                "દિવ્યાંગતા",
                                category = "yesNo"
                            )

                            if (field("hasDisability") == "Yes") {
                                Select(
                                    "disabilityType",
                                    "Disability Type",
                                    "દિવ્યાંગતાનો પ્રકાર"
                                )
                                Select(
                                    "disabilityPercentage",
                                    "Disability Percentage",
                                    "દિવ્યાંગતા ટકાવારી"
                                )
                            }

                            Select(
                                "isNRI",
                                "NRI Status",
                                "એન.આર.આઈ. સ્થિતિ",
                                category = "yesNo"
                            )

                            Select(
                                "taluka",
                                "Taluka",
                                "તાલુકો"
                            )
                            Select(
                                "cityVillage",
                                "City / Village",
                                "શહેર / ગામ",
                                taluka = field("taluka")
                            )
                        }

                        Section(
                            label("Privacy & Discovery", "ગોપનીયતા અને શોધ")
                        ) {
                            MemberPrivacyConsentCard(
                                uid = verifiedUid,
                                profile = profile,
                                gu = gu,
                                enabled = authenticated && !saving && !editing,
                                onMessage = { message = it }
                            )
                        }

                        Section(
                            label(
                                "Quick Preferences",
                                "ઝડપી પસંદગીઓ"
                            )
                        ) {
                            if (canShowMarriage) {
                                RapidPreference(
                                    title = label(
                                        "Interested in Marriage",
                                        "લગ્નમાં રસ છે"
                                    ),
                                    description = label(
                                        "Choose whether to participate in Matrimonial.",
                                        "લગ્ન પ્રોફાઇલમાં જોડાવા માટે પસંદ કરો."
                                    ),
                                    value = field(
                                        "interestedInMarriage"
                                    ),
                                    gu = gu,
                                    enabled = true,
                                    loading = quickSaving,
                                    onChange = {
                                        quickSet(
                                            "interestedInMarriage", it
                                        )
                                    }
                                )
                            }

                            if (canShowJobs) {
                                RapidPreference(
                                    title = label(
                                        "Looking for Job",
                                        "નોકરીની શોધમાં"
                                    ),
                                    description = label(
                                        "Available to every adult member aged 18+.",
                                        "દરેક ૧૮ વર્ષથી ઉપરના સભ્ય માટે."
                                    ),
                                    value = field("lookingForJob"),
                                    gu = gu,
                                    enabled = true,
                                    loading = quickSaving,
                                    onChange = {
                                        quickSet("lookingForJob", it)
                                    }
                                )
                            }

                            if (canShowBlood) {
                                RapidPreference(
                                    title = label(
                                        "Available for Blood Donation",
                                        "રક્તદાન માટે ઉપલબ્ધ"
                                    ),
                                    description = label(
                                        "Whole blood · ${
                                            if (gender == "Male") 90
                                            else 120
                                        }-day minimum interval",
                                        "સંપૂર્ણ રક્તદાન · ઓછામાં ઓછા ${
                                            if (gender == "Male") 90
                                            else 120
                                        } દિવસનો અંતર"
                                    ),
                                    value = field(
                                        "contactForBloodDonation"
                                    ),
                                    gu = gu,
                                    enabled = true,
                                    loading = quickSaving,
                                    onChange = {
                                        quickSet(
                                            "contactForBloodDonation",
                                            it
                                        )
                                    }
                                )

                                if (field(
                                        "contactForBloodDonation"
                                    ) == "Yes"
                                ) {
                                    Text(
                                        label(
                                            "Last Whole Blood Donation",
                                            "છેલ્લું સંપૂર્ણ રક્તદાન"
                                        ),
                                        color = Ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )

                                    if (editing) {
                                        DateEntry(
                                            label(
                                                "Last Donation Date",
                                                "છેલ્લા રક્તદાનની તારીખ"
                                            ),
                                            field(
                                                "lastBloodDonationDate"
                                            ),
                                            {
                                                change(
                                                    "lastBloodDonationDate",
                                                    it
                                                )
                                            },
                                            {
                                                pickingDateFor =
                                                    "lastBloodDonationDate"
                                            }
                                        )
                                    } else {
                                        ReadLine(
                                            label(
                                                "Last Donation Date",
                                                "છેલ્લા રક્તદાનની તારીખ"
                                            ),
                                            field(
                                                "lastBloodDonationDate"
                                            )
                                        )

                                        TextButton(
                                            onClick = { beginEdit() }
                                        ) {
                                            Text(
                                                label(
                                                    "✎ Add / Change Date",
                                                    "✎ તારીખ ઉમેરો / બદલો"
                                                ),
                                                color = Blue
                                            )
                                        }
                                    }

                                    if (nextBloodDate != null) {
                                        val intervalComplete =
                                            !nextBloodDate.after(
                                                Calendar.getInstance()
                                            )

                                        Surface(
                                            color = if (
                                                intervalComplete
                                            ) {
                                                Color(0xFFE9F6EF)
                                            } else {
                                                Color(0xFFFFF2E8)
                                            },
                                            shape =
                                                RoundedCornerShape(
                                                    12.dp
                                                )
                                        ) {
                                            Column(
                                                modifier =
                                                    Modifier.padding(12.dp),
                                                verticalArrangement =
                                                    Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    label(
                                                        "Next possible donation date: ${
                                                            printDate(nextBloodDate)
                                                        }",
                                                        "ફરી રક્તદાનની સંભવિત તારીખ: ${
                                                            printDate(nextBloodDate)
                                                        }"
                                                    ),
                                                    color = if (
                                                        intervalComplete
                                                    ) Green else ErrorRed,
                                                    fontWeight =
                                                        FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )

                                                Text(
                                                    if (intervalComplete) {
                                                        label(
                                                            "Minimum waiting interval completed.",
                                                            "ઓછામાં ઓછો રાહ જોવાનો સમય પૂર્ણ થયો છે."
                                                        )
                                                    } else {
                                                        label(
                                                            "Minimum waiting interval has not yet completed.",
                                                            "ઓછામાં ઓછો રાહ જોવાનો સમય હજી પૂર્ણ થયો નથી."
                                                        )
                                                    },
                                                    color = Ink,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            label(
                                                "Enter your last donation date to calculate the next possible date.",
                                                "ફરી રક્તદાનની તારીખ જાણવા છેલ્લી રક્તદાનની તારીખ દાખલ કરો."
                                            ),
                                            color = Muted,
                                            fontSize = 12.sp
                                        )
                                    }

                                    Text(
                                        label(
                                            "Medical screening, hemoglobin, weight and other health criteria must still be checked by the blood bank.",
                                            "રક્તદાન પહેલાં બ્લડ બેંક દ્વારા આરોગ્ય, હિમોગ્લોબિન, વજન અને અન્ય તપાસ જરૂરી છે."
                                        ),
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }
                            } else if (
                                (age ?: -1) >= 18 &&
                                (age ?: -1) <= 65 &&
                                bloodGroup in listOf(
                                    "Don't Know", "Unknown", ""
                                )
                            ) {
                                Text(
                                    label(
                                        "Select a known blood group to enable the blood-donation preference.",
                                        "રક્તદાનનો વિકલ્પ મેળવવા બ્લડ ગ્રુપ પસંદ કરો."
                                    ),
                                    color = Muted,
                                    fontSize = 12.sp
                                )
                            }

                            if ((age ?: -1) in 61..65) {
                                Text(
                                    label(
                                        "First-time donors over 60 require additional eligibility review.",
                                        "૬૦ વર્ષથી ઉપર પ્રથમ વખત રક્તદાન માટે વધારાની ચકાસણી જરૂરી છે."
                                    ),
                                    color = Muted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    1 -> {
                        Section(label("Father", "પિતા")) {
                            Field(
                                "fatherName",
                                "Father Name",
                                "પિતાનું નામ"
                            )
                            Field(
                                "fatherSurname",
                                "Father Surname",
                                "પિતાની અટક"
                            )
                            Field(
                                "fatherAadhaar",
                                "Father Member ID",
                                "પિતાનો સભ્ય ID",
                                number = true,
                                limit = 8
                            )
                            Select(
                                "isFatherAlive",
                                "Father Living",
                                "પિતા હયાત છે",
                                category = "yesNo"
                            )
                            Field(
                                "fatherMobile",
                                "Father Mobile",
                                "પિતાનો મોબાઇલ",
                                number = true,
                                limit = 10
                            )
                        }

                        Section(label("Mother", "માતા")) {
                            Field(
                                "motherName",
                                "Mother Name",
                                "માતાનું નામ"
                            )
                            Field(
                                "motherAadhaar",
                                "Mother Member ID",
                                "માતાનો સભ્ય ID",
                                number = true,
                                limit = 8
                            )
                            Select(
                                "isMotherAlive",
                                "Mother Living",
                                "માતા હયાત છે",
                                category = "yesNo"
                            )
                        }

                        if (gender == "Female" &&
                            maritalStatus in setOf(
                                "Married", "Widowed"
                            )
                        ) {
                            Section(label("Husband", "પતિ")) {
                                Field(
                                    "husbandName",
                                    "Husband Name",
                                    "પતિનું નામ"
                                )
                                Field(
                                    "husbandSurname",
                                    "Husband Surname",
                                    "પતિની અટક"
                                )
                                Field(
                                    "husbandAadhaar",
                                    "Husband Member ID",
                                    "પતિનો સભ્ય ID",
                                    number = true,
                                    limit = 8
                                )
                            }
                        }

                        Section(
                            label(
                                "Dependents",
                                "આશ્રિત સભ્યો"
                            )
                        ) {
                            val entries = if (editing) {
                                dependentDraft.toList()
                            } else {
                                getDependents(profile)
                            }

                            ReadLine(
                                label(
                                    "Total Dependents",
                                    "કુલ આશ્રિત સભ્યો"
                                ),
                                entries.size.toString()
                            )

                            entries.forEachIndexed { index, item ->
                                Surface(
                                    color =
                                        Color(0xFFF5F8FF),
                                    shape =
                                        RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier =
                                            Modifier.padding(12.dp),
                                        verticalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "${label("Dependent", "આશ્રિત")} ${
                                                index + 1
                                            }",
                                            color = Blue,
                                            fontWeight =
                                                FontWeight.Bold
                                        )

                                        if (editing) {
                                            EditField(
                                                label(
                                                    "Member ID",
                                                    "સભ્ય ID"
                                                ),
                                                item.memberId,
                                                {
                                                    dependentDraft[index] =
                                                        item.copy(
                                                            memberId = it,
                                                            name = "",
                                                            registered = false
                                                        )
                                                },
                                                numeric = true,
                                                limit = 8
                                            )

                                            OutlinedButton(
                                                onClick = {
                                                    fetchDependent(
                                                        index,
                                                        item.memberId
                                                    )
                                                },
                                                enabled =
                                                    loadingDependentId == null &&
                                                            item.memberId.length == 8
                                            ) {
                                                Text(
                                                    label(
                                                        "Fetch Member",
                                                        "સભ્યની વિગતો મેળવો"
                                                    ),
                                                    color = Blue
                                                )
                                            }

                                            EditField(
                                                label(
                                                    "Full Name",
                                                    "પૂરું નામ"
                                                ),
                                                item.name,
                                                {
                                                    dependentDraft[index] =
                                                        item.copy(
                                                            name = it,
                                                            registered = false
                                                        )
                                                }
                                            )

                                            EditField(
                                                label(
                                                    "Relation",
                                                    "સંબંધ"
                                                ),
                                                item.relation,
                                                {
                                                    dependentDraft[index] =
                                                        item.copy(
                                                            relation = it
                                                        )
                                                }
                                            )

                                            TextButton(
                                                onClick = {
                                                    dependentDraft.removeAt(
                                                        index
                                                    )
                                                }
                                            ) {
                                                Text(
                                                    label(
                                                        "Remove",
                                                        "દૂર કરો"
                                                    ),
                                                    color = ErrorRed
                                                )
                                            }
                                        } else {
                                            ReadLine(
                                                label(
                                                    "Member ID",
                                                    "સભ્ય ID"
                                                ),
                                                item.memberId
                                            )
                                            ReadLine(
                                                label(
                                                    "Name", "નામ"
                                                ),
                                                item.name
                                            )
                                            ReadLine(
                                                label(
                                                    "Relation", "સંબંધ"
                                                ),
                                                item.relation
                                            )
                                        }
                                    }
                                }
                            }

                            if (editing &&
                                dependentDraft.size < 20
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        dependentDraft.add(
                                            Dependent()
                                        )
                                    },
                                    modifier =
                                        Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        label(
                                            "+ Add Dependent",
                                            "+ આશ્રિત ઉમેરો"
                                        ),
                                        color = Blue
                                    )
                                }
                            }

                            Text(
                                label(
                                    "Father, mother or husband can also be dependents. Your own Member ID cannot.",
                                    "પિતા, માતા અથવા પતિ પણ આશ્રિત હોઈ શકે છે. પોતાનો સભ્ય ID માન્ય નથી."
                                ),
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }

                        Section(
                            label("Community", "સમાજ")
                        ) {
                            Select(
                                "samaj",
                                "Samaj",
                                "સમાજ"
                            )
                        }
                    }

                    2 -> {
                        Section(
                            label(
                                "Education & Work",
                                "શિક્ષણ અને વ્યવસાય"
                            )
                        ) {
                            if ((age ?: -1) >= 3) {
                                Select(
                                    "education",
                                    "Education",
                                    "શિક્ષણ"
                                )
                                Select(
                                    "islamicQualification",
                                    "Islamic Education",
                                    "ઇસ્લામિક શિક્ષણ"
                                )
                            }

                            if ((age ?: -1) >= 18) {
                                Select(
                                    "occupation",
                                    "Occupation",
                                    "વ્યવસાય"
                                )
                                Select(
                                    "monthlyIncome",
                                    "Monthly Income",
                                    "માસિક આવક"
                                )
                            } else {
                                ReadLine(
                                    label(
                                        "Occupation",
                                        "વ્યવસાય"
                                    ),
                                    if ((age ?: -1) < 3) {
                                        label(
                                            "Infant",
                                            "નાનું બાળક"
                                        )
                                    } else {
                                        label(
                                            "Student",
                                            "વિદ્યાર્થી"
                                        )
                                    }
                                )
                            }
                        }

                        Section(
                            label("About Me", "મારા વિશે")
                        ) {
                            Field(
                                "bio",
                                "Bio / About Me",
                                "મારો પરિચય",
                                multiline = true,
                                limit = 500
                            )
                        }

                        Section(
                            label(
                                "Additional Positions",
                                "વધારાના હોદ્દા"
                            )
                        ) {
                            Field(
                                "samajikPosition",
                                "Samajik Position",
                                "સામાજિક હોદ્દો"
                            )
                            Field(
                                "politicalPosition",
                                "Political Position",
                                "રાજકીય હોદ્દો"
                            )

                            Text(
                                label(
                                    "Self-reported positions do not grant official community or admin authority.",
                                    "પોતે જણાવેલા હોદ્દાથી સત્તાવાર સમાજ અથવા એડમિન અધિકાર મળતો નથી."
                                ),
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    3 -> {
                        val category = categories.firstOrNull {
                            it.id == selectedSpecial
                        }
                        if (category != null) {
                            val record = specialDocuments[category.id]
                            if (record == null) {
                                Section(label("Loading details", "વિગતો લોડ થઈ રહી છે")) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    OutlinedButton(onClick = {
                                        specialReloadNonce++
                                    }) {
                                        Text(label("Retry", "ફરી પ્રયત્ન કરો"), color = Blue)
                                    }
                                }
                            } else {
                                SpecializedProfileContent(
                                    type = category.id,
                                    title = if (gu) category.gu else category.en,
                                    gu = gu,
                                    editing = editing,
                                    member = profile.toMutableMap().apply {
                                        if (editing) {
                                            draft.forEach { (key, value) -> this[key] = value }
                                        }
                                    },
                                    saved = record,
                                    draft = specialDraft,
                                    uid = verifiedUid,
                                    memberId = profile.str("memberId"),
                                    primaryPhoto = avatar,
                                    recordsDraft = structuredDraft,
                                    bilingualDraft = bilingualDraft,
                                    onBilingualCounterpartChange = { key, value ->
                                        val draftKey = "special.${category.id}.$key"
                                        if (draftKey !in bilingualDraft) {
                                            bilingualDraft[draftKey] = BilingualText.fromDocument(record, key)
                                        }
                                        updateCounterpart(draftKey, value)
                                        modifiedSpecial[category.id] = true
                                    },
                                    onRecordsChange = { key, records ->
                                        structuredDraft["${category.id}.$key"] = records
                                        modifiedSpecial[category.id] = true
                                    },
                                    onAttachmentSaved = { refreshed ->
                                        specialDocuments[category.id] = refreshed
                                        if (editing && category.id == "career") {
                                            modifiedSpecial[category.id] = true
                                        }
                                    },
                                    onChange = { key, value ->
                                        specialDraft["${category.id}.$key"] = value
                                        ProfileBilingualFields.specializedSpec(category.id, key)?.let { spec ->
                                            updateBilingualDraft("special.${category.id}.$key", value, spec.first)
                                        }
                                        if (category.id == "career" && key == "isFresher") {
                                            if (value == "Yes") specialDraft["career.employmentStatus"] = "Fresher"
                                            else if (specialValue("career", "employmentStatus", record, specialDraft) == "Fresher") {
                                                specialDraft["career.employmentStatus"] = ""
                                            }
                                        }
                                        modifiedSpecial[category.id] = true
                                    }
                                )
                                if (!editing && category.id in listOf("career", "matrimonial") &&
                                    onBrowseSpecialized != null) {
                                    OutlinedButton(
                                        onClick = { onBrowseSpecialized?.invoke(category.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            if (category.id == "career") {
                                                label("💼 Browse Career Profiles", "💼 કારકિર્દી પ્રોફાઇલ જુઓ")
                                            } else {
                                                label("💍 Browse Matrimonial Profiles", "💍 લગ્ન પ્રોફાઇલ જુઓ")
                                            },
                                            color = Blue
                                        )
                                    }
                                }
                                if (category.id == "matrimonial" && !editing) {
                                    val status = record["status"]?.toString().orEmpty()
                                    if (status == "published") {
                                        OutlinedButton(
                                            enabled = !publishingMatrimonial,
                                            onClick = { setMatrimonialVisibility(false) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(label("Hide Matrimonial Profile", "લગ્ન પ્રોફાઇલ છુપાવો"), color = Blue) }
                                    } else {
                                        Button(
                                            enabled = !publishingMatrimonial,
                                            onClick = { setMatrimonialVisibility(true) },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = Blue)
                                        ) { Text(label("Publish Matrimonial Profile", "લગ્ન પ્રોફાઇલ પ્રકાશિત કરો"), color = White) }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }

        if (message != null) {
            Text(
                message.orEmpty(),
                modifier = Modifier.padding(
                    horizontal = 13.dp,
                    vertical = 5.dp
                ),
                color = if (
                    message.orEmpty().contains(
                        "saved", true
                    ) ||
                    message.orEmpty().contains(
                        "successfully", true
                    ) ||
                    message.orEmpty().contains("સાચવ", true)
                ) Green else ErrorRed,
                fontSize = 12.sp
            )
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

        MemberProfileBottomNavigationUi(
            gu = gu,
            selectedTab = selectedTab,
            onSelect = { selectedTab = it }
        )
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

                draft[fieldName] = it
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
                    OutlinedButton(
                        onClick = {
                            photoPicker = false
                            takePhoto()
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
                            gallery.launch("image/*")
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
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MainProfileSaveValidation.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

/** Pure profile input rules, independent of Compose, data services and current UI state. */
internal data class MainProfileSaveIssue(val tab: Int, val en: String, val gu: String)

internal fun validateMainProfileDraft(
    entered: Map<String, Any?>,
    dependents: List<Dependent>
): MainProfileSaveIssue? {
    fun field(key: String) = entered.str(key).trim()
    val memberId = field("memberId")
    if (field("name").isBlank() || field("surname").isBlank()) {
        return MainProfileSaveIssue(0, "First name and surname are required", "નામ અને અટક ફરજિયાત છે")
    }
    if (currentAge(field("dob")) == null) {
        return MainProfileSaveIssue(0, "Invalid date of birth", "અમાન્ય જન્મતારીખ")
    }
    if (!Regex("^[0-9]{10}$").matches(field("mobile"))) {
        return MainProfileSaveIssue(0, "Enter a valid 10-digit mobile number", "માન્ય ૧૦ અંકનો મોબાઇલ નંબર દાખલ કરો")
    }
    val donationDate = field("lastBloodDonationDate")
    if (donationDate.isNotBlank() && parseDate(donationDate) == null) {
        return MainProfileSaveIssue(0, "Enter a valid last donation date", "છેલ્લા રક્તદાનની સાચી તારીખ દાખલ કરો")
    }
    val familyIds = listOf("fatherAadhaar", "motherAadhaar", "husbandAadhaar")
        .map(::field).filter(String::isNotBlank)
    if (familyIds.any { !Regex("^[0-9]{8}$").matches(it) || it == memberId } ||
        familyIds.distinct().size != familyIds.size) {
        return MainProfileSaveIssue(1, "Check family Member IDs", "પરિવારના સભ્ય ID તપાસો")
    }
    val dependentIds = dependents.map { it.memberId.trim() }
    if (dependentIds.any { !Regex("^[0-9]{8}$").matches(it) || it == memberId } ||
        dependentIds.distinct().size != dependentIds.size ||
        dependents.any { it.name.isBlank() || it.relation.isBlank() }) {
        return MainProfileSaveIssue(1, "Check dependent ID, name and relation", "આશ્રિતના ID, નામ અને સંબંધ તપાસો")
    }
    return null
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileFormUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.RegOption

/** Presentation only. The coordinator owns validation, draft state and persistence. */
@Composable
internal fun MainProfileTextFieldUi(
    key: String,
    title: String,
    value: String,
    editing: Boolean,
    language: String,
    profile: Map<String, Any?>,
    bilingualText: BilingualText?,
    numeric: Boolean,
    multiline: Boolean,
    limit: Int,
    onChange: (String) -> Unit,
    onCounterpartChange: (String) -> Unit
) {
    val spec = ProfileBilingualFields.mainSpec(key)
    when {
        editing && spec != null -> BilingualProfileInput(
            label = title, value = value,
            text = bilingualText ?: BilingualText.fromInput(value),
            language = language, multiline = multiline,
            maxLength = minOf(limit, spec.second),
            onOriginalChanged = onChange,
            onCounterpartChanged = onCounterpartChange
        )
        editing -> EditField(
            label = title, value = value, onChange = onChange,
            numeric = numeric, multiline = multiline, limit = limit
        )
        else -> ReadLine(
            title,
            if (spec == null) value
            else BilingualText.fromDocument(profile, key).display(language)
        )
    }
}

/** Dropdown and Other-field presentation share the existing standard Profile components. */
@Composable
internal fun MainProfileSelectFieldUi(
    title: String,
    otherTitle: String,
    selected: String,
    customOther: String,
    editing: Boolean,
    language: String,
    allowed: List<RegOption>,
    onSelected: (String) -> Unit,
    onCustomOther: (String) -> Unit
) {
    if (editing) {
        SelectField(title, selected, allowed, language, onSelected)
        if (selected == "Other") {
            EditField(otherTitle, customOther, onCustomOther)
        }
    } else {
        val displayed = allowed.firstOrNull { it.id == selected || it.en == selected }
            ?.label(language) ?: selected
        ReadLine(title, displayed)
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchema.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

/** Stable English IDs are stored in Firestore; Gujarati is presentation-only. */
internal data class SpecialChoice(val id: String, val en: String, val gu: String)

internal enum class SpecialInput { TEXT, NUMBER, PARAGRAPH, DROPDOWN }

internal data class SpecialSpec(
    val key: String,
    val en: String,
    val gu: String,
    val group: String,
    val input: SpecialInput = SpecialInput.TEXT,
    val choices: List<SpecialChoice> = emptyList(),
    val requiredForReview: Boolean = false,
    val maxLength: Int = 160,
    val hintEn: String = "",
    val hintGu: String = ""
)

private fun opts(vararg entries: Triple<String, String, String>) =
    entries.map { SpecialChoice(it.first, it.second, it.third) }

private fun choice(id: String, gu: String, en: String = id) = Triple(id, en, gu)

private val yesNo = opts(choice("Yes", "હા"), choice("No", "ના"))
private val listing = opts(
    choice("Private", "માત્ર મારા માટે", "Keep private (draft)"),
    choice("Request Review", "સમાજમાં દર્શાવવા મંજૂરી માગો", "Request community review")
)
private val contact = opts(
    choice("Private", "ખાનગી", "Private"),
    choice("After Approval", "મંજૂરી પછી", "After mutual approval"),
    choice("Verified Members", "ચકાસાયેલા સભ્યો", "Verified members")
)

internal fun specialGroupLabel(group: String, gu: Boolean): String =
    if (!gu) when (group) {
        "intro" -> "Profile overview"
        "work" -> "Work preferences"
        "details" -> "Personal details"
        "match" -> "Partner preferences"
        "community" -> "Community involvement"
        "role" -> "Role and responsibility"
        "services" -> "Services and availability"
        "privacy" -> "Privacy and review"
        else -> "Additional details"
    } else when (group) {
        "intro" -> "પ્રોફાઇલ પરિચય"
        "work" -> "કામની પસંદગી"
        "details" -> "વ્યક્તિગત વિગતો"
        "match" -> "જીવનસાથીની પસંદગી"
        "community" -> "સમાજસેવા"
        "role" -> "હોદ્દો અને જવાબદારી"
        "services" -> "સેવાઓ અને ઉપલબ્ધતા"
        "privacy" -> "ગોપનીયતા અને ચકાસણી"
        else -> "વધારાની વિગતો"
    }

/** Existing document/field names are retained where possible. */
internal fun specializedSpecs(type: String): List<SpecialSpec> = when (type) {
    "career" -> listOf(
        SpecialSpec("isFresher", "Are you a fresher?", "શું તમે ફ્રેશર છો?", "intro", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("jobTitle", "Desired role / job title", "ઇચ્છિત પદ / નોકરી", "intro", requiredForReview = true),
        SpecialSpec("employmentStatus", "Current status", "હાલની સ્થિતિ", "intro", SpecialInput.DROPDOWN,
            opts(choice("Student", "વિદ્યાર્થી"), choice("Fresher", "ફ્રેશર"), choice("Employed", "નોકરી કરે છે"),
                choice("Self-employed", "સ્વરોજગાર"), choice("Unemployed", "બેરોજગાર"),
                choice("Career break", "કારકિર્દીમાં વિરામ"), choice("Retired", "નિવૃત્ત")), requiredForReview = true),
        SpecialSpec("industry", "Preferred industry", "પસંદગીનો ઉદ્યોગ", "work", SpecialInput.DROPDOWN,
            opts(choice("Banking & Finance", "બેંકિંગ અને નાણાં"), choice("Insurance", "વીમા"),
                choice("Information Technology", "આઈ.ટી."), choice("Education", "શિક્ષણ"),
                choice("Healthcare", "આરોગ્ય"), choice("Government", "સરકારી"),
                choice("Engineering", "એન્જિનિયરિંગ"), choice("Retail & Sales", "રિટેલ અને વેચાણ"),
                choice("Hospitality", "હોસ્પિટાલિટી"), choice("Logistics", "લોજિસ્ટિક્સ"),
                choice("Manufacturing", "ઉત્પાદન"), choice("Agriculture", "ખેતી"), choice("Other", "અન્ય"))),
        SpecialSpec("industryOther", "Specify industry", "ઉદ્યોગનું નામ", "work"),
        SpecialSpec("employmentType", "Job type", "નોકરીનો પ્રકાર", "work", SpecialInput.DROPDOWN,
            opts(choice("Full-time", "પૂર્ણ સમય"), choice("Part-time", "અર્ધ સમય"),
                choice("Internship", "ઇન્ટર્નશિપ"), choice("Contract", "કરાર આધારિત"),
                choice("Freelance", "ફ્રીલાન્સ"), choice("Any", "કોઈપણ"))),
        SpecialSpec("workMode", "Work mode", "કામ કરવાની રીત", "work", SpecialInput.DROPDOWN,
            opts(choice("On-site", "ઓફિસમાં"), choice("Remote", "ઘરેથી"),
                choice("Hybrid", "બંને રીતે"), choice("Any", "કોઈપણ"))),
        SpecialSpec("experience", "Experience", "અનુભવ", "work", SpecialInput.DROPDOWN,
            opts(choice("Fresher", "નવો ઉમેદવાર"), choice("Less than 1 year", "૧ વર્ષથી ઓછો"),
                choice("1-3 years", "૧–૩ વર્ષ"), choice("3-5 years", "૩–૫ વર્ષ"),
                choice("5-10 years", "૫–૧૦ વર્ષ"), choice("10+ years", "૧૦+ વર્ષ"))),
        SpecialSpec("skills", "Key skills", "મુખ્ય કુશળતા", "work", SpecialInput.PARAGRAPH,
            requiredForReview = true, maxLength = 800, hintEn = "e.g. Excel, sales, accounting", hintGu = "દા.ત. એક્સેલ, વેચાણ, હિસાબ"),
        SpecialSpec("qualifications", "Qualifications / certifications", "લાયકાત / પ્રમાણપત્ર", "work"),
        SpecialSpec("locationScope", "Where can you work?", "ક્યાં કામ કરી શકો?", "work", SpecialInput.DROPDOWN,
            opts(choice("Same Taluka", "પોતાના તાલુકામાં"), choice("Anywhere in Kutch", "કચ્છમાં ક્યાંય"),
                choice("Anywhere in Gujarat", "ગુજરાતમાં ક્યાંય"), choice("Anywhere in India", "ભારતમાં ક્યાંય"),
                choice("Remote from Home", "ઘરેથી ઓનલાઇન"), choice("International", "વિદેશમાં")),
            requiredForReview = true),
        SpecialSpec("preferredLocation", "Preferred city / location (optional)", "પસંદગીનું શહેર / સ્થળ (વૈકલ્પિક)", "work"),
        SpecialSpec("expectedSalary", "Expected monthly salary", "અપેક્ષિત માસિક પગાર", "work", SpecialInput.DROPDOWN,
            opts(choice("Negotiable", "વાતચીત મુજબ"), choice("Below ₹15,000", "₹૧૫,૦૦૦થી ઓછું"),
                choice("₹15,000–₹25,000", "₹૧૫,૦૦૦–₹૨૫,૦૦૦"),
                choice("₹25,000–₹40,000", "₹૨૫,૦૦૦–₹૪૦,૦૦૦"),
                choice("₹40,000–₹60,000", "₹૪૦,૦૦૦–₹૬૦,૦૦૦"),
                choice("₹60,000+", "₹૬૦,૦૦૦+"))),
        SpecialSpec("availability", "Available to join", "જોડાવાની ઉપલબ્ધતા", "work", SpecialInput.DROPDOWN,
            opts(choice("Immediately", "તરત"), choice("Within 15 days", "૧૫ દિવસમાં"),
                choice("Within 30 days", "૩૦ દિવસમાં"), choice("Within 60 days", "૬૦ દિવસમાં"),
                choice("Flexible", "અનુકૂળતા મુજબ"))),
        SpecialSpec("currentSalary", "Current monthly salary (private)", "હાલનો માસિક પગાર (ખાનગી)", "work", SpecialInput.DROPDOWN,
            opts(choice("Prefer Not to Say", "જાહેર કરવા માંગતા નથી"), choice("Below ₹15,000", "₹૧૫,૦૦૦થી ઓછું"),
                choice("₹15,000–₹30,000", "₹૧૫,૦૦૦–₹૩૦,૦૦૦"), choice("₹30,000–₹50,000", "₹૩૦,૦૦૦–₹૫૦,૦૦૦"),
                choice("₹50,000–₹1 Lakh", "₹૫૦,૦૦૦–₹૧ લાખ"), choice("₹1 Lakh+", "₹૧ લાખથી વધુ"))),
        SpecialSpec("certifications", "Certifications", "પ્રમાણપત્રો", "work", SpecialInput.PARAGRAPH, maxLength = 550),
        SpecialSpec("languagesKnown", "Languages known", "જાણીતી ભાષાઓ", "work", SpecialInput.PARAGRAPH, maxLength = 250),
        SpecialSpec("careerObjective", "Career objective", "કારકિર્દીનું લક્ષ્ય", "work", SpecialInput.PARAGRAPH, maxLength = 600),
        SpecialSpec("professionalIntroduction", "Professional summary", "વ્યાવસાયિક પરિચય", "work", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("portfolio", "Resume / portfolio URL (optional)", "રિઝ્યૂમે / પોર્ટફોલિયો લિંક", "work"),
        SpecialSpec("contactVisibility", "Who can request contact?", "કોણ સંપર્ક માગી શકે?", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Career directory listing", "કારકિર્દી ડિરેક્ટરીમાં નોંધણી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "matrimonial" -> listOf(
        SpecialSpec("currentlyEarning", "Currently earning?", "હાલ આવક છે?", "details", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("incomeRange", "Monthly income (optional)", "માસિક આવક (વૈકલ્પિક)", "details", SpecialInput.DROPDOWN,
            opts(choice("Do Not Want to Disclose", "જાહેર કરવા માંગતા નથી"),
                choice("Below ₹15,000", "₹૧૫,૦૦૦થી ઓછું"), choice("₹15,000–₹30,000", "₹૧૫,૦૦૦–₹૩૦,૦૦૦"),
                choice("₹30,000–₹50,000", "₹૩૦,૦૦૦–₹૫૦,૦૦૦"), choice("₹50,000–₹1 Lakh", "₹૫૦,૦૦૦–₹૧ લાખ"),
                choice("₹1 Lakh+", "₹૧ લાખથી વધુ"), choice("Other", "અન્ય"))),
        SpecialSpec("incomeOther", "Specify income range", "આવકની વિગતો", "details"),
        SpecialSpec("heightUnit", "Height unit", "ઊંચાઈનું માપ", "details", SpecialInput.DROPDOWN,
            opts(choice("cm", "સેન્ટિમીટર", "Centimetres"), choice("ft", "ફૂટ / ઇંચ", "Feet / inches"))),
        SpecialSpec("heightCm", "Height (cm)", "ઊંચાઈ (સેમી)", "details", SpecialInput.NUMBER),
        SpecialSpec("heightFeet", "Feet", "ફૂટ", "details", SpecialInput.NUMBER),
        SpecialSpec("heightInches", "Inches", "ઇંચ", "details", SpecialInput.NUMBER),
        SpecialSpec("hasChildren", "Do you have children?", "સંતાન છે?", "details", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("childrenCount", "Number of children", "સંતાનોની સંખ્યા", "details", SpecialInput.NUMBER),
        SpecialSpec("childrenLivingWith", "Children currently live with", "સંતાન કોની સાથે રહે છે", "details", SpecialInput.DROPDOWN,
            opts(choice("Self", "મારી સાથે"), choice("Other parent", "બીજા માતા / પિતા સાથે"),
                choice("Other family", "અન્ય પરિવાર સાથે"), choice("Shared", "બંને સાથે"))),
        SpecialSpec("maritalDetails", "Additional marriage / family details", "લગ્ન / પરિવાર વિશે વિગતો", "details", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("familyIntroduction", "Family background (optional)", "પરિવારનો પરિચય (વૈકલ્પિક)", "intro", SpecialInput.PARAGRAPH, maxLength = 850),
        SpecialSpec("about", "Introduce yourself", "તમારો પરિચય", "intro", SpecialInput.PARAGRAPH,
            requiredForReview = true, maxLength = 1000),
        SpecialSpec("partnerAgeMin", "Partner minimum age", "જીવનસાથીની ઓછામાં ઓછી ઉંમર", "match", SpecialInput.NUMBER, requiredForReview = true),
        SpecialSpec("partnerAgeMax", "Partner maximum age", "જીવનસાથીની વધુમાં વધુ ઉંમર", "match", SpecialInput.NUMBER, requiredForReview = true),
        SpecialSpec("partnerEducation", "Partner education", "જીવનસાથીનું શિક્ષણ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈપણ"), choice("Secondary", "માધ્યમિક"),
                choice("Higher Secondary", "ઉચ્ચતર માધ્યમિક"), choice("Graduate", "સ્નાતક"),
                choice("Postgraduate", "અનુસ્નાતક"), choice("Professional", "વ્યાવસાયિક"),
                choice("Islamic Education", "ઇસ્લામિક શિક્ષણ"), choice("Other", "અન્ય"))),
        SpecialSpec("partnerEducationOther", "Specify education", "શિક્ષણ જણાવો", "match"),
        SpecialSpec("partnerLocationScope", "Preferred location region", "પસંદગીનો પ્રદેશ", "match", SpecialInput.DROPDOWN,
            opts(choice("Kutch", "કચ્છ"), choice("Gujarat", "ગુજરાત"), choice("Anywhere in India", "ભારતમાં ક્યાંય"),
                choice("Overseas", "વિદેશ"), choice("Any", "કોઈપણ"))),
        SpecialSpec("partnerLocation", "Preferred Taluka / location", "પસંદગીનો તાલુકો / સ્થળ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈપણ"), choice("Same Taluka", "પોતાના તાલુકામાં"),
                choice("Abdasa", "અબડાસા"), choice("Anjar", "અંજાર"), choice("Bhachau", "ભચાઉ"),
                choice("Bhuj", "ભુજ"), choice("Gandhidham", "ગાંધીધામ"), choice("Lakhpat", "લખપત"),
                choice("Mandvi", "માંડવી"), choice("Mundra", "મુન્દ્રા"), choice("Nakhatrana", "નખત્રાણા"),
                choice("Rapar", "રાપર"), choice("Other", "અન્ય"))),
        SpecialSpec("partnerLocationOther", "Specify location", "સ્થળ જણાવો", "match"),
        SpecialSpec("partnerMaritalStatus", "Partner marital status", "જીવનસાથીની વૈવાહિક સ્થિતિ", "match", SpecialInput.DROPDOWN,
            opts(choice("Any", "કોઈપણ"), choice("Single", "અપરિણીત"),
                choice("Divorced", "છૂટાછેડા લીધેલ"), choice("Widowed", "વિધવા"),
                choice("Widower", "વિધુર"))),
        SpecialSpec("expectations", "Other expectations", "અન્ય અપેક્ષાઓ", "match", SpecialInput.PARAGRAPH, maxLength = 900),
        SpecialSpec("preferredContactMethod", "Preferred contact method", "પસંદગીનો સંપર્ક", "privacy", SpecialInput.DROPDOWN,
            opts(choice("Via App", "એપ દ્વારા"), choice("Phone", "ફોન"), choice("WhatsApp", "વોટ્સએપ"),
                choice("Family Contact", "પરિવાર દ્વારા"))),
        SpecialSpec("photoConsent", "Share photos after contact approval?", "સંપર્ક મંજૂરી પછી ફોટા બતાવો?", "privacy", SpecialInput.DROPDOWN, yesNo),
        SpecialSpec("contactVisibility", "Contact sharing", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN,
            opts(choice("Private", "સંપર્ક ખાનગી"), choice("After Approval", "પરસ્પર મંજૂરી પછી"))),
        SpecialSpec("listingRequest", "Matrimonial listing", "લગ્ન પ્રોફાઇલની નોંધણી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "samajik" -> listOf(
        SpecialSpec("membershipType", "Type of involvement", "જોડાણનો પ્રકાર", "community", SpecialInput.DROPDOWN,
            opts(choice("General Member", "સામાન્ય સભ્ય"), choice("Volunteer", "સ્વયંસેવક"),
                choice("Committee Member", "સમિતિ સભ્ય"), choice("Office Bearer", "હોદ્દેદાર"),
                choice("Advisory", "સલાહકાર")), requiredForReview = true),
        SpecialSpec("organization", "Samaj / organization", "સમાજ / સંસ્થા", "community", requiredForReview = true),
        SpecialSpec("designation", "Position / responsibility", "હોદ્દો / જવાબદારી", "role", requiredForReview = true),
        SpecialSpec("scope", "Area of responsibility", "જવાબદારીનો વિસ્તાર", "role", SpecialInput.DROPDOWN,
            opts(choice("Village / City", "ગામ / શહેર"), choice("Taluka", "તાલુકો"),
                choice("Samaj", "સમાજ"), choice("District", "જિલ્લો"),
                choice("Entire Kutch", "સમગ્ર કચ્છ"))),
        SpecialSpec("areaName", "Village / Taluka / Samaj name", "ગામ / તાલુકા / સમાજનું નામ", "role"),
        SpecialSpec("memberSince", "Member since (year)", "સભ્ય બન્યાનું વર્ષ", "community", SpecialInput.NUMBER, maxLength = 4),
        SpecialSpec("servingSince", "Serving since (year)", "સેવા શરૂ કર્યાનું વર્ષ", "role", SpecialInput.NUMBER, maxLength = 4),
        SpecialSpec("appointmentReference", "Appointment / election reference", "નિમણૂક / ચૂંટણી સંદર્ભ", "role"),
        SpecialSpec("responsibilities", "Responsibilities", "જવાબદારીઓ", "role", SpecialInput.PARAGRAPH, maxLength = 800),
        SpecialSpec("contribution", "Community contributions", "સમાજમાં યોગદાન", "role", SpecialInput.PARAGRAPH, maxLength = 1000),
        SpecialSpec("publicIntroduction", "Member introduction", "સભ્યનો પરિચય", "community", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Request position verification", "હોદ્દાની ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "political" -> listOf(
        SpecialSpec("participationType", "Political involvement", "રાજકીય જોડાણ", "role", SpecialInput.DROPDOWN,
            opts(choice("Volunteer", "સ્વયંસેવક"), choice("Party Member", "પક્ષ સભ્ય"),
                choice("Committee Member", "સમિતિ સભ્ય"), choice("Party Office Bearer", "પક્ષના હોદ્દેદાર"),
                choice("Elected Representative", "ચૂંટાયેલા પ્રતિનિધિ"),
                choice("Independent", "અપક્ષ")), requiredForReview = true),
        SpecialSpec("organization", "Party / organization", "પક્ષ / સંસ્થા", "role", requiredForReview = true),
        SpecialSpec("designation", "Role / designation", "હોદ્દો / પદ", "role", requiredForReview = true),
        SpecialSpec("level", "Position level", "હોદ્દાનો સ્તર", "role", SpecialInput.DROPDOWN,
            opts(choice("Local", "સ્થાનિક"), choice("Taluka", "તાલુકો"), choice("District", "જિલ્લો"),
                choice("State", "રાજ્ય"), choice("National", "રાષ્ટ્રીય"))),
        SpecialSpec("area", "Constituency / area", "મતવિસ્તાર / વિસ્તાર", "role"),
        SpecialSpec("servingSince", "Since (year)", "કયા વર્ષથી", "role", SpecialInput.NUMBER),
        SpecialSpec("electionYear", "Election year (if elected)", "ચૂંટણી વર્ષ (ચૂંટાયેલા હોય તો)", "role", SpecialInput.NUMBER),
        SpecialSpec("responsibilities", "Work / responsibilities", "કામ / જવાબદારી", "role", SpecialInput.PARAGRAPH, maxLength = 900),
        SpecialSpec("publicIntroduction", "Brief introduction", "ટૂંકો પરિચય", "role", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Request role verification", "હોદ્દાની ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "other" -> listOf(
        SpecialSpec("category", "Profile category", "પ્રોફાઇલનો પ્રકાર", "intro", SpecialInput.DROPDOWN,
            opts(choice("Business Services", "વ્યવસાયિક સેવાઓ"), choice("Education", "શિક્ષણ"),
                choice("Skilled Trade", "કુશળ કારીગરી"), choice("Art & Culture", "કલા અને સંસ્કૃતિ"),
                choice("Sports", "રમતગમત"), choice("Volunteering", "સ્વયંસેવા"), choice("Other", "અન્ય")),
            requiredForReview = true),
        SpecialSpec("categoryOther", "Specify category", "પ્રકારનું નામ", "intro", requiredForReview = true),
        SpecialSpec("profileTitle", "Profile / service title", "પ્રોફાઇલ / સેવાનું શીર્ષક", "intro", requiredForReview = true),
        SpecialSpec("description", "About this profile", "પ્રોફાઇલ વિશે", "intro", SpecialInput.PARAGRAPH, requiredForReview = true, maxLength = 1000),
        SpecialSpec("services", "Services / skills", "સેવાઓ / કુશળતા", "services", SpecialInput.PARAGRAPH, maxLength = 750),
        SpecialSpec("serviceScope", "Service coverage", "સેવાનો વિસ્તાર", "services", SpecialInput.DROPDOWN,
            opts(choice("Local", "સ્થાનિક"), choice("Taluka", "તાલુકો"), choice("Kutch", "કચ્છ"),
                choice("Gujarat", "ગુજરાત"), choice("Pan India", "સમગ્ર ભારત"), choice("Online", "ઓનલાઇન"))),
        SpecialSpec("area", "Specific service area (optional)", "ચોક્કસ વિસ્તાર (વૈકલ્પિક)", "services"),
        SpecialSpec("availability", "Availability", "ઉપલબ્ધતા", "services", SpecialInput.DROPDOWN,
            opts(choice("By appointment", "મુલાકાત નક્કી કરીને"), choice("Weekdays", "કાર્યદિવસો"),
                choice("Weekends", "સપ્તાહના અંતે"), choice("Flexible", "અનુકૂળતા મુજબ"))),
        SpecialSpec("contact", "Contact number (optional)", "સંપર્ક નંબર (વૈકલ્પિક)", "services", SpecialInput.NUMBER, maxLength = 10),
        SpecialSpec("contactVisibility", "Contact privacy", "સંપર્કની ગોપનીયતા", "privacy", SpecialInput.DROPDOWN, contact),
        SpecialSpec("listingRequest", "Community directory listing", "સમાજ ડિરેક્ટરીમાં નોંધણી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "doctor" -> listOf(
        SpecialSpec("qualification", "Medical qualification", "મેડિકલ લાયકાત", "intro", requiredForReview = true),
        SpecialSpec("specialization", "Specialization", "વિશેષતા", "intro", requiredForReview = true),
        SpecialSpec("registrationNumber", "Medical council registration", "મેડિકલ કાઉન્સિલ નોંધણી", "intro", requiredForReview = true),
        SpecialSpec("clinicName", "Hospital / clinic", "હોસ્પિટલ / ક્લિનિક", "services"),
        SpecialSpec("clinicAddress", "Clinic address", "ક્લિનિકનું સરનામું", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("experience", "Years of experience", "અનુભવના વર્ષ", "services", SpecialInput.NUMBER),
        SpecialSpec("timings", "Consultation timings", "મુલાકાતનો સમય", "services"),
        SpecialSpec("contact", "Professional contact", "સંપર્ક નંબર", "services", SpecialInput.NUMBER),
        SpecialSpec("listingRequest", "Request professional verification", "વ્યાવસાયિક ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    "lawyer" -> listOf(
        SpecialSpec("qualification", "Law qualification", "કાયદાની લાયકાત", "intro", requiredForReview = true),
        SpecialSpec("registrationNumber", "Bar council registration", "બાર કાઉન્સિલ નોંધણી", "intro", requiredForReview = true),
        SpecialSpec("practiceArea", "Area of practice", "કાયદાની વિશેષતા", "services", SpecialInput.DROPDOWN,
            opts(choice("Civil", "દીવાની"), choice("Criminal", "ફોજદારી"), choice("Family", "પરિવાર"),
                choice("Property", "મિલકત"), choice("Corporate", "કોર્પોરેટ"), choice("Multiple", "એકથી વધુ"))),
        SpecialSpec("experience", "Years of experience", "અનુભવના વર્ષ", "services", SpecialInput.NUMBER),
        SpecialSpec("officeAddress", "Office address", "ઓફિસનું સરનામું", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("services", "Legal services", "કાનૂની સેવાઓ", "services", SpecialInput.PARAGRAPH),
        SpecialSpec("contact", "Professional contact", "સંપર્ક નંબર", "services", SpecialInput.NUMBER),
        SpecialSpec("listingRequest", "Request professional verification", "વ્યાવસાયિક ચકાસણીની વિનંતી", "privacy", SpecialInput.DROPDOWN, listing)
    )
    else -> emptyList()
}

internal fun matrimonialChildrenRelevant(member: Map<String, Any?>): Boolean {
    val gender = member.str("gender")
    val status = member.str("maritalStatus")
    return when (gender) {
        "Male" -> status in setOf("Married", "Divorced", "Widower", "Widowed")
        "Female" -> status in setOf("Divorced", "Widowed", "Widow")
        else -> false
    }
}

internal fun isSpecialVisible(
    type: String,
    key: String,
    form: Map<String, String>,
    member: Map<String, Any?>
): Boolean = when {
    type == "career" && key == "listingRequest" -> false // Save publishes automatically
    type == "matrimonial" && key == "listingRequest" -> false // explicit Publish / Hide buttons
        key == "industryOther" -> form["industry"] == "Other"
    type == "matrimonial" && key == "partnerEducationOther" -> form["partnerEducation"] == "Other"
    type == "matrimonial" && key == "partnerLocationOther" -> form["partnerLocation"] == "Other"
    key == "categoryOther" -> form["category"] == "Other"
    type == "career" && key in setOf("currentSalary", "professionalIntroduction", "experience") ->
        form["isFresher"] != "Yes" && form["employmentStatus"] != "Fresher"
    type == "matrimonial" && key == "incomeRange" -> form["currentlyEarning"] == "Yes"
    type == "matrimonial" && key == "incomeOther" ->
        form["currentlyEarning"] == "Yes" && form["incomeRange"] == "Other"
    type == "matrimonial" && key == "heightCm" -> (form["heightUnit"].orEmpty().ifBlank { "cm" }) == "cm"
    type == "matrimonial" && key in listOf("heightFeet", "heightInches") -> form["heightUnit"] == "ft"
    type == "matrimonial" && key in listOf("hasChildren", "maritalDetails") -> matrimonialChildrenRelevant(member)
    type == "matrimonial" && key in listOf("childrenCount", "childrenLivingWith") ->
        matrimonialChildrenRelevant(member) && form["hasChildren"] == "Yes"
    type == "samajik" && key in listOf("designation", "appointmentReference") ->
        form["membershipType"] !in listOf("General Member", "Volunteer")
    type == "political" && key == "designation" ->
        form["participationType"] !in listOf("Volunteer", "Party Member", "Independent")
    type == "political" && key == "organization" -> form["participationType"] != "Independent"
    type == "political" && key == "electionYear" -> form["participationType"] == "Elected Representative"
    else -> true
}

internal fun specialChoiceLabel(spec: SpecialSpec, value: String, gu: Boolean): String =
    spec.choices.firstOrNull { it.id == value }?.let { if (gu) it.gu else it.en } ?: value

internal fun specialValue(
    type: String,
    key: String,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): String = draft["$type.$key"] ?: saved[key]?.toString().orEmpty()

/** Validation for requests, not evidence of medical/role/matrimonial verification. */
internal fun validateSpecialized(
    type: String,
    member: Map<String, Any?>,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): String? {
    val all = specializedSpecs(type)
    val values = all.associate { it.key to specialValue(type, it.key, saved, draft).trim() }
    val requested = values["listingRequest"] == "Request Review"
    val year = Calendar.getInstance().get(Calendar.YEAR)

    for (spec in all) {
        val value = values[spec.key].orEmpty()
        if (value.length > spec.maxLength) return "${spec.en}: too many characters"
        if (spec.input == SpecialInput.NUMBER && value.isNotEmpty() && !value.all(Char::isDigit)) {
            return "${spec.en}: numbers only"
        }
        if (spec.input == SpecialInput.DROPDOWN && value.isNotEmpty() &&
            spec.choices.none { it.id == value } &&
            (requested || value != saved[spec.key]?.toString())
        ) return "${spec.en}: select a valid option"
        if (requested && spec.requiredForReview && isSpecialVisible(type, spec.key, values, member) && value.isBlank()) {
            return "${spec.en} is required to request review"
        }
    }
    if (values["industry"] == "Other" && requested && values["industryOther"].isNullOrBlank()) {
        return "Please specify the industry"
    }
    if (values["category"] == "Other" && requested && values["categoryOther"].isNullOrBlank()) {
        return "Please specify the category"
    }
    for (key in listOf("servingSince", "memberSince", "electionYear")) {
        val value = values[key].orEmpty()
        if (value.isNotBlank() && (value.length != 4 || value.toIntOrNull() !in 1900..year)) {
            return "${key}: enter a valid year"
        }
    }
    if (type == "matrimonial") {
        if ((currentAge(member.str("dob")) ?: -1) < 18 ||
            !marriageApplicable(currentAge(member.str("dob")), member.str("gender"), member.str("maritalStatus"))
        ) return "Matrimonial profile is not applicable to this member"
        val a = values["partnerAgeMin"].orEmpty().toIntOrNull()
        val b = values["partnerAgeMax"].orEmpty().toIntOrNull()
        if ((values["partnerAgeMin"].orEmpty().isNotBlank() && a == null) ||
            (values["partnerAgeMax"].orEmpty().isNotBlank() && b == null) ||
            (a != null && a !in 18..85) || (b != null && b !in 18..85) ||
            (a != null && b != null && a > b) ||
            (requested && (a == null || b == null))
        ) return "Partner age range must be 18–85 and minimum ≤ maximum"
        // childrenCount is derived from the structured childrenDetails list on Save.
        // It is not edited manually, and is checked by validateStructuredSpecial().
        if (values["currentlyEarning"] == "Yes" && values["incomeRange"] == "Other" &&
            values["incomeOther"].isNullOrBlank()) return "Specify your income range"
        if (values["partnerEducation"] == "Other" && values["partnerEducationOther"].isNullOrBlank()) {
            return "Specify preferred partner education"
        }
        if (values["partnerLocation"] == "Other" && values["partnerLocationOther"].isNullOrBlank()) {
            return "Specify preferred partner location"
        }
        val cm = values["heightCm"].orEmpty().toIntOrNull()
        val ft = values["heightFeet"].orEmpty().toIntOrNull()
        val inch = values["heightInches"].orEmpty().toIntOrNull()
        if ((values["heightUnit"] ?: "cm") == "cm" && values["heightCm"].orEmpty().isNotEmpty() && cm !in 90..250) {
            return "Height must be 90–250 cm"
        }
        if (values["heightUnit"] == "ft" &&
            ((ft != null && ft !in 3..8) || (inch != null && inch !in 0..11) ||
                (ft == null && inch != null))
        ) return "Enter a valid height in feet and inches"
    }
    if (type == "career" && values["industry"] == "Other" && values["industryOther"].isNullOrBlank()) {
        return "Specify your preferred industry"
    }
    if (type == "other") {
        val phone = values["contact"].orEmpty()
        if (phone.isNotBlank() && !Regex("^[0-9]{10}$").matches(phone)) return "Enter a 10-digit contact number"
    }
    if (requested && type in listOf("career", "political", "other", "doctor", "lawyer") &&
        (currentAge(member.str("dob")) ?: -1) < 18
    ) return "Community listing requests require an adult member"
    if (type == "career" && requested && member.str("lookingForJob") != "Yes") {
        return "Enable Looking for Job in Personal before requesting a career listing"
    }
    return null
}

/** Clear dependent fields that no longer apply so old values cannot leak into directory views. */
internal fun sanitizedSpecialValues(
    type: String,
    member: Map<String, Any?>,
    saved: Map<String, Any?>,
    draft: Map<String, String>
): Map<String, String> {
    val values = specializedSpecs(type).associate { spec ->
        spec.key to specialValue(type, spec.key, saved, draft).trim()
    }
    return values.mapValues { (key, value) ->
        if (isSpecialVisible(type, key, values, member)) value else ""
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRules.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

/** Structured records stay in the owner's specialized Firestore document. */
internal fun structuredRecords(source: Map<String, Any?>, key: String): List<Map<String, String>> =
    (source[key] as? List<*>)?.mapNotNull { item ->
        val raw = item as? Map<*, *> ?: return@mapNotNull null
        raw.entries.mapNotNull entry@{ (k, v) ->
            val name = k as? String ?: return@entry null
            name to (v?.toString().orEmpty())
        }.toMap()
    }.orEmpty().take(30)

internal fun recordsFor(
    type: String, key: String, saved: Map<String, Any?>,
    drafts: Map<String, List<Map<String, String>>>
): List<Map<String, String>> = drafts["$type.$key"] ?: structuredRecords(saved, key)

private fun monthIndex(c: Calendar): Int =
    c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)

/** Count calendar months once even if two employment records overlap. */
internal fun totalExperienceMonths(records: List<Map<String, String>>): Int {
    val today = Calendar.getInstance()
    val intervals = records.mapNotNull { record ->
        val start = parseDate(record["startDate"].orEmpty()) ?: return@mapNotNull null
        val current = record["currentlyWorkingHere"] == "Yes"
        val end = if (current) today else
            (parseDate(record["endDate"].orEmpty()) ?: return@mapNotNull null)
        if (start.after(end)) return@mapNotNull null
        monthIndex(start) to monthIndex(end) + 1
    }.sortedBy { it.first }
    if (intervals.isEmpty()) return 0
    var first = intervals.first().first
    var last = intervals.first().second
    var total = 0
    for (i in 1 until intervals.size) {
        val (from, until) = intervals[i]
        if (from > last) {
            total += last - first
            first = from
            last = until
        } else {
            last = maxOf(last, until)
        }
    }
    return total + last - first
}

internal fun durationLabel(months: Int, gu: Boolean): String =
    if (gu) "${months / 12} વર્ષ ${months % 12} મહિના"
    else "${months / 12} years ${months % 12} months"

/** Used on Save; does not confuse private stored employment with public fresher status. */
internal fun validateStructuredSpecial(
    type: String, member: Map<String, Any?>, values: Map<String, String>,
    saved: Map<String, Any?>,
    drafts: Map<String, List<Map<String, String>>>
): String? {
    if (type == "career") {
        if ((currentAge(member.str("dob")) ?: -1) < 18) return "Career requires age 18 or above"
        if (member.str("lookingForJob") != "Yes") return "Enable Looking for Job in Personal first"
        val education = recordsFor(type, "educationRecords", saved, drafts)
        if (education.isEmpty()) return "Add at least one education record"
        val year = Calendar.getInstance().get(Calendar.YEAR)
        for ((index, item) in education.withIndex()) {
            val name = item["qualification"].orEmpty()
            val passingYear = item["passingYear"].orEmpty()
            if (name.isBlank()) return "Education ${index + 1}: choose qualification"
            if (passingYear.isNotBlank() && (passingYear.toIntOrNull() ?: -1) !in 1900..(year + 1)) {
                return "Education ${index + 1}: invalid passing year"
            }
        }
        val fresher = values["isFresher"] == "Yes" ||
            (values["isFresher"].isNullOrBlank() && values["employmentStatus"] == "Fresher")
        if (values["isFresher"] !in listOf("Yes", "No") &&
            !(values["isFresher"].isNullOrBlank() && values["employmentStatus"] == "Fresher")) {
            return "Choose Fresher: Yes or No"
        }
        if (!fresher) {
            val jobs = recordsFor(type, "employmentRecords", saved, drafts)
            if (jobs.isEmpty()) return "Add at least one employment record"
            if (jobs.size > 20) return "Maximum 20 employment records"
            if (jobs.count { it["currentlyWorkingHere"] == "Yes" } > 1) {
                return "Only one job can be marked current"
            }
            for ((index, job) in jobs.withIndex()) {
                if (job["employer"].isNullOrBlank() || job["role"].isNullOrBlank()) {
                    return "Employment ${index + 1}: employer and role required"
                }
                val start = parseDate(job["startDate"].orEmpty())
                    ?: return "Employment ${index + 1}: enter valid start date"
                val end = if (job["currentlyWorkingHere"] == "Yes") {
                    Calendar.getInstance()
                } else parseDate(job["endDate"].orEmpty())
                    ?: return "Employment ${index + 1}: enter valid end date"
                if (start.after(end)) return "Employment ${index + 1}: end must follow start"
                if (job["currentlyWorkingHere"] !in listOf("Yes", "No")) {
                    return "Employment ${index + 1}: select if currently working here"
                }
            }
        }
        if (values["jobTitle"].isNullOrBlank() || values["industry"].isNullOrBlank() ||
            values["employmentType"].isNullOrBlank() || values["locationScope"].isNullOrBlank()
        ) return "Choose desired job, industry, job type and work location"
    }
    if (type == "matrimonial") {
        val children = recordsFor(type, "childrenDetails", saved, drafts)
        if (children.size > 20) return "Maximum 20 children"
        if (matrimonialChildrenRelevant(member) && values["hasChildren"] == "Yes") {
            if (children.isEmpty()) return "Add children's age and gender"
            for ((index, child) in children.withIndex()) {
                val age = child["age"].orEmpty().toIntOrNull()
                if (age == null || age !in 0..60 || child["gender"] !in listOf("Male", "Female", "Other")) {
                    return "Child ${index + 1}: select gender and valid age"
                }
            }
        }
    }
    return null
}
```

---

## `functions/profile_bilingual_callable.test.js`

```javascript
"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error { constructor(code, message) { super(message); this.code=code; } }
const originalLoad = Module._load;
Module._load = function(id, parent, main) {
  if (id === "firebase-functions/v2/https") return {onCall: (_opts, handler) => handler, HttpsError};
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => {throw Error("Inject fake Firestore");},
    FieldValue:{serverTimestamp: () => "SERVER_TIME"}
  };
  if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject fake Auth");}};
  return originalLoad.call(this, id, parent, main);
};
let create;
try {
  delete require.cache[require.resolve("./profile_save")];
  create = require("./profile_save").createSaveMyProfileCallable;
} finally { Module._load = originalLoad; }
const UID="user-activated-123";
const profile={uid:UID,memberId:"12345678",mobile:"9876543210",name:"Javed", surname:"Saiyad",
  gender:"Male",dob:"01/01/1992",maritalStatus:"Single",lookingForJob:"Yes",
  interestedInMarriage:"No",contactForBloodDonation:"No",
  accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
  bilingualFields:{surname:{originalText:"Saiyad",nameEn:"Saiyad",nameGu:"સૈયદ",sourceLanguage:"en",counterpartStatus:"manual"}}};
const auth={getUser:async uid => ({uid, disabled:false,
  email:"12345678@kutchmuslim.com",phoneNumber:"+919876543210"})};
const en=(text,translation)=>({originalText:text,nameEn:text,nameGu:translation,
  sourceLanguage:"en",counterpartStatus:"manual"});
function fakeDb() {
  let serial=0;
  const docs=new Map([[`users/${UID}`,structuredClone(profile)]]);
  const ref=path=>({path,collection:name=>({doc:id=>ref(`${path}/${name}/${id}`)})});
  const db={collection:name=>({doc:id=>ref(`${name}/${id||`audit-${++serial}`}`)}),
    runTransaction:async callback=>{
      const writes=[];
      const tx={
        get:async target=>({data:()=>docs.get(target.path)}),
        update:(target, patch)=>writes.push(()=>{
          const data=structuredClone(docs.get(target.path));
          for (const [key,value] of Object.entries(patch)) {
            if (key.startsWith("bilingualFields.")) {
              const field=key.slice("bilingualFields.".length);
              data.bilingualFields??={};data.bilingualFields[field]=value;
            } else data[key]=value;
          }
          docs.set(target.path,data);
        }),
        set:(target,fields,opts)=>writes.push(()=>{
          const previous=docs.get(target.path)||{};
          const next={...previous,...fields};
          if (opts?.merge && fields.bilingualFields)next.bilingualFields={
            ...previous.bilingualFields,...fields.bilingualFields};
          docs.set(target.path,next);
        }),
        create:(target,fields)=>writes.push(()=>{
          assert.equal(docs.has(target.path),false);
          docs.set(target.path,fields);
        })
      };
      const result=await callback(tx);
      for(const apply of writes)apply();
      return result;
    }};
  return {db,docs};
}
async function staged(fn) {
  const keys=["GCLOUD_PROJECT","GOOGLE_CLOUD_PROJECT","KMC_ENABLE_PROFILE_SAVE_V2","KMC_PROFILE_SAVE_STAGING_PROJECT_ID"];
  const old=Object.fromEntries(keys.map(k=>[k,process.env[k]]));
  process.env.GCLOUD_PROJECT="kmc-isolated-stage";delete process.env.GOOGLE_CLOUD_PROJECT;
  process.env.KMC_ENABLE_PROFILE_SAVE_V2="true";
  process.env.KMC_PROFILE_SAVE_STAGING_PROJECT_ID="kmc-isolated-stage";
  try {return await fn();}finally{
    for(const k of keys) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];
  }
}
const request=body=>({auth:{uid:UID},data:body});
test("actual callable: partial bilingual update preserves surname and canonical name",()=>staged(async()=>{
  const f=fakeDb(), handler=create({db:f.db,auth});
  const out=await handler(request({main:{},bilingualFields:{name:en("Javed","જાવેદ")},specialized:[],revision:null}));
  assert.equal(out.saved,true);
  const user=f.docs.get(`users/${UID}`);
  assert.equal(user.name,"Javed");
  assert.equal(user.bilingualFields.name.nameGu,"જાવેદ");
  assert.equal(user.bilingualFields.surname.nameGu,"સૈયદ");
}));
test("actual callable: specialist translation merges existing independent fields",()=>staged(async()=>{
  const f=fakeDb();
  f.docs.set(`users/${UID}/specializedProfiles/career`,{
    ownerUid:UID,memberId:"12345678",type:"career",
    bilingualFields:{skills:en("Coding","કોડિંગ")}
  });
  const handler=create({db:f.db,auth});
  await handler(request({main:{},bilingualFields:{},specialized:[{type:"career",revision:null,
    values:{careerObjective:"I like coding",bilingualFields:{careerObjective:en("I like coding","મને કોડિંગ ગમે છે")}}}],revision:null}));
  const saved=f.docs.get(`users/${UID}/specializedProfiles/career`);
  assert.equal(saved.bilingualFields.skills.nameGu,"કોડિંગ");
  assert.equal(saved.bilingualFields.careerObjective.nameGu,"મને કોડિંગ ગમે છે");
}));
test("actual callable: unverified text or admin translation is rejected",()=>staged(async()=>{
  const f=fakeDb(),handler=create({db:f.db,auth});
  await assert.rejects(handler(request({main:{},bilingualFields:{role:en("Admin","પ્રબંધક")},specialized:[],revision:null})),
    err=>err.code==="invalid-argument");
  assert.equal(f.docs.get(`users/${UID}`).role,undefined);
}));


test("actual callable: incomplete Career stays hidden and complete eligible Career auto-publishes", () => staged(async () => {
  for (const [complete, expected] of [[false,"hidden"],[true,"published"]]) {
    const f = fakeDb();
    const handler = create({db:f.db,auth});
    const values = complete ? {
      isFresher:"Yes",jobTitle:"Analyst",industry:"IT",employmentType:"Full-time",
      locationScope:"Anywhere in Kutch",educationRecords:[{qualification:"BCom"}]
    } : {jobTitle:"Analyst"};
    const out = await handler(request({main:{}, bilingualFields:{},
      specialized:[{type:"career",revision:null,values}],revision:null}));
    assert.equal(out.saved,true);
    assert.equal(f.docs.get(`users/${UID}/specializedProfiles/career`).status,expected);
  }
}));
```

---

## `functions/profile_save.js`

```javascript
"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { validateSaveRequest, activePrivacyOwner, stagingProfileSaveAllowed,
  careerPublicationEligible } = require("./profile_save_policy");

const OPTIONS = {
  region: "asia-south1", memory: "256MiB", timeoutSeconds: 45,
  maxInstances: 10, enforceAppCheck: true
};

function createSaveMyProfileCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    if (!stagingProfileSaveAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Profile editing is not enabled.");
    }
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");
    // Reject unbounded payloads before starting a transaction.
    if (!request.data || JSON.stringify(request.data).length > 180000) {
      throw new HttpsError("invalid-argument", "Profile update is too large.");
    }
    const authUser = await auth.getUser(uid);
    const userRef = db.collection("users").doc(uid);
    let result;
    await db.runTransaction(async tx => {
      const snapshot = await tx.get(userRef);
      const previous = snapshot.data();
      if (!activePrivacyOwner(uid, previous, authUser)) {
        throw new HttpsError("permission-denied", "Verified account is required.");
      }
      const savedAt = previous.updatedAt?.toMillis?.() ?? null;
      if (savedAt !== request.data.revision) {
        throw new HttpsError("aborted", "Profile was changed elsewhere. Reload and retry.");
      }
      const parsed = validateSaveRequest(request.data, previous);
      if (!parsed) throw new HttpsError("invalid-argument", "Unsupported or invalid profile change.");
      const previousSpecial = [];
      // Firestore transactions require all reads before any writes.
      for (const item of parsed.specialized) {
        const ref = userRef.collection("specializedProfiles").doc(item.type);
        const doc = await tx.get(ref);
        const old = doc.data() || {};
        if ((old.updatedAt?.toMillis?.() ?? null) !== item.revision) {
          throw new HttpsError("aborted", "Specialized profile changed. Reload and retry.");
        }
        if ((old.ownerUid && old.ownerUid !== uid) ||
            (old.memberId && old.memberId !== previous.memberId) ||
            (old.type && old.type !== item.type)) {
          throw new HttpsError("permission-denied", "Specialized profile ownership mismatch.");
        }
        previousSpecial.push({ ref, old, item });
      }
      const bilingualProfilePatch = Object.fromEntries(
        Object.entries(parsed.bilingualFields).map(([key, value]) => [`bilingualFields.${key}`, value])
      );
      // Explicit validated dotted keys preserve untranslated or untouched fields.
      tx.update(userRef, {
        ...parsed.main, ...bilingualProfilePatch,
        updatedAt: FieldValue.serverTimestamp()
      });
      for (const { ref, old, item } of previousSpecial) {
        const requestedReview = item.values.listingRequest === "Request Review";
        const type = item.type;
        const value = {
          ...item.values,
          ownerUid: uid, memberId: previous.memberId, type,
          selfReported: true,
          reviewRequestStatus: requestedReview ? "requested" : "private",
          requiresReverification: requestedReview || ["verified", "approved"].includes(old.moderationStatus),
          updatedAt: FieldValue.serverTimestamp()
        };
        if (["verified", "approved"].includes(old.moderationStatus)) {
          value.moderationStatus = "pending";
        }
        if (type === "career") {
          value.status = careerPublicationEligible({...previous, ...parsed.main}, item.values)
            ? "published" : "hidden";
        } else if (type === "matrimonial") {
          // Never auto-publish an edited matrimonial profile.
          value.status = "draft";
          if (Array.isArray(item.values.childrenDetails)) {
            value.childrenCount = String(item.values.childrenDetails.length);
          }
        } else {
          // Self-entered social, political or professional positions are NOT
          // proof of an authorized appointment or professional verification.
          value.status = "private";
        }
        // merge:true retains other bilingualFields keys and existing attachments.
        tx.set(ref, value, { merge: true });
      }
      tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(), {
        uid, memberId: previous.memberId,
        changedFields: Object.keys(parsed.main).filter(k => !k.startsWith("dependents")),
        bilingualFieldsChanged: Object.keys(parsed.bilingualFields),
        specializedBilingualTypes: parsed.specialized.filter(x => x.values.bilingualFields)
          .map(x => x.type),
        dependentChanged: Object.hasOwn(parsed.main, "dependentDetails"),
        specializedTypes: parsed.specialized.map(x => x.type),
        changedAt: FieldValue.serverTimestamp()
      });
      result = { saved: true, specializedTypes: parsed.specialized.map(x => x.type) };
    });
    return result;
  });
}

module.exports = { createSaveMyProfileCallable };
```

---

## `functions/profile_save_policy.js`

```javascript
"use strict";

// Step 13 — intentionally small, explicit write contract. Never accept arbitrary
// user document keys or client-controlled verification/publication fields.
const { ageAt } = require("./community_statistics_policy");
const { permittedQuickPreference } = require("./member_preferences_policy");
const { activePrivacyOwner } = require("./member_privacy_policy");

const EDITABLE = new Set([
  "name", "surname", "gender", "bloodGroup", "maritalStatus",
  "hasDisability", "disabilityType", "disabilityPercentage", "isNRI",
  "interestedInMarriage", "lookingForJob", "contactForBloodDonation",
  "lastBloodDonationDate", "showPhotoInMatrimonial", "fatherName", "fatherSurname",
  "fatherAadhaar", "fatherMobile", "isFatherAlive", "motherName", "motherAadhaar",
  "isMotherAlive", "husbandName", "husbandSurname", "husbandAadhaar",
  "brotherName", "brotherMobile", "samaj", "taluka", "cityVillage", "education",
  "islamicQualification", "occupation", "monthlyIncome", "bio",
  "samajikPosition", "politicalPosition", "dependentDetails"
]);
const BOOL_SELECT = new Set([
  "hasDisability", "isNRI", "interestedInMarriage", "lookingForJob",
  "contactForBloodDonation", "showPhotoInMatrimonial", "isFatherAlive", "isMotherAlive"
]);
const ID_KEYS = ["fatherAadhaar", "motherAadhaar", "husbandAadhaar"];
const PHONE_KEYS = ["fatherMobile", "brotherMobile"];
const PREFERENCE_KEYS = ["interestedInMarriage", "lookingForJob", "contactForBloodDonation"];
const MAX_TEXT = { bio: 2000, samajikPosition: 250, politicalPosition: 250 };
// Must mirror ProfileBilingualFields.kt. Catalogs, mobile, IDs and verified titles
// are deliberately excluded. Generated text is never treated as verified.
const BILINGUAL_MAIN = Object.freeze({
  name:100, surname:100, fatherName:100, fatherSurname:100,
  motherName:100, husbandName:100, husbandSurname:100, brotherName:100,
  bio:500, samajikPosition:160, politicalPosition:160
});
const BILINGUAL_SPECIAL = Object.freeze({
  career:{ jobTitle:100, skills:800, careerObjective:800, professionalIntroduction:800 },
  matrimonial:{ familyIntroduction:800, about:800, expectations:800, maritalDetails:800 },
  samajik:{ responsibilities:800, contribution:800, publicIntroduction:800 },
  political:{ responsibilities:800, publicIntroduction:800 },
  other:{ profileTitle:100, description:800, services:800 },
  doctor:{ clinicName:100, clinicAddress:800 },
  lawyer:{ officeAddress:800, services:800 }
});
const BILINGUAL_KEYS = new Set(["originalText","nameEn","nameGu","sourceLanguage","counterpartStatus"]);
const BILINGUAL_STATUSES = new Set(["pending","manual","suggested","unavailable"]);
const { detectLanguage } = require("./bilingual_translation_policy");
function validateBilingualPatch(raw, canonical, limits) {
  if (!isObject(raw) || Object.keys(raw).length > Object.keys(limits).length) return null;
  const cleaned = {};
  for (const [key, item] of Object.entries(raw)) {
    const limit = limits[key];
    if (!limit || !isObject(item) || Object.keys(item).length !== 5 ||
      Object.keys(item).some(k => !BILINGUAL_KEYS.has(k))) return null;
    const value = {};
    for (const k of BILINGUAL_KEYS) {
      if (!safeString(item[k], limit)) return null;
      value[k] = item[k].trim();
    }
    if (value.originalText !== (canonical[key] || "").trim()) return null;
    if (value.sourceLanguage !== detectLanguage(value.originalText)) return null;
    if (!BILINGUAL_STATUSES.has(value.counterpartStatus)) return null;
    if (value.sourceLanguage === "en" && value.nameEn !== value.originalText ||
        value.sourceLanguage === "gu" && value.nameGu !== value.originalText) return null;
    const alt = value.sourceLanguage === "en" ? value.nameGu :
      value.sourceLanguage === "gu" ? value.nameEn : "";
    const target = value.sourceLanguage === "en" ? "gu" : "en";
    if (alt && detectLanguage(alt) !== target) return null;
    if (value.sourceLanguage !== "en" && value.sourceLanguage !== "gu") {
      if (value.nameEn || value.nameGu || value.counterpartStatus !== "pending") return null;
    } else if (alt && !["manual","suggested"].includes(value.counterpartStatus) ||
      !alt && ["manual","suggested"].includes(value.counterpartStatus)) return null;
    cleaned[key] = value;
  }
  return cleaned;
}
const RESERVED_PROFILE_KEYS = new Set([
  "memberId", "mobile", "dob", "uid", "role", "adminRole", "isAdmin",
  "accountStatus", "accountActivated", "phoneOwnershipVerified", "verified",
  "dependentsVerifiedMemberIds", "dependentsPendingMemberIds",
  "incomeDisclosureStatus", "incomeAssumedAbove30000ForStats",
  "excludeFromLowIncomeMIS", "nextWholeBloodDonationDate", "updatedAt"
]);

// Mirror the authored Kotlin SpecializedProfileSchema.kt field IDs; only
// user-editable values are accepted. No administrative/verified fields.
const SPECIAL_FIELDS = Object.freeze({
  "career": ["isFresher", "jobTitle", "employmentStatus", "industry", "industryOther", "employmentType", "workMode", "experience", "skills", "qualifications", "locationScope", "preferredLocation", "expectedSalary", "availability", "currentSalary", "certifications", "languagesKnown", "careerObjective", "professionalIntroduction", "portfolio", "contactVisibility", "listingRequest", "educationRecords", "employmentRecords"],
  "matrimonial": ["currentlyEarning", "incomeRange", "incomeOther", "heightUnit", "heightCm", "heightFeet", "heightInches", "hasChildren", "childrenCount", "childrenLivingWith", "maritalDetails", "familyIntroduction", "about", "partnerAgeMin", "partnerAgeMax", "partnerEducation", "partnerEducationOther", "partnerLocationScope", "partnerLocation", "partnerLocationOther", "partnerMaritalStatus", "expectations", "preferredContactMethod", "photoConsent", "contactVisibility", "listingRequest", "childrenDetails"],
  "samajik": ["membershipType", "organization", "designation", "scope", "areaName", "memberSince", "servingSince", "appointmentReference", "responsibilities", "contribution", "publicIntroduction", "contactVisibility", "listingRequest"],
  "political": ["participationType", "organization", "designation", "level", "area", "servingSince", "electionYear", "responsibilities", "publicIntroduction", "contactVisibility", "listingRequest"],
  "other": ["category", "categoryOther", "profileTitle", "description", "services", "serviceScope", "area", "availability", "contact", "contactVisibility", "listingRequest"],
  "doctor": ["qualification", "specialization", "registrationNumber", "clinicName", "clinicAddress", "experience", "timings", "contact", "listingRequest"],
  "lawyer": ["qualification", "registrationNumber", "practiceArea", "experience", "officeAddress", "services", "contact", "listingRequest"]
});
const STRUCTURED = Object.freeze({
  career: new Set(["educationRecords", "employmentRecords"]),
  matrimonial: new Set(["childrenDetails"])
});
const RECORD_KEYS = Object.freeze({
  educationRecords: new Set(["qualification", "course", "institution", "passingYear"]),
  employmentRecords: new Set(["employer", "role", "startDate", "endDate", "currentlyWorkingHere", "responsibilities"]),
  childrenDetails: new Set(["gender", "age"])
});
function validDayMonthYear(raw) {
  const m = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(raw);
  if (!m) return null;
  const day = Number(m[1]), month = Number(m[2]), year = Number(m[3]);
  if (year < 1900 || year > new Date().getUTCFullYear() + 1) return null;
  const d = new Date(Date.UTC(year, month - 1, day));
  if (d.getUTCFullYear() !== year || d.getUTCMonth() + 1 !== month || d.getUTCDate() !== day) return null;
  return year * 12 + month;
}
function workExperienceMonths(records, now = new Date()) {
  const intervals = [];
  for (const row of records) {
    if (!row.employer?.trim() || !row.role?.trim()) return null;
    if (row.currentlyWorkingHere !== "Yes" && row.currentlyWorkingHere !== "No") return null;
    const start = validDayMonthYear(row.startDate || "");
    const end = row.currentlyWorkingHere === "Yes" ? now.getUTCFullYear() * 12 + now.getUTCMonth() + 1
      : validDayMonthYear(row.endDate || "");
    if (start === null || end === null || end < start || end > now.getUTCFullYear() * 12 + now.getUTCMonth() + 1) return null;
    intervals.push([start, end + 1]);
  }
  intervals.sort((a,b) => a[0] - b[0]);
  let total = 0, previousEnd = -1;
  for (const [from, to] of intervals) {
    total += Math.max(0, to - Math.max(from, previousEnd));
    previousEnd = Math.max(previousEnd, to);
  }
  return total;
}
const isObject = x => x !== null && typeof x === "object" && !Array.isArray(x) && Object.getPrototypeOf(x) === Object.prototype;
const safeString = (v, max = 300) => typeof v === "string" && v.length <= max && !/[\x00-\x08\x0b\x0c\x0e-\x1f]/.test(v);
const yesNo = x => x === "Yes" || x === "No" || x === "";

function stagingProfileSaveAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PROFILE_SAVE_V2 === "true" && env.KMC_PROFILE_SAVE_STAGING_PROJECT_ID === project;
}

function validateDependents(raw, profile) {
  if (!Array.isArray(raw) || raw.length > 30) return null;
  const ids = new Set();
  const output = [];
  for (const item of raw) {
    if (!isObject(item) || Object.keys(item).some(k => !["memberId", "name", "relation", "registered", "linkStatus"].includes(k)) ||
        !/^[0-9]{8}$/.test(item.memberId) || item.memberId === profile.memberId || ids.has(item.memberId) ||
        !safeString(item.name, 120) || !item.name.trim() ||
        !safeString(item.relation, 80) || !item.relation.trim()) return null;
    ids.add(item.memberId);
    // Never import client-declared verified/registered relationships as truth.
    output.push({ memberId: item.memberId, name: item.name.trim(),
      relation: item.relation.trim(), registered: false, linkStatus: "pendingVerification" });
  }
  return output;
}

function validateMainChanges(raw, profile, now = new Date()) {
  if (!isObject(raw) || Object.keys(raw).length > EDITABLE.size) return null;
  if (Object.keys(raw).some(k => !EDITABLE.has(k) || RESERVED_PROFILE_KEYS.has(k))) return null;
  const changed = {};
  for (const [key, value] of Object.entries(raw)) {
    if (key === "dependentDetails") {
      const dependents = validateDependents(value, profile);
      if (dependents === null) return null;
      changed.dependentDetails = dependents;
      changed.dependentsPendingMemberIds = dependents.map(x => x.memberId);
      changed.dependentsVerifiedMemberIds = (Array.isArray(profile.dependentsVerifiedMemberIds)
        ? profile.dependentsVerifiedMemberIds : []).filter(x => dependents.some(y => y.memberId === x));
    } else if (!safeString(value, MAX_TEXT[key] || 300)) return null;
    else changed[key] = value.trim();
  }
  for (const key of BOOL_SELECT) {
    if (key in changed && !yesNo(changed[key])) return null;
  }
  if ("name" in changed && !changed.name) return null;
  if ("surname" in changed && !changed.surname) return null;
  if ("gender" in changed && !["Male", "Female", "Other"].includes(changed.gender)) return null;
  if ("bloodGroup" in changed && changed.bloodGroup && !/^(A|B|AB|O)[+-]$/.test(changed.bloodGroup)) return null;
  if ("maritalStatus" in changed && !["Single", "Married", "Divorced", "Widowed", "Widower"].includes(changed.maritalStatus)) return null;
  if ("lastBloodDonationDate" in changed && changed.lastBloodDonationDate &&
      validDayMonthYear(changed.lastBloodDonationDate) === null) return null;
  for (const key of ID_KEYS) {
    if (key in changed && changed[key] && (!/^\d{8}$/.test(changed[key]) || changed[key] === profile.memberId)) return null;
  }
  for (const key of PHONE_KEYS) {
    if (key in changed && changed[key] && !/^[6-9][0-9]{9}$/.test(changed[key])) return null;
  }
  const next = { ...profile, ...changed };
  if (ID_KEYS.some((k, i) => ID_KEYS.slice(i+1).some(other => next[k] && next[k] === next[other]))) return null;
  const age = ageAt(profile.dob, now);
  if (age === null) return null;
  if (age < 18 && next.maritalStatus !== "Single") return null;
  if (age < 18 && next.lookingForJob === "Yes") return null;
  for (const key of PREFERENCE_KEYS) {
    if (key in changed && !permittedQuickPreference({field: key, value: changed[key]}, next, now)) return null;
    // A demographic change must not leave an already opted-in preference ineligible.
    if (next[key] === "Yes" && !permittedQuickPreference({field: key, value: "Yes"}, next, now)) return null;
  }
  if ("monthlyIncome" in changed) {
    changed.incomeDisclosureStatus = changed.monthlyIncome === "Do Not Want to Disclose" ? "undisclosed" : "disclosed";
    changed.excludeFromLowIncomeMIS = changed.incomeDisclosureStatus === "undisclosed";
  }
  if ("lastBloodDonationDate" in changed || "gender" in changed || "contactForBloodDonation" in changed) {
    // No stale previously computed medical eligibility date on profile changes.
    changed.nextWholeBloodDonationDate = "";
  }
  return changed;
}

function validateStructuredRecords(list, type) {
  const limit = type === "childrenDetails" ? 20 : type === "employmentRecords" ? 20 : 30;
  if (!Array.isArray(list) || list.length > limit) return null;
  const out = [];
  for (const entry of list) {
    if (!isObject(entry) || Object.keys(entry).length > 20) return null;
    const cleaned = {};
    for (const [key, value] of Object.entries(entry)) {
      if (!RECORD_KEYS[type]?.has(key) || !safeString(value, 500)) return null;
      cleaned[key] = value.trim();
    }
    if (type === "educationRecords" && cleaned.passingYear &&
        (!/^\d{4}$/.test(cleaned.passingYear) || Number(cleaned.passingYear) < 1900 ||
         Number(cleaned.passingYear) > new Date().getUTCFullYear() + 1)) return null;
    if (type === "childrenDetails" && (Number(cleaned.age) < 0 || Number(cleaned.age) > 60 ||
        !/^\d{1,2}$/.test(cleaned.age || "") || !["Male", "Female", "Other"].includes(cleaned.gender))) return null;
    out.push(cleaned);
  }
  if (type === "employmentRecords" &&
      (out.filter(x => x.currentlyWorkingHere === "Yes").length > 1 || workExperienceMonths(out) === null)) return null;
  return out;
}

function validateSpecialized(raw, profile, mainChanges, now = new Date()) {
  if (!Array.isArray(raw) || raw.length > 7) return null;
  const seen = new Set();
  const next = {...profile, ...mainChanges};
  const age = ageAt(profile.dob, now);
  const out = [];
  for (const item of raw) {
    if (!isObject(item) || Object.keys(item).sort().join("|") !== "revision|type|values" ||
        (item.revision !== null && (!Number.isSafeInteger(item.revision) || item.revision < 0)) ||
        typeof item.type !== "string" || !SPECIAL_FIELDS[item.type] || seen.has(item.type) || !isObject(item.values)) return null;
    seen.add(item.type);
    if (Object.keys(item.values).length > SPECIAL_FIELDS[item.type].length + 1) return null;
    if (Object.keys(item.values).some(k => k !== "bilingualFields" && !SPECIAL_FIELDS[item.type].includes(k))) return null;
    if (item.type === "career" && (age < 18 || next.lookingForJob !== "Yes")) return null;
    if (item.type === "matrimonial" && (age < 18 || next.interestedInMarriage !== "Yes")) return null;
    const cleaned = {};
    for (const [key, value] of Object.entries(item.values)) {
      if (key === "bilingualFields") continue;
      if (STRUCTURED[item.type]?.has(key)) {
        const records = validateStructuredRecords(value, key);
        if (records === null) return null;
        cleaned[key] = records;
      } else if (!safeString(value, key === "about" || key === "skills" || key === "description" ? 1600 : 1000)) return null;
      else cleaned[key] = value.trim();
    }
    if (Object.hasOwn(item.values, "bilingualFields")) {
      const translated = validateBilingualPatch(item.values.bilingualFields, cleaned, BILINGUAL_SPECIAL[item.type] || {});
      if (translated === null) return null;
      cleaned.bilingualFields = translated;
    }
    if (cleaned.listingRequest != null && !["Private", "Request Review"].includes(cleaned.listingRequest)) return null;
    if (cleaned.photoConsent != null && !yesNo(cleaned.photoConsent)) return null;
    // Mirror the Android form's conditional choices. The server is authoritative;
    // callers may bypass the UI or submit malformed values directly.
    if (item.type === "matrimonial") {
      if (cleaned.hasChildren !== undefined && !yesNo(cleaned.hasChildren)) return null;
      if (cleaned.currentlyEarning !== undefined && !yesNo(cleaned.currentlyEarning)) return null;
      if (cleaned.heightUnit && !["cm", "ft"].includes(cleaned.heightUnit)) return null;
      const boundedInteger = (value, min, max) => value === undefined || value === "" ||
        (/^\d+$/.test(value) && Number(value) >= min && Number(value) <= max);
      if (!boundedInteger(cleaned.partnerAgeMin, 18, 85) ||
          !boundedInteger(cleaned.partnerAgeMax, 18, 85) ||
          (cleaned.partnerAgeMin && cleaned.partnerAgeMax &&
            Number(cleaned.partnerAgeMin) > Number(cleaned.partnerAgeMax))) return null;
      if (!boundedInteger(cleaned.heightCm, 90, 250) ||
          !boundedInteger(cleaned.heightFeet, 3, 8) ||
          !boundedInteger(cleaned.heightInches, 0, 11)) return null;
      if (cleaned.heightUnit === "cm" && (cleaned.heightFeet || cleaned.heightInches)) return null;
      if (cleaned.heightUnit === "ft" && (cleaned.heightCm ||
          (cleaned.heightInches && !cleaned.heightFeet))) return null;
    }
    if (item.type === "career") {
      if (cleaned.isFresher !== undefined && !yesNo(cleaned.isFresher)) return null;
      const fresher = cleaned.isFresher === "Yes" || cleaned.employmentStatus === "Fresher";
      if (Array.isArray(cleaned.employmentRecords)) {
        const experienceMonths = workExperienceMonths(cleaned.employmentRecords);
        if (experienceMonths === null) return null;
        cleaned.totalWorkExperienceMonths = fresher ? 0 : experienceMonths;
      }
      // Derived attributes cannot come from the caller.
    }
    out.push({type: item.type, values: cleaned, revision: item.revision});
  }
  return out;
}

/** Career Save publishes automatically ONLY when the complete directory form is eligible.
 * Incomplete owner drafts may be persisted privately for later completion. */
function careerPublicationEligible(member, values, now = new Date()) {
  const age = ageAt(member?.dob, now);
  if (age === null || age < 18 || member?.lookingForJob !== "Yes" ||
      !values || !["Yes", "No", ""].includes(values.isFresher ?? "") ||
      !values.jobTitle?.trim() || !values.industry?.trim() ||
      !values.employmentType?.trim() || !values.locationScope?.trim() ||
      (values.industry === "Other" && !values.industryOther?.trim())) return false;
  const education = values.educationRecords;
  if (!Array.isArray(education) || !education.length || education.length > 30 ||
      education.some(row => !row.qualification?.trim())) return false;
  const fresher = values.isFresher === "Yes" ||
    (!values.isFresher && values.employmentStatus === "Fresher");
  if (!fresher) {
    if (values.isFresher !== "No" || !Array.isArray(values.employmentRecords) ||
        !values.employmentRecords.length || values.employmentRecords.length > 20 ||
        workExperienceMonths(values.employmentRecords, now) === null) return false;
  }
  return true;
}

function validateSaveRequest(payload, profile, now = new Date()) {
  if (!isObject(payload) || Object.keys(payload).some(k => !["main","revision","specialized","bilingualFields"].includes(k)) ||
      !Object.hasOwn(payload,"main") || !Object.hasOwn(payload,"revision") || !Object.hasOwn(payload,"specialized")) return null;
  if (payload.revision !== null && (!Number.isSafeInteger(payload.revision) || payload.revision < 0)) return null;
  const main = validateMainChanges(payload.main, profile, now);
  if (main === null) return null;
  const bilingualFields = validateBilingualPatch(payload.bilingualFields || {}, {...profile,...main}, BILINGUAL_MAIN);
  if (bilingualFields === null) return null;
  const specialized = validateSpecialized(payload.specialized, profile, main, now);
  if (specialized === null || (!Object.keys(main).length && !specialized.length && !Object.keys(bilingualFields).length)) return null;
  return {main, bilingualFields, specialized, revision: payload.revision};
}

module.exports = { EDITABLE, SPECIAL_FIELDS, stagingProfileSaveAllowed, validateMainChanges,
  validateDependents, validateSpecialized, validateSaveRequest, workExperienceMonths,
  validateBilingualPatch, BILINGUAL_MAIN, BILINGUAL_SPECIAL, activePrivacyOwner,
  careerPublicationEligible };
```

---

## `functions/profile_save_policy.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  EDITABLE, SPECIAL_FIELDS, validateMainChanges, validateDependents,
  validateSpecialized, validateSaveRequest, workExperienceMonths, stagingProfileSaveAllowed,
  careerPublicationEligible
} = require("./profile_save_policy");

const MEMBER = Object.freeze({
  memberId:"12345678", name:"A", surname:"B", mobile:"9876543210",
  dob:"01/01/1992", gender:"Male", bloodGroup:"A+", maritalStatus:"Single",
  lookingForJob:"No", interestedInMarriage:"No", contactForBloodDonation:"No",
  dependentDetails:[], dependentsVerifiedMemberIds:[]
});
const payload = (main={}, specialized=[],revision=null)=>({main,specialized,revision});
const career = [{type:"career",revision:null,values:{jobTitle:"Engineer",industry:"IT",educationRecords:[{qualification:"BSc"}]}}];

const env = {GOOGLE_CLOUD_PROJECT:"kmc-step13-staging",KMC_ENABLE_PROFILE_SAVE_V2:"true",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kmc-step13-staging"};
test("profile saving stays disabled on live Firebase even with matching flag",()=>{
  assert.equal(stagingProfileSaveAllowed({...env,GOOGLE_CLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
});
test("explicit same-project staging flag is required",()=>{
  assert.equal(stagingProfileSaveAllowed(env),true);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_ENABLE_PROFILE_SAVE_V2:"false"}),false);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"somewhere-else"}),false);
});
test("simple personal bio is validated and trimmed",()=>{
  assert.deepEqual(validateMainChanges({bio:" Hi! "}, MEMBER),{bio:"Hi!"});
});
test("unverified phone and DOB changes rejected",()=>{
  for(const field of ["mobile","dob","memberId","accountActivated","phoneOwnershipVerified","isAdmin","role","verified","dependentsVerifiedMemberIds","updatedAt"]){
    assert.equal(validateMainChanges({[field]:"hacked"}, MEMBER),null,field);
  }
});
test("all unsupported keys rejected",()=>{
  assert.equal(validateMainChanges({password:"123456"},MEMBER),null);
  assert.ok(!EDITABLE.has("mobile"));
});
test("identity names cannot be blank or unbounded",()=>{
  assert.equal(validateMainChanges({name:" "},MEMBER),null);
  assert.equal(validateMainChanges({name:"N".repeat(310)},MEMBER),null);
});
test("date and family Member ID validation",()=>{
  assert.equal(validateMainChanges({fatherAadhaar:"12345678"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"123"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321",motherAadhaar:"87654321"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321"},MEMBER).fatherAadhaar,"87654321");
});
test("cannot enable marriage/job when age ineligible",()=>{
  const minor = {...MEMBER, dob:"01/01/2014"};
  assert.equal(validateMainChanges({lookingForJob:"Yes"},minor),null);
  assert.equal(validateMainChanges({interestedInMarriage:"Yes"},minor),null);
});
test("job opt in allowed for adult and donor eligibility enforced",()=>{
  assert.equal(validateMainChanges({lookingForJob:"Yes"},MEMBER).lookingForJob,"Yes");
  assert.equal(validateMainChanges({contactForBloodDonation:"Yes"},{...MEMBER,bloodGroup:"Unknown"}),null);
});
test("dependent lookup result is always unverified, regardless of malicious input",()=>{
  const data=validateDependents([{memberId:"87654321",name:" X ",relation:"Child",registered:true,linkStatus:"verified"}],MEMBER);
  assert.deepEqual(data,[{memberId:"87654321",name:"X",relation:"Child",registered:false,linkStatus:"pendingVerification"}]);
});
test("duplicated, self and malformed dependent IDs blocked",()=>{
  const one={memberId:"87654321",name:"X",relation:"Child"};
  assert.equal(validateDependents([one,one],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:MEMBER.memberId}],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:"ABC"}],MEMBER),null);
});
test("dependent verified IDs cannot be chosen from client",()=>{
  const before={...MEMBER,dependentsVerifiedMemberIds:["87654321","11111111"]};
  const after=validateMainChanges({dependentDetails:[{memberId:"87654321",name:"X",relation:"Child"}]},before);
  assert.deepEqual(after.dependentsPendingMemberIds,["87654321"]);
  assert.deepEqual(after.dependentsVerifiedMemberIds,["87654321"]);
});
test("specialized arbitrary fields and verified status are rejected",()=>{
  assert.equal(validateSpecialized([{type:"doctor",revision:null,values:{verified:true}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"samajik",revision:null,values:{adminRole:"Master"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{ownerUid:"someone"}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("specialized roles are self-reported editable fields only",()=>{
  assert.ok(SPECIAL_FIELDS.samajik.includes("designation"));
  assert.ok(!SPECIAL_FIELDS.samajik.includes("verified"));
  assert.ok(SPECIAL_FIELDS.political.includes("designation"));
});
test("career save requires adult opt-in",()=>{
  assert.equal(validateSpecialized(career,MEMBER,{}),null);
  assert.equal(validateSpecialized(career,MEMBER,{lookingForJob:"Yes"}).length,1);
});
test("career education and employment record fields must be bounded",()=>{
  const tooMany=[{type:"career",revision:null,values:{educationRecords:Array.from({length:31},()=>({qualification:"BSc"}))}}];
  assert.equal(validateSpecialized(tooMany,MEMBER,{lookingForJob:"Yes"}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[{a:{nested:true}}]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("matrimonial private draft requires explicit interest",()=>{
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{interestedInMarriage:"Yes"}).length,1);
});
test("payload rejects injected keys and empty submission",()=>{
  assert.equal(validateSaveRequest(payload(),MEMBER),null);
  assert.equal(validateSaveRequest({...payload({bio:"A"}),uid:"someone"},MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Good"}),MEMBER).main.bio,"Good");
});
test("malformed revision is rejected",()=>{
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],"yesterday"),MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],123),MEMBER).revision,123);
});

test("overlapping career employment months count once", () => {
  const jobs=[
    {employer:"A",role:"Analyst",startDate:"01/01/2020",endDate:"01/12/2020",currentlyWorkingHere:"No"},
    {employer:"B",role:"Manager",startDate:"01/07/2020",endDate:"01/06/2021",currentlyWorkingHere:"No"}
  ];
  assert.equal(workExperienceMonths(jobs,new Date("2026-11-12T12:00:00Z")),18);
});
test("malformed employment intervals and duplicate current employment are rejected", () => {
  const invalid={employer:"A",role:"Analyst",startDate:"31/02/2020",endDate:"01/10/2020",currentlyWorkingHere:"No"};
  assert.equal(workExperienceMonths([invalid]),null);
  const current={employer:"A",role:"Analyst",startDate:"01/01/2020",currentlyWorkingHere:"Yes"};
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[current,current]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("future or fabricated donor dates do not enter the profile", () => {
  assert.equal(validateMainChanges({lastBloodDonationDate:"31/02/2024"},MEMBER),null);
  assert.equal(validateMainChanges({lastBloodDonationDate:"01/02/2024"},MEMBER).lastBloodDonationDate,"01/02/2024");
});
test("specialized draft carries a non-forgeable revision expectation", () => {
  assert.equal(validateSpecialized([{type:"samajik",revision:123,values:{organization:"Test"}}],MEMBER,{}).length,1);
  assert.equal(validateSpecialized([{type:"samajik",revision:"x",values:{organization:"Test"}}],MEMBER,{}),null);
});

test("backend specialized key contract includes every Kotlin profile form field", () => {
  const fs = require("node:fs");
  const path = require("node:path");
  const source = fs.readFileSync(path.join(__dirname,
    "../app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchema.kt"),"utf8");
  const segment = source.split("internal fun specializedSpecs(type: String)")[1].split("internal fun validateSpecialized")[0];
  for (const type of Object.keys(SPECIAL_FIELDS)) {
    const begin = segment.indexOf(`    "${type}" -> listOf(`);
    assert.ok(begin > -1,type);
    const remainder = segment.slice(begin+`    "${type}" -> listOf(`.length);
    const end = remainder.search(/\n    "(?:career|matrimonial|samajik|political|other|doctor|lawyer)" -> listOf\(|\n    else ->/);
    const group = end >= 0 ? remainder.slice(0,end) : remainder;
    const expected = [...group.matchAll(/SpecialSpec\("([^"]+)"/g)].map(x=>x[1]);
    for(const field of expected)assert.ok(SPECIAL_FIELDS[type].includes(field),`${type}.${field}`);
  }
});


test("invalid fresher input cannot bypass the Career profile form", () => {
  const send = values => validateSpecialized([{
    type: "career", revision: null, values
  }], MEMBER, { lookingForJob: "Yes" });
  assert.equal(send({ isFresher: "Sometimes", jobTitle: "Engineer" }), null);
  assert.equal(send({ isFresher: "Yes", jobTitle: "Engineer" }).length, 1);
});

test("Matrimonial age and height must be bounded and ordered", () => {
  const send = values => validateSpecialized([{
    type: "matrimonial", revision: null, values
  }], MEMBER, { interestedInMarriage: "Yes" });
  for (const values of [
    {partnerAgeMin: "x"}, {partnerAgeMax:"17"},
    {partnerAgeMin:"41",partnerAgeMax:"31"},
    {heightUnit:"cm",heightCm:"281"},
    {heightUnit:"ft",heightFeet:"7",heightInches:"12"},
    {heightUnit:"ft",heightInches:"4"},
    {hasChildren:"Maybe"}, {currentlyEarning:"Maybe"}
  ]) assert.equal(send(values), null, JSON.stringify(values));
  assert.equal(send({ partnerAgeMin:"23",partnerAgeMax:"32",heightUnit:"ft",
    heightFeet:"5",heightInches:"8",photoConsent:"Yes" }).length, 1);
});


test("Career auto-publication requires complete records, keeps partial owner drafts hidden", () => {
  const member = {...MEMBER, lookingForJob:"Yes"};
  const complete = { isFresher:"Yes", jobTitle:"Analyst", industry:"IT",
    employmentType:"Full-time", locationScope:"Anywhere in Kutch",
    educationRecords:[{qualification:"BCom"}] };
  assert.equal(careerPublicationEligible(member,complete),true);
  assert.equal(careerPublicationEligible(member,{...complete,jobTitle:""}),false);
  assert.equal(careerPublicationEligible(member,{...complete,educationRecords:[]}),false);
  assert.equal(careerPublicationEligible({...member,lookingForJob:"No"},complete),false);
  assert.equal(careerPublicationEligible(member,{...complete,isFresher:"No"}),false);
  const employed = {...complete,isFresher:"No",employmentRecords:[
    {employer:"Company",role:"Executive",startDate:"01/01/2024",
      currentlyWorkingHere:"Yes"}]};
  assert.equal(careerPublicationEligible(member, employed), true);
  assert.equal(careerPublicationEligible(member,{...employed,employmentRecords:[]}),false);
});
```

---

## `tools/pass8_member_profile_repository_contract.test.cjs`

```javascript
"use strict";
// Source/architecture contracts only, not Android compilation or Firebase Emulator tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const profileDir = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const source = (file) => fs.readFileSync(path.join(root, profileDir, file), "utf8");
const repo = source("MemberProfileRepository.kt");
const screen = source("KmcMemberProfileScreen.kt");
const models = source("ProfileModelsAndRules.kt");

const methods = ["observe", "readPhoto", "savePhoto", "readSpecialized", "saveQuickPreference", "lookupMember", "saveProfile", "changeMatrimonialVisibility"];

test("profile data boundary has eight functions and no Compose or UI dependency", () => {
  for (const method of methods) {
    assert.match(repo, new RegExp(`fun ${method}\\(`), `Missing ${method}`);
    assert.match(screen, new RegExp(`MemberProfileRepository\\.${method}\\(`), `Coordinator bypasses ${method}`);
  }
  assert.doesNotMatch(repo, /androidx\.compose|@Composable|MutableState|LocalContext|Toast|Snackbar/);
});

test("UI coordinator no longer accesses Firestore, Storage, or Firebase Functions directly", () => {
  assert.doesNotMatch(screen, /FirebaseFirestore|FirebaseStorage|FirebaseFunctions|MetadataChanges|SetOptions|\.addSnapshotListener\(|\.getHttpsCallable\(|\.collection\(/);
  assert.match(screen, /MemberProfileIdentity\.matches\(/);
  assert.match(screen, /auth\.currentUser\?\.uid == verifiedUid/);
});

test("profile subscriptions are detached and late responses ignored", () => {
  assert.match(repo, /addSnapshotListener\(MetadataChanges\.INCLUDE\)/);
  assert.match(screen, /var active = true[\s\S]*MemberProfileRepository\.observe\(verifiedUid\)/);
  assert.match(screen, /if \(!active \|\| auth\.currentUser\?\.uid != verifiedUid\) return@observe/);
  assert.match(screen, /onDispose \{ active = false; registration\.remove\(\) \}/);
});

test("specialized response uses captured category and disposal guard", () => {
  assert.match(screen, /val requestedType = selectedSpecial/);
  assert.match(screen, /readSpecialized\(verifiedUid, requestedType\)/);
  assert.match(screen, /if \(!active \|\| auth\.currentUser\?\.uid != verifiedUid\) return@readSpecialized/);
  assert.match(screen, /specialDocuments\[requestedType\] = result/);
  assert.doesNotMatch(screen, /specialDocuments\[selectedSpecial\]\s*=\s*it\.data/);
});

test("all server-authorized profile callables keep their original names", () => {
  for (const name of ["setMyQuickPreferenceV2", "lookupCommunityMemberV2", "saveMyProfileV2", "setMyMatrimonialVisibilityV2"]) {
    assert.match(repo, new RegExp(`getHttpsCallable\\("${name}"\\)`));
  }
});

test("photo visibility remains owner-only and success requires storage plus metadata write", () => {
  assert.match(repo, /auth\.currentUser\?\.uid != uid/);
  assert.match(repo, /getBytes\(6L \* 1024 \* 1024\)/);
  assert.match(repo, /image\.size > 6 \* 1024 \* 1024/);
  assert.match(repo, /"member_profile_photos\/\$uid\/profile\.jpg"/);
  assert.match(repo, /"profilePhotoUrl" to url\.toString\(\)/);
  assert.match(repo, /addOnSuccessListener \{ finished\(PhotoSaveOutcome\.SAVED\) \}/);
  assert.match(screen, /PhotoSaveOutcome\.PROFILE_UPDATE_FAILED/);
});

test("only canonical specialized profile IDs are read", () => {
  const ids = [...models.matchAll(/SpecialCategory\("([a-z]+)",/g)].map(m => m[1]);
  assert.equal(ids.length, 7);
  for (const id of ids) assert.ok(repo.includes(`"${id}"`), `Missing ${id}`);
  assert.match(repo, /type !in specializedTypes/);
});

test("all member-scoped transient profile state resets when UID changes", () => {
  for (const field of ["fromCache", "editing", "saving", "quickSaving", "uploadingPhoto", "message", "photoPicker", "photoEditor", "cameraFile", "pickingDateFor", "loadingDependentId"]) {
    assert.match(screen, new RegExp(`var ${field} by remember\\(verifiedUid\\)`));
  }
  for (const field of ["selectedTab", "selectedSpecial"]) {
    assert.match(screen, new RegExp(`var ${field} by rememberSaveable\\(verifiedUid\\)`));
  }
});

test("member save still enforces verified mobile/DOB separation and offline block", () => {
  assert.match(screen, /field\("mobile"\) != profile\.str\("mobile"\)/);
  assert.match(screen, /field\("dob"\) != profile\.str\("dob"\)/);
  assert.match(screen, /if \(fromCache\)/);
  assert.match(repo, /"main" to mainChanges/);
  assert.match(repo, /"revision" to revision/);
  assert.doesNotMatch(screen, /FieldValue\.serverTimestamp\(\)/);
});

test("screen still uses approved UI and bilingual navigation", () => {
  for (const name of ["MemberProfileTopBarUi", "MemberProfileSpecializedTabsUi", "MemberProfileIdentityUi", "MemberProfileEditActionsUi", "MemberProfileBottomNavigationUi", "MainProfileTextFieldUi", "MainProfileSelectFieldUi"]) {
    assert.ok(screen.includes(`${name}(`), `Missing screen composition: ${name}`);
  }
  assert.match(source("MemberProfileFormUi.kt"), /BilingualProfileInput\(/);
  assert.ok(screen.includes("ફરી લૉગિન કરો"));
  assert.ok(screen.includes("Unable to load specialized details. Tap Retry."));
});
```

---

## `tools/pass9_profile_validation_contract.test.cjs`

```javascript
"use strict";
// Source architecture checks; Android compilation and Firebase integration are separate gates.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const dir = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const read = file => fs.readFileSync(path.join(root, dir + file), "utf8");
const screen = read("KmcMemberProfileScreen.kt");
const form = read("MemberProfileFormUi.kt");
const validation = read("MainProfileSaveValidation.kt");
const structured = read("SpecializedStructuredRules.kt");
const schema = read("SpecializedProfileSchema.kt");
const server = fs.readFileSync(path.join(root, "functions/profile_save_policy.js"), "utf8");

test("Profile text/select presentation is Compose-only and separate from Firebase coordinator", () => {
  for (const symbol of ["MainProfileTextFieldUi(", "MainProfileSelectFieldUi(", "BilingualProfileInput(", "SelectField("]) {
    assert.ok(form.includes(symbol), symbol);
  }
  for (const forbidden of ["FirebaseAuth", "FirebaseFirestore", "FirebaseFunctions", "FirebaseStorage", "getHttpsCallable", "addSnapshotListener"]) {
    assert.ok(!form.includes(forbidden), `Presentation imports ${forbidden}`);
  }
  assert.match(screen, /MainProfileTextFieldUi\(/);
  assert.match(screen, /MainProfileSelectFieldUi\(/);
});

test("Main Profile validation is pure and called before write payload", () => {
  assert.match(screen, /validateMainProfileDraft\(entered, dependentDraft\.toList\(\)\)/);
  assert.match(validation, /fun validateMainProfileDraft\(/);
  assert.match(validation, /dependentIds\.distinct\(\)/);
  assert.match(validation, /familyIds\.distinct\(\)/);
  assert.doesNotMatch(validation, /@Composable|Firebase|android\.content|LocalContext/);
  assert.match(screen, /MemberProfileRepository\.saveProfile\(/);
});

test("Career uses explicitly chosen fresher state and retains structured record checks", () => {
  assert.match(structured, /values\["isFresher"\] !in listOf\("Yes", "No"\)/);
  assert.match(structured, /currentlyWorkingHere"\] !in listOf\("Yes", "No"\)/);
  assert.match(server, /cleaned\.isFresher !== undefined && !yesNo\(cleaned\.isFresher\)/);
  assert.match(server, /workExperienceMonths\(cleaned\.employmentRecords\)/);
  assert.match(server, /function careerPublicationEligible\(/);
});

test("Matrimonial range and height checks exist both in UI and backend", () => {
  assert.match(schema, /partnerAgeMin"\]\.orEmpty\(\)\.isNotBlank\(\)/);
  assert.match(server, /boundedInteger\(cleaned\.partnerAgeMin, 18, 85\)/);
  assert.match(server, /boundedInteger\(cleaned\.heightCm, 90, 250\)/);
  assert.match(structured, /child\["gender"\] !in listOf\("Male", "Female", "Other"\)/);
});
```

---

## Verification artifacts

See `FEATURE_COMPLETION_PASS9_STATUS.md` and `verification/pass9/` in the complete source. Android build is blocked at Gradle distribution fetch.
