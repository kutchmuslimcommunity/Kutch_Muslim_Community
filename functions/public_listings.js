"use strict";
const {createHash} = require("node:crypto");

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldPath, FieldValue} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parsePageRequest, publicListing, matchesFilters, bookingPayload, pageBudgetDecision, stagingAllowed} = require("./public_listing_policy");

const SETTINGS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true};
const COLLECTION = "enterprisePublicListingsV2";

async function caller(request, db, auth) {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in required.");
  const uid = request.auth.uid;
  const [profile, firebaseUser] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  if (!activePrivacyOwner(uid, profile.data(), firebaseUser)) {
    throw new HttpsError("permission-denied", "An active verified member account is required.");
  }
  return uid;
}

function gate() {
  if (!stagingAllowed(process.env)) throw new HttpsError("failed-precondition", "Directory is not enabled.");
}

async function consumePageBudget(db, uid) {
  const ref = db.collection("enterprisePublicListingRateLimitsV2").doc(uid);
  await db.runTransaction(async tx => {
    const before = await tx.get(ref);
    const next = pageBudgetDecision(before.data(), Date.now());
    if (!next) throw new HttpsError("resource-exhausted", "Too many directory requests. Try later.");
    tx.set(ref, next);
  });
}

function createListPublicListingsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const parsed = parsePageRequest(request.data);
    if (!parsed) throw new HttpsError("invalid-argument", "Invalid directory request.");
    const uid = await caller(request, db, auth);
    await consumePageBudget(db, uid);
    let query = db.collection(COLLECTION).where("category", "==", parsed.category)
      .orderBy(FieldPath.documentId());
    if (parsed.cursor) query = query.startAfter(parsed.cursor);
    // Deliberately bounded scan; cursor advances even when an item loses consent.
    const snapshot = await query.limit(50).get();
    const accepted = [];
    const ownerRefs = new Map();
    const ownerIds = [...new Set(snapshot.docs.map(d => d.data().ownerUid).filter(uid =>
      typeof uid === "string" && /^[A-Za-z0-9_-]{8,128}$/.test(uid)))];
    // Only person-owned listings need identity checks. Organization-owned
    // ambulance and job listings have their own approval rules.
    const personal = new Set(["blood", "doctor", "lawyer", "legal"]);
    if (personal.has(parsed.category) && ownerIds.length) {
      // A disabled Firebase identity must not remain publicly discoverable
      // even if its previously approved Firestore projection is still active.
      const identities = await auth.getUsers(ownerIds.map(uid => ({uid})))
        .catch(() => ({users: []}));
      const byUid = new Map(identities.users.map(user => [user.uid, user]));
      await Promise.all(ownerIds.map(async ownerUid => {
        const doc = await db.collection("users").doc(ownerUid).get();
        const current = doc.data();
        if (activePrivacyOwner(ownerUid, current, byUid.get(ownerUid))) {
          ownerRefs.set(ownerUid, current);
        }
      }));
    }
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const data = doc.data();
      const record = publicListing(data, doc.id, parsed.category, ownerRefs.get(data.ownerUid));
      if (record && matchesFilters(record, parsed.filters)) accepted.push(record);
      if (accepted.length >= parsed.limit) break;
    }
    const last = scanned ? snapshot.docs[scanned - 1].id : null;
    const hasMore = scanned < snapshot.docs.length || snapshot.size === 50;
    return {records: accepted, cursor: hasMore ? last : null};
  });
}

// An idempotency UUID is bound to one exact booking intent. Replaying it with
// changed patient, destination, date or translation cannot return false success.
function ambulanceRequestHash(input) {
  const canonical = [input.serviceId, input.patientName, input.mobile,
    input.pickupLocation, input.dropLocation, input.requiredDateTime,
    input.notes, input.bilingualFields || {}];
  return createHash("sha256").update(JSON.stringify(canonical)).digest("hex");
}

function createAmbulanceBookingCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const input = bookingPayload(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid ambulance request.");
    const uid = await caller(request, db, auth);
    const listing = await db.collection(COLLECTION).doc(input.serviceId).get();
    const approved = publicListing(listing.data(), listing.id, "ambulance");
    if (!approved) throw new HttpsError("not-found", "Ambulance service is not available.");
    const ref = db.collection("enterpriseAmbulanceRequestsV2").doc(`${uid}_${input.requestId}`);
    const requestHash = ambulanceRequestHash(input);
    const limitRef = db.collection("enterpriseAmbulanceRequestLimitsV2").doc(uid);
    await db.runTransaction(async tx => {
      // Re-evaluate the provider inside the transaction so its approval or
      // consent cannot be revoked between initial check and booking commit.
      const [prior, rate, currentListing] = await Promise.all([
        tx.get(ref), tx.get(limitRef), tx.get(db.collection(COLLECTION).doc(input.serviceId))]);
      if (prior.exists) {
        if (prior.data()?.uid !== uid || prior.data()?.requestHash !== requestHash) {
          throw new HttpsError("already-exists", "Request ID belongs to different booking details.");
        }
        return; // exact same intent is safe to retry without consuming quota
      }
      if (!publicListing(currentListing.data(), currentListing.id, "ambulance")) {
        throw new HttpsError("failed-precondition", "Ambulance service is no longer available.");
      }
      const now = Date.now();
      const before = rate.data() || {};
      const sameHour = Number.isFinite(before.startMs) && now >= before.startMs && now - before.startMs < 3600000;
      const count = sameHour ? Number(before.count || 0) : 0;
      if (!Number.isSafeInteger(count) || count >= 3) {
        throw new HttpsError("resource-exhausted", "Too many booking requests. Try later.");
      }
      tx.create(ref, {uid, serviceId: input.serviceId, requestHash, patientName: input.patientName,
        mobile: input.mobile, pickupLocation: input.pickupLocation,
        dropLocation: input.dropLocation, requiredDateTime: input.requiredDateTime,
        notes: input.notes,
        ...(input.bilingualFields ? {bilingualFields: input.bilingualFields} : {}),
        status: "Pending", createdAt: FieldValue.serverTimestamp()});
      tx.set(limitRef, {startMs: sameHour ? before.startMs : now, count: count + 1});
    });
    return {requestId: input.requestId, status: "Pending"};
  });
}

module.exports = {createListPublicListingsCallable, createAmbulanceBookingCallable,
  ambulanceRequestHash};
