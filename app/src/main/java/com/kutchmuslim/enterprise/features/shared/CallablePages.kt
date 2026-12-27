package com.kutchmuslim.enterprise.features.shared

import androidx.compose.runtime.*

/** Injectable boundary; production keeps the shared authorized loader. */
internal data class CallablePageRequest(
    val callable: String,
    val args: Map<String, Any>,
    val force: Boolean,
    val localOnly: Boolean,
    val onSettled: () -> Unit,
    val onAccessRevoked: () -> Unit,
    val onSuccess: (Map<*, *>) -> Unit,
    val onFailure: (String) -> Unit,
    val onReadState: (DirectoryReadState) -> Unit = {}
)

/** Cache/live emissions replace the same page; pagination waits for settlement. */
internal class CallablePages(
    private val callable: String,
    private val arguments: () -> Map<String, Any>,
    private val localOnly: Boolean = false,
    private val requestPage: (CallablePageRequest) -> Unit = { request ->
        OfflineDirectoryLoader.request(
            callable = request.callable, args = request.args,
            force = request.force, localOnly = request.localOnly,
            onSettled = request.onSettled, onAccessRevoked = request.onAccessRevoked,
            onReadState = request.onReadState,
            onSuccess = request.onSuccess, onFailure = request.onFailure
        )
    },
    private val isCurrent: () -> Boolean = { true }
) {
    val rows = mutableStateListOf<PublicRecord>()
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var more by mutableStateOf(true)
        private set
    var readState by mutableStateOf<DirectoryReadState?>(null)
        private set
    private var cursor: String? = null
    private var generation = 0
    private var forceReload = false

    fun refresh() {
        if (!isCurrent()) return
        generation++
        loading = false
        error = null
        cursor = null
        more = true
        forceReload = true
        // Retain visible results until a new page arrives (no blank-screen flash).
        load()
    }

    fun load() {
        if (!isCurrent() || loading || !more) return
        loading = true
        error = null
        val requestSerial = ++generation
        val previousCursor = cursor
        val base = if (previousCursor == null) emptyList() else rows.toList()
        val request = arguments().toMutableMap()
        request["limit"] = 20
        if (!previousCursor.isNullOrBlank()) request["cursor"] = previousCursor
        val force = forceReload
        forceReload = false
        var revoked = false
        fun current() = requestSerial == generation && isCurrent()

        requestPage(CallablePageRequest(
            callable = callable,
            args = request.toMap(),
            force = force,
            localOnly = localOnly,
            onSettled = { if (current()) loading = false },
            onAccessRevoked = {
                if (current()) {
                    revoked = true
                    rows.clear()
                    cursor = null
                    more = false
                    readState = null
                }
            },
            onReadState = { if (current() && !revoked) readState = it },
            onSuccess = { answer ->
                if (current() && !revoked) {
                    val records = answer["records"] as? List<*>
                    if (records == null) {
                        error = "Invalid directory response"
                    } else {
                        val received = records.mapNotNull { entry ->
                            val raw = entry as? Map<*, *> ?: return@mapNotNull null
                            val fields = raw.entries.mapNotNull { (key, value) ->
                                (key as? String)?.let { it to value }
                            }.toMap()
                            val id = (fields["id"] as? String).orEmpty()
                            if (id.isBlank()) null else PublicRecord(id, fields)
                        }
                        // Rebuild from the captured preceding pages, never append
                        // live data to its provisional cached page.
                        val merged = LinkedHashMap<String, PublicRecord>()
                        base.forEach { merged[it.id] = it }
                        received.forEach { merged[it.id] = it }
                        rows.clear()
                        rows.addAll(merged.values)
                        val next = answer["cursor"] as? String
                        cursor = next
                        more = !next.isNullOrBlank() && next != previousCursor
                        error = null
                    }
                }
            },
            onFailure = { message ->
                if (current()) {
                    error = message
                }
            }
        ))
    }
}
