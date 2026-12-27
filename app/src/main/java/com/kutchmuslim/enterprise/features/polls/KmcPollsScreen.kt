package com.kutchmuslim.enterprise.features.polls

import androidx.compose.runtime.*

/** Screen coordinator only. PollsUi.kt owns all visual layout and Compose controls. */
@Composable
fun KmcPollsScreen(onBack: () -> Unit, onHome: () -> Unit) {
    val repository = remember { PollsRepository() }
    val polls = remember { mutableStateListOf<PollQuestion>() }
    val voting = remember { mutableStateMapOf<String, Boolean>() }
    val loadingResults = remember { mutableStateMapOf<String, Boolean>() }
    val results = remember { mutableStateMapOf<String, PollTally>() }
    val errors = remember { mutableStateMapOf<String, String>() }
    var cursor by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableIntStateOf(0) }

    fun load(reset: Boolean = false) {
        if (reset) {
            generation++
            polls.clear()
            cursor = null
            more = true
            loading = false
            error = null
            results.clear()
            errors.clear()
        }
        if (loading || !more) return
        loading = true
        error = null
        val current = ++generation
        val previous = cursor
        repository.list(previous, onSuccess = { page ->
            if (current == generation) {
                val existing = polls.map { it.id }.toMutableSet()
                polls.addAll(page.polls.filter { existing.add(it.id) })
                cursor = page.nextCursor
                more = !cursor.isNullOrBlank() && cursor != previous
                loading = false
            }
        }, onError = {
            if (current == generation) {
                loading = false
                error = "Polls are unavailable. Try again."
            }
        })
    }

    fun vote(pollId: String, option: String) {
        val poll = polls.firstOrNull { it.id == pollId } ?: return
        if (!poll.canVote || option !in poll.options || voting[pollId] == true) return
        voting[pollId] = true
        errors.remove(pollId)
        repository.vote(pollId, option, onSuccess = {
            voting[pollId] = false
            load(reset = true)
        }, onError = {
            voting[pollId] = false
            errors[pollId] = "Vote could not be submitted. Retry."
        })
    }

    fun getResults(pollId: String) {
        val poll = polls.firstOrNull { it.id == pollId } ?: return
        if (!poll.resultsVisible || loadingResults[pollId] == true) return
        loadingResults[pollId] = true
        errors.remove(pollId)
        repository.results(pollId, onSuccess = { tally ->
            loadingResults[pollId] = false
            results[pollId] = tally
        }, onError = {
            loadingResults[pollId] = false
            errors[pollId] = "Results are not currently available."
        })
    }

    LaunchedEffect(Unit) { load() }
    PollsPageUi(
        polls = polls,
        loading = loading,
        more = more,
        error = error,
        voting = voting,
        loadingResults = loadingResults,
        results = results,
        actionErrors = errors,
        onRefresh = { load(reset = true) },
        onLoadMore = { load() },
        onVote = ::vote,
        onResults = ::getResults,
        onBack = onBack,
        onHome = onHome
    )
}
