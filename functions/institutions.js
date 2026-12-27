"use strict";

const {createHash} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, FieldPath} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  institutionProjection, institutionDirectoryProjection, institutionReviewer, institutionStagingAllowed, institutionDirectoryReadAllowed, institutionDirectPublicationAllowed,
  parseInstitutionQueueRequest, institutionQueueReviewer, institutionQueueProjection,
  parseInstitutionHistoryRequest, institutionHistoryProjection,
  parseInstitutionContactRequest, verifiedInstitutionContact} = require("./institution_policy");

const {publishInstitutionDirect} = require("./institution_direct_publication");

const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
const SUBMISSIONS = "enterpriseInstitutionSubmissionsV2";
const AUDIT = "enterpriseInstitutionReviewAuditV2";
const REVIEWERS = "enterpriseInstitutionReviewerScopesV2";
const BUDGET = "enterpriseInstitutionRequestLimitsV2";

function gate() {
  if (!institutionStagingAllowed(process.env))
    throw new HttpsError("failed-precondition", "Institutions service is disabled outside approved staging.");
}
function directoryReadGate() {
  if (!institutionDirectoryReadAllowed(process.env)) {
    console.warn("KMC_INSTITUTION_DIRECTORY_DISABLED");
    throw new HttpsError("failed-precondition", "Institution directory is not enabled.",
      {code: "INSTITUTION_DIRECTORY_DISABLED"});
  }
}
// Read-only diagnostics: never log request payloads, identities, documents or raw errors.
function instrumentInstitutionRead(operation, handler) {
  return onCall(OPTIONS, async request => {
    let stage = "production_gate";
    const mark = value => { stage = value; };
    try {
      const result = await handler(request, mark);
      console.info(JSON.stringify({message: "KMC_INSTITUTION_LEGACY_READ_FIX", operation,
        outcome: "success", stage: "complete",
        ...(operation === "directory" ? {category: request.data.category,
          returned: result.records.length, hasMore: Boolean(result.cursor)} :
          {counts: {masjids: result.masjids, madresas: result.madresas, trusts: result.trusts}})}));
      return result;
    } catch (error) {
      const codes = new Set(["unauthenticated", "permission-denied", "failed-precondition",
        "invalid-argument", "resource-exhausted", "not-found", "unavailable", "internal",
        "deadline-exceeded", "auth/user-not-found", "auth/insufficient-permission",
        "auth/internal-error", "auth/network-request-failed"]);
      const code = codes.has(error?.code) ? error.code :
        (Number.isInteger(error?.code) && error.code >= 0 && error.code <= 16 ? error.code : "unknown");
      const project = process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT;
      console.warn(JSON.stringify({message: "KMC_INSTITUTION_LEGACY_READ_FIX", operation,
        outcome: "failure", stage, code,
        productionProject: project === "kutchmuslimcommunity-12f45",
        productionFlag: process.env.KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION === "true",
        productionProjectSetting: process.env.KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID === "kutchmuslimcommunity-12f45"}));
      throw error;
    }
  });
}
async function member(request, db, auth) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in required.");
  const [user, snapshot] = await Promise.all([auth.getUser(uid), db.collection("users").doc(uid).get()]);
  if (!activePrivacyOwner(uid, snapshot.data(), user))
    throw new HttpsError("permission-denied", "An activated account is required.");
  return {uid, user};
}
function typedValues(values, creating) {
  const out = {};
  for (const [key, value] of Object.entries(values)) {
    if (["latitude", "longitude", "capacity", "totalStudents"].includes(key)) {
      if (value === "") { if (!creating) out[key] = ""; }
      else out[key] = Number(value);
    } else out[key] = value;
  }
  return out;
}

function hashedId(uid, requestId) {
  return createHash("sha256").update(`${uid}:${requestId}`, "utf8").digest("hex");
}

