"use strict";

const { ageAt } = require("./community_statistics_policy");
const FIELDS = Object.freeze(["education", "islamicQualification", "occupation"]);
// Mirror the existing Main Profile dropdown IDs and age conditions.
const EDUCATION = new Map([
  ["Uneducated",3], ["Pre-Primary",3], ["Primary",6], ["Secondary",13],
  ["Higher Secondary",16], ["ITI",16], ["Graduation",18], ["Masters",21], ["Ph.D.",24]
]);
const ISLAMIC = new Map([
  ["No",3], ["Basic Islamic Studies",3], ["Quran Reading",5],
  ["Hafiz / Hafiza (حافظ / حافظة)",8], ["Qari / Qariyah (قاريء / قارية)",12],
  ["Alim / Alimah (عالم / عالمة)",16], ["Mufti (مفتي)",21]
]);
const OCCUPATION = new Set(["Unemployed", "Student", "Agriculture", "Business", "Service",
  "Teacher", "Doctor", "Engineer", "IT Professional"]);
const CUSTOM_PROPERTIES = ["originalText", "nameEn", "nameGu", "sourceLanguage", "scope"];

function allowedProfessionalValue(key, value, age, gender) {
  if (age === null || !Number.isInteger(age) || age < 0) return false;
  if (key === "education" || key === "islamicQualification") {
    const minimum = (key === "education" ? EDUCATION : ISLAMIC).get(value);
    return minimum !== undefined && age >= minimum;
  }
  if (key !== "occupation" || age < 18) return false;
  return OCCUPATION.has(value) || (value === "Housewife" && gender === "Female") ||
    (value === "Retired" && age >= 40);
}

// Profile uses static built-in IDs. Do not orphan a registered custom catalog
// reference or pending bilingual option. Those need a separate verified workflow.
function hasCatalogMetadata(record, key) {
  if (record.catalogIds?.[key] || record.pendingCatalogOptions?.[key] ||
      record[`catalog_${key}_id`]) return true;
  return CUSTOM_PROPERTIES.some(property => record[`custom_${key}_${property}`]);
}

function professionalPatchAllowed(main, profile, v2, v4, env, now = new Date(), edits={}) {
  const changed = FIELDS.filter(key => Object.hasOwn(main, key));
  if (!changed.length) return true;
  // Job discovery projections use education/occupation. Do not knowingly leave
  // them stale if the existing projection trigger is not configured.
  if (changed.some(key => key !== "islamicQualification") &&
      !(env.KMC_ENABLE_CENSUS_DISCOVERY_V3 === "true" &&
        env.KMC_CENSUS_STAGING_PROJECT_ID === "kutchmuslimcommunity-12f45")) return false;
  if (![v2, v4].every(record => record.dob === profile.dob && record.gender === profile.gender)) return false;
  const age = ageAt(profile.dob, now);
  return changed.every(key => (allowedProfessionalValue(key, main[key], age, profile.gender) ||
    (edits[key]?.mode === "custom" && age !== null && age >= (key === "occupation" ? 18 : 3) &&
      !(key === "education" ? EDUCATION.has(main[key]) : key === "islamicQualification" ? ISLAMIC.has(main[key]) : OCCUPATION.has(main[key]) || ["Housewife","Retired","Infant"].includes(main[key])))) &&
    (edits[key] || ![profile, v2, v4].some(record => hasCatalogMetadata(record, key))));
}
module.exports = { FIELDS, allowedProfessionalValue, professionalPatchAllowed };
