"use strict";

const {validateBilingualMap} = require("./bilingual_entry_policy");

// The canonical field names remain compatible with the existing institution UI.
const CATEGORIES = Object.freeze({masjids: "masjids", madresas: "madresas", trusts: "trusts"});
const COMMON = Object.freeze({
  name: 120, taluka: 80, cityVillage: 120, waqfNo: 90,
  contactNo: 10, latitude: 32, longitude: 32
});
const TYPES = Object.freeze({
  masjids: Object.freeze({area: 160, imamName: 120, mutawalliName: 120, capacity: 7}),
  madresas: Object.freeze({maulanaName: 120, courses: 500, totalStudents: 7,
    madresaType: 120, timings: 120, morningTimings: 120, eveningTimings: 120,
    email: 160, website: 250, facilities: 500}),
  // Trust fields use the same validated publication policy as other institutions.
  trusts: Object.freeze({registrationNo: 90, trustType: 120, chairpersonName: 120,
    secretaryName: 120, address: 500, services: 500, email: 160, website: 250})
});
const PRAYERS = Object.freeze(["fajr", "zuhr", "asr", "maghrib", "isha", "juma"]);
const TALUKAS = new Set(["Abdasa", "Anjar", "Bhachau", "Bhuj", "Gandhidham", "Lakhpat",
  "Mandvi", "Mundra", "Nakhatrana", "Rapar"]);
const EDIT_BILINGUAL = Object.freeze({name: 120, cityVillage: 120, area: 160,
  imamName: 120, mutawalliName: 120, maulanaName: 120, courses: 500,
  madresaType: 120, facilities: 500, trustType: 120, chairpersonName: 120,
  secretaryName: 120, address: 500, services: 500});
const DOC_ID = /^[A-Za-z0-9_-]{1,128}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const FORBIDDEN = /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/;
const DATE_TIME = /^(0?[1-9]|1[0-2]):[0-5][0-9] (AM|PM)$/;
const PUBLIC_STATES = new Set(["approved", "published", "active"]);
const REJECT_REASONS = new Set(["DUPLICATE", "INVALID", "UNVERIFIED", "INAPPROPRIATE"]);

function institutionFields(category) {
  if (!Object.hasOwn(CATEGORIES, category)) return null;
  const fields = {...COMMON, ...TYPES[category]};
  if (category === "trusts") delete fields.waqfNo;
  if (category === "masjids") for (const prayer of PRAYERS) {
    fields[`${prayer}Azan`] = 8;
    fields[`${prayer}Jamat`] = 8;
  }
  return fields;
}

function validLocation(values) {
  const lat = values.latitude;
  const lon = values.longitude;
  if (!lat && !lon) return true;
  if (lat === "" || lon === "" || lat === undefined || lon === undefined) return false;
  const a = Number(lat), b = Number(lon);
  return Number.isFinite(a) && Number.isFinite(b) && a >= -90 && a <= 90 && b >= -180 && b <= 180;
}

function parseInstitutionInput(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "requestId", "institutionId", "baseRevision", "values", "bilingualFields"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) || typeof raw.requestId !== "string" || !UUID.test(raw.requestId) ||
      (raw.institutionId !== undefined && (typeof raw.institutionId !== "string" || !DOC_ID.test(raw.institutionId))) ||
      (raw.institutionId !== undefined && (!Number.isSafeInteger(raw.baseRevision) || raw.baseRevision < 0)) ||
      (raw.institutionId === undefined && raw.baseRevision !== undefined)) return null;
  const limits = institutionFields(raw.category);
  const values = raw.values;
  if (!values || typeof values !== "object" || Array.isArray(values) ||
      Object.keys(values).length < 3 || Object.keys(values).length > Object.keys(limits).length ||
      Object.keys(values).some(k => !Object.hasOwn(limits, k))) return null;
  const clean = {};
  for (const [field, rawValue] of Object.entries(values)) {
    if (typeof rawValue !== "string" || rawValue !== rawValue.trim() ||
        rawValue.length > limits[field] || FORBIDDEN.test(rawValue)) return null;
    clean[field] = rawValue;
  }
  if (!clean.name || clean.name.length < 2 || !TALUKAS.has(clean.taluka) ||
      !clean.cityVillage || !validLocation(clean) ||
      (clean.contactNo && !/^[6-9]\d{9}$/.test(clean.contactNo)) ||
      (clean.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(clean.email)) ||
      (clean.website && !/^https:\/\/[a-z0-9.-]+(?:[:/][^\s]*)?$/i.test(clean.website))) return null;
  for (const key of ["capacity", "totalStudents"]) {
    if (clean[key] && (!/^\d{1,7}$/.test(clean[key]) || Number(clean[key]) > 1000000)) return null;
  }
  if (raw.category === "masjids") {
    for (const key of Object.keys(clean)) {
      if (PRAYERS.some(p => key === `${p}Azan` || key === `${p}Jamat`) &&
          clean[key] && !DATE_TIME.test(clean[key])) return null;
    }
  }
  const allowedBilingual = Object.fromEntries(Object.entries(EDIT_BILINGUAL)
    .filter(([k]) => Object.hasOwn(limits, k)));
  const bilingual = validateBilingualMap(raw.bilingualFields, clean, allowedBilingual);
  if (bilingual === null) return null;
  return {category: raw.category, requestId: raw.requestId,
    ...(raw.institutionId ? {institutionId: raw.institutionId, baseRevision: raw.baseRevision} : {}),
    values: clean, bilingualFields: bilingual};
}

function parseDirectoryRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "cursor", "limit"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) ||
      (raw.cursor !== undefined && raw.cursor !== "" && !DOC_ID.test(raw.cursor)) ||
      !Number.isSafeInteger(raw.limit) || raw.limit < 1 || raw.limit > 40) return null;
  return {category: raw.category, cursor: raw.cursor || "", limit: raw.limit};
}

function parseReviewRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["id", "revision", "action", "reason"].includes(k)) ||
      (typeof raw.id !== "string" || !DOC_ID.test(raw.id)) || !Number.isSafeInteger(raw.revision) || raw.revision !== 1 ||
      !["approve", "reject"].includes(raw.action) ||
      (raw.action === "reject" && !REJECT_REASONS.has(raw.reason)) ||
      (raw.action === "approve" && raw.reason !== undefined)) return null;
  return {id: raw.id, revision: raw.revision, action: raw.action, reason: raw.reason || ""};
}

/** Bounded, strictly allowlisted reviewer queue arguments. */
function parseInstitutionQueueRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "cursor", "limit"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) ||
      (raw.cursor !== undefined && raw.cursor !== "" &&
        (typeof raw.cursor !== "string" || !DOC_ID.test(raw.cursor))) ||
      !Number.isSafeInteger(raw.limit) || raw.limit < 1 || raw.limit > 20)
    return null;
  return {category: raw.category, cursor: raw.cursor || "", limit: raw.limit};
}

/** Strict server-side filters for member-owned submission history. */
function parseInstitutionHistoryRequest(raw) {
  return parseInstitutionQueueRequest(raw);
}

/** Owner-only status projection. Never returns contact details or reviewer identity. */
function institutionHistoryProjection(raw, id) {
  if (!raw || !DOC_ID.test(id) || !Object.hasOwn(CATEGORIES, raw.category) ||
      !["Pending", "Approved", "Rejected"].includes(raw.status) ||
      typeof raw.uid !== "string") return null;
  const name = raw.values?.name;
  const taluka = raw.values?.taluka;
  const cityVillage = raw.values?.cityVillage;
  if (![name, taluka, cityVillage].every(v => typeof v === "string" &&
      v.length > 0 && v.length <= 120 && !FORBIDDEN.test(v))) return null;
  const values = {name, taluka, cityVillage};
  const bilingual = validateBilingualMap(raw.bilingualFields, values, {
    name: EDIT_BILINGUAL.name, cityVillage: EDIT_BILINGUAL.cityVillage
  });
  return {id, category: raw.category, status: raw.status,
    institutionId: raw.institutionId || (raw.status === "Approved" ? `community_${id}` : ""),
    name, taluka, cityVillage, bilingualFields: bilingual || {},
    ...(raw.status === "Rejected" && REJECT_REASONS.has(raw.rejectReason) ?
      {rejectReason: raw.rejectReason} : {})};
}

/** A consent update cannot forge ownership, phone verification or revision. */
function parseInstitutionContactRequest(raw, updating = false) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).some(k => !["category", "id", "publicConsent", "consentRevision"].includes(k)) ||
      !Object.hasOwn(CATEGORIES, raw.category) || typeof raw.id !== "string" || !DOC_ID.test(raw.id)) return null;
  if (!updating) return Object.keys(raw).length === 2 ? {category: raw.category, id: raw.id} : null;
  if (typeof raw.publicConsent !== "boolean" ||
      !Number.isSafeInteger(raw.consentRevision) || raw.consentRevision < 0 ||
      Object.keys(raw).length !== 4) return null;
  return {category: raw.category, id: raw.id,
    publicConsent: raw.publicConsent, consentRevision: raw.consentRevision};
}

function verifiedInstitutionContact(owner, authUser, item) {
  return !!owner && authUser?.uid === owner &&
    typeof item?.contactNo === "string" && /^[6-9]\d{9}$/.test(item.contactNo) &&
    authUser.phoneNumber === `+91${item.contactNo}`;
}

