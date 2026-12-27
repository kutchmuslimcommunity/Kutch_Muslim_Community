package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent lawyer page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.LawyerProfileScreen(onBrowse: ((String) -> Unit)?) {
    LawyerProfileUi(onBrowse)
}
