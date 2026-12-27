# KMC Feature Completion Pass 16 — Full changed source/config files

Baseline: Pass 15 full archive. Copy the complete file under each path. No partial snippets.

---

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
async function revokeApprovedOwnerContacts(ownerUid, type = null) {
  if (!validUid(ownerUid)) return;
  const db = getFirestore();
  for (let page = 0; page < 50; page++) {
    let query = db.collection(REQUESTS)
      .where("ownerUid", "==", ownerUid).where("status", "==", "approved");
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
  // Fail, retry, and continue until all grants have been invalidated.
  throw new Error("Contact revocation backlog exceeds single invocation limit");
}

exports.onEnterpriseContactMemberChanged = onDocumentWritten({
  document: "users/{uid}", region: REGION, retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after) return;
  const sensitive = ["mobile", "accountStatus", "accountActivated",
    "phoneOwnershipVerified", "disabled", "suspended", "isAlive",
    "interestedInMarriage", "lookingForJob"];
  if (sensitive.some(key => before[key] !== after[key])) {
    await revokeApprovedOwnerContacts(event.params.uid);
  }
});

exports.onEnterpriseContactProfileChanged = onDocumentWritten({
  document: "users/{uid}/specializedProfiles/{type}", region: REGION,
  retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env) || !TYPES.has(event.params.type)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after) return;
  const sensitive = ["contactVisibility", "status", "photoConsent"];
  if (sensitive.some(key => before[key] !== after[key])) {
    await revokeApprovedOwnerContacts(event.params.uid, event.params.type);
  }
});
```

---

## `functions/specialized_contact_policy.js`

```javascript
"use strict";

const crypto = require("node:crypto");
const { publicSpecializedProfile, ageFromDob } = require("./specialized_projection");
const { eligibleSpecializedViewer } = require("./specialized_directory_policy");

const TYPES = new Set(["career", "matrimonial"]);
const AVAILABLE = new Set(["After Approval", "Verified Members"]);
const validUid = (uid) => typeof uid === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(uid);
const verified = (user) => user?.isVerifiedMember === true ||
  user?.verificationStatus === "verified" || user?.memberVerificationStatus === "verified";
const active = (user) => Boolean(user && user.accountStatus === "active" &&
  user.accountActivated === true && user.phoneOwnershipVerified === true &&
  !user.disabled && !user.suspended && !user.deleted && !user.isDeleted &&
  user.isAlive !== false && !["No", "no", "false", "Deceased"].includes(user.isAlive));
const adult = (user, now = new Date()) => active(user) &&
  /^\d{8}$/.test(String(user?.memberId ?? "")) &&
  (ageFromDob(user?.dob, now) ?? -1) >= 18;

/** Private contacts cannot be exercised on the live community Firebase project. */
function contactStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return Boolean(project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_CONTACT_V2 === "true" &&
    env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID === project);
}

/** Check current Auth ownership, canonical activation and verified phone binding. */
function eligibleContactActor(uid, member, authUser, now = new Date()) {
  return validUid(uid) && eligibleSpecializedViewer(uid, member, authUser, now) &&
    adult(member, now);
}

function contactPermitted(type, owner, specialized, requester, ownerUid, now = new Date()) {
  if (!TYPES.has(type) || !validUid(ownerUid) || !adult(owner, now) || !adult(requester, now)) return false;
  if (!publicSpecializedProfile(owner, specialized, ownerUid, type, now)) return false;
  const visibility = specialized?.contactVisibility;
  return AVAILABLE.has(visibility) &&
    (visibility !== "Verified Members" || verified(requester));
}

/** Revocation, deactivation, phone change or withdrawn publication hides old grants. */
function approvedContactNumber(request, ownerUid, owner, ownerAuth, specialized,
  requesterUid, requester, requesterAuth, now = new Date()) {
  if (request?.status !== "approved" || request.ownerUid !== ownerUid ||
      request.requesterUid !== requesterUid || !TYPES.has(request.type) ||
      !eligibleContactActor(ownerUid, owner, ownerAuth, now) ||
      !eligibleContactActor(requesterUid, requester, requesterAuth, now) ||
      !contactPermitted(request.type, owner, specialized, requester, ownerUid, now)) return "";
  const current = safeMobile(owner.mobile);
  // Legacy approvals without a stored number cannot grant new contact access.
  return current && request.approvedMobile === current ? current : "";
}

function approvedPhotoAccess(owner, specialized, requester, ownerUid, request, now = new Date()) {
  return Boolean(request?.type === "matrimonial" && request?.status === "approved" &&
    request?.ownerUid === ownerUid && validUid(request?.requesterUid) &&
    contactPermitted("matrimonial", owner, specialized, requester, ownerUid, now) &&
    specialized?.photoConsent === "Yes");
}
function requestId(type, requesterUid, ownerUid) {
  if (!TYPES.has(type) || !validUid(requesterUid) || !validUid(ownerUid)) throw new Error("Invalid request key");
  return `${type}_${crypto.createHash("sha256").update(`${requesterUid}:${ownerUid}`).digest("hex")}`;
}
/** A fresh immutable history ID for a new request cycle; the pair key stays deterministic. */
function cycleRequestId(type, requesterUid, ownerUid) {
  if (!TYPES.has(type) || !validUid(requesterUid) || !validUid(ownerUid)) {
    throw new Error("Invalid request key");
  }
  return `${type}_${crypto.createHash("sha256")
    .update(`cycle:${requesterUid}:${ownerUid}:${crypto.randomUUID()}`).digest("hex")}`;
}
function safePhotoPath(uid, path) {
  if (!validUid(uid) || typeof path !== "string") return false;
  return new RegExp(`^specialized_photos/${uid}/photo_[a-f0-9-]{1,60}\\.jpg$`).test(path);
}
function safeMobile(value) { return /^\d{10}$/.test(String(value ?? "")) ? String(value) : ""; }