/** Published and legacy production institution records; no owner UID or unverified phone. */
function createListInstitutionsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return instrumentInstitutionRead("directory", async (request, mark) => {
    directoryReadGate();
    mark("request_validation");
    const args = parseDirectoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution directory request.");
    mark("member_authorization");
    const {uid} = await member(request, db, auth);
    const direct = institutionDirectPublicationAllowed(process.env);
    mark("firestore_directory_query");
    let query = db.collection(args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    mark("directory_projection");
    const records = [];
    const privateContactCandidates = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      const row = institutionDirectoryProjection(item, doc.id, args.category, process.env);
      if (row) {
        if (direct) {
          row.canEdit = true;
          row.canEditContact = item.ownerUid === uid;
        }
        // The projection represents a historical consent flag, not current
        // phone ownership. Never return its phone until Auth is checked now.
        delete row.contactNo;
        if (item.publicContactConsent === true &&
            typeof item.ownerUid === "string" && item.ownerUid.length > 0 &&
            item.ownerUid.length <= 128 && /^[6-9]\d{9}$/.test(item.contactNo || "")) {
          privateContactCandidates.push({record: row, item});
        }
        records.push(row);
      }
      if (records.length >= args.limit) break;
    }
    // Batch lookup limits Auth round trips to one per page. Fail closed on
    // a changed/disabled/missing owner or on any identity service error.
    if (privateContactCandidates.length) {
      try {
        const owners = [...new Set(privateContactCandidates.map(x => x.item.ownerUid))];
        const identities = await auth.getUsers(owners.map(uid => ({uid})));
        const byUid = new Map(identities.users.map(user => [user.uid, user]));
        for (const {record, item} of privateContactCandidates) {
          const user = byUid.get(item.ownerUid);
          if (user && user.disabled !== true &&
              verifiedInstitutionContact(item.ownerUid, user, item)) {
            record.contactNo = item.contactNo;
          }
        }
      } catch {
        // Directory remains usable, but no private phone can escape.
        // Do not log contact details, UID or an identity-provider payload.
      }
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Count exactly the records eligible for the existing public projection. No personal fields returned. */
function createInstitutionTotalsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return instrumentInstitutionRead("totals", async (request, mark) => {
    directoryReadGate();
    mark("request_validation");
    if (!request.data || typeof request.data !== "object" || Array.isArray(request.data) || Object.keys(request.data).length)
      throw new HttpsError("invalid-argument", "Invalid institution totals request.");
    mark("member_authorization");
    await member(request, db, auth);
    mark("firestore_totals_scan");
    const categories = ["masjids", "madresas", "trusts"];
    const results = await Promise.all(categories.map(async category => {
      let cursor = "", count = 0, scanned = 0;
      while (true) {
        let query = db.collection(category).orderBy(FieldPath.documentId());
        if (cursor) query = query.startAfter(cursor);
        const snapshot = await query.limit(250).get();
        for (const doc of snapshot.docs) {
          if (++scanned > 5000) throw new HttpsError("resource-exhausted", "Institution totals require an indexed aggregate.");
          if (institutionDirectoryProjection(doc.data(), doc.id, category, process.env)) count++;
        }
        if (snapshot.size < 250) return [category, count];
        cursor = snapshot.docs[snapshot.docs.length - 1].id;
      }
    }));
    return Object.fromEntries(results);
  });
}

/** Submit *requests*, never client-owned public institution records. */
function createSubmitInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    if (institutionDirectPublicationAllowed(process.env)) {
      const input = parseInstitutionInput(request.data);
      if (!input) throw new HttpsError("invalid-argument", "Invalid institution details.");
      const {uid} = await member(request, db, auth);
      return publishInstitutionDirect({db, uid, input, typedValues, hashedId});
    }
    gate();
    const input = parseInstitutionInput(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid institution details.");
    const {uid} = await member(request, db, auth);
    const id = hashedId(uid, input.requestId);
    const ref = db.collection(SUBMISSIONS).doc(id);
    const budgetRef = db.collection(BUDGET).doc(uid);
    await db.runTransaction(async tx => {
      const pending = [tx.get(ref), tx.get(budgetRef)];
      const targetRef = input.institutionId ? db.collection(input.category).doc(input.institutionId) : null;
      if (targetRef) pending.push(tx.get(targetRef));
      const [previous, budget, target] = await Promise.all(pending);
      if (previous.exists) {
        if (previous.data().uid !== uid || previous.data().requestId !== input.requestId)
          throw new HttpsError("already-exists", "Conflicting submission.");
        return;
      }
      if (targetRef) {
        if (!target.exists || !institutionProjection(target.data(), target.id, input.category) ||
            (target.data().revision || 0) !== input.baseRevision)
          throw new HttpsError("failed-precondition", "Institution changed. Refresh before editing.");
      }
      const now = Date.now();
      const saved = budget.data() || {};
      const sameDay = Number.isSafeInteger(saved.startMs) && now >= saved.startMs && now - saved.startMs < 86400000;
      const count = sameDay ? saved.count : 0;
      if (!Number.isSafeInteger(count) || count < 0 || count >= 5)
        throw new HttpsError("resource-exhausted", "Too many submissions. Try again tomorrow.");
      const time = FieldValue.serverTimestamp();
      tx.create(ref, {uid, category: input.category, requestId: input.requestId,
        institutionId: input.institutionId || null, baseRevision: input.baseRevision ?? null,
        values: input.values, bilingualFields: input.bilingualFields,
        status: "Pending", revision: 1, createdAt: time, updatedAt: time});
      tx.set(budgetRef, {startMs: sameDay ? saved.startMs : now, count: count + 1});
    });
    return {id, status: "Pending"};
  });
}

