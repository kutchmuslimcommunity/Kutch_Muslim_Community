"use strict";
// Transaction/storage mock of deletion-trigger cleanup. Firebase Emulator QA remains mandatory.
const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

const OWNER = "ownerAccount123";
const OTHER = "otherAccount123";
const records = new Map();
const writes = [];
let reads = 0;
let throwOnCommit = false;
const stamp = () => ({toMillis: () => Date.now()});

function reset() { records.clear(); writes.length = 0; reads = 0; throwOnCommit = false; }
function insert(id, ownerUid, type, status = "approved", mobile = "9876543210") {
  records.set(id, {ownerUid, type, status, approvedMobile: mobile});
}
function query(filters = []) {
  return {
    where(field, op, value) {
      assert.ok(["==", "in"].includes(op));
      return query([...filters, [field, op, value]]);
    },
    limit(value) { assert.equal(value, 100); return this; },
    async get() {
      reads++;
      const docs = [...records.entries()]
        .filter(([, value]) => filters.every(([field, op, match]) => op === "in"
          ? match.includes(value[field]) : value[field] === match))
        .slice(0, 100)
        .map(([id]) => ({ref: {id}}));
      return {empty: docs.length === 0, docs};
    }
  };
}
const db = {
  collection(name) {
    assert.equal(name, "enterprise_contact_requests");
    return query();
  },
  batch() {
    const updates = [];
    return {
      update(ref, value) { updates.push({id: ref.id, value}); },
      async commit() {
        if (throwOnCommit) throw new Error("Firestore unavailable");
        for (const update of updates) {
          const original = records.get(update.id);
          records.set(update.id, {...original, ...update.value});
          writes.push(update.id);
        }
      }
    };
  }
};
class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const originalLoad = Module._load;
Module._load = function (id, parent, main) {
  if (id === "firebase-functions/v2/https") return {onCall: (_, fn) => fn, HttpsError};
  if (id === "firebase-functions/v2/firestore") return {onDocumentWritten: (_, fn) => fn};
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => db, FieldValue: {serverTimestamp: stamp}
  };
  if (id === "firebase-admin/auth") return {getAuth: () => ({})};
  if (id === "firebase-admin/storage") return {getStorage: () => ({})};
  return originalLoad.call(this, id, parent, main);
};
let api;
try {
  delete require.cache[require.resolve("./specialized_contact")];
  api = require("./specialized_contact");
} finally {
  Module._load = originalLoad;
}
const keys = ["GCLOUD_PROJECT", "KMC_ENABLE_SPECIALIZED_CONTACT_V2", "KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID"];
const saved = Object.fromEntries(keys.map(key => [key, process.env[key]]));
function enableStaging() {
  process.env.GCLOUD_PROJECT = "demo-kmc-pass17";
  process.env.KMC_ENABLE_SPECIALIZED_CONTACT_V2 = "true";
  process.env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID = "demo-kmc-pass17";
}
enableStaging();
process.on("exit", () => {
  for (const [key, value] of Object.entries(saved)) {
    if (value === undefined) delete process.env[key]; else process.env[key] = value;
  }
});
function event(uid, before, after, type) {
  return {params: {uid, type}, data: {
    before: {data: () => before}, after: {data: () => after}
  }};
}
const activeMember = {accountStatus: "active", phoneOwnershipVerified: true, mobile: "9876543210"};
const published = {status: "published", contactVisibility: "After Approval", photoConsent: "Yes"};

test("deleting a member revokes pending and approved Career/Matrimonial grants", async () => {
  reset();
  insert("career_a", OWNER, "career");
  insert("matrimonial_b", OWNER, "matrimonial");
  insert("career_pending", OWNER, "career", "pending", "");
  insert("career_other", OTHER, "career");
  insert("career_declined", OWNER, "career", "declined");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, undefined));
  assert.deepEqual(writes.sort(), ["career_a", "career_pending", "matrimonial_b"]);
  assert.equal(records.get("career_a").status, "revoked");
  assert.equal(records.get("matrimonial_b").approvedMobile, "");
  assert.equal(records.get("career_pending").status, "revoked");
  assert.equal(records.get("career_other").status, "approved");
  assert.equal(records.get("career_declined").status, "declined");
});

test("deleting one profile revokes only grants for that profile type", async () => {
  reset();
  insert("career_a", OWNER, "career");
  insert("career_pending", OWNER, "career", "pending", "");
  insert("matrimonial_a", OWNER, "matrimonial");
  await api.onEnterpriseContactProfileChanged(event(OWNER, published, null, "career"));
  assert.deepEqual(writes.sort(), ["career_a", "career_pending"]);
  assert.equal(records.get("career_pending").status, "revoked");
  assert.equal(records.get("matrimonial_a").status, "approved");
});

test("deleting a different type does not revoke supported contacts", async () => {
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactProfileChanged(event(OWNER, published, null, "trust"));
  assert.equal(reads, 0);
  assert.equal(records.get("career_a").status, "approved");
});

test("unrelated updates and initial creates do not revoke approvals", async () => {
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, {...activeMember, bio: "Updated"}));
  await api.onEnterpriseContactProfileChanged(event(OWNER, published, {...published, jobTitle: "Other"}, "career"));
  await api.onEnterpriseContactMemberChanged(event(OWNER, undefined, activeMember));
  await api.onEnterpriseContactProfileChanged(event(OWNER, undefined, published, "career"));
  assert.equal(reads, 0);
  assert.deepEqual(writes, []);
});

test("marked deleted, phone change, or withdrawn consent revoke existing grants", async () => {
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, {...activeMember, deleted: true}));
  assert.equal(records.get("career_a").status, "revoked");
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, {...activeMember, mobile: "9000000000"}));
  assert.equal(records.get("career_a").approvedMobile, "");
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactProfileChanged(event(OWNER, published, {...published, contactVisibility: "Hidden"}, "career"));
  assert.equal(records.get("career_a").status, "revoked");
});

test("production guard stops deletion triggers without Firestore access", async () => {
  reset();
  insert("career_a", OWNER, "career");
  process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
  try {
    await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, null));
    await api.onEnterpriseContactProfileChanged(event(OWNER, published, null, "career"));
  } finally {
    enableStaging();
  }
  assert.equal(reads, 0);
  assert.equal(records.get("career_a").status, "approved");
});

test("revocation failure propagates for the Firestore trigger retry policy", async () => {
  reset();
  insert("career_a", OWNER, "career");
  throwOnCommit = true;
  await assert.rejects(api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, null)),
    /Firestore unavailable/);
  assert.equal(records.get("career_a").status, "approved");
});


test("revocation drains more than one 100-document batch without touching foreign grants", async () => {
  reset();
  for (let i = 0; i < 205; i++) insert(`career_${i}`, OWNER, "career", i % 2 ? "approved" : "pending");
  insert("other_grant", OTHER, "career");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, null));
  assert.equal(writes.length, 205);
  assert.ok(reads >= 4, "Multiple batches and an empty final read expected");
  assert.ok([...records.values()].filter(row => row.ownerUid === OWNER)
    .every(row => row.status === "revoked" && row.approvedMobile === ""));
  assert.equal(records.get("other_grant").status, "approved");
});

test("retried deletion trigger is idempotent after approvals are cleared", async () => {
  reset();
  insert("career_a", OWNER, "career");
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, null));
  await api.onEnterpriseContactMemberChanged(event(OWNER, activeMember, null));
  assert.deepEqual(writes, ["career_a"]);
});
