"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { getFirestore, FieldValue, FieldPath } = require("firebase-admin/firestore");
const {
  SCHEMA_VERSION, METRIC_KEYS, memberMetrics, dimensionsOf,
  nextBirthdayDate, rollupKey, shardFor, parseFilters, deltaFor, sanitizeStats,
  indiaDate
} = require("./community_statistics_policy");

const { memberForStatistics, statsIndexId } = require("./community_statistics_sources");

const REGION = "asia-south1";
const USER = "users";
const CENSUS = "enterpriseCensusMembersV2";
const INDEX = "community_statistics_member_index_v2";
const ROLLUPS = "community_statistics_rollups_v2";
const SETTINGS = "community_statistics_config_v2";

/**
 * Exactly-once contribution across retries, edits, deletion and out-of-order events.
 * Transaction reads CURRENT user data, not event.after, and diffs the saved projection.
 * Each change modifies a bounded 16 filter combinations on a stable hashed shard.
 */
async function syncMemberStatistics(uid, now = new Date(), database = getFirestore(), source = "users") {
  if (!uid || !/^[A-Za-z0-9_-]{1,128}$/.test(uid)) throw new Error("Invalid source ID");
  const indexId = statsIndexId(source, uid);
  const userRef = database.collection(source === "census" ? CENSUS : USER).doc(uid);
  const memberRef = database.collection(INDEX).doc(indexId);
  const shard = String(shardFor(indexId)).padStart(2, "0");

  return database.runTransaction(async (tx) => {
    const userSnap = await tx.get(userRef);
    const oldSnap = await tx.get(memberRef);
    const previous = oldSnap.exists ? oldSnap.data() : null;
    if (previous && previous.version !== SCHEMA_VERSION) {
      throw new Error("Unexpected statistics projection version. Require a controlled rebuild.");
    }
    const data = userSnap.exists ? userSnap.data() : null;
    const metrics = memberMetrics(memberForStatistics(source, data), now);
    const next = metrics ? {
      version: SCHEMA_VERSION,
      dimensions: dimensionsOf(data),
      metrics,
      nextReviewDate: nextBirthdayDate(data.dob, now),
      ...(source === "census" ? {source: "census", sourceId: uid} : {})
    } : null;
    const comparable = snapshot => snapshot && ({
      version: snapshot.version,
      dimensions: snapshot.dimensions,
      metrics: snapshot.metrics,
      nextReviewDate: snapshot.nextReviewDate || null
    });
    const unchanged = JSON.stringify(comparable(previous)) === JSON.stringify(comparable(next));
    if (unchanged || (!previous && !next)) return false;

    for (const [rollup, changes] of deltaFor(previous, next)) {
      const updates = {};
      for (const [key, change] of Object.entries(changes)) {
        updates[key] = FieldValue.increment(change);
      }
      tx.set(database.collection(ROLLUPS).doc(rollup).collection("shards").doc(shard), updates, {merge:true});
    }
    if (next) tx.set(memberRef, {...next, updatedAt: FieldValue.serverTimestamp()});
    else tx.delete(memberRef);
    return true;
  }, {maxAttempts: 5});
}

exports.onCommunityMemberStatisticsChangedV2 = onDocumentWritten({
  document: "users/{uid}", region: REGION, retry: true,
  memory: "256MiB", maxInstances: 20
}, async (event) => {
  await syncMemberStatistics(event.params.uid);
});

// Approved census members are counted even if they never create an Auth account.
exports.onCensusMemberStatisticsChangedV2 = onDocumentWritten({
  document: "enterpriseCensusMembersV2/{memberId}", region: REGION, retry: true,
  memory: "256MiB", maxInstances: 20
}, async (event) => {
  await syncMemberStatistics(event.params.memberId, new Date(), getFirestore(), "census");
});

/**
 * Ages change even if a member never edits their record. A 15-min scheduler
 * recalculates projections whose next birthday has passed (India local date).
 * The indexed query is bounded. Backlog remains eligible for the next run.
 */
