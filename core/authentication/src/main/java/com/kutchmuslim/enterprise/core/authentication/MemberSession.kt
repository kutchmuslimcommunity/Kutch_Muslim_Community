package com.kutchmuslim.enterprise.core.authentication

sealed interface MemberSession {

    data object Checking : MemberSession

    data object SignedOut : MemberSession

    data class SignedIn(
        val uid: String
    ) : MemberSession
}