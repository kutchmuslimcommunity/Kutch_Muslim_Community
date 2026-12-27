"use strict";

/**
 * Offline build-environment consistency checks. This test does NOT compile the
 * Android app, connect to Firebase or replace Firebase Rules Emulator tests.
 * It fails fast on mismatches that would silently trigger JDK/SDK downloads.
 */
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");

const daemon = read("gradle/gradle-daemon-jvm.properties");
const workflow = read(".github/workflows/kmc-verification.yml");
const wrapper = read("gradle/wrapper/gradle-wrapper.properties");
const versions = read("gradle/libs.versions.toml");
const app = read("app/build.gradle.kts");
const staging = JSON.parse(read("firebase.staging.json"));
const securityPkg = JSON.parse(read("security/staging/tests/package.json"));

function versionFromToml(key) {
  const found = versions.match(new RegExp(`^${key}\\s*=\\s*"([0-9.]+)"`, "m"));
  assert.ok(found, `Missing ${key} in version catalog`);
  return found[1];
}

function compareVersions(a, b) {
  const aa = a.split(".").map(Number), bb = b.split(".").map(Number);
  for (let i = 0; i < Math.max(aa.length,bb.length); i++) {
    const delta = (aa[i] || 0) - (bb[i] || 0);
    if (delta) return Math.sign(delta);
  }
  return 0;
}

test("Gradle daemon uses installed JDK 21, not the old JDK 25 downloader", () => {
  assert.match(daemon, /^toolchainVersion=21$/m);
  assert.doesNotMatch(daemon, /^toolchainUrl\./m,
    "Old Java 25 toolchain URLs must not remain attached to Java 21 criteria");
});

test("Both CI jobs use the same Java 21 as Gradle daemon criteria", () => {
  const matches = workflow.match(/java-version:\s*['"]?21['"]?/g) || [];
  assert.equal(matches.length, 2, "Expected the Emulator and Android jobs to use Java 21");
  assert.match(workflow, /node --test tools\/toolchain_consistency\.test\.cjs/);
});

test("Gradle wrapper meets AGP 9.4 minimum without removing its integrity pin", () => {
  assert.equal(versionFromToml("agp"), "9.4.1");
  const m = wrapper.match(/gradle-([0-9.]+)-bin\.zip/);
  assert.ok(m, "Gradle binary distribution missing");
  assert.ok(compareVersions(m[1], "9.6.0") >= 0);
  assert.match(wrapper, /^distributionSha256Sum=[a-f0-9]{64}$/m);
});

test("App and CI request supported Android API 37 and Build Tools 36", () => {
  assert.match(app, /compileSdk\s*\{\s*version\s*=\s*release\(37\)/);
  assert.match(app, /targetSdk\s*=\s*37/);
  assert.match(workflow, /platforms;android-37/);
  assert.match(workflow, /build-tools;36\.0\.0/);
});

test("CI executes actual Android debug build, tests and release bundle", () => {
  assert.match(workflow, /:app:assembleDebug/);
  assert.match(workflow, /:app:testDebugUnitTest/);
  assert.match(workflow, /:app:bundleRelease/);
  assert.match(workflow, /actions\/upload-artifact@v4/);
});

test("Rules Emulator remains isolated from the live Firebase project", () => {
  assert.deepEqual(Object.keys(staging).sort(), ["emulators","firestore","storage"]);
  assert.match(securityPkg.scripts["test:emulator"], /--project demo-kmc-step9/);
  assert.match(securityPkg.scripts["test:emulator"], /--only firestore,storage/);
  assert.ok(!securityPkg.scripts["test:emulator"].includes("deploy"));
});

test("CI runs security policy, callable contract and Emulator tests", () => {
  assert.match(workflow, /npm --prefix functions test/);
  assert.match(workflow, /npm --prefix security\/staging\/tests run test:offline/);
  assert.match(workflow, /node tools\/check_callable_contract\.cjs/);
  assert.match(workflow, /npm --prefix security\/staging\/tests run test:emulator/);
});


test("Gradle distribution download timeout allows slow networks", () => {
  const m = wrapper.match(/^networkTimeout=(\d+)$/m);
  assert.ok(m, "Wrapper must declare a download timeout");
  assert.ok(Number(m[1]) >= 120000, "Use at least 120 seconds for slow-network Gradle downloads");
});


test("Complete source distributions contain the executable Gradle wrapper JAR", () => {
  // Earlier complete ZIPs omitted this binary; ./gradlew then failed before
  // attempting a Gradle download, even on correctly configured PCs.
  const jar = path.join(root, "gradle/wrapper/gradle-wrapper.jar");
  assert.ok(fs.existsSync(jar), "Missing gradle-wrapper.jar in the complete project source");
  const stat = fs.statSync(jar);
  assert.ok(stat.size > 10000, "Gradle wrapper JAR is unexpectedly small");
  const signature = fs.readFileSync(jar).subarray(0, 2).toString("ascii");
  assert.equal(signature, "PK", "Gradle wrapper JAR must be a valid ZIP/JAR container");
});