module.exports = {
  active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, cycleRequestId, safePhotoPath, safeMobile, validUid
};
```

---

## `functions/specialized_contact_policy.test.js`

```javascript
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, cycleRequestId, safePhotoPath, safeMobile } = require("./specialized_contact_policy");
const now = new Date("2026-11-10T00:00:00Z");
const owner = { memberId: "12345678", name: "Member", dob: "15/02/1995", gender: "Female", maritalStatus: "Single", interestedInMarriage: "Yes", lookingForJob: "Yes", isVerifiedMember: true, accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const applicant = { memberId: "87654321", name: "Applicant", dob: "15/02/1995", gender: "Male",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const match = { status: "published", photoConsent: "Yes", contactVisibility: "After Approval" };
const job = { status: "published", jobTitle: "Engineer", contactVisibility: "After Approval" };
const agreement = { requesterUid: "requester", ownerUid: "owner", type: "matrimonial", status: "approved" };
test("only active adults can make or receive requests", () => {
  assert.equal(adult(owner, now), true);
  assert.equal(adult({ ...owner, dob: "15/02/2012" }, now), false);
  assert.equal(active({ ...owner, suspended: true }), false);
  assert.equal(contactPermitted("career", owner, job, applicant, "owner", now), true);
  assert.equal(contactPermitted("career", { ...owner, suspended: true }, job, applicant, "owner", now), false);
});
test("private and unpublished profiles cannot receive requests", () => {
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Private" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, status: "draft" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("matrimonial", { ...owner, interestedInMarriage: "No" }, match, applicant, "owner", now), false);
});
test("verified-member restriction is enforced", () => {
  assert.equal(verified(applicant), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, { ...applicant, verificationStatus: "verified" }, "owner", now), true);
});
test("approved photos require live consent, publication, and matching parties", () => {
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", agreement, now), true);
  assert.equal(approvedPhotoAccess(owner, { ...match, photoConsent: "No" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, { ...match, status: "hidden" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "other", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", { ...agreement, status: "revoked" }, now), false);
});
test("request IDs are deterministic, not guessable contact details", () => {
  assert.equal(requestId("career", "requester", "owner"), requestId("career", "requester", "owner"));
  assert.notEqual(requestId("career", "requester", "owner"), requestId("matrimonial", "requester", "owner"));
});
test("only owner-scoped image paths and valid contact numbers pass", () => {
  assert.equal(safePhotoPath("owner", "specialized_photos/owner/photo_a1234.jpg"), true);
  assert.equal(safePhotoPath("owner", "specialized_photos/other/photo_a1234.jpg"), false);
  assert.equal(safePhotoPath("owner", "https://example.com/private.jpg"), false);
  assert.equal(safeMobile("1234567890"), "1234567890");
  assert.equal(safeMobile("+91 12345"), "");
});

const ownerUid = "ownerAccount123";
const requesterUid = "requesterAccount123";
const activeOwner = { ...owner, mobile: "9876543210" };
const activeRequester = { ...applicant, mobile: "9123456780" };
const ownerAuth = { uid: ownerUid, disabled: false,
  email: "12345678@kutchmuslim.com", phoneNumber: "+919876543210" };
const requesterAuth = { uid: requesterUid, disabled: false,
  email: "87654321@kutchmuslim.com", phoneNumber: "+919123456780" };
const grant = { status: "approved", type: "career", ownerUid,
  requesterUid, approvedMobile: activeOwner.mobile };
const phone = (record = grant, ownerData = activeOwner, auth = ownerAuth,
  special = job, requesting = activeRequester, requestAuth = requesterAuth) =>
  approvedContactNumber(record, ownerUid, ownerData, auth, special,
    requesterUid, requesting, requestAuth, now);

test("contact feature is enabled only in named non-production staging", () => {
  const env = { GCLOUD_PROJECT: "kmc-test-stage", KMC_ENABLE_SPECIALIZED_CONTACT_V2: "true",
    KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "kmc-test-stage" };
  assert.equal(contactStagingAllowed(env), true);
  assert.equal(contactStagingAllowed({ ...env, GCLOUD_PROJECT: "kutchmuslimcommunity-12f45" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_ENABLE_SPECIALIZED_CONTACT_V2: "false" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "other" }), false);
  assert.equal(contactStagingAllowed({}), false);
});
test("contacts require current Auth linkage and activated membership", () => {
  assert.equal(eligibleContactActor(ownerUid, activeOwner, ownerAuth, now), true);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, disabled: true }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, phoneNumber: "+918888888888" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, email: "wrong@email.com" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountActivated: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, phoneOwnershipVerified: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountStatus: "suspended" }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, dob: "01/01/2015" }, ownerAuth, now), false);
});
test("approved contact is live and unavailable after revocation", () => {
  assert.equal(phone(), "9876543210");
  for (const status of ["revoked", "declined", "withdrawn", "pending"]) {
    assert.equal(phone({ ...grant, status }), "");
  }
  assert.equal(phone({ ...grant, ownerUid: requesterUid }), "");
  assert.equal(phone({ ...grant, requesterUid: ownerUid }), "");
  assert.equal(phone({ ...grant, approvedMobile: "" }), "");
});
test("approved contact disappears after phone, identity, consent or publication change", () => {
  assert.equal(phone(grant, { ...activeOwner, mobile: "9999999999" }), "");
  assert.equal(phone(grant, activeOwner, { ...ownerAuth, phoneNumber: "+919999999999" }), "");
  assert.equal(phone(grant, { ...activeOwner, accountStatus: "inactive" }), "");
  assert.equal(phone(grant, { ...activeOwner, phoneOwnershipVerified: false }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, contactVisibility: "Private" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, status: "draft" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, { ...activeRequester, suspended: true }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, activeRequester,
    { ...requesterAuth, disabled: true }), "");
});
test("contact policy rejects census-only and unverified adult callers", () => {
  assert.equal(adult({ ...applicant, accountActivated: false }, now), false);
  assert.equal(adult({ ...applicant, phoneOwnershipVerified: false }, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountActivated: false }, ownerUid, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountStatus: "inactive" }, ownerUid, now), false);
});

