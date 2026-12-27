"use strict";

const { ageAt } = require("./community_statistics_policy");
const { expectedDependentGender } = require("./census_registration_policy");
const { isLivingPerson } = require("./member_lifecycle_policy");
const { detectLanguage } = require("./bilingual_translation_policy");
const { isDeepStrictEqual: equal } = require("node:util");
const PROJECT = "kutchmuslimcommunity-12f45";
const RELATIONS = new Set(["Mother","Father","Wife","Husband","Son","Daughter","Brother","Sister","Grandfather","Grandmother","Other Family Member"]);
const ROLE_KEYS = {Father:"fatherAadhaar",Mother:"motherAadhaar",Wife:"wifeAadhaar",Husband:"husbandAadhaar"};
const MAPS = ["dependentNamesById","dependentRelationsById","dependentGivenNamesById","dependentSurnamesById",
  "dependentBilingualNamesById","dependentBilingualGivenNamesById","dependentBilingualSurnamesById"];
const validId = v => typeof v === "string" && /^[0-9]{8}$/.test(v);
const obj = v => v && typeof v === "object" && !Array.isArray(v) ? v : {};
const ids = v => Array.isArray(v) ? v : null;
const str = v => typeof v === "string" ? v.trim() : "";
function fullName(given, surname) {
  const a = str(given), b = str(surname), l = a.toLocaleLowerCase("en"), s = b.toLocaleLowerCase("en");
  return !a || !b || l === s || l.endsWith(` ${s}`) ? a : `${a} ${b}`;
}
function draft(text, previous) {
  if (previous?.originalText === text) return previous;
  const language = detectLanguage(text);
  return { originalText:text, nameEn:language === "en" ? text : "", nameGu:language === "gu" ? text : "",
    sourceLanguage:language, counterpartStatus:"pending" };
}
function fullDraft(name,given,surname,previous) {
  const result=draft(name,previous);
  if (!["en","gu"].includes(result.sourceLanguage)) return result;
  const key=result.sourceLanguage === "en" ? "nameGu" : "nameEn";
  if (!given[key] || (surname.originalText && !surname[key])) return result;
  const translated=fullName(given[key],surname[key]);
  if (translated.length>100 || detectLanguage(translated) !== (key === "nameGu" ? "gu" : "en")) return result;
  return {...result,[key]:translated,counterpartStatus:given.counterpartStatus === "manual" || surname.counterpartStatus === "manual" ? "manual" : "suggested"};
}
function fields(prefix, value) {
  return Object.fromEntries(Object.entries({original:"originalText",english:"nameEn",gujarati:"nameGu",
    sourceLanguage:"sourceLanguage",translationStatus:"counterpartStatus"}).map(([suffix,key]) => [`${prefix}_${suffix}`, value?.[key] || ""]));
}
function enabled(env) {
  return env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION === "true" &&
    env.KMC_ENABLE_CENSUS_DISCOVERY_V3 === "true" && env.KMC_CENSUS_STAGING_PROJECT_ID === PROJECT;
}
function ownerEligible(p, now) {
  const age = ageAt(p.dob, now);
  return age !== null && age >= 18 && !!str(p.monthlyIncome) && p.monthlyIncome !== "No Income" &&
    !["Unemployed","Student","Housewife"].includes(p.occupation);
}
function oldIds(profile, v2, v4) {
  const a = ids(profile.dependentsPendingMemberIds), b = ids(v2.dependentsPendingMemberIds), c = ids(v4.dependentMemberIds);
  if (!a || !b || !c || a.length > 30 || a.some(x => !validId(x) || x === profile.memberId) ||
      new Set(a).size !== a.length || !equal(a,b) || !equal(a,c) || v4.dependentCount !== a.length) return null;
  // An independently repaired registry or Profile must never be overwritten.
  for (const key of MAPS) {
    for (const [id, value] of Object.entries(obj(profile[key]))) {
      if (!a.includes(id) || !equal(value,obj(v2[key])[id])) return null;
    }
    if (Object.keys(obj(v2[key])).some(id => !a.includes(id))) return null;
  }
  if (Array.isArray(profile.dependentDetails) && profile.dependentDetails.length) {
    if (!equal(profile.dependentDetails.map(x=>x?.memberId), a)) return null;
    for (const row of profile.dependentDetails) {
      if (str(row.name) && str(row.name) !== str(v2.dependentNamesById?.[row.memberId]) ||
          str(row.relation) && str(row.relation) !== str(v2.dependentRelationsById?.[row.memberId])) return null;
    }
  }
  return a;
}
function validRelation(owner, row) {
  const {memberId:id, relation} = row;
  if (!validId(id) || id === owner.memberId || !RELATIONS.has(relation) ||
      (owner.gender === "Male" && relation === "Husband") || (owner.gender === "Female" && relation === "Wife")) return false;
  if (Object.entries(ROLE_KEYS).some(([role,key]) => str(owner[key]) && owner[key] === id && role !== relation)) return false;
  if (ROLE_KEYS[relation] && str(owner[ROLE_KEYS[relation]]) && owner[ROLE_KEYS[relation]] !== id) return false;
  if (["Father","Mother"].some(role=>owner[`is${role}Alive`] === "No" && (role === relation || owner[ROLE_KEYS[role]] === id))) return false;
  return true;
}
function targetAllowed(row, records) {
  // Check both census projections and legacy/linked accounts, not a client flag.
  if (!Array.isArray(records) || records.some(r => !r || r.memberId !== row.memberId || !isLivingPerson(r))) return false;
  const expected = expectedDependentGender(row.relation);
  if (!expected || !records.length) return true; // unregistered reference, never verified
  const genders = records.map(r=>r.gender).filter(g=>typeof g === "string" && g);
  return genders.length > 0 && genders.every(g=>g === expected);
}
/** Pure write plan; only explicit dependent edits, never identity or other members. */
function planDependentUpdate({rows, profile, v2, v4, previousDocs, targets, nextOwner=profile, now=new Date()}) {
  const before = oldIds(profile,v2,v4);
  if (!before || !Array.isArray(rows) || rows.length > 20 || new Set(rows.map(r=>r.memberId)).size !== rows.length ||
      (rows.length && !ownerEligible(nextOwner,now))) return null;
  // Protect owner demographics used to validate dependent links.
  const ownerKeys = ["gender","dob","surname","monthlyIncome","occupation","maritalStatus","isFatherAlive","isMotherAlive",...Object.values(ROLE_KEYS)];
  if (ownerKeys.some(key=>str(profile[key]) !== str(v2[key]) || str(profile[key]) !== str(v4[key]))) return null;
  const oldVerified = new Set(Array.isArray(profile.dependentsVerifiedMemberIds) ? profile.dependentsVerifiedMemberIds : []);
  for (const id of before) {
    const row = previousDocs.get(id);
    if (!row || row.parentMemberId !== profile.memberId || row.memberId !== id || row.registrationSchemaVersion !== 4 ||
        str(row.relationship) !== str(v2.dependentRelationsById?.[id]) ||
        str(row.fullName) !== str(v2.dependentNamesById?.[id])) return null;
    if (["givenName","surname"].some((key)=>Object.hasOwn(obj(v2[key === "givenName" ? "dependentGivenNamesById" : "dependentSurnamesById"]), id) &&
        str(row[key]) !== str(v2[key === "givenName" ? "dependentGivenNamesById" : "dependentSurnamesById"][id]))) return null;
    for (const [prefix,map] of [["fullName","dependentBilingualNamesById"],["givenName","dependentBilingualGivenNamesById"],["surname","dependentBilingualSurnamesById"]]) {
      const prior = v2[map]?.[id];
      if (prior && Object.entries(fields(prefix,prior)).some(([key,value])=>str(row[key]) !== str(value))) return null;
    }
  }
  const nextIds = rows.map(r=>r.memberId), maps = Object.fromEntries(MAPS.map(k=>[k,{}]));
  const writes = [], deletes = [], details = [];
  for (const [position,row] of rows.entries()) {
    const id = row.memberId, old = previousDocs.get(id);
    if (!validRelation(nextOwner,row) || (!before.includes(id) && old) || !targetAllowed(row,targets.get(id))) return null;
    const same = before.includes(id) && row.name === str(old.fullName) && row.relation === str(old.relationship) &&
      (!str(old.givenName) || row.givenName === str(old.givenName)) && (!str(old.surname) || row.surname === str(old.surname)) &&
      (!row.bilingualFields?.givenName || equal(row.bilingualFields.givenName,v2.dependentBilingualGivenNamesById?.[id])) &&
      (!row.bilingualFields?.surname || equal(row.bilingualFields.surname,v2.dependentBilingualSurnamesById?.[id]));
    // Explicit owner correction invalidates only this owner's prior verification.
    if (!same) oldVerified.delete(id);
    if (same) {
      // Copy original maps verbatim, including manually corrected translations.
      for (const key of MAPS) if (Object.hasOwn(obj(v2[key]),id)) maps[key][id]=v2[key][id];
      if (old.position !== position) writes.push({id, patch:{position}, create:false});
      details.push({memberId:id,name:row.name,relation:row.relation,givenName:str(old.givenName),surname:str(old.surname),registered:false,linkStatus:"pendingVerification"});
      continue;
    }
    const given = str(row.givenName), surname = str(row.surname);
    if (!given || given.length>100 || surname.length>100 || row.name.length>100 || row.name !== fullName(given,surname) ||
        /[\x00-\x1f\x7f]/.test(given+surname) ||
        (["Son","Daughter","Wife"].includes(row.relation) && surname !== str(nextOwner.surname))) return null;
    const givenDraft = row.bilingualFields?.givenName || draft(given, v2.dependentBilingualGivenNamesById?.[id]);
    const surnameDraft = row.bilingualFields?.surname || draft(surname, v2.dependentBilingualSurnamesById?.[id]);
    const nameDraft = fullDraft(row.name,givenDraft,surnameDraft,v2.dependentBilingualNamesById?.[id]);
    maps.dependentNamesById[id]=row.name; maps.dependentRelationsById[id]=row.relation;
    maps.dependentGivenNamesById[id]=given; maps.dependentSurnamesById[id]=surname;
    maps.dependentBilingualNamesById[id]=nameDraft; maps.dependentBilingualGivenNamesById[id]=givenDraft; maps.dependentBilingualSurnamesById[id]=surnameDraft;
    const patch={parentMemberId:profile.memberId,memberId:id,position,relationship:row.relation,givenName:given,surname,fullName:row.name,
      verifiedIdentity:false,registrationSchemaVersion:4, ...fields("givenName",givenDraft),...fields("surname",surnameDraft),...fields("fullName",nameDraft)};
    writes.push({id,patch,create:!old});
    details.push({memberId:id,name:row.name,relation:row.relation,givenName:given,surname,registered:false,linkStatus:"pendingVerification"});
  }
  for(const id of before) if (!nextIds.includes(id)) {
    oldVerified.delete(id);
    deletes.push(id);
  }
  const registry={dependentsPendingMemberIds:nextIds,...maps};
  const verified=[...oldVerified].filter(id=>nextIds.includes(id));
  const keepVerified = p => (Array.isArray(p.dependentsVerifiedMemberIds)?p.dependentsVerifiedMemberIds:[]).filter(id=>nextIds.includes(id)&&!writes.some(w=>w.id===id&&w.patch.verifiedIdentity===false));
  if (Object.hasOwn(v2,"dependentsVerifiedMemberIds")) registry.dependentsVerifiedMemberIds=keepVerified(v2);
  const fieldwise={dependentCount:nextIds.length,dependentMemberIds:nextIds};
  if (Object.hasOwn(v4,"dependentsVerifiedMemberIds")) fieldwise.dependentsVerifiedMemberIds=keepVerified(v4);
  return {registry, fieldwise,
    user:{...registry,dependentDetails:details,dependentsVerifiedMemberIds:verified}, writes,deletes};
}

module.exports = {enabled, oldIds, planDependentUpdate, targetAllowed};
