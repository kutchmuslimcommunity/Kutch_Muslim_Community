package com.google.firebase.auth
class FirebaseUser(val uid: String)
class FirebaseAuth(var currentUser: FirebaseUser? = FirebaseUser("test")) {
    companion object { fun getInstance() = FirebaseAuth() }
}
