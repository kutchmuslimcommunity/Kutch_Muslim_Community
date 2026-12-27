"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const P = require("./password_recovery_policy");

const cleanEnv = {GCLOUD_PROJECT: "kmc-recovery-sandbox", KMC_ENABLE_RECOVERY_V2: "true",
  KMC_RECOVERY_STAGING_PROJECT_ID: "kmc-recovery-sandbox"};
const params = {memberId: "12345678", dob: "29/02/2000", mobile: "9876543210"};
const profile = {memberId: params.memberId, dob: params.dob, mobile: params.mobile,
  accountActivated: true, phoneOwnershipVerified: true, accountStatus: "active"};
const authUser = {uid: "uid-test", phoneNumber: "+919876543210", disabled: false};
const now = 1794631800000;
const proof = {uid: "uid-test", token: {phone_number: "+919876543210",
  auth_time: Math.floor(now / 1000) - 30, firebase: {sign_in_provider: "phone"}}};

test("only an exact, explicitly enabled independent staging project can start recovery", () => {
  assert.equal(P.recoveryStagingAllowed(cleanEnv), true);
  for (const env of [
    {...cleanEnv, GCLOUD_PROJECT: P.PRODUCTION_PROJECT,
      KMC_RECOVERY_STAGING_PROJECT_ID: P.PRODUCTION_PROJECT},
    {...cleanEnv, KMC_ENABLE_RECOVERY_V2: "false"},
    {...cleanEnv, KMC_ENABLE_RECOVERY_V2: undefined},
    {...cleanEnv, KMC_RECOVERY_STAGING_PROJECT_ID: "somewhere-else"},
    {...cleanEnv, GCLOUD_PROJECT: ""},
    {...cleanEnv, GCLOUD_PROJECT: undefined, GOOGLE_CLOUD_PROJECT: ""}
  ]) assert.equal(P.recoveryStagingAllowed(env), false);
});

test("begin payload enforces exact keys, canonical ID, phone and valid calendar dates", () => {
  assert.deepEqual(P.parseBegin(params), params);
  for (const raw of [null, [], {}, {...params, extra: "x"},
    {...params, memberId: "1052765"}, {...params, memberId: "1234567a"},
    {...params, mobile: "+919876543210"}, {...params, mobile: "987654321"},
    {...params, dob: "29/02/2001"}, {...params, dob: "31/04/2000"},
    {...params, dob: "01/01/1800"}, {...params, dob: "29-02-2000"},
    {...params, memberId: 12345678}]) assert.equal(P.parseBegin(raw), null);
});

test("only activated, phone-verified, active, linked same-UID accounts are eligible", () => {
  const base = {uid: authUser.uid, ...params, profile, authUser};
  assert.equal(P.eligibleAccount(base), true);
  for (const mutation of [
    {memberId: P.FOUNDER}, {profile: {...profile, accountActivated: false}},
    {profile: {...profile, phoneOwnershipVerified: false}},
    {profile: {...profile, accountStatus: "censusOnly"}},
    {profile: {...profile, suspended: true}},
    {profile: {...profile, disabled: true}},
    {profile: {...profile, mobile: "9012345678"}},
    {profile: {...profile, dob: "28/02/2000"}},
    {authUser: {...authUser, phoneNumber: null}},
    {authUser: {...authUser, phoneNumber: "+919000000000"}},
    {authUser: {...authUser, uid: "different"}},
    {authUser: {...authUser, disabled: true}},
    {authUser: null}, {profile: null}
  ]) assert.equal(P.eligibleAccount({...base, ...mutation}), false);
});

