"use strict";
const {createHash} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldPath, FieldValue} = require("firebase-admin/firestore");
const {getStorage} = require("firebase-admin/storage");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {KINDS, ID, KEYS, parseSubmission, publicOwnerSubmission, validDeathIdentityEdit, publicationBudgetDecision, stagingAllowed, productionAllowed} = require("./community_publication_policy");
const {validForApproval, newsProjection, jobProjection} = require("./publication_review_policy");
const {redactPublicText} = require("./publication_bilingual_policy");
const journal = require("./publication_sync_journal");
const directJob = item => item?.kind === "job" && item.status === "Approved" && item.publicationMode === "direct";
const ownerEditable = item => item?.status === "Pending" || directJob(item);
const COLLECTION = "enterpriseCommunitySubmissionsV2";
const SETTINGS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true};
function gate() {
  if (!stagingAllowed(process.env) && !productionAllowed(process.env)) throw new HttpsError("failed-precondition", "Publication is not enabled.");
}
async function caller(request, db, auth) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
  if (request.data?.expectedOwnerUid !== undefined && request.data.expectedOwnerUid !== uid)
    throw new HttpsError("permission-denied", "Publication account changed.");
  const [profile, user] = await Promise.all([db.collection("users").doc(uid).get(), auth.getUser(uid)]);
  if (!activePrivacyOwner(uid, profile.data(), user)) throw new HttpsError("permission-denied", "Active member required.");
  return {uid, profile: profile.data()};
}
// Canonical payload hash keeps retries independent of object key order.
function canonical(value) {
  if (Array.isArray(value)) return value.map(canonical);
  if (value && typeof value === "object") return Object.fromEntries(Object.keys(value).sort().map(k => [k, canonical(value[k])]));
  return value;
}
const digest = value => createHash("sha256").update(value).digest("hex");
function createSubmitPublicationCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const data = parseSubmission(request.data);
    if (!data) throw new HttpsError("invalid-argument", "Invalid submission.");
    const {uid, profile} = await caller(request, db, auth);
    if (data.kind === "death" && data.values.aadhaar === profile.memberId) {
      throw new HttpsError("failed-precondition", "You cannot submit your own death notice.");
    }
    // Deterministic death ID prevents simultaneous duplicate notices; a review
    // is still required to validate the claimed identity and death.
    const ref = data.id ? db.collection(COLLECTION).doc(data.id) :
      data.kind === "death" ? db.collection(COLLECTION).doc(`death_${data.values.aadhaar}`) :
      db.collection(COLLECTION).doc();
    const receipt = data.requestId ? db.collection("enterpriseCommunitySubmissionReceiptsV2")
      .doc(digest(uid + ":" + data.requestId)) : null;
    const fingerprint = receipt ? digest(JSON.stringify(canonical({kind:data.kind, values:data.values,
      bilingualFields:data.bilingualFields, contactConsent:data.contactConsent}))) : null;
    const result = await db.runTransaction(async tx => {
      if (receipt) {
        const seen = (await tx.get(receipt)).data();
        if (seen) {
          if (seen.uid !== uid || seen.fingerprint !== fingerprint) throw new HttpsError("failed-precondition", "Submission request was reused with different data.");
          const prior = await tx.get(db.collection(COLLECTION).doc(seen.submissionId));
          if (!prior.exists || prior.data().uid !== uid)
            throw new HttpsError("failed-precondition", "Previous submission is no longer pending. Refresh your publications.");
          return {id: seen.submissionId, status: prior.data().status, attachmentConfirmed: prior.data().attachmentRequestId === data.requestId && prior.data().imagePath === `community_publication_photos/${uid}/draft_${seen.submissionId}.jpg`};
        }
      }
      const rateRef = db.collection("enterpriseCommunitySubmissionLimitsV2").doc(uid);
      // Firestore transaction reads must precede writes.
      const [before, budget] = await Promise.all([tx.get(ref), tx.get(rateRef)]);
      const nextBudget = data.id ? null : publicationBudgetDecision(budget.data(), Date.now());
      if (!data.id && !nextBudget) {
        throw new HttpsError("resource-exhausted", "Submission limit reached for today.");
      }
      if (data.id) {
        const old = before.data();
        if (!validDeathIdentityEdit(ref.id, data.kind, data.values.aadhaar, old)) {
          throw new HttpsError("failed-precondition", "Death identity cannot be changed in an existing notice.");
        }
        if (!old || old.uid !== uid || old.kind !== data.kind || !ownerEditable(old) || old.revision !== data.revision) {
          throw new HttpsError("failed-precondition", "Submission was changed or is not editable.");
        }
      } else if (before.exists) {
        throw new HttpsError("already-exists", "A submission already exists for this notice.");
      }
      const change = await journal.reserve(tx,db,uid,data.kind);
      const fields = Object.fromEntries(KEYS.map(k => [k, data.values[k]]).filter(([,v]) => v !== undefined));
      const update = {uid, memberId: profile.memberId, kind: data.kind,
        taluka: String(profile.taluka || "").slice(0, 90),
        samaj: String(profile.samaj || "").slice(0, 90),
        cityVillage: String(profile.cityVillage || "").slice(0, 90),
        contactConsent: data.contactConsent,
        status: data.kind === "job" ? "Approved" : "Pending", revision: (before.data()?.revision || 0) + 1,
        updatedAt: FieldValue.serverTimestamp(), ...fields, bilingualFields: data.bilingualFields};
      if (data.kind === "job") {
        // Owner publication, not reviewer approval. The existing reader contract
        // still uses Approved/approved=true to distinguish visible listings.
        if (!validForApproval(update, {})) throw new HttpsError("invalid-argument", "Invalid job details.");
        update.publicationMode = "direct";
        const news = newsProjection(update);
        const job = jobProjection(update);
        // All public free-text fields use the existing identifier redaction policy.
        for (const key of ["company", "location", "type", "salary", "qualification"]) {
          job[key] = redactPublicText(job[key]);
        }
        if (!job.title || !job.company || !job.location) throw new HttpsError("invalid-argument", "Invalid public job details.");
        const newsRef = db.collection("news").doc(`community_${ref.id}`);
        const jobRef = db.collection("enterprisePublicListingsV2").doc(`publication_${ref.id}`);
        const [oldNews, oldJob] = await Promise.all([tx.get(newsRef), tx.get(jobRef)]);
        if (directJob(before.data())) {
          if (!oldNews.exists || !oldJob.exists || oldNews.data().submissionId !== ref.id || oldJob.data().submissionId !== ref.id)
            throw new HttpsError("failed-precondition", "Published job requires reconciliation.");
          tx.set(newsRef, {...news, timestamp: FieldValue.serverTimestamp(), submissionId: ref.id});
          tx.set(jobRef, {...job, approvedAt: FieldValue.serverTimestamp(), submissionId: ref.id});
        } else {
          if (oldNews.exists || oldJob.exists) throw new HttpsError("failed-precondition", "Job listing already exists.");
          tx.create(newsRef, {...news, timestamp: FieldValue.serverTimestamp(), submissionId: ref.id});
          tx.create(jobRef, {...job, approvedAt: FieldValue.serverTimestamp(), submissionId: ref.id});
        }
      }
      if (before.exists) tx.update(ref, update);
      else tx.create(ref, {...update, createdAt: FieldValue.serverTimestamp()});
      if (nextBudget) tx.set(rateRef, nextBudget);
      if (receipt) tx.create(receipt, {uid, fingerprint, submissionId: ref.id, createdAt: FieldValue.serverTimestamp()});
      journal.append(tx,change,ref.id,{...before.data(),...update});
      return {id: ref.id, status: update.status, attachmentConfirmed:false};
    });
    return {...result, ...(data.kind === "job" ? {} : {photoPath: `community_publication_photos/${uid}/draft_${result.id}.jpg`})};
  });
}
function createListMySubmissionsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const args = request.data || {};
    if (args.syncMode !== undefined) {
      if (Object.keys(args).some(k => !["kind","syncMode","after","limit","expectedOwnerUid"].includes(k)) || !KINDS.has(args.kind) ||
          !["head","delta"].includes(args.syncMode) || (args.syncMode === "head" && (args.after !== undefined || args.limit !== undefined)) ||
          (args.syncMode === "delta" && (!journal.validSequence(args.after) || !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 25)))
        throw new HttpsError("invalid-argument","Invalid publication sync request.");
      const {uid} = await caller(request,db,auth);
      if (process.env.KMC_ENABLE_PUBLICATION_DELTAS_V1 !== "true") return {available:false};
      const head = await journal.head(db,uid,args.kind);
      if (args.syncMode === "head") return {available:true,head};
      if (args.after > head) throw new HttpsError("failed-precondition","Publication sync cursor invalid.");
      const page = await journal.delta(db,uid,args.kind,args.after,args.limit,FieldPath);
      if (!page.more && page.cursor < head) throw new HttpsError("failed-precondition","Publication journal incomplete.");
      return {available:true,...page};
    }
    if (Object.keys(args).some(k => !["kind", "cursor", "limit", "expectedOwnerUid"].includes(k)) ||
        !KINDS.has(args.kind) ||
        (args.cursor && (typeof args.cursor !== "string" || !ID.test(args.cursor))) ||
        !Number.isSafeInteger(args.limit) || args.limit < 1 || args.limit > 25) {
      throw new HttpsError("invalid-argument", "Invalid submission listing.");
    }
    const {uid} = await caller(request, db, auth);
    let q = db.collection(COLLECTION).where("uid", "==", uid).where("kind", "==", args.kind)
      .orderBy(FieldPath.documentId());
    if (args.cursor) q = q.startAfter(args.cursor);
    const snap = await q.limit(args.limit + 1).get();
    const page = snap.docs.slice(0, args.limit);
    return {records: page.map(doc => publicOwnerSubmission(doc.data(), doc.id)).filter(Boolean),
      cursor: snap.size > args.limit && page.length ? page[page.length - 1].id : null};
  });
}
function createRemovePublicationCallable({db = getFirestore(), auth = getAuth(), storage = getStorage()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    if (!request.data || Object.keys(request.data).some(k => !["id", "expectedOwnerUid"].includes(k)) || !ID.test(request.data.id || "")) {
      throw new HttpsError("invalid-argument", "Invalid submission ID.");
    }
    const {uid} = await caller(request, db, auth);
    const ref = db.collection(COLLECTION).doc(request.data.id);
    let image = null;
    await db.runTransaction(async tx => {
      const before = await tx.get(ref);
      const old = before.data();
      if (!old || old.uid !== uid || !ownerEditable(old)) {
        throw new HttpsError("permission-denied", "Submission cannot be deleted.");
      }
      const change = await journal.reserve(tx,db,uid,old.kind);
      if (directJob(old)) {
        const newsRef = db.collection("news").doc(`community_${ref.id}`);
        const jobRef = db.collection("enterprisePublicListingsV2").doc(`publication_${ref.id}`);
        const [news, job] = await Promise.all([tx.get(newsRef), tx.get(jobRef)]);
        if ((news.exists && news.data().submissionId !== ref.id) || (job.exists && job.data().submissionId !== ref.id))
          throw new HttpsError("failed-precondition", "Published job requires reconciliation.");
        tx.delete(newsRef);
        tx.delete(jobRef);
      }
      image = old.imagePath;
      tx.delete(ref);
      journal.append(tx,change,ref.id,null);
    });
    if (typeof image === "string" && image === `community_publication_photos/${uid}/draft_${ref.id}.jpg`) {
      try { await storage.bucket().file(image).delete({ignoreNotFound: true}); } catch (_) { /* retention cleanup */ }
    }
    return {deleted: true};
  });
}
function createAttachPublicationPhotoCallable({db = getFirestore(), auth = getAuth(), storage = getStorage()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    if (!request.data || Object.keys(request.data).some(k => !["id", "expectedOwnerUid", "attachmentRequestId"].includes(k)) || !ID.test(request.data.id || "")) {
      throw new HttpsError("invalid-argument", "Invalid submission ID.");
    }
    const {uid} = await caller(request, db, auth);
    const id = request.data.id;
    const attachmentRequestId = request.data.attachmentRequestId;
    if (attachmentRequestId !== undefined && (typeof attachmentRequestId !== "string" || !/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(attachmentRequestId))) {
      throw new HttpsError("invalid-argument", "Invalid attachment request ID.");
    }
    const path = `community_publication_photos/${uid}/draft_${id}.jpg`;
    const [metadata] = await storage.bucket().file(path).getMetadata();
    if (metadata.contentType !== "image/jpeg" || Number(metadata.size) > 3 * 1024 * 1024) {
      throw new HttpsError("invalid-argument", "Photo must be a JPEG smaller than 3 MB.");
    }
    const ref = db.collection(COLLECTION).doc(id);
    await db.runTransaction(async tx => {
      const before = await tx.get(ref);
      if (attachmentRequestId && before.exists && before.data().uid === uid && before.data().imagePath === path &&
          before.data().attachmentRequestId === attachmentRequestId) return;
      if (!before.exists || before.data().uid !== uid || before.data().status !== "Pending") {
        throw new HttpsError("permission-denied", "Submission not editable.");
      }
      const change = await journal.reserve(tx,db,uid,before.data().kind);
      const update = {imagePath:path,...(attachmentRequestId ? {attachmentRequestId} : {}), revision:before.data().revision+1,updatedAt:FieldValue.serverTimestamp()};
      tx.update(ref,update);
      journal.append(tx,change,id,{...before.data(),...update});
    });
    return {attached: true};
  });
}
module.exports = {createSubmitPublicationCallable, createListMySubmissionsCallable,
  createRemovePublicationCallable, createAttachPublicationPhotoCallable};
