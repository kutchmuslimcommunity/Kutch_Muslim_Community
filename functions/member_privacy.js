"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { privacyRequest, privacyStagingAllowed, activePrivacyOwner } = require("./member_privacy_policy");

const OPTIONS = { region: "asia-south1", memory: "256MiB", maxInstances: 10,
  timeoutSeconds: 30, enforceAppCheck: true };

function createMemberPrivacyCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    if (!privacyStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Privacy settings are not enabled.");
    }
    const parsed = privacyRequest(request.data);
    if (!parsed) throw new HttpsError("invalid-argument", "Invalid privacy setting.");
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");
    const authUser = await auth.getUser(uid);
    const ownerRef = db.collection("users").doc(uid);
    const owner = await ownerRef.get();
    if (!activePrivacyOwner(uid, owner.data(), authUser)) {
      throw new HttpsError("permission-denied", "Active verified membership is required.");
    }
    // Transactionally guard revocation/updates against concurrent status changes.
    // Listing callers also check consent live, so a stale projection never grants access.
    await db.runTransaction(async tx => {
      const current = await tx.get(ownerRef);
      if (!activePrivacyOwner(uid, current.data(), authUser)) {
        throw new HttpsError("permission-denied", "Member status changed.");
      }
      // Do not expose phone publicly without agreement to a public leadership listing.
      const prerequisites = {
        leadershipPhone: "leadershipPublicListingConsent",
        bloodDonorPhone: "bloodDonorListingConsent",
        professionalPhone: "professionalListingConsent"
      };
      const required = prerequisites[parsed.kind];
      if (required && parsed.value === "Yes" && current.data()[required] !== "Yes") {
        throw new HttpsError("failed-precondition", "Enable the relevant listing first.");
      }
      const change = { [parsed.field]: parsed.value,
        privacyUpdatedAt: FieldValue.serverTimestamp() };
      if (parsed.kind === "leadershipListing" && parsed.value === "No") {
        change.leadershipPublicPhoneConsent = "No";
      }
      if (parsed.kind === "bloodDonorListing" && parsed.value === "No") {
        change.bloodDonorPhoneConsent = "No";
      }
      if (parsed.kind === "professionalListing" && parsed.value === "No") {
        change.professionalPhoneConsent = "No";
      }
      tx.update(ownerRef, change);
      tx.create(db.collection("enterpriseMemberPrivacyAuditV2").doc(), {
        uid, memberId: current.data().memberId, kind: parsed.kind,
        enabled: parsed.value === "Yes", changedAt: FieldValue.serverTimestamp()
      });
    });
    return { kind: parsed.kind, enabled: parsed.value === "Yes" };
  });
}

module.exports = { createMemberPrivacyCallable };
