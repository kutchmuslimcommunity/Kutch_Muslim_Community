package com.kutchmuslim.enterprise.features.religious

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.shared.CallablePages
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen state only; all private reads and writes use owner-authorized callables. */
@Composable
internal fun KmcInstitutionHistoryScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    var tab by remember { mutableIntStateOf(0) }
    val category = when (tab) { 0 -> "masjids"; 1 -> "madresas"; else -> "trusts" }
    val pages = remember(category) {
        CallablePages("listMyInstitutionChangesV2", { mapOf("category" to category) })
    }
    var notice by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PublicRecord?>(null) }
    var consent by remember { mutableStateOf<InstitutionHistoryRepository.ContactConsent?>(null) }
    var consentLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var consentError by remember { mutableStateOf("") }
    var requestGeneration by remember { mutableIntStateOf(0) }

    LaunchedEffect(pages) { pages.load() }

    fun close() {
        requestGeneration++
        selected = null
        consent = null
        consentLoading = false
        consentError = ""
    }

    InstitutionHistoryUi(gu, tab, pages.rows, pages.loading, pages.more, pages.error,
        notice = notice,
        onTab = { next ->
            if (!busy) { close(); tab = next; notice = "" }
        },
        onRefresh = pages::refresh,
        onMore = pages::load,
        onContact = { record ->
            if (!busy) {
                selected = record
                consent = null
                consentLoading = true
                consentError = ""
                val generation = ++requestGeneration
                InstitutionHistoryRepository.getConsent(category, record.text("institutionId")) { value, ok ->
                    if (generation == requestGeneration) {
                        consentLoading = false
                        consent = value
                        if (!ok) consentError = bilingual(gu,
                            "Unable to access this institution. You must be its owner.",
                            "આ સંસ્થા ઉપલબ્ધ નથી. તમે તેના માલિક હોવા જરૂરી છે.")
                    }
                }
            }
        },
        onBack = onBack, onHome = onHome)

    selected?.let { record ->
        InstitutionContactConsentUi(gu, consent, consentLoading, busy, consentError,
            onPublish = { publish ->
                val current = consent
                if (!busy && current != null) {
                    busy = true
                    consentError = ""
                    val generation = requestGeneration
                    InstitutionHistoryRepository.saveConsent(category, record.text("institutionId"),
                        current, publish) { ok ->
                        if (generation == requestGeneration) {
                            busy = false
                            if (ok) {
                                close()
                                notice = bilingual(gu, "Phone visibility updated", "ફોનની ગોપનીયતા સુધારાઈ")
                                ReligiousData.invalidate(category)
                            } else consentError = bilingual(gu,
                                "Unable to save. Refresh and verify ownership or consent status.",
                                "સાચવી શકાયું નથી. માલિકી અથવા સંમતિ ફરી તપાસો.")
                        }
                    }
                }
            },
            onClose = { if (!busy) close() })
    }
}
