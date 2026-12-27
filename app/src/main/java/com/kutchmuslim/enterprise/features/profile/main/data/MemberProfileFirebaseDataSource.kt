package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.authentication.RegistrationRepository
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.functions.FirebaseFunctions
import com.kutchmuslim.enterprise.features.profile.MemberProfileRepository.CurrentIdentity
import com.kutchmuslim.enterprise.features.profile.MemberProfileRepository.ProfileEvent

internal object MemberProfileFirebaseDataSource {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val database by lazy { FirebaseFirestore.getInstance() }
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun currentUid(): String? = auth.currentUser?.uid

    fun currentIdentity(): CurrentIdentity? = auth.currentUser?.let {
        CurrentIdentity(it.uid, it.email, it.phoneNumber)
    }

    fun revisionMillis(value: Any?): Long? = (value as? com.google.firebase.Timestamp)?.toDate()?.time

    fun timestampFromMillis(value: Long): Any = com.google.firebase.Timestamp(java.util.Date(value))

    /** Callers must remove the returned registration at disposal; the backend rules own access. */
    fun observe(uid: String, onEvent: (ProfileEvent) -> Unit): ListenerRegistration =
        database.collection("users").document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                val event = when {
                    failure != null -> ProfileEvent.Failed(failure.code in setOf(
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED))
                    snapshot == null -> ProfileEvent.Failed(false)
                    !snapshot.exists() && snapshot.metadata.isFromCache -> ProfileEvent.CacheMiss
                    !snapshot.exists() -> ProfileEvent.Missing
                    else -> ProfileEvent.Content(
                        snapshot.data.orEmpty(), snapshot.metadata.isFromCache || snapshot.metadata.hasPendingWrites()
                    )
                }
                onEvent(event)
            }

    /** Local owner document only. Never starts a server request or grants write authority. */
    suspend fun readOwnCachedProfile(uid: String): Map<String, Any?>? {
        if (auth.currentUser?.uid != uid) return null
        val snapshot = try {
            database.collection("users").document(uid)
                .get(com.google.firebase.firestore.Source.CACHE).let { task ->
                    kotlinx.coroutines.withTimeoutOrNull(3000L) { task.await() }
                }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
        if (snapshot == null || !snapshot.exists() || snapshot.metadata.hasPendingWrites() ||
            auth.currentUser?.uid != uid) return null
        val saved = snapshot.data.orEmpty()
        val identity = currentIdentity()
        return saved.takeIf { MemberProfileIdentity.matches(
            saved["memberId"] as? String, saved["mobile"] as? String,
            uid, identity?.uid, identity?.email, identity?.phoneNumber
        ) }
    }

    fun saveQuickPreference(key: String, value: String, revision: Long?, finished: (Boolean) -> Unit) {
        val payload = QuickPreferenceSaveContract.payload(key, value, revision)
        if (payload == null) {
            finished(false)
            return
        }
        functions.getHttpsCallable("setMyQuickPreferenceV2")
            .call(payload)
            .addOnSuccessListener { result ->
                finished(QuickPreferenceSaveContract.acknowledges(result.data, key, value))
            }
            .addOnFailureListener { finished(false) }
    }

    // Reuse the same rate-limited family lookup as Registration, not public discovery.
    private val registrationRepository by lazy { RegistrationRepository() }

    suspend fun lookupDependent(memberId: String, ownerMemberId: String, relation: String) =
        registrationRepository.lookupMember(memberId, ownerMemberId, relation)
}
