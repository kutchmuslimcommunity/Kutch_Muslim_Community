"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldPath, Timestamp } = require("firebase-admin/firestore");
const {
  MEMBER_ID, DOC_ID, activeRequester, optedInMember,
  publicLeadership, cleanDirectoryFilter, directoryStagingAllowed,
  lookupBudgetDecision
} = require("./member_directory_policy");

const { effectivePublicLeadership } = require("./member_privacy_policy");

const REGION = "asia-south1";
const REGISTRY = "enterpriseCensusMembersV2";
const CLAIMS = "enterpriseMemberIdClaimsV2";
const LEADERSHIP = "enterprisePublicLeadershipV2";
const LIMITS = "enterpriseMemberDirectoryRateLimitsV2";
const WINDOW_MS = 15 * 60 * 1000;
const SETTINGS = {
  region: REGION, memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true
};

function enabled() {
  if (!directoryStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Directory is not enabled.");
  }
}

async function verifiedCaller(request, db, auth) {
  const uid = request.auth?.uid;
  if (typeof uid !== "string" || !uid) {
    throw new HttpsError("unauthenticated", "Sign in to use this feature.");
  }
  const [profile, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  if (!activeRequester(uid, profile.data(), user)) {
    throw new HttpsError("permission-denied", "Active verified membership is required.");
  }
  return uid;
}

// Bounded authenticated lookups. Never return a census member's identity
// simply because a caller knows the Aadhaar-derived Member ID.
async function consumeLookupBudget(db, uid) {
  const ref = db.collection(LIMITS).doc(uid);
  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    const before = snap.data() || {};
    const now = Date.now();
    const next = lookupBudgetDecision(before, now, WINDOW_MS);
    if (!next) {
      throw new HttpsError("resource-exhausted", "Lookup limit reached. Try again later.");
    }
    tx.set(ref, {
      count: next.count, windowStartMs: next.windowStartMs,
      expireAt: Timestamp.fromMillis(next.windowStartMs + WINDOW_MS)
    });
  });
}

function createMemberReferenceLookupCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(SETTINGS, async request => {
    enabled();
    const data = request.data || {};
    const memberId = data.memberId;
    if (Object.keys(data).length !== 1 || typeof memberId !== "string" ||
        !MEMBER_ID.test(memberId) || memberId === "10527658") {
      throw new HttpsError("invalid-argument", "Invalid Member ID.");
    }
    const uid = await verifiedCaller(request, db, auth);
    await consumeLookupBudget(db, uid);
    const registryRef = db.collection(REGISTRY).doc(memberId);
    const claimRef = db.collection(CLAIMS).doc(memberId);
    const [registrySnap, claimSnap] = await Promise.all([registryRef.get(), claimRef.get()]);
    const registry = registrySnap.data();
    const claim = claimSnap.data();
    // Do not query or reveal legacy users: first reconcile them into the
    // reviewed canonical Member ID registry and obtain explicit consent.
    const targetUid = registry?.uid;
    if (typeof targetUid !== "string" || !DOC_ID.test(targetUid) ||
        claim?.uid !== targetUid) {
      throw new HttpsError("not-found", "Member details are not available.");
    }
    const [target, targetAuth] = await Promise.all([
      db.collection("users").doc(targetUid).get(),
      auth.getUser(targetUid).catch(() => null)
    ]);
    // A stale census/profile record must never expose a Firebase-disabled user
    // or a phone number no longer verified by its owner.
    const result = activeRequester(targetUid, target.data(), targetAuth) ?
      optedInMember(memberId, registry, target.data(), claim) : null;
    if (!result) {
      throw new HttpsError("not-found", "Member details are not available.");
    }
    return { member: result };
  });
}

function createLeadershipDirectoryCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(SETTINGS, async request => {
    enabled();
    const data = request.data || {};
    if (Object.keys(data).some(key => !["limit", "cursor", "samaj", "taluka"].includes(key))) {
      throw new HttpsError("invalid-argument", "Invalid directory request.");
    }
    const limit = data.limit == null ? 20 : Number(data.limit);
    const cursor = data.cursor == null ? "" : data.cursor;
    let samaj, taluka;
    try {
      samaj = cleanDirectoryFilter(data.samaj);
      taluka = cleanDirectoryFilter(data.taluka);
    } catch (_) {
      throw new HttpsError("invalid-argument", "Invalid directory filter.");
    }
    if (!Number.isSafeInteger(limit) || limit < 1 || limit > 25 ||
        typeof cursor !== "string" || (cursor && !DOC_ID.test(cursor))) {
      throw new HttpsError("invalid-argument", "Invalid directory pagination.");
    }
    const requesterUid = await verifiedCaller(request, db, auth);
    await consumeLookupBudget(db, requesterUid);
    let query = db.collection(LEADERSHIP);
    if (samaj) query = query.where("samaj", "==", samaj);
    if (taluka) query = query.where("taluka", "==", taluka);
    query = query.orderBy(FieldPath.documentId());
    if (cursor) query = query.startAfter(cursor);
    // Bounded over-fetch allows exclusions without doing a full collection scan.
    const fetchCount = Math.min(50, limit * 2);
    const snapshot = await query.limit(fetchCount).get();
    const members = [];
    let lastScanned = null;
    // A member may withdraw listing or phone consent after a projection is
    // published. Recheck the canonical profile on every directory response.
    // Never return a projection without the current consent and active status.
    const verified = await Promise.all(snapshot.docs.map(async doc => {
      const projected = doc.data();
      const memberUid = projected.memberUid;
      if (typeof memberUid !== "string" || !DOC_ID.test(memberUid)) return null;
      const [owner, ownerAuth] = await Promise.all([
        db.collection("users").doc(memberUid).get(),
        auth.getUser(memberUid).catch(() => null)
      ]);
      if (!activeRequester(memberUid, owner.data(), ownerAuth)) return null;
      return publicLeadership(effectivePublicLeadership(projected, owner.data()), doc.id);
    }));
    for (let i = 0; i < snapshot.docs.length; i++) {
      lastScanned = snapshot.docs[i].id;
      if (verified[i]) members.push(verified[i]);
      if (members.length >= limit) break;
    }
    const scannedAll = snapshot.empty || lastScanned === snapshot.docs[snapshot.docs.length - 1].id;
    const mayHaveMore = !scannedAll || snapshot.size === fetchCount;
    return { members, cursor: mayHaveMore ? lastScanned : null };
  });
}

module.exports = { createMemberReferenceLookupCallable, createLeadershipDirectoryCallable };
