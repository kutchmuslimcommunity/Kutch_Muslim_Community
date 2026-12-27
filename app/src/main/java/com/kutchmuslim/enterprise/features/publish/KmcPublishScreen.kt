package com.kutchmuslim.enterprise.features.publish

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.material3.Text
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.features.shared.*

@Composable fun KmcPublishScreen(verifiedUid:String,onBack:()->Unit,onHome:()->Unit, localOnly:Boolean = false) {
    val gu=isGujarati();val context=LocalContext.current
    var tab by remember(verifiedUid) {mutableIntStateOf(0)}
    var history by remember(verifiedUid) {mutableStateOf(true)}
    var showAll by remember(verifiedUid) {mutableStateOf(false)}
    var reviewMode by remember(verifiedUid) { mutableStateOf(false) }
    var canReview by remember(verifiedUid) { mutableStateOf(false) }
    var contactConsent by remember(verifiedUid) { mutableStateOf(false) }
    LaunchedEffect(verifiedUid, localOnly) {
        canReview = false
        if (!localOnly) PublicationRepository.reviewerClaim(verifiedUid) { canReview = it }
    }
    val drafts=remember(verifiedUid) {List(3){mutableStateMapOf<String,String>()}}
    val bilingualDrafts=remember(verifiedUid) {List(3){mutableStateMapOf<String,BilingualText>()}}
    val conversionJobs=remember(verifiedUid) {mutableMapOf<String,Job>()}
    val conversionScope=rememberCoroutineScope()
    val conversionRepository=remember {BilingualConversionRepository()}
    fun updateBilingual(sourceTab:Int,key:String,input:String) {
        val token="$sourceTab:$key"
        conversionJobs.remove(token)?.cancel()
        val draft=BilingualText.fromInput(input)
        bilingualDrafts[sourceTab][key]=draft
        val spec=PublicationBilingualFields.spec(key) ?: return
        if (draft.sourceLanguage !in setOf("en","gu") || draft.originalText.length < 2) return
        if (draft.originalText.length > minOf(spec.second,800)) {
            bilingualDrafts[sourceTab][key]=draft.copy(counterpartStatus="unavailable")
            return
        }
        if (localOnly) return
        conversionJobs[token]=conversionScope.launch {
            delay(650)
            val suggested=conversionRepository.suggest(draft.originalText,spec.first)
            if (bilingualDrafts[sourceTab][key]==draft) {
                bilingualDrafts[sourceTab][key]=if(suggested==null)
                    draft.copy(counterpartStatus="unavailable") else draft.withSuggestion(suggested)
            }
        }
    }
    fun clearBilingual(sourceTab:Int) {
        conversionJobs.filterKeys {it.startsWith("$sourceTab:")}.values.forEach { it.cancel() }
        conversionJobs.keys.removeAll {it.startsWith("$sourceTab:")}
        bilingualDrafts[sourceTab].clear()
    }
    val values=drafts[tab]
    fun value(key:String)=values[key].orEmpty()
    var editing by remember(verifiedUid) {mutableStateOf<PublicRecord?>(null)}
    val draftPhotos = remember(verifiedUid) { mutableStateMapOf<Int, Boolean>() }
    var editPhoto by remember(verifiedUid) { mutableStateOf<ByteArray?>(null) }
    var editBackup by remember(verifiedUid) { mutableStateOf<PublicationDraftSnapshot?>(null) }
    var ready by remember(verifiedUid) { mutableStateOf(false) }
    var loadFailed by remember(verifiedUid) { mutableStateOf(false) }
    val selectedPhoto = if (editing != null) editPhoto != null else draftPhotos[tab] == true
    var busy by remember(verifiedUid) {mutableStateOf(false)}
    var fetching by remember(verifiedUid) {mutableStateOf(false)}
    var notice by remember(verifiedUid) {mutableStateOf("")}
    var delete by remember(verifiedUid) {mutableStateOf<PublicRecord?>(null)}
    val kind=listOf("death","job","event")[tab]
    val kinds = listOf("death", "job", "event")
    fun snapshot(index: Int) = PublicationDraftSnapshot(PublicationFormLogic.fields(drafts[index].toMap()),
        bilingualDrafts[index].toMap(), index == 1 && contactConsent)
    fun restore(index: Int, data: PublicationDraftSnapshot) {
        drafts[index].clear(); drafts[index].putAll(data.fields)
        clearBilingual(index); bilingualDrafts[index].putAll(data.translations)
        if(index == 1) contactConsent = data.consent
    }
    fun finishEdit() {
        editBackup?.let { restore(tab,it) }
        editBackup = null; editPhoto = null; editing = null
    }
    LaunchedEffect(verifiedUid) {
        PublicationDraftStore.install(context)
        try {
            kinds.forEachIndexed { index, category ->
                val (draft, photo) = PublicationDraftStore.load(context,verifiedUid,category)
                if(draft != null) restore(index,draft)
                draftPhotos[index] = photo
            }
            ready = true
        } catch(e: CancellationException) { throw e }
        catch (_: Exception) { loadFailed = true; notice = bilingual(gu,"Unable to open private drafts. Reopen Publish to retry.","ખાનગી ડ્રાફ્ટ ખોલી શકાયા નથી. ફરી પ્રયાસ કરો.") }
    }
    LaunchedEffect(verifiedUid,ready) {
        if (ready) {
            val previous = kinds.indices.map(::snapshot).toMutableList()
            snapshotFlow { if (editing != null || busy) null else kinds.indices.map(::snapshot) }.collect { snapshots ->
                snapshots?.forEachIndexed { index, draft ->
                    if (previous[index] != draft) {
                        previous[index] = draft
                        PublicationDraftStore.persist(context,verifiedUid,kinds[index],draft) {
                            notice = bilingual(gu,"Local draft could not be saved.","સ્થાનિક ડ્રાફ્ટ સાચવી શકાયો નથી.")
                        }
                    }
                }
            }
        }
    }
    val localViews = remember(verifiedUid) { mutableStateMapOf<Int, PublicationLocalView>() }
    val limits = remember(verifiedUid) { mutableStateMapOf<Int, Int>() }
    LaunchedEffect(verifiedUid) {
        PublicationSyncWork.sessionChanges.collect {
            if (!PublicationSyncWork.canAccess(verifiedUid)) {
                conversionJobs.values.forEach { job -> job.cancel() }; conversionJobs.clear()
                localViews.clear(); drafts.forEach { it.clear() }; bilingualDrafts.forEach { it.clear() }; draftPhotos.clear()
                editPhoto = null; editing = null; editBackup = null; ready = false; loadFailed = true
                notice = bilingual(gu,"Publication access changed. Reopen after signing in.","પ્રકાશન ઍક્સેસ બદલાઈ છે. ફરી સાઇન ઇન કરીને ખોલો.")
            }
        }
    }
    kinds.forEachIndexed { index, category ->
        val limit = limits[index] ?: 20
        LaunchedEffect(verifiedUid, limit) {
                try {
                    PublicationOfflineStore.observe(context, verifiedUid, category, limit).collect { view ->
                        localViews[index] = view
                    }
                } catch(e: CancellationException) { throw e }
                catch (_: Exception) {
                    if (!PublicationSyncWork.canAccess(verifiedUid)) {
                        localViews.clear(); drafts.forEach { it.clear() }; bilingualDrafts.forEach { it.clear() }; draftPhotos.clear()
                        editPhoto = null; editing = null; editBackup = null; ready = false; loadFailed = true
                    }
                    notice = bilingual(gu,"Private history unavailable. Reopen Publish.","ખાનગી ઇતિહાસ ઉપલબ્ધ નથી. ફરી ખોલો.")
                }
        }
    }
    val visible = if (showAll) kinds.indices.toList() else listOf(tab)
    LaunchedEffect(verifiedUid, history, tab, showAll) {
        if (history) visible.forEach { PublicationSyncWork.request(context, verifiedUid, kinds[it]) }
    }
    fun refreshVisible() { visible.forEach { PublicationSyncWork.request(context, verifiedUid, kinds[it]) } }
    val photoRequestTab = remember(verifiedUid) { mutableIntStateOf(0) }
    val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri ->
        if (uri != null && ready && !busy) {
            val sourceTab = photoRequestTab.intValue
            val isEdit = editing != null
            busy = true
            conversionScope.launch {
                try {
                    if(isEdit) editPhoto = PublicationDraftStore.readPhoto(context,uri)
                    else {
                        if (PublicationDraftStore.hasAttempt(context,verifiedUid,kinds[sourceTab])) {
                            notice = bilingual(gu,"Retry the previous submission before changing its photo.","ફોટો બદલતા પહેલાં અગાઉની વિનંતી ફરી મોકલો.")
                        } else { PublicationDraftStore.storePhoto(context,verifiedUid,kinds[sourceTab],uri); draftPhotos[sourceTab] = true }
                    }
                } catch(e: CancellationException) { throw e }
                catch (_: Exception) { notice = bilingual(gu,"Unable to save JPEG (max 3 MB)","JPEG સાચવી શકાયો નથી (મહત્તમ 3 MB)") }
                finally { busy = false }
            }
        }
    }
    fun persistCurrentDraft() {
        if (ready && editing == null && !busy) PublicationDraftStore.persist(context,verifiedUid,kinds[tab],snapshot(tab)) {
            notice = bilingual(gu,"Local draft could not be saved.","સ્થાનિક ડ્રાફ્ટ સાચવી શકાયો નથી.")
        }
    }
    fun fail(message:String){busy=false;notice=message}
    fun save() {
        if(busy || !ready || localViews[tab] == null || (localOnly && editing != null))return
        if(!PublicationSyncWork.canAccess(verifiedUid)){notice=bilingual(gu,"Sign in again","ફરી સાઇન ઇન કરો");return}
        PublicationFormLogic.validate(tab, values, gu)?.let { notice = it; return }
        val activeTranslations=bilingualDrafts[tab].filterKeys { PublicationBilingualFields.allows(kind,it) }
            .filter { (key,draft) -> draft.originalText.isNotBlank() && draft.originalText==value(key).trim()
                && draft.sourceLanguage in setOf("en","gu") }
        if(activeTranslations.any { (_,draft) -> draft.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(draft.counterpart) !=
                (if(draft.sourceLanguage=="en") "gu" else "en") }) {
            notice=bilingual(gu,"Please correct the other-language text","બીજી ભાષાનું લખાણ સુધારો")
            return
        }
        busy=true;notice=""
        val sourceTab=tab
        conversionJobs.filterKeys { it.startsWith("$sourceTab:") }.values.forEach { it.cancel() }
        val edit=editing
        val payload=PublicationFormLogic.payload(sourceTab, values, activeTranslations.mapValues {it.value.toPayload()}, contactConsent)
        val frozenSnapshot = snapshot(sourceTab)
        if(edit!=null) {
            payload["id"]=edit.id
            payload["revision"]=(edit.fields["revision"] as? Number)?.toInt() ?: 0
        }
        conversionScope.launch {
            try {
                if (edit == null) {
                    val requestId = PublicationOfflineStore.enqueue(context, verifiedUid, kinds[sourceTab], frozenSnapshot, payload)
                    if (requestId == null) {
                        PublicationDraftStore.frozenDraft(context,verifiedUid,kinds[sourceTab])?.let { restore(sourceTab,it) }
                        fail(bilingual(gu,"Previous submission unresolved. Retry the original details.","પહેલાની વિનંતી બાકી છે. મૂળ વિગતો ફરી મોકલો.")); return@launch
                    }
                    // The draft was atomically moved; never clear a subsequent draft when an older request completes.
                    drafts[sourceTab].clear(); clearBilingual(sourceTab); draftPhotos[sourceTab] = false
                    if (sourceTab == 1) contactConsent = false
                    // Read back committed local state before reporting success; no server confirmation claimed.
                    localViews[sourceTab] = PublicationOfflineStore.view(context, verifiedUid, kinds[sourceTab], limits[sourceTab] ?: 20)
                    PublicationSyncWork.request(context, verifiedUid, kinds[sourceTab])
                    busy = false; history = true
                    notice = bilingual(gu,"Saved on device; waiting for server confirmation.","ઉપકરણમાં સાચવ્યું; સર્વરની પુષ્ટિ બાકી છે.")
                    return@launch
                }
                val photo = editPhoto
                PublicationRepository.submit(verifiedUid, payload, photo) { outcome ->
                    if (outcome in setOf(PublicationRepository.Submission.FAILED, PublicationRepository.Submission.INVALID_RESPONSE,
                            PublicationRepository.Submission.PHOTO_UNAVAILABLE, PublicationRepository.Submission.PHOTO_PENDING, PublicationRepository.Submission.PHOTO_FAILED)) {
                        fail(bilingual(gu,"Unable to confirm edit. Check connection and refresh.","સુધારાની પુષ્ટિ થઈ નથી. કનેક્શન તપાસો."))
                    } else {
                        finishEdit(); busy = false; history = true
                        notice = bilingual(gu,"Changes saved", "ફેરફારો સાચવ્યા")
                        refreshVisible()
                    }
                }
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { fail(bilingual(gu,"Unable to prepare saved submission. Please retry.","સાચવેલી વિનંતી તૈયાર થઈ નથી. ફરી પ્રયાસ કરો.")) }
        }
    }
    if (loadFailed) {
        MemberScreen("Publish", "પ્રકાશિત કરો", onBack, onHome) { Text(notice) }
        return
    }
    if (reviewMode) {
        KmcPublicationReviewScreen(onBack = { reviewMode = false }, onHome = onHome)
        return
    }
    PublishUi(
        state = PublishUiState(
            gu = gu, tab = tab, history = history, showAll = showAll, canReview = canReview && !localOnly,
            contactConsent = contactConsent, busy = busy || !ready, fetching = fetching,
            notice = notice.ifBlank { when {
                localOnly -> bilingual(gu,"Offline — saved publications and queued submissions only.","ઓફલાઇન — સાચવેલ પ્રકાશનો અને બાકી વિનંતીઓ.")
                visible.any { localViews[it]?.known == false } -> bilingual(gu,"History not downloaded yet. Connect and refresh.","ઇતિહાસ હજી ડાઉનલોડ થયો નથી. જોડાઈને રિફ્રેશ કરો.")
                else -> ""
            } }, values = values,
            bilingualFields = bilingualDrafts[tab], isEditing = editing != null,
            hasPhoto = selectedPhoto,
            records = visible.flatMap { index -> localViews[index]?.records.orEmpty().take(limits[index] ?: 20) },
            loading = visible.any { localViews[it] == null },
            more = visible.any { localViews[it]?.more == true },
            error = if (visible.any { localViews[it]?.known == false && localViews[it]?.records.isNullOrEmpty() }) "history-not-downloaded" else null
        ),
        actions = PublishUiActions(
            onReview = { if (!localOnly) reviewMode = true },
            loadCachedPhoto = { record -> PublicationPhotoCache.read(context,verifiedUid,record) },
            onTab = { next ->
                if (ready && !busy && !fetching) {
                    if (tab != next) {
                        if (editing != null) finishEdit()
                        editing = null; notice = ""
                    }
                    tab = next; showAll = false
                }
            },
            onHistory = { nextHistory ->
                if (ready && !busy && !fetching && localViews[tab] != null) {
                    if (nextHistory && editing != null) {
                        finishEdit()
                    }
                    if (nextHistory) persistCurrentDraft()
                    history = nextHistory
                    if (!nextHistory) { showAll = false; notice = "" }
                }
            },
            onShowAll = { showAll = !showAll },
            onEdit = editAction@ { record ->
                if (localOnly || localViews[kinds.indexOf(record.text("kind"))]?.queued == true) { notice = bilingual(gu,"Connect to edit a server publication; finish queued submission first.","સુધારા માટે જોડાઓ; બાકી વિનંતી પૂર્ણ કરો."); return@editAction }
                val targetTab = kinds.indexOf(record.text("kind")).takeIf { it >= 0 } ?: tab
                tab = targetTab
                showAll = false
                editBackup = snapshot(targetTab)
                val targetValues = drafts[targetTab]
                targetValues.clear()
                clearBilingual(targetTab)
                record.fields.forEach { (key, v) -> if (v is String) targetValues[key] = v }
                PublicationBilingualFields.perKind[kinds[targetTab]].orEmpty().forEach { key ->
                    val raw = targetValues[key].orEmpty()
                    if (raw.isNotBlank()) bilingualDrafts[targetTab][key] = BilingualText.fromDocument(record.fields, key)
                }
                if (targetValues["description"].isNullOrBlank()) targetValues["description"] = record.text("text")
                if (targetTab == 1) contactConsent = record.fields["contactConsent"] == true
                editing = record; editPhoto = null; history = false; notice = ""
            },
            onDelete = { if (!localOnly) delete = it else notice = bilingual(gu,"Connect to delete a server publication.","દૂર કરવા ઇન્ટરનેટ જોડો.") },
            onRefresh = ::refreshVisible,
            onLoadMore = { visible.forEach { limits[it] = (limits[it] ?: 20) + 20 } },
            onField = { key, newValue ->
                if (!busy && ready) {
                values[key] = newValue
                if (PublicationBilingualFields.allows(kind,key)) updateBilingual(tab,key,newValue)
                if (key == "aadhaar") {
                    values["nameOfDeceased"] = ""
                    updateBilingual(tab,"nameOfDeceased","")
                }
                }
            },
            onCounterpart = {key,newValue ->
                val token="$tab:$key"
                conversionJobs.remove(token)?.cancel()
                val source=bilingualDrafts[tab][key]
                    ?: BilingualText.fromInput(value(key))
                if(!busy && ready && PublicationBilingualFields.allows(kind,key))
                    bilingualDrafts[tab][key]=source.withManualCounterpart(newValue)
            },
            onLookupMember = lookup@ {
                if (localOnly) { notice = bilingual(gu,"Connect to fetch member; enter the name manually for review.","સભ્ય શોધવા જોડાઓ; ચકાસણી માટે નામ દાખલ કરો."); return@lookup }
                fetching = true
                val requested = value("aadhaar")
                val source = values
                PublicationRepository.lookupMember(requested) { name ->
                    fetching = false
                    if (source["aadhaar"] == requested) {
                        source["nameOfDeceased"] = name.orEmpty()
                        updateBilingual(0, "nameOfDeceased", name.orEmpty())
                        if (name.isNullOrBlank()) notice = bilingual(gu,
                            "Member details are private; enter the name for moderator verification.",
                            "સભ્યની વિગતો ખાનગી છે; ચકાસણી માટે નામ દાખલ કરો.")
                    }
                }
            },
            onContactConsent = { if (!busy && ready) contactConsent = it },
            onDate = {
                showPublicationDatePicker(context, tab == 0, value("date"), gu) { date -> values["date"] = date }
            },
            onPhoto = { photoRequestTab.intValue = tab; photoPicker.launch("image/jpeg") },
            onCancelEdit = { finishEdit() },
            onSubmit = ::save
        ),
        onBack = { persistCurrentDraft(); onBack() },
        onHome = { persistCurrentDraft(); onHome() }
    )
    delete?.let { record ->
        PublishDeleteDialogUi(record, gu, busy,
            onConfirm = {
                busy = true
                PublicationRepository.delete(verifiedUid, record.id) { success ->
                    busy = false
                    delete = null
                    if (success) {
                        val targetTab = kinds.indexOf(record.text("kind")).takeIf { it >= 0 } ?: tab
                        PublicationSyncWork.request(context, verifiedUid, kinds[targetTab])
                    }
                    else {
                        notice = bilingual(gu, "Unable to delete this submission", "આ નોંધ દૂર કરી શકાઈ નથી")
                        history = true
                    }
                }
            },
            onDismiss = { delete = null }
        )
    }
}
