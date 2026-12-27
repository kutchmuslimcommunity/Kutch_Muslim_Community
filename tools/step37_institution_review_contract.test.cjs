"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {join} = require("node:path");
const root = join(__dirname, "..");
const code = path => readFileSync(join(root, path), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/religious/";
const ui = code(base + "InstitutionReviewUi.kt");
const screen = code(base + "KmcInstitutionReviewScreen.kt");
const repository = code(base + "InstitutionReviewRepository.kt");
const directory = code(base + "KmcReligiousScreen.kt");
const submissionRepository = code(base + "InstitutionSubmissionRepository.kt");
const directoryUi = code(base + "ReligiousUi.kt");
const backend = code("functions/institutions.js");
const policy = code("functions/institution_policy.js");

test("reviewer visual UI contains no Firebase or direct data access", () => {
  assert.match(ui, /internal fun InstitutionReviewUi/);
  assert.match(ui, /internal fun InstitutionReviewDecisionUi/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
});
test("UI uses bilingual strings, approved theme and safe dialogs", () => {
  assert.match(ui, /MemberScreen\("Institution Review", "સંસ્થાની સમીક્ષા"/);
  assert.match(ui, /localizedText\("name"/);
  assert.match(ui, /institutionPrayers\.forEach/);
  assert.match(ui, /acknowledged && !busy/);
});
test("coordinator never accesses Firestore and refreshes only after successful decision", () => {
  assert.match(screen, /CallablePages\("listPendingInstitutionChangesV2"/);
  assert.match(screen, /InstitutionReviewRepository\.decide\(/);
  assert.match(screen, /if \(success\) \{/);
  assert.doesNotMatch(screen, /FirebaseFirestore/);
});
test("review operations remain in a separate Firebase repository", () => {
  assert.match(repository, /reviewInstitutionChangeV2/);
  assert.doesNotMatch(repository, /@Composable|MemberScreen|AlertDialog/);
});
test("directory shows reviewer action only for verified custom claim", () => {
  assert.match(directory, /InstitutionSubmissionRepository\.reviewerClaim\(uid\)/);
  assert.match(submissionRepository, /communityInstitutionReviewer/);
  assert.match(submissionRepository, /getIdToken\(true\)/);
  assert.match(directory, /KmcInstitutionReviewScreen\(/);
  assert.match(directoryUi, /if \(canReview\)/);
});
test("backend verifies reviewer scope and rejects self review independently of the UI", () => {
  assert.match(backend, /institutionQueueReviewer\(uid, user, scope\)/);
  assert.match(backend, /item\.uid === uid/);
  assert.match(backend, /institutionReviewer\(uid, user, scope, item\)/);
  assert.match(policy, /communityInstitutionReviewer === true/);
});
test("review queue scans a bounded, indexed server-side scope only", () => {
  assert.match(backend, /where\("status", "==", "Pending"\)/);
  assert.match(backend, /where\("category", "==", args\.category\)/);
  assert.match(backend, /where\("values\.taluka", "==", scope\.taluka\)/);
  assert.match(backend, /query\.limit\(40\)/);
  const indexes = JSON.parse(code("security/staging/firestore.indexes.json"));
  // Later milestones may add owner-only indexes. Keep the three reviewer indexes.
  const reviewerIndexes = indexes.indexes.filter(i =>
    i.collectionGroup === "enterpriseInstitutionSubmissionsV2" &&
    i.fields[0]?.fieldPath === "status" && i.fields[1]?.fieldPath === "category");
  assert.equal(reviewerIndexes.length, 3);
});
test("review queue never exposes author identity, contact or email", () => {
  const projection = policy.slice(policy.indexOf("function institutionQueueProjection"),
    policy.indexOf("function institutionProjection"));
  assert.match(projection, /\["contactNo", "email"\]/);
  assert.doesNotMatch(projection, /uid: raw\.uid/);
});
test("new queue endpoint is app-check protected and disabled outside staging", () => {
  assert.match(backend, /enforceAppCheck: true/);
  assert.match(backend, /function gate\(\)/);
  assert.match(code("functions/index.js"), /exports\.listPendingInstitutionChangesV2/);
  assert.match(policy, /project !== "kutchmuslimcommunity-12f45"/);
});