exports.refreshCommunityAgeStatisticsV2 = onSchedule({
  schedule: "every 15 minutes", timeZone: "Asia/Kolkata",
  region: REGION, memory: "512MiB", timeoutSeconds: 540, maxInstances: 1,
  retryCount: 1
}, async () => {
  const db = getFirestore();
  const date = indiaDate();
  const today = `${date.year}-${String(date.month).padStart(2, "0")}-${String(date.day).padStart(2, "0")}`;
  const batch = await db.collection(INDEX)
    .where("nextReviewDate", "<=", today)
    .orderBy("nextReviewDate")
    .limit(500).get();
  const pending = [...batch.docs];
  // Bounded concurrency keeps writes and transaction contention controlled.
  const workers = Array.from({length: 6}, async () => {
    while (pending.length) {
      const doc = pending.pop();
      if (doc) {
        const source = doc.get("source") === "census" ? "census" : "users";
        const sourceId = source === "census" ? doc.get("sourceId") : doc.id;
        if (typeof sourceId !== "string") throw Error("Missing index source identity");
        await syncMemberStatistics(sourceId, new Date(), db, source);
      }
    }
  });
  await Promise.all(workers);
});

/**
 * NEW callable name avoids overwriting the deployed Flutter getCommunityStatistics.
 * All filters are normalized on server; returns exact accumulated active-member
 * counts only once the one-time backfill has explicitly marked schema ready.
 */
exports.getCommunityStatisticsV2 = onCall({
  region: REGION, memory: "256MiB", timeoutSeconds: 30, maxInstances: 30,
  // This version is staging-only until App Check and role migration are tested.
  enforceAppCheck: true
}, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in to view community statistics.");
  const db = getFirestore();
  const member = await db.collection(USER).doc(uid).get();
  const viewer = member.exists ? member.data() : null;
  // A predictable initial mobile password must not reveal statistics or private
  // information before the backend has verified first-login phone ownership.
  if (!viewer || viewer.accountActivated !== true ||
      viewer.phoneOwnershipVerified !== true || viewer.accountStatus !== "active" ||
      !memberMetrics(viewer)) {
    throw new HttpsError("permission-denied", "Your account is not eligible to access statistics.");
  }
  const state = await db.collection(SETTINGS).doc("state").get();
  if (!state.exists || state.get("ready") !== true || state.get("version") !== SCHEMA_VERSION) {
    throw new HttpsError("failed-precondition", "Community statistics are being prepared. Please try again later.");
  }
  let filters;
  try { filters = parseFilters(request.data); }
  catch (error) { throw new HttpsError("invalid-argument", error.message); }

  const rollup = rollupKey(filters);
  const shards = await db.collection(ROLLUPS).doc(rollup).collection("shards").get();
  const merged = Object.fromEntries(METRIC_KEYS.map((key) => [key, 0]));
  for (const shard of shards.docs) {
    const data = shard.data();
    for (const metric of METRIC_KEYS) {
      const n = data[metric];
      if (typeof n === "number" && Number.isSafeInteger(n)) merged[metric] += n;
    }
  }
  const shown = sanitizeStats(merged);
  return {
    version: SCHEMA_VERSION,
    ready: true,
    source: "server-aggregated-approved-members",
    asOf: new Date().toISOString(),
    filters,
    // Legacy keys kept for Flutter-schema compatibility in native UI.
    total: shown.total,
    poor: shown.lowReportedIncome, // UI explicitly calls it "low reported income".
    unemployed: shown.unemployed,
    uneducated: shown.uneducated,
    islamicEducation: shown.islamicEducation,
    unmarriedWidowDivorced: shown.unmarriedWidowDivorced,
    disabled: shown.disabled,
    details: shown,
    privacyThreshold: 25,
    description: "Self-reported member records; not an official census or certified poverty estimate."
  };
});

