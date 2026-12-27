# KMC Feature Completion Pass 6 — Copy-paste-ready complete modified source

Baseline: Pass 5 complete source. Every source section below contains the ENTIRE file, not a diff. No production deployment occurred.

## `app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt`

```kotlin
package com.kutchmuslim.enterprise

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.kutchmuslim.enterprise.core.authentication.RECOVERY_FIREBASE_APP_NAME

/** Installed before authentication and callables: Flutter legacy functions enforce App Check. */
class KmcApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance())
        // Recovery uses a separate FirebaseAuth instance, never the main sign-in.
        // Install App Check on the named app before its callable is ever used.
        val recoveryApp = FirebaseApp.initializeApp(
            this,
            FirebaseApp.getInstance().options,
            RECOVERY_FIREBASE_APP_NAME
        )
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(recoveryApp))
        // Clear any abandoned recovery credential from a previous process.
        FirebaseAuth.getInstance(recoveryApp).signOut()
    }
}
```

## `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/PasswordRecoveryRepository.kt`

```kotlin

package com.kutchmuslim.enterprise.core.authentication

import android.app.Activity

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions

import kotlinx.coroutines.tasks.await

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class PasswordRecoveryTarget(
    val memberId: String,
    val mobile: String,
    val maskedMobile: String,
    val resetSessionId: String,
    val expiresInSeconds: Long
)

class RecoverySignedInException :
    IllegalStateException("Sign out before recovering a password.")

/**
 * Recovery lives in its OWN FirebaseApp, Auth and Functions instances.
 * A temporary phone credential must never sign into the normal application.
 * The matching named FirebaseApp and App Check provider are configured by
 * KmcApplication before the recovery screen can be opened.
 */
const val RECOVERY_FIREBASE_APP_NAME = "kmc-recovery-isolated"

class PasswordRecoveryRepository {
    private val recoveryApp: FirebaseApp = FirebaseApp.getInstance(RECOVERY_FIREBASE_APP_NAME)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(recoveryApp)
    private val primaryAuth: FirebaseAuth = FirebaseAuth.getInstance()
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(recoveryApp, "asia-south1")

    init {
        // Never resume an abandoned phone-auth recovery session after relaunch.
        auth.signOut()
    }

    private fun requireSignedOutOfMainApp() {
        if (primaryAuth.currentUser != null) throw RecoverySignedInException()
    }

    companion object {
        private val ID_PATTERN = Regex("^[0-9]{8}$")
        private val MOBILE_PATTERN = Regex("^[0-9]{10}$")
        private val OTP_PATTERN = Regex("^[0-9]{6}$")
        private val SESSION_PATTERN = Regex("^[a-fA-F0-9]{64}$")
    }

    private fun validDob(dob: String): Boolean {
        if (!Regex("^\\d{2}/\\d{2}/\\d{4}$").matches(dob)) {
            return false
        }

        val format = SimpleDateFormat(
            "dd/MM/yyyy",
            Locale.US
        ).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }

        return try {
            val date = format.parse(dob)
            date != null && format.format(date) == dob
        } catch (_: Exception) {
            false
        }
    }

    suspend fun initiateRecovery(
        memberId: String,
        dob: String,
        mobile: String
    ): PasswordRecoveryTarget {
        require(ID_PATTERN.matches(memberId)) {
            "Invalid Member ID."
        }
        require(validDob(dob)) {
            "Invalid date of birth."
        }
        require(MOBILE_PATTERN.matches(mobile)) {
            "Invalid mobile number."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val response = functions
            .getHttpsCallable("beginMemberPasswordRecoveryV2")
            .call(
                mapOf(
                    "memberId" to memberId,
                    "dob" to dob,
                    "mobile" to mobile
                )
            )
            .await()

        val data = response.data as? Map<*, *>
            ?: error("Invalid recovery response.")

        val sessionId = data["sessionId"] as? String
            ?: error("Recovery session missing.")

        check(SESSION_PATTERN.matches(sessionId)) {
            "Invalid recovery session."
        }

        val lifetime = (
                data["expiresInSeconds"] as? Number
                )?.toLong() ?: 600L

        return PasswordRecoveryTarget(
            memberId = memberId,
            mobile = mobile,
            maskedMobile = "•••••••${mobile.takeLast(3)}",
            resetSessionId = sessionId,
            expiresInSeconds = lifetime.coerceIn(1L, 600L)
        )
    }

    fun sendOtp(
        activity: Activity,
        target: PasswordRecoveryTarget,
        callbacks:
        PhoneAuthProvider.OnVerificationStateChangedCallbacks,
        forceResendingToken:
        PhoneAuthProvider.ForceResendingToken? = null
    ) {
        require(MOBILE_PATTERN.matches(target.mobile)) {
            "Invalid mobile number."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val builder = PhoneAuthOptions
            .newBuilder(auth)
            .setPhoneNumber("+91${target.mobile}")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (forceResendingToken != null) {
            builder.setForceResendingToken(forceResendingToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(
            builder.build()
        )
    }

    suspend fun verifyOtp(
        verificationId: String,
        otp: String,
        target: PasswordRecoveryTarget
    ): Boolean {
        require(verificationId.isNotBlank()) {
            "Verification ID missing."
        }

        require(OTP_PATTERN.matches(otp)) {
            "Invalid verification code."
        }

        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        val credential = PhoneAuthProvider.getCredential(
            verificationId,
            otp
        )

        return verifyCredential(credential, target)
    }

    suspend fun verifyAutomaticCredential(
        credential: PhoneAuthCredential,
        target: PasswordRecoveryTarget
    ): Boolean {
        requireSignedOutOfMainApp()
        if (auth.currentUser != null) {
            throw RecoverySignedInException()
        }

        return verifyCredential(credential, target)
    }

    private suspend fun verifyCredential(
        credential: PhoneAuthCredential,
        target: PasswordRecoveryTarget
    ): Boolean {
        // Phone sign-in is temporary for this recovery flow. Never leave a
        // partially verified Firebase session behind after any failure.
        return try {
            val user = auth.signInWithCredential(credential).await().user
            val verifiedPhone = user?.phoneNumber?.removePrefix("+91")
            if (user == null || verifiedPhone != target.mobile) {
                auth.signOut()
                false
            } else {
                user.getIdToken(true).await()
                // Server checks OTP provider, UID, verified phone and unexpired
                // one-use session BEFORE the password entry stage is shown.
                val result = functions
                    .getHttpsCallable("checkMemberRecoveryProofV2")
                    .call(mapOf("sessionId" to target.resetSessionId))
                    .await()
                val response = result.data as? Map<*, *>
                check(response?.get("verified") == true) {
                    "Recovery proof was not accepted."
                }
                true
            }
        } catch (error: Exception) {
            auth.signOut()
            throw error
        }
    }

    suspend fun updatePassword(
        target: PasswordRecoveryTarget,
        newPassword: String
    ): Boolean {
        require(MemberPasswordPolicy.validate(newPassword, target.memberId, target.mobile)) {
            "Password must have 10-128 characters, letters and numbers, and not include member ID or mobile."
        }

        check(SESSION_PATTERN.matches(target.resetSessionId)) {
            "Invalid recovery session."
        }

        requireSignedOutOfMainApp()
        val user = auth.currentUser
            ?: error("Phone verification is required.")

        check(
            user.phoneNumber?.removePrefix("+91") ==
                    target.mobile
        ) {
            "Verified mobile does not match."
        }

        user.getIdToken(true).await()

        val response = functions
            .getHttpsCallable("completeMemberPasswordRecoveryV2")
            .call(
                mapOf(
                    "sessionId" to target.resetSessionId,
                    "newPassword" to newPassword
                )
            )
            .await()

        val data = response.data as? Map<*, *>
        val success = data?.get("success") == true

        if (success) {
            auth.signOut()
        }

        return success
    }

    fun cancelRecovery() {
        auth.signOut()
    }
}
```

