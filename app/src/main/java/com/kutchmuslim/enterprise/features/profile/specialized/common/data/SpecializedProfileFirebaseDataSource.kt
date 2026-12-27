package com.kutchmuslim.enterprise.features.profile

import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

internal object SpecializedProfileFirebaseDataSource {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val database by lazy { FirebaseFirestore.getInstance() }

    suspend fun readOwnCached(uid: String, type: String): Map<String, Any?>? {
        if (auth.currentUser?.uid != uid || type !in specializedTypes) return null
        val snapshot = try {
            kotlinx.coroutines.withTimeoutOrNull(3000L) {
                database.collection("users").document(uid).collection("specializedProfiles").document(type)
                    .get(com.google.firebase.firestore.Source.CACHE).await()
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
        if (snapshot == null || !snapshot.exists() || snapshot.metadata.hasPendingWrites() || auth.currentUser?.uid != uid) return null
        val data = snapshot.data.orEmpty()
        return data.takeIf { it["ownerUid"] == null || it["ownerUid"] == uid }
    }

    fun readSpecialized(
        uid: String,
        type: String,
        finished: (Map<String, Any?>?) -> Unit
    ) {
        if (auth.currentUser?.uid != uid || type !in specializedTypes) {
            finished(null)
            return
        }
        database.collection("users").document(uid)
            .collection("specializedProfiles").document(type)
            .get()
            .addOnSuccessListener { finished(it.data.orEmpty()) }
            .addOnFailureListener { finished(null) }
    }

    fun observeCareer(uid: String, finished: (CareerReadEvent) -> Unit): ListenerRegistration? {
        if (auth.currentUser?.uid != uid) {
            finished(CareerReadEvent.Failed(CareerReadIssue.SIGN_IN))
            return null
        }
        return database.collection("users").document(uid).collection("specializedProfiles").document("career")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (auth.currentUser?.uid != uid) return@addSnapshotListener
                val event = when {
                    error != null -> CareerReadEvent.Failed(when (error.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> CareerReadIssue.ACCESS_DENIED
                        FirebaseFirestoreException.Code.UNAUTHENTICATED -> CareerReadIssue.SIGN_IN
                        FirebaseFirestoreException.Code.UNAVAILABLE -> CareerReadIssue.UNAVAILABLE
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> CareerReadIssue.TIMEOUT
                        else -> CareerReadIssue.READ_FAILED
                    })
                    snapshot == null -> CareerReadEvent.Failed(CareerReadIssue.READ_FAILED)
                    else -> careerSnapshotEvent(snapshot.exists(), snapshot.metadata.isFromCache,
                        snapshot.metadata.hasPendingWrites(), snapshot.data.orEmpty())
                }
                finished(event)
            }
    }

    fun observeMatrimonial(uid: String, finished: (CareerReadEvent) -> Unit): ListenerRegistration? {
        if (auth.currentUser?.uid != uid) {
            finished(CareerReadEvent.Failed(CareerReadIssue.SIGN_IN))
            return null
        }
        return database.collection("users").document(uid).collection("specializedProfiles").document("matrimonial")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (auth.currentUser?.uid != uid) return@addSnapshotListener
                val event = when {
                    error != null -> CareerReadEvent.Failed(when (error.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED -> CareerReadIssue.ACCESS_DENIED
                        FirebaseFirestoreException.Code.UNAUTHENTICATED -> CareerReadIssue.SIGN_IN
                        FirebaseFirestoreException.Code.UNAVAILABLE -> CareerReadIssue.UNAVAILABLE
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> CareerReadIssue.TIMEOUT
                        else -> CareerReadIssue.READ_FAILED
                    })
                    snapshot == null -> CareerReadEvent.Failed(CareerReadIssue.READ_FAILED)
                    else -> careerSnapshotEvent(snapshot.exists(), snapshot.metadata.isFromCache,
                        snapshot.metadata.hasPendingWrites(), snapshot.data.orEmpty())
                }
                finished(event)
            }
    }

    private val specializedTypes = setOf(
        "career", "matrimonial", "samajik", "doctor", "lawyer", "political", "other"
    )
}
