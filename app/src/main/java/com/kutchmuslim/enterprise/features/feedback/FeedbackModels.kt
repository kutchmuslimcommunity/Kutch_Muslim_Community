package com.kutchmuslim.enterprise.features.feedback

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Firebase-independent presentation contracts for the Feedback screen. */
internal data class FeedbackReply(
    val bilingualMessage: BilingualText
)

internal data class FeedbackTicket(
    val id: String,
    val category: String,
    val status: String,
    val message: String,
    val replies: List<FeedbackReply>,
    val bilingualMessage: BilingualText = BilingualText.fromInput(message)
)

internal object FeedbackPolicy {
    val categories = listOf("Complaint", "Complaint against an admin", "App problem", "Suggestion")

    fun valid(category: String, message: String): Boolean =
        category in categories && message.trim().length in 10..2000
}
