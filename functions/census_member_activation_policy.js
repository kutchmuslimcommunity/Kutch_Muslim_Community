
"use strict";

const {
  isUsableMemberAccount
} = require("./member_lifecycle_policy");

const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;
const FOUNDER_MEMBER_ID = "10527658";
const EMAIL_DOMAIN = "@kutchmuslim.com";
const RECENT_SIGN_IN_SECONDS = 10 * 60;

function activationStagingAllowed(env) {
  const projectId =
    env.GCLOUD_PROJECT ||
    env.GOOGLE_CLOUD_PROJECT;

  return env.KMC_ENABLE_CENSUS_ACTIVATION_V2 === "true" &&
    typeof projectId === "string" &&
    projectId.length > 0 &&
    projectId !== "kutchmuslimcommunity-12f45" &&
    projectId === env.KMC_CENSUS_STAGING_PROJECT_ID;
}

// The existing project is used for development and release. Activation is
// separately gated from census intake; switching on registration cannot
// silently enable Auth account provisioning.
function activationAllowed(env) {
  const projectId = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  if (projectId === "kutchmuslimcommunity-12f45") {
    return env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION === "true" &&
      env.KMC_CENSUS_PRODUCTION_PROJECT_ID === projectId;
  }
  return activationStagingAllowed(env);
}

function activationIdentityDecision({
  uid,
  memberId,
  authUser,
  tokenPhone,
  signInProvider,
  authTimeSeconds,
  nowSeconds = Math.floor(Date.now() / 1000),
  allowSharedPhoneIdentity = false
}) {
  if (
    typeof uid !== "string" ||
    uid.length < 8 ||
    !authUser ||
    authUser.uid !== uid ||
    authUser.disabled
  ) return "AUTH_REQUIRED";

  if (
    !MEMBER_ID.test(memberId) ||
    memberId === FOUNDER_MEMBER_ID
  ) return "INVALID_MEMBER_ID";

  if (
    signInProvider !== "phone" ||
    typeof authTimeSeconds !== "number" ||
    authTimeSeconds > nowSeconds + 60 ||
    nowSeconds - authTimeSeconds >
      RECENT_SIGN_IN_SECONDS
  ) {
    return "RECENT_PHONE_LOGIN_REQUIRED";
  }

  if (
    !authUser.phoneNumber ||
    authUser.phoneNumber !== tokenPhone ||
    !/^\+91[6-9]\d{9}$/.test(
      authUser.phoneNumber
    )
  ) {
    return "PHONE_NOT_VERIFIED";
  }

  const expectedEmail =
    `${memberId}${EMAIL_DOMAIN}`;

  if (
    !allowSharedPhoneIdentity && authUser.email &&
    authUser.email !== expectedEmail
  ) {
    return "AUTH_ACCOUNT_CONFLICT";
  }

  return "ALLOW";
}

