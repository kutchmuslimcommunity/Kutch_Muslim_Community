package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent doctor page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.DoctorProfileScreen(onBrowse: ((String) -> Unit)?) {
    DoctorProfileUi(onBrowse)
}
