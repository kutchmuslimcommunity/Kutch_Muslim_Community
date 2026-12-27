package com.kutchmuslim.enterprise.features.shared

import android.os.SystemClock
import android.os.Debug
import android.os.Process
import android.util.Log
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy.CacheKind
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy.Action

/** Only process-lifetime optional caches register, lazily when already initialized.
 * No Firebase initialization, network/disk I/O, bitmap recycling or UI invalidation.
 */
internal object OptionalCachePressure {
    private data class Hook(val kind: CacheKind, val trim: (Action) -> Pair<Int, Int>)
    private val hooks = LinkedHashMap<String, Hook>()
    @Synchronized fun register(name: String, kind: CacheKind, trim: (Action) -> Pair<Int, Int>) {
        hooks[name] = Hook(kind, trim)
    }
    fun onPressure(level: Int) {
        val snapshot = synchronized(this) { hooks.toMap() }
        val gcCount = runCatching { Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull() }.getOrNull() ?: -1L
        val gcTime = runCatching { Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull() }.getOrNull() ?: -1L
        Log.i("KMCMemoryPerf", "pressure level=$level registered=${snapshot.size} cpu_ms=${Process.getElapsedCpuTime()} gc_count=$gcCount gc_ms=$gcTime")
        for ((name, hook) in snapshot) {
            val action = MemoryPressurePolicy.action(level, hook.kind)
            if (action == Action.KEEP) continue
            val start = SystemClock.elapsedRealtimeNanos()
            runCatching { hook.trim(action) }.onSuccess { (before, after) ->
                Log.i("KMCMemoryPerf", "cache=$name unit=${hook.kind.name} before=$before after=$after elapsed_us=${(SystemClock.elapsedRealtimeNanos()-start)/1000}")
            }.onFailure { Log.w("KMCMemoryPerf", "cache=$name trim_failed") }
        }
    }
}
