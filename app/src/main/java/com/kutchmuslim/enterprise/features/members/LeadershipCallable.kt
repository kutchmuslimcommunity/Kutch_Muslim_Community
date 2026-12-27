package com.kutchmuslim.enterprise.features.members

import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Only the default member session; never log tokens or retry a potentially committed write. */
internal class MemberCredentialException(val diagnostic: String, cause: Throwable? = null) : Exception(diagnostic, cause)
internal object LeadershipCallable {
    private val app get() = FirebaseApp.getInstance()
    private val auth get() = FirebaseAuth.getInstance(app)
    private fun requireOwner(uid: String) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) throw MemberCredentialException("MEMBER_SIGN_IN_REQUIRED")
    }
    private suspend fun prepare(uid: String, force: Boolean) {
        requireOwner(uid)
        val user = auth.currentUser ?: throw MemberCredentialException("MEMBER_SIGN_IN_REQUIRED")
        try {
            if (user.getIdToken(force).await().token.isNullOrBlank()) throw MemberCredentialException("MEMBER_AUTH_TOKEN_UNAVAILABLE")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw MemberCredentialException("MEMBER_AUTH_TOKEN_UNAVAILABLE", e) }
        requireOwner(uid)
        try {
            if (FirebaseAppCheck.getInstance(app).getAppCheckToken(force).await().token.isNullOrBlank()) throw MemberCredentialException("MEMBER_APP_CHECK_UNAVAILABLE")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw MemberCredentialException("MEMBER_APP_CHECK_UNAVAILABLE", e) }
        requireOwner(uid)
    }
    suspend fun call(uid: String, args: Map<String, Any>): Map<*, *> {
        // Try cached tokens first. A token acquisition failure may be transient.
        try { prepare(uid, false) } catch (e: MemberCredentialException) {
            if (e.diagnostic == "MEMBER_SIGN_IN_REQUIRED") throw e
            prepare(uid, true)
        }
        suspend fun invoke(): Map<*, *> {
            requireOwner(uid)
            val result = FirebaseFunctions.getInstance(app, "asia-south1").getHttpsCallable("listMemberLeadershipV3").call(args).await().data
            requireOwner(uid)
            return result as? Map<*, *> ?: error("MEMBER_INVALID_RESPONSE")
        }
        try { return invoke() } catch (e: FirebaseFunctionsException) {
            if (e.code != FirebaseFunctionsException.Code.UNAUTHENTICATED || args["operation"] == "save") throw e
            prepare(uid, true)
            return invoke()
        }
    }
}
internal fun memberDiagnostic(e: Exception): String {
    if (e is MemberCredentialException) return e.diagnostic
    if (e is FirebaseFunctionsException) {
        val known = setOf("MEMBER_SIGN_IN_REQUIRED", "MEMBER_ACCESS_DENIED", "MEMBER_DIRECTORY_NOT_ENABLED", "MEMBER_SCOPE_UNAVAILABLE", "MEMBER_INVALID_POSITIONS", "MEMBER_POSITIONS_CHANGED", "MEMBER_PHOTO_UNAVAILABLE", "MEMBER_INVALID_REQUEST", "MEMBER_INVALID_PHOTO")
        val message = e.message.orEmpty()
        if (message in known) return message
        return "MEMBER_CALLABLE_${e.code.name}"
    }
    if (e is com.google.firebase.FirebaseNetworkException || e is java.io.IOException) return "MEMBER_NETWORK_UNAVAILABLE"
    val localCode=e.message.orEmpty()
    if(localCode in setOf("MEMBER_CACHE_COMMIT_FAILED","MEMBER_INVALID_RESPONSE","MEMBER_INVALID_ROW")) return localCode
    return "MEMBER_READ_FAILED"
}
