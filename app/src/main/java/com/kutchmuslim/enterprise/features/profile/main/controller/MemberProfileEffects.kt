package com.kutchmuslim.enterprise.features.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import androidx.work.WorkInfo

internal class MemberProfilePhotoActions(val takePhoto: () -> Unit, val openGallery: () -> Unit)

/** Android lifecycle and Activity Result wiring, separate from rendering and save logic. */
@Composable
internal fun MemberProfileController.bindProfileEffects(): MemberProfilePhotoActions {
    LaunchedEffect(verifiedUid, authenticated) {
        outboxReady = false
        if (authenticated) {
            try {
                val restored = withContext(Dispatchers.IO) { PrivateProfileSaveOutbox.read(context, verifiedUid) }
                if (authenticated) {
                    pendingMainSave = restored
                    outboxReady = true
                    if (restored != null) ProfileSaveWork.restore(context, verifiedUid, restored.token)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                message = label("Cannot read pending local save. Reopen Profile; editing is paused to protect it.",
                    "બાકી સ્થાનિક સાચવણી વાંચી શકાતી નથી. પ્રોફાઇલ ફરી ખોલો; સંપાદન રોકાયું છે.")
            }
        }
    }
    val pendingToken = pendingMainSave?.token
    LaunchedEffect(verifiedUid, authenticated, pendingToken) {
        val request = pendingMainSave ?: return@LaunchedEffect
        if (!authenticated) return@LaunchedEffect
        ProfileSaveWork.observe(context, verifiedUid, request.token).collect { infos ->
            if (!authenticated || pendingMainSave?.token != request.token) return@collect
            val info = infos.firstOrNull { !it.state.isFinished } ?: infos.firstOrNull { it.state == WorkInfo.State.SUCCEEDED && it.outputData.getString("status") == "saved" } ?: infos.firstOrNull()
            pendingWorkerRunning = info?.state == WorkInfo.State.RUNNING
            when (info?.state) {
                WorkInfo.State.SUCCEEDED -> {
                    val remaining = try { withContext(Dispatchers.IO) { PrivateProfileSaveOutbox.read(context, verifiedUid) } }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            pendingSaveIssue = label("Cannot verify local acknowledgement. Reopen Profile.", "સ્થાનિક પુષ્ટિ તપાસી શકાતી નથી. પ્રોફાઇલ ફરી ખોલો.")
                            return@collect
                        }
                    if (remaining == null) finishBackgroundSave(request, info.outputData.getString("status") == "saved")
                    else pendingSaveIssue = label("Pending save retained. Retry or check server details.", "બાકી સાચવણી જળવાઈ છે. ફરી પ્રયાસ કરો અથવા સર્વરની વિગતો તપાસો.")
                }
                WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                    val status = info.outputData.getString("status")
                    pendingSaveIssue = careerIssueText(status, gu) ?: matrimonialIssueText(status, gu) ?: when (status) {
                        "ABORTED" -> label("Server profile changed. Pending save retained; check server details before discarding.", "સર્વર પ્રોફાઇલ બદલાઈ છે. બાકી સાચવણી જળવાઈ છે; રદ કરતાં પહેલાં વિગતો તપાસો.")
                        "account" -> label("Sign in to the same account to synchronize.", "સિંક કરવા એ જ એકાઉન્ટમાં લૉગિન કરો.")
                        "INVALID_ARGUMENT" -> label("The server rejected one or more Profile fields. Pending changes are retained. [INVALID_ARGUMENT]", "સર્વરે એક અથવા વધુ વિગતો નકારી છે. બાકી ફેરફારો જળવાયા છે. [INVALID_ARGUMENT]")
                        "PERMISSION_DENIED" -> label("Server denied access to this Profile update. Check account permissions. [PERMISSION_DENIED]", "સર્વરે આ પ્રોફાઇલ ફેરફારની પરવાનગી નકારી છે. [PERMISSION_DENIED]")
                        else -> label("Save not confirmed. Pending data retained; retry or check server details.", "સાચવણીની પુષ્ટિ નથી. બાકી ડેટા જળવાયો છે; ફરી પ્રયાસ કરો અથવા વિગતો તપાસો.") + " [${status ?: "UNCONFIRMED"}]"
                    }
                }
                WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> pendingSaveIssue = null
                null -> Unit
            }
        }
    }
    DisposableEffect(verifiedUid, authenticated) {
        if (!authenticated) {
            clearQuickPreferences()
            pendingMainSave = null
            pendingWorkerRunning = false
            profile = emptyMap()
            loading = false
            error = label("Please sign in again", "ફરી લૉગિન કરો")
            onDispose { }
        } else {
            var active = true
            val registration = MemberProfileRepository.observe(verifiedUid) { event ->
                if (!active || MemberProfileRepository.currentUid() != verifiedUid) return@observe
                loading = false
                when (event) {
                    is MemberProfileRepository.ProfileEvent.Failed -> {
                        if (event.temporary && profile.isNotEmpty()) {
                            fromCache = true
                            message = label("Offline. Showing cached profile. Reopen to retry.", "ઓફલાઇન. સાચવેલી પ્રોફાઇલ દેખાય છે. ફરી ખોલો.")
                        } else {
                            profile = emptyMap()
                            error = label("Unable to load profile", "પ્રોફાઇલ લોડ થઈ નથી")
                            clearQuickPreferences()
                        }
                    }
                    MemberProfileRepository.ProfileEvent.CacheMiss -> {
                        fromCache = true
                        if (profile.isEmpty()) error = label("No cached profile. Connect to the internet.", "સાચવેલી પ્રોફાઇલ નથી. ઇન્ટરનેટથી જોડાઓ.")
                    }
                    MemberProfileRepository.ProfileEvent.Missing -> {
                        clearQuickPreferences()
                        profile = emptyMap()
                        error = label("Member profile not found", "સભ્ય પ્રોફાઇલ મળી નથી")
                    }
                    is MemberProfileRepository.ProfileEvent.Content -> {
                        val saved = event.values
                        val signedIn = MemberProfileRepository.currentIdentity()
                        if (!MemberProfileIdentity.matches(
                                profileMemberId = saved["memberId"] as? String,
                                profileMobile = saved["mobile"] as? String,
                                expectedUid = verifiedUid,
                                signedInUid = signedIn?.uid,
                                signedInEmail = signedIn?.email,
                                signedInPhoneNumber = signedIn?.phoneNumber
                            )) {
                            clearQuickPreferences()
                            profile = emptyMap()
                            error = label("Member identity mismatch", "સભ્ય ઓળખ મેળ ખાતી નથી")
                        } else {
                            profile = saved
                            fromCache = event.fromCache
                            error = null
                            reconcileQuickPreferences()
                        }
                    }
                }
            }
            onDispose { active = false; registration.remove() }
        }
    }

    val identityReady = authenticated && profile.isNotEmpty() && error == null
    LaunchedEffect(verifiedUid, identityReady, fromCache, profile.str("profilePhotoPath")) {
        if (identityReady) photoFromStorage() else {
            ++photoGeneration
            avatar = null
        }
    }

    fun openPhoto(uri: Uri, after: () -> Unit = {}) {
        if (!authenticated || photoLoading || uploadingPhoto) { after(); return }
        photoLoading = true
        conversionScope.launch {
            try {
                val decoded = withContext(Dispatchers.IO) { decodeImage(context, uri) }
                if (authenticated) {
                    photoEditor = decoded
                    if (decoded == null) message = label("Could not open photo", "ફોટો ખોલી શકાયો નથી")
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (authenticated) message = label("Could not open photo", "ફોટો ખોલી શકાયો નથી")
            } finally {
                photoLoading = false
                after()
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) openPhoto(uri)
    }

    val camera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { captured ->
        val file = cameraFile

        cameraFile = null
        if (captured && file != null) openPhoto(Uri.fromFile(file)) { file.delete() }
        else file?.delete()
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

    LaunchedEffect(loading, error, categories.map { it.id }) {
        if (!loading && error == null && categories.none {
                it.id == selectedSpecial
            }
        ) {
            selectedSpecial = categories.firstOrNull()?.id.orEmpty()
            specializedPageOpen = false
        }
    }

    // Direct Jobs entry starts before the member document is available. Restart when eligibility resolves.
    val selectedSpecialEligible = categories.any { it.id == selectedSpecial }
    DisposableEffect(verifiedUid, selectedSpecial, selectedTab, specializedPageOpen, authenticated, specialReloadNonce, editing, selectedSpecialEligible) {
        var active = true
        val requestedType = selectedSpecial
        val careerOpen = authenticated && specializedPageOpen && selectedTab == 3 &&
            requestedType == "career" && selectedSpecialEligible
        // A first read is also needed if Career was opened during an existing edit session.
        val observeCareer = careerOpen && (!editing || "career" !in specialDocuments)
        if (observeCareer) careerReadIssue = null
        val careerTimeout = if (observeCareer && "career" !in specialDocuments) conversionScope.launch {
            delay(12_000L)
            if (active && MemberProfileRepository.currentUid() == verifiedUid &&
                "career" !in specialDocuments && careerReadIssue == null) {
                careerReadIssue = CareerReadIssue.TIMEOUT
                android.util.Log.w("KMCareerRead", CareerReadIssue.TIMEOUT.diagnosticCode)
            }
        } else null
        val careerListener = if (observeCareer) SpecializedProfileFirebaseDataSource.observeCareer(verifiedUid) { event ->
            if (active && MemberProfileRepository.currentUid() == verifiedUid &&
                (!editing || "career" !in specialDocuments)) {
                when (event) {
                    CareerReadEvent.CacheMiss -> Unit
                    is CareerReadEvent.Content -> {
                        careerTimeout?.cancel()
                        val previous = MemberProfileRepository.revisionMillis(specialDocuments["career"]?.get("updatedAt")) ?: -1L
                        val next = MemberProfileRepository.revisionMillis(event.values["updatedAt"]) ?: -1L
                        if (next >= previous) specialDocuments["career"] = event.values
                        careerReadIssue = null
                    }
                    is CareerReadEvent.Failed -> {
                        careerTimeout?.cancel()
                        careerReadIssue = event.issue
                        if (event.issue.invalidatesContent) specialDocuments.remove("career")
                        android.util.Log.w("KMCareerRead", event.issue.diagnosticCode)
                    }
                }
            }
        } else null
        val matrimonialOpen = authenticated && specializedPageOpen && selectedTab == 3 &&
            requestedType == "matrimonial" && selectedSpecialEligible
        // A first read is also needed if Career was opened during an existing edit session.
        val observeMatrimonial = matrimonialOpen && (!editing || "matrimonial" !in specialDocuments)
        if (observeMatrimonial) matrimonialReadIssue = null
        val matrimonialTimeout = if (observeMatrimonial && "matrimonial" !in specialDocuments) conversionScope.launch {
            delay(12_000L)
            if (active && MemberProfileRepository.currentUid() == verifiedUid &&
                "matrimonial" !in specialDocuments && matrimonialReadIssue == null) {
                matrimonialReadIssue = CareerReadIssue.TIMEOUT
                android.util.Log.w("KMMatrimonialRead", "MATRIMONIAL_READ_TIMEOUT")
            }
        } else null
        val matrimonialListener = if (observeMatrimonial) SpecializedProfileFirebaseDataSource.observeMatrimonial(verifiedUid) { event ->
            if (active && MemberProfileRepository.currentUid() == verifiedUid &&
                (!editing || "matrimonial" !in specialDocuments)) {
                when (event) {
                    CareerReadEvent.CacheMiss -> Unit
                    is CareerReadEvent.Content -> {
                        matrimonialTimeout?.cancel()
                        val previous = MemberProfileRepository.revisionMillis(specialDocuments["matrimonial"]?.get("updatedAt")) ?: -1L
                        val next = MemberProfileRepository.revisionMillis(event.values["updatedAt"]) ?: -1L
                        if (next >= previous) specialDocuments["matrimonial"] = event.values
                        matrimonialReadIssue = null
                    }
                    is CareerReadEvent.Failed -> {
                        matrimonialTimeout?.cancel()
                        matrimonialReadIssue = event.issue
                        if (event.issue.invalidatesContent) specialDocuments.remove("matrimonial")
                        android.util.Log.w("KMMatrimonialRead", "MATRIMONIAL_READ_${event.issue.name}")
                    }
                }
            }
        } else null
        if (authenticated && specializedPageOpen && selectedTab == 3 && requestedType !in setOf("blood", "career", "matrimonial") && selectedSpecialEligible && requestedType !in specialDocuments) {
            MemberProfileRepository.readSpecialized(verifiedUid, requestedType) { result ->
                if (!active || MemberProfileRepository.currentUid() != verifiedUid) return@readSpecialized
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
        onDispose { active = false; careerTimeout?.cancel(); careerListener?.remove(); matrimonialTimeout?.cancel(); matrimonialListener?.remove() }
    }

    return MemberProfilePhotoActions(::takePhoto) { gallery.launch("image/*") }
}
