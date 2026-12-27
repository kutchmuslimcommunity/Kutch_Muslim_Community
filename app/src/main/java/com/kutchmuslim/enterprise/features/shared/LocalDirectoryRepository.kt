package com.kutchmuslim.enterprise.features.shared

/**
 * Bounded reuse of decoded, already-sanitized local snapshots. This is not an
 * authorization cache: callers must read the authoritative local store and apply
 * its original expiry policy on every request. Never pass live/private payloads.
 * Separate instances preserve the storage-specific cache budgets and policies.
 */
internal class LocalDirectoryRepository<I : Any, V : Any>(
    private val capacity: Int,
    private val currentUid: () -> String
) {
    private data class Entry<I, V>(val identity: I, val value: V)
    private val entries = LinkedHashMap<String, Entry<I, V>>(capacity, 0.75f, true)
    private var viewer = ""
    init { require(capacity > 0) }

    private fun selectCurrent(): String {
        val active = currentUid()
        if (viewer != active) {
            entries.clear()
            viewer = active
        }
        return active
    }

    @Synchronized fun accountChanged() { selectCurrent() }

    @Synchronized fun lookup(uid: String, key: String, identity: I): V? {
        val active = selectCurrent()
        if (uid.isBlank() || active != uid) return null
        return entries[key]?.takeIf { it.identity == identity }?.value
    }

    @Synchronized fun remember(uid: String, key: String, identity: I, value: V) {
        val active = selectCurrent()
        if (uid.isBlank() || active != uid) return
        entries[key] = Entry(identity, value)
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    /** Evicts only redundant decoded copies; callers still read the authoritative store. */
    @Synchronized fun trim(action: MemoryPressurePolicy.Action): Pair<Int, Int> {
        val before = entries.size
        val target = MemoryPressurePolicy.target(before, action)
        while (entries.size > target) entries.remove(entries.keys.first())
        return before to entries.size
    }

    @Synchronized fun remove(uid: String, key: String) {
        if (selectCurrent() == uid && uid.isNotBlank()) entries.remove(key)
    }
}
