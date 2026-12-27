"use strict";

const FIELDS = Object.freeze([
  "name", "surname", "fatherName", "fatherSurname", "motherName", "motherGivenName", "motherSurname",
  "husbandName", "husbandSurname", "wifeName", "wifeSurname", "brotherName"
]);
const FIELD_SET = new Set(FIELDS);
const BILINGUAL_KEYS = new Set(["originalText", "nameEn", "nameGu", "sourceLanguage", "counterpartStatus"]);
const STATUS = new Set(["pending", "suggested", "manual", "unavailable"]);
const CONTROL = /[\u0000-\u0008\u000B\u000C\u000E-\u001F]/;

function detectLanguage(text) {
  const gu = /[\u0A80-\u0AFF]/.test(text);
  const en = /[A-Za-z]/.test(text);
  return gu && en ? "mixed" : gu ? "gu" : en ? "en" : "undetermined";
}

/** Accept optional human-reviewable bilingual data, never a claim of certified translation. */
function validateBilingualFields(value, canonical) {
  if (value === undefined) return {};
  if (!value || typeof value !== "object" || Array.isArray(value) || Object.keys(value).length > FIELDS.length) {
    throw Error("Invalid bilingual fields");
  }
  const out = {};
  for (const [key, item] of Object.entries(value)) {
    if (!FIELD_SET.has(key) || !item || typeof item !== "object" || Array.isArray(item) ||
      Object.keys(item).some(k => !BILINGUAL_KEYS.has(k))) throw Error("Invalid bilingual field");
    const parts = {};
    for (const k of BILINGUAL_KEYS) {
      const v = item[k];
      if (typeof v !== "string" || v.length > 100 || CONTROL.test(v)) throw Error("Invalid bilingual text");
      parts[k] = v.normalize("NFKC").trim();
    }
    if (!parts.originalText || parts.originalText !== canonical[key]) throw Error("Mismatched bilingual original");
    if (parts.sourceLanguage !== detectLanguage(parts.originalText)) throw Error("Invalid source language");
    if (!STATUS.has(parts.counterpartStatus)) throw Error("Invalid counterpart status");
    if (parts.sourceLanguage === "en" && parts.nameEn !== parts.originalText ||
      parts.sourceLanguage === "gu" && parts.nameGu !== parts.originalText) {
      throw Error("Mismatched bilingual original");
    }
    const counterpart = parts.sourceLanguage === "en" ? parts.nameGu : parts.nameEn;
    if (parts.sourceLanguage === "en" && parts.nameGu && detectLanguage(parts.nameGu) !== "gu" ||
      parts.sourceLanguage === "gu" && parts.nameEn && detectLanguage(parts.nameEn) !== "en") {
      throw Error("Invalid alternate script");
    }
    if (parts.sourceLanguage === "mixed" || parts.sourceLanguage === "undetermined") {
      if (parts.nameEn || parts.nameGu) throw Error("Mixed input requires separate review");
    }
    if (["suggested", "manual"].includes(parts.counterpartStatus) && !counterpart) {
      throw Error("Missing bilingual suggestion");
    }
    if (["pending", "unavailable"].includes(parts.counterpartStatus) && counterpart) {
      throw Error("Unexpected bilingual suggestion");
    }
    out[key] = parts;
  }
  return out;
}

function translationRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
    Object.keys(raw).some(k => !["text", "kind"].includes(k))) return null;
  const kind = raw.kind;
  if (!["name", "place", "description"].includes(kind)) return null;
  if (typeof raw.text !== "string" || CONTROL.test(raw.text)) return null;
  const text = raw.text.normalize("NFKC").trim();
  if (text.length < 2 || text.length > (kind === "description" ? 800 : 100)) return null;
  const source = detectLanguage(text);
  if (!new Set(["en", "gu"]).has(source)) return null;
  return {text, kind, sourceLanguage: source, targetLanguage: source === "en" ? "gu" : "en"};
}

function translationStagingEnabled(env) {
  const project = env.GOOGLE_CLOUD_PROJECT || env.GCLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_TRANSLATION_STAGING_PROJECT_ID === project &&
    env.KMC_ENABLE_BILINGUAL_TRANSLATION_V2 === "true" &&
    typeof env.KMC_TRANSLATION_RATE_SALT === "string" && env.KMC_TRANSLATION_RATE_SALT.length >= 32;
}

module.exports = {FIELDS, detectLanguage, validateBilingualFields, translationRequest, translationStagingEnabled};
