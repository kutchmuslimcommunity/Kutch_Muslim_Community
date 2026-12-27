"use strict";

// Actual handler with in-memory Firebase substitutes. No production access.
const { test } = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

function loadHandler() {
  const original = Module._load;
  Module._load = function (name, parent, main) {
    if (name === "firebase-functions/v2/https") return {
      onCall: (options, handler) => {
        assert.equal(options.enforceAppCheck, true);
        return handler;
      }, HttpsError
    };
    if (name === "firebase-admin/auth") return { getAuth: () => { throw Error("inject auth"); } };
    if (name === "firebase-admin/firestore") return { getFirestore: () => { throw Error("inject db"); } };
    return original.call(this, name, parent, main);
  };
  try {
    delete require.cache[require.resolve("./member_sign_in_status")];
    return require("./member_sign_in_status").createMemberSignInStatusCallable;
  } finally {
    Module._load = original;
  }
}

const create = loadHandler();
const uid = "firebase-member-uid-12345";
const memberId = "12345678";
const mobile = "9876543210";
const email = `${memberId}@kutchmuslim.com`;
function fixture({ activated = false, disabled = false, emailOverride = email, mobileOverride = mobile, sharedMobile = false } = {}) {
  const profile = { uid, memberId, mobile: mobileOverride, accountStatus: activated ? "active" : "pendingActivation",
    accountActivated: activated, phoneOwnershipVerified: activated };
  const auth = { getUser: async id => {
    assert.equal(id, uid);
    return { uid, email: emailOverride, phoneNumber: activated && !sharedMobile ? `+91${mobile}` : null,
      customClaims: sharedMobile ? {kmcMemberId:memberId,kmcSharedPhoneActivated:true} : {},
      disabled };
  }};
  const db = { collection: name => {
    assert.equal(name, "users");
    return { doc: id => {
      assert.equal(id, uid);
      return { get: async () => ({ exists: true, data: () => profile }) };
    }};
  }};
  return create({ auth, db });
}
const request = (id = uid, value = memberId) => ({ auth: id ? { uid: id } : null,
  data: { memberId: value } });

test("verified member signs in without requiring activation feature flag", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  try {
    assert.deepEqual(await fixture({ activated: true })(request()),
      { state: "active", activationAvailable: false });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("pending member is not accidentally activated when activation is disabled", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  try {
    assert.deepEqual(await fixture()(request()),
      { state: "pending", activationAvailable: false });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("pending member can be directed to OTP when activation gate is on", async () => {
  const prior = process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
  process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = "true";
  try {
    assert.deepEqual(await fixture()(request()),
      { state: "pending", activationAvailable: true });
  } finally {
    if (prior === undefined) delete process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2;
    else process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 = prior;
  }
});

test("unknown UID, invalid ID and mismatched auth email are rejected", async () => {
  const h = fixture();
  await assert.rejects(h(request(null)), error => error.code === "unauthenticated");
  await assert.rejects(h(request(uid, "wrong")), error => error.code === "invalid-argument");
  await assert.rejects(fixture({ emailOverride: "other@example.com" })(request()),
    error => error.code === "permission-denied");
});

test("disabled member and mismatched registered mobile are rejected", async () => {
  await assert.rejects(fixture({ disabled: true })(request()),
    error => error.code === "permission-denied");
  await assert.rejects(fixture({ mobileOverride: "0000000000" })(request()),
    error => error.code === "permission-denied");
});


test("shared-mobile account status is active without a phone provider on its own UID",async()=>{
  assert.deepEqual(await fixture({activated:true,sharedMobile:true})(request()),
    {state:"active",activationAvailable: process.env.KMC_ENABLE_MEMBER_ACTIVATION_V2 === "true"});
});
