"use strict";
const {validateBilingualMap} = require("./bilingual_entry_policy");

const CATEGORIES = Object.freeze([
  "Complaint", "Complaint against an admin", "App problem", "Suggestion"
]);
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const UUID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;

function feedbackRequest(data) {
  if (!data || typeof data !== "object" || Array.isArray(data) ||
      Object.keys(data).some(k => !["category", "message", "bilingualFields", "requestId"].includes(k)) ||
      !CATEGORIES.includes(data.category) || typeof data.message !== "string" ||
      (data.requestId !== undefined && !UUID.test(data.requestId))) return null;
  const message = data.message.trim();
  if (message.length < 10 || message.length > 2000 || /[\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(message)) return null;
  const bilingualFields = validateBilingualMap(data.bilingualFields, {message}, {message: 2000});
  if (!bilingualFields) return null;
  return {category: data.category, message,
    ...(data.requestId ? {requestId: data.requestId.toLowerCase()} : {}),
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {})};
}

function feedbackListRequest(data) {
  if (!data || typeof data !== "object" || Array.isArray(data) ||
      Object.keys(data).some(key => !["limit", "cursor"].includes(key))) return null;
  const limit = data.limit === undefined ? 20 : data.limit;
  const cursor = data.cursor || "";
  if (!Number.isSafeInteger(limit) || limit < 1 || limit > 25 ||
      typeof cursor !== "string" || (cursor && !ID.test(cursor))) return null;
  return {limit, cursor};
}

function ownerTicket(record, id, uid) {
  if (!ID.test(id) || !record || record.userId !== uid ||
      !CATEGORIES.includes(record.category)) return null;
  const replies = Array.isArray(record.replies) ? record.replies.slice(0, 20)
    .map(r => {
      const message = typeof r?.message === "string" ? r.message.slice(0, 1000) :
        typeof r?.text === "string" ? r.text.slice(0, 1000) : "";
      if (!message) return null;
      // Only a validated translation of the exact reply text may reach its owner.
      // Admin notes, routing metadata and unverified translations stay private.
      const localized = validateBilingualMap(r?.bilingualFields, {message}, {message: 1000});
      return {message, ...(localized && Object.keys(localized).length ?
        {bilingualFields: localized} : {})};
    }).filter(Boolean) : [];
  return {
    id, category: record.category,
    status: typeof record.status === "string" ? record.status.slice(0, 30) : "",
    message: typeof record.message === "string" ? record.message.slice(0, 2000) : "",
    replies,
    ...(Object.keys(validateBilingualMap(record.bilingualFields,
      {message: record.message}, {message: 2000}) || {}).length ?
      {bilingualFields: validateBilingualMap(record.bilingualFields,
        {message: record.message}, {message: 2000})} : {})
  };
}

function feedbackBudget(previous, now, windowMs = 24 * 60 * 60 * 1000) {
  const start = Number(previous?.startMs);
  const count = Number(previous?.count);
  const sameWindow = Number.isFinite(start) && start > 0 && now >= start && now - start < windowMs;
  const used = sameWindow && Number.isSafeInteger(count) && count >= 0 ? count : 0;
  if (used >= 5) return null;
  return {startMs: sameWindow ? start : now, count: used + 1};
}

function feedbackStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_FEEDBACK_V2 === "true" &&
    env.KMC_FEEDBACK_STAGING_PROJECT_ID === project;
}

module.exports = {CATEGORIES, feedbackRequest, feedbackListRequest, ownerTicket,
  feedbackBudget, feedbackStagingAllowed};
