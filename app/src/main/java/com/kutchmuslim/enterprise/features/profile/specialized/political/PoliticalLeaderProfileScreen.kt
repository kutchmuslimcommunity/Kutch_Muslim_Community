package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent political page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.PoliticalLeaderProfileScreen(onBrowse: ((String) -> Unit)?) {
    PoliticalLeaderProfileUi(onBrowse)
}
