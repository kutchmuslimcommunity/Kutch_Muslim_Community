"use strict";
const {HttpsError} = require("firebase-functions/v2/https");
const {FieldValue} = require("firebase-admin/firestore");
const {institutionProjection} = require("./institution_policy");
const {createHash} = require("node:crypto");

// Direct publication uses a private receipt and the existing rate budget;
// no pending submission, reviewer, or approval step is created.
async function publishInstitutionDirect({db, uid, input, typedValues, hashedId}) {
  const id = hashedId(uid, input.requestId);
  const receipt = db.collection("enterpriseInstitutionDirectReceiptsV1").doc(id);
  const budgetRef = db.collection("enterpriseInstitutionRequestLimitsV2").doc(uid);
  const target = db.collection(input.category).doc(input.institutionId || `community_${id}`);
  const digest = createHash("sha256").update(JSON.stringify(input)).digest("hex");
  await db.runTransaction(async tx => {
    const [previous, budget, record] = await Promise.all([tx.get(receipt), tx.get(budgetRef), tx.get(target)]);
    if (previous.exists) {
      if (previous.data().uid !== uid || previous.data().digest !== digest)
        throw new HttpsError("already-exists", "Conflicting save request.");
      return;
    }
    const old = record.data() || {};
    if (input.institutionId) {
      if (!record.exists || !institutionProjection(old, target.id, input.category, true))
        throw new HttpsError("not-found", "Institution is unavailable.");
      if ((old.revision || 0) !== input.baseRevision)
        throw new HttpsError("failed-precondition", "Institution changed. Refresh before editing.");
    } else if (record.exists) throw new HttpsError("already-exists", "Institution already exists.");
    const now = Date.now(), saved = budget.data() || {};
    const sameDay = Number.isSafeInteger(saved.startMs) && now >= saved.startMs && now - saved.startMs < 86400000;
    const count = sameDay ? saved.count : 0;
    if (!Number.isSafeInteger(count) || count < 0 || count >= 5)
      throw new HttpsError("resource-exhausted", "Daily institution save limit reached. Try again tomorrow.");
    const changes = {...input.values};
    const time = FieldValue.serverTimestamp();
    if (input.institutionId) {
      // Masked private values cannot be erased by a blank public editor field.
      for (const key of ["contactNo", "email"]) {
        // Shared directory edits never grant control of someone else’s private contact.
        if (old.ownerUid !== uid || changes[key] === "") delete changes[key];
      }
      const meta = {...(old.bilingualFields || {})};
      for (const key of Object.keys(changes)) if (old[key] !== changes[key]) delete meta[key];
      Object.assign(meta, input.bilingualFields || {});
      const phoneChanged = Object.hasOwn(changes, "contactNo") && changes.contactNo !== old.contactNo;
      const consentRevision = Number.isSafeInteger(old.contactConsentRevision) && old.contactConsentRevision >= 0 ? old.contactConsentRevision : 0;
      tx.update(target, {...typedValues(changes, false), bilingualFields: meta,
        ...(phoneChanged ? {publicContactConsent:false, contactConsentRevision:consentRevision + 1} : {}),
        status:"Published", revision:input.baseRevision + 1, updatedAt:time, lastEditedByUid:uid});
    } else {
      tx.create(target, {...typedValues(changes, true), bilingualFields:input.bilingualFields || {},
        status:"Published", ownerUid:uid, revision:1, publicContactConsent:false, createdAt:time, updatedAt:time});
    }
    tx.create(receipt, {uid, digest, category:input.category, institutionId:target.id, createdAt:time});
    tx.set(budgetRef, {startMs:sameDay ? saved.startMs : now, count:count+1});
  });
  return {id:target.id, status:"Published"};
}
module.exports = {publishInstitutionDirect};
