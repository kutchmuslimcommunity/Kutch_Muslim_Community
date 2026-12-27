package com.kutchmuslim.enterprise.core.authentication

import com.google.firebase.auth.FirebaseAuth

class FirebaseSessionObserver(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    fun observe(
        onSessionChanged: (MemberSession) -> Unit
    ): AutoCloseable {

        onSessionChanged(MemberSession.Checking)

        val listener = FirebaseAuth.AuthStateListener { auth ->

            val currentUser = auth.currentUser

            val session = if (currentUser == null) {

                MemberSession.SignedOut

            } else {

                MemberSession.SignedIn(
                    uid = currentUser.uid
                )
            }

            onSessionChanged(session)
        }

        firebaseAuth.addAuthStateListener(listener)

        return AutoCloseable {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    fun currentSession(): MemberSession {

        val currentUser = firebaseAuth.currentUser

        return if (currentUser == null) {
            MemberSession.SignedOut
        } else {
            MemberSession.SignedIn(
                uid = currentUser.uid
            )
        }
    }
}