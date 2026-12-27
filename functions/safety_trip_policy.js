"use strict";

/** Pure, conservative trip analysis. Advisory estimates only; not proof of driving or speed. */
const {distanceMeters, coordinates} = require("./safety_location_policy");
const LIMITS = Object.freeze([40, 60, 80, 100, 120]);
const MAX_ACCURACY_M = 60;
const MIN_STEP_MS = 20000;
const MAX_STEP_MS = 120000;
const MAX_PLAUSIBLE_KMH = 180;
const STOP_MIN_MS = 120000;
const STOP_RADIUS_M = 100;
const SPEED_ALERT_COOLDOWN_MS = 5 * 60000;

function limit(value) {
  return value == null ? null : LIMITS.includes(value) ? value : undefined;
}
function finitePoint(point) {
  return coordinates(point?.latitude, point?.longitude) &&
    typeof point?.accuracyMeters === "number" && Number.isFinite(point.accuracyMeters) &&
    point.accuracyMeters >= 0 && point.accuracyMeters <= MAX_ACCURACY_M &&
    Number.isSafeInteger(point.atMs) && point.atMs > 0;
}
function reliableStep(oldPoint, point) {
  if (!finitePoint(oldPoint) || !finitePoint(point)) return null;
  const dt = point.atMs - oldPoint.atMs;
  if (dt < MIN_STEP_MS || dt > MAX_STEP_MS) return null;
  const distance = distanceMeters(oldPoint.latitude, oldPoint.longitude,
    point.latitude, point.longitude);
  const uncertainty = Math.max(30, oldPoint.accuracyMeters + point.accuracyMeters);
  const effectiveDistance = distance <= uncertainty ? 0 : distance;
  const kmh = 3600 * effectiveDistance / dt;
  if (!Number.isFinite(kmh) || kmh > MAX_PLAUSIBLE_KMH) return null;
  return {distanceMeters: effectiveDistance, speedKmh: Math.round(kmh * 10) / 10,
    elapsedMs: dt};
}
function previousPoint(session) {
  const point = {latitude: session.latitude, longitude: session.longitude,
    accuracyMeters: session.accuracyMeters, atMs: session.latestAtMs};
  return finitePoint(point) ? point : null;
}
/**
 * Only trusted precise samples contribute to trips. When accuracy is poor the
 * motion state is reset to prevent false warnings and invented arrival times.
 */
function evolve(session, current, now) {
  const out = {
    distanceMeters: Number.isFinite(session.distanceMeters) ? session.distanceMeters : 0,
    movingMs: Number.isFinite(session.movingMs) ? session.movingMs : 0,
    stationaryMs: Number.isFinite(session.stationaryMs) ? session.stationaryMs : 0,
    maxSpeedKmh: Number.isFinite(session.maxSpeedKmh) ? session.maxSpeedKmh : 0,
    currentSpeedKmh: null, speedAlertStreak: 0,
    lastSpeedAlertAtMs: Number.isFinite(session.lastSpeedAlertAtMs) ? session.lastSpeedAlertAtMs : 0,
    stopCandidate: session.stopCandidate || null,
    confirmedStop: session.confirmedStop || null
  };
  const events = [];
  let alert = false;
  const speedLimitKmh = limit(session.speedLimitKmh);
  if (speedLimitKmh === undefined || session.precision !== "precise")
    return {state: out, events, alert, speedKmh: null};
  const point = {...current, atMs: now};
  const step = reliableStep(previousPoint(session), point);
  if (!step) {
    const previous = previousPoint(session);
    if (!previous || point.atMs - previous.atMs > MAX_STEP_MS) {
      out.stopCandidate = null;
      out.confirmedStop = null;
    }
    return {state: out, events, alert, speedKmh: null};
  }
  // A long GPS outage must not be counted as continuous stationary time.
  out.distanceMeters += step.distanceMeters;
  out.currentSpeedKmh = step.speedKmh;
  out.maxSpeedKmh = Math.max(out.maxSpeedKmh, step.speedKmh);
  const slow = step.speedKmh <= 4;
  if (slow) out.stationaryMs += step.elapsedMs;
  else out.movingMs += step.elapsedMs;

  if (speedLimitKmh != null && step.speedKmh > speedLimitKmh + 5) {
    out.speedAlertStreak = (session.speedAlertStreak || 0) + 1;
    if (out.speedAlertStreak >= 2 &&
        now - out.lastSpeedAlertAtMs >= SPEED_ALERT_COOLDOWN_MS) {
      alert = true;
      out.lastSpeedAlertAtMs = now;
    }
  }

  const oldStop = session.confirmedStop;
  if (oldStop && coordinates(oldStop.latitude, oldStop.longitude) &&
      Number.isSafeInteger(oldStop.startedAtMs) &&
      distanceMeters(oldStop.latitude, oldStop.longitude, point.latitude,
        point.longitude) > STOP_RADIUS_M + point.accuracyMeters) {
    const durationMs = Math.max(0, now - oldStop.startedAtMs);
    events.push({kind: "departure", place: "Auto-detected stop",
      arrivedAtMs: oldStop.startedAtMs, durationMs,
      latitude: oldStop.latitude, longitude: oldStop.longitude});
  } else if (oldStop) {
    out.confirmedStop = oldStop;
  }

  if (!slow && !out.confirmedStop) out.stopCandidate = null;
  if (slow && !out.confirmedStop) {
    const candidate = session.stopCandidate;
    const candidateValid = candidate && Number.isSafeInteger(candidate.startedAtMs) &&
      coordinates(candidate.latitude, candidate.longitude) &&
      distanceMeters(candidate.latitude, candidate.longitude, point.latitude,
        point.longitude) <= STOP_RADIUS_M - point.accuracyMeters;
    out.stopCandidate = candidateValid ? candidate : {
      latitude: point.latitude, longitude: point.longitude,
      startedAtMs: point.atMs - step.elapsedMs
    };
    if (now - out.stopCandidate.startedAtMs >= STOP_MIN_MS) {
      out.confirmedStop = {...out.stopCandidate};
      events.push({kind: "arrival", place: "Auto-detected stop",
        arrivedAtMs: out.confirmedStop.startedAtMs,
        latitude: out.confirmedStop.latitude, longitude: out.confirmedStop.longitude});
      out.stopCandidate = null;
    }
  }
  return {state: out, events, alert, speedKmh: step.speedKmh};
}
function evaluatePlaces(items, point, now, insidePlace) {
  const updated = {...items}, events = [];
  let changed = false;
  for (const [id, item] of Object.entries(items)) {
    if (!item || typeof item.name !== "string" || !coordinates(item.latitude, item.longitude) ||
        !Number.isInteger(item.radiusMeters) || item.radiusMeters < 10 || item.radiusMeters > 1000)
      continue;
    const inside = insidePlace(point, item);
    if (inside === null || inside === item.inside) continue;
    const entry = {...item, inside, evaluatedAtMs: now};
    if (inside) {
      entry.enteredAtMs = now;
      events.push({kind: "arrival", place: item.name, placeId: id, arrivedAtMs: now});
    } else if (item.inside === true) {
      const enteredAtMs = Number.isSafeInteger(item.enteredAtMs) ? item.enteredAtMs : now;
      events.push({kind: "departure", place: item.name, placeId: id,
        arrivedAtMs: enteredAtMs, durationMs: Math.max(0, now - enteredAtMs)});
      entry.enteredAtMs = null;
    }
    updated[id] = entry;
    changed = true;
  }
  return {items: updated, events, changed};
}
module.exports = {LIMITS, STOP_MIN_MS, limit, finitePoint, reliableStep, evolve, evaluatePlaces};
