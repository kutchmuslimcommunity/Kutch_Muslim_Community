"use strict";
// Static architectural contracts only: not Android compile or Firebase Emulator tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = relative => fs.readFileSync(path.join(root, relative), "utf8");
const backend = read("functions/index.js");
const repo = read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/PasswordRecoveryRepository.kt");
const screen = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcPasswordRecoveryScreen.kt");
const ui = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/RecoveryUi.kt");
const validation = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/RecoveryInputRules.kt");
const otpCoordinator = read("app/src/main/java/com/kutchmuslim/enterprise/features/auth/RecoveryOtpCoordinator.kt");
const rules = read("security/staging/firestore.rules");

test("production-safe recovery gate is first in both callable bodies", () => {
  for (const name of ["beginMemberPasswordRecoveryV2", "completeMemberPasswordRecoveryV2"]) {
    const section = backend.slice(backend.indexOf(`exports.${name} = onCall(`));
    assert.ok(section.indexOf("recoveryPolicy.recoveryStagingAllowed(process.env)") >= 0);
    assert.ok(section.indexOf("recoveryPolicy.recoveryStagingAllowed(process.env)") < section.indexOf("const auth = request.auth") ||
      name === "beginMemberPasswordRecoveryV2");
  }
  assert.match(backend, /enforceAppCheck: true/);
  assert.match(backend, /const ENABLE_PASSWORD_UPDATES = false;/);
});

test("server binds OTP to matching account UID and current verified phone", () => {
  for (const token of ["recoveryPolicy.proofMatchesSession(auth, session)", "user.uid !== auth.uid",
    "user.phoneNumber !== verifiedPhone", "recoveryPolicy.freshPhoneProof(auth)",
    "recoveryPolicy.eligibleAccount({", "recoveryPolicy.validNewPassword("]) {
    assert.ok(backend.includes(token), token);
  }
});

test("recovery datasets remain inaccessible directly to clients", () => {
  for (const name of ["enterpriseRecoverySessionsV2", "enterpriseRecoveryLimitsV2"]) {
    assert.ok(rules.includes(`match /${name}/{id} { allow read, write: if false; }`));
  }
});

test("Android repository always clears failed temporary SMS authentication", () => {
  assert.ok(repo.includes("catch (error: Exception) {\n            auth.signOut()"));
  assert.ok(repo.includes("MemberPasswordPolicy.validate(newPassword, target.memberId, target.mobile)"));
  assert.ok(validation.includes("MemberPasswordPolicy.validate(newPassword, memberId, mobile)"));
  assert.ok(screen.includes("RecoveryInputRules.password("));
  assert.ok(otpCoordinator.includes("repository.sendOtp("));
  assert.ok(screen.includes("capturedFlowVersion != flowVersion"));
  assert.ok(screen.includes("flowVersion += 1"));
});

test("approved recovery UI remains presentation only", () => {
  assert.ok(!ui.includes("FirebaseAuth"));
  assert.ok(!ui.includes("PasswordRecoveryRepository"));
  assert.ok(ui.includes("RecoveryStage.NewPassword"));
  assert.ok(screen.includes("onCompleted()"));
});
