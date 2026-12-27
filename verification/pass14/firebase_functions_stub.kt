package com.google.firebase.functions
class FirebaseFunctions {
  companion object { fun getInstance(region:String)=FirebaseFunctions() }
  fun getHttpsCallable(name:String)=Callable()
}
class Callable { fun call(payload:Map<String,Any>)=CallTask() }
class Result(val data:Any?)
class CallTask {
  fun addOnSuccessListener(callback:(Result)->Unit):CallTask=this
  fun addOnFailureListener(callback:(Exception)->Unit):CallTask=this
}
