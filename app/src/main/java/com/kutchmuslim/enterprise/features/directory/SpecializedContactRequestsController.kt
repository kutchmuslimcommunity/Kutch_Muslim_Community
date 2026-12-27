package com.kutchmuslim.enterprise.features.directory

import androidx.compose.runtime.*

/** Account-scoped coordinator: owns state and networking; visual UI receives immutable state. */
@Composable
internal fun SpecializedContactRequestsDialog(
    type: String,
    gu: Boolean,
    repository: SpecializedContactRepository,
    onDismiss: () -> Unit
) {
    val uid = SpecializedDirectoryRepository.signedInUid()
    var direction by remember(type, uid) { mutableStateOf("incoming") }
    var results by remember(type, uid) { mutableStateOf<List<ContactRequestRecord>>(emptyList()) }
    var busy by remember(type, uid) { mutableStateOf(false) }
    var issue by remember(type, uid) { mutableStateOf<String?>(null) }
    var revision by remember(type, uid) { mutableIntStateOf(0) }
    var approving by remember(type, uid) { mutableStateOf<ContactRequestRecord?>(null) }
    var preview by remember(type, uid) { mutableStateOf<List<ApprovedPhoto>?>(null) }
    var cursor by remember(type, uid) { mutableStateOf<String?>(null) }
    var loadSerial by remember(type, uid) { mutableIntStateOf(0) }
    var disposed by remember(type, uid) { mutableStateOf(false) }

    fun valid(serial: Int) = !disposed && serial == loadSerial &&
        SpecializedDirectoryRepository.signedInUid() == uid

    DisposableEffect(type, uid) {
        disposed = false
        onDispose { disposed = true; loadSerial++ }
    }

    LaunchedEffect(type, direction, revision, uid) {
        val serial = ++loadSerial
        busy = true
        issue = null
        results = emptyList()
        cursor = null
        repository.list(type, direction) { page, problem ->
            if (valid(serial)) {
                busy = false
                if (page != null) {
                    results = page.requests
                    cursor = page.nextCursor
                } else issue = problem
            }
        }
    }

    fun loadMore() {
        val next = cursor ?: return
        if (busy || disposed) return
        val serial = loadSerial
        busy = true
        issue = null
        repository.list(type, direction, next) { page, problem ->
            if (valid(serial)) {
                busy = false
                if (page != null) {
                    val seen = results.mapTo(HashSet()) { it.id }
                    results = results + page.requests.filter { seen.add(it.id) }
                    cursor = page.nextCursor
                } else issue = problem
            }
        }
    }

    fun change(id: String, action: String) {
        if (busy || disposed || id.isBlank() || action !in
            setOf("approve", "decline", "revoke", "withdraw")) return
        val serial = loadSerial
        busy = true
        issue = null
        repository.respond(id, action) { problem ->
            if (valid(serial)) {
                busy = false
                if (problem == null) revision++ else issue = problem
            }
        }
    }

    fun viewPhotos(id: String) {
        if (busy || disposed || type != "matrimonial") return
        val serial = loadSerial
        busy = true
        issue = null
        repository.approvedPhotosForRequest(id) { photos, failure ->
            if (valid(serial)) {
                busy = false
                if (photos != null) preview = photos else issue = failure
            }
        }
    }

    SpecializedContactRequestsUi(
        type = type, gu = gu,
        state = ContactRequestsUiState(direction, results, busy, issue,
            cursor != null, approving, preview),
        onDirection = { next ->
            if (!busy && next in setOf("incoming", "outgoing") && direction != next) {
                loadSerial++
                direction = next
                results = emptyList()
                cursor = null
                issue = null
                approving = null
                preview = null
            }
        },
        onMore = ::loadMore,
        onChange = ::change,
        onRequestApproval = { if (!busy) approving = it },
        onConfirmApproval = {
            val chosen = approving
            approving = null
            if (chosen != null) change(chosen.id, "approve")
        },
        onCancelApproval = { approving = null },
        onRequestPhotos = ::viewPhotos,
        onClosePhotos = { preview = null },
        onDismiss = {
            if (!busy) {
                disposed = true
                loadSerial++
                onDismiss()
            }
        }
    )
}
