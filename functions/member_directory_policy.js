"use strict";

const { ageAt } = require("./community_statistics_policy");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const DOC_ID = /^[A-Za-z0-9_-]{1,128}$/;

function text(value, maximum = 100) {
  return typeof value === "string" ? value.trim().slice(0, maximum) : "";
}

function activeRequester(uid, profile, firebaseUser) {
  return UID.test(uid) && isUsableMemberAccount(profile) && firebaseUser &&
    firebaseUser.uid === uid && !firebaseUser.disabled &&
    profile.accountStatus === "active" &&
    profile.accountActivated === true &&
    profile.phoneOwnershipVerified === true &&
    profile.disabled !== true && profile.suspended !== true &&
    profile.deleted !== true && profile.isDeleted !== true &&
    MEMBER_ID.test(profile.memberId) && MOBILE.test(profile.mobile) &&
    firebaseUser.phoneNumber === `+91${profile.mobile}`;
}

// Explicit post-activation opt-in. Legacy/default records are NOT discoverable.
// A census registrant cannot opt in another person at basic registration.
function optedInMember(memberId, census, profile, claim, today = new Date()) {
  if (!MEMBER_ID.test(memberId) || memberId === "10527658" ||
      !isUsableMemberAccount(census) || !isUsableMemberAccount(profile) ||
      census?.status !== "approved" || census?.activationStatus !== "active" ||
      census?.memberId !== memberId || census?.accountStatus !== "active" ||
      !UID.test(census?.uid || "") ||
      claim?.uid !== census.uid || claim?.status !== "active" ||
      profile?.memberId !== memberId || profile?.censusMemberId !== memberId ||
      profile.accountStatus !== "active" || profile.accountActivated !== true ||
      profile.phoneOwnershipVerified !== true ||
      profile.memberSearchConsent !== "Yes" ||
      profile.disabled === true || profile.suspended === true ||
      profile.isDeleted === true || profile.deleted === true) return null;
  const age = ageAt(profile.dob, today);
  if (age === null || age < 18 || !text(profile.name, 80)) return null;
  const genderRaw = text(profile.gender, 20).toLowerCase();
  const gender = genderRaw === "male" ? "Male" : genderRaw === "female" ? "Female" : null;
  return {
    memberId,
    fullName: [text(profile.name, 80), text(profile.surname, 80)].filter(Boolean).join(" "),
    gender,
    age
  };
}

function cleanDirectoryFilter(value) {
  if (value === undefined || value === null || value === "") return "";
  if (typeof value !== "string" || value.length > 80 ||
      /[\u0000-\u001f]/.test(value)) throw Error("Invalid directory filter");
  return value.normalize("NFKC").trim();
}

// Enterprise public leadership projection is server-curated and opt-in.
// Do not trust/republish legacy samaj_members or users directly.
function publicLeadership(record, id) {
  if (!DOC_ID.test(id) || record?.status !== "active" ||
      record?.approved !== true || record?.publicListingConsent !== true ||
      !UID.test(record?.verifiedByUid || "") ||
      !text(record.name, 100) || !text(record.role, 100) ||
      !text(record.samaj, 100) || !text(record.taluka, 100)) return null;
  const result = {
    id,
    name: text(record.name),
    role: text(record.role),
    samaj: text(record.samaj),
    taluka: text(record.taluka),
    cityVillage: text(record.cityVillage),
    // This ID is already displayed in the established leadership directory.
    memberId: MEMBER_ID.test(record.memberId || "") ? record.memberId : ""
  };
  if (record.publicPhoneConsent === true && MOBILE.test(record.phone || "")) {
    result.phone = record.phone;
  }
  return result;
}

/** Pure per-UID sliding-window counter policy; all writes happen transactionally. */
function lookupBudgetDecision(previous, now, windowMs = 15 * 60 * 1000) {
  const lastStart = Number(previous?.windowStartMs);
  const lastCount = Number(previous?.count);
  const sameWindow = Number.isFinite(lastStart) && lastStart > 0 &&
    now >= lastStart && now - lastStart < windowMs;
  const count = sameWindow && Number.isSafeInteger(lastCount) && lastCount >= 0 ? lastCount : 0;
  if (count >= 15) return null;
  return { count: count + 1, windowStartMs: sameWindow ? lastStart : now };
}

function directoryStagingAllowed(env) {
  const projectId = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return env.KMC_ENABLE_PRIVATE_DIRECTORY_V2 === "true" &&
    !!projectId && projectId !== "kutchmuslimcommunity-12f45" &&
    projectId === env.KMC_DIRECTORY_STAGING_PROJECT_ID;
}

module.exports = {
  MEMBER_ID, DOC_ID, activeRequester, optedInMember, publicLeadership,
  cleanDirectoryFilter, directoryStagingAllowed, lookupBudgetDecision
};
