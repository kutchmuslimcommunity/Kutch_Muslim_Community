"use strict";

const { activePrivacyOwner } = require("./member_privacy_policy");
const { isUsableMemberAccount } = require("./member_lifecycle_policy");
const { FIELDS: PROFESSIONAL_FIELDS, professionalPatchAllowed } = require("./main_profile_professional_policy");
const { FIELDS: HEALTH_FIELDS, healthPatchAllowed } = require("./main_profile_health_policy");
const { FIELDS: LOCATION_FIELDS, locationPatchAllowed } = require("./main_profile_catalog_policy");
const {maritalPatchAllowed}=require("./main_profile_marital_policy");
const PROJECT = "kutchmuslimcommunity-12f45";
// Ordinary edits never write family edges, consent or protected identity fields.
// Explicit catalog selections and safe marital changes use dedicated validation.
const PRIVATE_FIELDS = new Set(["bio", "samajikPosition", "politicalPosition"]);
const CENSUS_FIELDS = new Set(["name", "surname", "monthlyIncome", "maritalStatus", ...PROFESSIONAL_FIELDS, ...HEALTH_FIELDS, ...LOCATION_FIELDS]);
const DERIVED_FIELDS = new Set(["incomeDisclosureStatus", "excludeFromLowIncomeMIS"]);
const INCOME_OPTIONS = new Set([
  "No Income",
  "₹2,000 - ₹5,000",
  "₹6,000 - ₹10,000",
  "₹11,000 - ₹15,000",
  "₹16,000 - ₹20,000",
  "₹21,000 - ₹25,000",
  "₹26,000 - ₹30,000",
  "₹31,000 - ₹35,000",
  "₹36,000 - ₹40,000",
  "₹41,000 - ₹45,000",
  "₹46,000 - ₹50,000",
  "₹51,000 - ₹55,000",
  "₹56,000 - ₹60,000",
  "₹61,000 - ₹65,000",
  "₹66,000 - ₹70,000",
  "₹71,000 - ₹75,000",
  "₹76,000 - ₹80,000",
  "₹81,000 - ₹85,000",
  "₹86,000 - ₹90,000",
  "₹91,000 - ₹95,000",
  "₹96,000 - ₹1,00,000",
  "Above ₹1L",
  "₹1,01,000 - ₹1,10,000",
  "₹1,11,000 - ₹1,20,000",
  "₹1,21,000 - ₹1,30,000",
  "₹1,31,000 - ₹1,40,000",
  "₹1,41,000 - ₹1,50,000",
  "₹1,51,000 - ₹1,70,000",
  "₹1,71,000 - ₹1,80,000",
  "₹1,81,000 - ₹2,00,000",
  "₹2,01,000 - ₹2,25,000",
  "₹2,26,000 - ₹2,50,000",
  "₹2,51,000 - ₹2,75,000",
  "₹2,76,000 - ₹3,00,000",
  "₹3,01,000 - ₹5,00,000",
  "Above ₹5L",
  "Do Not Want to Disclose"
]);
const NAME_FIELDS = new Set(["name", "surname"]);
const SUFFIXES = { original:"originalText", english:"nameEn", gujarati:"nameGu",
  sourceLanguage:"sourceLanguage", translationStatus:"counterpartStatus" };

function productionMainProfileAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return project === PROJECT &&
    (!env.GCLOUD_PROJECT || env.GCLOUD_PROJECT === PROJECT) &&
    (!env.GOOGLE_CLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT === PROJECT) &&
    env.KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION === "true" &&
    env.KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID === PROJECT;
}

function productionOwner(uid, profile, authUser, claim, v2, v4) {
  if (!activePrivacyOwner(uid, profile, authUser) || profile.uid !== uid ||
      profile.censusMemberId !== profile.memberId || !/^[6-9][0-9]{9}$/.test(profile.mobile || "")) return false;
  const id = profile.memberId;
  if (!claim || claim.kind !== "census" || claim.status !== "active" ||
      claim.memberId !== id || claim.uid !== uid) return false;
  return [v2, v4].every(record => record && isUsableMemberAccount(record) &&
    record.memberId === id && record.uid === uid && record.mobile === profile.mobile &&
    record.status === "approved" && record.accountStatus === "active" &&
    record.activationStatus === "active" && record.accountActivated === true &&
    record.phoneOwnershipVerified === true) && v4.registrationSchemaVersion === 4;
}

