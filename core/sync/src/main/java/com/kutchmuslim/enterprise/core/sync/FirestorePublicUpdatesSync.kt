package com.kutchmuslim.enterprise.core.sync

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges

import com.kutchmuslim.enterprise.core.database.CachedPublicUpdate
import com.kutchmuslim.enterprise.core.database.PublicUpdatesCache

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

enum class CloudSyncStatus {
    SIGN_IN_REQUIRED,
    CONNECTING,
    CACHED,
    LIVE,
    PERMISSION_DENIED,
    ERROR
}

private sealed interface SyncEvent {

    data object SignedOut : SyncEvent

    data class Connecting(
        val uid: String
    ) : SyncEvent

    data class Snapshot(
        val uid: String,
        val fromCache: Boolean,
        val firstServerSnapshot: Boolean,
        val allRecords: List<CachedPublicUpdate>,
        val changedRecords: List<CachedPublicUpdate>,
        val deletedIds: List<String>
    ) : SyncEvent

    data class Failed(
        val uid: String,
        val permissionDenied: Boolean
    ) : SyncEvent
}

class FirestorePublicUpdatesSync(
    private val cache: PublicUpdatesCache,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        // Dedicated test collection.
        // Never point this at existing member collections.
        private const val COLLECTION = "enterprise_dev_public_updates"
        private const val MAX_RESULTS = 50
    }

    fun observeStatus(): Flow<CloudSyncStatus> = flow {

        callbackFlow<SyncEvent> {

            var initialized = false
            var activeUid: String? = null
            var registration: ListenerRegistration? = null

            val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->

                val uid = firebaseAuth.currentUser?.uid

                if (initialized && uid == activeUid) {
                    return@AuthStateListener
                }

                initialized = true
                activeUid = uid

                registration?.remove()
                registration = null

                if (uid == null) {

                    trySend(SyncEvent.SignedOut)

                } else {

                    trySend(SyncEvent.Connecting(uid))

                    var receivedServerSnapshot = false

                    registration = firestore
                        .collection(COLLECTION)
                        .whereEqualTo("status", "approved")
                        .limit(MAX_RESULTS.toLong())
                        .addSnapshotListener(
                            MetadataChanges.INCLUDE
                        ) { snapshot, error ->

                            if (error != null) {

                                val permissionDenied =
                                    error is FirebaseFirestoreException &&
                                            error.code ==
                                            FirebaseFirestoreException.Code.PERMISSION_DENIED

                                trySend(
                                    SyncEvent.Failed(
                                        uid = uid,
                                        permissionDenied = permissionDenied
                                    )
                                )

                            } else if (snapshot != null) {

                                val fromCache =
                                    snapshot.metadata.isFromCache

                                val firstServer =
                                    !fromCache && !receivedServerSnapshot

                                if (!fromCache) {
                                    receivedServerSnapshot = true
                                }

                                val allRecords =
                                    snapshot.documents.mapNotNull {
                                        it.toCacheRecord()
                                    }

                                val changedRecords =
                                    snapshot.documentChanges
                                        .filter {
                                            it.type !=
                                                    DocumentChange.Type.REMOVED
                                        }
                                        .mapNotNull {
                                            it.document.toCacheRecord()
                                        }

                                val deletedIds =
                                    snapshot.documentChanges
                                        .filter {
                                            it.type ==
                                                    DocumentChange.Type.REMOVED
                                        }
                                        .map {
                                            "cloud-${it.document.id}"
                                        }

                                trySend(
                                    SyncEvent.Snapshot(
                                        uid = uid,
                                        fromCache = fromCache,
                                        firstServerSnapshot = firstServer,
                                        allRecords = allRecords,
                                        changedRecords = changedRecords,
                                        deletedIds = deletedIds
                                    )
                                )
                            }
                        }
                }
            }

            auth.addAuthStateListener(authListener)

            awaitClose {
                registration?.remove()
                auth.removeAuthStateListener(authListener)
            }

        }.collect { event ->

            try {

                when (event) {

                    SyncEvent.SignedOut -> {

                        // Never retain cloud records after logout.
                        cache.clearCloudUpdates()

                        emit(CloudSyncStatus.SIGN_IN_REQUIRED)
                    }

                    is SyncEvent.Connecting -> {

                        emit(CloudSyncStatus.CONNECTING)
                    }

                    is SyncEvent.Failed -> {

                        if (auth.currentUser?.uid == event.uid) {

                            if (event.permissionDenied) {

                                cache.clearCloudUpdates()

                                emit(
                                    CloudSyncStatus.PERMISSION_DENIED
                                )

                            } else {

                                emit(CloudSyncStatus.ERROR)
                            }
                        }
                    }

                    is SyncEvent.Snapshot -> {

                        if (auth.currentUser?.uid != event.uid) {
                            return@collect
                        }

                        if (event.fromCache) {

                            // Cached snapshots can be incomplete.
                            // Never delete records based on cache alone.
                            cache.mergeCloudCache(
                                event.changedRecords
                            )

                            emit(CloudSyncStatus.CACHED)

                        } else if (event.firstServerSnapshot) {

                            // Authoritative initial server result.
                            // Also removes records no longer approved.
                            cache.replaceCloudSnapshot(
                                event.allRecords
                            )

                            emit(CloudSyncStatus.LIVE)

                        } else {

                            // Only process added/modified/removed data.
                            cache.applyCloudChanges(
                                updated = event.changedRecords,
                                deletedIds = event.deletedIds
                            )

                            emit(CloudSyncStatus.LIVE)
                        }
                    }
                }

            } catch (cancel: CancellationException) {
                throw cancel

            } catch (_: Exception) {
                emit(CloudSyncStatus.ERROR)
            }
        }
    }

    private fun DocumentSnapshot.toCacheRecord(): CachedPublicUpdate? {

        val fields = data ?: return null

        if (fields["status"] != "approved") {
            return null
        }

        val title = (fields["title"] as? String)
            ?.trim()
            ?.take(140)
            .orEmpty()

        if (title.isBlank()) {
            return null
        }

        val summary = (fields["summary"] as? String)
            ?.trim()
            ?.take(800)
            .orEmpty()

        val publishedAt =
            (fields["publishedAtMillis"] as? Number)
                ?.toLong()
                ?: return null

        if (publishedAt <= 0L) {
            return null
        }

        return CachedPublicUpdate(
            id = "cloud-$id",
            title = title,
            summary = summary,
            publishedAtMillis = publishedAt,
            refreshedAtMillis = System.currentTimeMillis()
        )
    }
}