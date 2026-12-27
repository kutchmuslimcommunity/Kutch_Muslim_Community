package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import java.io.File

/** UID-scoped state; no screen rendering or Firebase writes. */
internal val LocalOfflineOwnerRead = staticCompositionLocalOf { false }

internal open class MemberProfileState(
    val verifiedUid: String,
    val context: Context,
    val conversionScope: CoroutineScope,
    selectedTabState: MutableIntState,
    selectedSpecialState: MutableState<String>,
    specializedPageState: MutableState<Boolean>,
    private val languageState: State<String>
) {
    val language: String get() = languageState.value
    val gu: Boolean get() = language == "gu"
    var profile by mutableStateOf<Map<String, Any?>>(emptyMap())
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    var fromCache by mutableStateOf(false)
    var editing by mutableStateOf(false)
    var editBaseline: MainProfileEditBaseline? = null
    var saving by mutableStateOf(false)
    var outboxReady by mutableStateOf(false)
    var pendingSaveIssue by mutableStateOf<String?>(null)
    var pendingWorkerRunning by mutableStateOf(false)
    var pendingMainSave by mutableStateOf<PendingMainProfileSave?>(null)
    var quickQueue by mutableStateOf(QuickPreferenceQueue())
    val quickSaving: Boolean get() = quickQueue.pending.isNotEmpty()
    var uploadingPhoto by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)

    var selectedTab by selectedTabState
    var selectedSpecial by selectedSpecialState
    var specializedPageOpen by specializedPageState

    val draft = mutableStateMapOf<String, String>()
    val dependentDraft = mutableStateListOf<Dependent>()

    val specialDocuments = mutableStateMapOf<String, Map<String, Any?>>()
    var specialReloadNonce by mutableIntStateOf(0)
    var specialCacheMissing by mutableStateOf<String?>(null)
    var careerReadIssue by mutableStateOf<CareerReadIssue?>(null)
    var matrimonialReadIssue by mutableStateOf<CareerReadIssue?>(null)
    val specialDraft = mutableStateMapOf<String, String>()
    val modifiedSpecial = mutableStateMapOf<String, Boolean>()
    val structuredDraft = mutableStateMapOf<String, List<Map<String, String>>>()
    val bilingualDraft = mutableStateMapOf<String, BilingualText>()
    val conversionJobs = mutableMapOf<String, Job>()
    val conversionRepository = BilingualConversionRepository()
    var publishingMatrimonial by mutableStateOf(false)

    var avatar by mutableStateOf<Bitmap?>(null)
    var photoLoading by mutableStateOf(false)
    @Volatile var photoGeneration = 0L

    var photoPicker by mutableStateOf(false)
    var photoEditor by mutableStateOf<Bitmap?>(null)
    var cameraFile by mutableStateOf<File?>(null)
    var pickingDateFor by mutableStateOf<String?>(null)
    var loadingDependentId by mutableStateOf<String?>(null)
}
