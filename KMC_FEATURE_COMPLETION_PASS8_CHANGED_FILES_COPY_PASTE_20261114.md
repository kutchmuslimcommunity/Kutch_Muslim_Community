# KMC Pass 8 — All changed source/config/test files (complete replacement content)

Baseline: Feature Completion Pass 7 full native source. Place files at the project-relative paths shown. No production Firebase deployment.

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

        val memberId = profile.str("memberId")
        val birth = field("dob")
        val currentAge = currentAge(birth)
        val mobile = field("mobile")
        val donationDate = field("lastBloodDonationDate")
        val canDonate = donorApplicable(
            currentAge, field("gender"),
            field("bloodGroup")
        )

        if (field("name").isBlank() ||
            field("surname").isBlank()
        ) {
            selectedTab = 0
            message = label(
                "First name and surname are required",
                "નામ અને અટક ફરજિયાત છે"
            )
            return
        }

        if (currentAge == null) {
            selectedTab = 0
            message = label(
                "Invalid date of birth",
                "અમાન્ય જન્મતારીખ"
            )
            return
        }

        if (!Regex("^[0-9]{10}$").matches(mobile)) {
            selectedTab = 0
            message = label(
                "Enter a valid 10-digit mobile number",
                "માન્ય ૧૦ અંકનો મોબાઇલ નંબર દાખલ કરો"
            )
            return
        }

        if (donationDate.isNotBlank() &&
            parseDate(donationDate) == null
        ) {
            selectedTab = 0
            message = label(
                "Enter a valid last donation date",
                "છેલ્લા રક્તદાનની સાચી તારીખ દાખલ કરો"
            )
            return
        }

        val familyIds = listOf(
            field("fatherAadhaar"),
            field("motherAadhaar"),
            field("husbandAadhaar")
        ).filter { it.isNotBlank() }

        if (familyIds.any {
                !Regex("^[0-9]{8}$").matches(it) ||
                        it == memberId
            } ||
            familyIds.distinct().size != familyIds.size
        ) {
            selectedTab = 1
            message = label(
                "Check family Member IDs",
                "પરિવારના સભ્ય ID તપાસો"
            )
            return
        }

        val dependentIds = dependentDraft.map {
            it.memberId.trim()
        }

        if (dependentIds.any {
                !Regex("^[0-9]{8}$").matches(it) ||
                        it == memberId
            } ||
            dependentIds.distinct().size !=
            dependentIds.size ||
            dependentDraft.any {
                it.name.trim().isBlank() ||
                        it.relation.trim().isBlank()
            }
        ) {
            selectedTab = 1
            message = label(
                "Check dependent ID, name and relation",
                "આશ્રિતના ID, નામ અને સંબંધ તપાસો"
            )
            return
        }

        val marriageAllowed = marriageApplicable(
            currentAge,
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

        val updated = mutableMapOf<String, Any>(
            "name" to field("name").trim(),
            "surname" to field("surname").trim(),
            "dob" to birth,
            "mobile" to mobile,
            "gender" to field("gender"),
            "bloodGroup" to field("bloodGroup"),
            "maritalStatus" to if (currentAge < 18)
                "Single" else field("maritalStatus"),
            "hasDisability" to field("hasDisability"),
            "disabilityType" to field("disabilityType"),
            "disabilityPercentage" to
                    field("disabilityPercentage"),
            "isNRI" to field("isNRI"),
            "interestedInMarriage" to if (
                marriageAllowed
            ) field("interestedInMarriage") else "No",
            "lookingForJob" to if (currentAge >= 18)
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
            "education" to if (currentAge < 3)
                "Not Applicable (Under 3)"
            else field("education"),
            "islamicQualification" to if (
                currentAge < 3
            ) "Not Applicable (Under 3)"
            else field("islamicQualification"),
            "occupation" to when {
                currentAge < 3 -> "Infant"
                currentAge < 18 -> "Student"
                else -> field("occupation")
            },
            "monthlyIncome" to if (currentAge < 18)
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

    @Composable
    fun Field(
        key: String,
        en: String,
        guLabel: String,
        number: Boolean = false,
        multiline: Boolean = false,
        limit: Int = 160
    ) {
        val title = label(en, guLabel)

        val spec = ProfileBilingualFields.mainSpec(key)
        if (editing && spec != null) {
            BilingualProfileInput(
                label = title,
                value = field(key),
                text = bilingualDraft["main.$key"] ?: BilingualText.fromInput(field(key)),
                language = language,
                multiline = multiline,
                maxLength = minOf(limit, spec.second),
                onOriginalChanged = { value ->
                    change(key, value)
                    updateBilingualDraft("main.$key", value, spec.first)
                },
                onCounterpartChanged = { updateCounterpart("main.$key", it) }
            )
        } else if (editing) {
            EditField(title, field(key), { change(key, it) },
                numeric = number, multiline = multiline, limit = limit)
        } else {
            ReadLine(title, if (spec != null)
                BilingualText.fromDocument(profile, key).display(language)
            else field(key))
        }
    }

    @Composable
    fun Select(
        key: String,
        en: String,
        guLabel: String,
        category: String = key,
        taluka: String = ""
    ) {
        val title = label(en, guLabel)

        val allowed = options(
            category, age, gender, taluka
        )

        if (editing) {
            SelectField(
                label = title,
                selected = field(key),
                items = allowed,
                language = language,
                onChange = { change(key, it) }
            )

            if (field(key) == "Other") {
                EditField(
                    label(
                        "Specify $en",
                        "$guLabel લખો"
                    ),
                    draft["other.$key"].orEmpty(),
                    {
                        draft["other.$key"] = it
                    }
                )
            }
        } else {
            val raw = field(key)
            ReadLine(
                title,
                allowed.firstOrNull {
                    it.id == raw || it.en == raw
                }?.label(language) ?: raw
            )
        }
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

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage

/** The data boundary for Main Profile. No Compose, Android views, or UI state. */
internal object MemberProfileRepository {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val database by lazy { FirebaseFirestore.getInstance() }
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private val storage by lazy { FirebaseStorage.getInstance() }

    internal sealed interface ProfileEvent {
        data class Content(val values: Map<String, Any?>, val fromCache: Boolean) : ProfileEvent
        data object Missing : ProfileEvent
        data object Failed : ProfileEvent
    }

    internal enum class PhotoSaveOutcome {
        SAVED, UPLOAD_FAILED, URL_UNAVAILABLE, PROFILE_UPDATE_FAILED
    }

    /** Callers must remove the returned registration at disposal; the backend rules own access. */
    fun observe(uid: String, onEvent: (ProfileEvent) -> Unit): ListenerRegistration =
        database.collection("users").document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                val event = when {
                    failure != null -> ProfileEvent.Failed
                    snapshot == null || !snapshot.exists() -> ProfileEvent.Missing
                    else -> ProfileEvent.Content(
                        snapshot.data.orEmpty(), snapshot.metadata.isFromCache
                    )
                }
                onEvent(event)
            }

    fun readPhoto(uid: String, finished: (ByteArray?) -> Unit) {
        if (auth.currentUser?.uid != uid) {
            finished(null)
            return
        }
        storage.reference.child("member_profile_photos/$uid/profile.jpg")
            .getBytes(6L * 1024 * 1024)
            .addOnSuccessListener { finished(it) }
            .addOnFailureListener { finished(null) }
    }

    /** Returns success only after both Storage upload and user-document URL update commit. */
    fun savePhoto(uid: String, image: ByteArray, finished: (PhotoSaveOutcome) -> Unit) {
        if (auth.currentUser?.uid != uid || image.isEmpty() || image.size > 6 * 1024 * 1024) {
            finished(PhotoSaveOutcome.UPLOAD_FAILED)
            return
        }
        val ref = storage.reference.child("member_profile_photos/$uid/profile.jpg")
        ref.putBytes(image)
            .addOnSuccessListener {
                ref.downloadUrl
                    .addOnSuccessListener { url ->
                        database.collection("users").document(uid)
                            .set(
                                mapOf(
                                    "profilePhotoUrl" to url.toString(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                            .addOnSuccessListener { finished(PhotoSaveOutcome.SAVED) }
                            .addOnFailureListener { finished(PhotoSaveOutcome.PROFILE_UPDATE_FAILED) }
                    }
                    .addOnFailureListener { finished(PhotoSaveOutcome.URL_UNAVAILABLE) }
            }
            .addOnFailureListener { finished(PhotoSaveOutcome.UPLOAD_FAILED) }
    }

    fun readSpecialized(
        uid: String,
        type: String,
        finished: (Map<String, Any?>?) -> Unit
    ) {
        if (auth.currentUser?.uid != uid || type !in specializedTypes) {
            finished(null)
            return
        }
        database.collection("users").document(uid)
            .collection("specializedProfiles").document(type)
            .get()
            .addOnSuccessListener { finished(it.data.orEmpty()) }
            .addOnFailureListener { finished(null) }
    }

    fun saveQuickPreference(key: String, value: String, finished: (Boolean) -> Unit) {
        functions.getHttpsCallable("setMyQuickPreferenceV2")
            .call(mapOf("key" to key, "value" to value))
            .addOnSuccessListener { finished(true) }
            .addOnFailureListener { finished(false) }
    }

    /** The server only returns a consented adult public projection, never registration status. */
    fun lookupMember(memberId: String, finished: (Map<*, *>?) -> Unit) {
        functions.getHttpsCallable("lookupCommunityMemberV2")
            .call(mapOf("memberId" to memberId))
            .addOnSuccessListener { finished(it.data as? Map<*, *>) }
            .addOnFailureListener { finished(null) }
    }

    fun saveProfile(
        mainChanges: Map<String, Any>,
        bilingualChanges: Map<String, Map<String, String>>,
        specializedChanges: List<Map<String, Any>>,
        revision: Long?,
        finished: (Boolean) -> Unit
    ) {
        functions.getHttpsCallable("saveMyProfileV2")
            .call(mapOf(
                "main" to mainChanges,
                "bilingualFields" to bilingualChanges,
                "specialized" to specializedChanges,
                "revision" to revision
            ))
            .addOnSuccessListener { finished(true) }
            .addOnFailureListener { finished(false) }
    }

    fun changeMatrimonialVisibility(
        publish: Boolean,
        expectedRevision: Long?,
        finished: (Map<*, *>?) -> Unit
    ) {
        functions.getHttpsCallable("setMyMatrimonialVisibilityV2")
            .call(mapOf("publish" to publish, "expectedRevision" to expectedRevision))
            .addOnSuccessListener { finished(it.data as? Map<*, *>) }
            .addOnFailureListener { finished(null) }
    }

    private val specializedTypes = setOf(
        "career", "matrimonial", "samajik", "doctor", "lawyer", "political", "other"
    )
}
```

## `security/staging/tests/offline.guard.test.cjs`

```javascript
'use strict';
// Fast static regressions; these DO NOT evaluate/compile Firebase rules.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname,'../../..');
const config = JSON.parse(fs.readFileSync(path.join(root,'firebase.staging.json'),'utf8'));
const firestore = fs.readFileSync(path.join(root,config.firestore.rules),'utf8');
const storage = fs.readFileSync(path.join(root,config.storage.rules),'utf8');
const liveConfig = JSON.parse(fs.readFileSync(path.join(root,'firebase.json'),'utf8'));

test('staging config has explicit Firestore and Storage rule paths', () => {
  assert.equal(config.firestore.rules,'security/staging/firestore.rules');
  assert.equal(config.storage.rules,'security/staging/storage.rules');
  assert.ok(!config.functions,'staging rules test config should not deploy Cloud Functions');
});
test('existing deployment config remains rules-free', () => {
  assert.ok(!liveConfig.firestore && !liveConfig.storage);
});
test('client rules have a global deny by default', () => {
  assert.match(firestore,/match \/\{document=\*\*\} \{ allow read, write: if false; \}/);
  assert.match(storage,/match \/\{allPaths=\*\*\} \{ allow read, write: if false; \}/);
});
test('privileged census collections have explicit deny rules', () => {
  for (const name of [
    'enterpriseCensusMembersV2','enterpriseCensusSubmissionsV2',
    'enterpriseMemberIdClaimsV2','enterpriseCensusReviewAuditV2',
    'enterpriseCensusActivationAuditV2','community_statistics_member_index_v2'
  ]) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('profile access requires one-time activation and verified phone', () => {
  for (const key of ['accountActivated','phoneOwnershipVerified','accountStatus','phone_number']) {
    assert.ok(firestore.includes(key),key);
  }
  assert.match(firestore,/allow list, create, delete: if false;/);
});
test('census intake files have no client allow rule', () => {
  assert.ok(storage.includes('census-intake-private'));
  assert.ok(!/match \/census-intake-private/.test(storage));
});
test('no unconditional grants', () => {
  for (const source of [firestore,storage]) {
    assert.doesNotMatch(source,/allow\s+[^;]+:\s*if\s+true\s*;/);
    assert.doesNotMatch(source,/allow\s+(?:read|write|create|delete)\s*;/);
  }
});

test('directory and lookup rate limits are private under staging rules', () => {
  for (const name of ['enterprisePublicLeadershipV2','enterpriseMemberDirectoryRateLimitsV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('own profile and media permit linked email/password login after OTP', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com'"));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.ok(storage.includes("'@kutchmuslim.com'"));
});


test('Step 11 consent, appointments and reviewer scopes are server-only', () => {
  for (const name of ['enterpriseMemberPrivacyAuditV2','enterpriseLeadershipAppointmentsV2',
    'enterpriseLeadershipReviewerScopesV2','enterpriseLeadershipPublicationAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});


test('Step 12 preference changes produce private server-owned audit records', () => {
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
  assert.doesNotMatch(firestore,/allow update: if activeOwner\(uid\) \&\&.*interestedInMarriage/);
});


test('Step 12 Profile routes preferences and dependent lookup through callables', () => {
  const file = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'), 'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'), 'utf8');
  assert.match(repo,/getHttpsCallable\("setMyQuickPreferenceV2"\)/);
  assert.match(repo,/getHttpsCallable\("lookupCommunityMemberV2"\)/);
  assert.match(file,/MemberProfileRepository\.saveQuickPreference\(/);
  assert.match(file,/MemberProfileRepository\.lookupMember\(/);
  assert.doesNotMatch(file,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(file,/whereEqualTo\("memberId", memberId\)/);
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
});

test('Step 13 server-only audit is closed by staging rules', () => {
  assert.ok(firestore.includes('match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }'));
});
test('Step 13 Profile Save All uses one callable, not a users batch', () => {
  const source = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo, /getHttpsCallable\("saveMyProfileV2"\)/);
  const save = source.split('    fun saveAll() {')[1].split('    fun setMatrimonialVisibility(')[0];
  const repoSave = repo.split('    fun saveProfile(')[1].split('    fun changeMatrimonialVisibility(')[0];
  assert.match(save,/MemberProfileRepository\.saveProfile\(/);
  assert.doesNotMatch(save,/db\.batch\(|batch\.update\(|getHttpsCallable|\.collection\(/);
  assert.doesNotMatch(repoSave,/\.collection\(|\.document\(|\.batch\(|\.update\(/);
});


test('Step 14 specialized profiles are owner-readable but never directly client-writeable', () => {
  const block = firestore.split('match /specializedProfiles/{type} {')[1].split('\n    }')[0];
  assert.match(block,/allow get, list: if activeOwner\(uid\);/);
  assert.match(block,/allow create, update, delete: if false;/);
  assert.doesNotMatch(block,/allow create, update: if activeOwner\(uid\)/);
});
test('Step 14 attachment and visibility metadata cannot bypass callables', () => {
  const profile = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const media = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedPrivateMedia.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo,/getHttpsCallable\("setMyMatrimonialVisibilityV2"\)/);
  assert.match(profile,/MemberProfileRepository\.changeMatrimonialVisibility\(/);
  assert.match(media,/getHttpsCallable\("updateMyPrivateSpecializedMediaV2"\)/);
  assert.doesNotMatch(profile,/\.document\("matrimonial"\)\.update\(/);
  assert.doesNotMatch(media,/\.collection\("specializedProfiles"\)/);
  for (const name of ['enterpriseSpecializedMediaAuditV2','enterpriseMatrimonialVisibilityAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`));
  }
});


test('Step 16 server-owned poll documents and nested votes never have client grants', () => {
  for (const name of [
    'enterpriseCommunityPollsV2', 'enterprisePollPublisherScopesV2',
    'enterprisePollPublishingAuditV2', 'enterprisePollRequestLimitsV2'
  ]) assert.ok(firestore.includes(name), name);
  assert.match(firestore,/match \/enterpriseCommunityPollsV2\/\{pollId\} \{[\s\S]*?allow read, write: if false;/);
  assert.match(firestore,/match \/votes\/\{uid\} \{ allow read, write: if false; \}/);
  assert.match(firestore,/match \/voteShards\/\{shard\} \{ allow read, write: if false; \}/);
});
test('Step 16 Poll UI delegates to a repository with private callables', () => {
  const directory = 'app/src/main/java/com/kutchmuslim/enterprise/features/polls/';
  const screen = fs.readFileSync(path.join(root, directory, 'KmcPollsScreen.kt'),'utf8');
  const repository = fs.readFileSync(path.join(root, directory, 'PollsRepository.kt'),'utf8');
  for (const action of ['listPolls','votePoll','getPollResults'])
    assert.ok(repository.includes(`getHttpsCallable("${action}")`), action);
  assert.match(screen,/PollsRepository\(/);
  assert.doesNotMatch(screen,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(repository,/\.collection\("enterpriseCommunityPollsV2"\)/);
});
test('Step 16 directory does not use removed legacy public Member projections callable', () => {
  const adapter = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/shared/PagedData.kt'),'utf8');
  assert.doesNotMatch(adapter,/getHttpsCallable\("listMemberProjections"\)/);
  const leaders = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt'),'utf8');
  assert.match(leaders,/getHttpsCallable\("listCommunityLeadershipV2"\)/);
});

// Step 17: Firebase password-login tokens may omit phone_number; phone
// sessions may omit email. Firestore supports Map.get with defaults; Storage
// instead guards optional keys with the documented Map `in` operator.
test('Step 17 optional auth claims are safe for both rule languages', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '')"));
  assert.ok(firestore.includes("request.auth.token.get('phone_number', '')"));
  assert.doesNotMatch(firestore, /request\.auth\.token\.(?:email|phone_number)\b/);
  assert.ok(storage.includes("'phone_number' in request.auth.token && request.auth.token.phone_number =="));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.doesNotMatch(storage, /request\.auth\.token\.get\(/);
});

// Step 20 static checks are NOT substitutes for Rules Emulator execution.
test('Step 20 curated service, catalog, publication and rate collections are closed', () => {
  for (const name of ['enterprisePublicListingsV2','enterprisePublicListingRateLimitsV2',
    'enterpriseAmbulanceRequestsV2','enterpriseAmbulanceRequestLimitsV2',
    'enterpriseCommunitySubmissionsV2','enterpriseCommunitySubmissionLimitsV2',
    'registration_catalogs','catalogs']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('Step 20 publication JPEGs are owner-only and size-limited', () => {
  assert.ok(storage.includes('match /community_publication_photos/{uid}/{name}'));
  assert.ok(storage.includes('jpegUnder(3 * 1024 * 1024)'));
  assert.ok(storage.includes("name.matches('draft_"));
  assert.doesNotMatch(storage,/match \/community_publication_photos\/[\s\S]*?allow read: if true;/);
});
test('Step 20 client sources do not query private collections', () => {
  const audit = require('../../../tools/audit_client_firestore_access.cjs').runAudit();
  assert.equal(audit.blockers.length,0);
  assert.equal(audit.status,'REVIEW_REQUIRED');
});

// Step 21: reviewers use a separate claim and private allowlisted scope. Both
// moderator decisions and source submissions remain server-owned.
test('Step 21 publication reviewer and audit collections stay server-only', () => {
  assert.ok(firestore.includes('match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }'));
  assert.ok(firestore.includes('match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }'));
  const source = fs.readFileSync(path.join(root, 'functions/publication_review.js'), 'utf8');
  assert.match(source, /enforceAppCheck: true/);
  assert.match(source, /activePrivacyOwner\(/);
  assert.match(source, /authorizedPublicationReviewer\(/);
  assert.match(source, /tx\.create\(newsRef/);
  assert.match(source, /tx\.create\(jobRef/);
});
test('Step 21 pending review and job phone consent are explicitly wired', () => {
  const publish = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublishScreen.kt'), 'utf8');
  const queue = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublicationReviewScreen.kt'), 'utf8');
  const updates = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/content/KmcUpdatesScreen.kt'), 'utf8');
  assert.match(publish, /payload\["contactConsent"\] = contactConsent/);
  assert.match(queue, /getHttpsCallable\("reviewCommunityPublicationV2"\)/);
  assert.match(queue, /listPendingCommunityPublicationsV2/);
  assert.match(updates, /whereEqualTo\("status", "Approved"\)/);
});

// Step 22: revoking a member must revoke Storage permissions, not only Firestore.
test('Step 22 suspended and disabled accounts are denied private Storage access', () => {
  assert.match(storage,/\('suspended' in firestore\.get\(/);
  assert.match(storage,/data\.suspended != true/);
  assert.match(storage,/\('disabled' in firestore\.get\(/);
  assert.match(storage,/data\.disabled != true/);
  const suite = fs.readFileSync(path.join(root, 'security/staging/tests/storage.rules.test.cjs'),'utf8');
  assert.match(suite,/const SUSPENDED = 'suspended-user-555'/);
  assert.match(suite,/const DISABLED = 'disabled-user-666'/);
  assert.match(suite,/\$\{state\} member loses access to existing private media/);
});
```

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
  for (const name of ["MemberProfileTopBarUi", "MemberProfileSpecializedTabsUi", "MemberProfileIdentityUi", "MemberProfileEditActionsUi", "MemberProfileBottomNavigationUi", "BilingualProfileInput"]) {
    assert.ok(screen.includes(`${name}(`));
  }
  assert.ok(screen.includes("ફરી લૉગિન કરો"));
  assert.ok(screen.includes("Unable to load specialized details. Tap Retry."));
});
```

