"use strict";

/** Consent-first location sharing. Never silently start or extend a session. */
const SAFETY_ID = /^[0-9]{8}$/;
const SESSION_ID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MAX_DURATION_MIN = 120;
const FRESH_MS = 2 * 60 * 1000;
const MAX_SAMPLE_AGE_MS = 120000;
const MIN_SAMPLE_SPACING_MS = 20000;
const HISTORY_MS = 30 * 24 * 60 * 60 * 1000;
const MAX_TIMELINE = 50;
const MAX_PLACES = 3;
const MIN_RADIUS = 10;
const MAX_RADIUS = 1000;
const safe = require("./safety_policy");

function exact(raw, keys) {
  return !!raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === keys.length &&
    keys.every(key => Object.prototype.hasOwnProperty.call(raw, key));
}
function isNumber(x, min, max) {
  return typeof x === "number" && Number.isFinite(x) && x >= min && x <= max;
}
function coordinates(lat, lon) {
  return isNumber(lat, -90, 90) && isNumber(lon, -180, 180);
}
function parseStart(raw) {
  const allowed = exact(raw, ["minutes", "precision"]) ||
    exact(raw, ["minutes", "precision", "speedLimitKmh"]);
  if (!allowed || ![15, 30, 60, 120].includes(raw.minutes) ||
      !["approximate", "precise"].includes(raw.precision)) return null;
  const speedLimitKmh = raw.speedLimitKmh == null ? null : raw.speedLimitKmh;
  if (speedLimitKmh !== null && (![40, 60, 80, 100, 120].includes(speedLimitKmh) ||
      raw.precision !== "precise")) return null;
  return {...raw, speedLimitKmh};
}
function parseSession(raw) {
  return exact(raw, ["sessionId"]) && SESSION_ID.test(raw.sessionId) ?
    {sessionId: raw.sessionId.toLowerCase()} : null;
}
function parsePoint(raw) {
  if (!(exact(raw, ["sessionId", "latitude", "longitude", "accuracyMeters", "sampledAtMs"]) ||
      exact(raw, ["sessionId", "latitude", "longitude", "accuracyMeters", "sampledAtMs",
        "batteryPercent", "charging"])) ||
      (raw.batteryPercent !== undefined && (!Number.isInteger(raw.batteryPercent) ||
        raw.batteryPercent < 0 || raw.batteryPercent > 100 || typeof raw.charging !== "boolean")) ||
      !SESSION_ID.test(raw.sessionId) || !coordinates(raw.latitude, raw.longitude) ||
      !isNumber(raw.accuracyMeters, 0, 2500) ||
      !Number.isSafeInteger(raw.sampledAtMs) || raw.sampledAtMs <= 0) return null;
  return {...raw, sessionId: raw.sessionId.toLowerCase()};
}
function parseHistory(raw) {
  if (exact(raw || {}, [])) return {beforeAtMs: null};
  return exact(raw, ["beforeAtMs"]) && Number.isSafeInteger(raw.beforeAtMs) &&
    raw.beforeAtMs > 0 ? {beforeAtMs: raw.beforeAtMs} : null;
}
function parseView(raw) {
  return exact(raw, ["targetMemberId"]) && SAFETY_ID.test(raw.targetMemberId) ? raw : null;
}
function parseJourney(raw) {
  if (!(exact(raw, ["targetMemberId"]) || exact(raw, ["targetMemberId", "beforeAtMs"])) ||
      !SAFETY_ID.test(raw.targetMemberId)) return null;
  if (raw.beforeAtMs !== undefined &&
      (!Number.isSafeInteger(raw.beforeAtMs) || raw.beforeAtMs <= 0)) return null;
  return {targetMemberId: raw.targetMemberId, beforeAtMs: raw.beforeAtMs || null};
}
function parsePlace(raw) {
  if (exact(raw, ["action", "placeId"]) && raw.action === "delete" &&
      /^[a-z0-9-]{1,40}$/.test(raw.placeId)) return raw;
  if (!(exact(raw, ["action", "placeId", "name", "latitude", "longitude", "radiusMeters"]) ||
      exact(raw, ["action", "placeId", "name", "address", "latitude", "longitude", "radiusMeters"])) ||
      (raw.address !== undefined && (typeof raw.address !== "string" ||
        raw.address.trim().length > 160 || /[<>\u0000-\u001f]/.test(raw.address))) ||
      raw.action !== "set" || !/^[a-z0-9-]{1,40}$/.test(raw.placeId) ||
      typeof raw.name !== "string" || !/^[\p{L}\p{M}\p{N} ,.'-]{1,45}$/u.test(raw.name.trim()) ||
      !coordinates(raw.latitude, raw.longitude) || !Number.isInteger(raw.radiusMeters) ||
      raw.radiusMeters < MIN_RADIUS || raw.radiusMeters > MAX_RADIUS) return null;
  return {...raw, name: raw.name.trim(), address: (raw.address || "").trim()};
}
function validSession(session, uid, id, now) {
  return session?.ownerUid === uid && session?.sessionId === id &&
    session.active === true && Number.isFinite(session.startsAtMs) &&
    Number.isFinite(session.expiresAtMs) && session.startsAtMs <= now &&
    session.expiresAtMs > now && session.expiresAtMs - session.startsAtMs <= MAX_DURATION_MIN * 60000;
}
function normalizePoint(point, mode) {
  // Always round server-side. Approximate mode deliberately reduces precision (~100-110m).
  const decimals = mode === "precise" ? 5 : 3;
  return {latitude: Number(point.latitude.toFixed(decimals)),
    longitude: Number(point.longitude.toFixed(decimals)),
    accuracyMeters: Math.round(Math.max(point.accuracyMeters, mode === "precise" ? 0 : 150))};
}
function freshPoint(session, now) {
  return !!session && Number.isFinite(session.latestAtMs) && session.latestAtMs <= now &&
    now - session.latestAtMs <= FRESH_MS &&
    coordinates(session.latitude, session.longitude) &&
    isNumber(session.accuracyMeters, 0, 2500);
}
function distanceMeters(lat1, lon1, lat2, lon2) {
  const rad = deg => deg * Math.PI / 180;
  const dLat = rad(lat2 - lat1), dLon = rad(lon2 - lon1);
  const a = Math.sin(dLat/2)**2 + Math.cos(rad(lat1))*Math.cos(rad(lat2))*Math.sin(dLon/2)**2;
  return 6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0, 1-a)));
}
function insidePlace(position, place) {
  // No inference inside ambiguous accuracy band. Avoid false arrival/departure.
  const distance = distanceMeters(position.latitude, position.longitude, place.latitude, place.longitude);
  if (distance + position.accuracyMeters < place.radiusMeters) return true;
  if (distance - position.accuracyMeters > place.radiusMeters) return false;
  return null;
}
module.exports = {safe, SAFETY_ID, SESSION_ID, MAX_DURATION_MIN, FRESH_MS,
  MAX_SAMPLE_AGE_MS, MIN_SAMPLE_SPACING_MS, HISTORY_MS, MAX_TIMELINE, MAX_PLACES,
  exact, isNumber, coordinates, parseStart, parseSession, parsePoint, parseHistory, parseView, parseJourney, parsePlace,
  validSession, normalizePoint, freshPoint, distanceMeters, insidePlace};
