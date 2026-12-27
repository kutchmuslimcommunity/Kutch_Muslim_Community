"use strict";

/**
 * First activation with a shared registered mobile number.
 *
 * An SMS sign-in proves control of a phone, NOT ownership of a unique UID.
 * The phone's Firebase Auth UID is only the short-lived verifier. Each census
 * Member ID gets its own server-created email/password Firebase Auth UID.
 *
 * Initial password = the ten-digit mobile saved at census registration.
 * Existing accounts and changed passwords are NEVER reset.
 */
const {randomUUID} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {
  activationAllowed, activationIdentityDecision, buildActivatedProfile
} = require("./census_member_activation_policy");

const REGION = "asia-south1";
const CENSUS = "enterpriseCensusMembersV2";
const FIELDS = "enterpriseCensusMembersV4";
const CLAIMS = "enterpriseMemberIdClaimsV2";
const USERS = "users";
const EMAIL_DOMAIN = "@kutchmuslim.com";

function rejectConflict() {
  throw new HttpsError("failed-precondition", "Member identity requires assistance.");
}

function censusUsable(memberId, registry, claim) {
  return !!registry && registry.memberId === memberId && registry.status === "approved" &&
    /^[6-9][0-9]{9}$/.test(registry.mobile || "") &&
    isUsableMemberAccount(registry) && !registry.disabled && !registry.suspended &&
    claim?.kind === "census" && claim.memberId === memberId;
}

function isAlreadyActive(memberId, registry, claim, userDocs) {
  return registry?.activationStatus === "active" && registry.accountStatus === "active" &&
    registry.accountActivated === true && claim?.status === "active" &&
    typeof claim?.uid === "string" && claim.uid === registry.uid &&
    userDocs.length === 1 && userDocs[0].id === claim.uid &&
    userDocs[0].data()?.memberId === memberId &&
    userDocs[0].data()?.accountActivated === true;
}

async function findOrCreateMemberAuth(auth, uid, memberId, mobile) {
  const email = `${memberId}${EMAIL_DOMAIN}`;
  let user;
  try {
    user = await auth.getUser(uid);
  } catch (err) {
    if (err?.code !== "auth/user-not-found") throw err;
    try {
      user = await auth.createUser({uid, email, password: mobile, emailVerified: false});
    } catch (createError) {
      // A concurrent retry may already have created *this same UID*.
      if (createError?.code !== "auth/uid-already-exists") throw createError;
      user = await auth.getUser(uid);
    }
  }
  if (!user || user.disabled || user.uid !== uid || user.email !== email ||
      // Never attach a shared phone provider to the per-member password UID.
      user.phoneNumber) rejectConflict();
  const claims = user.customClaims || {};
  if (claims.kmcMemberId && claims.kmcMemberId !== memberId) rejectConflict();
  if (claims.kmcSharedPhoneActivated !== true || claims.kmcMemberId !== memberId) {
    await auth.setCustomUserClaims(uid, {
      ...claims, kmcMemberId: memberId, kmcSharedPhoneActivated: true
    });
  }
  const verified = await auth.getUser(uid);
  if (verified.disabled || verified.email !== email ||
      verified.customClaims?.kmcMemberId !== memberId ||
      verified.customClaims?.kmcSharedPhoneActivated !== true) rejectConflict();
  return verified;
}

function createCensusMemberActivationCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall({region: REGION, enforceAppCheck: true, memory: "256MiB",
    timeoutSeconds: 60, maxInstances: 5}, async request => {
    let phase = "CONFIGURATION";
    try {
      if (!activationAllowed(process.env)) {
        throw new HttpsError("failed-precondition", "Activation is not enabled.");
      }
      const phoneUid = request.auth?.uid;
      const memberId = request.data?.memberId;
      if (!request.data || Object.keys(request.data).length !== 1 ||
          typeof memberId !== "string" || !/^[0-9]{8}$/.test(memberId) ||
          memberId === "10527658") {
        throw new HttpsError("invalid-argument", "Member identity could not be verified.");
      }
      if (!phoneUid) throw new HttpsError("unauthenticated", "Phone sign-in is required.");

      phase = "VERIFY_FRESH_PHONE_OTP";
      const phoneUser = await auth.getUser(phoneUid);
      const decision = activationIdentityDecision({uid: phoneUid, memberId,
        authUser: phoneUser, tokenPhone: request.auth?.token?.phone_number,
        signInProvider: request.auth?.token?.firebase?.sign_in_provider,
        authTimeSeconds: request.auth?.token?.auth_time,
        allowSharedPhoneIdentity: true});
      if (decision !== "ALLOW") {
        phase = `PHONE_PROOF_${decision}`;
        throw new HttpsError("permission-denied", "Phone identity could not be verified.");
      }

      const censusRef = db.collection(CENSUS).doc(memberId);
      const fieldRef = db.collection(FIELDS).doc(memberId);
      const claimRef = db.collection(CLAIMS).doc(memberId);
      const query = db.collection(USERS).where("memberId", "==", memberId).limit(2);
      // A random target UID is reserved in Firestore before any Firebase Auth
      // creation, so every retry uses the SAME UID without resetting passwords.
      const proposedUid = `kmc_${randomUUID().replace(/-/g, "")}`;

      phase = "RESERVE_DISTINCT_MEMBER_UID";
      const reservation = await db.runTransaction(async tx => {
        const c = await tx.get(censusRef);
        const cl = await tx.get(claimRef);
        const profiles = await tx.get(query);
        const fw = await tx.get(fieldRef);
        const registry = c.exists ? c.data() : null;
        const claim = cl.exists ? cl.data() : null;
        if (!censusUsable(memberId, registry, claim)) rejectConflict();
        if (phoneUser.phoneNumber !== `+91${registry.mobile}`) {
          throw new HttpsError("permission-denied", "Registered phone does not match.");
        }
        if (fw.exists && fw.data()?.memberId !== memberId) rejectConflict();
        if (isAlreadyActive(memberId, registry, claim, profiles.docs)) {
          return {alreadyActive: true};
        }
        if (profiles.docs.length) rejectConflict();
        if (registry.activationStatus === "unclaimed" &&
            registry.accountStatus === "censusOnly" &&
            claim.status === "unclaimed" &&
            claim.uid == null && registry.uid == null) {
          tx.update(claimRef, {status: "provisioning", uid: proposedUid,
            phoneVerifierUid: phoneUid, provisioningAt: FieldValue.serverTimestamp()});
          tx.update(censusRef, {uid: proposedUid, activationStatus: "provisioning",
            phoneVerifierUid: phoneUid, provisioningAt: FieldValue.serverTimestamp()});
          return {uid: proposedUid, mobile: registry.mobile, alreadyActive: false};
        }
        if (registry.activationStatus === "provisioning" &&
            claim.status === "provisioning" &&
            typeof claim.uid === "string" && claim.uid.startsWith("kmc_") &&
            registry.uid === claim.uid && claim.phoneVerifierUid === phoneUid &&
            registry.phoneVerifierUid === phoneUid) {
          return {uid: claim.uid, mobile: registry.mobile, alreadyActive: false};
        }
        rejectConflict();
      });
      if (reservation.alreadyActive) return {activated: true, alreadyActive: true};

      phase = "CREATE_INDEPENDENT_AUTH_ACCOUNT";
      await findOrCreateMemberAuth(auth, reservation.uid, memberId, reservation.mobile);

      phase = "FINALIZE_ACCOUNT_AND_CENSUS";
      return db.runTransaction(async tx => {
        const registrySnap = await tx.get(censusRef);
        const claimSnap = await tx.get(claimRef);
        const profileSnap = await tx.get(db.collection(USERS).doc(reservation.uid));
        const existing = await tx.get(query);
        const fieldWiseSnap = await tx.get(fieldRef);
        const registry = registrySnap.exists ? registrySnap.data() : null;
        const claim = claimSnap.exists ? claimSnap.data() : null;
        if (!censusUsable(memberId, registry, claim) || profileSnap.exists ||
            existing.docs.length || claim.status !== "provisioning" ||
            registry.activationStatus !== "provisioning" ||
            claim.uid !== reservation.uid || registry.uid !== reservation.uid ||
            claim.phoneVerifierUid !== phoneUid || registry.phoneVerifierUid !== phoneUid ||
            registry.mobile !== reservation.mobile ||
            (fieldWiseSnap.exists && fieldWiseSnap.data()?.memberId !== memberId)) {
          rejectConflict();
        }
        const newProfile = buildActivatedProfile(registry, reservation.uid, memberId);
        tx.create(db.collection(USERS).doc(reservation.uid), {
          ...newProfile, createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(), activatedAt: FieldValue.serverTimestamp()
        });
        tx.update(censusRef, {uid: reservation.uid, accountStatus: "active",
          activationStatus: "active", accountActivated: true,
          phoneOwnershipVerified: true, phoneVerifierUid: FieldValue.delete(),
          activatedAt: FieldValue.serverTimestamp()});
        if (fieldWiseSnap.exists) tx.update(fieldRef, {uid: reservation.uid,
          accountStatus: "active", activationStatus: "active", accountActivated: true,
          phoneOwnershipVerified: true, activatedAt: FieldValue.serverTimestamp()});
        tx.update(claimRef, {uid: reservation.uid, status: "active",
          phoneVerifierUid: FieldValue.delete(), activatedAt: FieldValue.serverTimestamp()});
        tx.create(db.collection("enterpriseCensusActivationAuditV2").doc(), {
          uid: reservation.uid, memberId, action: "sharedPhoneFirstActivation",
          createdAt: FieldValue.serverTimestamp()
        });
        return {activated: true, alreadyActive: false};
      });
    } catch (failure) {
      const code = failure instanceof HttpsError ? failure.code : "internal";
      // Never log phone, Member ID, UID, password, tokens or request payload.
      console.warn("KMC_CENSUS_ACTIVATION_FAILED", JSON.stringify({phase, code}));
      throw failure;
    }
  });
}

module.exports = {createCensusMemberActivationCallable};
