package com.kutchmuslim.enterprise.features.shared

/** Callback transports: share only unfinished reads, never completed responses. */
internal class PendingReadSlots<K, V : Any> {
    data class Acquisition<V>(val value: V, val joined: Boolean)
    private val active = mutableMapOf<K, V>()

    @Synchronized
    fun acquire(key: K, pending: (V) -> Boolean, start: () -> V): Acquisition<V> {
        val previous = active[key]
        if (previous != null && pending(previous)) return Acquisition(previous, true)
        val created = start()
        active[key] = created
        return Acquisition(created, false)
    }

    @Synchronized
    fun release(key: K, value: V) {
        if (active[key] === value) active.remove(key)
    }
}