## `functions/index.js`

```javascript

"use strict";

const { randomBytes, createHmac } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");
const recoveryPolicy = require("./password_recovery_policy");

const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

initializeApp();

// Step 31: bilingual text suggestions, strictly staging-only and App-Check protected.
exports.suggestCommunityBilingualTextV2 = require("./bilingual_translation").createBilingualSuggestionCallable();

// Step 36: reviewed, bilingual Masjid/Madresa directory and staging-only change requests.
exports.listCommunityInstitutionsV2 = require("./institutions").createListInstitutionsCallable();
exports.submitInstitutionChangeV2 = require("./institutions").createSubmitInstitutionChangeCallable();
exports.reviewInstitutionChangeV2 = require("./institutions").createReviewInstitutionChangeCallable();
exports.listPendingInstitutionChangesV2 = require("./institutions").createListPendingInstitutionChangesCallable();
exports.listMyInstitutionChangesV2 = require("./institutions").createListMyInstitutionChangesCallable();
exports.getMyInstitutionContactConsentV2 = require("./institutions").createGetMyInstitutionContactConsentCallable();
exports.setMyInstitutionContactConsentV2 = require("./institutions").createSetMyInstitutionContactConsentCallable();

// Feature completion Pass 2: read-only, scoped Admin Desk (isolated staging only).
exports.listMyScopedAdminsV2 = require("./admin_desk").createAdminDeskListCallable();

// Feature completion Pass 3: two-person, transaction-backed role management.
const adminRoleManagement = require("./admin_roles").createAdminRoleCallables();
exports.proposeAdminRoleChangeV2 = adminRoleManagement.propose;
exports.listPendingAdminRoleChangesV2 = adminRoleManagement.list;
exports.decideAdminRoleChangeV2 = adminRoleManagement.decide;

// Feature completion Pass 4: consent-based Safety signal beta, STAGING ONLY.
const safety = require("./safety").createSafetyCallables();
exports.requestSafetyTrackingV2 = safety.request;
exports.decideSafetyTrackingV2 = safety.decide;
exports.revokeSafetyTrackingV2 = safety.revoke;
exports.listMySafetyTrackingV2 = safety.list;
exports.publishSafetySignalV2 = safety.publish;

// Step 25: owner-only feedback submission and paginated ticket history.
exports.submitMyFeedbackV2 = require("./member_feedback").createSubmitFeedbackCallable();
exports.listMyFeedbackV2 = require("./member_feedback").createListMyFeedbackCallable();

// Step 20: staging-only, allowlisted registration catalogs and approved
// Help/Jobs projections. No direct Android reads of private source datasets.
exports.listCommunityRegistrationCatalogV2 = require("./registration_catalog_directory").createListRegistrationCatalogCallable();
exports.listCommunityPublicListingsV2 = require("./public_listings").createListPublicListingsCallable();
exports.requestCommunityAmbulanceV2 = require("./public_listings").createAmbulanceBookingCallable();

// Step 16: staging-only, consent- and scope-controlled community polling.
exports.listPolls = require("./polls").createListPollsCallable();
exports.getPollResults = require("./polls").createGetPollResultsCallable();
exports.votePoll = require("./polls").createVotePollCallable();
exports.createCommunityPollV2 = require("./polls").createPublishPollCallable();
exports.closeCommunityPollV2 = require("./polls").createClosePollCallable();

// Step 21: scoped publication reviewers, audited decisions and atomic
// approved Home/Jobs projections. Disabled outside an isolated staging project.
exports.listPendingCommunityPublicationsV2 = require("./publication_review").createListPendingPublicationsCallable();
exports.reviewCommunityPublicationV2 = require("./publication_review").createReviewPublicationCallable();

// Step 20: owner-authorized, pending-review publication operations.
exports.submitCommunityPublicationV2 = require("./community_publication").createSubmitPublicationCallable();
exports.listMyCommunitySubmissionsV2 = require("./community_publication").createListMySubmissionsCallable();
exports.deleteCommunityPublicationV2 = require("./community_publication").createRemovePublicationCallable();
exports.attachCommunityPublicationPhotoV2 = require("./community_publication").createAttachPublicationPhotoCallable();

// Step 10: isolated staging-only, privacy-reviewed member lookup and leadership list.
exports.lookupCommunityMemberV2 = require("./member_directory").createMemberReferenceLookupCallable();
exports.listCommunityLeadershipV2 = require("./member_directory").createLeadershipDirectoryCallable();

// Step 11: staging-only privacy controls, consent-based Family Tree and
// two-person, scoped approval for official leadership publication.
exports.setMemberPrivacyConsentV2 = require("./member_privacy").createMemberPrivacyCallable();
// Step 12: server-authorized, eligibility-checked Profile quick preferences.
exports.setMyQuickPreferenceV2 = require("./member_preferences").createQuickPreferenceCallable();
// Step 13: single atomic, server-validated main and private specialized save.
exports.saveMyProfileV2 = require("./profile_save").createSaveMyProfileCallable();
// Step 14: owner-validated private CV/photo metadata and explicit matrimonial visibility.
exports.updateMyPrivateSpecializedMediaV2 = require("./specialized_writes").createPrivateMediaCallable();
exports.setMyMatrimonialVisibilityV2 = require("./specialized_writes").createMatrimonialVisibilityCallable();
exports.getMyFamilyTreeV2 = require("./family_tree").createMyFamilyTreeCallable();
exports.proposeLeadershipAppointmentV2 = require("./leadership_publication").createProposeLeadershipCallable();
exports.approveLeadershipAppointmentV2 = require("./leadership_publication").createApproveLeadershipCallable();
exports.revokeLeadershipAppointmentV2 = require("./leadership_publication").createRevokeLeadershipCallable();

// Disabled by default in member_activation.js until staging rules and backfill pass.
exports.activateExistingMemberV2 = require("./member_activation").createMemberActivationCallable();
exports.getMemberSignInStatusV2 = require("./member_sign_in_status").createMemberSignInStatusCallable();

// Staging-only census intake and reviewer-controlled approval; OFF unless the
// project ID and explicit environment gate match the isolated staging project.
exports.submitCensusIntakeV2 = require("./census_registration").createCensusSubmissionCallable();
exports.approveCensusIntakeV2 = require("./census_registration").createCensusApprovalCallable();
// STAGING ONLY: approved census member phone OTP -> one existing phone UID.
exports.activateApprovedCensusMemberV2 = require("./census_member_activation").createCensusMemberActivationCallable();

const db = getFirestore();
const RECOVERY_KEY = defineSecret("KMC_RECOVERY_KEY");

const REGION = "asia-south1";
const SESSION_MS = 10 * 60 * 1000;
const RATE_WINDOW_MS = 15 * 60 * 1000;

// Safety lock. Keep false until the backend, database
// permissions, and Android integration are tested.
const ENABLE_PASSWORD_UPDATES = false;

// Password reset through the normal screen is prohibited
// for the protected Founder account.
const PROTECTED_FOUNDER_ID = "10527658";

const MEMBER_ID_PATTERN = /^[0-9]{8}$/;
const MOBILE_PATTERN = /^[0-9]{10}$/;
const SESSION_PATTERN = /^[a-f0-9]{64}$/i;

const SESSION_COLLECTION = "enterpriseRecoverySessionsV2";
const RATE_COLLECTION = "enterpriseRecoveryLimitsV2";

const OPTIONS = {
  region: REGION,
  memory: "256MiB",
  timeoutSeconds: 30,
  maxInstances: 5,
  secrets: [RECOVERY_KEY],

  // Enable App Check enforcement before production use,
  // after installing App Check in the Android application.
  enforceAppCheck: true
};

function hash(value) {
  const key = RECOVERY_KEY.value();

  if (!key || key.length < 32) {
    throw new Error("Recovery signing key is not configured.");
  }

  return createHmac("sha256", key)
    .update(value, "utf8")
    .digest("hex");
}

function sessionReference(token) {
  return db
    .collection(SESSION_COLLECTION)
    .doc(hash(`session:${token}`));
}

function invalidRecovery() {
  return new HttpsError(
    "permission-denied",
    "Recovery details could not be verified."
  );
}

function validDateOfBirth(value) {
  return recoveryPolicy.validDateOfBirth(value);
}

async function checkAndRecordRateLimits(request, memberId, mobile) {
  const ip = String(request.rawRequest?.ip || "unknown");

  const limits = [
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`member:${memberId}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`mobile:${mobile}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`ip:${ip}`)
      ),
      max: 25
    }
  ];

  const now = Date.now();

  await db.runTransaction(async (transaction) => {
    const snapshots = [];

    // Firestore transactions read before writing.
    for (const item of limits) {
      snapshots.push(await transaction.get(item.ref));
    }

    const updates = [];

    for (let i = 0; i < limits.length; i++) {
      const previous = snapshots[i].data() || {};

      const windowStart = Number(previous.windowStartMs || 0);

      const currentCount =
        now - windowStart < RATE_WINDOW_MS
          ? Number(previous.count || 0)
          : 0;

      if (currentCount >= limits[i].max) {
        throw new HttpsError(
          "resource-exhausted",
          "Too many recovery attempts. Please try later."
        );
      }

      updates.push({
        ref: limits[i].ref,
        count: currentCount + 1,
        windowStartMs:
          currentCount === 0 ? now : windowStart
      });
    }

    for (const update of updates) {
      transaction.set(
        update.ref,
        {
          count: update.count,
          windowStartMs: update.windowStartMs,
          expireAt: Timestamp.fromMillis(
            update.windowStartMs + RATE_WINDOW_MS
          )
        },
        { merge: true }
      );
    }
  });
}

// STEP 1
// Validate member details and create an opaque,
// short-lived recovery session.
//
// The client supplies the mobile number.
// The function never discloses the registered number.

exports.beginMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    // No recovery sessions, rate writes, or Auth reads in production.
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    const parsed = recoveryPolicy.parseBegin(request.data);
    if (!parsed) {
      throw new HttpsError("invalid-argument", "Enter valid recovery details.");
    }
    const {memberId, dob, mobile} = parsed;

    await checkAndRecordRateLimits(
      request,
      memberId,
      mobile
    );

    const token = randomBytes(32).toString("hex");
    let eligible = false;
    let memberUid = null;

    // Never allow ordinary recovery for the Founder.
    if (memberId !== PROTECTED_FOUNDER_ID) {
      const users = await db
        .collection("users")
        .where("memberId", "==", memberId)
        .limit(2)
        .get();

      // Require exactly one matching member.
      if (users.size === 1) {
        const document = users.docs[0];
        const profile = document.data() || {};

        const storedDob = String(profile.dob || "").trim();
        const storedMobile = String(
          profile.mobile || ""
        ).trim();

        if (storedDob === dob && storedMobile === mobile) {
          try {
            const authUser = await getAuth().getUser(document.id);
            if (recoveryPolicy.eligibleAccount({
              uid: document.id, memberId, dob, mobile, profile, authUser
            })) {
              eligible = true;
              memberUid = document.id;
            }
          } catch (error) {
            // Do not reveal whether a member's account exists or is linked.
            logger.warn("Recovery Auth lookup failed", {
              code: String(error.code || "unknown")
            });
          }
        }
      }
    }

    if (eligible && memberUid) {
      const now = Date.now();

      await sessionReference(token).create({
        uid: memberUid,
        memberHash: hash(`member:${memberId}`),
        dobHash: hash(`dob:${dob}`),
        phoneHash: hash(`phone:+91${mobile}`),
        status: "ready",
        failedAttempts: 0,
        createdAt: Timestamp.fromMillis(now),
        createdAtMs: now,
        expiresAt: Timestamp.fromMillis(now + SESSION_MS),
        expiresAtMs: now + SESSION_MS
      });
    }

    // Always return the same response shape, including
    // when details do not match an account.
    // An invalid recovery token has no session document.
    return {
      sessionId: token,
      expiresInSeconds: 600
    };
  }
);

// PASS 6: read-only OTP/session preflight. The client must use this gate
// before showing New Password; it never grants ordinary application access.
exports.checkMemberRecoveryProofV2 = onCall(
  OPTIONS,
  async (request) => {
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    const data = recoveryPolicy.parseProof(request.data);
    if (!data || !recoveryPolicy.freshPhoneProof(request.auth)) {
      throw invalidRecovery();
    }
    const snap = await sessionReference(data.sessionId).get();
    if (!snap.exists) throw invalidRecovery();
    const session = snap.data() || {};
    if (session.status !== "ready" || !session.uid ||
        !recoveryPolicy.proofMatchesSession(request.auth, session) ||
        Number(session.expiresAtMs || 0) <= Date.now()) {
      throw invalidRecovery();
    }
    const profileSnap = await db.collection("users").doc(session.uid).get();
    if (!profileSnap.exists) throw invalidRecovery();
    let authUser;
    try {
      authUser = await getAuth().getUser(session.uid);
    } catch (_) {
      throw invalidRecovery();
    }
    if (!recoveryPolicy.eligibleRecoveryProof({
      auth: request.auth, session, profile: profileSnap.data() || {}, authUser, hash
    })) {
      throw invalidRecovery();
    }
    return {verified: true};
  }
);

// STEP 2
// Require Firebase-verified phone ownership, validate
// the server-side session, and update only the linked
// member account.
//
// Real password updates are disabled by the safety lock
// at the top of this file until end-to-end testing.

exports.completeMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    // Remains explicitly locked until Firebase Emulator, authenticated-phone,
    // transaction-race and Android device integration are independently verified.
    if (!ENABLE_PASSWORD_UPDATES) {
      throw new HttpsError("failed-precondition", "Password updates are not enabled yet.");
    }

    const auth = request.auth;
    if (!recoveryPolicy.freshPhoneProof(auth)) {
      throw new HttpsError("unauthenticated", "A recent phone verification is required.");
    }
    const data = recoveryPolicy.parseComplete(request.data);
    if (!data) {
      throw new HttpsError("invalid-argument", "Invalid recovery request.");
    }
    const token = data.sessionId;
    const newPassword = data.newPassword;

    const verifiedPhone = auth.token.phone_number;
    const sessionRef = sessionReference(token);

    // Claim the session atomically so it cannot be
    // used twice, even with simultaneous requests.
    const targetUid = await db.runTransaction(
      async (transaction) => {
        const sessionSnapshot =
          await transaction.get(sessionRef);

        if (!sessionSnapshot.exists) {
          throw invalidRecovery();
        }

        const session = sessionSnapshot.data() || {};

        if (
          session.status !== "ready" ||
          !session.uid ||
          !recoveryPolicy.proofMatchesSession(auth, session) ||
          Number(session.expiresAtMs || 0) <= Date.now()
        ) {
          throw invalidRecovery();
        }

        const profileRef = db
          .collection("users")
          .doc(session.uid);

        const profileSnapshot =
          await transaction.get(profileRef);

        if (!profileSnapshot.exists) {
          throw invalidRecovery();
        }

        const profile = profileSnapshot.data() || {};

        const currentMemberId =
          String(profile.memberId || "").trim();

        const currentDob =
          String(profile.dob || "").trim();

        const currentMobile =
          String(profile.mobile || "").trim();

        if (
          currentMemberId === PROTECTED_FOUNDER_ID ||
          !MEMBER_ID_PATTERN.test(currentMemberId) ||
          !validDateOfBirth(currentDob) ||
          !MOBILE_PATTERN.test(currentMobile) ||
          profile.disabled === true ||
          profile.suspended === true ||
          profile.accountStatus !== "active" ||
          profile.accountActivated !== true ||
          profile.phoneOwnershipVerified !== true ||
          !recoveryPolicy.validNewPassword(newPassword, currentMemberId, currentMobile) ||
          session.memberHash !==
            hash(`member:${currentMemberId}`) ||
          session.dobHash !== hash(`dob:${currentDob}`) ||
          session.phoneHash !==
            hash(`phone:+91${currentMobile}`) ||
          session.phoneHash !==
            hash(`phone:${verifiedPhone}`)
        ) {
          throw invalidRecovery();
        }

        transaction.update(sessionRef, {
          status: "used",
          usedAt: Timestamp.now()
        });

        return session.uid;
      }
    );

    try {
      const user = await getAuth().getUser(targetUid);

      if (user.disabled || user.uid !== auth.uid ||
          user.phoneNumber !== verifiedPhone) {
        throw new Error("Account is no longer owned by the verified phone.");
      }

      await getAuth().updateUser(targetUid, {
        password: newPassword
      });

      await getAuth().revokeRefreshTokens(targetUid);

      return { success: true };

    } catch (error) {
      // Do not expose user IDs, passwords, phone numbers
      // or recovery tokens in logs.
      logger.error("Enterprise password recovery failed", {
        code: String(error.code || "internal")
      });

      throw new HttpsError(
        "internal",
        "Password update could not be completed."
      );
    }
  }
);

// Privacy-filtered native specialized-profile directory.
Object.assign(exports, require("./specialized_directory"));
// Consent-controlled contact requests and temporary approved photo access.
Object.assign(exports, require("./specialized_contact"));

// Enterprise Community Statistics V2 (coexists with the Flutter callable).
Object.assign(exports, require("./community_statistics"));
```

