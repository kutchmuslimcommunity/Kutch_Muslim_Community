# KMC Feature Completion Pass 17 — Full changed-file contents
Baseline: Pass 16 complete ZIP. Replace each target file with the full content below. No Firebase deployment was performed.

## `functions/specialized_contact.js`

```javascript
"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { getStorage } = require("firebase-admin/storage");
const {
  eligibleContactActor, contactPermitted, approvedContactNumber,
  approvedPhotoAccess, contactStagingAllowed, requestId, cycleRequestId, safePhotoPath,
  safeMobile, validUid
} = require("./specialized_contact_policy");

const REGION = "asia-south1";
const SETTINGS = { region: REGION, memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true };
const TYPES = new Set(["career", "matrimonial"]);
const REQUESTS = "enterprise_contact_requests";
const PAIRS = "enterprise_contact_pairs";
const RATE = "enterprise_contact_request_limits";
const DAYS = 14 * 24 * 60 * 60 * 1000;
const CONTACT_PAGE_SIZE = 20;

function signedIn(request) {
  // This feature is deliberately unavailable in production until staged and tested.
  if (!contactStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Private contacts are not enabled in this environment.");
  }
  const uid = request.auth?.uid;
  if (!validUid(uid)) throw new HttpsError("unauthenticated", "Please sign in.");
  return uid;
}
function kind(value) {
  if (!TYPES.has(value)) throw new HttpsError("invalid-argument", "Invalid profile type.");
  return value;
}
function target(value) {
  if (!validUid(value)) throw new HttpsError("invalid-argument", "Invalid member.");
  return value;
}
async function authUser(uid) {
  try { return await getAuth().getUser(uid); }
  catch (_) { throw new HttpsError("permission-denied", "Verified account required."); }
}
function requireActor(uid, member, auth, message = "Active verified adult membership required.") {
  if (!eligibleContactActor(uid, member, auth)) {
    throw new HttpsError("permission-denied", message);
  }
}

exports.requestEnterpriseContact = onCall(SETTINGS, async (request) => {
  const requesterUid = signedIn(request);
  const type = kind(request.data?.type);
  const ownerUid = target(request.data?.targetUid);
  if (ownerUid === requesterUid) throw new HttpsError("failed-precondition", "Cannot contact yourself.");
  const [requesterAuth, ownerAuth] = await Promise.all([
    authUser(requesterUid), authUser(ownerUid)
  ]);
  const db = getFirestore();
  const requesterRef = db.collection("users").doc(requesterUid);
  const ownerRef = db.collection("users").doc(ownerUid);
  const profileRef = ownerRef.collection("specializedProfiles").doc(type);
  // Pair registry serializes current-cycle transitions, without reusing old
  // request documents. All historical createdAt values stay immutable.
  const pairId = requestId(type, requesterUid, ownerUid);
  const pairRef = db.collection(PAIRS).doc(pairId);
  const legacyRef = db.collection(REQUESTS).doc(pairId);
  // Generated outside the transaction so Firestore automatic retries reuse an ID.
  const nextId = cycleRequestId(type, requesterUid, ownerUid);
  const day = new Date().toISOString().substring(0, 10);
  const quotaRef = db.collection(RATE).doc(`${requesterUid}_${day}`);
  return db.runTransaction(async (tx) => {
    const [requesterSnap, ownerSnap, profileSnap, pairSnap, quotaSnap] = await Promise.all([
      tx.get(requesterRef), tx.get(ownerRef), tx.get(profileRef),
      tx.get(pairRef), tx.get(quotaRef)
    ]);
    const requester = requesterSnap.data();
    const owner = ownerSnap.data();
    const specialized = profileSnap.data();
    requireActor(requesterUid, requester, requesterAuth);
    requireActor(ownerUid, owner, ownerAuth, "The profile is not available.");
    if (!contactPermitted(type, owner, specialized, requester, ownerUid)) {
      throw new HttpsError("permission-denied", "This profile does not accept contact requests.");
    }
    const pair = pairSnap.data();
    if (pair && (pair.requesterUid !== requesterUid || pair.ownerUid !== ownerUid ||
        pair.type !== type || typeof pair.currentRequestId !== "string" ||
        !new RegExp(`^${type}_[a-f0-9]{64}$`).test(pair.currentRequestId))) {
      throw new HttpsError("failed-precondition", "Invalid contact request state.");
    }
    // Existing deployments stored the first cycle at a deterministic document ID.
    // A missing pair registry must read that legacy record before accepting a write.
    const currentRef = pair ? db.collection(REQUESTS).doc(pair.currentRequestId) : legacyRef;
    const currentSnap = await tx.get(currentRef);
    const existing = currentSnap.data();
    if (pair && (!currentSnap.exists || existing?.requesterUid !== requesterUid ||
        existing?.ownerUid !== ownerUid || existing?.type !== type)) {
      throw new HttpsError("failed-precondition", "Invalid contact request state.");
    }
    if (!pair && existing && (existing.requesterUid !== requesterUid ||
        existing.ownerUid !== ownerUid || existing.type !== type)) {
      throw new HttpsError("failed-precondition", "Invalid legacy contact request state.");
    }
    const pointer = {requesterUid, ownerUid, type, currentRequestId: currentRef.id};
    if (existing && ["pending", "approved"].includes(existing.status)) {
      if (!pair) tx.create(pairRef, pointer);
      return {id: currentRef.id, status: existing.status, created: false};
    }
    // Missing or unparsable timestamps fail closed; only terminal requests
    // with a reliable cooldown timestamp may start another cycle.
    if (existing) {
      const lastMs = existing.updatedAt?.toMillis?.();
      if (!Number.isFinite(lastMs) || !["declined", "revoked", "withdrawn"].includes(existing.status)) {
        throw new HttpsError("failed-precondition", "Contact request history needs verification.");
      }
      if (Date.now() - lastMs < DAYS) {
        throw new HttpsError("resource-exhausted", "Please wait before sending another request.");
      }
    }
    const total = Number(quotaSnap.get("count") || 0);
    if (!Number.isFinite(total) || total < 0 || total >= 10) {
      throw new HttpsError("resource-exhausted", "Daily request limit reached.");
    }
    const time = FieldValue.serverTimestamp();
    const newRef = existing ? db.collection(REQUESTS).doc(nextId) : legacyRef;
    tx.set(quotaRef, {requesterUid, day, count: total + 1, updatedAt: time}, {merge: true});
    tx.create(newRef, {
      requesterUid, ownerUid, type, status: "pending",
      requesterName: [requester?.name, requester?.surname].filter(Boolean).join(" ").slice(0, 120),
      ownerName: [owner?.name, owner?.surname].filter(Boolean).join(" ").slice(0, 120),
      approvedMobile: "", createdAt: time, updatedAt: time
    });
    if (pair) {
      tx.update(pairRef, {currentRequestId: newRef.id});
    } else {
      tx.create(pairRef, {...pointer, currentRequestId: newRef.id});
    }
    return {id: newRef.id, status: "pending", created: true};
  });
});

exports.respondEnterpriseContact = onCall(SETTINGS, async (request) => {
  const uid = signedIn(request);
  const id = String(request.data?.requestId ?? "");
  const action = String(request.data?.action ?? "");
  if (!/^(career|matrimonial)_[a-f0-9]{64}$/.test(id) ||
      !["approve", "decline", "revoke", "withdraw"].includes(action)) {
    throw new HttpsError("invalid-argument", "Invalid response.");
  }
  const db = getFirestore();
  const ref = db.collection(REQUESTS).doc(id);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) throw new HttpsError("not-found", "Request not found.");
    const data = snap.data();
    if ((action === "withdraw" ? data.requesterUid : data.ownerUid) !== uid) {
      throw new HttpsError("permission-denied", "Not authorized.");
    }
    if (["approve", "decline"].includes(action) && data.status !== "pending") {
      throw new HttpsError("failed-precondition", "Request is no longer pending.");
    }
    if (action === "revoke" && data.status !== "approved") {
      throw new HttpsError("failed-precondition", "Contact is not approved.");
    }
    if (action === "withdraw" && data.status !== "pending") {
      throw new HttpsError("failed-precondition", "Request is not pending.");
    }
    let mobile = "";
    if (action === "approve") {
      if (!TYPES.has(data.type) || !validUid(data.ownerUid) || !validUid(data.requesterUid)) {
        throw new HttpsError("failed-precondition", "Invalid contact participants.");
      }
      const ownerRef = db.collection("users").doc(data.ownerUid);
      const requesterRef = db.collection("users").doc(data.requesterUid);
      const profileRef = ownerRef.collection("specializedProfiles").doc(data.type);
      const [ownerSnap, requesterSnap, profileSnap, ownerAuth, requesterAuth] = await Promise.all([
        tx.get(ownerRef), tx.get(requesterRef), tx.get(profileRef),
        authUser(data.ownerUid), authUser(data.requesterUid)
      ]);
      const owner = ownerSnap.data();
      const requester = requesterSnap.data();
      requireActor(data.ownerUid, owner, ownerAuth);
      requireActor(data.requesterUid, requester, requesterAuth);
      if (!contactPermitted(data.type, owner, profileSnap.data(), requester, data.ownerUid)) {
        throw new HttpsError("failed-precondition", "Profile can no longer accept requests.");
      }
      mobile = safeMobile(owner.mobile);
      if (!mobile || ownerAuth.phoneNumber !== `+91${mobile}`) {
        throw new HttpsError("failed-precondition", "Verified contact number required.");
      }
    }
    const status = { approve: "approved", decline: "declined", revoke: "revoked", withdraw: "withdrawn" }[action];
    tx.update(ref, {
      status, approvedMobile: action === "approve" ? mobile : "",
      updatedAt: FieldValue.serverTimestamp()
    });
    return { id, status };
  });
});

exports.listEnterpriseContactRequests = onCall(SETTINGS, async (request) => {
  const uid = signedIn(request);
  const type = kind(request.data?.type);
  const direction = String(request.data?.direction ?? "incoming");
  if (!["incoming", "outgoing"].includes(direction)) {
    throw new HttpsError("invalid-argument", "Invalid direction.");
  }
  const db = getFirestore();
  const selfRef = db.collection("users").doc(uid);
  const [selfSnap, selfAuth] = await Promise.all([selfRef.get(), authUser(uid)]);
  const self = selfSnap.data();
  requireActor(uid, self, selfAuth);
  const key = direction === "incoming" ? "ownerUid" : "requesterUid";
  const cursor = request.data?.cursor === undefined || request.data?.cursor === null
    ? "" : request.data.cursor;
  if (typeof cursor !== "string" || (cursor !== "" &&
      !new RegExp(`^${type}_[a-f0-9]{64}$`).test(cursor))) {
    throw new HttpsError("invalid-argument", "Invalid contact history cursor.");
  }
  // Order by request creation, not updatedAt: approval or revocation must not
  // move an existing row across a client's pagination boundary. New requests
  // can still appear on a refresh, while state changes keep their original slot.
  // This cursor is a document ID: validate ownership, type AND sort field.
  let query = db.collection(REQUESTS)
    .where(key, "==", uid).where("type", "==", type)
    .orderBy("createdAt", "desc").orderBy("__name__", "desc");
  if (cursor) {
    const marker = await db.collection(REQUESTS).doc(cursor).get();
    const value = marker.data();
    if (!marker.exists || value?.[key] !== uid || value?.type !== type ||
        !value.createdAt) {
      throw new HttpsError("invalid-argument", "Invalid contact history cursor.");
    }
    query = query.startAfter(marker);
  }
  const snapshot = await query.limit(CONTACT_PAGE_SIZE + 1).get();
  const docs = snapshot.docs.slice(0, CONTACT_PAGE_SIZE);
  const nextCursor = snapshot.docs.length > CONTACT_PAGE_SIZE ? docs[docs.length - 1].id : null;
  const records = docs.map((doc) => ({ id: doc.id, ...doc.data() }));
  const outgoing = direction === "outgoing";
  const approved = outgoing ? records.filter(r => r.status === "approved" && validUid(r.ownerUid)) : [];
  const uniqueOwners = [...new Set(approved.map(r => r.ownerUid))];
  const refs = uniqueOwners.flatMap(ownerUid => {
    const ownerRef = db.collection("users").doc(ownerUid);
    return [ownerRef, ownerRef.collection("specializedProfiles").doc(type)];
  });
  const [current, authRecords] = await Promise.all([
    refs.length ? db.getAll(...refs) : Promise.resolve([]),
    uniqueOwners.length ? getAuth().getUsers(uniqueOwners.map(uid => ({ uid }))) : Promise.resolve({ users: [] })
  ]);
  const authByUid = new Map(authRecords.users.map(user => [user.uid, user]));
  const liveByUid = new Map(uniqueOwners.map((ownerUid, i) => [ownerUid, {
    owner: current[i * 2]?.data(), special: current[i * 2 + 1]?.data(),
    auth: authByUid.get(ownerUid)
  }]));
  return { nextCursor, requests: records.map(r => {
    const live = liveByUid.get(r.ownerUid);
    const mobile = outgoing && live ? approvedContactNumber(
      r, r.ownerUid, live.owner, live.auth, live.special, uid, self, selfAuth
    ) : "";
    return {
      id: r.id, type: r.type, status: r.status,
      name: outgoing ? r.ownerName : r.requesterName,
      updatedAt: r.updatedAt?.toMillis?.() || 0,
      mobile,
      canViewPhotos: Boolean(mobile && live &&
        approvedPhotoAccess(live.owner, live.special, self, r.ownerUid, r))
    };
  }) };
});

exports.getEnterpriseApprovedMatrimonialPhotos = onCall(SETTINGS, async (request) => {
  const requesterUid = signedIn(request);
  const id = String(request.data?.requestId ?? "");
  if (!/^matrimonial_[a-f0-9]{64}$/.test(id)) {
    throw new HttpsError("invalid-argument", "Invalid request.");
  }
  const db = getFirestore();
  const reqSnap = await db.collection(REQUESTS).doc(id).get();
  const req = reqSnap.data();
  if (!req || req.requesterUid !== requesterUid || !validUid(req.ownerUid)) {
    throw new HttpsError("permission-denied", "Photo access not approved.");
  }
  const ownerUid = req.ownerUid;
  const ownerRef = db.collection("users").doc(ownerUid);
  const [requesterSnap, ownerSnap, specialSnap, requesterAuth, ownerAuth] = await Promise.all([
    db.collection("users").doc(requesterUid).get(), ownerRef.get(),
    ownerRef.collection("specializedProfiles").doc("matrimonial").get(),
    authUser(requesterUid), authUser(ownerUid)
  ]);
  const member = ownerSnap.data();
  const special = specialSnap.data();
  if (!approvedContactNumber(req, ownerUid, member, ownerAuth, special,
    requesterUid, requesterSnap.data(), requesterAuth) ||
      !approvedPhotoAccess(member, special, requesterSnap.data(), ownerUid, req)) {
    throw new HttpsError("permission-denied", "Photo access requires current approval and consent.");
  }
  const additional = (Array.isArray(special.photoUrls) ? special.photoUrls : [])
    .filter(p => safePhotoPath(ownerUid, p)).slice(0, 3);
  const primary = member.showPhotoInMatrimonial === "Yes"
    ? [`member_profile_photos/${ownerUid}/profile.jpg`] : [];
  const candidates = [...primary, ...additional];
  const bucket = getStorage().bucket();
  const photos = [];
  for (const [index, path] of candidates.entries()) {
    const file = bucket.file(path);
    const [exists] = await file.exists();
    if (!exists) continue;
    try {
      // Already-issued signed URLs cannot be revoked; keep lifetime short.
      const [url] = await file.getSignedUrl({ version: "v4", action: "read", expires: Date.now() + 60 * 1000 });
      photos.push({ title: index === 0 && primary.length ? "Primary" : `Photo ${index + 1}`, url });
    } catch (_) {
      throw new HttpsError("unavailable", "Temporary photo access is unavailable.");
    }
  }
  return { photos, expiresInSeconds: 60 };
});

// Automatic persistent revocation after phone/activation or publication-consent
// changes. The read callables ALSO recheck live data, since triggers are async.
async function revokeOutstandingOwnerContacts(ownerUid, type = null) {
  if (!validUid(ownerUid)) return;
  const db = getFirestore();
  for (let page = 0; page < 50; page++) {
    let query = db.collection(REQUESTS)
      .where("ownerUid", "==", ownerUid).where("status", "in", ["pending", "approved"]);
    if (type) query = query.where("type", "==", type);
    const snapshot = await query.limit(100).get();
    if (snapshot.empty) return;
    const batch = db.batch();
    for (const doc of snapshot.docs) {
      batch.update(doc.ref, {
        status: "revoked", approvedMobile: "",
        updatedAt: FieldValue.serverTimestamp()
      });
    }
    await batch.commit();
  }
  // Fail, retry, and continue until both pending invitations and approved grants
  // have been invalidated; a restored profile must not revive an old request.
  throw new Error("Contact revocation backlog exceeds single invocation limit");
}

exports.onEnterpriseContactMemberChanged = onDocumentWritten({
  document: "users/{uid}", region: REGION, retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  // A deleted member must permanently revoke old approvals too. Live reads
  // already fail closed while the document is missing; clearing stored grants
  // prevents them from reappearing after an account restore or UID reuse.
  if (!before) return;
  const sensitive = ["mobile", "accountStatus", "accountActivated",
    "phoneOwnershipVerified", "disabled", "suspended", "deleted", "isDeleted",
    "isAlive", "interestedInMarriage", "lookingForJob"];
  if (!after || sensitive.some(key => before[key] !== after[key])) {
    await revokeOutstandingOwnerContacts(event.params.uid);
  }
});

exports.onEnterpriseContactProfileChanged = onDocumentWritten({
  document: "users/{uid}/specializedProfiles/{type}", region: REGION,
  retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env) || !TYPES.has(event.params.type)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  // Removing a specialized profile also invalidates every outstanding grant.
  // Without this, restored publication could reactivate a stale approval.
  if (!before) return;
  const sensitive = ["contactVisibility", "status", "photoConsent"];
  if (!after || sensitive.some(key => before[key] !== after[key])) {
    await revokeOutstandingOwnerContacts(event.params.uid, event.params.type);
  }
});
```

