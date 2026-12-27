package com.kutchmuslim.enterprise.features.profile

import com.google.firebase.functions.FirebaseFunctions

internal object MatrimonialFirebaseDataSource {
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun changeMatrimonialVisibility(
        publish: Boolean,
        expectedRevision: Long?,
        finished: (Map<*, *>?) -> Unit
    ) {
        functions.getHttpsCallable("setMyMatrimonialVisibilityV2")
            .call(mapOf("publish" to publish, "expectedRevision" to expectedRevision))
            .addOnSuccessListener { finished(it.data as? Map<*, *>) }
            .addOnFailureListener { finished(null) }
    }
}
