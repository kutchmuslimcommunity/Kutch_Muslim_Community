
"use strict";

const { onCall, HttpsError } =
  require("firebase-functions/v2/https");

const { getAuth } =
  require("firebase-admin/auth");

const { getFirestore } =
  require("firebase-admin/firestore");

const {id, familyStagingAllowed} = require("./family_tree_policy");
const {discoverFamilyComponent} = require("./family_tree_discovery");
const REGION = "asia-south1";

const REGISTRY =
  "enterpriseCensusMembersV2";

const PEOPLE = "users";

async function findOwner(
  db,
  uid
) {
  const profile = await db.collection(
    PEOPLE
  ).doc(uid).get();

  if (
    profile.exists &&
    id(profile.data()?.memberId)
  ) {
    // The activated users/{uid} projection can omit newer, separate
    // dependent name/surname fields. Read canonical census data when its
    // UID matches; fall back to the legacy profile otherwise.
    const memberId = profile.data().memberId;
    const census = await db.collection(REGISTRY).doc(memberId).get();
    if (census.exists && census.data()?.uid === uid) {
      return census.data();
    }
    return profile.data();
  }

  const registry = await db.collection(
    REGISTRY
  )
    .where("uid", "==", uid)
    .limit(2)
    .get();

  return registry.size === 1
    ? registry.docs[0].data()
    : null;
}

function ownerIdentityMatches(
  authUser,
  owner
) {
  if (
    !authUser ||
    authUser.disabled ||
    !owner ||
    !id(owner.memberId)
  ) {
    return false;
  }

  if (
    owner.uid &&
    owner.uid !== authUser.uid
  ) {
    return false;
  }

  const verifiedPhone =
    !!authUser.phoneNumber &&
    authUser.phoneNumber ===
      `+91${owner.mobile}`;

  const linkedEmail =
    authUser.email ===
      `${owner.memberId}@kutchmuslim.com`;

  const founderClaim =
    owner.memberId === "10527658" &&
    (
      authUser.customClaims?.founder ===
        true ||
      authUser.customClaims?.masterAdmin ===
        true
    );

  return verifiedPhone ||
    linkedEmail ||
    founderClaim;
}

const FIELD_REGISTRY = "enterpriseCensusMembersV4";

async function findRelative(db, memberId) {
  // V2 is the compatibility shadow for existing family / dependent maps.
  const census = await db.collection(REGISTRY).doc(memberId).get();
  if (census.exists) return census.data();

  // Older/partially reconciled records may only exist in field-wise V4.
  const v4 = await db.collection(FIELD_REGISTRY).doc(memberId).get();
  if (v4.exists) {
    const profile = v4.data();
    const dependents = await v4.ref.collection("dependents").limit(40).get();
    const rows = dependents.docs.map(doc => doc.data()).filter(row => id(row.memberId));
    return {
      ...profile,
      __familyDependentsTruncated: dependents.size >= 40,
      dependentsPendingMemberIds: rows.map(row => row.memberId),
      dependentRelationsById: Object.fromEntries(rows.map(row => [row.memberId, row.relationship])),
      dependentGivenNamesById: Object.fromEntries(rows.map(row => [row.memberId, row.givenName])),
      dependentSurnamesById: Object.fromEntries(rows.map(row => [row.memberId, row.surname]))
    };
  }

  const legacy = await db.collection(PEOPLE)
    .where("memberId", "==", memberId).limit(2).get();
  return legacy.size === 1 ? legacy.docs[0].data() : null;
}

async function reverseConnections(db, memberId) {
  // All of these are equality/array indexed Firestore queries. Never scan a
  // collection or inspect unrelated private fields. Per-query result limits
  // avoid uncontrolled reads even when thousands of relatives share one ID.
  const fields = ["fatherAadhaar", "motherAadhaar", "husbandAadhaar", "wifeAadhaar"];
  const arrays = ["dependentsPendingMemberIds", "dependentMemberIds", "children", "siblings"];
  const tasks = [];
  for (const collection of [REGISTRY, FIELD_REGISTRY, PEOPLE]) {
    for (const field of fields) tasks.push(
      db.collection(collection).where(field, "==", memberId).limit(40).get());
    for (const field of arrays) tasks.push(
      db.collection(collection).where(field, "array-contains", memberId).limit(40).get());
  }
  const matches = await Promise.all(tasks);
  const incomplete = matches.some(snapshot => snapshot.size >= 40);
  const ids = new Set();
  for (const snapshot of matches) {
    for (const doc of snapshot.docs) {
      const candidate = id(doc.data()?.memberId);
      if (candidate && candidate !== memberId) ids.add(candidate);
    }
  }
  return {ids: [...ids], incomplete};
}

function createMyFamilyTreeCallable({
  db = getFirestore(),
  auth = getAuth()
} = {}) {
  return onCall(
    {
      region: REGION,
      enforceAppCheck: true,
      maxInstances: 10,
      timeoutSeconds: 120,
      memory: "512MiB"
    },
    async request => {
      if (
        !familyStagingAllowed(
          process.env
        )
      ) {
        throw new HttpsError(
          "failed-precondition",
          "Family Tree is not enabled."
        );
      }

      if (
        request.data &&
        (
          typeof request.data !==
            "object" ||
          Array.isArray(request.data) ||
          Object.keys(
            request.data
          ).length > 0
        )
      ) {
        throw new HttpsError(
          "invalid-argument",
          "Unexpected Family Tree request."
        );
      }

      const uid = request.auth?.uid;

      if (!uid) {
        throw new HttpsError(
          "unauthenticated",
          "Sign in to view your Family Tree."
        );
      }

      const [
        authUser,
        owner
      ] = await Promise.all([
        auth.getUser(uid),
        findOwner(db, uid)
      ]);

      if (
        !ownerIdentityMatches(
          authUser,
          owner
        )
      ) {
        throw new HttpsError(
          "permission-denied",
          "Member identity is not linked to this account."
        );
      }

      const result = await discoverFamilyComponent({
        root: owner,
        findRelative: memberId => findRelative(db, memberId),
        reverseConnections: memberId => reverseConnections(db, memberId)
      });
      if (!result) throw new HttpsError(
        "failed-precondition", "Family information is unavailable.");
      return result;
    }
  );
}

module.exports = {
  createMyFamilyTreeCallable,
  ownerIdentityMatches,
  findRelative
};
