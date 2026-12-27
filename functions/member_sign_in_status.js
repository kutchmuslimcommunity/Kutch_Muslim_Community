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
      uid, email: user.email, memberId, firebasePhone: user.phoneNumber, memberClaims: user.customClaims, disabled: user.disabled,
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