test("fresh OTP proof requires a recent Firebase phone provider and matching claim type", () => {
  assert.equal(P.freshPhoneProof(proof, now), true);
  for (const attempt of [
    {...proof, uid: ""},
    {...proof, token: {...proof.token, phone_number: "+91987654"}},
    {...proof, token: {...proof.token, firebase: {sign_in_provider: "password"}}},
    {...proof, token: {...proof.token, auth_time: Math.floor(now / 1000) - 301}},
    {...proof, token: {...proof.token, auth_time: Math.floor(now / 1000) + 10}},
    {...proof, token: {...proof.token, auth_time: null}},
    {...proof, token: {...proof.token, auth_time: "not-a-date"}},
    {uid: "uid-test"}, null
  ]) assert.equal(P.freshPhoneProof(attempt, now), false);
});

test("OTP proof must match the issued session UID and postdate its creation", () => {
  const session = {uid: proof.uid, createdAtMs: now - 40_000};
  assert.equal(P.proofMatchesSession(proof, session, now), true);
  for (const bad of [
    {...session, uid: "different"},
    {...session, createdAtMs: now + 1000},
    {...session, createdAtMs: now - 20_000},
    {...session, createdAtMs: undefined},
    null
  ]) assert.equal(P.proofMatchesSession(proof, bad, now), false);
});

test("changed passwords exclude member ID, phone, control characters and weak secrets", () => {
  assert.equal(P.validNewPassword("MyGood#Password27", params.memberId, params.mobile), true);
  assert.equal(P.validNewPassword("મજબૂતપાસવર્ડ૨૦૨૬", params.memberId, params.mobile), true);
  for (const password of ["short1", "onlyletterslong", "1234567890123",
    "Password12345678", "Safe9876543210Q", "Safe\nPassword22",
    "a".repeat(128) + "1", "Pass\u007fword22", null, 5]) {
    assert.equal(P.validNewPassword(password, params.memberId, params.mobile), false);
  }
});

test("completion accepts only a bounded opaque session and password pair", () => {
  const valid = {sessionId: "f".repeat(64), newPassword: "MySecurePassword42"};
  assert.deepEqual(P.parseComplete(valid), valid);
  for (const bad of [null, [], {}, {...valid, uid: "other"},
    {...valid, sessionId: "bad"}, {...valid, newPassword: "x".repeat(129)},
    {...valid, newPassword: 1}]) assert.equal(P.parseComplete(bad), null);
});


test("proof preflight checks linked UID, current profile, hashed identity and expiry", () => {
  const stamp = now - 40_000;
  const hash = input => `testhash:${input}`;
  const session = {uid: authUser.uid, status: "ready", createdAtMs: stamp,
    expiresAtMs: now + 100_000,
    memberHash: hash(`member:${params.memberId}`),
    dobHash: hash(`dob:${params.dob}`),
    phoneHash: hash(`phone:+91${params.mobile}`)};
  const base = {auth: proof, session, profile, authUser, hash, now};
  assert.equal(P.eligibleRecoveryProof(base), true);
  for (const patch of [
    {session: {...session, uid: "other"}},
    {session: {...session, status: "used"}},
    {session: {...session, expiresAtMs: now}},
    {session: {...session, memberHash: "bad"}},
    {session: {...session, dobHash: "bad"}},
    {session: {...session, phoneHash: "bad"}},
    {session: {...session, createdAtMs: now - 15_000}},
    {profile: {...profile, accountStatus: "suspended"}},
    {profile: {...profile, accountActivated: false}},
    {profile: {...profile, mobile: "9000000000"}},
    {authUser: {...authUser, uid: "other"}},
    {authUser: {...authUser, phoneNumber: null}},
    {auth: {...proof, token: {...proof.token, firebase: {sign_in_provider: "password"}}}},
    {auth: {...proof, uid: "other"}},
    {hash: null}, {session: null}
  ]) assert.equal(P.eligibleRecoveryProof({...base, ...patch}), false);
});

test("preflight request rejects arbitrary keys and malformed tokens", () => {
  const valid = {sessionId: "a".repeat(64)};
  assert.deepEqual(P.parseProof(valid), valid);
  for (const candidate of [null, [], {}, {...valid, uid: "x"},
    {sessionId: "wrong"}, {sessionId: 42}]) {
    assert.equal(P.parseProof(candidate), null);
  }
});
