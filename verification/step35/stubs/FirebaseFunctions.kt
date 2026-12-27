package com.google.firebase.functions
class HttpsCallableResult(val data: Any? = null)
class FakeTask {
    fun addOnSuccessListener(listener: (HttpsCallableResult) -> Unit): FakeTask = this
    fun addOnFailureListener(listener: (Exception) -> Unit): FakeTask = this
}
class HttpsCallableReference { fun call(args: Map<String, Any>): FakeTask = FakeTask() }
class FirebaseFunctions {
    companion object { fun getInstance(region: String) = FirebaseFunctions() }
    fun getHttpsCallable(name: String) = HttpsCallableReference()
}
