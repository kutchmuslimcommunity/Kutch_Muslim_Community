"use strict";
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore} = require("firebase-admin/firestore");

const {CATEGORIES, publicOption, stagingAllowed} = require("./registration_catalog_directory_policy");
function createListRegistrationCatalogCallable({db = getFirestore()} = {}) {
  return onCall({region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
    maxInstances: 5, enforceAppCheck: true}, async request => {
    if (!stagingAllowed(process.env)) throw new HttpsError("failed-precondition", "Catalog is not enabled.");
    if (request.data && (typeof request.data !== "object" || Array.isArray(request.data) || Object.keys(request.data).length)) {
      throw new HttpsError("invalid-argument", "Catalog request takes no parameters.");
    }
    const result = [];
    const approved = await db.collection("registration_catalogs")
      .where("active", "==", true).limit(500).get();
    for (const doc of approved.docs) {
      const d = doc.data();
      const p = publicOption(d.category, d, doc.id);
      if (p) result.push(p);
    }
    for (const category of CATEGORIES) {
      const legacy = await db.collection("catalogs").doc(category).get();
      const values = legacy.data()?.options;
      if (!Array.isArray(values)) continue;
      for (const v of values.slice(0, 350)) {
        const p = publicOption(category, v, v?.id || v?.labelEn, true);
        if (p) result.push(p);
      }
    }
    const unique = new Map();
    for (const p of result) {
      const key = `${p.category}|${p.scope.toLowerCase()}|${p.en.normalize("NFKC").toLowerCase()}`;
      if (!unique.has(key)) unique.set(key, p);
    }
    return {options: [...unique.values()].slice(0, 700)};
  });
}
module.exports = {createListRegistrationCatalogCallable};
