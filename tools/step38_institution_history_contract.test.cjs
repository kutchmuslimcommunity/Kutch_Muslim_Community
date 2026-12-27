"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {join} = require("node:path");
const root = join(__dirname, "..");
const code = path => readFileSync(join(root, path), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/religious/";
const ui = code(base + "InstitutionHistoryUi.kt");
const state = code(base + "KmcInstitutionHistoryScreen.kt");
const repo = code(base + "InstitutionHistoryRepository.kt");
const screen = code(base + "KmcReligiousScreen.kt");
const directoryUi = code(base + "ReligiousUi.kt");
const backend = code("functions/institutions.js");
const policy = code("functions/institution_policy.js");
const index = code("functions/index.js");

test("history and contact privacy UI remain Firebase-free", () => {
  assert.match(ui, /internal fun InstitutionHistoryUi/);
  assert.match(ui, /internal fun InstitutionContactConsentUi/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
});
test("new UI uses approved screen and both languages with privacy explanation", () => {
  assert.match(ui, /MemberScreen\("My institution submissions", "મારી સંસ્થાની અરજીઓ"/);
  assert.match(ui, /localizedText\("name"/);
  assert.match(ui, /institution number matches your OTP-verified account number/);
  assert.match(ui, /@Preview/);
});
test("state and Firebase network logic remain separate", () => {
  assert.match(state, /CallablePages\("listMyInstitutionChangesV2"/);
  assert.match(state, /InstitutionHistoryRepository\.getConsent/);
  assert.match(state, /InstitutionHistoryRepository\.saveConsent/);
  assert.doesNotMatch(state, /FirebaseFirestore|getHttpsCallable/);
  assert.match(repo, /getMyInstitutionContactConsentV2/);
  assert.match(repo, /setMyInstitutionContactConsentV2/);
  assert.doesNotMatch(repo, /@Composable|AlertDialog|MemberScreen/);
});
test("history reachable from existing institution directory", () => {
  assert.match(screen, /KmcInstitutionHistoryScreen/);
  assert.match(directoryUi, /My institution submissions/);
});
test("backend and exports enforce App Check, owner checks and phone matching", () => {
  assert.match(backend, /enforceAppCheck: true/);
  assert.match(backend, /where\("uid", "==", uid\)/);
  assert.match(backend, /item\?\.ownerUid !== uid/);
  assert.match(backend, /verifiedInstitutionContact\(uid, user, item\)/);
  assert.match(policy, /authUser\.phoneNumber === `\+91\$\{item\.contactNo\}`/);
  for (const name of ["listMyInstitutionChangesV2", "getMyInstitutionContactConsentV2",
    "setMyInstitutionContactConsentV2"]) assert.ok(index.includes(`exports.${name}`));
});
test("owner history query is indexed; public projection excludes email", () => {
  const indexes = JSON.parse(code("security/staging/firestore.indexes.json"));
  assert.ok(indexes.indexes.some(i => i.collectionGroup === "enterpriseInstitutionSubmissionsV2" &&
    ["uid", "category", "__name__"].every((name, n) => i.fields[n]?.fieldPath === name)));
  assert.match(policy, /key === "contactNo" \|\| key === "email"/);
});
