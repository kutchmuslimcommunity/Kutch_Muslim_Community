package com.google.firebase.auth
class User(val uid:String)
class FirebaseAuth { companion object { private val instance=FirebaseAuth(); fun getInstance()=instance }; private val listeners=mutableListOf<(FirebaseAuth)->Unit>(); var currentUser:User?=User("viewerA"); private set; fun addAuthStateListener(listener:(FirebaseAuth)->Unit){listeners.add(listener);listener(this)}; fun switch(uid:String?){currentUser=uid?.let(::User);listeners.forEach{it(this)}} }