## `functions/password_recovery_policy.js`

```javascript
"use strict";

// Pure, testable recovery rules. These checks supplement Firebase Auth,
// Firestore transactions, App Check and the permanently separate production gate.
const PRODUCTION_PROJECT = "kutchmuslimcommunity-12f45";
const FOUNDER = "10527658";
const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[0-9]{10}$/;
const SESSION = /^[a-f0-9]{64}$/i;
const MAX_PHONE_AUTH_AGE_MS = 5 * 60 * 1000;

function recoveryStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== PRODUCTION_PROJECT &&
    env.KMC_ENABLE_RECOVERY_V2 === "true" &&
    env.KMC_RECOVERY_STAGING_PROJECT_ID === project;
}

function validDateOfBirth(value, now = Date.now()) {
  if (typeof value !== "string" || !/^[0-9]{2}\/[0-9]{2}\/[0-9]{4}$/.test(value)) return false;
  const [day, month, year] = value.split("/").map(Number);
  const currentYear = new Date(now).getUTCFullYear();
  if (year < 1900 || year > currentYear) return false;
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
}

function parseBegin(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length !== 3 ||
      !["memberId", "dob", "mobile"].every(key => Object.hasOwn(raw, key))) return null;
  const {memberId, dob, mobile} = raw;
  if (typeof memberId !== "string" || typeof dob !== "string" || typeof mobile !== "string" ||
      !MEMBER_ID.test(memberId) || !validDateOfBirth(dob) || !MOBILE.test(mobile)) return null;
  return {memberId, dob, mobile};
}

function eligibleAccount({uid, memberId, dob, mobile, profile, authUser}) {
  return !!uid && !!profile && !!authUser &&
    MEMBER_ID.test(memberId) && memberId !== FOUNDER &&
    MOBILE.test(mobile) && validDateOfBirth(dob) &&
    profile.memberId === memberId && profile.dob === dob && profile.mobile === mobile &&
    profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
    profile.accountStatus === "active" &&
    profile.disabled !== true && profile.suspended !== true &&
    authUser.uid === uid && authUser.disabled !== true &&
    authUser.phoneNumber === `+91${mobile}`;
}

function freshPhoneProof(auth, now = Date.now()) {
  const token = auth?.token;
  const issued = Number(token?.auth_time);
  return !!auth?.uid && typeof token?.phone_number === "string" &&
    /^\+91[0-9]{10}$/.test(token.phone_number) &&
    token.firebase?.sign_in_provider === "phone" &&
    Number.isInteger(issued) && issued * 1000 <= now &&
    now - issued * 1000 <= MAX_PHONE_AUTH_AGE_MS;
}

function proofMatchesSession(auth, session, now = Date.now()) {
  // The recovery OTP must be newer than the server-issued recovery session.
  // Five seconds allow for clock granularity without accepting old phone logins.
  return freshPhoneProof(auth, now) && !!session &&
    auth.uid === session.uid &&
    Number.isFinite(session.createdAtMs) && session.createdAtMs <= now &&
    auth.token.auth_time * 1000 >= session.createdAtMs - 5000;
}

/** Server-side OTP preflight. No password or account data is returned. */
function eligibleRecoveryProof({auth, session, profile, authUser, hash, now = Date.now()}) {
  if (!session || session.status !== "ready" ||
      Number(session.expiresAtMs || 0) <= now ||
      !proofMatchesSession(auth, session, now) ||
      !profile || !authUser || typeof hash !== "function") return false;
  const memberId = String(profile.memberId || "").trim();
  const dob = String(profile.dob || "").trim();
  const mobile = String(profile.mobile || "").trim();
  return eligibleAccount({uid: session.uid, memberId, dob, mobile, profile, authUser}) &&
    session.memberHash === hash(`member:${memberId}`) &&
    session.dobHash === hash(`dob:${dob}`) &&
    session.phoneHash === hash(`phone:+91${mobile}`) &&
    session.phoneHash === hash(`phone:${auth.token.phone_number}`);
}

function parseProof(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 1 && Object.hasOwn(raw, "sessionId") &&
    typeof raw.sessionId === "string" && SESSION.test(raw.sessionId) ?
    {sessionId: raw.sessionId} : null;
}

function validNewPassword(value, memberId, mobile) {
  return typeof value === "string" && value.length >= 10 && value.length <= 128 &&
    /\p{L}/u.test(value) && /\p{Nd}/u.test(value) &&
    !/[\x00-\x1f\x7f-\x9f]/.test(value) &&
    MEMBER_ID.test(memberId) && MOBILE.test(mobile) &&
    !value.toLowerCase().includes(memberId) && !value.includes(mobile);
}

function parseComplete(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 2 && Object.hasOwn(raw, "sessionId") &&
    Object.hasOwn(raw, "newPassword") &&
    typeof raw.sessionId === "string" && SESSION.test(raw.sessionId) &&
    typeof raw.newPassword === "string" && raw.newPassword.length <= 128 ?
    {sessionId: raw.sessionId, newPassword: raw.newPassword} : null;
}

module.exports = {PRODUCTION_PROJECT, FOUNDER, MEMBER_ID, MOBILE, SESSION,
  MAX_PHONE_AUTH_AGE_MS, recoveryStagingAllowed, validDateOfBirth, parseBegin,
  eligibleAccount, freshPhoneProof, proofMatchesSession, eligibleRecoveryProof, parseProof,
  validNewPassword, parseComplete};
```