test("new request cycles use fresh opaque IDs in the same allowlisted format", () => {
  const first = cycleRequestId("career", "requester", "owner");
  const second = cycleRequestId("career", "requester", "owner");
  assert.match(first, /^career_[a-f0-9]{64}$/);
  assert.notEqual(first, second);
  assert.notEqual(first, requestId("career", "requester", "owner"));
  assert.throws(() => cycleRequestId("other", "requester", "owner"));
});
```

---

## `functions/specialized_contact_reissue.test.js`

```javascript
"use strict";
// Transaction-level simulation: not a substitute for Firestore Emulator concurrency tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {requestId} = require("./specialized_contact_policy");
class HttpsError extends Error { constructor(code, message) { super(message); this.code = code; } }
const SELF = "requesterAccount123", OWNER = "ownerAccount123";
const PAIRS = "enterprise_contact_pairs", REQUESTS = "enterprise_contact_requests";
const collections = new Map();
const getMap = name => {
  if (!collections.has(name)) collections.set(name, new Map());
  return collections.get(name);
};
const now = () => Date.now();
const stamp = ms => ({toMillis: () => ms});
const member = uid => ({
  memberId: uid === OWNER ? "12345678" : "87654321",
  mobile: uid === OWNER ? "9876543210" : "9123456780",
  dob: "15/02/1995", name: "Member", surname: "Test",
  lookingForJob: "Yes", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true
});
const authUser = uid => ({uid, disabled: false,
  email: `${member(uid).memberId}@kutchmuslim.com`, phoneNumber: `+91${member(uid).mobile}`});
const profile = {status: "published", jobTitle: "Engineer", contactVisibility: "After Approval"};
function document(collection, id) {
  return {
    id, collectionName:collection, path: `${collection}/${id}`,
    collection(sub) {return {doc: name => document(`${this.path}/${sub}`,name)};},
    async get() {return snapshot(this);}
  };
}
function snapshot(ref) {
  let data;
  if (ref.path === `users/${SELF}` || ref.path === `users/${OWNER}`) data = member(ref.id);
  else if (ref.path === `users/${OWNER}/specializedProfiles/career`) data = profile;
  else data = getMap(ref.collectionName).get(ref.id);
  return {id:ref.id, exists:data !== undefined, data:()=>data,
    get: field=>data?.[field]};
}
function runTransaction(callback) {
  const writes = [];
  const tx = {
    get:async ref=>snapshot(ref),
    create:(ref,data)=>writes.push({op:"create",ref,data}),
    set:(ref,data,options)=>writes.push({op:"set",ref,data,options}),
    update:(ref,data)=>writes.push({op:"update",ref,data})
  };
  return Promise.resolve(callback(tx)).then(result=>{
    for(const {op,ref,data} of writes) {
      const map=getMap(ref.collectionName);
      if(op==="create") {assert.equal(map.has(ref.id),false,"create must never overwrite a request");map.set(ref.id,data);}
      else if(op==="update") {assert.equal(map.has(ref.id),true);map.set(ref.id,{...map.get(ref.id),...data});}
      else map.set(ref.id,{...(map.get(ref.id) || {}),...data});
    }
    return result;
  });
}
const db = {
  collection(name) {return {doc:id=>document(name,id)};}, runTransaction
};
const original = Module._load;
Module._load = function(id, parent, main) {
  if(id === "firebase-functions/v2/https")return {onCall:(_,fn)=>fn,HttpsError};
  if(id === "firebase-functions/v2/firestore")return {onDocumentWritten:(_,fn)=>fn};
  if(id === "firebase-admin/firestore")return {getFirestore:()=>db,
    FieldValue:{serverTimestamp:()=>stamp(now())}};
  if(id === "firebase-admin/auth")return {getAuth:()=>({getUser:async uid=>authUser(uid)})};
  if(id === "firebase-admin/storage")return {getStorage:()=>({})};
  return original.call(this,id,parent,main);
};
let api;
try {delete require.cache[require.resolve("./specialized_contact")];api=require("./specialized_contact");}
finally {Module._load=original;}
const envKeys=["GCLOUD_PROJECT","KMC_ENABLE_SPECIALIZED_CONTACT_V2","KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID"];
const saved=Object.fromEntries(envKeys.map(k=>[k,process.env[k]]));
process.env.GCLOUD_PROJECT="kmc-pass16-stage";
process.env.KMC_ENABLE_SPECIALIZED_CONTACT_V2="true";
process.env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID="kmc-pass16-stage";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) {
  if(v===undefined) delete process.env[k]; else process.env[k]=v;
}});
const payload={type:"career",targetUid:OWNER};
const request = ()=>api.requestEnterpriseContact({auth:{uid:SELF},data:payload});
const pairId=requestId("career",SELF,OWNER);
const clear=()=>collections.clear();
const pair=()=>getMap(PAIRS).get(pairId);
const records=()=>getMap(REQUESTS);
const finish=(id,status,ageDays=15)=>{
  const data=records().get(id);
  records().set(id,{...data,status,updatedAt:stamp(now()-ageDays*86400000)});
};