async function verifiedReviewer(request, db, auth, item) {
  const {uid, user} = await member(request, db, auth);
  const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
  if (!institutionReviewer(uid, user, scope, item))
    throw new HttpsError("permission-denied", "Institution review permission required.");
  return {uid, user, scope};
}

/** Authenticated, scoped and bounded reviewer queue. No direct Firestore access. */
function createListPendingInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionQueueRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution queue request.");
    const {uid, user} = await member(request, db, auth);
    const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
    if (!institutionQueueReviewer(uid, user, scope))
      throw new HttpsError("permission-denied", "Institution review permission required.");

    // Indexed scope filters avoid scanning unrelated districts/institutions.
    // The authorization check below is still mandatory for every result.
    let query = db.collection(SUBMISSIONS)
      .where("status", "==", "Pending")
      .where("category", "==", args.category);
    if (scope.level === "taluka" || scope.level === "village")
      query = query.where("values.taluka", "==", scope.taluka);
    if (scope.level === "village")
      query = query.where("values.cityVillage", "==", scope.cityVillage);
    query = query.orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.status !== "Pending" || item.category !== args.category || item.uid === uid ||
          !institutionReviewer(uid, user, scope, item)) continue;
      const safe = institutionQueueProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Indexed, private member history. The caller can never select another UID. */
function createListMyInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionHistoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid history request.");
    const {uid} = await member(request, db, auth);
    let query = db.collection(SUBMISSIONS).where("uid", "==", uid)
      .where("category", "==", args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.uid !== uid || item.category !== args.category) continue;
      const safe = institutionHistoryProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Private owner-read of existing, already approved institution contact visibility. */
function createGetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution request.");
    const {uid, user} = await member(request, db, auth);
    const doc = await db.collection(args.category).doc(args.id).get();
    const item = doc.data();
    if (!doc.exists || item?.ownerUid !== uid ||
        !institutionProjection(item, doc.id, args.category))
      throw new HttpsError("permission-denied", "Institution ownership required.");
    return {publicConsent: item.publicContactConsent === true,
      verifiedContact: verifiedInstitutionContact(uid, user, item),
      hasContact: /^[6-9]\d{9}$/.test(item.contactNo || ""),
      consentRevision: Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0};
  });
}

