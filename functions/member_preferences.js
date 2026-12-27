"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const {
  parseQuickPreference, permittedQuickPreference,
  quickPreferencesStagingAllowed, quickPreferencesProductionAllowed,
  censusPreferenceSyncAllowed, CENSUS_PREFERENCES, activePrivacyOwner
} = require("./member_preferences_policy");

const receipts = require("./profile_request_receipt");
const { productionOwner } = require("./main_profile_production_policy");

const OPTIONS = {
  region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true
};

function createQuickPreferenceCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    const production = quickPreferencesProductionAllowed(process.env);
    if (!production && !quickPreferencesStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Profile preferences are not enabled.");
    }
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");

    if (!request.data || JSON.stringify(request.data).length > 2048) throw new HttpsError("invalid-argument", "Invalid preference request.");
    const {payload,receipt}=receipts.extract(request.data,uid,"preference");
    const change = parseQuickPreference(payload);
    if (!change) throw new HttpsError("invalid-argument", "Invalid preference request.");
    const authUser = await auth.getUser(uid);
    const profileRef = db.collection("users").doc(uid);
    let result;
    await db.runTransaction(async tx => {
      const snap = await tx.get(profileRef);
      const profile = snap.data();
      if (!activePrivacyOwner(uid, profile, authUser)) {
        throw new HttpsError("permission-denied", "Verified membership is required.");
      }
      const replay=await receipts.prior(tx,db,receipt,uid,profile.memberId);
      if(replay){result=replay;return;}
      const complete=()=>{result=receipts.commit(tx,db,receipt,uid,profile.memberId,{saved:true,key:change.field,value:change.value});};
      // The revision belongs to the authenticated user's snapshot, never to a
      // client-supplied UID. Recheck inside the transaction on every retry.
      if ((profile.updatedAt?.toMillis?.() ?? null) !== change.revision) {
        throw new HttpsError("aborted", "Profile was changed elsewhere. Reload and retry.");
      }
      if (!permittedQuickPreference(change, profile)) {
        throw new HttpsError("failed-precondition", "This preference is not available for your profile.");
      }
      let census = null;
      if (production) {
        const id = profile.memberId;
        const claimRef = db.collection("enterpriseMemberIdClaimsV2").doc(id);
        const v2Ref = db.collection("enterpriseCensusMembersV2").doc(id);
        const v4Ref = db.collection("enterpriseCensusMembersV4").doc(id);
        // Fetch independent ownership records concurrently within the same transaction.
        const [claimSnap, v2Snap, v4Snap] = await Promise.all([
          tx.get(claimRef), tx.get(v2Ref), tx.get(v4Ref)
        ]);
        const claim = claimSnap.data();
        const v2 = v2Snap.data();
        const v4 = v4Snap.data();
        if (!productionOwner(uid, profile, authUser, claim, v2, v4)) {
          throw new HttpsError("permission-denied", "Verified census ownership is required.");
        }
        if (CENSUS_PREFERENCES.has(change.field)) {
          if (!censusPreferenceSyncAllowed(process.env)) {
            throw new HttpsError("failed-precondition", "Directory synchronization is not enabled.");
          }
          if (![v2, v4].every(record => permittedQuickPreference(change, record))) {
            throw new HttpsError("failed-precondition", "Census eligibility requires review.");
          }
          census = {v2Ref, v4Ref, v2, v4};
        }
      }
      // Same-choice retries do not create duplicate audits. Repair only the
      // selected preference on these already verified owner's canonical records.
      const bloodChoice = change.field === "contactForBloodDonation";
      const informedBloodYes = bloodChoice && change.value === "Yes" && change.bloodPhotoDisclosureVersion === 1;
      const bloodPhotoPatch = informedBloodYes ? {
        bloodDirectoryPhotoPath: require("./profile_photo_revision").primaryPhotoPath(uid, profile),
        bloodDirectoryRegistrationPhotoPath: require("./blood_directory_policy").registrationPath(census?.v2),
        bloodDonorListingConsent: "Yes", bloodDonorPhoneConsent: "Yes", bloodDonorPhotoConsent: "Yes"
      } : bloodChoice && change.value === "No" ? {bloodDirectoryPhotoPath: null, bloodDirectoryRegistrationPhotoPath: null, bloodDonorPhotoConsent: "No"} : {};
      if (!informedBloodYes && profile[change.field] === change.value && (!census ||
          [census.v2, census.v4].every(record => record[change.field] === change.value))) { complete(); return; }
      if (census) {
        const patch = {[change.field]: change.value, ...(informedBloodYes?{bloodDonorListingConsent:"Yes",bloodDonorPhoneConsent:"Yes",bloodDonorPhotoConsent:"Yes"}:bloodChoice&&change.value==="No"?{bloodRegistrationPhotoAuthorized:false,bloodDonorPhotoConsent:"No"}:{}), updatedAt: FieldValue.serverTimestamp()};
        tx.update(census.v2Ref, patch);
        tx.update(census.v4Ref, patch);
      }
      tx.update(profileRef, {
        [change.field]: change.value,
        ...bloodPhotoPatch,
        updatedAt: FieldValue.serverTimestamp()
      });
      tx.create(db.collection("enterpriseMemberPreferenceAuditV2").doc(), {
        uid, memberId: profile.memberId, field: change.field,
        previous: profile[change.field] === "Yes" ? "Yes" : "No",
        value: change.value,
        changedAt: FieldValue.serverTimestamp()
      });
      complete();
    });
    return result;
  });
}

module.exports = { createQuickPreferenceCallable };
