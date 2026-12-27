"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = (name) => fs.readFileSync(path.join(root,name), "utf8");
const storage = read("security/staging/storage.rules");
const firestore = read("security/staging/firestore.rules");
const storageTests = read("security/staging/tests/storage.rules.test.cjs");
const ci = read(".github/workflows/kmc-verification.yml");
const config = JSON.parse(read("firebase.staging.json"));

test("suspended members are denied both Firestore and Storage access", () => {
  assert.match(firestore, /profile\.get\('suspended', false\) != true/);
  assert.match(storage, /data\.suspended != true/);
  assert.match(storageTests, /const SUSPENDED = 'suspended-user-555'/);
});
test("disabled members are denied both Firestore and Storage access", () => {
  assert.match(firestore, /profile\.get\('disabled', false\) != true/);
  assert.match(storage, /data\.disabled != true/);
  assert.match(storageTests, /const DISABLED = 'disabled-user-666'/);
});
test("revoked-account tests cover existing media read and upload denial", () => {
  assert.match(storageTests, /\$\{state\} member loses access to existing private media/);
  assert.match(storageTests, /\$\{state\} member cannot upload new private media/);
});
test("CI retains real Gradle and Firebase Emulator logs even on failure", () => {
  for (const output of ["verification/ci_firebase_emulator.log", "verification/ci_android_build.log"])
    assert.ok(ci.includes(output), output);
  assert.match(ci, /set -o pipefail/);
  assert.match(ci, /if: always\(\)/);
});
test("staging emulator config is isolated from production deployment", () => {
  assert.ok(!config.functions, "emulator config should not deploy Cloud Functions");
  assert.equal(config.firestore.rules, "security/staging/firestore.rules");
  assert.equal(config.storage.rules, "security/staging/storage.rules");
  assert.match(ci, /demo-kmc-step9|npm --prefix security\/staging\/tests run test:emulator/);
});

const { spawnSync } = require("node:child_process");
test("release gate correctly describes census-first OTP and remains fail-closed", () => {
  const gate = spawnSync(process.execPath, ["tools/check_release_readiness.js"], {cwd:root, encoding:"utf8"});
  assert.equal(gate.status, 1, "unverified release must fail");
  assert.match(gate.stdout, /SOURCE OK  AUTH-001  Census registration must not create a Firebase Auth account/);
  assert.match(gate.stdout, /BLOCKED  AUTH-003  First-login OTP identity activation lacks end-to-end evidence/);
});
