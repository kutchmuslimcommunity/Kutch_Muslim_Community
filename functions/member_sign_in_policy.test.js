"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const { signInState } = require("./member_sign_in_policy");

const data = {
  uid: "firebase-uid-12345", memberId: "12345678", email: "12345678@kutchmuslim.com",
  disabled: false, firebasePhone: null, profile: { memberId: "12345678", mobile: "9876543210", accountStatus: "pendingActivation" }
};
const state = (patch = {}) => signInState({ ...data, ...patch });
test("new unverified account is pending", () => assert.equal(state(), "pending"));
test("verified active account logs in without OTP", () => assert.equal(state({firebasePhone:"+919876543210",profile: {memberId:data.memberId,mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true}}), "active"));
test("never accept profile flag alone", () => assert.equal(state({profile: {memberId:data.memberId,mobile:"9876543210",accountStatus:"active",accountActivated:true}}), "pending"));
test("mismatched email denied", () => assert.equal(state({email:"another@example.com"}), "deny"));
test("suspended member denied", () => assert.equal(state({profile:{memberId:data.memberId,mobile:"9876543210",suspended:true}}), "deny"));
test("disabled Firebase user denied", () => assert.equal(state({disabled:true}), "deny"));
test("missing profile denied", () => assert.equal(state({profile:null}), "deny"));
test("forged verified flags without linked phone still pending", () => assert.equal(state({ profile: {memberId:data.memberId,mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true} }), "pending"));
test("invalid registered phone denied", () => assert.equal(state({profile:{memberId:data.memberId,mobile:"1234567890"}}), "deny"));


test("shared mobile member account is active with separate UID and server claims", () => {
  const p = {uid:data.uid,memberId:data.memberId,mobile:"9876543210",
    accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true};
  assert.equal(state({firebasePhone:null,memberClaims:{kmcMemberId:data.memberId,
    kmcSharedPhoneActivated:true},profile:p}), "active");
  assert.equal(state({firebasePhone:null,memberClaims:{kmcMemberId:"87654321",
    kmcSharedPhoneActivated:true},profile:p}), "pending");
  assert.equal(state({firebasePhone:null,memberClaims:{kmcMemberId:data.memberId,
    kmcSharedPhoneActivated:false},profile:p}), "pending");
  assert.equal(state({firebasePhone:null,memberClaims:{kmcMemberId:data.memberId,
    kmcSharedPhoneActivated:true},profile:{...p,uid:"different-uid"}}), "pending");
});
