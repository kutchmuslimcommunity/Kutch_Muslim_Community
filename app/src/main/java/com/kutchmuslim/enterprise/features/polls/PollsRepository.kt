package com.kutchmuslim.enterprise.features.polls

import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Firebase operations are entirely outside the Compose UI components. */
internal class PollsRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {
    fun list(
        cursor: String?,
        onSuccess: (PollPage) -> Unit,
        onError: () -> Unit
    ) {
        val request = mutableMapOf<String, Any>("limit" to 20)
        if (!cursor.isNullOrBlank()) request["cursor"] = cursor
        functions.getHttpsCallable("listPolls").call(request)
            .addOnSuccessListener { result ->
                val payload = result.data as? Map<*, *>
                val rawPolls = payload?.get("polls") as? List<*>
                if (rawPolls == null) { onError(); return@addOnSuccessListener }
                val parsed = rawPolls.mapNotNull { row ->
                    val raw = row as? Map<*, *> ?: return@mapNotNull null
                    val id = raw["id"] as? String ?: return@mapNotNull null
                    val options = (raw["options"] as? List<*>)
                        ?.mapNotNull { it as? String }.orEmpty()
                    if (id.isBlank() || options.isEmpty()) return@mapNotNull null
                    val rawQuestion = (raw["question"] as? String).orEmpty()
                    val questionBilingual = BilingualText.fromDocument(
                        mapOf("question" to rawQuestion,
                            "bilingualFields" to (raw["bilingualFields"] as? Map<*, *> ?: emptyMap<String, Any>())),
                        "question")
                    val optionTranslations = raw["optionTranslations"] as? Map<*, *>
                    val localizedOptions = options.mapNotNull optionMap@ { option ->
                        val translation = optionTranslations?.get(option) as? Map<*, *>
                            ?: return@optionMap null
                        val record = BilingualText.fromDocument(
                            mapOf("option" to option,
                                "bilingualFields" to mapOf("option" to translation)), "option")
                        option to record
                    }.toMap()
                    PollQuestion(
                        id = id,
                        question = rawQuestion,
                        options = options,
                        status = (raw["status"] as? String).orEmpty(),
                        canVote = raw["canVote"] == true,
                        hasVoted = raw["hasVoted"] == true,
                        anonymous = raw["anonymous"] == true,
                        resultsVisible = raw["resultsVisible"] == true,
                        questionBilingual = questionBilingual,
                        optionBilingual = localizedOptions
                    )
                }
                onSuccess(PollPage(parsed, payload["cursor"] as? String))
            }.addOnFailureListener { onError() }
    }

    fun vote(
        pollId: String,
        option: String,
        onSuccess: () -> Unit,
        onError: () -> Unit
    ) {
        functions.getHttpsCallable("votePoll")
            .call(mapOf("pollId" to pollId, "option" to option))
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onError() }
    }

    fun results(
        pollId: String,
        onSuccess: (PollTally) -> Unit,
        onError: () -> Unit
    ) {
        functions.getHttpsCallable("getPollResults")
            .call(mapOf("pollId" to pollId))
            .addOnSuccessListener { reply ->
                val payload = reply.data as? Map<*, *>
                val votes = payload?.get("voteCounts") as? Map<*, *>
                val total = payload?.get("totalVotes") as? Number
                if (votes == null || total == null) { onError(); return@addOnSuccessListener }
                val counts = votes.entries.mapNotNull { (key, value) ->
                    val name = key as? String ?: return@mapNotNull null
                    val count = (value as? Number)?.toLong() ?: return@mapNotNull null
                    name to count
                }.toMap()
                onSuccess(PollTally(counts, total.toLong()))
            }.addOnFailureListener { onError() }
    }
}
