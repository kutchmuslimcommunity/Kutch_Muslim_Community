package com.kutchmuslim.enterprise.features.polls

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** Presentation-neutral poll contracts; no Firebase or Compose dependency. */
internal data class PollQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val status: String,
    val canVote: Boolean,
    val hasVoted: Boolean,
    val anonymous: Boolean,
    val resultsVisible: Boolean,
    val questionBilingual: BilingualText = BilingualText.fromInput(question),
    val optionBilingual: Map<String, BilingualText> = emptyMap()
)

internal data class PollPage(val polls: List<PollQuestion>, val nextCursor: String?)

internal data class PollTally(val votes: Map<String, Long>, val totalVotes: Long)
