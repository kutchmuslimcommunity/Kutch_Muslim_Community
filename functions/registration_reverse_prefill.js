"use strict";

const { createHash } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { allowed, lookupBudgetDecision } = require("./registration_family_lookup_policy");
const P = require("./registration_reverse_prefill_policy");

/**
 * Minimal reverse lookup for a person who has not registered independently.
 * Requires their ID AND name from the new registration draft. Never returns
 * private contact/identity information. An inferred link requires review.
 */
function createRegistrationReversePrefillCallable({ db = getFirestore() } = {}) {
  return onCall({ region: "asia-south1", enforceAppCheck: true, memory: "256MiB",
    timeoutSeconds: 30, maxInstances: 5 }, async request => {
    if (!allowed(process.env) || process.env.KMC_ENABLE_REGISTRATION_REVERSE_PREFILL_V1 !== "true")
      throw new HttpsError("failed-precondition", "Registration family suggestions are disabled.");
    const { memberId, givenName, surname } = request.data || {};
    if (Object.keys(request.data || {}).sort().join(",") !== "givenName,memberId,surname" ||
        !P.validId(memberId) || memberId === "10527658" ||
        typeof givenName !== "string" || givenName.trim().length < 2 || givenName.length > 100 ||
        typeof surname !== "string" || surname.length > 100) {
      throw new HttpsError("invalid-argument", "Enter an 8-digit Member ID and your name first.");
    }
    const ip = request.rawRequest?.ip;
    if (typeof ip !== "string" || ip.length < 3 || ip.length > 120)
      throw new HttpsError("resource-exhausted", "Lookup temporarily unavailable.");
    const hash = createHash("sha256").update(`${process.env.KMC_CENSUS_RATE_SALT}:reverse:${ip}`).digest("hex");
    await db.runTransaction(async tx => {
      const ref = db.collection("enterpriseRegistrationReverseLookupLimitsV1").doc(hash);
      const previous = await tx.get(ref);
      const next = lookupBudgetDecision(previous.data(), Date.now());
      if (!next) throw new HttpsError("resource-exhausted", "Too many lookups. Try again later.");
      tx.set(ref, { ...next, expiresAt: Timestamp.fromMillis(next.windowStartMs + 900000) });
    });

    const [registered, fieldwise] = await Promise.all([
      db.collection("enterpriseCensusMembersV2").doc(memberId).get(),
      db.collection("enterpriseCensusMembersV4").doc(memberId).get()
    ]);
    if (registered.exists || fieldwise.exists) return { found: false, reason: "already-registered" };

    const fields = ["fatherAadhaar", "motherAadhaar", "husbandAadhaar", "wifeAadhaar"];
    const [direct, legacyDirect, owners] = await Promise.all([
      Promise.all(fields.map(field => db.collection("enterpriseCensusMembersV2")
        .where(field, "==", memberId).limit(5).get())),
      Promise.all(fields.map(field => db.collection("users")
        .where(field, "==", memberId).limit(5).get())),
      db.collection("enterpriseCensusMembersV4")
        .where("dependentMemberIds", "array-contains", memberId).limit(5).get()
    ]);
    if (owners.docs.length >= 5 || [...direct, ...legacyDirect].some(s => s.docs.length >= 5))
      return { found: false, reason: "conflicting-references" };

    const candidates = [];
    const roles = ["father", "mother", "husband", "wife"];
    const seen = new Set();
    // Prefer canonical V2 records. Legacy users qualify only when an activated
    // phone-verified profile independently recorded the relationship.
    for (const group of [direct, legacyDirect]) group.forEach((snap, i) => snap.docs.forEach(doc => {
      const source = doc.data();
      const key = `${source.memberId}|${roles[i]}`;
      if (seen.has(key)) return;
      const hint = P.fromOwner(source, memberId, roles[i]);
      if (hint) { seen.add(key); candidates.push(hint); }
    }));
    for (const owner of owners.docs) {
      const data = owner.data();
      const dependent = await owner.ref.collection("dependents").doc(memberId).get();
      if (!dependent.exists) continue;
      const hint = P.fromDependent(data, dependent.data(), memberId);
      if (hint) candidates.push(hint);
    }
    return P.reconcile(candidates, givenName, surname);
  });
}
module.exports = { createRegistrationReversePrefillCallable };
