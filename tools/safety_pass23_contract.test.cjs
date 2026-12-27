"use strict";
const {test}=require("node:test"),assert=require("node:assert/strict");
const fs=require("node:fs"),path=require("node:path");
const read=(name)=>fs.readFileSync(path.join(__dirname,"..",name),"utf8");
const android=(name)=>read(`app/src/main/java/com/kutchmuslim/enterprise/features/safety/${name}`);
test("activity recognition is explicitly permission gated, opt-in and session bounded",()=>{
  const m=read("app/src/main/AndroidManifest.xml");const src=android("SafetyMotionRecognition.kt");
  assert.match(m,/android\.permission\.ACTIVITY_RECOGNITION/);
  assert.match(m,/SafetyActivityReceiver/);
  assert.match(src,/permitted\(context\)/);
  assert.match(src,/getLong\("expires"/);
  assert.match(src,/Walking|walking/);
  assert.match(src,/in_vehicle/);
  assert.doesNotMatch(src, /-> "train"|-> "bus"/);
});
test("offline queue is encrypted, session scoped, bounded, and wiped at explicit stop",()=>{
  const q=android("SafetyOfflineQueue.kt");const service=android("SafetyLocationService.kt");
  for(const expression of [/AES\/GCM\/NoPadding/,/AndroidKeyStore/,/MAX_SAMPLES=180/,
    /MAX_AGE_MS=90\*60\*1000L/,/owner.*session/,/commit\(\)/]) assert.match(q,expression);
  assert.match(service,/queue\?\.clear\(\)/);
  assert.match(service,/START_NOT_STICKY/);
  assert.match(service,/SafetyMotionRecognition\.unregister/);
  assert.match(service,/showEventNotification\("Location temporarily offline"/);
});
test("server batches recheck active consent and reject backfill after stop or revocation",()=>{
  const src=read("functions/safety_location.js");
  for(const expression of [/const syncBatch = call\(/,/Batch\.withinSession/,
    /P\.validSession/,/P\.safe\.canReadSignal/,/accepted\.push\(item\.id\)/,
    /tx\.create\(docRef/,/P\.HISTORY_MS/]) assert.match(src,expression);
});
test("expected routes are owner only, explicitly selected, and advisory",()=>{
  const src=read("functions/safety_alert_policy.js");const ui=android("SafetyExpectedRouteUi.kt");
  assert.match(src,/routeDeviationStreak/);
  assert.match(src,/NOTICE_COOLDOWN_MS/);
  assert.match(src,/moving && deviation/);
  assert.match(src,/nightMovementStreak/);
  assert.match(src,/low_battery/);
  assert.match(ui,/SafetyFamilyMapUi/);
  assert.match(ui,/Tap the map in travel order/);
});
test("SOS separates push accepted, app received and human acknowledgement",()=>{
  const src=read("functions/safety.js");const ui=android("SafetyUi.kt");
  for(const expression of [/pushAcceptedCount/,/deviceReceivedCount/,/acknowledgedCount/,
    /const pushReceived\s*=\s*call\(/,/canReadSignal/,/const acknowledgeSos = call\(/]) assert.match(src,expression);
  assert.match(ui,/sosStatus/);
  assert.match(android("KmcSafetyMessagingService.kt"),/confirmPushReceived/);
  assert.match(read("security\/staging\/firestore.rules"),/enterpriseSafetyPushReceiptsV4/);
});
test("owner timeline has day selection, paged history and map playback",()=>{
  const src=android("SafetyLocationUi.kt");const controller=android("KmcSafetyScreen.kt");
  assert.match(src,/selectedDate/);
  assert.match(src,/SafetyTimelinePlaybackUi/);
  assert.match(controller,/loadOlder/);
  const player=android("SafetyTimelinePlaybackUi.kt");
  assert.match(player,/SafetyFamilyMapUi/);
  assert.match(player,/delay\(650L\)/);
  assert.match(player,/Pause/);
});
test("view-only People Tracking Me remains unchanged",()=>{
  const ui=android("SafetyUi.kt");
  assert.match(ui,/View-only: tracking permissions are managed/);
  assert.match(ui,/Sharing and privacy controls/);
});
