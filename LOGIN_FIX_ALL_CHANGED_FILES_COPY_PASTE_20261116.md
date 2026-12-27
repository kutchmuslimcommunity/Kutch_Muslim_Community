# Full replacement files — KMC login fix, 16 November 2026

Copy each file in full to the displayed project-relative path. Do not replace partial lines.

## `functions/member_sign_in_status.js`

```javascript
"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");
const { signInState } = require("./member_sign_in_policy");

/**
 * Read-only identity verification. Checking an ALREADY activated account must
 * not depend on whether new account activation is currently enabled.
 *
 * This callable does not authorize direct Firestore reads; deployed Firestore
 * rules MUST independently protect the private user profile, especially for
 * accounts still pending OTP. App Check is enforced by the callable runtime.
 */
function createMemberSignInStatusCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall({ region: "asia-south1", enforceAppCheck: true, maxInstances: 20 }, async request => {
    const uid = request.auth?.uid;
    const memberId = request.data?.memberId;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in first.");
    if (typeof memberId !== "string" || !/^[0-9]{8}$/.test(memberId)) {
      throw new HttpsError("invalid-argument", "Invalid Member ID.");
    }

    const user = await auth.getUser(uid);
    const snapshot = await db.collection("users").doc(uid).get();
    const state = signInState({
      uid, email: user.email, memberId, firebasePhone: user.phoneNumber, disabled: user.disabled,
      profile: snapshot.exists ? snapshot.data() : null
    });
    if (state === "deny") {
      throw new HttpsError("permission-denied", "Member identity could not be verified.");
    }

    // Never expose profile data or a registered phone number in this response.
    // The Android client only offers OTP activation when the backend is enabled.
    return {
      state,
      activationAvailable: process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 === "true"
    };
  });
}

module.exports = { createMemberSignInStatusCallable };

```

## `functions/member_sign_in_status_callable.test.js`

```javascript
"use strict";

// Actual handler with in-memory Firebase substitutes. No production access.
const { test } = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

function loadHandler() {
  const original = Module._load;
  Module._load = function (name, parent, main) {
    if (name === "firebase-functions/v2/https") return {
      onCall: (options, handler) => {
        assert.equal(options.enforceAppCheck, true);
        return handler;
      }, HttpsError
    };
    if (name === "firebase-admin/auth") return { getAuth: () => { throw Error("inject auth"); } };
    if (name === "firebase-admin/firestore") return { getFirestore: () => { throw Error("inject db"); } };
    return original.call(this, name, parent, main);
  };
  try {
    delete require.cache[require.resolve("./member_sign_in_status")];
    return require("./member_sign_in_status").createMemberSignInStatusCallable;
  } finally {
    Module._load = original;
  }
}

const create = loadHandler();
const uid = "firebase-member-uid-12345";
const memberId = "12345678";
const mobile = "9876543210";
const email = `${memberId}@kutchmuslim.com`;
function fixture({ activated = false, disabled = false, emailOverride = email, mobileOverride = mobile } = {}) {
  const profile = { memberId, mobile: mobileOverride, accountStatus: activated ? "active" : "pendingActivation",
    accountActivated: activated, phoneOwnershipVerified: activated };
  const auth = { getUser: async id => {
    assert.equal(id, uid);
    return { uid, email: emailOverride, phoneNumber: activated ? `+91${mobile}` : null, disabled };
  }};
  const db = { collection: name => {
    assert.equal(name, "users");
    return { doc: id => {
      assert.equal(id, uid);
      return { get: async () => ({ exists: true, data: () => profile }) };
    }};
  }};
  return create({ auth, db });
}
const request = (id = uid, value = memberId) => ({ auth: id ? { uid: id } : null,
  data: { memberId: value } });

test("verified member signs in without requiring activation feature flag", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  try {
    assert.deepEqual(await fixture({ activated: true })(request()),
      { state: "active", activationAvailable: false });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("pending member is not accidentally activated when activation is disabled", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  try {
    assert.deepEqual(await fixture()(request()),
      { state: "pending", activationAvailable: false });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("pending member can be directed to OTP when activation gate is on", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = "true";
  try {
    assert.deepEqual(await fixture()(request()),
      { state: "pending", activationAvailable: true });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("unknown UID, invalid ID and mismatched auth email are rejected", async () => {
  const h = fixture();
  await assert.rejects(h(request(null)), error => error.code === "unauthenticated");
  await assert.rejects(h(request(uid, "wrong")), error => error.code === "invalid-argument");
  await assert.rejects(fixture({ emailOverride: "other@example.com" })(request()),
    error => error.code === "permission-denied");
});

test("disabled member and mismatched registered mobile are rejected", async () => {
  await assert.rejects(fixture({ disabled: true })(request()),
    error => error.code === "permission-denied");
  await assert.rejects(fixture({ mobileOverride: "0000000000" })(request()),
    error => error.code === "permission-denied");
});

```

