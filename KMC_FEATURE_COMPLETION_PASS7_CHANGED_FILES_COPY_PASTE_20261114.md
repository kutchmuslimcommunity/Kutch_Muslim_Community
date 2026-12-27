# KMC Feature Completion Pass 7 — Complete changed source files

Baseline: Pass 6 full project. Each path below is relative to the project root. Replace with complete file content. No production deployment.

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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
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
    val db = remember {
        FirebaseFirestore.getInstance()
    }
    val storage = remember {
        FirebaseStorage.getInstance()
    }
    val functions = remember {
        FirebaseFunctions.getInstance("asia-south1")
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
    var fromCache by remember {
        mutableStateOf(false)
    }
    var editing by remember {
        mutableStateOf(false)
    }
    var saving by remember {
        mutableStateOf(false)
    }
    var quickSaving by remember {
        mutableStateOf(false)
    }
    var uploadingPhoto by remember {
        mutableStateOf(false)
    }
    var message by remember {
        mutableStateOf<String?>(null)
    }

    var selectedTab by rememberSaveable {
        mutableIntStateOf(0)
    }
    var selectedSpecial by rememberSaveable {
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

    var photoPicker by remember {
        mutableStateOf(false)
    }
    var photoEditor by remember {
        mutableStateOf<Bitmap?>(null)
    }
    var cameraFile by remember {
        mutableStateOf<File?>(null)
    }
    var pickingDateFor by remember {
        mutableStateOf<String?>(null)
    }
    var loadingDependentId by remember {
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

        storage.reference.child(
            "member_profile_photos/$verifiedUid/profile.jpg"
        ).getBytes(6L * 1024 * 1024)
            .addOnSuccessListener { bytes ->
                avatar = BitmapFactory.decodeByteArray(
                    bytes, 0, bytes.size
                )

                runCatching {
                    photoCache(
                        context, verifiedUid
                    ).writeBytes(bytes)
                }
            }
    }

    DisposableEffect(verifiedUid, authenticated, gu) {
        if (!authenticated) {
            loading = false
            error = label(
                "Please sign in again",
                "ફરી લૉગિન કરો"
            )
            onDispose {}
        } else {
            val registration = db.collection("users")
                .document(verifiedUid)
                .addSnapshotListener(
                    MetadataChanges.INCLUDE
                ) { snapshot, exception ->
                    if (exception != null) {
                        loading = false
                        error = label(
                            "Unable to load profile",
                            "પ્રોફાઇલ લોડ થઈ નથી"
                        )
                        return@addSnapshotListener
                    }

                    loading = false

                    if (snapshot == null ||
                        !snapshot.exists()
                    ) {
                        error = label(
                            "Member profile not found",
                            "સભ્ય પ્રોફાઇલ મળી નથી"
                        )
                        return@addSnapshotListener
                    }

                    val savedId = snapshot.getString(
                        "memberId"
                    ).orEmpty()

                    val signedInUser = auth.currentUser
                    if (!MemberProfileIdentity.matches(
                            profileMemberId = savedId,
                            profileMobile = snapshot.getString("mobile"),
                            expectedUid = verifiedUid,
                            signedInUid = signedInUser?.uid,
                            signedInEmail = signedInUser?.email,
                            signedInPhoneNumber = signedInUser?.phoneNumber
                        )
                    ) {
                        error = label(
                            "Member identity mismatch",
                            "સભ્ય ઓળખ મેળ ખાતી નથી"
                        )
                        return@addSnapshotListener
                    }

                    profile = snapshot.data.orEmpty()
                    fromCache =
                        snapshot.metadata.isFromCache
                    error = null
                }

            photoFromStorage()

            onDispose {
                registration.remove()
            }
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

        val ref = storage.reference.child(
            "member_profile_photos/$verifiedUid/profile.jpg"
        )

        ref.putBytes(bytes)
            .addOnSuccessListener {
                ref.downloadUrl
                    .addOnSuccessListener { uri ->
                        db.collection("users")
                            .document(verifiedUid)
                            .set(
                                mapOf(
                                    "profilePhotoUrl" to
                                            uri.toString(),
                                    "updatedAt" to
                                            FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                            .addOnSuccessListener {
                                uploadingPhoto = false
                                avatar = BitmapFactory
                                    .decodeByteArray(
                                        bytes, 0, bytes.size
                                    )
                                runCatching {
                                    photoCache(
                                        context, verifiedUid
                                    ).writeBytes(bytes)
                                }
                                message = label(
                                    "Photo saved",
                                    "ફોટો સાચવાયો"
                                )
                            }
                            .addOnFailureListener {
                                uploadingPhoto = false
                                message = label(
                                    "Photo uploaded; profile update failed",
                                    "ફોટો અપલોડ થયો; પ્રોફાઇલ અપડેટ થઈ નથી"
                                )
                            }
                    }
                    .addOnFailureListener {
                        uploadingPhoto = false
                        message = label(
                            "Photo URL unavailable",
                            "ફોટોની લિંક મળી નથી"
                        )
                    }
            }
            .addOnFailureListener {
                uploadingPhoto = false
                message = label(
                    "Photo upload failed",
                    "ફોટો અપલોડ થયો નથી"
                )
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

        // Staging-only server endpoint validates the current member's age,
        // eligibility and linked authentication before changing preferences.
        // Never grant direct client update permissions on users/{uid}.
        functions.getHttpsCallable("setMyQuickPreferenceV2")
            .call(mapOf("key" to key, "value" to value))
            .addOnSuccessListener {
                quickSaving = false
                // The server has committed. The Firestore listener will also
                // refresh the canonical copy; apply only this confirmed field.
                profile = profile.toMutableMap().apply { put(key, value) }
                message = label(
                    "Preference saved", "પસંદગી સાચવાઈ"
                )
            }
            .addOnFailureListener {
                quickSaving = false
                message = label(
                    "Could not save preference", "પસંદગી સાચવી શકાયી નથી"
                )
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

    LaunchedEffect(
        verifiedUid, selectedSpecial, authenticated, specialReloadNonce
    ) {
        if (authenticated &&
            selectedSpecial !in specialDocuments
        ) {
            db.collection("users")
                .document(verifiedUid)
                .collection("specializedProfiles")
                .document(selectedSpecial)
                .get()
                .addOnSuccessListener {
                    specialDocuments[selectedSpecial] =
                        it.data.orEmpty()
                }
                .addOnFailureListener {
                    message = label(
                        "Unable to load specialized details. Tap Retry.",
                        "વિશિષ્ટ વિગતો લોડ થઈ નથી. ફરી પ્રયત્ન કરો."
                    )
                }
        }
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

        // Return only an explicitly consented, active adult projection.
        // A hidden member is not proof that the Member ID is unregistered.
        functions.getHttpsCallable("lookupCommunityMemberV2")
            .call(mapOf("memberId" to memberId))
            .addOnSuccessListener { task ->
                loadingDependentId = null
                if (dependentDraft.getOrNull(index)?.memberId != memberId) {
                    return@addOnSuccessListener
                }
                val response = task.data as? Map<*, *>
                val match = response?.get("member") as? Map<*, *>
                val returnedId = match?.get("memberId") as? String
                val fullName = match?.get("fullName") as? String
                if (returnedId == memberId && !fullName.isNullOrBlank()) {
                    val old = dependentDraft[index]
                    dependentDraft[index] = old.copy(
                        name = fullName, registered = true
                    )
                } else {
                    message = label(
                        "Member details unavailable. Enter the name manually.",
                        "સભ્યની વિગતો ઉપલબ્ધ નથી. નામ જાતે દાખલ કરો."
                    )
                }
            }
            .addOnFailureListener {
                loadingDependentId = null
                // No information about registration status is disclosed.
                message = label(
                    "Member details unavailable. Enter the name manually.",
                    "સભ્યની વિગતો ઉપલબ્ધ નથી. નામ જાતે દાખલ કરો."
                )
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
            "dependentsPendingMemberIds" to dependentIds,
            "updatedAt" to FieldValue.serverTimestamp()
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
        functions.getHttpsCallable("saveMyProfileV2")
            .call(mapOf(
                "main" to changedMain,
                "bilingualFields" to bilingualMainChanges,
                "specialized" to specialUpdates,
                "revision" to revision
            ))
            .addOnSuccessListener {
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
            }
            .addOnFailureListener {
                saving = false
                // Do not disclose internal Firebase paths or private server errors.
                message = label(
                    "Unable to save. Check your entries or reload and try again.",
                    "સાચવી શકાયું નથી. વિગતો તપાસો અથવા ફરી લોડ કરીને પ્રયાસ કરો."
                )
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
        functions.getHttpsCallable("setMyMatrimonialVisibilityV2")
            .call(mapOf("publish" to publish, "expectedRevision" to existingRevision))
            .addOnSuccessListener { response ->
                publishingMatrimonial = false
                val result = response.data as? Map<*, *>
                val status = result?.get("status") as? String
                val millis = (result?.get("updatedAtMillis") as? Number)?.toLong()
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
            .addOnFailureListener {
                publishingMatrimonial = false
                message = label("Unable to change visibility. Reload and retry.",
                    "સ્થિતિ બદલી શકાઈ નથી. ફરી લોડ કરીને પ્રયાસ કરો.")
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

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileChromeUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R

/** Presentation-only profile components. No Firebase, repository, navigation or write logic. */
@Composable
internal fun MemberProfileTopBarUi(
    gu: Boolean,
    loading: Boolean,
    hasError: Boolean,
    editing: Boolean,
    canEdit: Boolean,
    onToggleEdit: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    Surface(color = Blue, shadowElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().height(55.dp)
                .background(Brush.horizontalGradient(listOf(DeepBlue, Blue))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_kmc_back),
                    contentDescription = if (gu) "પાછળ" else "Back", tint = White)
            }
            Text(
                if (gu) "મારી પ્રોફાઇલ" else "My Profile",
                modifier = Modifier.weight(1f),
                color = White,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            if (!loading && !hasError) {
                TextButton(onClick = onToggleEdit, enabled = canEdit) {
                    Text(
                        if (editing) (if (gu) "રદ કરો" else "Cancel")
                        else (if (gu) "✎ સુધારો" else "✎ Edit"),
                        color = White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(onClick = onHome) {
                Icon(painterResource(R.drawable.ic_kmc_home),
                    contentDescription = if (gu) "હોમ" else "Home", tint = White)
            }
        }
    }
}

@Composable
internal fun MemberProfileSpecializedTabsUi(
    gu: Boolean,
    categories: List<SpecialCategory>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    Surface(color = White, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 9.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            categories.forEach { category ->
                val active = selectedId == category.id
                Surface(
                    onClick = { onSelect(category.id) },
                    color = if (active) Blue else Color(0xFFEAF0FB),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        "${specialTabIcon(category.id)}  ${if (gu) category.gu else category.en}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        color = if (active) White else Ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun MemberProfileIdentityUi(
    gu: Boolean,
    name: String,
    memberId: String,
    avatar: Bitmap?,
    uploadingPhoto: Boolean,
    cached: Boolean,
    onPhotoClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(80.dp).clickable(enabled = !uploadingPhoto, onClick = onPhotoClick),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                color = Color(0xFFE5ECFE),
                border = BorderStroke(2.dp, Blue)
            ) {
                if (avatar != null) {
                    Image(bitmap = avatar.asImageBitmap(), contentDescription = null,
                        contentScale = ContentScale.Crop)
                } else {
                    Box(contentAlignment = Alignment.Center) { Text("👤", fontSize = 33.sp) }
                }
            }
            Surface(modifier = Modifier.size(25.dp), shape = CircleShape, color = Blue) {
                Box(contentAlignment = Alignment.Center) { Text("📷") }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(name, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("${if (gu) "સભ્ય ID" else "Member ID"}: $memberId",
                color = Blue, fontSize = 13.sp)
        }
    }
    if (uploadingPhoto) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    if (cached) {
        Text(if (gu) "સાચવેલી પ્રોફાઇલ" else "Cached profile",
            color = Muted, fontSize = 11.sp)
    }
}

@Composable
internal fun MemberProfileEditActionsUi(
    gu: Boolean,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Surface(color = White, shadowElevation = 5.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            OutlinedButton(onClick = onCancel, enabled = !saving,
                modifier = Modifier.weight(1f).height(43.dp)) {
                Text(if (gu) "રદ કરો" else "Cancel", color = Ink)
            }
            Button(
                onClick = onSave,
                enabled = !saving,
                modifier = Modifier.weight(1.65f).height(43.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Blue)
            ) {
                if (saving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp),
                        color = White, strokeWidth = 2.dp)
                } else {
                    Text(if (gu) "✓ ફેરફારો સાચવો" else "✓ Save Changes",
                        color = White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun MemberProfileBottomNavigationUi(
    gu: Boolean,
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    NavigationBar(containerColor = White, tonalElevation = 7.dp) {
        listOf(
            Triple("👤", "Personal", "વ્યક્તિગત"),
            Triple("👪", "Family", "પરિવાર"),
            Triple("💼", "Professional", "વ્યવસાયિક"),
            Triple("✦", "Specialized", "વિશિષ્ટ")
        ).forEachIndexed { index, tab ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Text(tab.first, fontSize = 20.sp) },
                label = { Text(if (gu) tab.third else tab.second,
                    fontSize = 10.sp, maxLines = 1) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Blue,
                    selectedTextColor = Blue,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                    indicatorColor = Color(0xFFEAF0FF)
                )
            )
        }
    }
}

@Preview(name = "Member profile — English", showBackground = true)
@Composable
private fun MemberProfileEnglishPreview() {
    Column {
        MemberProfileTopBarUi(false, false, false, false, true, {}, {}, {})
        MemberProfileIdentityUi(false, "Example Member", "12345678", null, false, true, {})
        MemberProfileSpecializedTabsUi(false, specialCategories.take(3), "career", {})
        MemberProfileEditActionsUi(false, false, {}, {})
        MemberProfileBottomNavigationUi(false, 0, {})
    }
}

@Preview(name = "Member profile — Gujarati", showBackground = true)
@Composable
private fun MemberProfileGujaratiPreview() {
    Column {
        MemberProfileTopBarUi(true, false, false, true, true, {}, {}, {})
        MemberProfileIdentityUi(true, "ઉદાહરણ સભ્ય", "12345678", null, false, false, {})
        MemberProfileSpecializedTabsUi(true, specialCategories.take(3), "samajik", {})
        MemberProfileEditActionsUi(true, false, {}, {})
        MemberProfileBottomNavigationUi(true, 3, {})
    }
}
```

---

## `tools/pass7_profile_chrome_contract.test.cjs`

```javascript
"use strict";
// Static source contracts only; NOT a Kotlin compiler, Firebase Emulator, or device test.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = (file) => fs.readFileSync(path.join(root, file), "utf8");
const ui = source("app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileChromeUi.kt");
const screen = source("app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt");

const chromeNames = [
  "MemberProfileTopBarUi",
  "MemberProfileSpecializedTabsUi",
  "MemberProfileIdentityUi",
  "MemberProfileEditActionsUi",
  "MemberProfileBottomNavigationUi"
];

test("all five pure UI components are defined and composed by the coordinator", () => {
  for (const name of chromeNames) {
    assert.match(ui, new RegExp(`internal fun ${name}\\(`));
    assert.match(screen, new RegExp(`${name}\\(`));
    assert.equal((ui.match(new RegExp(`internal fun ${name}\\(`, "g")) || []).length, 1);
  }
});

test("chrome UI never accesses account state, Firebase, Firestore, Storage or network", () => {
  assert.doesNotMatch(ui, /import com\.google\.firebase|FirebaseAuth|FirebaseFirestore|FirebaseStorage|FirebaseFunctions|\.collection\(|\.document\(|getHttpsCallable|https?:\/\//);
  assert.doesNotMatch(ui, /onCreate|LaunchedEffect|DisposableEffect|mutableStateOf/);
});

test("approved profile top bar still has Back, centered title, edit toggle and Home", () => {
  assert.match(ui, /ic_kmc_back/);
  assert.match(ui, /ic_kmc_home/);
  assert.match(ui, /Modifier\.weight\(1f\)/);
  assert.match(ui, /55\.dp/);
  assert.match(ui, /if \(!loading && !hasError\)/);
  assert.match(ui, /enabled = canEdit/);
  assert.match(screen, /canEdit = !saving && !quickSaving/);
  assert.match(screen, /onToggleEdit = \{ if \(editing\) cancelEdit\(\) else beginEdit\(\) \}/);
});

test("specialized categories are selected by canonical id; eligibility remains in coordinator", () => {
  assert.match(ui, /selectedId == category\.id/);
  assert.match(ui, /onSelect\(category\.id\)/);
  assert.match(screen, /if \(selectedTab == 3 && !loading && error == null\)/);
  assert.match(screen, /categories = categories/);
  assert.match(screen, /onSelect = \{ selectedSpecial = it \}/);
  assert.match(screen, /val categories = buildList/);
});

test("identity continues to use a localized canonical name and same member ID", () => {
  assert.match(screen, /BilingualText\.fromDocument\(profile, it\)\.display\(language\)/);
  assert.match(screen, /memberId = profile\.str\("memberId"\)/);
  assert.match(screen, /cached = fromCache/);
  assert.match(ui, /clickable\(enabled = !uploadingPhoto, onClick = onPhotoClick\)/);
  assert.match(ui, /if \(uploadingPhoto\)/);
  assert.match(ui, /if \(cached\)/);
});

test("save and bottom tab handlers remain controlled by the coordinator", () => {
  assert.match(screen, /if \(editing && !loading && error == null\)/);
  assert.match(screen, /onCancel = ::cancelEdit/);
  assert.match(screen, /onSave = ::saveAll/);
  assert.match(screen, /onSelect = \{ selectedTab = it \}/);
  assert.match(ui, /enabled = !saving/g);
  assert.match(ui, /onClick = \{ onSelect\(index\) \}/);
  for (const s of ['"Personal"', '"Family"', '"Professional"', '"Specialized"']) assert.ok(ui.includes(s));
});

test("English and Gujarati previews and localized navigation titles are present", () => {
  assert.match(ui, /MemberProfileEnglishPreview/);
  assert.match(ui, /MemberProfileGujaratiPreview/);
  for (const phrase of ["મારી પ્રોફાઇલ", "સભ્ય ID", "પરિવાર", "વ્યવસાયિક", "વિશિષ્ટ", "Saved Changes"]) {
    if (phrase === "Saved Changes") continue;
    assert.ok(ui.includes(phrase), `Missing: ${phrase}`);
  }
  assert.match(ui, /✓ Save Changes/);
  assert.match(ui, /✓ ફેરફારો સાચવો/);
});
```

---

## `tools/step27_contract_test.py`

```python
#!/usr/bin/env python3
"""Step 27 source-level UI/logic regressions; no Android compiler or Firebase needed."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
FEATURES = ROOT / 'app/src/main/java/com/kutchmuslim/enterprise/features'

class Step27Contracts(unittest.TestCase):
    def text(self, feature, filename):
        return (FEATURES / feature / filename).read_text(encoding='utf-8')

    def test_publish_keeps_existing_submission_endpoints(self):
        screen = self.text('publish', 'KmcPublishScreen.kt')
        for callable_name in ['submitCommunityPublicationV2', 'attachCommunityPublicationPhotoV2',
                              'lookupCommunityMemberV2', 'deleteCommunityPublicationV2']:
            self.assertIn(f'"{callable_name}"', screen)
        self.assertIn('PublishUi(', screen)

    def test_publish_review_keeps_backend_authorization(self):
        screen = self.text('publish', 'KmcPublicationReviewScreen.kt')
        self.assertIn('"reviewCommunityPublicationV2"', screen)
        self.assertIn('PublicationReviewDecisionUi(', screen)
        ui = self.text('publish', 'PublicationReviewUi.kt')
        self.assertIn('identityConfirmed', ui)
        self.assertIn('"INCOMPLETE"', ui)
        self.assertIn('"DUPLICATE"', ui)

    def test_family_still_loads_private_consent_based_callable(self):
        repo = self.text('family', 'FamilyRepository.kt')
        screen = self.text('family', 'KmcFamilyTreeScreen.kt')
        self.assertIn('getMyFamilyTreeV2', repo)
        self.assertIn('FamilyTreeUi(', screen)
        self.assertIn('onSelectRelative = ::selectRelative', screen)

    def test_religious_editor_still_keeps_prayer_update_and_validation(self):
        ui = self.text('religious', 'ReligiousUi.kt')
        screen = self.text('religious', 'KmcReligiousScreen.kt')
        self.assertIn('institutionPrayers.flatMap', screen)
        # Since Step 36+, writes go through a server-authorized submission
        # rather than directly updating Firestore from the Android screen.
        self.assertIn('getHttpsCallable("submitInstitutionChangeV2")', screen)
        self.assertIn('MigrationRules.validPhone', screen)
        self.assertIn('coordinates(PublicRecord(', screen)
        self.assertNotIn('FirebaseFirestore.getInstance()', screen)
        self.assertIn('onValueChange(field, "")', ui)  # explicit prayer-time clear
        # Trust became a reviewed/approved institution category in Pass 1.
        self.assertIn('"trusts" -> institutionTrustFields', screen)
        self.assertIn('InstitutionField("trustType"', ui)

    def test_existing_home_card_order_untouched(self):
        file = self.text('home', 'HomeFeatureCatalog.kt')
        names = ['Job', 'Matrimony', 'Emergency', 'Assistance', 'Family Tree',
                 'Publish', 'Masjid / Madresa / Trust', 'Members', 'Loan', 'Donations']
        indices = [file.find('"'+name+'"') for name in names]
        self.assertTrue(all(i >= 0 for i in indices), indices)
        self.assertEqual(indices, sorted(indices))

    def test_ui_files_do_not_own_network_logic(self):
        paths = ['family/FamilyTreeUi.kt', 'religious/ReligiousUi.kt',
                 'publish/PublishUi.kt', 'publish/PublicationReviewUi.kt']
        for path in paths:
            data = (FEATURES / path).read_text(encoding='utf-8')
            with self.subTest(path=path):
                self.assertNotRegex(data, r'\bimport com\.google\.firebase|\.getHttpsCallable\s*\(|FirebaseFirestore\.getInstance')
                self.assertNotRegex(data, r'\bandroid\.content\.Intent|\bandroid\.net\.Uri')

if __name__ == '__main__':
    unittest.main(verbosity=2)
```

---

