"use strict";
const {createHash} = require("node:crypto");

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldPath, FieldValue} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {
  feedbackRequest, feedbackListRequest, ownerTicket, feedbackBudget,
  feedbackStagingAllowed
} = require("./member_feedback_policy");

const SETTINGS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true};
const TICKETS = "feedback_tickets";
const LIMITS = "enterpriseMemberFeedbackLimitsV2";

function requireStaging() {
  if (!feedbackStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Member feedback service is not enabled.");
  }
}

async function caller(request, db, auth) {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in required.");
  const uid = request.auth.uid;
  const [profileSnapshot, firebaseUser] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  const profile = profileSnapshot.data();
  if (!activePrivacyOwner(uid, profile, firebaseUser)) {
    throw new HttpsError("permission-denied", "An activated account is required.");
  }
  return {uid, profile};
}

function feedbackRequestHash(data) {
  return createHash("sha256").update(JSON.stringify([
    data.category, data.message, data.bilingualFields || {}
  ])).digest("hex");
}
function feedbackTicketId(uid, requestId) {
  const ownerTag = createHash("sha256").update(uid).digest("hex").slice(0, 32);
  return `${ownerTag}_${requestId}`;
}
function isSameFeedbackReplay(prior, uid, hash) {
  return prior?.userId === uid && prior?.requestHash === hash;
}

function createSubmitFeedbackCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    requireStaging();
    const data = feedbackRequest(request.data);
    if (!data) throw new HttpsError("invalid-argument", "Invalid feedback submission.");
    const {uid, profile} = await caller(request, db, auth);
    // A stable, owner-scoped ID prevents duplicate tickets after a timeout.
    // Legacy clients without requestId retain the existing create-only behavior.
    const ticketRef = data.requestId ? db.collection(TICKETS).doc(feedbackTicketId(uid, data.requestId)) :
      db.collection(TICKETS).doc();
    const requestHash = feedbackRequestHash(data);
    const rateRef = db.collection(LIMITS).doc(uid);
    await db.runTransaction(async transaction => {
      const [rateSnapshot, oldTicket] = await Promise.all([
        transaction.get(rateRef), transaction.get(ticketRef)]);
      if (oldTicket.exists) {
        if (!data.requestId || !isSameFeedbackReplay(oldTicket.data(), uid, requestHash)) {
          throw new HttpsError("already-exists", "Request ID already belongs to another feedback submission.");
        }
        return; // exact same ticket; no second document or quota charge
      }
      const updatedRate = feedbackBudget(rateSnapshot.data(), Date.now());
      if (!updatedRate) {
        throw new HttpsError("resource-exhausted", "Too many feedback requests. Try again tomorrow.");
      }
      transaction.create(ticketRef, {
        userId: uid,
        memberId: profile.memberId,
        name: [profile.name, profile.surname].filter(v => typeof v === "string" && v).join(" ").slice(0, 160),
        taluka: String(profile.taluka || "").slice(0, 90),
        samaj: String(profile.samaj || "").slice(0, 90),
        cityVillage: String(profile.cityVillage || "").slice(0, 90),
        category: data.category,
        requestHash,
        message: data.message,
        ...(data.bilingualFields ? {bilingualFields: data.bilingualFields} : {}),
        status: "New",
        assignedLevel: data.category === "Complaint against an admin" ? "Master" : "Sub-admin",
        replies: [],
        createdAt: FieldValue.serverTimestamp()
      });
      transaction.set(rateRef, updatedRate);
    });
    return {id: ticketRef.id, status: "New"};
  });
}

function createListMyFeedbackCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    requireStaging();
    const args = feedbackListRequest(request.data || {});
    if (!args) throw new HttpsError("invalid-argument", "Invalid ticket listing request.");
    const {uid} = await caller(request, db, auth);
    let query = db.collection(TICKETS).where("userId", "==", uid)
      .orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(args.limit + 1).get();
    const page = snapshot.docs.slice(0, args.limit);
    return {
      records: page.map(doc => ownerTicket(doc.data(), doc.id, uid)).filter(Boolean),
      cursor: snapshot.size > args.limit && page.length ? page[page.length - 1].id : null
    };
  });
}

module.exports = {createSubmitFeedbackCallable, createListMyFeedbackCallable,
  feedbackRequestHash, feedbackTicketId, isSameFeedbackReplay};
