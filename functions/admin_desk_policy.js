"use strict";

const {activePrivacyOwner} = require("./member_privacy_policy");

const FOUNDER = "10527658";
const ROLES = new Set(["master", "admin", "subadmin"]);
const LEVELS = ["community", "samaj", "taluka", "village"];
const MEMBER_ID = /^[0-9]{8}$/;
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const PLACE = /^[^\u0000-\u001f\u007f]{1,100}$/;

function adminStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_ADMIN_DESK_V2 === "true" &&
    env.KMC_ADMIN_STAGING_PROJECT_ID === id;
}

function validScope(record) {
  if (!record || !LEVELS.includes(record.level)) return false;
  const samaj = record.samaj || "";
  const taluka = record.taluka || "";
  const cityVillage = record.cityVillage || "";
  const valid = value => typeof value === "string" &&
    (value === "" || (value.trim() === value && PLACE.test(value)));
  if (![samaj, taluka, cityVillage].every(valid)) return false;
  switch (record.level) {
    case "community": return !samaj && !taluka && !cityVillage;
    case "samaj": return !!samaj && !taluka && !cityVillage;
    case "taluka": return !!samaj && !!taluka && !cityVillage;
    case "village": return !!samaj && !!taluka && !!cityVillage;
    default: return false;
  }
}

/** Assignment is a server-maintained document, not a profile role or client claim. */
function authorizedAdmin(uid, authUser, profile, assignment) {
  if (!UID.test(uid || "") || !activePrivacyOwner(uid, profile, authUser) ||
      authUser.customClaims?.communityAdminDeskV2 !== true ||
      assignment?.uid !== uid || assignment.status !== "active" ||
      assignment.memberId !== profile.memberId ||
      !MEMBER_ID.test(assignment.memberId) || !ROLES.has(assignment.role) ||
      !validScope(assignment)) return false;
  if (assignment.memberId === FOUNDER) {
    return assignment.role === "master" && assignment.level === "community" &&
      assignment.protectedFounder === true;
  }
  return assignment.protectedFounder !== true;
}

function withinScope(viewer, target) {
  if (!validScope(viewer) || !validScope(target)) return false;
  if (viewer.level === "community") return true;
  if (viewer.samaj !== target.samaj) return false;
  if (viewer.level === "samaj") return true;
  if (viewer.taluka !== target.taluka) return false;
  return viewer.level === "taluka" || viewer.cityVillage === target.cityVillage;
}

function canViewAssignment(viewer, target) {
  if (!viewer || !target || target.status !== "active" ||
      !ROLES.has(target.role) || !MEMBER_ID.test(target.memberId || "") ||
      !withinScope(viewer, target)) return false;
  if (viewer.uid === target.uid) return true;
  if (viewer.role === "master") return true;
  return viewer.role === "admin" && target.role === "subadmin";
}

function parseAdminList(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(key => !["cursor", "limit"].includes(key))) return null;
  const limit = raw.limit === undefined ? 20 : raw.limit;
  const cursor = raw.cursor === undefined ? "" : raw.cursor;
  if (!Number.isInteger(limit) || limit < 1 || limit > 20 ||
      typeof cursor !== "string" || (cursor && !UID.test(cursor))) return null;
  return {limit, cursor};
}

function safeAssignment(assignment) {
  return {id: assignment.memberId, memberId: assignment.memberId,
    role: assignment.role, level: assignment.level, samaj: assignment.samaj || "",
    taluka: assignment.taluka || "", cityVillage: assignment.cityVillage || "",
    protectedFounder: assignment.memberId === FOUNDER};
}

module.exports = {FOUNDER, adminStagingAllowed, validScope, authorizedAdmin,
  withinScope, canViewAssignment, parseAdminList, safeAssignment};
