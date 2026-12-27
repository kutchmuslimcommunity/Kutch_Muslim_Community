package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent matrimonial page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.MatrimonialProfileScreen(onBrowse: ((String) -> Unit)?) {
    MatrimonialProfileUi(onBrowse)
}
