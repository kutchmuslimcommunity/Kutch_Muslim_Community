"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..", "app", "src", "main", "java",
  "com", "kutchmuslim", "enterprise", "features", "safety");
const source = file => fs.readFileSync(path.join(root, file), "utf8");

test("explicit local Stop purges encrypted queue even when no running service exists", () => {
  const service = source("SafetyLocationService.kt");
  const queue = source("SafetyOfflineQueue.kt");
  const stop = service.slice(service.indexOf("fun stop(context: Context)"),
    service.indexOf("override fun onBind"));
  assert.match(stop, /SafetyOfflineQueue\.clearAll\(context\)/);
  assert.match(stop, /SafetyGeofenceManager\.unregister\(context\)/);
  assert.match(stop, /SafetyMotionRecognition\.unregister\(context\)/);
  assert.match(stop, /context\.stopService/);
  assert.match(queue, /fun clearAll\(context: Context\): Boolean/);
  assert.match(queue, /\.edit\(\)\.clear\(\)\.commit\(\)/);
});

test("expired, revoked or manually stopped session clears queued samples", () => {
  const service = source("SafetyLocationService.kt");
  const cleanup = service.slice(service.indexOf("private fun endSession("),
    service.indexOf("override fun onDestroy"));
  assert.match(cleanup, /queue\?\.clear\(\)/);
  assert.match(cleanup, /SafetyGeofenceManager\.unregister\(this\)/);
  assert.match(cleanup, /SafetyMotionRecognition\.unregister\(this\)/);
  assert.match(cleanup, /stopSelf\(\)/);
});

test("unexpected Android shutdown keeps encrypted samples for manual authorized Resume", () => {
  const service = source("SafetyLocationService.kt");
  const destruction = service.slice(service.indexOf("override fun onDestroy"),
    service.indexOf("private fun createNotificationChannel"));
  assert.doesNotMatch(destruction, /SafetyOfflineQueue\.clearAll\(this\)|queue\?\.clear\(\)/);
  assert.match(destruction, /SafetyGeofenceManager\.unregister\(this\)/);
  assert.match(destruction, /SafetyMotionRecognition\.unregister\(this\)/);
});

test("malformed or partial backend acknowledgements never complete a batch", () => {
  const repository = source("SafetyLocationRepository.kt");
  const validator = source("SafetyBatchAcknowledgement.kt");
  assert.match(repository, /SafetyBatchAcknowledgement\.matches\(samples\.map \{ it\.id \}, rawAck\)/);
  assert.match(repository, /done\(SendFeedback\(SendResult\.STOP\)\)/);
  assert.match(validator, /rawAcknowledgements\.size != sentIds\.size/);
  assert.match(validator, /acknowledged == sentIds\.toSet\(\)/);
});
