"use strict";
const CATEGORIES = ["samaj", "education", "islamicQualification", "occupation", "cityVillage", "disabilityType"];
const allowed = new Set(CATEGORIES);
const clean = (x, max) => typeof x === "string" ? x.trim().slice(0, max) : "";
function publicOption(category, input, id, legacy = false) {
  if (!allowed.has(category) || !input || typeof input !== "object" || input.isOther === true) return null;
  if (!legacy && (input.active !== true || input.approved !== true)) return null;
  const en = clean(legacy ? input.labelEn : input.nameEn, 120);
  if (!en) return null;
  const gu = clean(legacy ? input.labelGu : input.nameGu, 120) || en;
  const scope = clean(legacy ? input.metadata?.talukaId : input.scope, 90);
  const safeId = clean(id, 128);
  if (!safeId || /[\u0000-\u001f]/.test(safeId)) return null;
  return {id: safeId, category, en, gu, scope,
    verified: !legacy && input.translationStatus === "verified"};
}
function stagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_CATALOGS_V2 === "true" && env.KMC_CATALOG_STAGING_PROJECT_ID === project;
}

module.exports = {CATEGORIES, publicOption, stagingAllowed};