function censusClaimDecision({
  uid,
  memberId,
  registry,
  claim,
  legacyUids,
  userProfile
}) {
  if (
    !registry ||
    registry.status !== "approved" ||
    registry.memberId !== memberId ||
    !MOBILE.test(registry.mobile || "")
  ) {
    return "CENSUS_RECORD_UNAVAILABLE";
  }

  if (
    !isUsableMemberAccount(registry) ||
    registry.disabled === true ||
    registry.suspended === true ||
    ["disabled", "suspended"]
      .includes(registry.accountStatus)
  ) return "ACCOUNT_DISABLED";

  if (
    !claim ||
    claim.kind !== "census" ||
    claim.memberId !== memberId
  ) return "CLAIM_CONFLICT";

  if (
    Array.isArray(legacyUids) &&
    legacyUids.length === 1 &&
    legacyUids[0] === uid &&
    registry.activationStatus === "active" &&
    claim.status === "active" &&
    registry.uid === uid &&
    claim.uid === uid &&
    userProfile &&
    userProfile.uid === uid &&
    userProfile.memberId === memberId &&
    userProfile.censusMemberId === memberId &&
    userProfile.accountActivated === true &&
    userProfile.phoneOwnershipVerified === true &&
    isUsableMemberAccount(userProfile) &&
    userProfile.accountStatus === "active" &&
    userProfile.suspended !== true &&
    userProfile.disabled !== true
  ) {
    return "ACTIVE_SAME_UID";
  }

  if (
    !Array.isArray(legacyUids) ||
    legacyUids.length !== 0
  ) return "LEGACY_CONFLICT";

  if (userProfile) {
    return "PROFILE_ALREADY_EXISTS";
  }

  if (
    registry.activationStatus === "active" ||
    claim.status === "active"
  ) return "ALREADY_ACTIVE";

  if (
    registry.activationStatus === "unclaimed" &&
    registry.accountStatus === "censusOnly" &&
    claim.status === "unclaimed" &&
    (claim.uid === null ||
      claim.uid === undefined) &&
    (registry.uid === null ||
      registry.uid === undefined)
  ) return "RESERVE";

  if (
    registry.activationStatus === "provisioning" &&
    claim.status === "provisioning" &&
    claim.uid === uid &&
    registry.uid === uid
  ) return "RESUME";

  return "CLAIM_CONFLICT";
}

function canFinalize({
  uid,
  memberId,
  registry,
  claim,
  userProfile,
  legacyUids
}) {
  if (
    userProfile ||
    !Array.isArray(legacyUids) ||
    legacyUids.length !== 0
  ) return false;

  return !!registry &&
    isUsableMemberAccount(registry) &&
    !!claim &&
    registry.status === "approved" &&
    registry.memberId === memberId &&
    registry.activationStatus === "provisioning" &&
    registry.uid === uid &&
    claim.kind === "census" &&
    claim.memberId === memberId &&
    claim.uid === uid &&
    claim.status === "provisioning" &&
    registry.accountStatus === "censusOnly" &&
    !registry.disabled &&
    !registry.suspended;
}

const PROFILE_FIELDS = Object.freeze([
  "name", "surname", "dob", "mobile",
  "gender", "bloodGroup", "maritalStatus",

  // Keep the original registration selections.
  "contactForBloodDonation",
  "interestedInMarriage",
  "lookingForJob",
  "showPhotoInMatrimonial",
  "directoryPermissionConfirmed",
  "discoveryId",

  "hasDisability", "disabilityType",
  "disabilityPercentage",
  "fatherName", "fatherSurname",
  "fatherAadhaar", "fatherMobile",
  "isFatherAlive",
  "motherName", "motherAadhaar",
  "isMotherAlive",
  "husbandName", "husbandSurname",
  "husbandAadhaar",
  "wifeName", "wifeSurname", "wifeAadhaar",
  "brotherName", "brotherMobile",
  "taluka", "cityVillage", "samaj",
  "education", "islamicQualification",
  "occupation", "monthlyIncome", "isNRI",
  "catalogIds",
  "dependentsPendingMemberIds",
  "dependentNamesById",
  "dependentRelationsById",
  "dependentBilingualNamesById",
  "incomeDisclosureStatus",
  "excludeFromLowIncomeMIS",
  "bilingualFields"
]);

function buildActivatedProfile(
  registry,
  uid,
  memberId
) {
  const profile = {};

  for (const field of PROFILE_FIELDS) {
    if (
      Object.prototype.hasOwnProperty.call(
        registry,
        field
      )
    ) {
      profile[field] = registry[field];
    }
  }

  return {
    ...profile,
    uid,
    memberId,
    censusMemberId: memberId,
    accountStatus: "active",
    accountActivated: true,
    phoneOwnershipVerified: true,
    isAdmin: false,
    role: "member"
  };
}

module.exports = {
  activationStagingAllowed,
  activationAllowed,
  activationIdentityDecision,
  censusClaimDecision,
  canFinalize,
  buildActivatedProfile
};
