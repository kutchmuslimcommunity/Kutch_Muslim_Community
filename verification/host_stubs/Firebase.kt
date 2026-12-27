package com.google.firebase
class FirebaseApp { val applicationContext=android.content.Context(); companion object { private val instance=FirebaseApp(); fun getInstance()=instance } }