test("first request creates immutable history and private pair pointer",async()=>{
  clear();
  const first=await request();
  assert.deepEqual(first,{id:pairId,status:"pending",created:true});
  assert.equal(records().size,1);
  assert.equal(pair().currentRequestId,pairId);
  assert.equal(pair().requesterUid,SELF);
  assert.ok(records().get(first.id).createdAt.toMillis());
  const replay=await request();
  assert.deepEqual(replay,{id:pairId,status:"pending",created:false});
  assert.equal(records().size,1);
  assert.equal([...getMap("enterprise_contact_request_limits").values()][0].count,1);
});

test("reissues after cooldown get new IDs and preserve earlier history",async()=>{
  clear();
  const first=await request();
  finish(first.id,"declined");
  const original=records().get(first.id);
  const second=await request();
  assert.match(second.id,/^career_[a-f0-9]{64}$/);
  assert.notEqual(second.id,first.id);
  assert.equal(second.created,true);
  assert.equal(pair().currentRequestId,second.id);
  assert.equal(records().size,2);
  assert.strictEqual(records().get(first.id),original);
  assert.ok(records().get(second.id).createdAt.toMillis()>=original.createdAt.toMillis());
  assert.deepEqual(await request(),{id:second.id,status:"pending",created:false});
  finish(second.id,"withdrawn");
  const third=await request();
  assert.notEqual(third.id,second.id);
  assert.equal(records().size,3);
  assert.equal(pair().currentRequestId,third.id);
});

test("cooldown and corrupted or missing timestamps fail closed",async()=>{
  clear();
  const first=await request();
  finish(first.id,"revoked",1);
  await assert.rejects(request(),e=>e.code==="resource-exhausted");
  assert.equal(records().size,1);
  records().set(first.id,{...records().get(first.id),updatedAt:null});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  assert.equal(records().size,1);
});

test("legacy pending requests are adopted without duplication",async()=>{
  clear();
  records().set(pairId,{requesterUid:SELF,ownerUid:OWNER,type:"career",status:"pending",
    createdAt:stamp(now()-1000),updatedAt:stamp(now()-1000)});
  const adopted=await request();
  assert.equal(adopted.created,false);
  assert.equal(adopted.id,pairId);
  assert.equal(pair().currentRequestId,pairId);
  assert.equal(records().size,1);
});

test("legacy terminal records are preserved on first new cycle",async()=>{
  clear();
  const older={requesterUid:SELF,ownerUid:OWNER,type:"career",status:"declined",
    createdAt:stamp(now()-20*86400000),updatedAt:stamp(now()-15*86400000)};
  records().set(pairId,older);
  const updated=await request();
  assert.notEqual(updated.id,pairId);
  assert.strictEqual(records().get(pairId),older);
  assert.equal(pair().currentRequestId,updated.id);
});

test("corrupted pair reference and orphan pointers cannot create new requests",async()=>{
  clear();
  getMap(PAIRS).set(pairId,{type:"career",requesterUid:SELF,ownerUid:OWNER,currentRequestId:"career_bad"});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  getMap(PAIRS).set(pairId,{type:"career",requesterUid:SELF,ownerUid:OWNER,currentRequestId:pairId});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  assert.equal(records().size,0);
});

