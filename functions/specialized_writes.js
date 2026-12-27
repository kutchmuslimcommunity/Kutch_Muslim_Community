"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");
const { activePrivacyOwner } = require("./member_privacy_policy");
const {
  validateMediaRequest, validateVisibilityRequest, ownedSpecializedDocument,
  canPublishMatrimonial, validStoredObject, stagingSpecializedWritesAllowed
} = require("./specialized_write_policy");

const OPTIONS = { region: "asia-south1", memory: "256MiB", timeoutSeconds: 45,
  maxInstances: 10, enforceAppCheck: true };

function blockedUnlessStaging() {
  if (!stagingSpecializedWritesAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Specialized editing is not enabled.");
  }
}
function revisionOf(data) { return data?.updatedAt?.toMillis?.() ?? null; }

async function getVerifiedOwner(uid, db, auth) {
  const [account, snapshot] = await Promise.all([
    auth.getUser(uid), db.collection("users").doc(uid).get()
  ]);
  if (!activePrivacyOwner(uid, snapshot.data(), account)) {
    throw new HttpsError("permission-denied", "Verified active account required.");
  }
  return snapshot.data();
}

function createPrivateMediaCallable({ db = getFirestore(), auth = getAuth(), storage = getStorage() } = {}) {
  return onCall(OPTIONS, async request => {
    const productionCareer = request.data?.type === "career" &&
      require("./career_profile_v33_policy").careerProductionAllowed(process.env) && process.env.KMC_ENABLE_CAREER_CV_PRODUCTION === "true";
    const productionMatrimonial = request.data?.type === "matrimonial" &&
      require("./main_profile_production_policy").productionMainProfileAllowed(process.env) &&
      process.env.KMC_ENABLE_MATRIMONIAL_PROFILE_PRODUCTION === "true" && process.env.KMC_ENABLE_MATRIMONIAL_MEDIA_PRODUCTION === "true";
    if (!productionCareer && !productionMatrimonial) {
      if (request.data?.type === "matrimonial" && !stagingSpecializedWritesAllowed(process.env))
        throw new HttpsError("failed-precondition", "MATRIMONIAL_MEDIA_DISABLED");
      blockedUnlessStaging();
    }
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");
    const parsed = validateMediaRequest(request.data, uid);
    if (!parsed) throw new HttpsError("invalid-argument", "Invalid private attachment change.");
    await getVerifiedOwner(uid, db, auth);

    // Storage uploads remain owner-only under Storage rules. The Admin SDK
    // checks real objects (size and MIME) before a private Firestore pointer
    // can be committed. No download URL or download token is stored.
    const bucket = storage.bucket();
    for (const path of parsed.verifyPaths) {
      let metadata;
      try {
        [metadata] = await bucket.file(path).getMetadata();
      } catch (_) {
        throw new HttpsError("failed-precondition", "Upload the attachment before saving.");
      }
      if (!validStoredObject(metadata, parsed.careerPhotoPath ? "careerPhoto" : parsed.type)) {
        throw new HttpsError("invalid-argument", "The attachment type or size is not allowed.");
      }
    }

    const userRef = db.collection("users").doc(uid);
    const specialRef = userRef.collection("specializedProfiles").doc(parsed.type);
    let result;
    await db.runTransaction(async tx => {
      const user = await tx.get(userRef);
      const member = user.data();
      // Never trust a record read before the Storage checks: account status
      // could have changed while the upload was being verified.
      const account = await auth.getUser(uid);
      if (!activePrivacyOwner(uid, member, account)) {
        throw new HttpsError("permission-denied", "Account is no longer active.");
      }
      if (productionCareer || productionMatrimonial) {
        const id = member.memberId;
        const [claim,v2,v4] = (await Promise.all([
          tx.get(db.collection("enterpriseMemberIdClaimsV2").doc(id)),
          tx.get(db.collection("enterpriseCensusMembersV2").doc(id)),
          tx.get(db.collection("enterpriseCensusMembersV4").doc(id))])).map(s => s.data());
        if (!require("./main_profile_production_policy").productionOwner(uid, member, account, claim, v2, v4))
          throw new HttpsError("permission-denied", "Verified census ownership is required.");
      }
      const snapshot = await tx.get(specialRef);
      const previous = snapshot.data();
      if (!ownedSpecializedDocument(previous, uid, member.memberId, parsed.type)) {
        throw new HttpsError("failed-precondition", "Save your specialized profile before uploading attachments.");
      }
      if (revisionOf(previous) !== parsed.expectedRevision) {
        throw new HttpsError("aborted", "This profile changed. Reload and try again.");
      }
      if (parsed.type === "career" && member.lookingForJob !== "Yes") {
        throw new HttpsError("permission-denied", "Career profile is not enabled.");
      }
      if (parsed.type === "matrimonial" && member.interestedInMarriage !== "Yes") {
        throw new HttpsError("permission-denied", "Matrimonial profile is not enabled.");
      }
      const now = Timestamp.now();
      const changes = parsed.type === "career"
        ? (parsed.careerPhotoPath ? {careerPhotoPath:parsed.careerPhotoPath, updatedAt:now} : { cvUrl: parsed.cvUrl, updatedAt: now })
        : { photoUrls: parsed.photoUrls, status: previous.publicationMode === "ownerSaveV34" ? (previous.status || "hidden") : "draft", updatedAt: now };
      if (parsed.type === "matrimonial") {
        changes.directPhotoPaths = require("./matrimonial_direct_policy").updatedDirectPhotoPaths(previous,parsed);
        if (parsed.directPhotoDisclosureVersion === 1) changes.directPhotoUploadVersion = 1;
      }
      tx.update(specialRef, changes);
      tx.create(db.collection("enterpriseSpecializedMediaAuditV2").doc(), {
        uid, type: parsed.type, action: "attachment_metadata_changed",
        attachmentCount: parsed.verifyPaths.length, changedAt: now
      });
      result = { saved: true, status: changes.status || previous.status || "private",
        updatedAtMillis: now.toMillis() };
    });
    return result;
  });
}

function createMatrimonialVisibilityCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    blockedUnlessStaging();
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");
    const parsed = validateVisibilityRequest(request.data);
    if (!parsed) throw new HttpsError("invalid-argument", "Invalid Matrimonial visibility request.");
    await getVerifiedOwner(uid, db, auth);
    const userRef = db.collection("users").doc(uid);
    const specialRef = userRef.collection("specializedProfiles").doc("matrimonial");
    let result;
    await db.runTransaction(async tx => {
      const user = await tx.get(userRef);
      const member = user.data();
      const account = await auth.getUser(uid);
      if (!activePrivacyOwner(uid, member, account)) {
        throw new HttpsError("permission-denied", "Account is no longer active.");
      }
      const special = await tx.get(specialRef);
      const previous = special.data();
      if (!ownedSpecializedDocument(previous, uid, member.memberId, "matrimonial")) {
        throw new HttpsError("failed-precondition", "Save your Matrimonial profile first.");
      }
      if (revisionOf(previous) !== parsed.expectedRevision) {
        throw new HttpsError("aborted", "Profile changed. Reload and retry.");
      }
      if (parsed.publish && !canPublishMatrimonial(member, previous)) {
        throw new HttpsError("failed-precondition", "Review your eligibility, consent and Matrimonial details before publishing.");
      }
      const now = Timestamp.now();
      const status = parsed.publish ? "published" : "hidden";
      tx.update(specialRef, { status, updatedAt: now });
      tx.create(db.collection("enterpriseMatrimonialVisibilityAuditV2").doc(), {
        uid, action: parsed.publish ? "publish" : "hide", changedAt: now
      });
      result = { status, updatedAtMillis: now.toMillis() };
    });
    return result;
  });
}

module.exports = { createPrivateMediaCallable, createMatrimonialVisibilityCallable };
