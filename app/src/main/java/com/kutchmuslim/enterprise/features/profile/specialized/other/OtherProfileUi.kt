package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

@Composable
internal fun MemberProfileController.OtherProfileUi(onBrowse: ((String) -> Unit)?) {
    SpecializedProfilePageUi("other")
}