test("production is blocked before any request-cycle write",async()=>{
  clear();
  process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  try {await assert.rejects(request(),e=>e.code==="failed-precondition");}
  finally {process.env.GCLOUD_PROJECT="kmc-pass16-stage";}
  assert.equal(records().size,0);
});
```

---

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
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_directory_policy.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js && node --check password_recovery_policy.js && node --check password_recovery_policy.test.js && node --check specialized_contact_pagination.test.js && node --check specialized_contact_reissue.test.js",
    "test": "node --test specialized_directory_policy.test.js specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js safety.test.js password_recovery_policy.test.js specialized_contact_pagination.test.js specialized_contact_reissue.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

---

## `security/staging/firestore.rules`

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // COMPLETE, ISOLATED STAGING RULESET — NEVER merge fragments into live rules.
    // Firebase Admin SDK bypasses client rules; privileged callables must still
    // authenticate/authorize every caller and be protected by IAM/App Check.

    function signedIn() {
      return request.auth != null;
    }

    function activeProfile(profile) {
      return profile.get('accountStatus', '') == 'active'
        && profile.get('accountActivated', false) == true
        && profile.get('phoneOwnershipVerified', false) == true
        && profile.get('suspended', false) != true
        && profile.get('disabled', false) != true
        && profile.get('mobile', '') is string
        // Phone OTP activation tokens have phone_number. Later email/password
        // sessions may carry email rather than phone_number. Both are bound
        // to the same already-activated Firebase UID and server-owned profile.
        && (request.auth.token.get('phone_number', '') == '+91' + profile.get('mobile', '')
          || request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com');
    }

    function activeOwner(uid) {
      return signedIn() && request.auth.uid == uid
        && exists(/databases/$(database)/documents/users/$(uid))
        && activeProfile(get(/databases/$(database)/documents/users/$(uid)).data);
    }

    function activeMember() {
      return signedIn() && activeOwner(request.auth.uid);
    }

    function selfEditOnly() {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly([
        // Identity, consent, discovery and statistics edits need server checks.
        'bio', 'profilePhotoUrl', 'updatedAt'
      ]);
    }

    match /users/{uid} {
      // A Phone Auth UID alone is not an active community account.
      // NOTE: encrypted/PIN-protected data require a separate solution;
      // a guessed mobile-number password is still a high-risk credential.
      allow get: if activeOwner(uid);
      allow list, create, delete: if false;
      allow update: if activeOwner(uid) && selfEditOnly()
        && request.resource.data.get('bio', '') is string
        && request.resource.data.get('bio', '').size() <= 2000;

      match /specializedProfiles/{type} {
        // All specialized records are PRIVATE. Search uses a server-generated
        // allowlisted projection, not a client query of these documents.
        allow get, list: if activeOwner(uid);
        // ALL mutations are server-controlled. Profile Save, attachment
        // metadata and Matrimonial visibility use separately authorized
        // callables. Owner-only reads remain permitted.
        allow create, update, delete: if false;
      }
    }

    match /news/{id} {
      // Client queries must include whereEqualTo('status','Approved').
      // Firestore rules do not filter out pending records automatically.
      allow get, list: if activeMember() && resource.data.status == 'Approved';
      allow create, update, delete: if false;
    }

    match /feedback_tickets/{id} {
      // Server-owned identity, assignee, replies and status. A client must not
      // forge moderator routing, member details, or admin responses.
      // submitMyFeedbackV2/listMyFeedbackV2 expose only owner-approved fields.
      allow read, write: if false;
    }
    match /enterpriseMemberFeedbackLimitsV2/{uid} { allow read, write: if false; }


    // Admin SDK/Cloud Functions ONLY. Client-created submissions are NEVER
    // accepted; unauthenticated intake is restricted to the callable.
    // Server-approved opt-in leadership projections + lookup throttling state.
    // Step 11: all consent changes and appointment approvals are server-owned.
    match /enterpriseMemberPrivacyAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSpecializedMediaAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMatrimonialVisibilityAuditV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipAppointmentsV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipPublicationAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicLeadershipV2/{id} { allow read, write: if false; }
    match /enterpriseMemberDirectoryRateLimitsV2/{id} { allow read, write: if false; }
    // Step 16: poll publishing scopes, poll identities, ballots, aggregates and
    // rate budgets are server-owned. No client may enumerate vote/identity docs.
    match /enterpriseCommunityPollsV2/{pollId} {
      allow read, write: if false;
      match /votes/{uid} { allow read, write: if false; }
      match /voteShards/{shard} { allow read, write: if false; }
    }
    match /enterprisePollPublisherScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePollPublishingAuditV2/{id} { allow read, write: if false; }
    match /enterprisePollRequestLimitsV2/{uid} { allow read, write: if false; }
    match /enterpriseCensusSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusMembersV2/{id} { allow read, write: if false; }
    match /enterpriseMemberIdClaimsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusSubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusReviewAuditV2/{id} { allow read, write: if false; }
    match /enterpriseCensusActivationAuditV2/{id} { allow read, write: if false; }
    match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }
    match /enterpriseRecoveryLimitsV2/{id} { allow read, write: if false; }
    match /enterprise_specialized_directory/{id} { allow read, write: if false; }
    // Contact grants and quotas are private; only authorized callables expose them.
    match /enterprise_contact_requests/{id} { allow read, write: if false; }
    // Stable pair pointer is transaction-owned; clients never see UID links.
    match /enterprise_contact_pairs/{id} { allow read, write: if false; }
    match /enterprise_contact_request_limits/{id} { allow read, write: if false; }
    // Defensive legacy collection guard.
    match /enterprise_specialized_contact_requests/{id} { allow read, write: if false; }
    match /community_statistics_member_index_v2/{id} { allow read, write: if false; }
    match /community_statistics_rollups_v2/{id}/shards/{shard} { allow read, write: if false; }
    match /community_statistics_config_v2/{id} { allow read, write: if false; }

    // Step 20: moderated public listings, booking requests and catalogs are
    // Admin SDK-only. Only allowlisted Cloud Functions return approved fields.
    match /enterpriseCommunitySubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCommunitySubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingRateLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestLimitsV2/{id} { allow read, write: if false; }
    // Step 36: private moderation and audit documents. Legacy institution
    // collections stay closed; authorized callables serve approved projections.
    match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewAuditV2/{id} { allow read, write: if false; }
    match /masjids/{id} { allow read, write: if false; }
    match /madresas/{id} { allow read, write: if false; }
    // Step 41: reviewed Trusts are returned only by authenticated, allowlisted callables.
    match /trusts/{id} { allow read, write: if false; }
    match /registration_catalogs/{id} { allow read, write: if false; }
    match /catalogs/{id} { allow read, write: if false; }

    // Administration source is backend-only. No mobile client can self-appoint.
    match /enterpriseAdminAuthorityV2/{uid} { allow read, write: if false; }
    match /enterpriseAdminProposalsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminAuditV2/{id} { allow read, write: if false; }
    match /enterpriseAdminRequestLimitsV2/{id} { allow read, write: if false; }

    // Safety consent and check-in signals: only callable APIs perform authorization.
    // Do not expose UID pairs, emergency status, or tracking relationships through Firestore.
    match /enterpriseSafetyRelationshipsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyLimitsV2/{id} { allow read, write: if false; }

    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

---

## `security/staging/tests/offline.guard.test.cjs`

```javascript
'use strict';
// Fast static regressions; these DO NOT evaluate/compile Firebase rules.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname,'../../..');
const config = JSON.parse(fs.readFileSync(path.join(root,'firebase.staging.json'),'utf8'));
const firestore = fs.readFileSync(path.join(root,config.firestore.rules),'utf8');
const storage = fs.readFileSync(path.join(root,config.storage.rules),'utf8');
const liveConfig = JSON.parse(fs.readFileSync(path.join(root,'firebase.json'),'utf8'));

