"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = file => fs.readFileSync(path.join(root, file), "utf8");
const app = "app/src/main/java/com/kutchmuslim/enterprise/";

test("Admin Desk entry is separate from unchanged Home cards and requires session", () => {
  const nav = read(app + "app/navigation/KmcNavigation.kt");
  const settings = read(app + "features/settings/KmcSettingsScreen.kt");
  const ui = read(app + "features/settings/SettingsUi.kt");
  assert.match(nav, /"admin" -> KmcAdminDeskScreen\(uid, goBack, home\)/);
  assert.match(nav, /onAdminDesk = \{ navigate\(KmcRoutes\.MemberFeature\("admin"\)\) \}/);
  assert.match(settings, /getIdToken\(true\)/);
  assert.match(settings, /communityAdminDeskV2/);
  assert.match(ui, /if \(canOpenAdmin\) Panel/);
});

test("Admin UI/controller/repository layers are separated and provide bilingual previews", () => {
  const prefix = app + "features/admin/";
  const ui = read(prefix + "AdminDeskUi.kt");
  const screen = read(prefix + "KmcAdminDeskScreen.kt");
  const repo = read(prefix + "AdminDeskRepository.kt");
  assert.match(ui, /MemberScreen\("Admin Desk", "એડમિન ડેસ્ક"/);
  assert.match(ui, /AdminDeskEnglishPreview/);
  assert.match(ui, /AdminDeskGujaratiPreview/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
  assert.doesNotMatch(repo, /@Composable|Modifier|AlertDialog/);
  assert.match(repo, /listMyScopedAdminsV2/);
  assert.match(screen, /AdminDeskRepository\.load/);
});

test("Admin backend is staging-only, server-authorized, read-only and scoped", () => {
  const policy = read("functions/admin_desk_policy.js");
  const callable = read("functions/admin_desk.js");
  assert.match(policy, /env\.KMC_ADMIN_STAGING_PROJECT_ID === id/);
  assert.match(policy, /id !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy, /authorizedAdmin/);
  assert.match(policy, /protectedFounder === true/);
  assert.match(callable, /enforceAppCheck: true/);
  assert.match(callable, /where\("status", "==", "active"\)/);
  assert.match(callable, /canViewAssignment\(viewer, target\)/);
  assert.doesNotMatch(callable, /setCustomUserClaims|tx\.create\(|tx\.update\(|tx\.set\(/);
  assert.match(read("security/staging/firestore.rules"), /match \/enterpriseAdminAuthorityV2\/\{uid\} \{ allow read, write: if false; \}/);
});

test("API/export, tests, indexes and UI coverage ledger include new admin feature", () => {
  assert.match(read("functions/index.js"), /exports\.listMyScopedAdminsV2/);
  assert.match(read("functions/package.json"), /admin_desk\.test\.js/);
  assert.match(read("security/staging/firestore.indexes.json"), /enterpriseAdminAuthorityV2/);
  const ledger = JSON.parse(read("tools/ui_bilingual_coverage.json"));
  const entry = ledger.screens.find(x => x.id === "admin");
  assert.equal(entry.bilingualView, true);
  assert.match(entry.remaining, /appointment/);
});