## `functions/specialized_contact_revocation.test.js`

```javascript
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
```

## `functions/package.json`

```json
{
  "name": "kmc-enterprise-recovery",
  "version": "1.0.0",
  "private": true,
  "description": "Kutch Muslim Community Enterprise Password Recovery",
  "main": "index.js",
  "engines": {
    "node": "22"
  },
  "scripts": {
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_directory_policy.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js && node --check password_recovery_policy.js && node --check password_recovery_policy.test.js && node --check specialized_contact_pagination.test.js && node --check specialized_contact_reissue.test.js && node --check specialized_contact_revocation.test.js",
    "test": "node --test specialized_directory_policy.test.js specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js safety.test.js password_recovery_policy.test.js specialized_contact_pagination.test.js specialized_contact_reissue.test.js specialized_contact_revocation.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

## `tools/pass13_contact_security_contract.test.cjs`

```javascript
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const server = read("functions/specialized_contact.js");
const policy = read("functions/specialized_contact_policy.js");
const rules = read("security/staging/firestore.rules");
const ui = read("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactUi.kt");
const index = read("functions/index.js");

test("all four private contact functions require App Check", () => {
  assert.match(server, /enforceAppCheck:\s*true/);
  assert.doesNotMatch(server, /enforceAppCheck:\s*false/);
  for (const name of ["requestEnterpriseContact", "respondEnterpriseContact",
    "listEnterpriseContactRequests", "getEnterpriseApprovedMatrimonialPhotos"]) {
    assert.match(server, new RegExp(`exports\\.${name} = onCall\\(SETTINGS,`));
    assert.match(index, /require\("\.\/specialized_contact"\)/);
  }
});
test("private contact functions have explicit staging production lockout", () => {
  assert.match(server, /contactStagingAllowed\(process\.env\)/);
  assert.match(policy, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy, /KMC_ENABLE_SPECIALIZED_CONTACT_V2/);
  assert.match(policy, /KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID/);
});
test("Firestore rules explicitly deny actual contact and quota collections", () => {
  assert.match(server, /const REQUESTS = "enterprise_contact_requests"/);
  assert.match(server, /const RATE = "enterprise_contact_request_limits"/);
  assert.match(rules, /match \/enterprise_contact_requests\/\{id\} \{ allow read, write: if false; \}/);
  assert.match(rules, /match \/enterprise_contact_request_limits\/\{id\} \{ allow read, write: if false; \}/);
});
test("all contact entry points check current member and Auth identity", () => {
  assert.match(server, /requireActor\(requesterUid, requester, requesterAuth\)/);
  assert.match(server, /requireActor\(ownerUid, owner, ownerAuth/);
  assert.match(server, /requireActor\(uid, self, selfAuth\)/);
  assert.match(server, /approvedContactNumber\(/);
  assert.match(policy, /eligibleSpecializedViewer\(uid, member, authUser, now\)/);
});
test("outgoing phone cannot be returned from stored request without live consent", () => {
  assert.match(server, /const mobile = outgoing && live \? approvedContactNumber/);
  assert.match(policy, /request\.approvedMobile === current/);
  assert.match(policy, /contactPermitted\(request\.type/);
  assert.doesNotMatch(server, /mobile = safeMobile\(r\.approvedMobile\)/);
});
test("photo tokens require renewed permission and expire after one minute", () => {
  assert.match(server, /approvedContactNumber\(req, ownerUid/);
  assert.match(server, /expires: Date\.now\(\) \+ 60 \* 1000/);
  assert.match(server, /expiresInSeconds: 60/);
  assert.match(ui, /Access expires after one minute/);
});

test("pending and approved grants are revoked on account deletion and sensitive changes", () => {
  assert.match(server, /exports\.onEnterpriseContactMemberChanged = onDocumentWritten/);
  assert.match(server, /exports\.onEnterpriseContactProfileChanged = onDocumentWritten/);
  assert.match(server, /revokeOutstandingOwnerContacts\(event\.params\.uid/);
  assert.match(server, /status: "revoked", approvedMobile: ""/);
  assert.match(server, /\.where\("status", "in", \["pending", "approved"\]\)/);
  assert.match(server, /if \(!after \|\| sensitive\.some\(key => before\[key\] !== after\[key\]\)\)/);
  assert.match(server, /const sensitive = \["mobile", "accountStatus", "accountActivated"/);
  assert.match(server, /const sensitive = \["contactVisibility", "status", "photoConsent"\]/);
  const indexes = JSON.parse(read("security/staging/firestore.indexes.json"));
  for (const fields of ["ownerUid,status", "ownerUid,type,status"]) {
    assert.ok(indexes.indexes.some(idx => idx.collectionGroup === "enterprise_contact_requests" &&
      idx.fields.map(f => f.fieldPath).join(",") === fields));
  }
});
```
