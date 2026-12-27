"use strict";

const { createHash } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const P = require("./registration_family_lookup_policy");

const V2 = "enterpriseCensusMembersV2";
const V4 = "enterpriseCensusMembersV4";
const LIMITS = "enterpriseRegistrationFamilyLookupLimitsV1";

/**
 * Narrow registration-only lookup. It never returns private member profiles,
 * phone numbers, Aadhaar values, DOB, addresses, or Firebase UID. A family
 * reference is a spelling suggestion, never identity verification.
 * No live Firestore mutation except the bounded IP-rate counter.
 */
function createRegistrationFamilyLookupCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall({
    region: "asia-south1", enforceAppCheck: true,
    memory: "256MiB", timeoutSeconds: 30, maxInstances: 5
  }, async request => {
    if (!P.allowed(process.env)) {
      throw new HttpsError("failed-precondition", "Family registration lookup is not enabled.");
    }
    const input = request.data || {};
    const { memberId, registrantMemberId, relation } = input;
    if (Object.keys(input).sort().join(",") !== "memberId,registrantMemberId,relation" ||
        !P.MEMBER_ID.test(memberId || "") || memberId === "10527658" ||
        !P.MEMBER_ID.test(registrantMemberId || "") || memberId === registrantMemberId ||
        !P.RELATIONS.has(relation)) {
      throw new HttpsError("invalid-argument", "Invalid family lookup request.");
    }
    const ip = request.rawRequest?.ip;
    if (typeof ip !== "string" || ip.length > 120 || ip.length < 3) {
      throw new HttpsError("resource-exhausted", "Lookup is temporarily unavailable.");
    }
    const key = createHash("sha256").update(`${process.env.KMC_CENSUS_RATE_SALT}:${ip}`).digest("hex");
    await db.runTransaction(async tx => {
      const ref = db.collection(LIMITS).doc(key);
      const before = await tx.get(ref);
      const now = Date.now();
      const next = P.lookupBudgetDecision(before.data(), now);
      if (!next) throw new HttpsError("resource-exhausted", "Too many lookups. Try again later.");
      tx.set(ref, { ...next, expiresAt: Timestamp.fromMillis(next.windowStartMs + 900000) });
    });

    const [registered, fieldwise] = await Promise.all([
      db.collection(V2).doc(memberId).get(),
      db.collection(V4).doc(memberId).get()
    ]);
    if (registered.exists && registered.data()?.status === "approved") {
      const member = P.fromRegistered(memberId, registered.data(), fieldwise.data());
      if (!member) return { member: null, reason: "not-found" };
      if (!P.compatible(member, relation)) {
        throw new HttpsError("failed-precondition", "The registered member's gender does not match this relationship.");
      }
      return { member }; // Works for activated AND census-only accounts.
    }

    // Legacy activated members without a V2 census projection: verify ownership.
    const legacy = await db.collection("users").where("memberId", "==", memberId).limit(2).get();
    if (legacy.docs.length === 1) {
      const record = legacy.docs[0].data();
      if (record?.accountActivated === true && record.phoneOwnershipVerified === true &&
          record?.memberId === memberId &&
          (!record.uid || record.uid === legacy.docs[0].id) &&
          !record.disabled && !record.deleted && record.accountStatus === "active") {
        const account = await auth.getUser(legacy.docs[0].id).catch(() => null);
        if (account && !account.disabled && account.phoneNumber === `+91${record.mobile}`) {
          const member = P.fromRegistered(memberId, { ...record, status: "approved" }, null, "activated");
          if (member) {
            if (!P.compatible(member, relation)) {
              throw new HttpsError("failed-precondition", "The member's gender does not match this relationship.");
            }
            return { member };
          }
        }
      }
    }

    // In other registered families: father/mother/husband/wife references.
    // A reference-only entry is explicitly NOT a registered/verified identity.
    const queries = await Promise.all(Object.entries(P.RELATION_FIELDS).map(async ([role, spec]) => ({
      role, results: await db.collection(V2).where(spec.id, "==", memberId).limit(4).get()
    })));
    if (queries.some(q => q.results.docs.length >= 4)) {
      return { member: null, reason: "conflicting-references" };
    }
    const refs = [];
    for (const { role, results } of queries) {
      for (const doc of results.docs) {
        const source = doc.data();
        if (source.status !== "approved") continue;
        const sourceV4 = await db.collection(V4).doc(doc.id).get();
        const hint = P.fromFamilyReference(memberId, source, sourceV4.data(), role);
        if (hint) refs.push(hint);
      }
    }

    // V4 dependent records can also mention a person with no personal census record.
    const owners = await db.collection(V4)
      .where("dependentMemberIds", "array-contains", memberId).limit(4).get();
    if (owners.docs.length >= 4) return { member: null, reason: "conflicting-references" };
    for (const owner of owners.docs) {
      if (owner.data()?.status !== "approved") continue;
      const snap = await db.collection(V4).doc(owner.id).collection("dependents").doc(memberId).get();
      if (snap.exists) {
        const hint = P.fromDependentReference(memberId, snap.data());
        if (hint) refs.push(hint);
      }
    }

    const result = P.consolidate(refs);
    if (result.member && !P.compatible(result.member, relation)) {
      throw new HttpsError("failed-precondition", "Referenced gender does not match this relationship.");
    }
    return result;
  });
}

module.exports = { createRegistrationFamilyLookupCallable };
