"use strict";

/**
 * STAGING ONLY until deployed triggers, access rules and legacy Member IDs
 * are reconciled. Backfills BOTH legacy users and approved census records.
 *
 * GOOGLE_CLOUD_PROJECT=your-staging-project node backfill_community_statistics_v2.js \
 *   --confirm-project=your-staging-project
 * To resume: --start-after=users:LAST_UID or --start-after=census:LAST_MEMBER_ID
 * A limited or resumed pass deliberately does NOT turn readiness on.
 */
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, FieldPath, FieldValue } = require("firebase-admin/firestore");
const { memberMetrics, dimensionsOf, deltaFor, shardFor,
  nextBirthdayDate, SCHEMA_VERSION } = require("./community_statistics_policy");
const { memberForStatistics, statsIndexId } = require("./community_statistics_sources");

const args = Object.fromEntries(process.argv.slice(2).map(text => {
  const [key, ...value] = text.replace(/^--/, "").split("=");
  return [key, value.length ? value.join("=") : "true"];
}));
const project = process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT || "";
if (!project || args["confirm-project"] !== project) {
  console.error("Pass --confirm-project equal to GOOGLE_CLOUD_PROJECT.");
  process.exit(2);
}
const limit = args.limit ? Number(args.limit) : Number.POSITIVE_INFINITY;
if (!(limit > 0 && (Number.isSafeInteger(limit) || limit === Infinity))) throw Error("Invalid --limit");
const cursor = args["start-after"] || "";
if (cursor && !/^(users|census):[A-Za-z0-9_-]{1,128}$/.test(cursor)) {
  throw Error("Use --start-after=users:UID or --start-after=census:MEMBER_ID");
}
if (!getApps().length) initializeApp({projectId: project});
const db = getFirestore();
const STATE = db.collection("community_statistics_config_v2").doc("state");
const SOURCES = [
  {kind: "users", collection: "users"},
  {kind: "census", collection: "enterpriseCensusMembersV2"}
];

async function sync(kind, id) {
  const key = statsIndexId(kind, id);
  const sourceRef = db.collection(kind === "census" ? "enterpriseCensusMembersV2" : "users").doc(id);
  const index = db.collection("community_statistics_member_index_v2").doc(key);
  const shard = String(shardFor(key)).padStart(2, "0");
  await db.runTransaction(async tx => {
    const source = await tx.get(sourceRef);
    const old = await tx.get(index);
    const previous = old.exists ? old.data() : null;
    if (previous && previous.version !== SCHEMA_VERSION) {
      throw Error("Incompatible statistics projection version. Controlled rebuild required.");
    }
    const data = source.exists ? source.data() : null;
    const metrics = memberMetrics(memberForStatistics(kind, data));
    const next = metrics ? {
      version: SCHEMA_VERSION, dimensions: dimensionsOf(data), metrics,
      nextReviewDate: nextBirthdayDate(data.dob),
      ...(kind === "census" ? {source:"census",sourceId:id} : {})
    } : null;
    const comparable = previous && {
      version:previous.version,dimensions:previous.dimensions,metrics:previous.metrics,
      nextReviewDate:previous.nextReviewDate || null
    };
    const nextComparable = next && {
      version:next.version,dimensions:next.dimensions,metrics:next.metrics,
      nextReviewDate:next.nextReviewDate || null
    };
    if (JSON.stringify(comparable) === JSON.stringify(nextComparable)) return;
    for (const [rollup, changes] of deltaFor(previous, next)) {
      const updates = Object.fromEntries(Object.entries(changes).map(([metric, delta]) =>
        [metric, FieldValue.increment(delta)]));
      tx.set(db.collection("community_statistics_rollups_v2").doc(rollup)
        .collection("shards").doc(shard), updates, {merge:true});
    }
    if (next) tx.set(index, {...next,updatedAt:FieldValue.serverTimestamp()});
    else tx.delete(index);
  });
}

(async () => {
  await STATE.set({ready:false,version:SCHEMA_VERSION,
    backfillStartedAt:FieldValue.serverTimestamp()}, {merge:true});
  let processed = 0;
  const [resumeKind, ...resumeIdParts] = cursor ? cursor.split(":") : [];
  let started = !cursor;
  for (const source of SOURCES) {
    if (!started && source.kind !== resumeKind) continue;
    started = true;
    let after = source.kind === resumeKind ? resumeIdParts.join(":") : "";
    while (processed < limit) {
      let query = db.collection(source.collection).orderBy(FieldPath.documentId())
        .limit(Math.min(100, limit - processed));
      if (after) query = query.startAfter(after);
      const page = await query.get();
      if (page.empty) break;
      for (const doc of page.docs) {
        await sync(source.kind, doc.id);
        after = doc.id;
        processed++;
      }
      console.log(`Processed ${processed}; resume with --start-after=${source.kind}:${after}`);
    }
    if (processed >= limit) {
      console.log("Partial pass: readiness remains FALSE.");
      return;
    }
  }
  if (!args.limit && !cursor) {
    await STATE.set({ready:true,version:SCHEMA_VERSION,
      lastFullBackfillAt:FieldValue.serverTimestamp()}, {merge:true});
    console.log("Both sources completed; statistics marked ready.");
  } else {
    console.log("Resumed pass completed; run an uninterrupted full pass to mark ready.");
  }
})().catch(error => {console.error(error);process.exitCode=1;});
