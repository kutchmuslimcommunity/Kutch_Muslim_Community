package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

@Composable
internal fun MemberProfileController.DoctorProfileUi(onBrowse: ((String) -> Unit)?) {
    SpecializedProfilePageUi("doctor")
}
