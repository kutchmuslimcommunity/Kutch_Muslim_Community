"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  activationStagingAllowed, activationIdentityDecision, censusClaimDecision,
  canFinalize, buildActivatedProfile
} = require("./census_member_activation_policy");

const uid = "otp-phone-uid-12345";
const memberId = "12345678";
const mobile = "9876543210";
const validAuthUser = {uid, phoneNumber: `+91${mobile}`, email: null, disabled: false};
const identity = {uid, memberId, authUser: validAuthUser,
  tokenPhone: `+91${mobile}`, signInProvider: "phone", authTimeSeconds: 10000,
  nowSeconds: 10030};
const census = {memberId, mobile, status: "approved", accountStatus: "censusOnly",
  activationStatus: "unclaimed", uid: null, name: "Example", interestedInMarriage: "Yes"};
const claim = {memberId, kind: "census", status: "unclaimed", uid: null};
const state = {uid, memberId, registry: census, claim, legacyUids: [], userProfile: null};

// Prevent deployment to a live or unspecified project.
test("staging gate needs an exact project and activation flag", () => {
  const good = {GCLOUD_PROJECT: "kmc-isolated-staging", KMC_CENSUS_STAGING_PROJECT_ID: "kmc-isolated-staging",
    KMC_ENABLE_CENSUS_ACTIVATION_V2: "true"};
  assert.equal(activationStagingAllowed(good), true);
  assert.equal(activationStagingAllowed({...good, GCLOUD_PROJECT: "live-production"}), false);
  assert.equal(activationStagingAllowed({...good, KMC_ENABLE_CENSUS_ACTIVATION_V2: "false"}), false);
  assert.equal(activationStagingAllowed({...good, KMC_CENSUS_STAGING_PROJECT_ID: ""}), false);
  assert.equal(activationStagingAllowed({...good, GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_CENSUS_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"}), false);
});
test("requires a fresh Firebase phone-provider sign-in", () => {
  assert.equal(activationIdentityDecision(identity), "ALLOW");
  assert.equal(activationIdentityDecision({...identity, signInProvider: "password"}), "RECENT_PHONE_LOGIN_REQUIRED");
  assert.equal(activationIdentityDecision({...identity, authTimeSeconds: 9000}), "RECENT_PHONE_LOGIN_REQUIRED");
  assert.equal(activationIdentityDecision({...identity, authTimeSeconds: 10200}), "RECENT_PHONE_LOGIN_REQUIRED");
});
test("refuses forged phone token, mismatched Auth phone, or disabled Firebase account", () => {
  assert.equal(activationIdentityDecision({...identity, tokenPhone: "+919888888888"}), "PHONE_NOT_VERIFIED");
  assert.equal(activationIdentityDecision({...identity, authUser: {...validAuthUser, phoneNumber: null}}), "PHONE_NOT_VERIFIED");
  assert.equal(activationIdentityDecision({...identity, authUser: {...validAuthUser, disabled: true}}), "AUTH_REQUIRED");
  assert.equal(activationIdentityDecision({...identity, authUser: {...validAuthUser, uid: "different"}}), "AUTH_REQUIRED");
});
test("blocks unrelated email accounts and protected Founder ID", () => {
  assert.equal(activationIdentityDecision({...identity, authUser: {...validAuthUser, email: "other@kutchmuslim.com"}}), "AUTH_ACCOUNT_CONFLICT");
  assert.equal(activationIdentityDecision({...identity, memberId: "10527658"}), "INVALID_MEMBER_ID");
});
test("reserves only a matching, approved, unclaimed census record", () => {
  assert.equal(censusClaimDecision(state), "RESERVE");
  assert.equal(censusClaimDecision({...state, registry: {...census, status: "pendingReview"}}), "CENSUS_RECORD_UNAVAILABLE");
  assert.equal(censusClaimDecision({...state, registry: {...census, mobile: "123"}}), "CENSUS_RECORD_UNAVAILABLE");
  assert.equal(censusClaimDecision({...state, claim: null}), "CLAIM_CONFLICT");
  assert.equal(censusClaimDecision({...state, legacyUids: ["existing-user"]}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...state, userProfile: {memberId}}), "PROFILE_ALREADY_EXISTS");
  assert.equal(censusClaimDecision({...state, registry: {...census, suspended: true}}), "ACCOUNT_DISABLED");
});
test("retry only works for same UID and does not transfer the claim", () => {
  const r = {...census, uid, activationStatus: "provisioning"};
  const c = {...claim, uid, status: "provisioning"};
  assert.equal(censusClaimDecision({...state, registry:r, claim:c}), "RESUME");
  assert.equal(censusClaimDecision({...state, uid: "different-uid" ,registry:r, claim:c}), "CLAIM_CONFLICT");
  assert.equal(censusClaimDecision({...state, registry:r, claim:{...c,uid:"other"}}), "CLAIM_CONFLICT");
  assert.equal(censusClaimDecision({...state, registry:{...r, activationStatus:"active"}, claim:{...c,status:"active"}}), "ALREADY_ACTIVE");
});
test("finalization needs matching claim and registry before creating user profile", () => {
  const r = {...census, uid, activationStatus:"provisioning"};
  const c = {...claim, uid, status:"provisioning"};
  const full = {...state, registry:r, claim:c};
  assert.equal(canFinalize(full), true);
  assert.equal(canFinalize({...full, claim: {...c, uid:"wrong"}}), false);
  assert.equal(canFinalize({...full, userProfile:{memberId}}), false);
  assert.equal(canFinalize({...full, legacyUids:["other"]}), false);
  assert.equal(canFinalize({...full, registry:{...r, disabled:true}}), false);
});
test("profile is derived from allowlisted server data preserving opted-in discovery", () => {
  const profile = buildActivatedProfile({...census, isAdmin: true, role: "founder",
    accountActivated: false, apiSecret: "SECRET", contactForBloodDonation:"Yes", lookingForJob:"Yes"}, uid, memberId);
  assert.equal(profile.memberId, memberId);
  assert.equal(profile.censusMemberId, memberId);
  assert.equal(profile.mobile, mobile);
  assert.equal(profile.accountActivated, true);
  assert.equal(profile.contactForBloodDonation, "Yes");
  assert.equal(profile.interestedInMarriage, "Yes");
  assert.equal(profile.lookingForJob, "Yes");
  assert.equal(profile.isAdmin, false);
  assert.equal(profile.role, "member");
  assert.equal(profile.apiSecret, undefined);
});

test("already-active same UID is idempotent, another UID is rejected", () => {
  const r = {...census, uid, activationStatus: "active", accountStatus: "active"};
  const c = {...claim, uid, status: "active"};
  const userProfile = {uid, memberId, censusMemberId:memberId, accountActivated:true,
    phoneOwnershipVerified:true, accountStatus:"active"};
  // Firestore's memberId query returns users/{uid} *after* activation.
  const completed = {...state, registry:r, claim:c, userProfile, legacyUids:[uid]};
  assert.equal(censusClaimDecision(completed), "ACTIVE_SAME_UID");
  assert.equal(censusClaimDecision({...completed, uid:"intruder-uid"}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, userProfile:{...userProfile,accountActivated:false}}), "LEGACY_CONFLICT");
});

test("fully activated account can retry first-login OTP without resetting password", () => {
  const completed = {...state, legacyUids:[uid],
    registry:{...census, uid, activationStatus:"active", accountStatus:"active"},
    claim:{...claim, uid, status:"active"},
    userProfile:{uid, memberId, censusMemberId:memberId, accountActivated:true,
      phoneOwnershipVerified:true, accountStatus:"active"}};
  assert.equal(censusClaimDecision(completed), "ACTIVE_SAME_UID");
  assert.equal(censusClaimDecision({...completed, legacyUids:[]}), "PROFILE_ALREADY_EXISTS");
  assert.equal(censusClaimDecision({...completed, legacyUids:[uid, "duplicate-user"]}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, legacyUids:["different-user"]}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, claim:{...completed.claim,uid:"other"}}), "LEGACY_CONFLICT");
});

