"use strict";

// Safety relationships are opt-in. The watcher requests; the person being watched
// decides. Nobody, including admins, may approve consent on another user's behalf.
const MEMBER_ID = /^[0-9]{8}$/;
const UUID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MAX_RELATIONSHIPS = 30;
const TRACKING_MODES = Object.freeze(["Standard", "Child", "Elderly", "Emergency"]);
const REQUEST_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;
const SIGNAL_LIFETIME_MS = 12 * 60 * 60 * 1000;

function safetyStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SAFETY_V2 === "true" && env.KMC_SAFETY_STAGING_PROJECT_ID === id;
}
function exact(raw, fields) {
  return !!raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === fields.length &&
    fields.every(key => Object.prototype.hasOwnProperty.call(raw, key));
}
function parseRequest(raw) {
  if (!(exact(raw, ["requestId", "targetMemberId"]) ||
      exact(raw, ["requestId", "targetMemberId", "mode"])) ||
      !UUID.test(raw.requestId) || !MEMBER_ID.test(raw.targetMemberId) ||
      (raw.mode != null && !TRACKING_MODES.includes(raw.mode))) return null;
  return {requestId: raw.requestId.toLowerCase(), targetMemberId: raw.targetMemberId,
    mode: raw.mode || "Standard"};
}
function parseDecision(raw) {
  if (!exact(raw, ["requestId", "decision"]) || !UUID.test(raw.requestId) ||
    !["accept", "reject"].includes(raw.decision)) return null;
  return {requestId: raw.requestId.toLowerCase(), decision: raw.decision};
}
function parseRevoke(raw) {
  return exact(raw, ["requestId"]) && UUID.test(raw.requestId) ?
    {requestId: raw.requestId.toLowerCase()} : null;
}
function parseSignal(raw) {
  if (exact(raw, ["kind"]) && ["SAFE", "HELP", "SOS"].includes(raw.kind))
    return {kind: raw.kind};
  if (!exact(raw, ["kind", "location"]) || raw.kind !== "SOS") return null;
  const point = raw.location;
  if (!(exact(point, ["latitude", "longitude", "accuracyMeters", "sampledAtMs"]) ||
      exact(point, ["latitude", "longitude", "accuracyMeters", "sampledAtMs",
        "batteryPercent", "speedKmh"])) ||
      (point.batteryPercent !== undefined && (!Number.isInteger(point.batteryPercent) ||
        point.batteryPercent < 0 || point.batteryPercent > 100 ||
        typeof point.speedKmh !== "number" || !Number.isFinite(point.speedKmh) ||
        point.speedKmh < 0 || point.speedKmh > 180)) ||
      typeof point.latitude !== "number" || !Number.isFinite(point.latitude) ||
      point.latitude < -90 || point.latitude > 90 ||
      typeof point.longitude !== "number" || !Number.isFinite(point.longitude) ||
      point.longitude < -180 || point.longitude > 180 ||
      typeof point.accuracyMeters !== "number" || !Number.isFinite(point.accuracyMeters) ||
      point.accuracyMeters < 0 || point.accuracyMeters > 1000 ||
      !Number.isSafeInteger(point.sampledAtMs) || point.sampledAtMs <= 0) return null;
  return {kind: "SOS", location: point};
}
function parseSosAck(raw) {
  return exact(raw, ["targetMemberId", "sosAtMs"]) &&
    MEMBER_ID.test(raw.targetMemberId) && Number.isSafeInteger(raw.sosAtMs) &&
    raw.sosAtMs > 0 ? raw : null;
}
function parseEmpty(raw) {return exact(raw || {}, []) ? {} : null;}
function validPushToken(token) {
  return typeof token === "string" && token.length >= 80 && token.length <= 2048 &&
    /^[A-Za-z0-9_:\-]+$/.test(token);
}
function parsePushOptIn(raw) {
  if (exact(raw, ["enabled"]) && raw.enabled === false) return {enabled:false};
  if (exact(raw, ["enabled", "token"]) && raw.enabled === true &&
      validPushToken(raw.token)) return {enabled:true, token:raw.token};
  return null;
}
// Expired invitations must not occupy the inbox or prevent a renewed request.
// Missing expiry metadata is treated conservatively as active pending (legacy).
function activeInvitation(row, now) {
  if (!row) return false;
  if (row.status === "accepted") return true;
  if (row.status !== "pending") return false;
  return !Number.isSafeInteger(row.expiresAtMs) || row.expiresAtMs > now;
}
function canReadSignal(relation, watcherUid, targetUid, now) {
  return relation?.requesterUid === watcherUid && relation?.targetUid === targetUid &&
    relation.status === "accepted" && relation?.approvedAtMs > 0 &&
    Number.isFinite(relation.approvedAtMs) && relation.approvedAtMs <= now;
}
function freshSignal(signal, ownerUid, now) {
  return signal?.ownerUid === ownerUid && ["SAFE", "HELP", "SOS"].includes(signal.kind) &&
    Number.isFinite(signal.atMs) && signal.atMs <= now &&
    now - signal.atMs <= SIGNAL_LIFETIME_MS;
}
function publicRelation(record, uid, now) {
  const incoming = record.targetUid === uid;
  const otherId = incoming ? record.requesterMemberId : record.targetMemberId;
  return {requestId: record.requestId, direction: incoming ? "incoming" : "outgoing",
    memberId: otherId, mode: TRACKING_MODES.includes(record.mode) ? record.mode : "Standard",
    status: record.status === "pending" && now > record.expiresAtMs ? "expired" : record.status};
}
module.exports = {MEMBER_ID, UUID, MAX_RELATIONSHIPS, TRACKING_MODES, REQUEST_LIFETIME_MS,
  SIGNAL_LIFETIME_MS, exact, safetyStagingAllowed, parseRequest, parseDecision,
  parseRevoke, parseSignal, parseSosAck, parseEmpty, parsePushOptIn, validPushToken,
  activeInvitation, canReadSignal, freshSignal, publicRelation};
