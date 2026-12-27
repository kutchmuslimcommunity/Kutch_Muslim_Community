"use strict";
/** Bounded, privacy-first recovery of samples from an explicitly started session. */
const P = require("./safety_location_policy");
const MAX_BATCH = 10;
const OFFLINE_WINDOW_MS = 90 * 60 * 1000;
const SAMPLE_ID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MODES = new Set(["walking", "running", "cycling", "in_vehicle", "still", "unknown"]);
function parse(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).sort().join() !== "samples,sessionId" ||
      !P.SESSION_ID.test(raw.sessionId) || !Array.isArray(raw.samples) ||
      raw.samples.length < 1 || raw.samples.length > MAX_BATCH) return null;
  const items = [];
  let lastAt = 0;
  const seen = new Set();
  for (const sample of raw.samples) {
    if (!sample || typeof sample !== "object" || Array.isArray(sample)) return null;
    const keys = Object.keys(sample).sort();
    if (keys.some(k => !["id","sampledAtMs","latitude","longitude","accuracyMeters",
      "batteryPercent","charging","transportMode","modeConfidence","timezoneOffsetMinutes"].includes(k))) return null;
    if (!SAMPLE_ID.test(sample.id) || seen.has(sample.id) ||
        !P.coordinates(sample.latitude, sample.longitude) ||
        !P.isNumber(sample.accuracyMeters,0,2500) ||
        !Number.isSafeInteger(sample.sampledAtMs) || sample.sampledAtMs <= lastAt ||
        (sample.batteryPercent != null && (!Number.isInteger(sample.batteryPercent) ||
          sample.batteryPercent < 0 || sample.batteryPercent > 100 ||
          typeof sample.charging !== "boolean")) ||
        (sample.timezoneOffsetMinutes != null &&
          (!Number.isInteger(sample.timezoneOffsetMinutes) ||
            sample.timezoneOffsetMinutes < -840 || sample.timezoneOffsetMinutes > 840)) ||
        (sample.transportMode != null && (!MODES.has(sample.transportMode) ||
          !Number.isInteger(sample.modeConfidence) ||
          sample.modeConfidence < 0 || sample.modeConfidence > 100))) return null;
    seen.add(sample.id); lastAt = sample.sampledAtMs;
    items.push({ ...sample, id:sample.id.toLowerCase(),
      transportMode: sample.transportMode || "unknown",
      modeConfidence: sample.modeConfidence ?? 0,
      timezoneOffsetMinutes:sample.timezoneOffsetMinutes ?? null });
  }
  return {sessionId:raw.sessionId.toLowerCase(), samples:items};
}
function withinSession(item, session, now) {
  return item.sampledAtMs >= session.startsAtMs &&
    item.sampledAtMs < session.expiresAtMs && item.sampledAtMs <= now + 10000 &&
    item.sampledAtMs >= now - OFFLINE_WINDOW_MS;
}
function nighttime(sampledAtMs, timezoneOffsetMin) {
  if (!Number.isInteger(timezoneOffsetMin) || timezoneOffsetMin < -840 ||
      timezoneOffsetMin > 840) return false;
  const hour = new Date(sampledAtMs + timezoneOffsetMin*60000).getUTCHours();
  return hour >= 23 || hour < 5;
}
module.exports={MAX_BATCH,OFFLINE_WINDOW_MS,MODES,parse,withinSession,nighttime};
