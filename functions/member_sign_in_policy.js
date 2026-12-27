"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

/** Never reveal the member's registered mobile or profile in sign-in status. */
function signInState({ uid, email, memberId, firebasePhone, memberClaims, disabled, profile }) {
  if (typeof uid !== "string" || uid.length < 8 || typeof memberId !== "string" ||
      !/^[0-9]{8}$/.test(memberId) || email !== `${memberId}@kutchmuslim.com` || disabled) return "deny";
  if (!isUsableMemberAccount(profile) || String(profile.memberId || "") !== memberId ||
      profile.disabled === true || profile.suspended === true ||
      ["disabled", "suspended"].includes(profile.accountStatus) ||
      ["disabled", "suspended"].includes(profile.status) ||
      typeof profile.mobile !== "string" || !/^[6-9][0-9]{9}$/.test(profile.mobile)) return "deny";
  // Legacy accounts have a phone provider attached to the member UID.
  // Shared-mobile accounts have a DIFFERENT UID: Admin-created email/password
  // credentials plus server-owned custom claims establish that identity.
  const legacyPhoneVerified = firebasePhone === `+91${profile.mobile}`;
  const separateMemberVerified = profile.uid === uid &&
    memberClaims?.kmcMemberId === memberId &&
    memberClaims?.kmcSharedPhoneActivated === true;
  return profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
    profile.accountStatus === "active" &&
    (legacyPhoneVerified || separateMemberVerified) ? "active" : "pending";
}

module.exports = { signInState };
