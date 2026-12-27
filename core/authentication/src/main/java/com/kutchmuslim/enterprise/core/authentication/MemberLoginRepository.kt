package com.kutchmuslim.enterprise.core.authentication

import android.util.Log
import android.os.SystemClock
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

enum class MemberLoginError {
    INVALID_MEMBER_ID,
    EMPTY_PASSWORD,
    INVALID_CREDENTIALS,
    ACCOUNT_DISABLED,
    TOO_MANY_REQUESTS,
    NETWORK_ERROR,
    PROFILE_NOT_VERIFIED,
    VERIFICATION_BACKEND_MISSING,
    ACTIVATION_UNAVAILABLE,
    APP_CHECK_TOKEN_UNAVAILABLE,
    AUTH_TOKEN_UNAVAILABLE,
    VERIFICATION_REQUEST_REJECTED,
    SIGNED_OUT,
    UNKNOWN
}

sealed interface MemberLoginResult {
    data class Success(val uid: String) : MemberLoginResult
    data class Failure(val reason: MemberLoginError, val firebaseCode: String? = null) : MemberLoginResult

    /** Password was valid, but the member has not yet completed phone ownership verification. */
    data class ActivationRequired(
        val uid: String,
        val memberId: String,
        val mobilePrefill: String = ""
    ) : MemberLoginResult

    data object MfaRequired : MemberLoginResult
}

/**
 * Login remains server-authorized. Neither successful Firebase Auth nor a saved session
 * is enough to open Home without the getMemberSignInStatusV2 response.
 *
 * Diagnostics intentionally log ONLY error categories. Never log a token, member ID,
 * password, phone number, UID, or the raw exception message.
 */
class MemberLoginRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1"),
    private val appCheck: FirebaseAppCheck = FirebaseAppCheck.getInstance()
) {
    companion object {
        private const val EMAIL_DOMAIN = "@kutchmuslim.com"
        private val MEMBER_ID_PATTERN = Regex("^[0-9]{8}$")
        private val MOBILE_PATTERN = Regex("^[6-9][0-9]{9}$")
        private const val LOG_TAG = "KMCLoginVerify"
    }

    suspend fun signIn(memberId: String, password: String): MemberLoginResult {
        if (!MEMBER_ID_PATTERN.matches(memberId)) {
            return MemberLoginResult.Failure(MemberLoginError.INVALID_MEMBER_ID)
        }
        if (password.isEmpty()) {
            return MemberLoginResult.Failure(MemberLoginError.EMPTY_PASSWORD)
        }

        return try {
            val credential = auth.signInWithEmailAndPassword(memberId + EMAIL_DOMAIN, password).await()
            val user = credential.user
            if (user == null) {
                auth.signOut()
                MemberLoginResult.Failure(MemberLoginError.PROFILE_NOT_VERIFIED)
            } else {
                verifyProfile(
                    uid = user.uid,
                    expectedMemberId = memberId,
                    signOutOnNetworkFailure = true,
                    mobilePrefill = password.takeIf(MOBILE_PATTERN::matches).orEmpty()
                )
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: FirebaseAuthMultiFactorException) {
            MemberLoginResult.MfaRequired
        } catch (error: FirebaseAuthException) {
            MemberLoginResult.Failure(mapFirebaseError(error.errorCode), error.errorCode)
        } catch (_: FirebaseNetworkException) {
            MemberLoginResult.Failure(MemberLoginError.NETWORK_ERROR, "ERROR_NETWORK_REQUEST_FAILED")
        } catch (_: Exception) {
            MemberLoginResult.Failure(MemberLoginError.UNKNOWN)
        }
    }

    suspend fun restoreVerifiedSession(): MemberLoginResult {
        val user = auth.currentUser
            ?: return MemberLoginResult.Failure(MemberLoginError.SIGNED_OUT)
        val email = user.email.orEmpty()
        if (!email.endsWith(EMAIL_DOMAIN)) {
            auth.signOut()
            return MemberLoginResult.Failure(MemberLoginError.PROFILE_NOT_VERIFIED)
        }
        val memberId = email.removeSuffix(EMAIL_DOMAIN)
        if (!MEMBER_ID_PATTERN.matches(memberId)) {
            auth.signOut()
            return MemberLoginResult.Failure(MemberLoginError.PROFILE_NOT_VERIFIED)
        }
        return verifyProfile(
            uid = user.uid,
            expectedMemberId = memberId,
            signOutOnNetworkFailure = false
        )
    }

    /** Acquire the same two mandatory credentials concurrently; neither check is skipped. */
    private suspend fun credentialPreflight(uid: String, refresh: Boolean): MemberLoginError? = coroutineScope {
        val user = auth.currentUser ?: return@coroutineScope MemberLoginError.SIGNED_OUT
        if (user.uid != uid) return@coroutineScope MemberLoginError.SIGNED_OUT

        val authResult = async {
            try {
                val idToken = user.getIdToken(refresh).await().token
                if (idToken.isNullOrBlank()) {
                    Log.w(LOG_TAG, "AUTH_TOKEN_UNAVAILABLE: empty ID token")
                    MemberLoginError.AUTH_TOKEN_UNAVAILABLE
                } else null
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.w(LOG_TAG, "AUTH_TOKEN_UNAVAILABLE: ${error.javaClass.simpleName}")
                when ((error as? FirebaseAuthException)?.errorCode) {
                    "ERROR_USER_DISABLED" -> MemberLoginError.ACCOUNT_DISABLED
                    "ERROR_USER_NOT_FOUND" -> MemberLoginError.PROFILE_NOT_VERIFIED
                    else -> MemberLoginError.AUTH_TOKEN_UNAVAILABLE
                }
            }
        }
        val checkResult = async {
            try {
                val token = appCheck.getAppCheckToken(refresh).await().token
                if (token.isBlank()) {
                    Log.w(LOG_TAG, "APP_CHECK_TOKEN_UNAVAILABLE: empty token")
                    MemberLoginError.APP_CHECK_TOKEN_UNAVAILABLE
                } else null
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.w(LOG_TAG, "APP_CHECK_TOKEN_UNAVAILABLE: ${error.javaClass.simpleName}")
                MemberLoginError.APP_CHECK_TOKEN_UNAVAILABLE
            }
        }
        val authError = authResult.await()
        if (authError != null) {
            checkResult.cancel()
            return@coroutineScope authError
        }
        val checkError = checkResult.await()
        if (checkError != null) return@coroutineScope checkError
        if (auth.currentUser?.uid == uid) null else MemberLoginError.SIGNED_OUT
    }

    private suspend fun verifyProfile(
        uid: String,
        expectedMemberId: String,
        signOutOnNetworkFailure: Boolean,
        mobilePrefill: String = ""
    ): MemberLoginResult {
        try {
            // Preflight distinguishes a local token failure from a server rejection.
            // The Firebase Functions SDK still attaches and verifies these tokens itself.
            val preflightStarted = SystemClock.elapsedRealtime()
            val preflight = credentialPreflight(uid, refresh = false)
            Log.i("KMCStartup", "credential_preflight_ms=${SystemClock.elapsedRealtime() - preflightStarted}")
            if (preflight != null) {
                if (signOutOnNetworkFailure) auth.signOut()
                return MemberLoginResult.Failure(preflight)
            }

            val callable = functions.getHttpsCallable("getMemberSignInStatusV2")
            val args = mapOf("memberId" to expectedMemberId)
            val callableStarted = SystemClock.elapsedRealtime()
            val response = try {
                callable.call(args).await()
            } catch (error: FirebaseFunctionsException) {
                if (error.code != FirebaseFunctionsException.Code.UNAUTHENTICATED) throw error
                Log.w(LOG_TAG, "VERIFICATION_REQUEST_REJECTED: refreshing credentials once")
                // An expired/stale token may be fixed by one refresh. This NEVER
                // bypasses server Auth, App Check or profile-ownership checks.
                val refreshed = credentialPreflight(uid, refresh = true)
                if (refreshed != null) {
                    if (signOutOnNetworkFailure) auth.signOut()
                    return MemberLoginResult.Failure(refreshed)
                }
                callable.call(args).await()
            }

            Log.i("KMCStartup", "member_callable_ms=${SystemClock.elapsedRealtime() - callableStarted}")
            val payload = response.data as? Map<*, *>
            val state = payload?.get("state") as? String
            val activationAvailable = payload?.get("activationAvailable") == true
            if (auth.currentUser?.uid != uid) {
                // This response belongs to the outgoing account, never sign out its replacement.
                return MemberLoginResult.Failure(MemberLoginError.SIGNED_OUT)
            }

            return when (state) {
                "active" -> MemberLoginResult.Success(uid)
                "pending" -> when {
                    !activationAvailable -> {
                        auth.signOut()
                        MemberLoginResult.Failure(MemberLoginError.ACTIVATION_UNAVAILABLE)
                    }
                    signOutOnNetworkFailure ->
                        MemberLoginResult.ActivationRequired(uid, expectedMemberId, mobilePrefill)
                    else -> {
                        auth.signOut()
                        MemberLoginResult.Failure(MemberLoginError.PROFILE_NOT_VERIFIED)
                    }
                }
                else -> {
                    auth.signOut()
                    MemberLoginResult.Failure(MemberLoginError.PROFILE_NOT_VERIFIED)
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FirebaseFunctionsException) {
            if (signOutOnNetworkFailure) auth.signOut()
            Log.w(LOG_TAG, "CALLABLE_FAILURE: ${error.code.name}")
            val reason = when (error.code) {
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                    MemberLoginError.VERIFICATION_BACKEND_MISSING
                FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                    MemberLoginError.ACTIVATION_UNAVAILABLE
                FirebaseFunctionsException.Code.UNAUTHENTICATED -> {
                    Log.w(LOG_TAG, "VERIFICATION_REQUEST_REJECTED: server did not accept request")
                    MemberLoginError.VERIFICATION_REQUEST_REJECTED
                }
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
                FirebaseFunctionsException.Code.UNAVAILABLE -> MemberLoginError.NETWORK_ERROR
                FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                    MemberLoginError.PROFILE_NOT_VERIFIED
                else -> MemberLoginError.UNKNOWN
            }
            return MemberLoginResult.Failure(reason, "FUNCTION_${error.code.name}")
        } catch (error: Exception) {
            if (signOutOnNetworkFailure) auth.signOut()
            Log.w(LOG_TAG, "LOGIN_VERIFICATION_ERROR: ${error.javaClass.simpleName}")
            return MemberLoginResult.Failure(MemberLoginError.UNKNOWN)
        }
    }

    fun signOut() = auth.signOut()

    private fun mapFirebaseError(code: String): MemberLoginError = when (code) {
        "ERROR_INVALID_CREDENTIAL",
        "ERROR_INVALID_LOGIN_CREDENTIALS",
        "ERROR_WRONG_PASSWORD",
        "ERROR_USER_NOT_FOUND",
        "ERROR_INVALID_EMAIL" -> MemberLoginError.INVALID_CREDENTIALS
        "ERROR_USER_DISABLED" -> MemberLoginError.ACCOUNT_DISABLED
        "ERROR_TOO_MANY_REQUESTS" -> MemberLoginError.TOO_MANY_REQUESTS
        "ERROR_NETWORK_REQUEST_FAILED" -> MemberLoginError.NETWORK_ERROR
        else -> MemberLoginError.UNKNOWN
    }
}
