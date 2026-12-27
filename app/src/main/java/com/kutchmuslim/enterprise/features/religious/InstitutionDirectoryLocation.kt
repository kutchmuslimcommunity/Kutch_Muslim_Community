package com.kutchmuslim.enterprise.features.religious

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Foreground-only approximate or precise location; no persisted user coordinates. */
internal object InstitutionDirectoryLocation {
    fun permitted(context: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    suspend fun update(context: Context, emit: (Pair<Double, Double>) -> Unit) {
        if (!permitted(context)) return
        val client = LocationServices.getFusedLocationProviderClient(context)
        val token = CancellationTokenSource()
        try {
            val last = withTimeoutOrNull(1500L) { client.lastLocation.await() }
            if (last != null && SystemClock.elapsedRealtimeNanos() - last.elapsedRealtimeNanos in 0..600_000_000_000L && permitted(context)) {
                emit(last.latitude to last.longitude)
            }
            val fresh = withTimeoutOrNull(8000L) {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, token.token).await()
            }
            if (fresh != null && permitted(context)) emit(fresh.latitude to fresh.longitude)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* alphabetical fallback or recent location */ }
        finally { token.cancel() }
    }
}
