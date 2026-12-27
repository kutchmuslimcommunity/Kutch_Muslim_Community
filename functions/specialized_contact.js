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
    .filter(p => safePhotoPath(ownerUid, p)).slice(0, 6);
  const primary = member.showPhotoInMatrimonial === "Yes"
    ? [require("./profile_photo_revision").primaryPhotoPath(ownerUid,member)].filter(Boolean) : [];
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
