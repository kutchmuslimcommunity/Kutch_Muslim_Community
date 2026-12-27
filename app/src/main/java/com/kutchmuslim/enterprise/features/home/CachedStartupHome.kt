package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

/** Same approved Home UI, backed by saved aggregates and allowlisted institution and owner-profile routes.
 * A local lease is not a server token. No live-only route or mutation here. */
@Composable
internal fun CachedStartupHome(
    uid: String,
    numbers: CommunityNumbers?,
    stillAllowed: () -> Boolean,
    scrollState: LazyListState,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onOpenFeature: (String) -> Unit,
    onDrawn: () -> Unit
) {
    val gu = LocalKmcLanguage.current == "gu"
    var notice by remember(uid) { mutableStateOf(false) }
    val allowed by rememberUpdatedState(stillAllowed)
    val blocked: () -> Unit = { if (allowed()) notice = true }
    if (!allowed()) return
    KmcHomeScreen(
        verifiedUid = uid,
        onLanguageChange = { if (allowed()) onLanguageChange(it) },
        onProfile = { if (allowed()) onOpenFeature("profile") },
        onCareerDirectory = { if (allowed()) onOpenFeature("careerDirectory") },
        onMatrimonialDirectory = { if (allowed()) onOpenFeature("matrimonialDirectory") },
        onFeature = { feature ->
            if (allowed()) {
                if (com.kutchmuslim.enterprise.app.navigation.OfflineFeaturePolicy.permits(feature)) onOpenFeature(feature) else blocked()
            }
        },
        onSignOut = { if (allowed()) onSignOut() },
        onHomeDrawn = { if (allowed()) onDrawn() },
        homeScrollState = scrollState,
        cachedOnly = true,
        offlineNumbers = numbers,
        onOfflineRetry = { if (allowed()) onRetry() }
    )
    if (notice && allowed()) AlertDialog(
        onDismissRequest = { notice = false },
        title = { Text(localized(gu, "Verification required", "ચકાસણી જરૂરી")) },
        text = { Text(localized(gu, "Connect to use this feature. Previously saved eligible content is available offline.",
            "આ સુવિધા માટે ઇન્ટરનેટ જોડો. પહેલાં સંગ્રહિત પાત્ર માહિતી ઓફલાઇન ઉપલબ્ધ છે.")) },
        confirmButton = { TextButton(onClick = { notice = false }) { Text(localized(gu, "OK", "બરાબર")) } }
    )
}
