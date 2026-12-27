package com.kutchmuslim.enterprise.app.startup

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

internal object StartupConnectivity {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observe(context: Context) = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        fun update() {
            val validated = runCatching {
                manager?.let { it.getNetworkCapabilities(it.activeNetwork) }
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            }.getOrDefault(false)
            trySend(validated)
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = update()
            override fun onLost(network: Network) = update()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = update()
        }
        try {
            manager?.registerDefaultNetworkCallback(callback)
            update()
        } catch (_: Exception) { trySend(false) }
        awaitClose { runCatching { manager?.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged()
}
