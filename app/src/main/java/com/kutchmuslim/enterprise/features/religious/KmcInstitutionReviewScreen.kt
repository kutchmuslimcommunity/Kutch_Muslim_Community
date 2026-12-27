package com.kutchmuslim.enterprise.features.religious

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** State/controller only. Review decisions are server-authorized and revision-checked. */
@Composable
internal fun KmcInstitutionReviewScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var tab by remember { mutableIntStateOf(0) }
    val category = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> "trusts" }
    val pages = remember(category) {
        CallablePages("listPendingInstitutionChangesV2", { mapOf("category" to category) })
    }
    var selected by remember { mutableStateOf<Pair<PublicRecord, String>?>(null) }
    var rejectionReason by remember { mutableStateOf("UNVERIFIED") }
    var acknowledged by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    LaunchedEffect(pages) { pages.load() }

    InstitutionReviewUi(
        gu = gu, tab = tab, rows = pages.rows, loading = pages.loading,
        more = pages.more, error = pages.error, notice = notice, busy = busy,
        onTab = { if (!busy) { tab = it; selected = null; notice = "" } },
        onRefresh = pages::refresh, onMore = pages::load,
        onDecision = { row, action ->
            if (!busy) {
                selected = row to action
                acknowledged = false
                rejectionReason = "UNVERIFIED"
            }
        },
        onBack = onBack, onHome = onHome
    )
    selected?.let { (record, action) ->
        InstitutionReviewDecisionUi(
            gu = gu, record = record, action = action,
            reason = rejectionReason, acknowledged = acknowledged, busy = busy,
            onReason = { rejectionReason = it },
            onAcknowledged = { acknowledged = it },
            onConfirm = {
                if (!busy && acknowledged) {
                    busy = true
                    notice = ""
                    val revision = (record.fields["revision"] as? Number)?.toInt() ?: 0
                    InstitutionReviewRepository.decide(
                        id = record.id, revision = revision, action = action,
                        reason = if (action == "reject") rejectionReason else null
                    ) { success ->
                        busy = false
                        if (success) {
                            selected = null
                            pages.refresh()
                            notice = bilingual(gu, "Decision recorded", "નિર્ણય નોંધાયો")
                        } else {
                            notice = bilingual(gu,
                                "Decision could not be saved. Refresh and check your permission.",
                                "નિર્ણય સાચવી શકાયો નથી. રિફ્રેશ કરો અને અધિકાર તપાસો.")
                        }
                    }
                }
            },
            onDismiss = { if (!busy) selected = null }
        )
    }
}
