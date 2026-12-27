"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldPath} = require("firebase-admin/firestore");
const {adminStagingAllowed, authorizedAdmin, canViewAssignment,
  parseAdminList, safeAssignment} = require("./admin_desk_policy");

const AUTHORITIES = "enterpriseAdminAuthorityV2";
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
const SCAN_LIMIT = 40;

/** Read-only, server-filtered admin directory. No promotions or account writes. */
function createAdminDeskListCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    if (!adminStagingAllowed(process.env))
      throw new HttpsError("failed-precondition", "Admin Desk is disabled outside staging.");
    const args = parseAdminList(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid Admin Desk request.");
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign-in required.");
    const [authUser, profileSnap, scopeSnap] = await Promise.all([
      auth.getUser(uid).catch(() => null), db.collection("users").doc(uid).get(),
      db.collection(AUTHORITIES).doc(uid).get()
    ]);
    const viewer = scopeSnap.data();
    if (!authorizedAdmin(uid, authUser, profileSnap.data(), viewer))
      throw new HttpsError("permission-denied", "Active administrator authorization required.");

    // Sub-admins may view their own assignment, not enumerate other administrators.
    if (viewer.role === "subadmin") {
      return {scope: safeAssignment(viewer), records: args.cursor ? [] : [safeAssignment(viewer)], cursor: null};
    }

    let query = db.collection(AUTHORITIES).where("status", "==", "active");
    if (viewer.level !== "community") query = query.where("samaj", "==", viewer.samaj);
    if (["taluka", "village"].includes(viewer.level))
      query = query.where("taluka", "==", viewer.taluka);
    if (viewer.level === "village")
      query = query.where("cityVillage", "==", viewer.cityVillage);
    query = query.orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(SCAN_LIMIT).get();
    const records = [];
    let lastScanned = "";
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      lastScanned = doc.id;
      const target = doc.data();
      if (!canViewAssignment(viewer, target) || target.uid !== doc.id) continue;
      // A revoked or unverified account must not appear solely from a stale role document.
      const [otherAuth, otherProfile] = await Promise.all([
        auth.getUser(doc.id).catch(() => null), db.collection("users").doc(doc.id).get()
      ]);
      if (!authorizedAdmin(doc.id, otherAuth, otherProfile.data(), target)) continue;
      records.push(safeAssignment(target));
      if (records.length === args.limit) break;
    }
    const more = lastScanned && (scanned < snapshot.docs.length || snapshot.docs.length === SCAN_LIMIT);
    return {scope: safeAssignment(viewer), records, cursor: more ? lastScanned : null};
  });
}

module.exports = {createAdminDeskListCallable};