/** Having a UI button or custom claim alone does not authorize a private queue. */
function institutionQueueReviewer(uid, authUser, scope) {
  return !!uid && authUser?.uid === uid && authUser.disabled !== true &&
    authUser.customClaims?.communityInstitutionReviewer === true &&
    scope?.status === "active" && scope.canReview === true &&
    (scope.level === "district" ||
      (scope.level === "taluka" && TALUKAS.has(scope.taluka)) ||
      (scope.level === "village" && TALUKAS.has(scope.taluka) &&
        typeof scope.cityVillage === "string" && scope.cityVillage.trim().length > 0));
}

/** Only submission details essential for moderated review; never author UID/contact. */
function institutionQueueProjection(raw, id) {
  if (!raw || raw.status !== "Pending" || !DOC_ID.test(id) ||
      !Object.hasOwn(CATEGORIES, raw.category)) return null;
  const permitted = institutionFields(raw.category);
  const values = {};
  for (const [key, value] of Object.entries(raw.values || {})) {
    if (["contactNo", "email"].includes(key)) continue;
    if (Object.hasOwn(permitted, key) && typeof value === "string" &&
        value.length <= permitted[key] && !FORBIDDEN.test(value)) values[key] = value;
  }
  const bilingual = validateBilingualMap(raw.bilingualFields, values,
    Object.fromEntries(Object.entries(EDIT_BILINGUAL).filter(([key]) =>
      Object.hasOwn(permitted, key))));
  return {id, category: raw.category, revision: raw.revision,
    institutionId: raw.institutionId || "", status: "Pending", ...values,
    bilingualFields: bilingual || {},
    contactProvided: !!raw.values?.contactNo,
    emailProvided: !!raw.values?.email};
}

function institutionProjection(raw, id, category, allowLegacy = false) {
  const limits = institutionFields(category);
  if (!DOC_ID.test(id) || !limits || !raw ||
      (!PUBLIC_STATES.has(String(raw.status || "").toLowerCase()) &&
        !(allowLegacy && (raw.status == null || raw.status === "")))) return null;
  const result = {id, category, status: allowLegacy ? "Published" : "Approved", revision: Number.isSafeInteger(raw.revision) ? raw.revision : 0};
  for (const [key, max] of Object.entries(limits)) {
    if (key === "contactNo" || key === "email") continue; // private unless separately verified/consented
    const value = raw[key];
    if (typeof value === "string" && value.length <= max && !FORBIDDEN.test(value)) result[key] = value;
    else if (typeof value === "number" && Number.isFinite(value)) result[key] = String(value);
  }
  if (raw.publicContactConsent === true && /^[6-9]\d{9}$/.test(raw.contactNo || ""))
    result.contactNo = raw.contactNo;
  const bilingual = validateBilingualMap(raw.bilingualFields, result,
    Object.fromEntries(Object.entries(EDIT_BILINGUAL).filter(([k]) => Object.hasOwn(limits, k))));
  if (bilingual && Object.keys(bilingual).length) result.bilingualFields = bilingual;
  return result.name && result.taluka && result.cityVillage ? result : null;
}

function institutionReviewer(uid, authUser, scope, item) {
  if (!uid || !authUser || authUser.uid !== uid || authUser.disabled ||
      authUser.customClaims?.communityInstitutionReviewer !== true ||
      !scope || scope.status !== "active" || scope.canReview !== true ||
      !item || item.uid === uid) return false;
  if (scope.level === "district") return true;
  if (scope.taluka !== item.values?.taluka) return false;
  return scope.level === "taluka" ||
    (scope.level === "village" && !!scope.cityVillage && scope.cityVillage === item.values?.cityVillage);
}

function institutionStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_INSTITUTIONS_V2 === "true" && env.KMC_INSTITUTIONS_STAGING_PROJECT_ID === project;
}

/** Production read authorization is independent of submission/review/write authorization. */
function institutionDirectoryReadAllowed(env) {
  if (institutionStagingAllowed(env)) return true;
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return project === "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION === "true" &&
    env.KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID === project;
}

// The legacy Flutter collections are the canonical public institution source in
// production. Reading pre-approval records must not depend on write permissions.
function institutionDirectoryProjection(raw, id, category, env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  const includeLegacy = project === "kutchmuslimcommunity-12f45" && institutionDirectoryReadAllowed(env);
  return institutionProjection(raw, id, category, includeLegacy);
}

// Explicit production-only switch. Reverting it disables direct publication.
function institutionDirectPublicationAllowed(env) {
  return (env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT) === "kutchmuslimcommunity-12f45" &&
    institutionDirectoryReadAllowed(env) && env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION === "true";
}

module.exports = {institutionDirectPublicationAllowed, parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  parseInstitutionQueueRequest, institutionQueueReviewer, institutionQueueProjection,
  parseInstitutionHistoryRequest, institutionHistoryProjection, parseInstitutionContactRequest,
  verifiedInstitutionContact, institutionFields, institutionProjection, institutionDirectoryProjection,
  institutionReviewer, institutionStagingAllowed, institutionDirectoryReadAllowed, DOC_ID};