## `functions/package.json`

```json
{
  "name": "kmc-enterprise-recovery",
  "version": "1.0.0",
  "private": true,
  "description": "Kutch Muslim Community Enterprise Password Recovery",
  "main": "index.js",
  "engines": {
    "node": "22"
  },
  "scripts": {
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_directory_policy.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check admin_step_up_policy.js && node --check admin_step_up.js && node --check admin_step_up_policy.test.js && node --check admin_step_up.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js && node --check password_recovery_policy.js && node --check password_recovery_policy.test.js && node --check specialized_contact_pagination.test.js && node --check specialized_contact_reissue.test.js && node --check specialized_contact_revocation.test.js && node --check safety_location_policy.js && node --check safety_location.js && node --check safety_location.test.js && node --check safety_trip_policy.js && node --check safety_trip_policy.test.js && node --check safety_batch_policy.js && node --check safety_batch_policy.test.js && node --check safety_alert_policy.js && node --check safety_alert_policy.test.js && node --check member_lifecycle_policy.js && node --check member_lifecycle_policy.test.js && node --check public_listings_callable.test.js",
    "test": "node --test specialized_directory_policy.test.js specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js member_sign_in_status_callable.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js admin_step_up_policy.test.js admin_step_up.test.js safety.test.js password_recovery_policy.test.js specialized_contact_pagination.test.js specialized_contact_reissue.test.js specialized_contact_revocation.test.js safety_location.test.js safety_trip_policy.test.js safety_batch_policy.test.js safety_alert_policy.test.js member_lifecycle_policy.test.js public_listings_callable.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}

```

## `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.core.authentication

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

import kotlinx.coroutines.CancellationException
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
    VERIFICATION_REQUEST_REJECTED,
    SIGNED_OUT,
    UNKNOWN
}

sealed interface MemberLoginResult {

    data class Success(
        val uid: String
    ) : MemberLoginResult

    data class Failure(
        val reason: MemberLoginError
    ) : MemberLoginResult

    /** Firebase password is valid, but this UID has not completed first-phone ownership proof. */
    data class ActivationRequired(val uid: String, val memberId: String, val mobilePrefill: String = "") : MemberLoginResult

    data object MfaRequired : MemberLoginResult
}

class MemberLoginRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-south1")
) {

    companion object {
        private const val EMAIL_DOMAIN = "@kutchmuslim.com"

        private val MEMBER_ID_PATTERN = Regex("^[0-9]{8}$")
    }

    suspend fun signIn(
        memberId: String,
        password: String
    ): MemberLoginResult {

        if (!MEMBER_ID_PATTERN.matches(memberId)) {
            return MemberLoginResult.Failure(
                MemberLoginError.INVALID_MEMBER_ID
            )
        }

        if (password.isEmpty()) {
            return MemberLoginResult.Failure(
                MemberLoginError.EMPTY_PASSWORD
            )
        }

        val internalEmail = memberId + EMAIL_DOMAIN

        return try {

            val credential = auth.signInWithEmailAndPassword(
                internalEmail,
                password
            ).await()

            val user = credential.user

            if (user == null) {

                auth.signOut()

                MemberLoginResult.Failure(
                    MemberLoginError.PROFILE_NOT_VERIFIED
                )

            } else {

                verifyProfile(
                    uid = user.uid,
                    expectedMemberId = memberId,
                    signOutOnNetworkFailure = true,
                    mobilePrefill = password.takeIf { Regex("^[6-9][0-9]{9}$").matches(it) }.orEmpty()
                )
            }

        } catch (cancel: CancellationException) {
            throw cancel

        } catch (_: FirebaseAuthMultiFactorException) {

            // Never bypass an enrolled second factor.
            MemberLoginResult.MfaRequired

        } catch (error: FirebaseAuthException) {

            MemberLoginResult.Failure(
                mapFirebaseError(error.errorCode)
            )

        } catch (_: Exception) {

            MemberLoginResult.Failure(
                MemberLoginError.NETWORK_ERROR
            )
        }
    }

    suspend fun restoreVerifiedSession(): MemberLoginResult {

        val user = auth.currentUser
            ?: return MemberLoginResult.Failure(
                MemberLoginError.SIGNED_OUT
            )

        val email = user.email.orEmpty()

        if (!email.endsWith(EMAIL_DOMAIN)) {

            auth.signOut()

            return MemberLoginResult.Failure(
                MemberLoginError.PROFILE_NOT_VERIFIED
            )
        }

        val memberId = email.removeSuffix(EMAIL_DOMAIN)

        if (!MEMBER_ID_PATTERN.matches(memberId)) {

            auth.signOut()

            return MemberLoginResult.Failure(
                MemberLoginError.PROFILE_NOT_VERIFIED
            )
        }

        return verifyProfile(
            uid = user.uid,
            expectedMemberId = memberId,
            signOutOnNetworkFailure = false
        )
    }

    private suspend fun verifyProfile(
        uid: String,
        expectedMemberId: String,
        signOutOnNetworkFailure: Boolean,
        mobilePrefill: String = ""
    ): MemberLoginResult {

        return try {

            // A callable returns only an activation state. Pre-OTP clients must
            // not read an entire sensitive users/{uid} profile directly.
            val response = functions.getHttpsCallable("getMemberSignInStatusV2")
                .call(mapOf("memberId" to expectedMemberId)).await()
            val payload = response.data as? Map<*, *>
            val state = payload?.get("state") as? String
            // A pending account must not start OTP while the activation handler
            // is intentionally disabled in the Firebase environment.
            val activationAvailable = payload?.get("activationAvailable") == true
            if (auth.currentUser?.uid != uid) {
                auth.signOut()
                MemberLoginResult.Failure(MemberLoginError.SIGNED_OUT)
            } else when (state) {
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
            val reason = when (error.code) {
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                    MemberLoginError.VERIFICATION_BACKEND_MISSING
                FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                    MemberLoginError.ACTIVATION_UNAVAILABLE
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    MemberLoginError.VERIFICATION_REQUEST_REJECTED
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
                FirebaseFunctionsException.Code.UNAVAILABLE ->
                    MemberLoginError.NETWORK_ERROR
                FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                    MemberLoginError.PROFILE_NOT_VERIFIED
                else -> MemberLoginError.UNKNOWN
            }
            MemberLoginResult.Failure(reason)

        } catch (_: Exception) {
            if (signOutOnNetworkFailure) auth.signOut()
            MemberLoginResult.Failure(MemberLoginError.UNKNOWN)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    private fun mapFirebaseError(
        code: String
    ): MemberLoginError {

        return when (code) {

            "ERROR_INVALID_CREDENTIAL",
            "ERROR_INVALID_LOGIN_CREDENTIALS",
            "ERROR_WRONG_PASSWORD",
            "ERROR_USER_NOT_FOUND",
            "ERROR_INVALID_EMAIL" ->
                MemberLoginError.INVALID_CREDENTIALS

            "ERROR_USER_DISABLED" ->
                MemberLoginError.ACCOUNT_DISABLED

            "ERROR_TOO_MANY_REQUESTS" ->
                MemberLoginError.TOO_MANY_REQUESTS

            "ERROR_NETWORK_REQUEST_FAILED" ->
                MemberLoginError.NETWORK_ERROR

            else -> MemberLoginError.UNKNOWN
        }
    }
}
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcLoginScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kutchmuslim.enterprise.core.authentication.MemberLoginError
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository
import com.kutchmuslim.enterprise.core.authentication.MemberLoginResult
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val SupportEmail = "kutchmuslimcommunity@gmail.com"
private const val SupportPhone = "+919925500914"

@Composable
fun KmcLoginScreen(
    onSignedIn: (String) -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onLanguageChange: (String) -> Unit
) {

    val context = LocalContext.current
    val language = LocalKmcLanguage.current
    val isGujarati = language == "gu"

    val preferences = remember(context) {
        context.getSharedPreferences(
            "kmc_member_login",
            Context.MODE_PRIVATE
        )
    }

    val repository = remember {
        MemberLoginRepository()
    }

    val scope = rememberCoroutineScope()

    val savedRememberMe = remember(preferences) {
        preferences.getBoolean("rememberMe", true)
    }

    var rememberMe by rememberSaveable {
        mutableStateOf(savedRememberMe)
    }

    var memberId by rememberSaveable {
        mutableStateOf(
            if (savedRememberMe) {
                preferences.getString("memberId", "").orEmpty()
            } else {
                ""
            }
        )
    }

    // Password is never saved in local preferences.
    var password by remember {
        mutableStateOf("")
    }

    var passwordVisible by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var errorId by remember {
        mutableStateOf<Int?>(null)
    }

    var pendingActivation by remember { mutableStateOf<MemberLoginResult.ActivationRequired?>(null) }
    var showCensusActivation by remember { mutableStateOf(false) }

    var showLoginHelp by rememberSaveable {
        mutableStateOf(false)
    }

    // EXISTING FIREBASE LOGIN LOGIC

    fun signIn() {

        if (isLoading) return

        if (!Regex("^[0-9]{8}$").matches(memberId)) {
            errorId = LocalizedR.string.kmc_login_invalid_member_id
            return
        }

        if (password.isEmpty()) {
            errorId = LocalizedR.string.kmc_login_empty_password
            return
        }

        errorId = null
        isLoading = true

        scope.launch {

            try {

                when (
                    val result = repository.signIn(
                        memberId = memberId,
                        password = password
                    )
                ) {

                    is MemberLoginResult.Success -> {

                        preferences.edit().apply {

                            putBoolean(
                                "rememberMe",
                                rememberMe
                            )

                            if (rememberMe) {
                                putString("memberId", memberId)
                            } else {
                                remove("memberId")
                            }

                        }.apply()

                        password = ""

                        onSignedIn(result.uid)
                    }

                    is MemberLoginResult.Failure -> {

                        errorId = when (result.reason) {

                            MemberLoginError.INVALID_MEMBER_ID ->
                                LocalizedR.string.kmc_login_invalid_member_id

                            MemberLoginError.EMPTY_PASSWORD ->
                                LocalizedR.string.kmc_login_empty_password

                            MemberLoginError.INVALID_CREDENTIALS ->
                                LocalizedR.string.kmc_login_invalid_credentials

                            MemberLoginError.ACCOUNT_DISABLED ->
                                LocalizedR.string.kmc_login_disabled

                            MemberLoginError.TOO_MANY_REQUESTS ->
                                LocalizedR.string.kmc_login_throttled

                            MemberLoginError.NETWORK_ERROR ->
                                LocalizedR.string.kmc_login_network_error

                            MemberLoginError.PROFILE_NOT_VERIFIED ->
                                LocalizedR.string.kmc_login_profile_error

                            MemberLoginError.VERIFICATION_BACKEND_MISSING ->
                                LocalizedR.string.kmc_login_backend_missing

                            MemberLoginError.ACTIVATION_UNAVAILABLE ->
                                LocalizedR.string.kmc_login_activation_unavailable

                            MemberLoginError.VERIFICATION_REQUEST_REJECTED ->
                                LocalizedR.string.kmc_login_verification_rejected

                            else ->
                                LocalizedR.string.kmc_login_generic_error
                        }
                    }

                    is MemberLoginResult.ActivationRequired -> {
                        pendingActivation = result
                    }

                    MemberLoginResult.MfaRequired -> {
                        errorId = LocalizedR.string.kmc_login_mfa_required
                    }
                }

            } catch (cancel: CancellationException) {
                throw cancel

            } catch (_: Exception) {

                errorId = LocalizedR.string.kmc_login_generic_error

            } finally {

                isLoading = false
            }
        }
    }

    LoginUi(
        memberId = memberId,
        password = password,
        passwordVisible = passwordVisible,
        rememberMe = rememberMe,
        isLoading = isLoading,
        errorId = errorId,
        isGujarati = isGujarati,
        onMemberIdChange = { entered ->
            memberId = entered.filter { it in '0'..'9' }.take(8)
            errorId = null
        },
        onPasswordChange = { entered ->
            password = entered
            errorId = null
        },
        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
        onRememberMeChange = { rememberMe = it },
        onSignIn = { signIn() },
        onForgotPassword = onForgotPassword,
        onLoginHelp = { showLoginHelp = true },
        onRegister = onRegister,
        onLanguageChange = onLanguageChange
    )

    pendingActivation?.let { pending ->
        KmcFirstLoginOtpDialog(
            pending = pending,
            onActivated = { uid ->
                pendingActivation = null
                password = ""
                onSignedIn(uid)
            },
            onCancel = {
                repository.signOut()
                pendingActivation = null
                password = ""
            }
        )
    }

    if (showCensusActivation) {
        KmcCensusActivationDialog(
            initialMemberId = memberId,
            onActivated = { uid ->
                showCensusActivation = false
                password = ""
                onSignedIn(uid)
            },
            onCancel = { showCensusActivation = false }
        )
    }

    if (showLoginHelp) {
        val unavailableLabel = if (isGujarati) {
            "આ ઉપકરણમાં યોગ્ય એપ ઉપલબ્ધ નથી."
        } else {
            "No suitable app found on this device."
        }
        val copiedLabel = if (isGujarati) "કૉપી થયું" else "Copied"

        fun openSupportApp(intent: Intent) {
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, unavailableLabel, Toast.LENGTH_SHORT).show()
            }
        }

        LoginSupportUi(
            isGujarati = isGujarati,
            supportEmail = SupportEmail,
            supportPhone = SupportPhone,
            onEmail = {
                val email = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:$SupportEmail")
                    putExtra(Intent.EXTRA_SUBJECT, "Kutch Muslim Community - Login Help")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Hello, I am having trouble logging in. Member ID: " +
                            (memberId.takeIf { it.length == 8 } ?: "Not entered")
                    )
                }
                openSupportApp(email)
            },
            onCall = {
                openSupportApp(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$SupportPhone")))
            },
            onCopy = { value ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                    as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("KMC Support", value))
                Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
            },
            onActivate = {
                showLoginHelp = false
                showCensusActivation = true
            },
            onDismiss = { showLoginHelp = false }
        )
    }
}

