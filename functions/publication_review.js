"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldValue, FieldPath} = require("firebase-admin/firestore");
const {KINDS} = require("./community_publication_policy");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parseReviewRequest, parseQueueRequest, authorizedPublicationReviewer,
  isPendingReview, validForApproval, newsProjection, jobProjection, queueProjection,
  reviewStagingAllowed, reviewProductionAllowed} = require("./publication_review_policy");

const journal = require("./publication_sync_journal");
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
const SUBMISSIONS = "enterpriseCommunitySubmissionsV2";
const REVIEWERS = "enterprisePublicationReviewerScopesV2";
const AUDIT = "enterprisePublicationReviewAuditV2";
const PUBLIC_JOBS = "enterprisePublicListingsV2";
const REGISTRY = "enterpriseCensusMembersV2";

function gate() {
  if (!reviewStagingAllowed(process.env) && !reviewProductionAllowed(process.env))
    throw new HttpsError("failed-precondition", "Publication review is unavailable.");
}
async function reviewer(request, db, auth, item, queue = false) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Reviewer sign-in required.");
  const [user, scope, member] = await Promise.all([auth.getUser(uid),
    db.collection(REVIEWERS).doc(uid).get(), db.collection("users").doc(uid).get()]);
  const candidate = queue ? {...item, taluka: scope.data()?.taluka || "",
    cityVillage: scope.data()?.cityVillage || ""} : item;
  if (!activePrivacyOwner(uid, member.data(), user) ||
      !authorizedPublicationReviewer(uid, user, scope.data(), candidate))
    throw new HttpsError("permission-denied", "Publication review is not authorized.");
  return {uid, user, scope: scope.data()};
}

function createListPendingPublicationsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseQueueRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid review queue request.");
    const {uid, user, scope} = await reviewer(request, db, auth, {kind: args.kind}, true);
    let query = db.collection(SUBMISSIONS).where("status", "==", "Pending")
      .where("kind", "==", args.kind).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    // Bounded scans: never fetch the whole private submission collection.
    const snapshot = await query.limit(50).get();
    const result = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned += 1;
      if (doc.data().uid === uid) continue; // No self-approval or self-review.
      if (!authorizedPublicationReviewer(uid, user, scope, doc.data())) continue;
      const projected = queueProjection(doc.data(), doc.id);
      if (projected) result.push(projected);
      if (result.length === args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 50;
    return {records: result,
      cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

function createReviewPublicationCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const input = parseReviewRequest(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid publication review request.");
    const ref = db.collection(SUBMISSIONS).doc(input.id);
    const original = await ref.get();
    if (!original.exists || !KINDS.has(original.data().kind))
      throw new HttpsError("not-found", "Submission unavailable.");
    const {uid} = await reviewer(request, db, auth, original.data());
    await db.runTransaction(async tx => {
      const reviewerRef = db.collection(REVIEWERS).doc(uid);
      const [submissionSnap, scopeSnap, memberSnap] = await Promise.all([
        tx.get(ref), tx.get(reviewerRef), tx.get(db.collection("users").doc(uid))]);
      const item = submissionSnap.data();
      const freshUser = await auth.getUser(uid);
      if (!activePrivacyOwner(uid, memberSnap.data(), freshUser) ||
          !authorizedPublicationReviewer(uid, freshUser, scopeSnap.data(), item || {}) ||
          !isPendingReview(item, uid, input))
        throw new HttpsError("failed-precondition", "Submission changed or review permission expired.");
      if (input.action === "approve" && !validForApproval(item, input))
        throw new HttpsError("failed-precondition", "Submission must be verified before approval.");
      // A separately verified death must update the *canonical census record*.
      // Its Firestore onWrite trigger then subtracts the deceased member from
      // Community Population and every demographic rollup. Do not delete the
      // record: Family Tree and historic notices still reference this identity.
      let deceasedRegistryRef = null;
      let deceasedProfileRef = null;
      let deceasedPreviouslyRecorded = false;
      let deceasedProfileNeedsUpdate = false;
      let recordedDeathDate = null;
      if (input.action === "approve" && item.kind === "death") {
        // Production death approval is a separate release decision: it mutates real census identities.
        if (reviewProductionAllowed(process.env)) throw new HttpsError("failed-precondition", "Production death approval requires census reconciliation validation.");
        deceasedRegistryRef = db.collection(REGISTRY).doc(item.aadhaar);
        const censusSnap = await tx.get(deceasedRegistryRef);
        const census = censusSnap.exists ? censusSnap.data() : null;
        if (!census || census.memberId !== item.aadhaar || census.status !== "approved") {
          throw new HttpsError("failed-precondition", "Verified deceased member record unavailable.");
        }
        // If the person has activated the app, update their linked profile as
        // well. Never update a profile on a mismatched or unverified UID link.
        if (typeof census.uid === "string" && census.uid.length > 0) {
          deceasedProfileRef = db.collection("users").doc(census.uid);
          const profileSnap = await tx.get(deceasedProfileRef);
          const profile = profileSnap.exists ? profileSnap.data() : null;
          if (!profile || profile.censusMemberId !== item.aadhaar || profile.uid !== census.uid) {
            throw new HttpsError("failed-precondition", "Registered member identity requires reconciliation.");
          }
          deceasedProfileNeedsUpdate = profile.isAlive !== false;
        }
        deceasedPreviouslyRecorded = census.isAlive === false;
        recordedDeathDate = deceasedPreviouslyRecorded && typeof census.deathDate === "string" && census.deathDate
          ? census.deathDate : item.date;
      }
      const change = await journal.reserve(tx,db,item.uid,item.kind);
      const at = FieldValue.serverTimestamp();
      if (deceasedRegistryRef && !deceasedPreviouslyRecorded) {
        const deathRecord = {
          isAlive: false, deathDate: item.date,
          deathNoticeSubmissionId: input.id, deathVerifiedByUid: uid,
          deathRecordedAt: at, updatedAt: at
        };
        tx.update(deceasedRegistryRef, deathRecord);
      }
      if (deceasedProfileRef && deceasedProfileNeedsUpdate) {
        // Do not overwrite the previously recorded census death date on retry.
        tx.update(deceasedProfileRef, {
          isAlive: false, deathDate: recordedDeathDate, deathRecordedAt: at,
          deathNoticeSubmissionId: input.id, updatedAt: at
        });
      }
      const status = input.action === "approve" ? "Approved" : "Rejected";
      if (status === "Approved") {
        const newsRef = db.collection("news").doc(`community_${input.id}`);
        // Immutable IDs ensure that a retried review cannot create duplicate news.
        tx.create(newsRef, {...newsProjection(item), timestamp: at, submissionId: input.id});
        if (item.kind === "job") {
          const jobRef = db.collection(PUBLIC_JOBS).doc(`publication_${input.id}`);
          tx.create(jobRef, {...jobProjection(item), approvedAt: at, submissionId: input.id});
        }
      }
      const reviewUpdate = {status,reviewedByUid:uid,reviewedAt:at,
        rejectReason:status === "Rejected" ? input.reason : null,revision:item.revision+1,updatedAt:at};
      tx.update(ref,reviewUpdate);
      journal.append(tx,change,input.id,{...item,...reviewUpdate});
      tx.create(db.collection(AUDIT).doc(), {submissionId: input.id,
        action: input.action, reviewerUid: uid, authorUid: item.uid,
        kind: item.kind, revision: item.revision, at,
        deathIdentityConfirmed: item.kind === "death" && status === "Approved"});
    });
    return {id: input.id, status: input.action === "approve" ? "Approved" : "Rejected"};
  });
}

module.exports = {createListPendingPublicationsCallable, createReviewPublicationCallable};
