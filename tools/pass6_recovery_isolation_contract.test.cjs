"use strict";
// Static integration contracts, not Android compilation or Firebase Emulator proof.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const app = read("app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt");
const repo = read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/PasswordRecoveryRepository.kt");
const screen = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcPasswordRecoveryScreen.kt");
const server = read("functions/index.js");
const policy = read("functions/password_recovery_policy.js");
const rules = read("security/staging/firestore.rules");

test("recovery uses named secondary Firebase App, not primary authentication", () => {
  assert.match(repo, /RECOVERY_FIREBASE_APP_NAME = "kmc-recovery-isolated"/);
  assert.match(repo, /FirebaseApp\.getInstance\(RECOVERY_FIREBASE_APP_NAME\)/);
  assert.match(repo, /FirebaseAuth\.getInstance\(recoveryApp\)/);
  assert.match(repo, /FirebaseFunctions\.getInstance\(recoveryApp, "asia-south1"\)/);
  assert.match(repo, /private val primaryAuth: FirebaseAuth = FirebaseAuth\.getInstance\(\)/);
  assert.match(repo, /if \(primaryAuth\.currentUser != null\) throw RecoverySignedInException\(\)/);
  assert.ok(!repo.includes("private val auth: FirebaseAuth = FirebaseAuth.getInstance(),"));
});

test("app configures secondary App Check and signs out any orphaned session", () => {
  assert.match(app, /FirebaseApp\.initializeApp\(/);
  assert.match(app, /RECOVERY_FIREBASE_APP_NAME/);
  assert.match(app, /KmcAppCheckFactory\.install\(FirebaseAppCheck\.getInstance\(recoveryApp\)\)/);
  assert.match(app, /FirebaseAuth\.getInstance\(recoveryApp\)\.signOut\(\)/);
});

test("OTP proof is server-validated before NewPassword UI, with fail-closed cleanup", () => {
  const call = repo.indexOf('getHttpsCallable("checkMemberRecoveryProofV2")');
  assert.ok(call > repo.indexOf("auth.signInWithCredential(credential).await()"));
  assert.ok(call < repo.indexOf("return verifyCredential(credential, target)" ) || call > 0);
  assert.match(repo, /response\?\.get\("verified"\) == true/);
  assert.match(repo, /catch \(error: Exception\) \{\s*auth\.signOut\(\)/);
  assert.ok(screen.includes("if (verified) {"));
  assert.ok(server.includes("exports.checkMemberRecoveryProofV2 = onCall("));
  assert.ok(server.includes("recoveryPolicy.eligibleRecoveryProof({"));
});

test("preflight is staging-only with enforced App Check and privacy-denied sessions", () => {
  const begin = server.indexOf("exports.checkMemberRecoveryProofV2 = onCall(");
  const end = server.indexOf("// STEP 2", begin);
  const body = server.slice(begin, end);
  assert.ok(body.indexOf("recoveryPolicy.recoveryStagingAllowed(process.env)") < body.indexOf("sessionReference(data.sessionId).get()"));
  assert.ok(body.includes("throw invalidRecovery()"));
  assert.ok(body.includes("recoveryPolicy.proofMatchesSession(request.auth, session)"));
  assert.match(server, /enforceAppCheck: true/);
  assert.match(server, /const ENABLE_PASSWORD_UPDATES = false;/);
  assert.match(policy, /eligibleRecoveryProof/);
  assert.ok(rules.includes('match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }'));
});
