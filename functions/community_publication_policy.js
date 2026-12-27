"use strict";

const KINDS = new Set(["death", "job", "event"]);
const {validatePublicationBilingual} = require("./publication_bilingual_policy");
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const MEMBER_ID = /^\d{8}$/;
const PHONE = /^[6-9]\d{9}$/;
const clean = (v, max) => typeof v === "string" ? v.trim().slice(0, max) : "";
const KEYS = ["aadhaar", "nameOfDeceased", "title", "date", "company", "location",
  "type", "category", "qualification", "salary", "contact", "ageRange", "gender", "description"];

function parseDate(v) {
  if (typeof v !== "string" || !/^\d{2}\/\d{2}\/\d{4}$/.test(v)) return null;
  const [day, month, year] = v.split("/").map(Number);
  if (year < 1900 || year > 2100) return null;
  const date = Date.UTC(year, month - 1, day);
  const check = new Date(date);
  return check.getUTCFullYear() === year && check.getUTCMonth() + 1 === month && check.getUTCDate() === day ? date : null;
}

function parseSubmission(input, today = Date.now()) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["kind", "fields", "id", "revision", "contactConsent", "bilingualFields", "requestId", "expectedOwnerUid"].includes(k)) ||
      !KINDS.has(input.kind) || !input.fields || typeof input.fields !== "object" || Array.isArray(input.fields) ||
      Object.keys(input.fields).some(k => !KEYS.includes(k)) ||
      (input.id !== undefined && (!ID.test(input.id) || !Number.isSafeInteger(input.revision) || input.revision < 1))) return null;
  if (input.requestId !== undefined && (input.id !== undefined || typeof input.requestId !== "string" || !/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(input.requestId))) return null;
  if (input.contactConsent !== undefined && (input.kind !== "job" || typeof input.contactConsent !== "boolean")) return null;
  const values = {};
  for (const [k, v] of Object.entries(input.fields)) {
    if (typeof v !== "string" || v.length > (k === "description" ? 1500 : 200)) return null;
    values[k] = clean(v, k === "description" ? 1500 : 200);
  }
  if (!values.description || values.description.length < 5) return null;
  // Dates are supplied as DD/MM/YYYY in India, compare calendar dates rather
  // than allowing a future death notice due to UTC time-of-day differences.
  const todayIndiaUtcDay = Math.floor((today + 330 * 60000) / 86400000) * 86400000;
  if (input.kind === "death") {
    const timestamp = parseDate(values.date);
    if (!MEMBER_ID.test(values.aadhaar || "") || !values.nameOfDeceased ||
        values.nameOfDeceased.length < 2 || timestamp === null || timestamp > todayIndiaUtcDay) return null;
  }
  if (input.kind === "event") {
    const timestamp = parseDate(values.date);
    if (!values.title || timestamp === null || timestamp < todayIndiaUtcDay) return null;
  }
  if (input.kind === "job" && (!values.title || !values.company || !values.location || !PHONE.test(values.contact || ""))) return null;
  const bilingualFields = validatePublicationBilingual(input.bilingualFields, values, input.kind);
  if (!bilingualFields) return null;
  return {kind: input.kind, values, bilingualFields, id: input.id || null, revision: input.revision || null,
    contactConsent: input.kind === "job" && input.contactConsent === true, requestId: input.requestId || null};
}

function publicOwnerSubmission(record, id) {
  if (!ID.test(id) || !record || !KINDS.has(record.kind)) return null;
  const result = {id, kind: record.kind, status: record.status, revision: record.revision};
  for (const key of KEYS) if (typeof record[key] === "string") result[key] = record[key];
  if (record.kind === "job") {
    result.contactConsent = record.contactConsent === true;
    if (record.publicationMode === "direct") result.publicationMode = "direct";
  }
  // The owner may inspect and correct the same bilingual draft on a later edit.
  result.bilingualFields = validatePublicationBilingual(record.bilingualFields, record, record.kind) || {};
  result.imageAttached = typeof record.imagePath === "string" && record.imagePath !== "";
  return result;
}

// Death submissions are one canonical notice per deceased Member ID.
// Editing a pending notice cannot point an old deterministic ID at another
// person: approval would otherwise update the wrong census identity.
function validDeathIdentityEdit(id, kind, memberId, previous) {
  if (kind !== "death") return true;
  if (!MEMBER_ID.test(memberId) || id !== `death_${memberId}`) return false;
  return !previous || previous.kind === "death" && previous.aadhaar === memberId;
}

function publicationBudgetDecision(before, now, windowMs = 24 * 60 * 60 * 1000) {
  const start = Number(before?.startMs);
  const count = Number(before?.count);
  const same = Number.isFinite(start) && start > 0 && now >= start && now - start < windowMs;
  const prior = same && Number.isSafeInteger(count) && count >= 0 ? count : 0;
  if (prior >= 10) return null;
  return {startMs: same ? start : now, count: prior + 1};
}

function stagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PUBLICATIONS_V2 === "true" && env.KMC_PUBLICATIONS_STAGING_PROJECT_ID === project;
}

function productionAllowed(env) {
  const project = "kutchmuslimcommunity-12f45";
  return (env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT) === project &&
    (!env.GCLOUD_PROJECT || env.GCLOUD_PROJECT === project) &&
    (!env.GOOGLE_CLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT === project) &&
    env.KMC_ENABLE_PUBLICATIONS_V2_PRODUCTION === "true" &&
    env.KMC_PUBLICATIONS_PRODUCTION_PROJECT_ID === project;
}

module.exports = {productionAllowed, KINDS, ID, KEYS, parseSubmission, publicOwnerSubmission,
  validDeathIdentityEdit, publicationBudgetDecision, stagingAllowed};
