"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = file => fs.readFileSync(path.join(root,file), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/safety/";

test("Safety button is wired to authorized member navigation",()=>{
  const home = read("app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt");
  const nav = read("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
  assert.match(home,/onClick = \{ onFeature\("safety"\) \}/);
  assert.match(nav,/"safety" -> KmcSafetyScreen\(uid, goBack, home\)/);
  assert.match(nav,/import com\.kutchmuslim\.enterprise\.features\.safety\.KmcSafetyScreen/);
});
test("Safety presentation, controller and Firebase transport are separated",()=>{
  const ui = read(base + "SafetyUi.kt");
  const control = read(base + "KmcSafetyScreen.kt");
  const repository = read(base + "SafetyRepository.kt");
  assert.match(ui,/Safety - English/);
  assert.match(ui,/Safety - Gujarati/);
  assert.match(ui,/not emergency dispatch/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
  assert.doesNotMatch(repository,/@Composable|Modifier|AlertDialog|LocationManager/);
  assert.match(control,/SafetyRepository\.decide/);
  assert.match(control,/SafetyRepository\.revoke/);
  assert.match(control,/SafetyRepository\.signal/);
});
test("Server limits Safety to staging, App Check and allowlisted calls",()=>{
  const policy=read("functions/safety_policy.js");
  const api=read("functions/safety.js");
  assert.match(policy,/id !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy,/KMC_SAFETY_STAGING_PROJECT_ID === id/);
  assert.match(api,/enforceAppCheck: true/);
  assert.match(api,/activePrivacyOwner/);
  assert.match(api,/consumeBudget/);
  assert.match(api,/row\.targetUid !== uid/);
  assert.match(api,/signal\.atMs < relation\.approvedAtMs/);
  assert.match(api,/deliveryConfirmed: false/);
  // Pass 18 opt-in staging FCM is now allowed, but it must remain generic.
  assert.match(api,/sendEachForMulticast/);
  assert.match(api,/watcherUids/);
  assert.match(api,/device\?\.ownerUid===watcherUid/);
  assert.match(api,/deliveryConfirmed: false/);
  assert.doesNotMatch(api,/sendToDevice|notification:\s*\{[^}]*memberId/);
});
test("Private Safety collections are all closed to direct Firestore access",()=>{
  const rules=read("security/staging/firestore.rules");
  for(const coll of ["enterpriseSafetyRelationshipsV2", "enterpriseSafetySignalsV2",
    "enterpriseSafetySignalAuditV2", "enterpriseSafetyLimitsV2",
    "enterpriseSafetyPushDevicesV2"])
    assert.ok(rules.includes(`match /${coll}/{id} { allow read, write: if false; }`));
});
test("Safety callables are exported, tested and bilingual coverage is honest",()=>{
  const exports=read("functions/index.js");
  const repository=read(base+"SafetyRepository.kt");
  for(const name of ["requestSafetyTrackingV2", "decideSafetyTrackingV2",
    "revokeSafetyTrackingV2", "listMySafetyTrackingV2", "publishSafetySignalV2",
    "setSafetyPushOptInV2"]) {
    assert.match(exports, new RegExp(`exports\\.${name}`));
    assert.ok(repository.includes(`"${name}"`));
  }
  assert.ok(read("functions/package.json").includes("safety.test.js"));
  const safety=JSON.parse(read("tools/ui_bilingual_coverage.json")).screens.find(row=>row.id==="safety");
  assert.equal(safety.uiSeparated,true);
  assert.equal(safety.bilingualView,true);
  assert.equal(safety.bilingualEntry,"partial");
  assert.match(safety.remaining,/GPS location/);
  assert.match(read(".github/workflows/kmc-verification.yml"),/feature_completion_pass4_contract\.test\.cjs/);
});