/** Consent is independently revocable. Opt-in requires the phone actually verified in Firebase Auth. */
function createSetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data, true);
    if (!args) throw new HttpsError("invalid-argument", "Invalid consent request.");
    const {uid} = await member(request, db, auth);
    const ref = db.collection(args.category).doc(args.id);
    return db.runTransaction(async tx => {
      const doc = await tx.get(ref);
      const item = doc.data();
      const user = await auth.getUser(uid);
      const profile = await tx.get(db.collection("users").doc(uid));
      if (!doc.exists || item?.ownerUid !== uid ||
          !institutionProjection(item, doc.id, args.category) ||
          !activePrivacyOwner(uid, profile.data(), user))
        throw new HttpsError("permission-denied", "Institution ownership required.");
      const revision = Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0;
      if (revision !== args.consentRevision)
        throw new HttpsError("failed-precondition", "Consent changed. Refresh before saving.");
      if (args.publicConsent && !verifiedInstitutionContact(uid, user, item))
        throw new HttpsError("permission-denied", "Verify this exact phone number before publishing it.");
      tx.update(ref, {publicContactConsent: args.publicConsent,
        contactConsentRevision: revision + 1, updatedAt: FieldValue.serverTimestamp()});
      return {publicConsent: args.publicConsent, consentRevision: revision + 1};
    });
  });
}

/** Scoped and audited approval; reviewer cannot approve their own submission. */
function createReviewInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const action = parseReviewRequest(request.data);
    if (!action) throw new HttpsError("invalid-argument", "Invalid review decision.");
    const ref = db.collection(SUBMISSIONS).doc(action.id);
    const existing = await ref.get();
    if (!existing.exists || existing.data().status !== "Pending")
      throw new HttpsError("not-found", "Pending submission not found.");
    const {uid} = await verifiedReviewer(request, db, auth, existing.data());
    await db.runTransaction(async tx => {
      const scopeRef = db.collection(REVIEWERS).doc(uid);
      const profileRef = db.collection("users").doc(uid);
      const targetRef = existing.data().institutionId ?
        db.collection(existing.data().category).doc(existing.data().institutionId) :
        db.collection(existing.data().category).doc(`community_${action.id}`);
      const [submission, scope, profile, target] = await Promise.all([
        tx.get(ref), tx.get(scopeRef), tx.get(profileRef), tx.get(targetRef)]);
      const item = submission.data();
      const authUser = await auth.getUser(uid);
      if (!item || item.status !== "Pending" || item.revision !== action.revision ||
          !activePrivacyOwner(uid, profile.data(), authUser) ||
          !institutionReviewer(uid, authUser, scope.data(), item))
        throw new HttpsError("failed-precondition", "Submission or reviewer eligibility changed.");
      if (action.action === "approve") {
        // Re-validate the stored proposal under today's allowlist before it
        // can enter a public collection. Admin SDK bypasses Firestore rules.
        const verified = parseInstitutionInput({category: item.category,
          requestId: item.requestId, values: item.values,
          bilingualFields: item.bilingualFields,
          ...(typeof item.institutionId === "string" ?
            {institutionId: item.institutionId, baseRevision: item.baseRevision} : {})});
        if (!verified) throw new HttpsError("failed-precondition", "Stored submission failed validation.");
        if (item.institutionId) {
          if (!target.exists || !institutionProjection(target.data(), target.id, item.category) ||
              (target.data().revision || 0) !== item.baseRevision)
            throw new HttpsError("failed-precondition", "Institution was changed after submission.");
          const mergedMeta = {...(target.data().bilingualFields || {})};
          for (const field of Object.keys(item.values)) if (target.data()[field] !== item.values[field])
            delete mergedMeta[field];
          Object.assign(mergedMeta, item.bilingualFields || {});
          const changes = {...item.values};
          // The public projection masks unconsented contacts; a blank in that
          // masked editor must never erase the private original phone number.
          if (changes.contactNo === "") delete changes.contactNo;
          // A reviewer may approve a proposed phone change, but that approval
          // is NOT the owner's consent to publish the new phone. Invalidate
          // any previous public consent and its optimistic-lock revision.
          const phoneChanged = Object.hasOwn(changes, "contactNo") &&
            changes.contactNo !== target.data().contactNo;
          const consentRevision = Number.isSafeInteger(target.data().contactConsentRevision) &&
            target.data().contactConsentRevision >= 0 ? target.data().contactConsentRevision : 0;
          tx.update(targetRef, {...typedValues(changes, false), bilingualFields: mergedMeta,
            ...(phoneChanged ? {publicContactConsent: false,
              contactConsentRevision: consentRevision + 1} : {}),
            revision: item.baseRevision + 1, updatedAt: FieldValue.serverTimestamp()});
        } else {
          if (target.exists) throw new HttpsError("already-exists", "Institution already exists.");
          tx.create(targetRef, {...typedValues(item.values, true), bilingualFields: item.bilingualFields || {},
            status: "Approved", ownerUid: item.uid, revision: 1,
            publicContactConsent: false, // Require separate verification before displaying phone
            approvedByUid: uid, createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()});
        }
      }
      tx.update(ref, {status: action.action === "approve" ? "Approved" : "Rejected",
        reviewedByUid: uid, reviewedAt: FieldValue.serverTimestamp(),
        rejectReason: action.reason || null, revision: item.revision + 1});
      tx.create(db.collection(AUDIT).doc(), {submissionId: action.id, reviewerUid: uid,
        authorUid: item.uid, action: action.action, category: item.category,
        institutionId: targetRef.id, reviewedAt: FieldValue.serverTimestamp()});
    });
    return {id: action.id, status: action.action === "approve" ? "Approved" : "Rejected"};
  });
}

