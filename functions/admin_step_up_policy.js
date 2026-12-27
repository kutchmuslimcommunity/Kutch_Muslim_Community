"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// A fresh Firebase Phone Auth session is REQUIRED for every admin write.
// The proof must come from a separate, phone-authenticated FirebaseAuth instance.
const CHALLENGE_ID = /^[a-f0-9]{48}$/;
const PROOF_LIFETIME_MS = 5 * 60 * 1000;
const ACTIONS = new Set(["propose", "decide"]);

function parseBegin(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 1 && ACTIONS.has(raw.action) ? {action: raw.action} : null;
}
function parseStepUp(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 2 && CHALLENGE_ID.test(raw.challengeId) &&
    typeof raw.phoneIdToken === "string" && raw.phoneIdToken.length >= 100 &&
    raw.phoneIdToken.length <= 8192 ? raw : null;
}
function verifiedPhoneProof({token, uid, authUser, profile, createdAtMs, now = Date.now()}) {
  const seconds = token?.auth_time;
  const verified = token?.phone_number;
  return typeof uid === "string" && !!authUser && isUsableMemberAccount(profile) &&
    token.uid === uid && authUser.uid === uid && !authUser.disabled &&
    profile.accountStatus === "active" && profile.accountActivated === true &&
    profile.phoneOwnershipVerified === true &&
    token.firebase?.sign_in_provider === "phone" &&
    typeof verified === "string" && /^\+91[0-9]{10}$/.test(verified) &&
    verified === authUser.phoneNumber && verified === `+91${profile.mobile}` &&
    Number.isInteger(seconds) && Number.isFinite(createdAtMs) &&
    createdAtMs <= now && now - createdAtMs <= PROOF_LIFETIME_MS &&
    seconds * 1000 <= now + 5000 && now - seconds * 1000 <= PROOF_LIFETIME_MS &&
    seconds * 1000 >= createdAtMs - 5000;
}
function challengeActive(row, uid, action, now = Date.now()) {
  return !!row && row.status === "issued" && row.uid === uid &&
    row.action === action && Number.isFinite(row.createdAtMs) &&
    Number.isFinite(row.expiresAtMs) && row.createdAtMs <= now &&
    row.expiresAtMs > now && row.expiresAtMs - row.createdAtMs <= PROOF_LIFETIME_MS;
}
module.exports = {CHALLENGE_ID, PROOF_LIFETIME_MS, parseBegin, parseStepUp,
  verifiedPhoneProof, challengeActive};
