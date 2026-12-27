"use strict";

const {FOUNDER, validScope, withinScope} = require("./admin_desk_policy");
const {parseStepUp} = require("./admin_step_up_policy");

const REQUEST_ID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MEMBER_ID = /^[0-9]{8}$/;
const ALLOWED_ROLES = new Set(["master", "admin", "subadmin"]);
const SCOPE_KEYS = ["level", "samaj", "taluka", "cityVillage"];

function exact(raw, names) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === names.length &&
    Object.keys(raw).every(key => names.includes(key));
}

function parseProposal(raw) {
  if (!exact(raw, ["requestId", "kind", "targetMemberId", "role", "scope", "stepUp"]) ||
    !parseStepUp(raw.stepUp) ||
    !REQUEST_ID.test(raw.requestId) || !["grant", "revoke"].includes(raw.kind) ||
    !MEMBER_ID.test(raw.targetMemberId) || raw.targetMemberId === FOUNDER ||
    !ALLOWED_ROLES.has(raw.role) || !exact(raw.scope, SCOPE_KEYS)) return null;
  const scope = Object.fromEntries(SCOPE_KEYS.map(key => [key, raw.scope[key]]));
  if (!validScope(scope)) return null;
  return {...raw, scope};
}

function parseDecision(raw) {
  if (!exact(raw, ["requestId", "decision", "stepUp"]) || !parseStepUp(raw.stepUp) ||
    !REQUEST_ID.test(raw.requestId) ||
    !["approve", "reject"].includes(raw.decision)) return null;
  return {...raw};
}

function parseQueue(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
    Object.keys(raw).some(key => !["cursor", "limit"].includes(key))) return null;
  const limit = raw.limit ?? 10;
  const cursor = raw.cursor ?? "";
  if (!Number.isInteger(limit) || limit < 1 || limit > 10 ||
    typeof cursor !== "string" || (cursor && !REQUEST_ID.test(cursor))) return null;
  return {limit, cursor};
}

function authorityCanManage(actor, role, scope) {
  if (!actor || actor.status !== "active" || !validScope(actor) ||
    !ALLOWED_ROLES.has(role) || !validScope(scope) || !withinScope(actor, scope)) return false;
  if (actor.role === "master") return true;
  return actor.role === "admin" && role === "subadmin";
}

function sameScope(a, b) {return SCOPE_KEYS.every(key => a?.[key] === b?.[key]);}

function projection(row) {
  return {requestId: row.requestId, kind: row.kind, status: row.status,
    targetMemberId: row.targetMemberId, role: row.role,
    level: row.scope.level, samaj: row.scope.samaj, taluka: row.scope.taluka,
    cityVillage: row.scope.cityVillage};
}

module.exports = {REQUEST_ID, parseProposal, parseDecision, parseQueue,
  authorityCanManage, sameScope, projection};
