"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
const read=p=>fs.readFileSync(path.join(root,p),"utf8");
const safety=p=>read(`app/src/main/java/com/kutchmuslim/enterprise/features/safety/${p}`);
test("trip metrics are computed server-side for precise samples, not trusted from clients",()=>{
  const backend=read("functions/safety_location.js");
  const policy=read("functions/safety_trip_policy.js");
  assert.match(backend,/Trip\.evolve\(session, point, now\)/);
  assert.match(policy,/MAX_ACCURACY_M = 60/);
  assert.match(policy,/MAX_STEP_MS = 120000/);
  assert.match(policy,/SPEED_ALERT_COOLDOWN_MS/);
  assert.match(policy,/session\.precision !== "precise"/);
});
test("live upload rechecks consent inside transaction",()=>{
  const source=read("functions/safety_location.js");
  assert.match(source,/const consentSnaps = \[\]/);
  assert.match(source,/tx\.get\(row\.ref\)/);
  assert.match(source,/Live-location consent was revoked/);
});
test("speed warning opt-in requires precise location and server limits",()=>{
  const policy=read("functions/safety_location_policy.js");
  const ui=safety("SafetyLocationUi.kt");
  assert.match(policy,/raw\.precision !== "precise"/);
  assert.match(ui,/speedLimit\.takeIf \{ it > 0 \}/);
  assert.match(ui,/Optional personal speed warning/);
});
test("direct watcher location remains sparse; history requires active-session consent",()=>{
  const source=read("functions/safety_location.js");
  const viewer=source.slice(source.indexOf("const view = call"),source.indexOf("const journey = call"));
  assert.doesNotMatch(viewer,/distanceMeters|movingMs|events|timeline\(/);
  const owner=source.slice(source.indexOf("const mine = call"),source.indexOf("const view = call"));
  const journey=source.slice(source.indexOf("const journey = call"),source.indexOf("const place = call"));
  assert.match(journey,/Tracking consent was revoked/);
  assert.match(journey,/allowedSinceMs/);
  assert.match(viewer,/session\.precision === "precise"/);
  for(const field of ["distanceMeters","movingMs","maxSpeedKmh","durationMs"])
    assert.match(owner,new RegExp(field));
});
test("Android service warns locally, never starts hidden location work",()=>{
  const source=safety("SafetyLocationService.kt");
  assert.match(source,/showEventNotification\("Speed warning"/);
  assert.match(source,/ACTION_STOP/);
  assert.match(source,/START_NOT_STICKY/);
  assert.match(source,/POST_NOTIFICATIONS/);
  assert.doesNotMatch(source,/BOOT_COMPLETED|WorkManager/);
});
test("GPS and notification permission prompts remain distinct",()=>{
  const source=safety("KmcSafetyScreen.kt");
  assert.match(source,/ActivityResultContracts\.RequestMultiplePermissions/);
  assert.match(source,/val speedAlertPermission/);
  assert.match(source,/beginWithAlertPermission/);
  assert.match(source,/beginSession\(minutes, precision, limit\)/);
});
test("checkpoint radius, user stop and private route sketch are wired",()=>{
  const ui=safety("SafetyLocationUi.kt");
  const places=safety("SafetyPlacesUi.kt");
  const repo=safety("SafetyLocationRepository.kt");
  assert.match(places,/listOf\(10,25,50,100,200,500,1000\)/);
  assert.match(ui,/SafetyRouteSketch\(history\)/);
  assert.match(ui,/onStop/);
  assert.match(repo,/radiusMeters" to radiusMeters/);
  assert.match(repo,/fun savePlace/);
});
test("OS background location is explicit and gated, with foreground service",()=>{
  const manifest=read("app/src/main/AndroidManifest.xml");
  const screen=safety("KmcSafetyScreen.kt");
  const geofence=safety("SafetyGeofenceManager.kt");
  assert.match(manifest,/ACCESS_BACKGROUND_LOCATION/);
  assert.match(manifest,/FOREGROUND_SERVICE_LOCATION/);
  assert.match(screen,/onGeofenceMonitoring/);
  assert.match(geofence,/hasBackgroundPermission/);
});
