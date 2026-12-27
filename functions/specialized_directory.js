"use strict";

const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldPath } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { publicSpecializedProfile } = require("./specialized_projection");
const {
  parseSpecializedDirectoryRequest, eligibleSpecializedViewer,
  publicDirectoryEntry, UID_PATTERN
} = require("./specialized_directory_policy");

const COLLECTION = "enterprise_specialized_directory";
const REGION = "asia-south1";
const KINDS = new Set(["career", "matrimonial"]);

async function refreshProjection(uid, type) {
  if (!KINDS.has(type)) return;
  const db = getFirestore();
  const target = db.collection(COLLECTION).doc(`${type}_${uid}`);
  // Always load the current documents, rather than trusting an out-of-order event.
  const memberRef = db.collection("users").doc(uid);
  const specializedRef = memberRef.collection("specializedProfiles").doc(type);
  // Transaction retries if the member revokes consent during projection.
  // This prevents an older event from restoring a revoked listing.
  await db.runTransaction(async (transaction) => {
    const member = await transaction.get(memberRef);
    const specialized = await transaction.get(specializedRef);
    const projection = publicSpecializedProfile(
      member.data(), specialized.data(), uid, type
    );
    if (projection === null) {
      transaction.delete(target);
    } else {
      transaction.set(target, projection);
    }
  });
}

exports.onEnterpriseSpecializedWritten = onDocumentWritten({
  document: "users/{uid}/specializedProfiles/{type}",
  region: REGION,
  retry: true
}, async (event) => {
  await refreshProjection(event.params.uid, event.params.type);
});

exports.onEnterpriseMemberWritten = onDocumentWritten({
  document: "users/{uid}",
  region: REGION,
  retry: true
}, async (event) => {
  await Promise.all([
    refreshProjection(event.params.uid, "career"),
    refreshProjection(event.params.uid, "matrimonial")
  ]);
});

// App-Check-protected, verified-adult directory. Never trust a cached projection
// after an owner withdraws consent or deactivates their account.
exports.listEnterpriseSpecializedProfiles = onCall({
  region: REGION,
  memory: "256MiB",
  timeoutSeconds: 30,
  maxInstances: 10,
  enforceAppCheck: true
}, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in.");
  const parsed = parseSpecializedDirectoryRequest(request.data);
  if (!parsed) throw new HttpsError("invalid-argument", "Invalid directory request.");

  const db = getFirestore();
  let authUser, viewer;
  try {
    [authUser, viewer] = await Promise.all([
      getAuth().getUser(uid), db.collection("users").doc(uid).get()
    ]);
  } catch (_) {
    throw new HttpsError("permission-denied", "Active verified membership is required.");
  }
  if (!eligibleSpecializedViewer(uid, viewer.data(), authUser)) {
    throw new HttpsError("permission-denied", "Active verified adult membership is required.");
  }

  const { type, limit, cursor } = parsed;
  const prefix = `${type}_`;
  let query = db.collection(COLLECTION)
    .orderBy(FieldPath.documentId())
    .startAt(prefix)
    .endAt(prefix + "\uf8ff");
  if (cursor) query = query.startAfter(cursor);
  const snapshot = await query.limit(limit + 1).get();
  const page = snapshot.docs.slice(0, limit);

  // Bounded canonical rechecks prevent stale projection data being returned
  // after a membership/opt-in/status change, even if a trigger is delayed.
  const valid = page.map(doc => ({ doc, ownerUid: doc.id.slice(prefix.length) }))
    .filter(row => UID_PATTERN.test(row.ownerUid));
  let members = [];
  if (valid.length) {
    const refs = valid.flatMap(({ ownerUid }) => {
      const memberRef = db.collection("users").doc(ownerUid);
      return [memberRef, memberRef.collection("specializedProfiles").doc(type)];
    });
    const [current, identityResult] = await Promise.all([
      db.getAll(...refs),
      getAuth().getUsers([...new Set(valid.map(row => row.ownerUid))].map(uid => ({uid})))
        .catch(() => ({users: []}))
    ]);
    const identityByUid = new Map(identityResult.users.map(user => [user.uid, user]));
    members = valid.map((row, index) => {
      const owner = current[index * 2]?.data();
      const specialized = current[index * 2 + 1]?.data();
      // An inactive Auth user cannot stay in Career/Matrimonial discovery while
      // the Firestore projection/trigger catches up with their revocation.
      if (!eligibleSpecializedViewer(row.ownerUid, owner, identityByUid.get(row.ownerUid))) return null;
      const freshlyProjected = publicSpecializedProfile(owner, specialized, row.ownerUid, type);
      return publicDirectoryEntry(type, freshlyProjected);
    }).filter(Boolean);
  }
  return {
    members,
    cursor: snapshot.size > limit && page.length ? page[page.length - 1].id : null
  };
});
