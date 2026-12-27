"use strict";

const { ageAt } = require("./community_statistics_policy");

// Registration-only identity hints. An 8-digit family ID is NOT ownership proof.
// Do not include mobile, Aadhaar, address, DOB, or account UID in responses.
const MEMBER_ID = /^[0-9]{8}$/;
const RELATION_FIELDS = Object.freeze({
  Father: { id: "fatherAadhaar", name: "fatherName", surname: "fatherSurname", gender: "Male", alive: "isFatherAlive" },
  Mother: { id: "motherAadhaar", name: "motherGivenName", fallback: "motherName", surname: "motherSurname", gender: "Female", alive: "isMotherAlive" },
  Husband: { id: "husbandAadhaar", name: "husbandName", surname: "husbandSurname", gender: "Male" },
  Wife: { id: "wifeAadhaar", name: "wifeName", surname: "wifeSurname", gender: "Female" }
});
const EXPECTED_GENDER = Object.freeze({
  Father: "Male", Mother: "Female", Husband: "Male", Wife: "Female",
  Son: "Male", Daughter: "Female", Brother: "Male", Sister: "Female",
  Grandfather: "Male", Grandmother: "Female"
});
const RELATIONS = new Set([...Object.keys(EXPECTED_GENDER), "Other Family Member"]);

function allowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return id === "kutchmuslimcommunity-12f45" &&
    env.KMC_CENSUS_PRODUCTION_PROJECT_ID === id &&
    env.KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1 === "true" &&
    typeof env.KMC_CENSUS_RATE_SALT === "string" &&
    env.KMC_CENSUS_RATE_SALT.length >= 32;
}

const clean = (value, max = 100) =>
  typeof value === "string" ? value.normalize("NFKC").trim().slice(0, max) : "";
const normalized = value => clean(value).toLocaleLowerCase("en").replace(/\s+/g, " ");
const joined = (given, surname) => {
  const a = clean(given), b = clean(surname);
  return !b || normalized(a) === normalized(b) || normalized(a).endsWith(` ${normalized(b)}`)
    ? a : [a, b].filter(Boolean).join(" ");
};

function sourceBilingual(record, key, original) {
  const fallback = { originalText: clean(original), nameEn: "", nameGu: "", sourceLanguage: "", counterpartStatus: "pending" };
  const flat = record?.[`${key}_original`] === original ? record : null;
  const nested = record?.bilingualFields?.[key];
  const source = flat ? {
    originalText: flat[`${key}_original`], nameEn: flat[`${key}_english`],
    nameGu: flat[`${key}_gujarati`], sourceLanguage: flat[`${key}_sourceLanguage`],
    counterpartStatus: flat[`${key}_translationStatus`]
  } : nested;
  if (clean(source?.originalText) !== fallback.originalText) {
    if (/[\u0A80-\u0AFF]/.test(fallback.originalText)) fallback.nameGu = fallback.originalText;
    else fallback.nameEn = fallback.originalText;
    fallback.sourceLanguage = fallback.nameGu ? "gu" : "en";
    return fallback;
  }
  return {
    originalText: fallback.originalText,
    nameEn: clean(source?.nameEn), nameGu: clean(source?.nameGu),
    sourceLanguage: source?.sourceLanguage === "gu" ? "gu" : "en",
    counterpartStatus: ["manual", "suggested", "pending", "unavailable"].includes(source?.counterpartStatus)
      ? source.counterpartStatus : "pending"
  };
}

function lifeStatus(record, aliveKey = "") {
  if (aliveKey && record?.[aliveKey] === "No") return "deceased";
  if (record?.isAlive === false || record?.isDeceased === true ||
      ["deceased", "dead"].includes(normalized(record?.lifeStatus)) ||
      record?.deceasedAt != null || record?.deathRecordedAt != null) return "deceased";
  return record?.[aliveKey] === "Yes" || record?.isAlive === true ? "living" : "unknown";
}