function productionPatch(parsed, profile, v2, v4, env, edits={}) {
  if (parsed.specialized.length && (!productionMainProfileAllowed(env) || parsed.specialized.some(item =>
    item.type === "career" ? env.KMC_ENABLE_CAREER_PROFILE_PRODUCTION !== "true" :
    item.type === "matrimonial" ? env.KMC_ENABLE_MATRIMONIAL_PROFILE_PRODUCTION !== "true" || item.values?.listingRequest !== "Owner Save" : true))) return null;
  if (parsed.specialized.some(item => item.type === "matrimonial") &&
      (Object.keys(parsed.main).length || Object.keys(parsed.bilingualFields).length || parsed.specialized.length !== 1)) return null;
  const main = parsed.main;
  const bilingual = parsed.bilingualFields;
  if (Object.keys(main).some(k => !PRIVATE_FIELDS.has(k) && !CENSUS_FIELDS.has(k) && !DERIVED_FIELDS.has(k)) ||
      Object.keys(bilingual).some(k => !PRIVATE_FIELDS.has(k) && !NAME_FIELDS.has(k))) return null;
  if (Object.hasOwn(main, "monthlyIncome") && !INCOME_OPTIONS.has(main.monthlyIncome)) return null;
  if (!maritalPatchAllowed(main, profile, v2, v4, env)) return null;
  if (!professionalPatchAllowed(main, profile, v2, v4, env, new Date(), edits)) return null;
  if (!healthPatchAllowed(main, profile, v2, v4, env, edits)) return null;
  if (!locationPatchAllowed(main, profile, v2, v4, env, edits)) return null;
  // No stale translations after a change in canonical text. The existing UI
  // sends a structured bilingual payload (manual/suggested/pending).
  for (const key of [...PRIVATE_FIELDS, ...NAME_FIELDS]) {
    if (Object.hasOwn(main, key) && main[key] !== profile[key] && !Object.hasOwn(bilingual, key)) return null;
  }
  // Name changes affect existing directory projections. Keep them disabled
  // unless the checked-in discovery trigger's existing gate is configured.
  if ([...NAME_FIELDS].some(k => Object.hasOwn(main, k) && main[k] !== profile[k]) &&
      !(env.KMC_ENABLE_CENSUS_DISCOVERY_V3 === "true" && env.KMC_CENSUS_STAGING_PROJECT_ID === PROJECT)) return null;
  const registry = {}, fieldwise = {};
  for (const key of CENSUS_FIELDS) {
    if (!Object.hasOwn(main,key) && !Object.hasOwn(bilingual,key)) continue;
    // Refuse rather than overwrite a separately corrected census value.
    if (profile[key] !== v2[key] || profile[key] !== v4[key]) return null;
    if (Object.hasOwn(main,key)) registry[key] = fieldwise[key] = main[key];
  }
  if (Object.hasOwn(main,"monthlyIncome")) {
    for (const key of DERIVED_FIELDS) registry[key] = fieldwise[key] = main[key];
  }
  for (const key of NAME_FIELDS) {
    if (!Object.hasOwn(bilingual,key)) continue;
    // A manually corrected counterpart in the registry must not be silently
    // replaced by a profile snapshot that has not seen that correction.
    const old = profile.bilingualFields?.[key] || {};
    const previous = v2.bilingualFields?.[key] || {};
    for (const [suffix, prop] of Object.entries(SUFFIXES)) {
      if ((old[prop] || "") !== (previous[prop] || "") ||
          (old[prop] || "") !== (v4[`${key}_${suffix}`] || "")) return null;
      fieldwise[`${key}_${suffix}`] = bilingual[key][prop];
    }
    registry[`bilingualFields.${key}`] = bilingual[key];
  }
  return {registry, fieldwise};
}

module.exports = { productionMainProfileAllowed, productionOwner, productionPatch };
