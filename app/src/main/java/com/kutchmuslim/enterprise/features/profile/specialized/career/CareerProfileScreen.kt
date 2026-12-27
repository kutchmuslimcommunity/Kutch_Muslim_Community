package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

/** Independent career page, using the shared transaction coordinator. */
@Composable
internal fun MemberProfileController.CareerProfileScreen(onBrowse: ((String) -> Unit)?) {
    CareerProfileUi(onBrowse)
}
