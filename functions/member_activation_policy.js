"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;

/** Pure decision function. All user/profile/claim inputs must come from trusted backend reads. */
function activationDecision({ uid, memberId, firebasePhone, firebaseEmail, profile, claim, matchingUids }) {
  if (typeof uid !== "string" || uid.length < 8) return "UNAUTHENTICATED";
  if (typeof memberId !== "string" || !ID.test(memberId)) return "INVALID_MEMBER_ID";
  if (!profile || String(profile.memberId) !== memberId) return "PROFILE_MISMATCH";
  if (!isUsableMemberAccount(profile)) return "ACCOUNT_DISABLED";
  if (profile.disabled === true || profile.suspended === true ||
      ["disabled", "suspended"].includes(profile.accountStatus) ||
      ["disabled", "suspended"].includes(profile.status)) return "ACCOUNT_DISABLED";
  if (typeof profile.mobile !== "string" || !MOBILE.test(profile.mobile)) return "INVALID_REGISTERED_MOBILE";
  if (firebasePhone !== `+91${profile.mobile}`) return "PHONE_NOT_VERIFIED";
  if (firebaseEmail !== `${memberId}@kutchmuslim.com`) return "AUTH_IDENTITY_MISMATCH";
  if (!Array.isArray(matchingUids) || matchingUids.length !== 1 || matchingUids[0] !== uid) return "DUPLICATE_MEMBER_ID";
  if (claim && (claim.uid !== uid || (claim.memberId && claim.memberId !== memberId))) return "MEMBER_ID_CONFLICT";
  return "ALLOW";
}

module.exports = { activationDecision };
