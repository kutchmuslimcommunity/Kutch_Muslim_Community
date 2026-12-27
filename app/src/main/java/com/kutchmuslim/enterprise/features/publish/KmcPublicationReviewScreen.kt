package com.kutchmuslim.enterprise.features.publish

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.*

/** Reviewer state and server calls, intentionally independent of publication layout. */
@Composable
internal fun KmcPublicationReviewScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var tab by remember { mutableIntStateOf(0) }
    val kind = listOf("death", "job", "event")[tab]
    val pages = remember(kind) {
        CallablePages("listPendingCommunityPublicationsV2", { mapOf("kind" to kind) })
    }
    var selected by remember { mutableStateOf<Pair<PublicRecord, String>?>(null) }
    var identityConfirmed by remember { mutableStateOf(false) }
    var rejectionReason by remember { mutableStateOf("INCOMPLETE") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    LaunchedEffect(pages) { pages.load() }

    PublicationReviewUi(gu, tab, pages.rows, pages.loading, pages.more, pages.error,
        notice, busy,
        onTab = { if (!busy) tab = it },
        onRefresh = pages::refresh,
        onMore = pages::load,
        onDecision = { record, action ->
            selected = record to action
            if (action == "approve") identityConfirmed = false
        },
        onBack = onBack, onHome = onHome)
    selected?.let { (row, action) ->
        PublicationReviewDecisionUi(gu, row, action, identityConfirmed, rejectionReason, busy,
            onIdentityConfirmed = { identityConfirmed = it },
            onRejectionReason = { rejectionReason = it },
            onConfirm = {
                busy = true
                notice = ""
                val revision = (row.fields["revision"] as? Number)?.toInt() ?: 0
                PublicationReviewRepository.decide(
                    id = row.id, revision = revision, kind = row.text("kind"),
                    action = action, identityConfirmed = identityConfirmed,
                    rejectionReason = rejectionReason
                ) { success ->
                    busy = false
                    selected = null
                    if (success) {
                        pages.refresh()
                        notice = bilingual(gu, "Review recorded", "સમીક્ષા નોંધાઈ")
                    } else {
                        notice = bilingual(gu, "Unable to review; refresh and retry",
                            "સમીક્ષા થઈ નથી; ફરી પ્રયત્ન કરો")
                    }
                }
            },
            onDismiss = { selected = null })
    }
}
