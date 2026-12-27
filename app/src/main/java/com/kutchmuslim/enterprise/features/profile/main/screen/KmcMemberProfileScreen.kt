package com.kutchmuslim.enterprise.features.profile

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

/** Stable entry point used by the existing app navigation. */
@Composable
fun KmcMemberProfileScreen(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onBrowseSpecialized: ((String) -> Unit)? = null,
    openCareer: Boolean = false,
    openMatrimonial: Boolean = false,
    cachedReadOnly: Boolean = false,
    stillAllowed: () -> Boolean = { true }
) {
    val context = LocalContext.current
    val language = rememberUpdatedState(LocalKmcLanguage.current)
    val scope = rememberCoroutineScope()
    val tab = rememberSaveable(verifiedUid, openCareer, openMatrimonial) { mutableIntStateOf(if (openCareer || openMatrimonial) 3 else 0) }
    val specialty = rememberSaveable(verifiedUid, openCareer, openMatrimonial) { mutableStateOf(if (openMatrimonial) "matrimonial" else if (openCareer) "career" else "samajik") }
    val specializedOpen = rememberSaveable(verifiedUid, openCareer, openMatrimonial) { mutableStateOf(openCareer || openMatrimonial) }
    val controller = remember(verifiedUid, context, scope, tab, specialty, specializedOpen, cachedReadOnly) {
        MemberProfileController(verifiedUid, context, scope, tab, specialty, specializedOpen, language, cachedReadOnly)
    }
    BackHandler(enabled = controller.saving) {
        controller.message = controller.label("Saving in progress.", "સાચવણી ચાલુ છે.")
    }
    BackHandler(enabled = !controller.saving && controller.selectedTab == 3 && controller.specializedPageOpen) {
        controller.closeSpecialized()
    }
    val latestAllowed by rememberUpdatedState(stillAllowed)
    if (cachedReadOnly) {
        LaunchedEffect(controller) {
            val saved = MemberProfileFirebaseDataSource.readOwnCachedProfile(verifiedUid)
            if (!latestAllowed() || !controller.authenticated) return@LaunchedEffect
            controller.fromCache = true
            controller.profile = saved.orEmpty()
            controller.error = if (saved == null) controller.label(
                "No saved profile. Connect once to load your profile.",
                "સંગ્રહિત પ્રોફાઇલ નથી. પ્રોફાઇલ મેળવવા ઇન્ટરનેટ જોડો.") else null
            controller.loading = false
            if (saved != null) controller.photoFromStorage() // fromCache prevents a network download
        }
        val requested = controller.selectedSpecial
        LaunchedEffect(controller, requested, controller.specializedPageOpen, controller.specialReloadNonce, controller.loading) {
            if (controller.loading || controller.profile.isEmpty() || !controller.specializedPageOpen || requested == "blood") return@LaunchedEffect
            controller.specialCacheMissing = null
            controller.specialDocuments.remove(requested)
            controller.careerReadIssue = null
            controller.matrimonialReadIssue = null
            val saved = SpecializedProfileFirebaseDataSource.readOwnCached(verifiedUid, requested)
            if (!latestAllowed() || !controller.authenticated || controller.selectedSpecial != requested) return@LaunchedEffect
            if (saved != null) controller.specialDocuments[requested] = saved
            else controller.specialCacheMissing = requested
        }
        if (latestAllowed() && controller.authenticated) {
            CompositionLocalProvider(LocalOfflineOwnerRead provides true) {
                controller.MemberProfileUi(onBack, onHome, onBrowseSpecialized, MemberProfilePhotoActions({}, {}))
            }
        }
    } else {
        val photoActions = controller.bindProfileEffects()
        controller.MemberProfileUi(onBack, onHome, onBrowseSpecialized, photoActions)
    }
}
