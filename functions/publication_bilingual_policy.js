"use strict";

// Optional bilingual metadata for human-entered text only. Never accept status,
// identity, permissions or contact information as translated fields.
const ALLOWED = Object.freeze({
  death: Object.freeze({nameOfDeceased: 120, description: 1500}),
  job: Object.freeze({title: 120, company: 120, location: 110,
    qualification: 130, description: 1500}),
  event: Object.freeze({title: 120, description: 1500})
});
const KEYS = new Set(["originalText", "nameEn", "nameGu", "sourceLanguage", "counterpartStatus"]);
const STATUSES = new Set(["pending", "unavailable", "suggested", "manual"]);
const CONTROL = /[\u0000-\u001f\u007f]/;

function language(text) {
  const gu = /[\u0A80-\u0AFF]/.test(text);
  const en = /[A-Za-z]/.test(text);
  return gu && en ? "mixed" : gu ? "gu" : en ? "en" : "undetermined";
}

function validatePublicationBilingual(raw, values, kind) {
  if (raw === undefined) return {};
  const allowed = ALLOWED[kind];
  if (!allowed || !raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length > Object.keys(allowed).length) return null;
  const result = {};
  for (const [field, data] of Object.entries(raw)) {
    const max = allowed[field];
    if (!max || !data || typeof data !== "object" || Array.isArray(data) ||
        Object.keys(data).length !== KEYS.size ||
        Object.keys(data).some(key => !KEYS.has(key))) return null;
    for (const key of KEYS) {
      if (typeof data[key] !== "string" || data[key].length > max || CONTROL.test(data[key])) return null;
    }
    const {originalText, nameEn, nameGu, sourceLanguage, counterpartStatus} = data;
    if (!originalText || originalText !== values[field] ||
        !["en", "gu"].includes(sourceLanguage) || language(originalText) !== sourceLanguage ||
        !STATUSES.has(counterpartStatus) ||
        (sourceLanguage === "en" && (nameEn !== originalText || (nameGu && language(nameGu) !== "gu"))) ||
        (sourceLanguage === "gu" && (nameGu !== originalText || (nameEn && language(nameEn) !== "en")))) return null;
    const counterpart = sourceLanguage === "en" ? nameGu : nameEn;
    if (["manual", "suggested"].includes(counterpartStatus) !== !!counterpart) return null;
    result[field] = {originalText, nameEn, nameGu, sourceLanguage, counterpartStatus};
  }
  return result;
}

/** Publish only the same reviewed field and its two text variants, redacted. */
function redactPublicText(text) {
  return text
    .replace(/\b(?:[0-9][ -]?){11}[0-9]\b/g, "[ID removed]")
    .replace(/\b[6-9][0-9]{9}\b/g, "[phone removed]")
    .replace(/[\u0AE6-\u0AEF]{10,12}/g, "[number removed]");
}

function publicPublicationBilingual(source, kind, projected, sanitize) {
  if (!source?.bilingualFields || !ALLOWED[kind]) return {};
  const verified = validatePublicationBilingual(source.bilingualFields, source, kind);
  if (!verified) return {};
  const out = {};
  for (const [field, metadata] of Object.entries(verified)) {
    const destination = kind === "death" && field === "nameOfDeceased" ? "title" : field;
    const max = field === "description" ? 750 : ALLOWED[kind][field];
    const original = sanitize(metadata.originalText, max);
    if (original !== projected[destination]) continue;
    out[destination] = {
      ...metadata,
      originalText: original,
      nameEn: sanitize(metadata.nameEn, max),
      nameGu: sanitize(metadata.nameGu, max)
    };
    // A redacted counterpart should never pretend to be the raw original.
    if (metadata.sourceLanguage === "en") out[destination].nameEn = original;
    else out[destination].nameGu = original;
  }
  return out;
}

module.exports = {ALLOWED, validatePublicationBilingual, publicPublicationBilingual, redactPublicText};
