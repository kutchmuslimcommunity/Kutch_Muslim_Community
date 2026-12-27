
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

exports.manageCareerCatalogV1 = require("./career_shared_catalog").createCareerCatalogCallable();

// Step 31: bilingual text suggestions, strictly staging-only and App-Check protected.
exports.suggestCommunityBilingualTextV2 = require("./bilingual_translation").createBilingualSuggestionCallable();


exports.getBloodDirectoryPhotosV1 = require("./blood_directory_photos").createBloodDirectoryPhotos();

exports.listCommunityCensusDiscoveriesV3 =
  require("./census_directory")
    .createListCensusDiscoveriesCallable();

// Short-lived, verified-owner job-candidate photo links (no census uploads).
exports.getJobCandidatePhotosV2 =
  require("./job_candidate_photos")
    .createGetJobCandidatePhotosCallable();

exports.onCommunityCensusDiscoveryWritten =
  require("./census_directory")
    .onCensusDiscoverySourceWritten;


exports.onCommunityLegacyDirectoryWritten =
  require("./legacy_directory_bridge")
    .onCommunityLegacyDirectoryWritten;


// Step 36: reviewed, bilingual Masjid/Madresa directory and staging-only change requests.
exports.getCommunityInstitutionTotalsV1 = require("./institutions").createInstitutionTotalsCallable();
exports.listCommunityInstitutionsV2 = require("./institutions").createListInstitutionsCallable();
exports.listNearbyMasjidsV3 = require("./institutions").createListNearbyMasjidsCallable();
exports.submitInstitutionChangeV2 = require("./institutions").createSubmitInstitutionChangeCallable();
exports.reviewInstitutionChangeV2 = require("./institutions").createReviewInstitutionChangeCallable();
exports.listPendingInstitutionChangesV2 = require("./institutions").createListPendingInstitutionChangesCallable();
exports.listMyInstitutionChangesV2 = require("./institutions").createListMyInstitutionChangesCallable();
exports.getMyInstitutionContactConsentV2 = require("./institutions").createGetMyInstitutionContactConsentCallable();
exports.setMyInstitutionContactConsentV2 = require("./institutions").createSetMyInstitutionContactConsentCallable();

// Feature completion Pass 2: read-only, scoped Admin Desk (isolated staging only).
exports.listMyScopedAdminsV2 = require("./admin_desk").createAdminDeskListCallable();

// Feature completion Pass 3: two-person, transaction-backed role management.
exports.beginAdminOtpStepUpV2 = require("./admin_step_up").createAdminStepUp().begin;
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
exports.acknowledgeSafetySosV3 = safety.acknowledgeSos;
exports.confirmSafetyPushReceivedV4 = safety.pushReceived;
exports.setSafetyPushOptInV2 = safety.pushOptIn;
// Private, explicit location sharing sessions and owner-only timeline (staging).
const safetyLocation = require("./safety_location").createSafetyLocationCallables();
exports.startSafetyLocationShareV3 = safetyLocation.start;
exports.stopSafetyLocationShareV3 = safetyLocation.stop;
exports.publishSafetyLocationV3 = safetyLocation.publish;
exports.syncSafetyLocationBatchV4 = safetyLocation.syncBatch;
exports.configureSafetyExpectedRouteV4 = safetyLocation.configureRoute;
exports.listMySafetyLocationV3 = safetyLocation.mine;
exports.listSafetyLocationHistoryV3 = safetyLocation.historyPage;
exports.viewSafetyLocationV3 = safetyLocation.view;
exports.viewSafetyJourneyV4 = safetyLocation.journey;
exports.manageSafetyPlaceV3 = safetyLocation.place;
exports.clearSafetyLocationHistoryV3 = safetyLocation.clearHistory;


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
// Census registration family lookup, separate from the activated private directory.
exports.lookupRegistrationFamilyMemberV1 = require("./registration_family_lookup").createRegistrationFamilyLookupCallable();
exports.lookupRegistrationReversePrefillV1 = require("./registration_reverse_prefill").createRegistrationReversePrefillCallable();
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
exports.submitCensusIntakeV3 = require("./census_registration").createCensusSubmissionCallable({requireCompleteFields: true});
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

// V35: owner-authorized, short-lived matrimonial media; never open Storage rules.
exports.getMatrimonialDirectoryPhotosV2 = require('./matrimonial_direct_photos').createMatrimonialDirectPhotos();

// FLASH 3.0 Member page: isolated, production-scoped, consent-aware read endpoint.
exports.listMemberLeadershipV3 = require('./member_leadership_v3').createMemberLeadershipCallable();
