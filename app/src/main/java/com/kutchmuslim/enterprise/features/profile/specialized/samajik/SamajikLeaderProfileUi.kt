package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.Composable

@Composable
internal fun MemberProfileController.SamajikLeaderProfileUi(onBrowse: ((String) -> Unit)?) {
    LeadershipPositionsUi(verifiedUid, profile.str("samaj"), gu)
    SpecializedProfilePageUi("samajik")
}