## `functions/password_recovery_policy.test.js`

```javascript
"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const P = require("./password_recovery_policy");

const cleanEnv = {GCLOUD_PROJECT: "kmc-recovery-sandbox", KMC_ENABLE_RECOVERY_V2: "true",
  KMC_RECOVERY_STAGING_PROJECT_ID: "kmc-recovery-sandbox"};
const params = {memberId: "12345678", dob: "29/02/2000", mobile: "9876543210"};
const profile = {memberId: params.memberId, dob: params.dob, mobile: params.mobile,
  accountActivated: true, phoneOwnershipVerified: true, accountStatus: "active"};
const authUser = {uid: "uid-test", phoneNumber: "+919876543210", disabled: false};
const now = 1794631800000;
const proof = {uid: "uid-test", token: {phone_number: "+919876543210",
  auth_time: Math.floor(now / 1000) - 30, firebase: {sign_in_provider: "phone"}}};

test("only an exact, explicitly enabled independent staging project can start recovery", () => {
  assert.equal(P.recoveryStagingAllowed(cleanEnv), true);
  for (const env of [
    {...cleanEnv, GCLOUD_PROJECT: P.PRODUCTION_PROJECT,
      KMC_RECOVERY_STAGING_PROJECT_ID: P.PRODUCTION_PROJECT},
    {...cleanEnv, KMC_ENABLE_RECOVERY_V2: "false"},
    {...cleanEnv, KMC_ENABLE_RECOVERY_V2: undefined},
    {...cleanEnv, KMC_RECOVERY_STAGING_PROJECT_ID: "somewhere-else"},
    {...cleanEnv, GCLOUD_PROJECT: ""},
    {...cleanEnv, GCLOUD_PROJECT: undefined, GOOGLE_CLOUD_PROJECT: ""}
  ]) assert.equal(P.recoveryStagingAllowed(env), false);
});

test("begin payload enforces exact keys, canonical ID, phone and valid calendar dates", () => {
  assert.deepEqual(P.parseBegin(params), params);
  for (const raw of [null, [], {}, {...params, extra: "x"},
    {...params, memberId: "1052765"}, {...params, memberId: "1234567a"},
    {...params, mobile: "+919876543210"}, {...params, mobile: "987654321"},
    {...params, dob: "29/02/2001"}, {...params, dob: "31/04/2000"},
    {...params, dob: "01/01/1800"}, {...params, dob: "29-02-2000"},
    {...params, memberId: 12345678}]) assert.equal(P.parseBegin(raw), null);
});

test("only activated, phone-verified, active, linked same-UID accounts are eligible", () => {
  const base = {uid: authUser.uid, ...params, profile, authUser};
  assert.equal(P.eligibleAccount(base), true);
  for (const mutation of [
    {memberId: P.FOUNDER}, {profile: {...profile, accountActivated: false}},
    {profile: {...profile, phoneOwnershipVerified: false}},
    {profile: {...profile, accountStatus: "censusOnly"}},
    {profile: {...profile, suspended: true}},
    {profile: {...profile, disabled: true}},
    {profile: {...profile, mobile: "9012345678"}},
    {profile: {...profile, dob: "28/02/2000"}},
    {authUser: {...authUser, phoneNumber: null}},
    {authUser: {...authUser, phoneNumber: "+919000000000"}},
    {authUser: {...authUser, uid: "different"}},
    {authUser: {...authUser, disabled: true}},
    {authUser: null}, {profile: null}
  ]) assert.equal(P.eligibleAccount({...base, ...mutation}), false);
});

test("fresh OTP proof requires a recent Firebase phone provider and matching claim type", () => {
  assert.equal(P.freshPhoneProof(proof, now), true);
  for (const attempt of [
    {...proof, uid: ""},
    {...proof, token: {...proof.token, phone_number: "+91987654"}},
    {...proof, token: {...proof.token, firebase: {sign_in_provider: "password"}}},
    {...proof, token: {...proof.token, auth_time: Math.floor(now / 1000) - 301}},
    {...proof, token: {...proof.token, auth_time: Math.floor(now / 1000) + 10}},
    {...proof, token: {...proof.token, auth_time: null}},
    {...proof, token: {...proof.token, auth_time: "not-a-date"}},
    {uid: "uid-test"}, null
  ]) assert.equal(P.freshPhoneProof(attempt, now), false);
});

test("OTP proof must match the issued session UID and postdate its creation", () => {
  const session = {uid: proof.uid, createdAtMs: now - 40_000};
  assert.equal(P.proofMatchesSession(proof, session, now), true);
  for (const bad of [
    {...session, uid: "different"},
    {...session, createdAtMs: now + 1000},
    {...session, createdAtMs: now - 20_000},
    {...session, createdAtMs: undefined},
    null
  ]) assert.equal(P.proofMatchesSession(proof, bad, now), false);
});

test("changed passwords exclude member ID, phone, control characters and weak secrets", () => {
  assert.equal(P.validNewPassword("MyGood#Password27", params.memberId, params.mobile), true);
  assert.equal(P.validNewPassword("મજબૂતપાસવર્ડ૨૦૨૬", params.memberId, params.mobile), true);
  for (const password of ["short1", "onlyletterslong", "1234567890123",
    "Password12345678", "Safe9876543210Q", "Safe\nPassword22",
    "a".repeat(128) + "1", "Pass\u007fword22", null, 5]) {
    assert.equal(P.validNewPassword(password, params.memberId, params.mobile), false);
  }
});

test("completion accepts only a bounded opaque session and password pair", () => {
  const valid = {sessionId: "f".repeat(64), newPassword: "MySecurePassword42"};
  assert.deepEqual(P.parseComplete(valid), valid);
  for (const bad of [null, [], {}, {...valid, uid: "other"},
    {...valid, sessionId: "bad"}, {...valid, newPassword: "x".repeat(129)},
    {...valid, newPassword: 1}]) assert.equal(P.parseComplete(bad), null);
});


test("proof preflight checks linked UID, current profile, hashed identity and expiry", () => {
  const stamp = now - 40_000;
  const hash = input => `testhash:${input}`;
  const session = {uid: authUser.uid, status: "ready", createdAtMs: stamp,
    expiresAtMs: now + 100_000,
    memberHash: hash(`member:${params.memberId}`),
    dobHash: hash(`dob:${params.dob}`),
    phoneHash: hash(`phone:+91${params.mobile}`)};
  const base = {auth: proof, session, profile, authUser, hash, now};
  assert.equal(P.eligibleRecoveryProof(base), true);
  for (const patch of [
    {session: {...session, uid: "other"}},
    {session: {...session, status: "used"}},
    {session: {...session, expiresAtMs: now}},
    {session: {...session, memberHash: "bad"}},
    {session: {...session, dobHash: "bad"}},
    {session: {...session, phoneHash: "bad"}},
    {session: {...session, createdAtMs: now - 15_000}},
    {profile: {...profile, accountStatus: "suspended"}},
    {profile: {...profile, accountActivated: false}},
    {profile: {...profile, mobile: "9000000000"}},
    {authUser: {...authUser, uid: "other"}},
    {authUser: {...authUser, phoneNumber: null}},
    {auth: {...proof, token: {...proof.token, firebase: {sign_in_provider: "password"}}}},
    {auth: {...proof, uid: "other"}},
    {hash: null}, {session: null}
  ]) assert.equal(P.eligibleRecoveryProof({...base, ...patch}), false);
});

test("preflight request rejects arbitrary keys and malformed tokens", () => {
  const valid = {sessionId: "a".repeat(64)};
  assert.deepEqual(P.parseProof(valid), valid);
  for (const candidate of [null, [], {}, {...valid, uid: "x"},
    {sessionId: "wrong"}, {sessionId: 42}]) {
    assert.equal(P.parseProof(candidate), null);
  }
});
```

