"use strict";

/**
 * READ-ONLY legacy inventory. Never creates/updates/deletes Firebase records.
 * Run with Application Default Credentials against a STAGING Firebase project.
 *
 *   KMC_AUDIT_PROJECT_ID=your-staging-project node audit_member_id_claims_v2.js --dry-run
 *
 * This inventory detects conflicts; it is NOT a migration/backfill command.
 */
const { initializeApp, applicationDefault, getApps } = require("firebase-admin/app");
const { getFirestore, FieldPath } = require("firebase-admin/firestore");

const idPattern = /^[0-9]{8}$/;
const options = new Set(process.argv.slice(2));
const projectId = process.env.KMC_AUDIT_PROJECT_ID;
if (!options.has("--dry-run") || !projectId || projectId === "kutchmuslimcommunity-12f45") {
  process.stderr.write("Read-only audit requires --dry-run and an explicit NON-PRODUCTION KMC_AUDIT_PROJECT_ID.\n");
  process.exitCode = 2;
} else {
  if (!getApps().length) initializeApp({ credential: applicationDefault(), projectId });
  const db = getFirestore();
  const owners = new Map();
  const issues = { total: 0, validId: 0, missingOrInvalidId: 0, duplicates: 0,
    unactivated: 0, verified: 0, claims: 0, orphanClaims: 0, conflictClaims: 0 };
  const collisions = [];

  async function scan(collection, visit) {
    let after = null;
    while (true) {
      let query = db.collection(collection).orderBy(FieldPath.documentId()).limit(300);
      if (after) query = query.startAfter(after);
      const page = await query.get();
      if (page.empty) break;
      for (const document of page.docs) visit(document);
      after = page.docs[page.docs.length - 1];
      if (page.size < 300) break;
    }
  }

  (async () => {
    await scan("users", doc => {
      issues.total += 1;
      const data = doc.data();
      const memberId = String(data.memberId || "");
      if (!idPattern.test(memberId)) {
        issues.missingOrInvalidId += 1;
        return;
      }
      issues.validId += 1;
      if (data.accountActivated === true && data.phoneOwnershipVerified === true) issues.verified += 1;
      else issues.unactivated += 1;
      const existing = owners.get(memberId);
      if (existing && existing !== doc.id) {
        issues.duplicates += 1;
        collisions.push({ memberId, firstUid: existing, secondUid: doc.id });
      } else owners.set(memberId, doc.id);
    });

    await scan("enterpriseMemberIdClaimsV2", doc => {
      issues.claims += 1;
      const existingUid = owners.get(doc.id);
      if (!existingUid) issues.orphanClaims += 1;
      else if (doc.get("uid") !== existingUid) issues.conflictClaims += 1;
    });
    process.stdout.write(JSON.stringify({ projectId, readOnly: true, ...issues,
      collisions: options.has("--include-member-ids") ? collisions : collisions.length,
      warning: "No records were changed. Resolve conflicts before enabling activation."
    }, null, 2) + "\n");
    if (issues.duplicates || issues.orphanClaims || issues.conflictClaims) process.exitCode = 1;
  })().catch(error => {
    process.stderr.write(`Audit failed: ${error.code || error.name || "unknown"}\n`);
    process.exitCode = 1;
  });
}
