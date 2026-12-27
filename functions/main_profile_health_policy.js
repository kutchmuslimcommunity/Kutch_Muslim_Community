"use strict";

// Match the existing RegistrationCatalog IDs. Unknown blood group is a valid
// personal value, but never an eligible blood donor group.
const FIELDS = Object.freeze(["bloodGroup", "hasDisability", "disabilityType", "disabilityPercentage"]);
const BLOOD = new Set(["A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-", "Don't Know"]);
const TYPES = new Set(["Physical", "Visual", "Hearing", "Speech", "Mental"]);
const PERCENT = new Set(["0-20%", "21-40%", "41-60%", "61-80%", "81-100%"]);
const DISABILITY = FIELDS.slice(1);

function validHealthPatch(main, profile, customType=false) {
  if (Object.hasOwn(main, "bloodGroup") && !BLOOD.has(main.bloodGroup)) return false;
  if (!DISABILITY.some(key => Object.hasOwn(main, key))) return true;
  const next = {...profile, ...main};
  if (next.hasDisability === "No") {
    return !next.disabilityType && !next.disabilityPercentage;
  }
  return next.hasDisability === "Yes" && (TYPES.has(next.disabilityType) || (customType && !!next.disabilityType)) && PERCENT.has(next.disabilityPercentage);
}

function customDisability(record) {
  const key = "disabilityType";
  return !!(record.catalogIds?.[key] || record.pendingCatalogOptions?.[key] ||
    record[`catalog_${key}_id`] ||
    ["originalText", "nameEn", "nameGu", "sourceLanguage", "scope"].some(p => record[`custom_${key}_${p}`]));
}

function healthPatchAllowed(main, profile, v2, v4, env, edits={}) {
  const changed = FIELDS.filter(key => Object.hasOwn(main, key));
  if (!changed.length) return true;
  if (!validHealthPatch(main, profile, edits.disabilityType?.mode === "custom")) return false;
  if (changed.includes("bloodGroup")) {
    if (env.KMC_ENABLE_CENSUS_DISCOVERY_V3 !== "true" ||
        env.KMC_CENSUS_STAGING_PROJECT_ID !== "kutchmuslimcommunity-12f45") return false;
    // Do not publish an unknown blood group or silently revoke a preference.
    if ([v2, v4].some(r => r.contactForBloodDonation !== profile.contactForBloodDonation ||
        r.dob !== profile.dob || r.gender !== profile.gender)) return false;
    if (profile.contactForBloodDonation === "Yes" && main.bloodGroup === "Don't Know") return false;
  }
  if (changed.some(k => DISABILITY.includes(k))) {
    // The three values are one logical group. Don't erase an independently
    // corrected value or an existing custom catalog link.
    if (DISABILITY.some(k => v2[k] !== profile[k] || v4[k] !== profile[k])) return false;
    if (!edits.disabilityType && [profile, v2, v4].some(customDisability)) return false;
  }
  return true;
}

module.exports = { FIELDS, validHealthPatch, healthPatchAllowed };
