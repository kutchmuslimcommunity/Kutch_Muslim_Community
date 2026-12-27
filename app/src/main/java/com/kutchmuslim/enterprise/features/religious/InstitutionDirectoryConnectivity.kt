package com.kutchmuslim.enterprise.features.religious

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Listen only while the directory screen is alive; no background location or network service. */
internal object InstitutionDirectoryConnectivity {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observe(context: Context) = callbackFlow<Boolean> {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun update() { trySend(manager.activeNetwork != null) }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network) { update() }
        }
        try {
            update()
            manager.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) { close(); return@callbackFlow }
        awaitClose { runCatching { manager.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged()
}