```

## `core/localization/src/main/res/values/strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>

    <string name="kmc_app_name">Kutch Muslim Community</string>
    <string name="kmc_welcome">Welcome to Kutch Muslim Community</string>
    <string name="kmc_enterprise">Enterprise Android Application</string>
    <string name="kmc_design_connected">Design System Connected</string>

    <string name="kmc_login">Login</string>
    <string name="kmc_register">Register</string>
    <string name="kmc_forgot_password">Forgot Password?</string>
    <string name="kmc_member_id">Member ID</string>
    <string name="kmc_password">Password</string>

    <string name="kmc_home">Home</string>
    <string name="kmc_profile">My Profile</string>
    <string name="kmc_jobs">Jobs</string>
    <string name="kmc_matrimonial">Matrimonial</string>
    <string name="kmc_family_tree">Family Tree</string>
    <string name="kmc_help">Help</string>
    <string name="kmc_publish">Publish</string>
    <string name="kmc_masjid">Masjid &amp; Madresa</string>
    <string name="kmc_members">Members</string>
    <string name="kmc_safety">Safety</string>
    <string name="kmc_settings">Settings</string>

    <string name="kmc_save">Save</string>
    <string name="kmc_cancel">Cancel</string>
    <string name="kmc_back">Back</string>
    <string name="kmc_next">Next</string>
    <string name="kmc_submit">Submit</string>
    <string name="kmc_search">Search</string>
    <string name="kmc_retry">Retry</string>
    <string name="kmc_loading">Loading…</string>
    <string name="kmc_no_data">No data available</string>
    <string name="kmc_offline">You are offline</string>
    <string name="kmc_logout">Logout</string>

    <string name="kmc_test_button">Test Enterprise Button</string>
    <string name="kmc_button_count">Button clicked: %1$d</string>

    <string name="kmc_navigation_demo">Navigation preview only. Real features will be connected in later steps.</string>
    <string name="kmc_demo_home">Open Demo Home (Debug Only)</string>

    <string name="kmc_cache_demo_title">Offline Database Test</string>
    <string name="kmc_cache_demo_description">Local samples are saved on this device. Cloud synchronization uses a separate test collection.</string>
    <string name="kmc_cache_count">Stored samples: %1$d</string>
    <string name="kmc_cache_add">Add Offline Sample</string>
    <string name="kmc_cache_update">Update Latest Sample</string>
    <string name="kmc_cache_sample_title">Sample Update</string>
    <string name="kmc_cache_sample_summary">Saved locally on this device.</string>
    <string name="kmc_cache_updated_prefix">Updated locally at</string>
    <string name="kmc_cache_empty">No offline samples stored yet.</string>
    <string name="kmc_cache_error">Local database operation failed.</string>

    <string name="kmc_cloud_section_title">Firebase Real-Time Sync</string>
    <string name="kmc_cloud_signin">Waiting for member authentication. Cloud sync is paused.</string>
    <string name="kmc_cloud_connecting">Connecting to Firebase…</string>
    <string name="kmc_cloud_cached">Showing cached cloud data. Checking for new updates…</string>
    <string name="kmc_cloud_live">Live synchronization connected.</string>
    <string name="kmc_cloud_denied">Cloud access denied. Check authentication and security rules.</string>
    <string name="kmc_cloud_error">Unable to synchronize. Previously cached data remains available.</string>
    <string name="kmc_cloud_count">Cached cloud updates: %1$d</string>
    <string name="kmc_cloud_empty">No approved cloud updates available.</string>

    <string name="kmc_login_brand_name">Kutch Muslim Community</string>
    <string name="kmc_login_tagline">Let\'s Get Together</string>
    <string name="kmc_login_member_hint">Enter last 8 digits of Aadhaar Card</string>
    <string name="kmc_login_sign_in">Sign In</string>
    <string name="kmc_remember_me">Remember Me</string>
    <string name="kmc_show_password">Show password</string>
    <string name="kmc_hide_password">Hide password</string>
    <string name="kmc_login_new_member">New Member?</string>
    <string name="kmc_login_register_here">Register Here</string>
    <string name="kmc_register_here">New Member? Register Here</string>
    <string name="kmc_login_help">Having Trouble with Login? Click Here</string>
    <string name="kmc_login_help_unavailable">No email application is available on this device.</string>
    <string name="kmc_login_founder">Founder: Amirsha Saiyad +91 9925500914</string>

    <string name="kmc_login_invalid_member_id">Member ID must contain exactly 8 digits.</string>
    <string name="kmc_login_empty_password">Please enter your password.</string>
    <string name="kmc_login_invalid_credentials">Invalid Member ID or password.</string>
    <string name="kmc_login_disabled">This account has been disabled. Please contact support.</string>
    <string name="kmc_login_throttled">Too many login attempts. Please try again later.</string>
    <string name="kmc_login_network_error">Network unavailable. Check your internet connection.</string>
    <string name="kmc_login_backend_missing">Login verification service is not deployed. Please contact support.</string>
    <string name="kmc_login_activation_unavailable">First-time account activation is not enabled on this server yet.</string>
    <string name="kmc_login_verification_rejected">Secure login verification was rejected. Check the app session and Firebase App Check setup.</string>
    <string name="kmc_login_profile_error">Member profile could not be verified. Check your connection or contact support.</string>
    <string name="kmc_login_generic_error">Unable to log in. Please try again.</string>
    <string name="kmc_login_mfa_required">This account requires second-factor verification. Please use the existing app until MFA is integrated.</string>