test('staging config has explicit Firestore and Storage rule paths', () => {
  assert.equal(config.firestore.rules,'security/staging/firestore.rules');
  assert.equal(config.storage.rules,'security/staging/storage.rules');
  assert.ok(!config.functions,'staging rules test config should not deploy Cloud Functions');
});
test('existing deployment config remains rules-free', () => {
  assert.ok(!liveConfig.firestore && !liveConfig.storage);
});
test('client rules have a global deny by default', () => {
  assert.match(firestore,/match \/\{document=\*\*\} \{ allow read, write: if false; \}/);
  assert.match(storage,/match \/\{allPaths=\*\*\} \{ allow read, write: if false; \}/);
});
test('privileged census collections have explicit deny rules', () => {
  for (const name of [
    'enterpriseCensusMembersV2','enterpriseCensusSubmissionsV2',
    'enterpriseMemberIdClaimsV2','enterpriseCensusReviewAuditV2',
    'enterpriseCensusActivationAuditV2','community_statistics_member_index_v2'
  ]) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('profile access requires one-time activation and verified phone', () => {
  for (const key of ['accountActivated','phoneOwnershipVerified','accountStatus','phone_number']) {
    assert.ok(firestore.includes(key),key);
  }
  assert.match(firestore,/allow list, create, delete: if false;/);
});
test('census intake files have no client allow rule', () => {
  assert.ok(storage.includes('census-intake-private'));
  assert.ok(!/match \/census-intake-private/.test(storage));
});
test('no unconditional grants', () => {
  for (const source of [firestore,storage]) {
    assert.doesNotMatch(source,/allow\s+[^;]+:\s*if\s+true\s*;/);
    assert.doesNotMatch(source,/allow\s+(?:read|write|create|delete)\s*;/);
  }
});

test('directory and lookup rate limits are private under staging rules', () => {
  for (const name of ['enterprisePublicLeadershipV2','enterpriseMemberDirectoryRateLimitsV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('own profile and media permit linked email/password login after OTP', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com'"));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.ok(storage.includes("'@kutchmuslim.com'"));
});


test('Step 11 consent, appointments and reviewer scopes are server-only', () => {
  for (const name of ['enterpriseMemberPrivacyAuditV2','enterpriseLeadershipAppointmentsV2',
    'enterpriseLeadershipReviewerScopesV2','enterpriseLeadershipPublicationAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});


test('Step 12 preference changes produce private server-owned audit records', () => {
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
  assert.doesNotMatch(firestore,/allow update: if activeOwner\(uid\) \&\&.*interestedInMarriage/);
});


test('Step 12 Profile routes preferences and dependent lookup through callables', () => {
  const file = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'), 'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'), 'utf8');
  assert.match(repo,/getHttpsCallable\("setMyQuickPreferenceV2"\)/);
  assert.match(repo,/getHttpsCallable\("lookupCommunityMemberV2"\)/);
  assert.match(file,/MemberProfileRepository\.saveQuickPreference\(/);
  assert.match(file,/MemberProfileRepository\.lookupMember\(/);
  assert.doesNotMatch(file,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(file,/whereEqualTo\("memberId", memberId\)/);
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
});

test('Step 13 server-only audit is closed by staging rules', () => {
  assert.ok(firestore.includes('match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }'));
});
test('Step 13 Profile Save All uses one callable, not a users batch', () => {
  const source = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo, /getHttpsCallable\("saveMyProfileV2"\)/);
  const save = source.split('    fun saveAll() {')[1].split('    fun setMatrimonialVisibility(')[0];
  const repoSave = repo.split('    fun saveProfile(')[1].split('    fun changeMatrimonialVisibility(')[0];
  assert.match(save,/MemberProfileRepository\.saveProfile\(/);
  assert.doesNotMatch(save,/db\.batch\(|batch\.update\(|getHttpsCallable|\.collection\(/);
  assert.doesNotMatch(repoSave,/\.collection\(|\.document\(|\.batch\(|\.update\(/);
});


test('Step 14 specialized profiles are owner-readable but never directly client-writeable', () => {
  const block = firestore.split('match /specializedProfiles/{type} {')[1].split('\n    }')[0];
  assert.match(block,/allow get, list: if activeOwner\(uid\);/);
  assert.match(block,/allow create, update, delete: if false;/);
  assert.doesNotMatch(block,/allow create, update: if activeOwner\(uid\)/);
});
test('Step 14 attachment and visibility metadata cannot bypass callables', () => {
  const profile = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const media = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedPrivateMedia.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo,/getHttpsCallable\("setMyMatrimonialVisibilityV2"\)/);
  assert.match(profile,/MemberProfileRepository\.changeMatrimonialVisibility\(/);
  assert.match(media,/getHttpsCallable\("updateMyPrivateSpecializedMediaV2"\)/);
  assert.doesNotMatch(profile,/\.document\("matrimonial"\)\.update\(/);
  assert.doesNotMatch(media,/\.collection\("specializedProfiles"\)/);
  for (const name of ['enterpriseSpecializedMediaAuditV2','enterpriseMatrimonialVisibilityAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`));
  }
});


test('Step 16 server-owned poll documents and nested votes never have client grants', () => {
  for (const name of [
    'enterpriseCommunityPollsV2', 'enterprisePollPublisherScopesV2',
    'enterprisePollPublishingAuditV2', 'enterprisePollRequestLimitsV2'
  ]) assert.ok(firestore.includes(name), name);
  assert.match(firestore,/match \/enterpriseCommunityPollsV2\/\{pollId\} \{[\s\S]*?allow read, write: if false;/);
  assert.match(firestore,/match \/votes\/\{uid\} \{ allow read, write: if false; \}/);
  assert.match(firestore,/match \/voteShards\/\{shard\} \{ allow read, write: if false; \}/);
});
test('Step 16 Poll UI delegates to a repository with private callables', () => {
  const directory = 'app/src/main/java/com/kutchmuslim/enterprise/features/polls/';
  const screen = fs.readFileSync(path.join(root, directory, 'KmcPollsScreen.kt'),'utf8');
  const repository = fs.readFileSync(path.join(root, directory, 'PollsRepository.kt'),'utf8');
  for (const action of ['listPolls','votePoll','getPollResults'])
    assert.ok(repository.includes(`getHttpsCallable("${action}")`), action);
  assert.match(screen,/PollsRepository\(/);
  assert.doesNotMatch(screen,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(repository,/\.collection\("enterpriseCommunityPollsV2"\)/);
});
test('Step 16 directory does not use removed legacy public Member projections callable', () => {
  const adapter = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/shared/PagedData.kt'),'utf8');
  assert.doesNotMatch(adapter,/getHttpsCallable\("listMemberProjections"\)/);
  const leaders = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt'),'utf8');
  assert.match(leaders,/getHttpsCallable\("listCommunityLeadershipV2"\)/);
});

// Step 17: Firebase password-login tokens may omit phone_number; phone
// sessions may omit email. Firestore supports Map.get with defaults; Storage
// instead guards optional keys with the documented Map `in` operator.
test('Step 17 optional auth claims are safe for both rule languages', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '')"));
  assert.ok(firestore.includes("request.auth.token.get('phone_number', '')"));
  assert.doesNotMatch(firestore, /request\.auth\.token\.(?:email|phone_number)\b/);
  assert.ok(storage.includes("'phone_number' in request.auth.token && request.auth.token.phone_number =="));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.doesNotMatch(storage, /request\.auth\.token\.get\(/);
});

// Step 20 static checks are NOT substitutes for Rules Emulator execution.
test('Step 20 curated service, catalog, publication and rate collections are closed', () => {
  for (const name of ['enterprisePublicListingsV2','enterprisePublicListingRateLimitsV2',
    'enterpriseAmbulanceRequestsV2','enterpriseAmbulanceRequestLimitsV2',
    'enterpriseCommunitySubmissionsV2','enterpriseCommunitySubmissionLimitsV2',
    'registration_catalogs','catalogs']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('Step 20 publication JPEGs are owner-only and size-limited', () => {
  assert.ok(storage.includes('match /community_publication_photos/{uid}/{name}'));
  assert.ok(storage.includes('jpegUnder(3 * 1024 * 1024)'));
  assert.ok(storage.includes("name.matches('draft_"));
  assert.doesNotMatch(storage,/match \/community_publication_photos\/[\s\S]*?allow read: if true;/);
});
test('Step 20 client sources do not query private collections', () => {
  const audit = require('../../../tools/audit_client_firestore_access.cjs').runAudit();
  assert.equal(audit.blockers.length,0);
  assert.equal(audit.status,'REVIEW_REQUIRED');
});

// Step 21: reviewers use a separate claim and private allowlisted scope. Both
// moderator decisions and source submissions remain server-owned.
test('Step 21 publication reviewer and audit collections stay server-only', () => {
  assert.ok(firestore.includes('match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }'));
  assert.ok(firestore.includes('match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }'));
  const source = fs.readFileSync(path.join(root, 'functions/publication_review.js'), 'utf8');
  assert.match(source, /enforceAppCheck: true/);
  assert.match(source, /activePrivacyOwner\(/);
  assert.match(source, /authorizedPublicationReviewer\(/);
  assert.match(source, /tx\.create\(newsRef/);
  assert.match(source, /tx\.create\(jobRef/);
});
test('Step 21 pending review and job phone consent are explicitly wired', () => {
  const publish = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublishScreen.kt'), 'utf8');
  const queue = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublicationReviewScreen.kt'), 'utf8');
  const updates = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/content/KmcUpdatesScreen.kt'), 'utf8');
  assert.match(publish, /payload\["contactConsent"\] = contactConsent/);
  assert.match(queue, /getHttpsCallable\("reviewCommunityPublicationV2"\)/);
  assert.match(queue, /listPendingCommunityPublicationsV2/);
  assert.match(updates, /whereEqualTo\("status", "Approved"\)/);
});

// Step 22: revoking a member must revoke Storage permissions, not only Firestore.
test('Step 22 suspended and disabled accounts are denied private Storage access', () => {
  assert.match(storage,/\('suspended' in firestore\.get\(/);
  assert.match(storage,/data\.suspended != true/);
  assert.match(storage,/\('disabled' in firestore\.get\(/);
  assert.match(storage,/data\.disabled != true/);
  const suite = fs.readFileSync(path.join(root, 'security/staging/tests/storage.rules.test.cjs'),'utf8');
  assert.match(suite,/const SUSPENDED = 'suspended-user-555'/);
  assert.match(suite,/const DISABLED = 'disabled-user-666'/);
  assert.match(suite,/\$\{state\} member loses access to existing private media/);
});

// Pass 16: immutable contact history generation state must stay backend-only.
test('Pass 16 contact pair registry is never client accessible', () => {
  assert.ok(firestore.includes('match /enterprise_contact_pairs/{id} { allow read, write: if false; }'));
  assert.ok(firestore.includes('match /enterprise_contact_requests/{id} { allow read, write: if false; }'));
});
```

---

## `tools/pass16_contact_cycles_contract.test.cjs`

```javascript
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const base = path.join(__dirname,"..");
const read = relative => fs.readFileSync(path.join(base,relative),"utf8");
const code = read("functions/specialized_contact.js");
const policy = read("functions/specialized_contact_policy.js");
const rules = read("security/staging/firestore.rules");
const pkg = JSON.parse(read("functions/package.json"));
test("each new cycle gets its own createdAt; old history cannot be overwritten",()=>{
  assert.match(code,/const nextId = cycleRequestId\(/);
  assert.match(code,/const newRef = existing \? db\.collection\(REQUESTS\)\.doc\(nextId\) : legacyRef/);
  assert.match(code,/tx\.create\(newRef, \{/);
  assert.doesNotMatch(code,/tx\.set\(ref, \{/);
  assert.match(code,/createdAt: time, updatedAt: time/);
  assert.match(code,/orderBy\("createdAt", "desc"\)/);
  assert.match(policy,/crypto\.randomUUID\(\)/);
});
test("pair state is transactional, validates ownership and safely adopts legacy requests",()=>{
  assert.match(code,/const PAIRS = "enterprise_contact_pairs"/);
  assert.match(code,/const legacyRef = db\.collection\(REQUESTS\)\.doc\(pairId\)/);
  assert.match(code,/tx\.get\(pairRef\)/);
  assert.match(code,/tx\.get\(currentRef\)/);
  assert.match(code,/existing\.requesterUid !== requesterUid/);
  assert.match(code,/tx\.create\(pairRef/);
  assert.match(code,/tx\.update\(pairRef, \{currentRequestId: newRef\.id\}\)/);
});
test("pair registry is denied to mobile clients and tested automatically",()=>{
  assert.match(rules,/match \/enterprise_contact_pairs\/\{id\} \{ allow read, write: if false; \}/);
  assert.match(pkg.scripts.test,/specialized_contact_reissue\.test\.js/);
  assert.match(pkg.scripts.check,/specialized_contact_reissue\.test\.js/);
  assert.match(code,/contactStagingAllowed\(process\.env\)/);
});
```

