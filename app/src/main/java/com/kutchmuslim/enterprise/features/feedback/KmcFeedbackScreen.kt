package com.kutchmuslim.enterprise.features.feedback

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualConversionRepository
import kotlinx.coroutines.delay
import java.util.UUID
import com.kutchmuslim.enterprise.features.shared.CallablePages

/** State coordinator only. Visual layout belongs to FeedbackUi.kt. */
@Composable
fun KmcFeedbackScreen(uid: String, onBack: () -> Unit, onHome: () -> Unit) {
    // A user switch must never carry unsent feedback, errors, or pagination state
    // into another account's composition. In-flight callbacks target the old key.
    key(uid) {
        FeedbackScreenContent(uid, onBack, onHome)
    }
}

@Composable
private fun FeedbackScreenContent(uid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val repository = remember { FeedbackRepository() }
    val tickets = remember(uid) {
        CallablePages("listMyFeedbackV2", { emptyMap() })
    }
    var tab by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf("App problem") }
    var message by remember { mutableStateOf("") }
    var messageTranslation by remember { mutableStateOf(BilingualText.fromInput("")) }
    val translator = remember { BilingualConversionRepository() }
    LaunchedEffect(message) {
        val input = BilingualText.fromInput(message)
        if (input.originalText.length < 2 || input.originalText.length > 800 ||
            input.sourceLanguage !in setOf("en", "gu")) return@LaunchedEffect
        delay(650)
        val suggestion = translator.suggest(input.originalText, "description")
        if (messageTranslation == input) messageTranslation =
            if (suggestion == null) input.copy(counterpartStatus = "unavailable")
            else input.withSuggestion(suggestion)
    }
    var saving by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf(false) }
    // Retain this UUID for retries of the *same* form, rotate after any edit.
    var requestId by remember { mutableStateOf(UUID.randomUUID().toString()) }

    LaunchedEffect(tab, tickets) { if (tab == 1) tickets.load() }

    FeedbackPageUi(
        tab = tab, onTabChange = { tab = it },
        categoryOptions = FeedbackPolicy.categories,
        category = category, onCategoryChange = { category = it; requestId = UUID.randomUUID().toString()
            submitted = false; submitError = false },
        message = message,
        messageTranslation = messageTranslation,
        onMessageChange = {
            message = it; messageTranslation = BilingualText.fromInput(it)
            requestId = UUID.randomUUID().toString()
            submitted = false; submitError = false
        },
        onCounterpartChange = {
            messageTranslation = messageTranslation.withManualCounterpart(it)
            requestId = UUID.randomUUID().toString()
            submitted = false; submitError = false
        },
        saving = saving, submitted = submitted, submitError = submitError,
        tickets = tickets.rows.map { it.asFeedbackTicket() },
        loading = tickets.loading, more = tickets.more, error = tickets.error,
        onRefresh = tickets::refresh, onLoadMore = tickets::load,
        onSubmit = {
            if (saving) {
                // Ignore duplicate clicks while a request is pending.
            } else if (!FeedbackPolicy.valid(category, message)) {
                submitError = true
            } else {
                saving = true; submitted = false; submitError = false
                val submittedId = requestId
                repository.submit(uid, category, message, messageTranslation, submittedId,
                    onSuccess = {
                        saving = false
                        if (requestId == submittedId) {
                            submitted = true; message = ""
                            requestId = UUID.randomUUID().toString()
                            messageTranslation = BilingualText.fromInput("")
                        }
                        // Older callbacks must never erase a newer edited draft.
                        tickets.refresh()
                    },
                    onFailure = {
                        saving = false
                        if (requestId == submittedId) submitError = true
                    }
                )
            }
        },
        onBack = onBack, onHome = onHome
    )
}
