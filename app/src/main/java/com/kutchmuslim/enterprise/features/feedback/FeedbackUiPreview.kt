package com.kutchmuslim.enterprise.features.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

/** Static presentation previews; never connect to Firebase. */
@Composable
private fun FeedbackPreview(language: String) {
    val ticketMessage = BilingualText.fromInput("Please improve local services")
        .withManualCounterpart("સ્થાનિક સેવાઓ સુધારો")
    val replyMessage = BilingualText.fromInput("We are reviewing your feedback")
        .withManualCounterpart("અમે તમારા પ્રતિસાદની સમીક્ષા કરી રહ્યા છીએ")
    CompositionLocalProvider(LocalKmcLanguage provides language) {
        FeedbackPageUi(
            tab = 1, onTabChange = {}, categoryOptions = FeedbackPolicy.categories,
            category = "Suggestion", onCategoryChange = {},
            message = "", messageTranslation = BilingualText.fromInput(""),
            onMessageChange = {}, onCounterpartChange = {},
            saving = false, submitted = false, submitError = false,
            tickets = listOf(FeedbackTicket("preview-1", "Suggestion", "In Progress",
                ticketMessage.originalText, listOf(FeedbackReply(replyMessage)), ticketMessage)),
            loading = false, more = false, error = null,
            onRefresh = {}, onLoadMore = {}, onSubmit = {}, onBack = {}, onHome = {}
        )
    }
}

@Preview(name = "Feedback history — English", showBackground = true)
@Composable
private fun FeedbackEnglishPreview() = FeedbackPreview("en")

@Preview(name = "Feedback history — Gujarati", showBackground = true)
@Composable
private fun FeedbackGujaratiPreview() = FeedbackPreview("gu")
