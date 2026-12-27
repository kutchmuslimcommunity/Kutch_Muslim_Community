package com.kutchmuslim.enterprise.features.jobs

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.firebase.FirebaseApp
import com.kutchmuslim.enterprise.features.shared.DirectoryPhotoWork
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal enum class JobsPhotoWorkState { READY, OFFLINE, PAUSED }
internal data class JobsPhotoEnvironment(
    val work: JobsPhotoWorkState = JobsPhotoWorkState.PAUSED,
    val prefetch: JobsPrefetchPolicy.Decision = JobsPrefetchPolicy.Decision.UNKNOWN
)

/** Same default-network test as OfflineDirectoryLoader. Unknown is not proof of offline. */
internal object JobsPhotoConnectivity {
    fun hasNetwork(): Boolean = runCatching {
        val context = FirebaseApp.getInstance().applicationContext
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        manager.activeNetwork != null
    }.getOrDefault(true)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observe() = callbackFlow<JobsPhotoEnvironment> {
        val context = runCatching { FirebaseApp.getInstance().applicationContext }.getOrNull()
        val manager = runCatching { context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }.getOrNull()
        val power = runCatching { context?.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
        val changes = Channel<Unit>(Channel.CONFLATED)
        fun requestSample() { changes.trySend(Unit) }
        fun update() {
            // Connectivity uncertainty retains the V56 authorization behavior. Only optional prewarming is conservative.
            val connected = runCatching { manager?.let { it.activeNetwork != null } }.getOrNull() ?: true
            val saver = runCatching { power?.isPowerSaveMode }.getOrNull()
            val thermalSupported = Build.VERSION.SDK_INT >= 29
            val thermal = if (thermalSupported) runCatching { power?.currentThermalStatus }.getOrNull() else null
            val metered = runCatching { manager?.let { if (it.activeNetwork != null) it.isActiveNetworkMetered else null } }.getOrNull()
            trySend(JobsPhotoEnvironment(
                if (connected) JobsPhotoWorkState.READY else JobsPhotoWorkState.OFFLINE,
                JobsPrefetchPolicy.decide(saver, thermal, thermalSupported, metered)
            ))
        }
        // Coalesce callbacks and sample outside the Android network callback thread.
        val sampler = launch { for (signal in changes) update() }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { requestSample() }
            override fun onLost(network: Network) { requestSample() }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { requestSample() }
        }
        val registered = manager != null && runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { requestSample() }
        }
        val powerRegistered = context != null && runCatching {
            ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        }.isSuccess
        // Keep API-29-only listener construction behind the SDK check.
        val removeThermalListener: (() -> Unit)? = if (Build.VERSION.SDK_INT >= 29 && power != null) {
            runCatching {
                val listener = PowerManager.OnThermalStatusChangedListener { requestSample() }
                power.addThermalStatusListener(listener)
                val cleanup: () -> Unit = { power.removeThermalStatusListener(listener) }
                cleanup
            }.getOrNull()
        } else null
        // Register first, then sample, so a transition at registration is not lost.
        requestSample()
        awaitClose {
            changes.close()
            sampler.cancel()
            if (registered) runCatching { manager?.unregisterNetworkCallback(callback) }
            if (powerRegistered) runCatching { context?.unregisterReceiver(receiver) }
            runCatching { removeThermalListener?.invoke() }
        }
    }.distinctUntilChanged()
}

/** One observer per active Jobs route; no new process-wide service, worker or polling. */
@Composable
internal fun rememberJobsPhotoWorkState(): State<JobsPhotoEnvironment> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(JobsPhotoEnvironment(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                JobsPhotoConnectivity.observe().collect { environment ->
                    val prior = value
                    value = environment
                    if (prior.work != environment.work) DirectoryPhotoWork.event("jobs", if (environment.work == JobsPhotoWorkState.READY) "work_ready" else "work_offline")
                    if (prior.prefetch != environment.prefetch || prior.work == JobsPhotoWorkState.PAUSED) {
                        DirectoryPhotoWork.event("jobs", "prefetch_policy_${environment.prefetch.name.lowercase(java.util.Locale.ROOT)}")
                    }
                }
            } finally {
                value = JobsPhotoEnvironment()
                DirectoryPhotoWork.event("jobs", "work_paused")
            }
        }
    }
}
