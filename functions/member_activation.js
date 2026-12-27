"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { activationDecision } = require("./member_activation_policy");

/**
 * First-login activation for EXISTING email/password Firebase users.
 * Android must use linkWithCredential(phoneCredential), NOT signInWithCredential:
 * the latter can create a second UID and orphan the original member profile.
 *
 * NOTE: must be coordinated with deployed Firestore/Storage rules that block
 * pre-activation private access. Keep KMC_ENABLE_MEMBER_ACTIVATION_V2 unset
 * until migration, rules and real-device testing are complete.
 */
function createMemberActivationCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall({
    region: "asia-south1",
    memory: "256MiB",
    timeoutSeconds: 30,
    maxInstances: 10,
    enforceAppCheck: true
  }, async (request) => {
    if (process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 !== "true") {
      throw new HttpsError("failed-precondition", "Account activation is not enabled.");
    }
    const uid = request.auth?.uid;
    const memberId = request.data?.memberId;
    if (typeof uid !== "string" || uid.length < 8) {
      throw new HttpsError("unauthenticated", "Sign in before account activation.");
    }
    if (typeof memberId !== "string" || !/^[0-9]{8}$/.test(memberId)) {
      throw new HttpsError("invalid-argument", "Invalid Member ID.");
    }

    // Never trust a phone number or an OTP-completed flag from request.data.
    const user = await auth.getUser(uid);
    if (user.disabled) throw new HttpsError("permission-denied", "Account unavailable.");

    const profileRef = db.collection("users").doc(uid);
    const claimRef = db.collection("enterpriseMemberIdClaimsV2").doc(memberId);
    return db.runTransaction(async (tx) => {
      // All transaction reads precede writes, including the legacy uniqueness scan.
      const profileSnapshot = await tx.get(profileRef);
      const claimSnapshot = await tx.get(claimRef);
      const existing = await tx.get(db.collection("users")
        .where("memberId", "==", memberId).limit(2));
      const matchingUids = existing.docs.map(d => d.id);
      const profile = profileSnapshot.exists ? profileSnapshot.data() : null;
      const decision = activationDecision({
        uid, memberId,
        firebasePhone: user.phoneNumber,
        firebaseEmail: user.email,
        profile,
        claim: claimSnapshot.exists ? claimSnapshot.data() : null,
        matchingUids
      });
      if (decision !== "ALLOW") {
        // No user enumeration or private phone numbers in client-visible errors.
        throw new HttpsError("failed-precondition", "Identity verification requires assistance.");
      }

      if (!claimSnapshot.exists) {
        tx.create(claimRef, {
          uid, memberId, status: "active",
          createdAt: FieldValue.serverTimestamp(),
          activatedAt: FieldValue.serverTimestamp()
        });
      } else if (claimSnapshot.get("status") !== "active") {
        tx.update(claimRef, {
          status: "active", activatedAt: FieldValue.serverTimestamp()
        });
      }
      const wasActive = profile.accountActivated === true && profile.phoneOwnershipVerified === true;
      if (!wasActive) {
        tx.update(profileRef, {
          accountActivated: true,
          phoneOwnershipVerified: true,
          accountStatus: "active",
          activatedAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp()
        });
      }
      return { activated: true, alreadyActive: wasActive };
    });
  });
}

module.exports = { createMemberActivationCallable };
