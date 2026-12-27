"use strict";

const { ageAt } = require("./community_statistics_policy");
const { activePrivacyOwner } = require("./member_privacy_policy");

const ALLOWED = Object.freeze({
  interestedInMarriage: "interestedInMarriage",
  lookingForJob: "lookingForJob",
  contactForBloodDonation: "contactForBloodDonation",
  jobPhotoConsent: "jobPhotoConsent",
  isDoctor: "isDoctor",
  isLawyerAdvocate: "isLawyerAdvocate",
  isCommunityLeader: "isCommunityLeader",
  isPolitician: "isPolitician"
});

function parseQuickPreference(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      !["key|revision|value", "bloodPhotoDisclosureVersion|key|revision|value"].includes(Object.keys(raw).sort().join("|")) ||
      typeof raw.key !== "string" || !Object.hasOwn(ALLOWED, raw.key) ||
      !["Yes", "No"].includes(raw.value) ||
      (raw.revision !== null && (!Number.isSafeInteger(raw.revision) || raw.revision < 0))) return null;
  if (Object.hasOwn(raw,"bloodPhotoDisclosureVersion") && (raw.key!=="contactForBloodDonation" || raw.value!=="Yes" || raw.bloodPhotoDisclosureVersion!==1)) return null;
  return { field: ALLOWED[raw.key], value: raw.value, revision: raw.revision, ...(raw.bloodPhotoDisclosureVersion===1?{bloodPhotoDisclosureVersion:1}:{}) };
}

// Match the native Profile's eligibility rules, using the server's canonical
// date of birth and demographic fields. A member may always opt OUT.
function permittedQuickPreference(request, profile, now = new Date()) {
  if (!request || !profile || typeof profile !== "object") return false;
  if (!Object.hasOwn(ALLOWED, request.field)) return false;
  if (request.value === "No") return true;
  if (request.value !== "Yes") return false;
  const age = ageAt(profile.dob, now);
  const gender = profile.gender;
  if (age === null || age < 18) return false;
  if (["lookingForJob", "isDoctor", "isLawyerAdvocate", "isCommunityLeader", "isPolitician"].includes(request.field)) return true;
  // Only the verified female owner may explicitly allow her own job photo.
  if (request.field === "jobPhotoConsent") {
    return gender === "Female" && profile.lookingForJob === "Yes";
  }
  if (request.field === "interestedInMarriage") {
    return ["Male", "Female"].includes(gender) &&
      (gender === "Male" || profile.maritalStatus !== "Married");
  }
  if (request.field === "contactForBloodDonation") {
    return age <= 65 && ["Male", "Female"].includes(gender) &&
      /^(?:A|B|AB|O)[+-]$/.test(profile.bloodGroup || "");
  }
  return false;
}

function quickPreferencesStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    (!env.GCLOUD_PROJECT || !env.GOOGLE_CLOUD_PROJECT || env.GCLOUD_PROJECT === env.GOOGLE_CLOUD_PROJECT) &&
    env.KMC_ENABLE_PROFILE_PREFERENCES_V2 === "true" &&
    env.KMC_PROFILE_STAGING_PROJECT_ID === project;
}

// Explicit opt-in for the existing project; staging flags never authorize production.
const PROJECT = "kutchmuslimcommunity-12f45";
const CENSUS_PREFERENCES = new Set(["interestedInMarriage", "lookingForJob", "contactForBloodDonation"]);
function quickPreferencesProductionAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return project === PROJECT &&
    (!env.GCLOUD_PROJECT || env.GCLOUD_PROJECT === PROJECT) &&
    (!env.GOOGLE_CLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT === PROJECT) &&
    env.KMC_ENABLE_PROFILE_PREFERENCES_PRODUCTION === "true" &&
    env.KMC_PROFILE_PREFERENCES_PRODUCTION_PROJECT_ID === PROJECT;
}
function censusPreferenceSyncAllowed(env) {
  return env.KMC_ENABLE_CENSUS_DISCOVERY_V3 === "true" &&
    env.KMC_CENSUS_STAGING_PROJECT_ID === PROJECT;
}

module.exports = {
  ALLOWED, parseQuickPreference, permittedQuickPreference,
  quickPreferencesStagingAllowed, quickPreferencesProductionAllowed,
  censusPreferenceSyncAllowed, CENSUS_PREFERENCES, activePrivacyOwner
};