function fromRegistered(memberId, record, fieldWise = null, source = "census") {
  if (record?.memberId !== memberId || record.status === "rejected" ||
      record.disabled === true || record.deleted === true || record.isDeleted === true ||
      !clean(record.name)) return null;
  const original = fieldWise && fieldWise.memberId === memberId ? fieldWise : record;
  const given = clean(original.name || record.name), surname = clean(original.surname || record.surname);
  const gender = ["Male", "Female"].includes(record.gender) ? record.gender : null;
  return {
    memberId, givenName: given, surname, fullName: joined(given, surname), gender,
    age: ageAt(record.dob), source, verifiedIdentity: record.accountActivated === true && record.phoneOwnershipVerified === true,
    lifeStatus: lifeStatus(record),
    nameDraft: sourceBilingual(original, "name", given),
    surnameDraft: sourceBilingual(original, "surname", surname)
  };
}

function fromFamilyReference(memberId, parent, fieldWise, role) {
  const def = RELATION_FIELDS[role];
  if (!def || parent?.status !== "approved" || parent?.[def.id] !== memberId ||
      parent.deleted === true || parent.disabled === true) return null;
  const source = fieldWise?.memberId === parent.memberId ? fieldWise : parent;
  const given = clean(source[def.name] || source[def.fallback] || parent[def.name] || parent[def.fallback]);
  const surname = clean(source[def.surname] || parent[def.surname]);
  if (!given) return null;
  return {
    memberId, givenName: given, surname, fullName: joined(given, surname), gender: def.gender,
    lifeStatus: lifeStatus(parent, def.alive), source: "familyReference", verifiedIdentity: false,
    nameDraft: sourceBilingual(source, def.name, given),
    surnameDraft: sourceBilingual(source, def.surname, surname)
  };
}

function fromDependentReference(memberId, dependent) {
  if (dependent?.memberId !== memberId || !clean(dependent.givenName)) return null;
  const given = clean(dependent.givenName), surname = clean(dependent.surname);
  return {
    memberId, givenName: given, surname, fullName: joined(given, surname),
    gender: EXPECTED_GENDER[dependent.relationship] || null,
    lifeStatus: "unknown", source: "familyReference", verifiedIdentity: false,
    nameDraft: sourceBilingual(dependent, "givenName", given),
    surnameDraft: sourceBilingual(dependent, "surname", surname)
  };
}

function consolidate(references) {
  if (!references.length) return { member: null, reason: "not-found" };
  const first = references[0];
  for (const ref of references.slice(1)) {
    if (normalized(ref.givenName) !== normalized(first.givenName) ||
        (ref.surname && first.surname && normalized(ref.surname) !== normalized(first.surname)) ||
        (ref.gender && first.gender && ref.gender !== first.gender) ||
        (ref.lifeStatus !== "unknown" && first.lifeStatus !== "unknown" &&
         ref.lifeStatus !== first.lifeStatus)) {
      return { member: null, reason: "conflicting-references" };
    }
  }
  const enriched = references.reduce((best, item) =>
    (item.surname ? 1 : 0) + (item.nameDraft?.nameGu ? 1 : 0) + (item.surnameDraft?.nameGu ? 1 : 0) >
    (best.surname ? 1 : 0) + (best.nameDraft?.nameGu ? 1 : 0) + (best.surnameDraft?.nameGu ? 1 : 0)
      ? item : best, first);
  return { member: {
    ...enriched,
    lifeStatus: references.some(x => x.lifeStatus === "deceased") ? "deceased" :
      references.some(x => x.lifeStatus === "living") ? "living" : "unknown"
  }};
}

function compatible(member, relation) {
  return !EXPECTED_GENDER[relation] || !member.gender || member.gender === EXPECTED_GENDER[relation];
}

function lookupBudgetDecision(before, now) {
  const start = Number(before?.windowStartMs);
  const within = Number.isFinite(start) && start > 0 && now >= start && now - start < 900000;
  const count = within ? Number(before?.count) || 0 : 0;
  return count >= 10 ? null : { count: count + 1, windowStartMs: within ? start : now };
}

module.exports = {
  MEMBER_ID, RELATION_FIELDS, RELATIONS, allowed, clean, fromRegistered,
  fromFamilyReference, fromDependentReference, consolidate, compatible,
  lookupBudgetDecision
};
