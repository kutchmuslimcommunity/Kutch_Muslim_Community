package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

@Composable
internal fun MemberProfileController.LawyerProfileUi(onBrowse: ((String) -> Unit)?) {
    SpecializedProfilePageUi("lawyer")
}
