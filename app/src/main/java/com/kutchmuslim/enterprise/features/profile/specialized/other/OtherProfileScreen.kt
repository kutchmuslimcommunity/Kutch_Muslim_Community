package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent other page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.OtherProfileScreen(onBrowse: ((String) -> Unit)?) {
    OtherProfileUi(onBrowse)
}
