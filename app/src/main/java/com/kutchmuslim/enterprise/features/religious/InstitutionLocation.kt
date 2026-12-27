package com.kutchmuslim.enterprise.features.religious

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal object InstitutionLocation {
    fun permitted(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun fetch(context: Context): Pair<Double, Double>? {
        if (!permitted(context)) return null
        val token = CancellationTokenSource()
        return try {
            val location = withTimeoutOrNull(15000L) {
                LocationServices.getFusedLocationProviderClient(context)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.token).await()
            }
            location?.let { it.latitude to it.longitude }
        } finally { token.cancel() }
    }
}
