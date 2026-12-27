package com.kutchmuslim.enterprise.features.members

import androidx.compose.runtime.Composable
import com.kutchmuslim.enterprise.features.shared.MemberScreen

// Feature-local full-screen destination; the directory retains its own state and sync lifecycle.
@Composable
internal fun LeadershipProfileScreen(member: LeadershipMember, scope: LeadershipScope, onBack: () -> Unit, onHome: () -> Unit) {
    MemberScreen("Member Profile", "સભ્યની પ્રોફાઇલ", onBack, onHome) {
        LeadershipProfileUi(member, scope)
    }
}
