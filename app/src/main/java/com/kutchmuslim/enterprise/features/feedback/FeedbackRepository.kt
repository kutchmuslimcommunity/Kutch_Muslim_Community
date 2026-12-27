package com.kutchmuslim.enterprise.features.feedback

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import java.util.UUID

/** Transport only: the server owns member identity, ticket status and assignment. */
internal class FeedbackRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun submit(
        uid: String, category: String, message: String, bilingualMessage: BilingualText?,
        requestId: String,
        onSuccess: () -> Unit, onFailure: () -> Unit
    ) {
        if (auth.currentUser?.uid != uid || uid.isBlank() ||
            runCatching { UUID.fromString(requestId) }.isFailure ||
            !FeedbackPolicy.valid(category, message)) {
            onFailure()
            return
        }
        val payload = mutableMapOf<String, Any>("category" to category, "message" to message.trim(),
            "requestId" to requestId)
        val metadata = bilingualMessage?.takeIf { it.originalText == message.trim() &&
            it.sourceLanguage in setOf("en", "gu") }
        if (metadata != null) {
            if (metadata.counterpart.isNotBlank() &&
                BilingualText.detectLanguage(metadata.counterpart) !=
                (if (metadata.sourceLanguage == "en") "gu" else "en")) {
                onFailure()
                return
            }
            payload["bilingualFields"] = mapOf("message" to metadata.toPayload())
        }
        functions.getHttpsCallable("submitMyFeedbackV2")
            .call(payload)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure() }
    }
}

internal fun PublicRecord.asFeedbackTicket() = FeedbackTicket(
    id = id,
    category = text("category"),
    status = text("status"),
    message = text("message"),
    bilingualMessage = BilingualText.fromDocument(fields, "message"),
    replies = ((fields["replies"] as? List<*>) ?: emptyList<Any>())
        .take(20)
        .mapNotNull { raw ->
            val entry = raw as? Map<*, *> ?: return@mapNotNull null
            val reply = (entry["message"] ?: entry["text"]) as? String
                ?: return@mapNotNull null
            if (reply.isBlank()) return@mapNotNull null
            // Current backend sends `message`; support historical `text` records.
            val normalized = if (entry["message"] is String) entry
                else entry + ("message" to reply)
            FeedbackReply(BilingualText.fromDocument(normalized, "message"))
        }
)
