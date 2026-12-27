package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent samajik page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.SamajikLeaderProfileScreen(onBrowse: ((String) -> Unit)?) {
    SamajikLeaderProfileUi(onBrowse)
}