/**
 * Indexed, geographically bounded candidate search for Home (numeric lat/lon only).
 * No raw member, private contact or ownership fields ever leave this endpoint.
 * Requires staging index in security/staging/firestore.indexes.json, and numeric
 * coordinate backfill for historical string-coordinate masjid documents.
 */
function createListNearbyMasjidsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  const {parseNearbyRequest, geoBounds, distanceMeters} = require("./masjid_geo_policy");
  return onCall(OPTIONS, async request => {
    gate();
    const position = parseNearbyRequest(request.data);
    if (!position) throw new HttpsError("invalid-argument", "Invalid location coordinates.");
    await member(request, db, auth);
    const candidates = new Map();
    // Three bounded searches, rather than paging through every Masjid.
    for (const radiusKm of [12, 40, 150]) {
      const bounds = geoBounds(position.latitude, position.longitude, radiusKm);
      const snapshot = await db.collection("masjids")
        .where("latitude", ">=", bounds.minLat)
        .where("latitude", "<=", bounds.maxLat)
        .where("longitude", ">=", bounds.minLon)
        .where("longitude", "<=", bounds.maxLon)
        .orderBy("latitude")
        .orderBy("longitude")
        .limit(180).get();
      for (const doc of snapshot.docs) {
        const item = doc.data();
        const lat = Number(item.latitude), lon = Number(item.longitude);
        if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
        const row = institutionProjection(item, doc.id, "masjids");
        if (!row) continue;
        delete row.contactNo; // identity-verified contact is not included in Home
        const distance = distanceMeters(position.latitude, position.longitude, lat, lon);
        if (distance <= radiusKm * 1000) candidates.set(doc.id, {record: row, distance});
      }
      if (candidates.size >= 10 || (candidates.size > 0 && snapshot.size < 180)) break;
    }
    const records = [...candidates.values()].sort((a, b) => a.distance - b.distance)
      .slice(0, 20).map(({record}) => record);
    return {records};
  });
}

module.exports = {createInstitutionTotalsCallable, createListInstitutionsCallable, createListNearbyMasjidsCallable, createSubmitInstitutionChangeCallable,
  createListPendingInstitutionChangesCallable, createReviewInstitutionChangeCallable,
  createListMyInstitutionChangesCallable, createGetMyInstitutionContactConsentCallable,
  createSetMyInstitutionContactConsentCallable};
