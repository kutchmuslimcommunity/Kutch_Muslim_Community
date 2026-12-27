"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
const read=p=>fs.readFileSync(path.join(root,p),"utf8");
const java="app/src/main/java/com/kutchmuslim/enterprise/";
test("Admin write operations require strict one-time phone auth proof",()=>{
  const backend=read("functions/admin_roles.js");
  const policy=read("functions/admin_roles_policy.js");
  const stepup=read("functions/admin_step_up.js");
  assert.match(policy,/parseStepUp\(raw\.stepUp\)/);
  assert.match(backend,/otp\.prepareProof\(actor\.uid, "propose"/);
  assert.match(backend,/otp\.prepareProof\(actor\.uid, "decide"/);
  assert.equal((backend.match(/await verifiedOtp\.consume\(tx, /g)||[]).length,3);
  assert.match(stepup,/verifyIdToken\(parsed\.phoneIdToken, true\)/);
  assert.match(stepup,/adminStagingAllowed/);
  assert.match(stepup,/P\.challengeActive\(check, uid, action, now\(\)\)/);
});
test("Android admin OTP cannot replace primary auth and uses linked phone only",()=>{
  const repo=read(java+"features/admin/AdminOtpStepUpRepository.kt");
  const controller=read(java+"features/admin/KmcAdminRoleScreen.kt");
  const init=read(java+"KmcApplication.kt");
  assert.match(repo,/ADMIN_OTP_FIREBASE_APP_NAME/);
  assert.match(repo,/auth\.signInWithCredential/);
  assert.match(repo,/phoneUser\?\.uid != uid/);
  assert.match(repo,/phoneUser\.phoneNumber != expected/);
  assert.doesNotMatch(repo,/primaryAuth\.signOut\(/);
  assert.match(init,/FirebaseAppCheck\.getInstance\(adminOtpApp\)/);
  assert.match(controller,/AdminOtpStepUpRepository\.begin/);
  assert.match(controller,/AdminOtpStepUpRepository\.verify/);
});
test("Safety push is opt-in, generic and never emergency delivery",()=>{
  const backend=read("functions/safety.js");
  const ui=read(java+"features/safety/SafetyUi.kt");
  const service=read(java+"features/safety/KmcSafetyMessagingService.kt");
  assert.match(backend,/payload\.kind==="HELP"/);
  assert.match(backend,/payload\.kind==="SOS"/);
  assert.match(backend,/sendEachForMulticast/);
  assert.match(backend,/deliveryConfirmed: false/);
  assert.match(backend,/P\.validPushToken/);
  assert.match(ui,/onPushDisable/);
  assert.match(ui,/not emergency dispatch/);
  assert.doesNotMatch(service,/message\.data\["phone"\]|message\.data\["uid"\]/);
  assert.match(service,/POST_NOTIFICATIONS/);
});
test("private backend collections and callables are accounted for",()=>{
  const rules=read("security/staging/firestore.rules");
  const index=read("functions/index.js");
  for(const coll of ["enterpriseAdminOtpChallengesV2","enterpriseAdminOtpLimitsV2",
    "enterpriseSafetyPushDevicesV2"])
    assert.match(rules,new RegExp(`match /${coll}/\\{id\\} \\{ allow read, write: if false; \\}`));
  for(const name of ["beginAdminOtpStepUpV2","setSafetyPushOptInV2"])
    assert.match(index,new RegExp(`exports\\.${name}`));
});
