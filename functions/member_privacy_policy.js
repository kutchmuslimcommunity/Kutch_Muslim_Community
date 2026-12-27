"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Only an activated member can change their own discovery/privacy choices.
// Consent never implies administrative status or broad access to member records.
const ALLOWED = Object.freeze({
  memberSearch: "memberSearchConsent",
  familyTree: "familyTreeSharingConsent",
  leadershipListing: "leadershipPublicListingConsent",
  leadershipPhone: "leadershipPublicPhoneConsent",
  bloodDonorListing: "bloodDonorListingConsent",
  professionalListing: "professionalListingConsent",
  bloodDonorPhone: "bloodDonorPhoneConsent",
  professionalPhone: "professionalPhoneConsent"
});

function privacyRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length !== 2 || typeof raw.enabled !== "boolean" ||
      !Object.prototype.hasOwnProperty.call(ALLOWED, raw.kind)) return null;
  return { field: ALLOWED[raw.kind], value: raw.enabled ? "Yes" : "No", kind: raw.kind };
}

function privacyStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_MEMBER_PRIVACY_V2 === "true" &&
    env.KMC_PRIVACY_STAGING_PROJECT_ID === project;
}

function activePrivacyOwner(uid, profile, authUser) {
  return typeof uid === "string" && uid.length >= 8 &&
    !!authUser && authUser.uid === uid && !authUser.disabled &&
    isUsableMemberAccount(profile) && profile.accountStatus === "active" &&
    profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
    profile.disabled !== true && profile.suspended !== true &&
    profile.deleted !== true && profile.isDeleted !== true &&
    typeof profile.memberId === "string" && /^[0-9]{8}$/.test(profile.memberId) &&
    authUser.email === `${profile.memberId}@kutchmuslim.com` &&
    (authUser.phoneNumber === `+91${profile.mobile}` ||
      (profile.uid === uid &&
        authUser.customClaims?.kmcMemberId === profile.memberId &&
        authUser.customClaims?.kmcSharedPhoneActivated === true));
}

function effectivePublicLeadership(record, memberProfile) {
  if (!record || !memberProfile || record.memberUid !== memberProfile.uid ||
      record.memberId !== memberProfile.memberId ||
      !isUsableMemberAccount(memberProfile) ||
      memberProfile.accountStatus !== "active" ||
      memberProfile.accountActivated !== true ||
      memberProfile.phoneOwnershipVerified !== true ||
      memberProfile.disabled === true || memberProfile.suspended === true ||
      memberProfile.leadershipPublicListingConsent !== "Yes") return null;
  const published = {...record};
  // Phone visibility has its own independent, revocable consent.
  if (memberProfile.leadershipPublicPhoneConsent !== "Yes") {
    published.publicPhoneConsent = false;
    delete published.phone;
  }
  return published;
}

module.exports = { ALLOWED, privacyRequest, privacyStagingAllowed,
  activePrivacyOwner, effectivePublicLeadership };
