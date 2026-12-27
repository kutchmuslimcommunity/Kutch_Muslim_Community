"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const { activationDecision } = require("./member_activation_policy");

const base = {
  uid: "existing-uid-12345", memberId: "12345678", firebasePhone: "+919876543210",
  firebaseEmail: "12345678@kutchmuslim.com", matchingUids: ["existing-uid-12345"],
  profile: { memberId: "12345678", mobile: "9876543210", accountStatus: "pendingActivation" },
  claim: null
};
const decide = (props = {}) => activationDecision({ ...base, ...props });

test("authorizes existing UID after phone credential linking", () => assert.equal(decide(), "ALLOW"));
test("rejects different Firebase UID", () => assert.equal(decide({ uid: "other-user-uid-123" }), "DUPLICATE_MEMBER_ID"));
test("rejects wrong verified phone", () => assert.equal(decide({ firebasePhone: "+919876543211" }), "PHONE_NOT_VERIFIED"));
test("rejects missing verified phone", () => assert.equal(decide({ firebasePhone: null }), "PHONE_NOT_VERIFIED"));
test("rejects changed internal Firebase email", () => assert.equal(decide({ firebaseEmail: "wrong@example.com" }), "AUTH_IDENTITY_MISMATCH"));
test("rejects duplicate legacy documents", () => assert.equal(decide({ matchingUids: [base.uid, "second-doc-id"] }), "DUPLICATE_MEMBER_ID"));
test("rejects missing server profile", () => assert.equal(decide({ profile: null }), "PROFILE_MISMATCH"));
test("rejects different registered mobile", () => assert.equal(decide({ profile: { ...base.profile, mobile: "9999999999" } }), "PHONE_NOT_VERIFIED"));
test("rejects suspended profile", () => assert.equal(decide({ profile: { ...base.profile, suspended: true } }), "ACCOUNT_DISABLED"));
test("rejects disabled profile", () => assert.equal(decide({ profile: { ...base.profile, accountStatus: "disabled" } }), "ACCOUNT_DISABLED"));
test("rejects claim owned by another UID", () => assert.equal(decide({ claim: { uid: "another-user-uid" } }), "MEMBER_ID_CONFLICT"));
test("accepts idempotent retry", () => assert.equal(decide({ claim: { uid: base.uid, memberId: base.memberId }, profile: { ...base.profile, accountActivated: true } }), "ALLOW"));
test("rejects forged member id", () => assert.equal(decide({ memberId: "12345" }), "INVALID_MEMBER_ID"));
