#!/usr/bin/env node
"use strict";

/**
 * KMC pre-release gate. This is a conservative source check, NOT a security
 * certification. Run at the project root: node tools/check_release_readiness.js
 * It never connects to Firebase or edits production data.
 */
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
function read(relativePath) {
  const target = path.join(root, relativePath);
  return fs.existsSync(target) ? fs.readFileSync(target, "utf8") : null;
}
function flag(id, title, blocked, details) {
  return { id, title, blocked, details };
}
const registration = read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt");
const recovery = read("functions/index.js");
const callables = ["functions/index.js", "functions/community_statistics.js", "functions/specialized_contact.js", "functions/specialized_directory.js"];
const appBuild = read("app/build.gradle.kts");
const backupManifest = read("app/src/main/AndroidManifest.xml");
const dataRules = read("app/src/main/res/xml/data_extraction_rules.xml");
const legacyRules = read("app/src/main/res/xml/backup_rules.xml");
const home = read("app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt");
const firebaseRc = read(".firebaserc");

// Release must not be certified while UI/data bilingual coverage is incomplete.
// This ledger is source-level only; runtime tests are a separate mandatory gate.
let pendingScreens = ["Missing UI bilingual coverage ledger"];
try {
  const ledger = JSON.parse(read("tools/ui_bilingual_coverage.json") || "null");
  pendingScreens = ledger.screens.filter(row => row.scope === "required" &&
    (row.uiSeparated !== true || row.bilingualView !== true ||
      ![true, "not-applicable"].includes(row.bilingualEntry)))
    .map(row => row.id);
} catch (_) {
  pendingScreens = ["Invalid UI bilingual coverage ledger"];
}

const findings = [
  flag("AUTH-001", "Census registration must not create a Firebase Auth account", registration === null ||
    /createUserWithEmailAndPassword\s*\(/.test(registration) ||
    !/CensusIntakeClient\(\)\.submit\(data\)/.test(registration),
    "Basic census collection must remain separate from activating login credentials. The registered mobile number becomes the initial password only after verified first-login OTP."),
  flag("AUTH-003", "First-login OTP identity activation lacks end-to-end evidence", true,
    "Basic census registration intentionally requires no OTP. Before release, verify first-login SMS OTP, atomic Member ID ownership, same UID activation and subsequent Member ID/password login on an isolated staging backend and real device."),
  flag("AUTH-002", "Password recovery is disabled", recovery === null ||
    /ENABLE_PASSWORD_UPDATES\s*=\s*false/.test(recovery),
    "Do not flip the lock until OTP ownership and the complete recovery workflow pass staging tests."),
  flag("SEC-001", "App Check disabled in server callables", callables.some(file => {
    const content = read(file);
    return content === null || /enforceAppCheck\s*:\s*false/.test(content);
  }), "Register Android debug and Play Integrity providers, test, then enforce App Check in callables."),
  flag("SEC-002", "Staging security rules are not a verified production ruleset", true,
    "The staging rules live under security/staging/. Reconcile with the actual deployed rules, then pass real Firestore/Storage Emulator permission tests before a controlled production deployment."),
  flag("SEC-003", "Member data backups/transfer not explicitly excluded", backupManifest === null ||
    !/android:allowBackup="false"/.test(backupManifest) ||
    !dataRules?.includes('<exclude domain="root" path="."') ||
    !legacyRules?.includes('<exclude domain="root" path="."'),
    "Explicitly exclude caches, member data and private session data from cloud/device backups."),
  flag("DEPLOY-001", "Staging Firebase project not configured", firebaseRc === null ||
    !/"staging"\s*:/.test(firebaseRc),
    "Create a separate Firebase staging project and record its alias; never deploy a trial to live."),
  flag("BUILD-001", "Release code optimization disabled", appBuild === null ||
    /release\s*\{[\s\S]*?optimization\s*\{\s*enable\s*=\s*false/.test(appBuild),
    "Configure R8/keep rules and verify a minified release on devices."),
  flag("UI-001", "Every required screen must have separate UI and complete bilingual data handling",
    pendingScreens.length > 0,
    `Incomplete screen groups: ${pendingScreens.join(", ")}. This ledger cannot replace Android/device tests.`),
  flag("HOME-001", "Home statistics uses legacy fallback", home === null ||
    /getHttpsCallable\("getCommunityStatistics"\)/.test(home),
    "Only use the verified native aggregate contract, with safe unavailable state."),
];

console.log("KMC 2.0 — Release readiness source gate\n");
for (const result of findings) {
  console.log(`${result.blocked ? "BLOCKED" : "SOURCE OK"}  ${result.id}  ${result.title}`);
  if (result.blocked) console.log(`         ${result.details}`);
}
const blocked = findings.filter(f => f.blocked);
console.log(`\n${blocked.length} source or verification release blocker(s); ${findings.length - blocked.length} checks passed.`);
console.log("Not covered: actual Firebase deployment, permission tests, full Android build, security audit or real-device QA.");
if (blocked.length) process.exitCode = 1;
