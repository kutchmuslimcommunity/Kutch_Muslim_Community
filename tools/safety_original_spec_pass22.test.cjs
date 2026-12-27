"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = relative => fs.readFileSync(path.join(__dirname, "..", relative), "utf8");
const ui = file => read(`app/src/main/java/com/kutchmuslim/enterprise/features/safety/${file}`);

test("original four tracking modes are transmitted and reviewed", () => {
  const policy = read("functions/safety_policy.js");
  const screen = ui("SafetyUi.kt");
  const repo = ui("SafetyRepository.kt");
  for (const mode of ["Standard", "Child", "Elderly", "Emergency"]) {
    assert.match(policy, new RegExp(`\\b${mode}\\b`));
    assert.match(repo, new RegExp(`\\b${mode}\\b`));
  }
  assert.match(screen, /confirmInvite/);
  assert.match(screen, /Pending tracking approvals/);
  assert.match(repo, /"mode" to mode/);
});
test("People Tracking Me list has no in-list revoke/edit/delete action", () => {
  const src = ui("SafetyUi.kt");
  const records = src.slice(src.indexOf('if (!familyMapOpen || tab == 1) items('), src.indexOf('confirmInvite) {'));
  assert.ok(records.length > 100, "relationship list rendered");
  assert.match(records, /relationship\.direction == "outgoing"/);
  assert.doesNotMatch(records, /relationship\.direction == "incoming"[^]*?onRevoke\(/);
  assert.match(src, /Sharing and privacy controls/);
  assert.match(src, /Pending tracking approvals/);
});
test("viewer journey is bounded to current consenting session", () => {
  const src = read("functions/safety_location.js");
  assert.match(src, /const journey = call\(/);
  assert.match(src, /Tracking consent was revoked/);
  assert.match(src, /session\.startsAtMs/);
  assert.match(src, /approvedAtMs/);
  assert.match(src, /session\.active !== true/);
  assert.match(src, /P\.freshPoint\(session, now\)/);
  assert.match(src, /const allowedSinceMs/);
});
test("map and member detail tabs match original layout", () => {
  const map = ui("SafetyFamilyMapUi.kt");
  const details = ui("SafetyMemberDetailsUi.kt");
  for (const target of ["GoogleMap", "Marker", "Polyline", "Circle", "onMarkerTap"]) {
    assert.match(map, new RegExp(target));
  }
  for (const tab of ["Timeline", "Places", "Analytics", "Geofence"]) {
    assert.match(details, new RegExp(tab));
  }
  assert.match(details, /Slider\(/);
});
test("safe places allow editing, own and approved member positions, and 10–1000 metre radius", () => {
  const p = ui("SafetyPlacesUi.kt");
  const policy = read("functions/safety_location_policy.js");
  assert.match(p, /onUpdate/);
  assert.match(p, /onDelete/);
  assert.match(p, /myLocation/);
  assert.match(p, /viewedPositions/);
  assert.match(p, /in 10\.\.1000/);
  assert.match(policy, /10/);
  assert.match(policy, /1000/);
});
test("OS geofences require explicit background permission and a visible timed share", () => {
  const manifest = read("app/src/main/AndroidManifest.xml");
  const manager = ui("SafetyGeofenceManager.kt");
  const screen = ui("KmcSafetyScreen.kt");
  assert.match(manifest, /ACCESS_BACKGROUND_LOCATION/);
  assert.match(manifest, /SafetyGeofenceReceiver/);
  assert.match(manager, /ACCESS_FINE_LOCATION/);
  assert.match(manager, /ACCESS_BACKGROUND_LOCATION/);
  assert.match(manager, /GEOFENCE_TRANSITION_ENTER/);
  assert.match(manager, /GEOFENCE_TRANSITION_EXIT/);
  assert.match(manager, /remaining/);
  assert.match(screen, /onGeofenceMonitoring/);
});
test("SOS has explicit confirmation and records only verified recipient access", () => {
  const screen = ui("KmcSafetyScreen.kt");
  const src = read("functions/safety.js");
  assert.match(ui("SafetyConfirmationsUi.kt"), /Confirm emergency SOS/);
  assert.match(screen, /SafetySignalConfirmationUi\(/);
  assert.match(screen, /findFreshSosLocation/);
  assert.match(src, /const publish = call/);
  assert.match(src, /watcherUids/);
  assert.match(src, /const acknowledgeSos = call/);
  assert.match(src, /canReadSignal/);
  assert.match(src, /deliveryConfirmed: false/);
});
test("no hot polling or silently restarting background tracking", () => {
  const controller = ui("KmcSafetyScreen.kt");
  const service = ui("SafetyLocationService.kt");
  const selected = controller.slice(controller.indexOf('LaunchedEffect(verifiedUid, selectedLiveView)'), controller.indexOf('fun loadMemberJourney('));
  assert.match(selected, /delay\(20000L\)/);
  assert.match(controller, /SafetyLocationService\.stop\(context\)/);
  assert.match(service, /START_NOT_STICKY/);
  assert.doesNotMatch(service, /BOOT_COMPLETED|WorkManager/);
});
