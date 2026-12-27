package com.kutchmuslim.enterprise.features.profile

/** Stable data access facade shared by the main and specialized pages. */
internal object MemberProfileRepository {
    private val source = MemberProfileFirebaseDataSource
    data class CurrentIdentity(val uid: String, val email: String?, val phoneNumber: String?)

    internal sealed interface ProfileEvent {
        data class Content(val values: Map<String, Any?>, val fromCache: Boolean) : ProfileEvent
        data object Missing : ProfileEvent
        data object CacheMiss : ProfileEvent
        data class Failed(val temporary: Boolean) : ProfileEvent
    }

    fun currentUid() = source.currentUid()
    fun currentIdentity() = source.currentIdentity()
    fun revisionMillis(value: Any?) = source.revisionMillis(value)
    fun timestampFromMillis(value: Long) = source.timestampFromMillis(value)
    fun observe(uid: String, onEvent: (ProfileEvent) -> Unit) = source.observe(uid, onEvent)
    fun readPhoto(uid: String, path: String, finished: (ByteArray?) -> Unit) = ProfilePhotoFirebaseDataSource.readPhoto(uid, path, finished)
    fun readSpecialized(uid: String, type: String, finished: (Map<String, Any?>?) -> Unit) =
        SpecializedProfileFirebaseDataSource.readSpecialized(uid, type, finished)
    fun saveQuickPreference(key: String, value: String, revision: Long?, finished: (Boolean) -> Unit) =
        source.saveQuickPreference(key, value, revision, finished)
    suspend fun lookupDependent(memberId: String, ownerMemberId: String, relation: String) =
        source.lookupDependent(memberId, ownerMemberId, relation)
    fun saveProfile(mainChanges: Map<String, Any>, bilingualChanges: Map<String, Map<String, String>>,
                    specializedChanges: List<Map<String, Any?>>, revision: Long?, finished: (Boolean) -> Unit) =
        ProfileSaveFirebaseDataSource.saveProfile(mainChanges, bilingualChanges, specializedChanges, revision, finished)
    fun changeMatrimonialVisibility(publish: Boolean, expectedRevision: Long?, finished: (Map<*, *>?) -> Unit) =
        MatrimonialFirebaseDataSource.changeMatrimonialVisibility(publish, expectedRevision, finished)
}
