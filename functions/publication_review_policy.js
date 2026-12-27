"use strict";

// Only these reviewed fields are allowed to leave the private submission store.
const {KINDS, ID} = require("./community_publication_policy");
const {publicPublicationBilingual, validatePublicationBilingual, redactPublicText} = require("./publication_bilingual_policy");
const REASONS = new Set(["INCOMPLETE", "UNVERIFIED", "DUPLICATE", "INAPPROPRIATE", "EXPIRED"]);
const CONTROL = /[\u0000-\u001f\u007f]/;
const str = (value, max) => typeof value === "string" && !CONTROL.test(value) ? value.trim().slice(0, max) : "";
// Removing obvious identifiers from free-text helps prevent circumventing
// public-phone consent. Human moderator review is still essential.
function publicText(value, max) {
  return redactPublicText(str(value, max));
}

function parseReviewRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["id", "revision", "action", "identityConfirmed", "reason"].includes(k)) ||
      typeof input.id !== "string" || !ID.test(input.id) ||
      !Number.isSafeInteger(input.revision) || input.revision < 1 ||
      !["approve", "reject"].includes(input.action) ||
      (input.identityConfirmed !== undefined && typeof input.identityConfirmed !== "boolean")) return null;
  if (input.action === "reject") {
    if (!REASONS.has(input.reason) || input.identityConfirmed !== undefined) return null;
  } else if (input.reason !== undefined) return null;
  return {id: input.id, revision: input.revision, action: input.action,
    identityConfirmed: input.identityConfirmed === true,
    reason: input.action === "reject" ? input.reason : null};
}

function parseQueueRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["kind", "cursor", "limit"].includes(k)) ||
      !KINDS.has(input.kind) ||
      (input.cursor !== undefined && (typeof input.cursor !== "string" || (input.cursor && !ID.test(input.cursor)))) ||
      !Number.isSafeInteger(input.limit) || input.limit < 1 || input.limit > 20) return null;
  return {kind: input.kind, cursor: input.cursor || "", limit: input.limit};
}

function authorizedPublicationReviewer(uid, user, scope, item) {
  if (!uid || !user || user.uid !== uid || user.disabled ||
      user.customClaims?.communityPublicationReviewer !== true ||
      !scope || scope.status !== "active" || scope.canReview !== true ||
      !Array.isArray(scope.kinds) || !scope.kinds.includes(item.kind) ||
      !KINDS.has(item.kind)) return false;
  if (scope.level === "district") return true;
  if (typeof item.taluka !== "string" || scope.taluka !== item.taluka) return false;
  if (scope.level === "taluka") return true;
  return scope.level === "village" && !!scope.cityVillage && scope.cityVillage === item.cityVillage;
}

function isPendingReview(item, reviewerUid, input) {
  return !!item && item.status === "Pending" && item.revision === input.revision &&
    KINDS.has(item.kind) && typeof item.uid === "string" && item.uid !== reviewerUid;
}

function parseIndianDate(value) {
  if (typeof value !== "string" || !/^\d{2}\/\d{2}\/\d{4}$/.test(value)) return null;
  const [day, month, year] = value.split("/").map(Number);
  if (year < 1900 || year > 2100) return null;
  const date = Date.UTC(year, month - 1, day);
  const d = new Date(date);
  return d.getUTCDate() === day && d.getUTCMonth() + 1 === month && d.getUTCFullYear() === year ? date : null;
}

function validForApproval(item, input, now = Date.now()) {
  if (!item || !KINDS.has(item.kind)) return false;
  if (!str(item.description, 1500) || str(item.description, 1500).length < 5) return false;
  if (item.kind === "death") return input.identityConfirmed === true &&
    /^\d{8}$/.test(item.aadhaar || "") && !!str(item.nameOfDeceased, 120) &&
    parseIndianDate(item.date) !== null;
  if (item.kind === "event") {
    const date = parseIndianDate(item.date);
    const indiaDay = Math.floor((now + 330 * 60000) / 86400000) * 86400000;
    return !!str(item.title, 120) && date !== null && date >= indiaDay;
  }
  return !!str(item.title, 120) && !!str(item.company, 120) &&
    !!str(item.location, 110) && /^[6-9]\d{9}$/.test(item.contact || "");
}

function newsProjection(item, now = Date.now()) {
  const title = item.kind === "death" ? publicText(item.nameOfDeceased, 120) : publicText(item.title, 120);
  const description = publicText(item.description, 750);
  const message = [title, description].filter(Boolean).join(" — ").slice(0, 1000);
  return {status: "Approved", type: item.kind, title, text: message,
    description, date: str(item.date, 10),
    taluka: str(item.taluka, 90), cityVillage: str(item.cityVillage, 90),
    // No Member ID, UID, private photo path, or contact phone in Home projection.
    publishedAtMs: now,
    bilingualFields: publicPublicationBilingual(item, item.kind, {title, description}, publicText)};
}

function jobProjection(item) {
  if (item.kind !== "job") return null;
  const row = {category: "job", status: "active", approved: true,
    publicListingConsent: true, title: publicText(item.title, 120),
    company: str(item.company, 120), location: str(item.location, 110),
    type: str(item.type, 70), salary: str(item.salary, 80),
    qualification: str(item.qualification, 130),
    description: publicText(item.description, 750),
    taluka: str(item.taluka, 90), cityVillage: str(item.cityVillage, 90),
    // A phone number is visible only when the submitter explicitly opted in.
    publicPhoneConsent: item.contactConsent === true};
  row.bilingualFields = publicPublicationBilingual(item, "job", row, publicText);
  if (row.publicPhoneConsent && /^[6-9]\d{9}$/.test(item.contact || "")) row.phone = item.contact;
  return row;
}

function queueProjection(item, id) {
  if (!item || !ID.test(id) || !KINDS.has(item.kind) || item.status !== "Pending") return null;
  const result = {id, kind: item.kind, revision: item.revision, status: "Pending",
    taluka: str(item.taluka, 90), cityVillage: str(item.cityVillage, 90)};
  result.bilingualFields = validatePublicationBilingual(item.bilingualFields, item, item.kind) || {};
  for (const key of ["aadhaar", "nameOfDeceased", "title", "date", "company", "location",
    "type", "contact", "description"]) {
    if (typeof item[key] === "string") result[key] = str(item[key], key === "description" ? 750 : 150);
  }
  return result;
}

function reviewStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PUBLICATION_REVIEW_V2 === "true" &&
    env.KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID === project;
}

function reviewProductionAllowed(env) {
  const {productionAllowed} = require("./community_publication_policy");
  return productionAllowed(env) && env.KMC_ENABLE_PUBLICATION_REVIEW_V2_PRODUCTION === "true" &&
    env.KMC_PUBLICATION_REVIEW_PRODUCTION_PROJECT_ID === "kutchmuslimcommunity-12f45";
}

module.exports = {reviewProductionAllowed, parseReviewRequest, parseQueueRequest, authorizedPublicationReviewer,
  isPendingReview, validForApproval, newsProjection, jobProjection, queueProjection,
  reviewStagingAllowed};
