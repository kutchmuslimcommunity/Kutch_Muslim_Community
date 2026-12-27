"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
const read=p=>fs.readFileSync(path.join(root,p),"utf8");
const feature=p=>read(`app/src/main/java/com/kutchmuslim/enterprise/features/safety/${p}`);
test("location callable is isolated staging and App Check guarded",()=>{
  const server=read("functions/safety_location.js");
  assert.match(server,/safetyStagingAllowed\(env\)/);
  assert.match(server,/enforceAppCheck: true/);
  assert.match(server,/activePrivacyOwner\(/);
  assert.match(server,/approvedWatchers\(/);
});
test("server endpoints are registered without mutating prior safety endpoints",()=>{
  const index=read("functions/index.js");
  for(const fn of ["startSafetyLocationShareV3","stopSafetyLocationShareV3",
    "publishSafetyLocationV3","listMySafetyLocationV3","listSafetyLocationHistoryV3","viewSafetyLocationV3",
    "manageSafetyPlaceV3","clearSafetyLocationHistoryV3"])
    assert.match(index,new RegExp(`exports\\.${fn}\\s*=`));
  assert.match(index,/exports\.publishSafetySignalV2 = safety\.publish/);
});
test("all location collections reject direct client access",()=>{
  const rules=read("security/staging/firestore.rules");
  for(const name of ["enterpriseSafetyLocationSessionsV3","enterpriseSafetyPlacesV3",
    "enterpriseSafetyLocationTimelineV3"])
    assert.match(rules,new RegExp(name));
  assert.match(rules,/enterpriseSafetyLocationTimelineV3\/\{uid\}\/\{document=\*\*\} \{ allow read, write: if false/);
});
test("location samples and sessions have backend TTL policy",()=>{
  const indexes=JSON.parse(read("security/staging/firestore.indexes.json"));
  for(const id of ["safetySamplesV3","enterpriseSafetyLocationSessionsV3"])
    assert.ok(indexes.fieldOverrides.some(x=>x.collectionGroup===id && x.fieldPath==="expireAt" && x.ttl===true));
});
test("Android starts visible location foreground service, not silent background worker",()=>{
  const manifest=read("app/src/main/AndroidManifest.xml");
  const service=feature("SafetyLocationService.kt");
  assert.match(manifest,/android:foregroundServiceType="location"/);
  assert.match(manifest,/android\.permission\.FOREGROUND_SERVICE_LOCATION/);
  assert.match(manifest,/ACCESS_BACKGROUND_LOCATION/);
  assert.match(feature("SafetyGeofenceManager.kt"),/hasBackgroundPermission/);
  assert.match(service,/startForeground\(/);
  assert.match(service,/ACTION_STOP/);
  assert.match(service,/START_NOT_STICKY/);
  assert.match(service,/addAuthStateListener/);
  assert.doesNotMatch(service,/WorkManager|BOOT_COMPLETED/);
});
test("UI has consent disclosure, time limit, stop, and bilingual modes",()=>{
  const state=feature("KmcSafetyScreen.kt");
  const ui=feature("SafetyLocationUi.kt");
  assert.match(state,/requestLocationDisclosure\?\.let/);
  assert.match(state,/ActivityResultContracts\.RequestMultiplePermissions/);
  assert.match(state,/SafetyLocationService\.stop\(context\)/);
  for(const term of ["Live location sharing","Stop sharing now","My private location timeline",
    "Start visible sharing","Sharing is OFF","People I approved to track me"])
    assert.ok(ui.includes(term),term);
  assert.match(feature("SafetyPlacesUi.kt"),/Safe places \/ geofences/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFunctions|LocationManager/);
});
test("backend never returns whole raw location document or watcher history",()=>{
  const server=read("functions/safety_location.js");
  assert.match(server,/const view = call\(/);
  assert.match(server,/const mine = call\(/);
  assert.match(server,/P\.freshPoint\(session, now\)/);
  assert.match(server,/ownerUid === uid/);
});
