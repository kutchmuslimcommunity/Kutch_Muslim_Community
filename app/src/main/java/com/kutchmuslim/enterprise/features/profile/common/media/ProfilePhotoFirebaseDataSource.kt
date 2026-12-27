package com.kutchmuslim.enterprise.features.profile

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage

internal object ProfilePhotoFirebaseDataSource {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }

    fun readPhoto(uid: String, path: String, finished: (ByteArray?) -> Unit) {
        if (auth.currentUser?.uid != uid || path != primaryProfilePhotoPath(uid, path)) {
            finished(null)
            return
        }
        storage.reference.child(path)
            .getBytes(6L * 1024 * 1024)
            .addOnSuccessListener { finished(it) }
            .addOnFailureListener { finished(null) }
    }
}