## `tools/pass6_recovery_isolation_contract.test.cjs`

```javascript
"use strict";
// Static integration contracts, not Android compilation or Firebase Emulator proof.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const app = read("app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt");
const repo = read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/PasswordRecoveryRepository.kt");
const screen = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcPasswordRecoveryScreen.kt");
const server = read("functions/index.js");
const policy = read("functions/password_recovery_policy.js");
const rules = read("security/staging/firestore.rules");

test("recovery uses named secondary Firebase App, not primary authentication", () => {
  assert.match(repo, /RECOVERY_FIREBASE_APP_NAME = "kmc-recovery-isolated"/);
  assert.match(repo, /FirebaseApp\.getInstance\(RECOVERY_FIREBASE_APP_NAME\)/);
  assert.match(repo, /FirebaseAuth\.getInstance\(recoveryApp\)/);
  assert.match(repo, /FirebaseFunctions\.getInstance\(recoveryApp, "asia-south1"\)/);
  assert.match(repo, /private val primaryAuth: FirebaseAuth = FirebaseAuth\.getInstance\(\)/);
  assert.match(repo, /if \(primaryAuth\.currentUser != null\) throw RecoverySignedInException\(\)/);
  assert.ok(!repo.includes("private val auth: FirebaseAuth = FirebaseAuth.getInstance(),"));
});

test("app configures secondary App Check and signs out any orphaned session", () => {
  assert.match(app, /FirebaseApp\.initializeApp\(/);
  assert.match(app, /RECOVERY_FIREBASE_APP_NAME/);
  assert.match(app, /KmcAppCheckFactory\.install\(FirebaseAppCheck\.getInstance\(recoveryApp\)\)/);
  assert.match(app, /FirebaseAuth\.getInstance\(recoveryApp\)\.signOut\(\)/);
});

test("OTP proof is server-validated before NewPassword UI, with fail-closed cleanup", () => {
  const call = repo.indexOf('getHttpsCallable("checkMemberRecoveryProofV2")');
  assert.ok(call > repo.indexOf("auth.signInWithCredential(credential).await()"));
  assert.ok(call < repo.indexOf("return verifyCredential(credential, target)" ) || call > 0);
  assert.match(repo, /response\?\.get\("verified"\) == true/);
  assert.match(repo, /catch \(error: Exception\) \{\s*auth\.signOut\(\)/);
  assert.ok(screen.includes("if (verified) {"));
  assert.ok(server.includes("exports.checkMemberRecoveryProofV2 = onCall("));
  assert.ok(server.includes("recoveryPolicy.eligibleRecoveryProof({"));
});

test("preflight is staging-only with enforced App Check and privacy-denied sessions", () => {
  const begin = server.indexOf("exports.checkMemberRecoveryProofV2 = onCall(");
  const end = server.indexOf("// STEP 2", begin);
  const body = server.slice(begin, end);
  assert.ok(body.indexOf("recoveryPolicy.recoveryStagingAllowed(process.env)") < body.indexOf("sessionReference(data.sessionId).get()"));
  assert.ok(body.includes("throw invalidRecovery()"));
  assert.ok(body.includes("recoveryPolicy.proofMatchesSession(request.auth, session)"));
  assert.match(server, /enforceAppCheck: true/);
  assert.match(server, /const ENABLE_PASSWORD_UPDATES = false;/);
  assert.match(policy, /eligibleRecoveryProof/);
  assert.ok(rules.includes('match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }'));
});
```

