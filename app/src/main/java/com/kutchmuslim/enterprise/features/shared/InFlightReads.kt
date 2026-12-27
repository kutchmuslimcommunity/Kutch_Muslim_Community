package com.kutchmuslim.enterprise.features.shared

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** Shares only unfinished reads. No completed result, TTL, retry, or write cache. */
internal class InFlightReads<K, V>(private val scope: CoroutineScope) {
    private val lock = Any()
    private val active = mutableMapOf<K, Deferred<V>>()

    suspend fun read(key: K, onJoin: () -> Unit = {}, operation: suspend () -> V): V {
        val (pending, joined) = synchronized(lock) {
            val old = active[key]
            if (old != null && !old.isCompleted && !old.isCancelled) {
                old to true
            } else {
                val created = scope.async(start = CoroutineStart.LAZY) { operation() }
                active[key] = created
                created.invokeOnCompletion {
                    synchronized(lock) {
                        if (active[key] === created) active.remove(key)
                    }
                }
                created to false
            }
        }
        // Starting outside the lock also lets a concurrent waiter start the same lazy job.
        pending.start()
        if (joined) onJoin()
        return pending.await()
    }
}
