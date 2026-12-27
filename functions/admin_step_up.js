"use strict";

const {randomBytes} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {adminStagingAllowed, authorizedAdmin} = require("./admin_desk_policy");
const P = require("./admin_step_up_policy");

const CHALLENGES = "enterpriseAdminOtpChallengesV2";
const LIMITS = "enterpriseAdminOtpLimitsV2";
const OPTIONS = {region: "asia-south1", enforceAppCheck: true,
  memory: "256MiB", timeoutSeconds: 30, maxInstances: 3};
function fail(code, message) {throw new HttpsError(code, message);}

// Use the Admin SDK, not a client-supplied "otpComplete" boolean.
// A separate FirebaseAuth phone sign-in must yield a token for the SAME UID
// as the password-authenticated admin. If the phone is not linked, fail closed.
function createAdminStepUp({db = getFirestore(), auth = getAuth(), env = process.env,
  now = () => Date.now(), newId = () => randomBytes(24).toString("hex")} = {}) {
  async function actor(uid) {
    if (!uid) fail("unauthenticated", "Sign in required.");
    const [user, profile, authority] = await Promise.all([
      auth.getUser(uid).catch(() => null), db.collection("users").doc(uid).get(),
      db.collection("enterpriseAdminAuthorityV2").doc(uid).get()
    ]);
    if (!authorizedAdmin(uid, user, profile.data(), authority.data()) ||
        authority.data()?.role === "subadmin" ||
        !/^\+91[0-9]{10}$/.test(user?.phoneNumber || "") ||
        user.phoneNumber !== `+91${profile.data()?.mobile}`)
      fail("permission-denied", "Verified, linked administrator phone required.");
    return {user, profile: profile.data()};
  }
  async function begin(request) {
    if (!adminStagingAllowed(env)) fail("failed-precondition", "Admin OTP disabled outside staging.");
    const data = P.parseBegin(request.data);
    if (!data) fail("invalid-argument", "Invalid OTP action.");
    const uid = request.auth?.uid;
    await actor(uid);
    const created = now();
    const challengeId = newId();
    const ref = db.collection(CHALLENGES).doc(challengeId);
    const limitRef = db.collection(LIMITS).doc(uid);
    await db.runTransaction(async tx => {
      const [challenge, limit] = await Promise.all([tx.get(ref), tx.get(limitRef)]);
      if (challenge.exists) fail("already-exists", "Challenge collision.");
      const row = limit.data() || {};
      const startMs = Number.isFinite(row.startMs) && created - row.startMs < 86400000 ? row.startMs : created;
      const count = startMs === row.startMs ? Number(row.count || 0) + 1 : 1;
      if (count > 20) fail("resource-exhausted", "Daily OTP attempts exhausted.");
      tx.set(limitRef, {ownerUid: uid, startMs, count,
        expireAt: Timestamp.fromMillis(startMs + 86400000)});
      tx.create(ref, {uid, action: data.action, status: "issued",
        createdAtMs: created, expiresAtMs: created + P.PROOF_LIFETIME_MS,
        expireAt: Timestamp.fromMillis(created + 86400000)});
    });
    return {challengeId, expiresInSeconds: 300};
  }
  async function prepareProof(uid, action, raw, account) {
    if (!adminStagingAllowed(env)) fail("failed-precondition", "Admin OTP disabled outside staging.");
    const parsed = P.parseStepUp(raw);
    if (!parsed) fail("unauthenticated", "Fresh phone OTP is required.");
    let token;
    try {token = await auth.verifyIdToken(parsed.phoneIdToken, true);}
    catch (_) {fail("unauthenticated", "Phone verification expired or invalid.");}
    const ref = db.collection(CHALLENGES).doc(parsed.challengeId);
    // The proof may be read outside the transaction for early rejection, but
    // the actual challenge is consumed INSIDE the role mutation transaction.
    const snapshot = await ref.get();
    if (!P.challengeActive(snapshot.data(), uid, action, now()) ||
        !P.verifiedPhoneProof({token, uid, authUser: account.user,
          profile: account.profile, createdAtMs: snapshot.data().createdAtMs, now: now()}))
      fail("permission-denied", "Phone OTP proof does not match this administrator and action.");
    return {async consume(tx, currentProfile = account.profile) {
      const check = (await tx.get(ref)).data();
      if (!P.challengeActive(check, uid, action, now()) ||
          !P.verifiedPhoneProof({token, uid, authUser: account.user,
            profile: currentProfile, createdAtMs: check.createdAtMs, now: now()}))
        fail("permission-denied", "OTP challenge expired or was already used.");
      tx.update(ref, {status: "consumed", consumedAtMs: now()});
    }};
  }
  return {begin: onCall(OPTIONS, begin), prepareProof};
}
module.exports = {createAdminStepUp, CHALLENGES, LIMITS};
