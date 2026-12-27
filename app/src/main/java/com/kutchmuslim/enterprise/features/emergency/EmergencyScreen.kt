
package com.kutchmuslim.enterprise.features.emergency

import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.features.emergency.blood.BloodScreen
import com.kutchmuslim.enterprise.features.emergency.blood.rememberBloodScreenState
import com.kutchmuslim.enterprise.features.emergency.ambulance.AmbulanceScreen
import com.kutchmuslim.enterprise.features.emergency.ambulance.rememberAmbulanceScreenState
import com.kutchmuslim.enterprise.features.shared.isGujarati

/**
 * Emergency feature coordinator.
 *
 * Blood and Ambulance own their own data, state,
 * filters, UI, Firebase operations and functionality.
 */
@Composable
fun KmcEmergencyScreen(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit, localOnly: Boolean = false
) {
    key(verifiedUid) {
        EmergencyContent(
            verifiedUid,
            onBack,
            onHome, localOnly
        )
    }
}

@Composable
private fun EmergencyContent(
    verifiedUid: String,
    onBack: () -> Unit,
    onHome: () -> Unit, localOnly: Boolean
) {
    val gu = isGujarati()

    var tab by remember {
        mutableIntStateOf(0)
    }

    // Both repositories load independently.
    // Their state is preserved when switching tabs.
    val blood = rememberBloodScreenState(verifiedUid, localOnly)
    val ambulance = rememberAmbulanceScreenState(verifiedUid, localOnly)

    EmergencyShellUi(
        gu = gu,
        tab = tab,
        onTabChange = { tab = it },
        donorCount = blood.repository.donors.size,
        donorsLoaded = blood.repository.loaded,
        donorError = blood.repository.error,
        donorsMore = blood.repository.hasMore,
        ambulanceCount = ambulance.repository.ambulances.size,
        ambulancesLoaded = ambulance.repository.loaded,
        ambulanceError = ambulance.repository.error,
        ambulancesMore = ambulance.repository.hasMore,
        onBack = onBack,
        onHome = onHome,
        onRefresh = { if (tab == 0) blood.refresh() else ambulance.repository.refresh() },
        refreshEnabled = if (tab == 0) !blood.repository.loading else !ambulance.repository.loading
    ) { header ->
        when (tab) {
            0 -> BloodScreen(
                state = blood,
                gu = gu,
                header = header
            )

            else -> AmbulanceScreen(
                state = ambulance,
                gu = gu,
                header = header
            )
        }
    }
}
