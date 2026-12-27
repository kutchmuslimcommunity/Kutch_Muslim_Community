"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {
  normalizedIndianMobile, publishedLegacyPhone
} = require("./legacy_candidate_phone_policy");
const { careerPhotoEligibility } = require("./job_candidate_photo_policy");

const account = {
  mobile: "9876543210", accountActivated: true,
  phoneOwnershipVerified: true, lookingForJob: "Yes"
};

test("legacy Indian mobile formats normalize without truncating +91", () => {
  for (const value of [
    "9876543210", "+91 98765 43210", "919876543210",
    "(+91) 98765-43210", 9876543210
  ]) assert.equal(normalizedIndianMobile(value), "9876543210");
});

test("malformed and non-Indian numbers cannot be published", () => {
  for (const value of [
    "", "12345", "1234567890", "+1 9876543210",
    "a9876543210", "98765432101", null, {}, "9876543210 ext2"
  ]) assert.equal(normalizedIndianMobile(value), "");
});

test("verified job-seeking owner is published without a second phone consent", () => {
  assert.equal(publishedLegacyPhone(account, "career"), "9876543210");
  assert.equal(publishedLegacyPhone({ ...account, mobile: "+91 98765 43210" }, "career"), "9876543210");
});

test("No for looking for job removes publication even with old contact consent", () => {
  assert.equal(publishedLegacyPhone({ ...account, lookingForJob: "No",
    directoryPermissionConfirmed: true }, "career"), "");
});

test("unverified legacy phone does not become public from a job Yes alone", () => {
  assert.equal(publishedLegacyPhone({ ...account, accountActivated: false }, "career"), "");
  assert.equal(publishedLegacyPhone({ ...account, phoneOwnershipVerified: false }, "career"), "");
});

test("explicit opt-out takes precedence over any other contact permission", () => {
  assert.equal(publishedLegacyPhone({ ...account, directoryOptOut: true,
    directoryPermissionConfirmed: true }, "career"), "");
  assert.equal(publishedLegacyPhone({ ...account, directoryPermissionConfirmed: false,
    careerPhoneConsent: "Yes" }, "career"), "");
});

test("do not reuse job opt-in to share matrimonial or blood numbers", () => {
  assert.equal(publishedLegacyPhone(account, "matrimonial"), "");
  assert.equal(publishedLegacyPhone(account, "blood"), "");
});

test("category consent and prior permission still work as before", () => {
  const unactivated = { mobile: "9876543210", lookingForJob: "Yes" };
  assert.equal(publishedLegacyPhone({ ...unactivated, careerPhoneConsent: "Yes" }, "career"), "9876543210");
  assert.equal(publishedLegacyPhone({ ...unactivated, directoryPermissionConfirmed: true }, "career"), "9876543210");
});

test("photo eligibility gives aggregate-safe reasons without relaxing privacy", () => {
  const id = "a".repeat(24);
  const uid = "ownerUid_1234567";
  const member = {
    memberId: "12345678", uid, discoveryId: id, dob: "01/01/1990",
    name: "Example", mobile: "9876543210", gender: "Male",
    status: "approved", directoryPermissionConfirmed: true,
    lookingForJob: "Yes"
  };
  const owner = {
    accountActivated: true, phoneOwnershipVerified: true,
    accountStatus: "active", gender: "Male", mobile: "9876543210", lookingForJob: "Yes",
    memberId: "12345678", censusMemberId: "12345678"
  };
  const base = {
    candidateUid: `census_${id}`,
    ownerUid: uid,
    projection: { uid: `census_${id}`, type: "career", source: "census" },
    member, owner
  };
  assert.equal(careerPhotoEligibility(base), null);
  assert.equal(careerPhotoEligibility({ ...base, owner: { ...owner, accountActivated: false } }), "OWNER_NOT_ELIGIBLE");
  assert.equal(careerPhotoEligibility({ ...base, member: { ...member, uid: "different" } }), "CENSUS_LINK_MISMATCH");
  assert.equal(careerPhotoEligibility({ ...base, owner: { ...owner, gender: "Female" },
    member: { ...member, gender: "Female" } }), "PHOTO_SHARING_OFF");
});