test("revocation and account suspension still block OTP retries", () => {
  const completed = {...state, legacyUids:[uid],
    registry:{...census, uid, activationStatus:"active", accountStatus:"active"},
    claim:{...claim, uid, status:"active"},
    userProfile:{uid, memberId, censusMemberId:memberId, accountActivated:true,
      phoneOwnershipVerified:true, accountStatus:"active"}};
  assert.equal(censusClaimDecision({...completed, registry:{...completed.registry,suspended:true}}), "ACCOUNT_DISABLED");
  assert.equal(censusClaimDecision({...completed, registry:{...completed.registry,disabled:true}}), "ACCOUNT_DISABLED");
  assert.equal(censusClaimDecision({...completed, registry:{...completed.registry,accountStatus:"suspended"}}), "ACCOUNT_DISABLED");
  assert.equal(censusClaimDecision({...completed, userProfile:{...completed.userProfile,phoneOwnershipVerified:false}}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, userProfile:{...completed.userProfile, suspended:true}}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, userProfile:{...completed.userProfile, disabled:true}}), "LEGACY_CONFLICT");
  assert.equal(censusClaimDecision({...completed, userProfile:{...completed.userProfile, uid:"forged-owner"}}), "LEGACY_CONFLICT");
});

test("census activation carries approved bilingual names into user profile", () => {
  const bilingualFields = {name: {
    originalText:"Example",nameEn:"Example",nameGu:"એક્ઝામ્પલ",
    sourceLanguage:"en",counterpartStatus:"manual"
  }};
  const profile = buildActivatedProfile({...census,bilingualFields},uid,memberId);
  assert.deepEqual(profile.bilingualFields,bilingualFields);
  assert.equal(profile.name,"Example");
});

// The live-project activation gate must be independent of registration and
// resistant to accidentally copying the earlier staging-only flag.
const {activationAllowed} = require("./census_member_activation_policy");
test("activation stays off in current project without an explicit enable flag", () => {
  const env = {GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_ENABLE_CENSUS_ACTIVATION_V2: "true",
    KMC_CENSUS_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"};
  assert.equal(activationAllowed(env), false);
});
test("activation enables only for the exact current project with dedicated opt-in", () => {
  const env = {GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION: "true",
    KMC_CENSUS_PRODUCTION_PROJECT_ID: "kutchmuslimcommunity-12f45"};
  assert.equal(activationAllowed(env), true);
  assert.equal(activationAllowed({...env, KMC_CENSUS_PRODUCTION_PROJECT_ID: "another"}), false);
  assert.equal(activationAllowed({...env, GCLOUD_PROJECT: "another"}), false);
});
