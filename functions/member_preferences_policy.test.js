"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  parseQuickPreference, permittedQuickPreference,
  quickPreferencesStagingAllowed, activePrivacyOwner
} = require("./member_preferences_policy");

const today = new Date("2026-11-12T08:00:00Z");
const member = {
  uid: "memberUid_012", memberId: "12345678", mobile: "9876543210",
  dob: "12/11/1998", gender: "Female", maritalStatus: "Single",
  bloodGroup: "B+", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true
};
const authUser = {
  uid: member.uid, email: "12345678@kutchmuslim.com",
  phoneNumber: "+919876543210", disabled: false
};

test("allowlist accepts only authorized Yes/No quick preferences", () => {
  for (const key of ["interestedInMarriage", "lookingForJob", "contactForBloodDonation", "jobPhotoConsent",
    "isDoctor", "isLawyerAdvocate", "isCommunityLeader", "isPolitician"]) {
    assert.deepEqual(parseQuickPreference({key, value: "Yes", revision: null}), {field: key, value: "Yes", revision: null});
    assert.deepEqual(parseQuickPreference({key, value: "No", revision: 123}), {field: key, value: "No", revision: 123});
  }
});

test("cannot edit identity, privilege, consent or arbitrary fields", () => {
  for (const input of [
    {key: "mobile", value: "Yes"}, {key: "isAdmin", value: "Yes"},
    {key: "memberSearchConsent", value: "Yes"}, {key: "lookingForJob", value: true},
    {key: "lookingForJob", value: "Yes", uid: "other"},
    {key: "lookingForJob", value: "yes"}, {}, null, []
  ]) assert.equal(parseQuickPreference(input && !Array.isArray(input) ? {...input,revision:null} : input), null);
});

test("rejects opted-in preferences for minor and invalid DOB", () => {
  const requested = parseQuickPreference({key: "lookingForJob", value: "Yes", revision: null});
  assert.equal(permittedQuickPreference(requested, {...member, dob: "12/11/2010"}, today), false);
  assert.equal(permittedQuickPreference(requested, {...member, dob: "invalid"}, today), false);
  assert.equal(permittedQuickPreference({...requested, value: "No"}, {...member, dob: "invalid"}, today), true);
});

test("female marriage opt-in rejected when currently married; opt-out always allowed", () => {
  const yes = parseQuickPreference({key: "interestedInMarriage", value: "Yes", revision: null});
  assert.equal(permittedQuickPreference(yes, member, today), true);
  assert.equal(permittedQuickPreference(yes, {...member, maritalStatus: "Married"}, today), false);
  assert.equal(permittedQuickPreference({...yes, value: "No"}, {...member, maritalStatus: "Married"}, today), true);
  assert.equal(permittedQuickPreference(yes, {...member, gender: "Male", maritalStatus: "Married"}, today), true);
});

test("blood donor opt-in requires adult age, valid ABO/Rh blood type and gender", () => {
  const yes = parseQuickPreference({key: "contactForBloodDonation", value: "Yes", revision: null});
  assert.equal(permittedQuickPreference(yes, member, today), true);
  assert.equal(permittedQuickPreference(yes, {...member, bloodGroup: "Don't Know"}, today), false);
  assert.equal(permittedQuickPreference(yes, {...member, gender: "Other"}, today), false);
  assert.equal(permittedQuickPreference(yes, {...member, dob: "12/11/1950"}, today), false);
});

test("female job-photo sharing requires an adult job-seeker and is opt-out safe", () => {
  const yes = parseQuickPreference({key: "jobPhotoConsent", value: "Yes", revision: null});
  const jobSeeker = {...member, lookingForJob: "Yes"};
  assert.equal(permittedQuickPreference(yes, jobSeeker, today), true);
  assert.equal(permittedQuickPreference(yes, {...jobSeeker, gender: "Male"}, today), false);
  assert.equal(permittedQuickPreference(yes, {...jobSeeker, lookingForJob: "No"}, today), false);
  assert.equal(permittedQuickPreference(yes, {...jobSeeker, dob: "12/11/2010"}, today), false);
  assert.equal(permittedQuickPreference({...yes, value: "No"}, {...jobSeeker, lookingForJob: "No"}, today), true);
});

test("active linked owner is validated against Auth, not client request", () => {
  assert.equal(activePrivacyOwner(member.uid, member, authUser), true);
  assert.equal(activePrivacyOwner(member.uid, {...member, suspended: true}, authUser), false);
  assert.equal(activePrivacyOwner(member.uid, member, {...authUser, phoneNumber: "+919876543211"}), false);
});

test("staging flag never enables quick preferences on live project", () => {
  assert.equal(quickPreferencesStagingAllowed({
    GCLOUD_PROJECT: "kutchmuslimcommunity-12f45", KMC_ENABLE_PROFILE_PREFERENCES_V2: "true",
    KMC_PROFILE_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"
  }), false);
  assert.equal(quickPreferencesStagingAllowed({
    GCLOUD_PROJECT: "demo-kmc-staging", KMC_ENABLE_PROFILE_PREFERENCES_V2: "true",
    KMC_PROFILE_STAGING_PROJECT_ID: "demo-kmc-staging"
  }), true);
  assert.equal(quickPreferencesStagingAllowed({GCLOUD_PROJECT: "demo-kmc-staging"}), false);
});

test("quick preferences require an explicit bounded revision and exact request keys", () => {
  const request = {key: "lookingForJob", value: "Yes", revision: 123};
  for (const revision of [undefined, -1, 0.5, "123", true, Number.MAX_SAFE_INTEGER + 1]) {
    assert.equal(parseQuickPreference({...request, revision}), null);
  }
  assert.equal(parseQuickPreference({key: request.key, value: request.value}), null);
  assert.equal(parseQuickPreference({...request, uid: "other-account"}), null);
  assert.equal(parseQuickPreference({...request, revision: 0}).revision, 0);
});

test("mixed project aliases never authorize the quick preference staging path", () => {
  const env = {GCLOUD_PROJECT: "demo-kmc-staging", KMC_ENABLE_PROFILE_PREFERENCES_V2: "true",
    KMC_PROFILE_STAGING_PROJECT_ID: "demo-kmc-staging"};
  for (const project of ["kutchmuslimcommunity-12f45", "other-stage"]) {
    assert.equal(quickPreferencesStagingAllowed({...env, GOOGLE_CLOUD_PROJECT: project}), false);
  }
  assert.equal(quickPreferencesStagingAllowed({...env, GOOGLE_CLOUD_PROJECT: env.GCLOUD_PROJECT}), true);
});