</resources>
```

## `core/localization/src/main/res/values-gu/strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>

    <string name="kmc_app_name">કચ્છ મુસ્લિમ સમાજ</string>
    <string name="kmc_welcome">કચ્છ મુસ્લિમ સમાજમાં આપનું સ્વાગત છે</string>
    <string name="kmc_enterprise">એન્ટરપ્રાઇઝ એન્ડ્રોઇડ એપ્લિકેશન</string>
    <string name="kmc_design_connected">ડિઝાઇન સિસ્ટમ જોડાઈ ગઈ છે</string>

    <string name="kmc_login">લોગિન</string>
    <string name="kmc_register">નોંધણી કરો</string>
    <string name="kmc_forgot_password">પાસવર્ડ ભૂલી ગયા છો?</string>
    <string name="kmc_member_id">મેમ્બર ID</string>
    <string name="kmc_password">પાસવર્ડ</string>

    <string name="kmc_home">હોમ</string>
    <string name="kmc_profile">મારી પ્રોફાઇલ</string>
    <string name="kmc_jobs">નોકરીઓ</string>
    <string name="kmc_matrimonial">લગ્ન સંબંધ</string>
    <string name="kmc_family_tree">વંશવૃક્ષ</string>
    <string name="kmc_help">મદદ</string>
    <string name="kmc_publish">પ્રકાશિત કરો</string>
    <string name="kmc_masjid">મસ્જિદ અને મદરેસા</string>
    <string name="kmc_members">સભ્યો</string>
    <string name="kmc_safety">સુરક્ષા</string>
    <string name="kmc_settings">સેટિંગ્સ</string>

    <string name="kmc_save">સાચવો</string>
    <string name="kmc_cancel">રદ કરો</string>
    <string name="kmc_back">પાછળ</string>
    <string name="kmc_next">આગળ</string>
    <string name="kmc_submit">સબમિટ કરો</string>
    <string name="kmc_search">શોધો</string>
    <string name="kmc_retry">ફરી પ્રયાસ કરો</string>
    <string name="kmc_loading">લોડ થઈ રહ્યું છે…</string>
    <string name="kmc_no_data">કોઈ માહિતી ઉપલબ્ધ નથી</string>
    <string name="kmc_offline">તમે ઑફલાઇન છો</string>
    <string name="kmc_logout">લોગઆઉટ</string>

    <string name="kmc_test_button">એન્ટરપ્રાઇઝ બટન ચકાસો</string>
    <string name="kmc_button_count">બટન દબાવ્યું: %1$d</string>

    <string name="kmc_navigation_demo">આ ફક્ત નેવિગેશનનું પૂર્વદર્શન છે. વાસ્તવિક સુવિધાઓ આગળના તબક્કામાં જોડાશે.</string>
    <string name="kmc_demo_home">ડેમો હોમ ખોલો (માત્ર ડિબગ)</string>

    <string name="kmc_cache_demo_title">ઓફલાઇન ડેટાબેઝ પરીક્ષણ</string>
    <string name="kmc_cache_demo_description">સ્થાનિક નમૂના આ ફોનમાં સાચવાય છે. ક્લાઉડ સિંક માટે અલગ પરીક્ષણ કલેક્શન વપરાય છે.</string>
    <string name="kmc_cache_count">સાચવેલા નમૂના: %1$d</string>
    <string name="kmc_cache_add">ઓફલાઇન નમૂનો ઉમેરો</string>
    <string name="kmc_cache_update">છેલ્લો નમૂનો અપડેટ કરો</string>
    <string name="kmc_cache_sample_title">નમૂના અપડેટ</string>
    <string name="kmc_cache_sample_summary">આ ફોનમાં માહિતી સાચવવામાં આવી છે.</string>
    <string name="kmc_cache_updated_prefix">ફોનમાં અપડેટનો સમય</string>
    <string name="kmc_cache_empty">હજી કોઈ ઓફલાઇન નમૂનો સાચવેલો નથી.</string>
    <string name="kmc_cache_error">સ્થાનિક ડેટાબેઝમાં પ્રક્રિયા નિષ્ફળ ગઈ.</string>

    <string name="kmc_cloud_section_title">ફાયરબેઝ રિયલ-ટાઇમ સિંક</string>
    <string name="kmc_cloud_signin">સભ્ય લોગિનની રાહ જોવાઈ રહી છે. ક્લાઉડ સિંક બંધ છે.</string>
    <string name="kmc_cloud_connecting">ફાયરબેઝ સાથે જોડાઈ રહ્યું છે…</string>
    <string name="kmc_cloud_cached">સાચવેલી ક્લાઉડ માહિતી દેખાડવામાં આવી રહી છે. નવા અપડેટ તપાસી રહ્યા છીએ…</string>
    <string name="kmc_cloud_live">લાઇવ સિંક જોડાઈ ગયું છે.</string>
    <string name="kmc_cloud_denied">ક્લાઉડ ઍક્સેસની મંજૂરી નથી. લોગિન અને સુરક્ષા નિયમો તપાસો.</string>
    <string name="kmc_cloud_error">સિંક થઈ શક્યું નથી. અગાઉ સાચવેલી માહિતી ઉપલબ્ધ છે.</string>
    <string name="kmc_cloud_count">સાચવેલા ક્લાઉડ અપડેટ: %1$d</string>
    <string name="kmc_cloud_empty">કોઈ મંજૂર થયેલા ક્લાઉડ અપડેટ ઉપલબ્ધ નથી.</string>

    <string name="kmc_login_brand_name">કચ્છ મુસ્લિમ કમ્યુનિટી</string>
    <string name="kmc_login_tagline">ચાલો સાથે મળીએ</string>
    <string name="kmc_login_member_hint">આધાર કાર્ડના છેલ્લા ૮ આંકડા નાખો</string>
    <string name="kmc_login_sign_in">લોગિન કરો</string>
    <string name="kmc_remember_me">મને યાદ રાખો</string>
    <string name="kmc_show_password">પાસવર્ડ બતાવો</string>
    <string name="kmc_hide_password">પાસવર્ડ છુપાવો</string>
    <string name="kmc_login_new_member">શું તમે નવા મેમ્બર છો?</string>
    <string name="kmc_login_register_here">અહીં રજીસ્ટ્રેશન કરો</string>
    <string name="kmc_register_here">નવા સભ્ય છો? અહીં નોંધણી કરો</string>
    <string name="kmc_login_help">લોગિનમાં તકલીફ હોય તો અહીં ક્લિક કરો</string>
    <string name="kmc_login_help_unavailable">આ ફોનમાં ઇમેઇલ એપ ઉપલબ્ધ નથી.</string>
    <string name="kmc_login_founder">સ્થાપક (ફાઉન્ડર): અમીરશા સૈયદ +91 9925500914</string>

    <string name="kmc_login_invalid_member_id">મેમ્બર ID બરાબર ૮ અંકની હોવી જોઈએ.</string>
    <string name="kmc_login_empty_password">કૃપા કરીને પાસવર્ડ દાખલ કરો.</string>
    <string name="kmc_login_invalid_credentials">મેમ્બર ID અથવા પાસવર્ડ ખોટો છે.</string>
    <string name="kmc_login_disabled">આ ખાતું બંધ કરવામાં આવ્યું છે. મદદ માટે સંપર્ક કરો.</string>
    <string name="kmc_login_throttled">ઘણા લોગિન પ્રયાસો થયા છે. થોડી વાર પછી ફરી પ્રયાસ કરો.</string>
    <string name="kmc_login_network_error">ઇન્ટરનેટ કનેક્શન તપાસો.</string>
    <string name="kmc_login_backend_missing">લૉગિન ચકાસણી સેવા સર્વર પર ઉપલબ્ધ નથી. સહાય મેળવો.</string>
    <string name="kmc_login_activation_unavailable">પ્રથમ વાર ખાતું સક્રિય કરવાની સુવિધા આ સર્વર પર હજુ ચાલુ નથી.</string>
    <string name="kmc_login_verification_rejected">સુરક્ષિત લૉગિન ચકાસણી નકારવામાં આવી. એપ સત્ર અને Firebase App Check તપાસો.</string>
    <string name="kmc_login_profile_error">સભ્ય પ્રોફાઇલ ચકાસી શકાઈ નથી. કનેક્શન તપાસો અથવા મદદ મેળવો.</string>
    <string name="kmc_login_generic_error">લોગિન થઈ શક્યું નથી. ફરી પ્રયાસ કરો.</string>
    <string name="kmc_login_mfa_required">આ ખાતા માટે બીજા તબક્કાની ચકાસણી જરૂરી છે. MFA જોડાય ત્યાં સુધી જૂની એપ વાપરો.</string>

</resources>
```

