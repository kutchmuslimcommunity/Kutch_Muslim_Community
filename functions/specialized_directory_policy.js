"use strict";

const { activePrivacyOwner } = require("./member_privacy_policy");
const { ageFromDob } = require("./specialized_projection");

const TYPES = new Set(["career", "matrimonial"]);
const UID_PATTERN = /^[A-Za-z0-9_-]{8,128}$/;
const COMMON_FIELDS = Object.freeze([
  "uid", "memberId", "name", "surname", "gender", "samaj", "taluka",
  "cityVillage", "type", "verified"
]);
const TYPE_FIELDS = Object.freeze({
  career: Object.freeze([
    "jobTitle", "industry", "employmentType", "workMode", "locationScope", "education"
  ]),
  matrimonial: Object.freeze([
    "age", "maritalStatus", "education", "occupation", "heightCm",
    "partnerAgeMin", "partnerAgeMax", "partnerLocation", "photosConsented"
  ])
});

/** Reject unexpected parameters and malformed cursors rather than coercing them. */
function parseSpecializedDirectoryRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.getPrototypeOf(raw) !== Object.prototype ||
      Object.keys(raw).some(key => !["type", "limit", "cursor"].includes(key)) ||
      !TYPES.has(raw.type)) return null;
  const limit = raw.limit === undefined ? 15 : raw.limit;
  const cursor = raw.cursor === undefined || raw.cursor === null ? "" : raw.cursor;
  if (!Number.isSafeInteger(limit) || limit < 1 || limit > 25 ||
      typeof cursor !== "string" ||
      (cursor !== "" && !new RegExp(`^${raw.type}_[A-Za-z0-9_-]{8,128}$`).test(cursor))) return null;
  return { type: raw.type, limit, cursor };
}

/** An OTP-activated, currently linked adult account may view specialized listings. */
function eligibleSpecializedViewer(uid, member, authUser, now = new Date()) {
  return activePrivacyOwner(uid, member, authUser) &&
    (ageFromDob(member.dob, now) ?? -1) >= 18 &&
    member.isAlive !== false &&
    !["No", "no", "false", "Deceased"].includes(member.isAlive);
}

/** Final response allowlist: never return a raw Firestore projection document. */
function publicDirectoryEntry(type, record) {
  if (!TYPES.has(type) || !record || typeof record !== "object" ||
      !UID_PATTERN.test(record.uid || "") || record.type !== type ||
      !/^[0-9]{8}$/.test(record.memberId || "") ||
      typeof record.name !== "string" || !record.name.trim()) return null;
  const fields = [...COMMON_FIELDS, ...TYPE_FIELDS[type]];
  const result = {};
  for (const key of fields) {
    const value = record[key];
    if (key === "verified") result[key] = false; // never advertise self-verification
    else if (key === "photosConsented") result[key] = value === true;
    else if (key === "age") {
      if (Number.isSafeInteger(value) && value >= 18 && value <= 125) result[key] = value;
    } else if (typeof value === "string") result[key] = value;
  }
  return result;
}

module.exports = {
  parseSpecializedDirectoryRequest, eligibleSpecializedViewer, publicDirectoryEntry,
  UID_PATTERN
};
