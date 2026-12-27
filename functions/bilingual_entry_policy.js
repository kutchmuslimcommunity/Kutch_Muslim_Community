"use strict";

// Reusable opt-in metadata validator for *private* free-text records.
// Original text is authoritative. A generated counterpart is never verified by AI.
const KEYS = ["originalText", "nameEn", "nameGu", "sourceLanguage", "counterpartStatus"];
const STATUS = new Set(["pending", "unavailable", "suggested", "manual"]);
const CONTROL = /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/;
function script(value) {
  const gu = /[\u0A80-\u0AFF]/.test(value);
  const en = /[A-Za-z]/.test(value);
  return gu && en ? "mixed" : gu ? "gu" : en ? "en" : "undetermined";
}
function validateBilingualEntry(entry, canonical, max) {
  if (!entry || typeof entry !== "object" || Array.isArray(entry) ||
      typeof canonical !== "string" || canonical.trim() !== canonical ||
      !Number.isSafeInteger(max) || max < 1 || max > 2000 ||
      Object.keys(entry).length !== KEYS.length || Object.keys(entry).some(k => !KEYS.includes(k))) return null;
  if (KEYS.some(k => typeof entry[k] !== "string" ||
      entry[k].length > (k === "sourceLanguage" ? 12 : k === "counterpartStatus" ? 16 : max) ||
      CONTROL.test(entry[k]))) return null;
  const original = entry.originalText;
  const source = script(original);
  if (!original || original !== canonical || !["en", "gu"].includes(source) ||
      entry.sourceLanguage !== source || !STATUS.has(entry.counterpartStatus)) return null;
  if (source === "en" ? entry.nameEn !== original : entry.nameGu !== original) return null;
  const other = source === "en" ? entry.nameGu : entry.nameEn;
  if (other && script(other) !== (source === "en" ? "gu" : "en")) return null;
  if (["manual", "suggested"].includes(entry.counterpartStatus) !== !!other) return null;
  return Object.fromEntries(KEYS.map(k => [k, entry[k]]));
}
function validateBilingualMap(value, canonicalFields, limits) {
  if (value === undefined) return {};
  if (!value || typeof value !== "object" || Array.isArray(value) ||
      Object.keys(value).some(k => !Object.hasOwn(limits, k))) return null;
  const result = {};
  for (const [key, entry] of Object.entries(value)) {
    const checked = validateBilingualEntry(entry, canonicalFields[key], limits[key]);
    if (!checked) return null;
    result[key] = checked;
  }
  return result;
}
module.exports = {validateBilingualEntry, validateBilingualMap};
