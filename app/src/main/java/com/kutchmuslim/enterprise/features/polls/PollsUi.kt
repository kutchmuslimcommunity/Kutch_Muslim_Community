package com.kutchmuslim.enterprise.features.polls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** UI-only Compose implementation. No Firebase access or business policy here. */
@Composable
internal fun PollsPageUi(
    polls: List<PollQuestion>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    voting: Map<String, Boolean>,
    loadingResults: Map<String, Boolean>,
    results: Map<String, PollTally>,
    actionErrors: Map<String, String>,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onVote: (String, String) -> Unit,
    onResults: (String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val gu = isGujarati()
    MemberScreen("Polls", "સમુદાય મતદાન", onBack, onHome) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        bilingual(gu, "Community Polls", "સમુદાય મતદાન"),
                        style = MaterialTheme.typography.titleMedium, color = KmcInk
                    )
                    TextButton(onClick = onRefresh) {
                        Text(bilingual(gu, "Refresh", "ફરી લોડ કરો"))
                    }
                }
            }
            item("privacy") {
                Text(bilingual(gu,
                    "Each vote is recorded by the server. Results are shown only when allowed by the poll settings.",
                    "દરેક મત સર્વર પર નોંધાય છે. પરિણામો મતદાનની સેટિંગ્સ મંજૂરી આપે ત્યારે જ બતાવવામાં આવે છે."),
                    color = KmcMuted)
            }
            if (error != null) item("error") {
                PageNotice(bilingual(gu, "Polls unavailable. Try again.", "મતદાન ઉપલબ્ધ નથી. ફરી પ્રયત્ન કરો."), onRefresh)
            }
            if (polls.isEmpty() && !loading && error == null) item("empty") {
                PageNotice(bilingual(gu, "No community polls available.", "હાલમાં કોઈ સમુદાય મતદાન નથી."))
            }
            items(polls, key = { it.id }) { poll ->
                PollCardUi(
                    poll = poll,
                    gu = gu,
                    busy = voting[poll.id] == true,
                    resultsBusy = loadingResults[poll.id] == true,
                    result = results[poll.id],
                    error = actionErrors[poll.id],
                    onVote = { option -> onVote(poll.id, option) },
                    onResults = { onResults(poll.id) }
                )
            }
            if (loading) item("loading") {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue)
            }
            if (more && !loading) item("more") {
                OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Load more polls", "વધુ મતદાન જુઓ"))
                }
            }
        }
    }
}

@Composable
private fun PollCardUi(
    poll: PollQuestion,
    gu: Boolean,
    busy: Boolean,
    resultsBusy: Boolean,
    result: PollTally?,
    error: String?,
    onVote: (String) -> Unit,
    onResults: () -> Unit
) {
    var selected by rememberSaveable(poll.id) { mutableStateOf("") }
    Panel {
        Heading("🗳️  " + poll.questionBilingual.display(if (gu) "gu" else "en"))
        Detail(bilingual(gu, "Status", "સ્થિતિ"), poll.status)
        if (poll.anonymous) Text(
            bilingual(gu, "Anonymous voting", "અનામી મતદાન"), color = KmcMuted
        )
        if (poll.hasVoted) Text(
            bilingual(gu, "Your vote has been recorded", "તમારો મત નોંધાઈ ગયો છે"),
            color = KmcBlue
        )
        poll.options.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected == option,
                    onClick = { selected = option },
                    enabled = poll.canVote && !busy
                )
                Text(poll.optionBilingual[option]?.display(if (gu) "gu" else "en") ?: option,
                    modifier = Modifier.weight(1f), color = KmcInk)
            }
        }
        if (poll.canVote) ActionButton(
            bilingual(gu, if (busy) "Submitting…" else "Submit Vote",
                if (busy) "મત મોકલાઈ રહ્યો છે…" else "મત આપો"),
            { onVote(selected) },
            enabled = !busy && selected.isNotBlank()
        )
        if (poll.resultsVisible) {
            OutlinedButton(onClick = onResults, enabled = !resultsBusy) {
                Text(bilingual(gu, "View Results", "પરિણામ જુઓ"), color = KmcBlue)
            }
            if (resultsBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (result != null) {
                Detail(bilingual(gu, "Total votes", "કુલ મત"), result.totalVotes.toString())
                poll.options.forEach { option ->
                    Detail(poll.optionBilingual[option]?.display(if (gu) "gu" else "en") ?: option,
                        (result.votes[option] ?: 0L).toString())
                }
            }
        }
        if (!error.isNullOrBlank()) Text(
            bilingual(gu,
                "Unable to complete this action. Please try again.",
                "આ પ્રક્રિયા પૂર્ણ થઈ નથી. ફરી પ્રયાસ કરો."
            ), color = MaterialTheme.colorScheme.error
        )
    }
}
