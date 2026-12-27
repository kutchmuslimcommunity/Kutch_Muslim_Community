"use strict";

// Generated snapshot of the existing RegistrationCatalog.kt fixed choices.
// Custom entries use a different metadata contract; never silently erase it.
const data = require("./main_profile_catalog_data.json");
const FIELDS = Object.freeze(["samaj", "taluka", "cityVillage"]);
const samaj = new Set(data.samaj);
const taluka = new Set(data.taluka);
const villages = new Map(Object.entries(data.villages).map(([key, values]) => [key, new Set(values)]));
const CUSTOM = ["originalText", "nameEn", "nameGu", "sourceLanguage", "scope"];
function hasCustom(record, key) {
  return Boolean(record.catalogIds?.[key] || record.pendingCatalogOptions?.[key] ||
    record[`catalog_${key}_id`] || CUSTOM.some(p => record[`custom_${key}_${p}`]));
}
function locationPatchAllowed(main, profile, v2, v4, env, edits={}) {
  const changed = FIELDS.filter(k => Object.hasOwn(main, k));
  if (!changed.length) return true;
  if (env.KMC_ENABLE_CENSUS_DISCOVERY_V3 !== "true" ||
      env.KMC_CENSUS_STAGING_PROJECT_ID !== "kutchmuslimcommunity-12f45") return false;
  const records = [profile, v2, v4];
  const next = {...profile, ...main};
  if (changed.includes("samaj") && (!(samaj.has(next.samaj) || edits.samaj?.mode === "custom") || (!edits.samaj && records.some(r => hasCustom(r, "samaj"))))) return false;
  if (changed.includes("taluka") || changed.includes("cityVillage")) {
    // Validate the whole location pair, including fields omitted by the client.
    // Protect a separately updated census location even if only the city changed.
    if (![v2,v4].every(r => r.taluka === profile.taluka && r.cityVillage === profile.cityVillage)) return false;
    if (!taluka.has(next.taluka) || !(villages.get(next.taluka)?.has(next.cityVillage) || edits.cityVillage?.mode === "custom") ||
        (!edits.cityVillage && records.some(r => hasCustom(r, "cityVillage")))) return false;
  }
  return true;
}
module.exports = {FIELDS, locationPatchAllowed};
