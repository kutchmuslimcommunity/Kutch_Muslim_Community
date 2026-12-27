"use strict";

// Step 13 — intentionally small, explicit write contract. Never accept arbitrary
// user document keys or client-controlled verification/publication fields.
const { ageAt } = require("./community_statistics_policy");
const { permittedQuickPreference } = require("./member_preferences_policy");
const { validHealthPatch } = require("./main_profile_health_policy");
const { activePrivacyOwner } = require("./member_privacy_policy");

const EDITABLE = new Set([
  "name", "surname", "gender", "bloodGroup", "maritalStatus",
  "hasDisability", "disabilityType", "disabilityPercentage", "isNRI",
  "interestedInMarriage", "lookingForJob", "contactForBloodDonation",
  "lastBloodDonationDate", "showPhotoInMatrimonial", "fatherName", "fatherSurname",
  "fatherAadhaar", "fatherMobile", "isFatherAlive", "motherName", "motherAadhaar",
  "isMotherAlive", "husbandName", "husbandSurname", "husbandAadhaar",
  "brotherName", "brotherMobile", "samaj", "taluka", "cityVillage", "education",
  "islamicQualification", "occupation", "monthlyIncome", "bio",
  "samajikPosition", "politicalPosition", "dependentDetails"
]);
const BOOL_SELECT = new Set([
  "hasDisability", "isNRI", "interestedInMarriage", "lookingForJob",
  "contactForBloodDonation", "showPhotoInMatrimonial", "isFatherAlive", "isMotherAlive"
]);
const ID_KEYS = ["fatherAadhaar", "motherAadhaar", "husbandAadhaar"];
const PHONE_KEYS = ["fatherMobile", "brotherMobile"];
const PREFERENCE_KEYS = ["interestedInMarriage", "lookingForJob", "contactForBloodDonation"];
// Match the existing bilingual contract even when no counterpart is submitted.
const MAX_TEXT = { name: 100, surname: 100, bio: 500, samajikPosition: 160, politicalPosition: 160 };
// Must mirror ProfileBilingualFields.kt. Catalogs, mobile, IDs and verified titles
// are deliberately excluded. Generated text is never treated as verified.
const BILINGUAL_MAIN = Object.freeze({
  name:100, surname:100, fatherName:100, fatherSurname:100,
  motherName:100, husbandName:100, husbandSurname:100, brotherName:100,
  bio:500, samajikPosition:160, politicalPosition:160
});
const BILINGUAL_SPECIAL = Object.freeze({
  career:{ highestQualification:160, employerIndustry:160, employerLocation:160, employerIndustryOther:160, currentEmployer:160, department:160, designation:160, currentRole:160, preferredLocation:500, jobTitle:500, skills:800, careerObjective:800, professionalIntroduction:800 },
  matrimonial:{ familyIntroduction:800, about:800, expectations:800, maritalDetails:800, publicAbout:400, publicExpectations:400 },
  samajik:{ responsibilities:800, contribution:800, publicIntroduction:800 },
  political:{ responsibilities:800, publicIntroduction:800 },
  other:{ profileTitle:100, description:800, services:800 },
  doctor:{ clinicName:100, clinicAddress:800 },
  lawyer:{ officeAddress:800, services:800 }
});
const BILINGUAL_KEYS = new Set(["originalText","nameEn","nameGu","sourceLanguage","counterpartStatus"]);
const BILINGUAL_STATUSES = new Set(["pending","manual","suggested","unavailable"]);
const { detectLanguage } = require("./bilingual_translation_policy");
function validateBilingualPatch(raw, canonical, limits) {
  if (!isObject(raw) || Object.keys(raw).length > Object.keys(limits).length) return null;
  const cleaned = {};
  for (const [key, item] of Object.entries(raw)) {
    const limit = limits[key];
    if (!limit || !isObject(item) || Object.keys(item).length !== 5 ||
      Object.keys(item).some(k => !BILINGUAL_KEYS.has(k))) return null;
    const value = {};
    for (const k of BILINGUAL_KEYS) {
      if (!safeString(item[k], limit)) return null;
      value[k] = item[k].trim();
    }
    if (value.originalText !== (canonical[key] || "").trim()) return null;
    if (value.sourceLanguage !== detectLanguage(value.originalText)) return null;
    if (!BILINGUAL_STATUSES.has(value.counterpartStatus)) return null;
    if (value.sourceLanguage === "en" && value.nameEn !== value.originalText ||
        value.sourceLanguage === "gu" && value.nameGu !== value.originalText) return null;
    const alt = value.sourceLanguage === "en" ? value.nameGu :
      value.sourceLanguage === "gu" ? value.nameEn : "";
    const target = value.sourceLanguage === "en" ? "gu" : "en";
    if (alt && detectLanguage(alt) !== target) return null;
    if (value.sourceLanguage !== "en" && value.sourceLanguage !== "gu") {
      if (value.nameEn || value.nameGu || value.counterpartStatus !== "pending") return null;
    } else if (alt && !["manual","suggested"].includes(value.counterpartStatus) ||
      !alt && ["manual","suggested"].includes(value.counterpartStatus)) return null;
    cleaned[key] = value;
  }
  return cleaned;
}
const RESERVED_PROFILE_KEYS = new Set([
  "memberId", "mobile", "dob", "uid", "role", "adminRole", "isAdmin",
  "accountStatus", "accountActivated", "phoneOwnershipVerified", "verified",
  "dependentsVerifiedMemberIds", "dependentsPendingMemberIds",
  "incomeDisclosureStatus", "incomeAssumedAbove30000ForStats",
  "excludeFromLowIncomeMIS", "nextWholeBloodDonationDate", "updatedAt"
]);

// Mirror the authored Kotlin SpecializedProfileSchema.kt field IDs; only
// user-editable values are accepted. No administrative/verified fields.
const SPECIAL_FIELDS = Object.freeze({
  "career": ["highestQualification", "employerIndustry", "employerIndustryOther", "employerLocation", "employerStartDate", "employerEndDate", "currentAnnualCtc", "expectedAnnualCtc", "careerTrack", "careerTrackOther", "jobsMediaConsent", "jobsMainPhotoConsent", "preferredContract", "preferredShift", "expectedPayUnit", "expectedPayAmount", "currentPayUnit", "currentPayAmount", "experienceYears", "experienceMonths", "careerEmail", "currentEmployer", "department", "designation", "currentRole", "projectRecords", "itSkillRecords", "languageRecords", "isFresher", "jobTitle", "employmentStatus", "industry", "industryOther", "employmentType", "workMode", "experience", "skills", "qualifications", "locationScope", "preferredLocation", "expectedSalary", "availability", "currentSalary", "certifications", "languagesKnown", "careerObjective", "professionalIntroduction", "portfolio", "contactVisibility", "listingRequest", "educationRecords", "employmentRecords"],
  "matrimonial": ["directSharingVersion", "selfNamaz", "selfIslamicEducation", "selfIslamicKnowledge", "selfBeard", "selfSalwarKurta", "selfHijab", "selfBurqa", "partnerNamaz", "partnerIslamicEducation", "partnerIslamicKnowledge", "partnerBeard", "partnerSalwarKurta", "partnerHijab", "partnerBurqa", "incomeDefaultInitialized", "faithListingVersion", "publicAbout", "publicExpectations", "partnerEmployment", "partnerChildrenPreference", "willingToRelocate", "currentlyEarning", "incomeRange", "incomeOther", "heightUnit", "heightCm", "heightFeet", "heightInches", "weightKg", "hasChildren", "childrenCount", "childrenLivingWith", "maritalDetails", "familyIntroduction", "about", "partnerAgeMin", "partnerAgeMax", "partnerEducation", "partnerEducationOther", "partnerLocationScope", "partnerLocation", "partnerLocationOther", "partnerMaritalStatus", "expectations", "preferredContactMethod", "photoConsent", "contactVisibility", "listingRequest", "childrenDetails"],
  "samajik": ["membershipType", "organization", "designation", "scope", "areaName", "memberSince", "servingSince", "appointmentReference", "responsibilities", "contribution", "publicIntroduction", "contactVisibility", "listingRequest"],
  "political": ["participationType", "organization", "designation", "level", "area", "servingSince", "electionYear", "responsibilities", "publicIntroduction", "contactVisibility", "listingRequest"],
  "other": ["category", "categoryOther", "profileTitle", "description", "services", "serviceScope", "area", "availability", "contact", "contactVisibility", "listingRequest"],
  "doctor": ["qualification", "specialization", "registrationNumber", "clinicName", "clinicAddress", "experience", "timings", "contact", "listingRequest"],
  "lawyer": ["qualification", "registrationNumber", "practiceArea", "experience", "officeAddress", "services", "contact", "listingRequest"]
});
const STRUCTURED = Object.freeze({
  career: new Set(["educationRecords", "employmentRecords", "projectRecords", "itSkillRecords", "languageRecords"]),
  matrimonial: new Set(["childrenDetails"])
});
const RECORD_KEYS = Object.freeze({
  educationRecords: new Set(["qualification", "course", "institution", "passingYear", "specialization", "startYear", "grade", "courseType"]),
  employmentRecords: new Set(["employer", "role", "startDate", "endDate", "currentlyWorkingHere", "responsibilities"]),
  projectRecords: new Set(["name", "client", "role", "description", "status", "startDate", "endDate", "skillsUsed"]),
  itSkillRecords: new Set(["name", "version", "lastUsedYear", "years", "months", "proficiency"]),
  languageRecords: new Set(["name", "proficiency", "read", "write", "speak"]),
  childrenDetails: new Set(["gender", "age"])
});
function validDayMonthYear(raw) {
  const m = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(raw);
  if (!m) return null;
  const day = Number(m[1]), month = Number(m[2]), year = Number(m[3]);
  if (year < 1900 || year > new Date().getUTCFullYear() + 1) return null;
  const d = new Date(Date.UTC(year, month - 1, day));
  if (d.getUTCFullYear() !== year || d.getUTCMonth() + 1 !== month || d.getUTCDate() !== day) return null;
  return year * 12 + month;
}
/** An owner may save unfinished optional history; malformed or future intervals
 * are rejected. Only complete intervals contribute to calculated experience. */
function employmentDraftValid(records, now = new Date()) {
  const lastMonth = now.getUTCFullYear() * 12 + now.getUTCMonth() + 1;
  for (const row of records) {
    if (row.currentlyWorkingHere && !["Yes", "No"].includes(row.currentlyWorkingHere)) return false;
    const start = row.startDate ? validDayMonthYear(row.startDate) : null;
    const end = row.endDate ? validDayMonthYear(row.endDate) : null;
    if ((row.startDate && start === null) || (row.endDate && end === null)) return false;
    if (start !== null && start > lastMonth || end !== null && end > lastMonth) return false;
    if (start !== null && end !== null && end < start && row.currentlyWorkingHere !== "Yes") return false;
  }
  return true;
}

function workExperienceMonths(records, now = new Date()) {
  const intervals = [];
  for (const row of records) {
    if (!row.employer?.trim() || !row.role?.trim()) return null;
    if (row.currentlyWorkingHere !== "Yes" && row.currentlyWorkingHere !== "No") return null;
    const start = validDayMonthYear(row.startDate || "");
    const end = row.currentlyWorkingHere === "Yes" ? now.getUTCFullYear() * 12 + now.getUTCMonth() + 1
      : validDayMonthYear(row.endDate || "");
    if (start === null || end === null || end < start || end > now.getUTCFullYear() * 12 + now.getUTCMonth() + 1) return null;
    intervals.push([start, end + 1]);
  }
  intervals.sort((a,b) => a[0] - b[0]);
  let total = 0, previousEnd = -1;
  for (const [from, to] of intervals) {
    total += Math.max(0, to - Math.max(from, previousEnd));
    previousEnd = Math.max(previousEnd, to);
  }
  return total;
}
const isObject = x => x !== null && typeof x === "object" && !Array.isArray(x) && Object.getPrototypeOf(x) === Object.prototype;
const safeString = (v, max = 300) => typeof v === "string" && v.length <= max && !/[\x00-\x08\x0b\x0c\x0e-\x1f]/.test(v);
const yesNo = x => x === "Yes" || x === "No" || x === "";

function stagingProfileSaveAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    (!env.GCLOUD_PROJECT || !env.GOOGLE_CLOUD_PROJECT || env.GCLOUD_PROJECT === env.GOOGLE_CLOUD_PROJECT) &&
    env.KMC_ENABLE_PROFILE_SAVE_V2 === "true" && env.KMC_PROFILE_SAVE_STAGING_PROJECT_ID === project;
}

function validateDependents(raw, profile) {
  if (!Array.isArray(raw) || raw.length > 30) return null;
  const ids = new Set();
  const output = [];
  for (const item of raw) {
    if (!isObject(item) || Object.keys(item).some(k => !["memberId", "name", "givenName", "surname", "relation", "registered", "linkStatus", "bilingualFields"].includes(k)) ||
        !/^[0-9]{8}$/.test(item.memberId) || item.memberId === profile.memberId || ids.has(item.memberId) ||
        !safeString(item.name, 120) || !item.name.trim() ||
        !safeString(item.relation, 80) || !item.relation.trim()) return null;
    ids.add(item.memberId);
    // Never import client-declared verified/registered relationships as truth.
    const row = { memberId: item.memberId, name: item.name.trim(),
      relation: item.relation.trim(), registered: false, linkStatus: "pendingVerification" };
    if (Object.hasOwn(item, "givenName") || Object.hasOwn(item, "surname")) {
      if (!safeString(item.givenName, 100) || !item.givenName.trim() ||
          !safeString(item.surname, 100) || /[\t\r\n\x7f]/.test(item.givenName + item.surname)) return null;
      row.givenName = item.givenName.trim(); row.surname = item.surname.trim();
    }
    if (Object.hasOwn(item,"bilingualFields")) {
      if (!Object.hasOwn(row,"givenName")) return null;
      const bilingual = validateBilingualPatch(item.bilingualFields,row,{givenName:100,surname:100});
      if (!bilingual) return null;
      row.bilingualFields=bilingual;
    }
    output.push(row);
  }
  return output;
}

function validateMainChanges(raw, profile, now = new Date(), customDisability=false) {
  if (!isObject(raw) || Object.keys(raw).length > EDITABLE.size) return null;
  if (Object.keys(raw).some(k => !EDITABLE.has(k) || RESERVED_PROFILE_KEYS.has(k))) return null;
  const changed = {};
  for (const [key, value] of Object.entries(raw)) {
    if (key === "dependentDetails") {
      const dependents = validateDependents(value, profile);
      if (dependents === null) return null;
      changed.dependentDetails = dependents;
      changed.dependentsPendingMemberIds = dependents.map(x => x.memberId);
      changed.dependentsVerifiedMemberIds = (Array.isArray(profile.dependentsVerifiedMemberIds)
        ? profile.dependentsVerifiedMemberIds : []).filter(x => dependents.some(y => y.memberId === x));
    } else if (!safeString(value, MAX_TEXT[key] || 300) || (Object.hasOwn(MAX_TEXT,key) && /\x7f/.test(value)) ||
        (["name", "surname"].includes(key) && /[\t\r\n]/.test(value))) return null;
    else changed[key] = value.trim();
  }
  for (const key of BOOL_SELECT) {
    if (key in changed && !yesNo(changed[key])) return null;
  }
  if ("name" in changed && !changed.name) return null;
  if ("surname" in changed && !changed.surname) return null;
  if ("gender" in changed && !["Male", "Female", "Other"].includes(changed.gender)) return null;
  if (!validHealthPatch(changed, profile, customDisability)) return null;
  if ("maritalStatus" in changed && !["Single", "Married", "Divorced", "Widowed", "Widower"].includes(changed.maritalStatus)) return null;
  if ("lastBloodDonationDate" in changed && changed.lastBloodDonationDate &&
      validDayMonthYear(changed.lastBloodDonationDate) === null) return null;
  for (const key of ID_KEYS) {
    if (key in changed && changed[key] && (!/^\d{8}$/.test(changed[key]) || changed[key] === profile.memberId)) return null;
  }
  for (const key of PHONE_KEYS) {
    if (key in changed && changed[key] && !/^[6-9][0-9]{9}$/.test(changed[key])) return null;
  }
  const next = { ...profile, ...changed };
  if (ID_KEYS.some((k, i) => ID_KEYS.slice(i+1).some(other => next[k] && next[k] === next[other]))) return null;
  const age = ageAt(profile.dob, now);
  if (age === null) return null;
  if (age < 18 && next.maritalStatus !== "Single") return null;
  if (age < 18 && next.lookingForJob === "Yes") return null;
  for (const key of PREFERENCE_KEYS) {
    if (key in changed && !permittedQuickPreference({field: key, value: changed[key]}, next, now)) return null;
    // A demographic change must not leave an already opted-in preference ineligible.
    if (next[key] === "Yes" && !permittedQuickPreference({field: key, value: "Yes"}, next, now)) return null;
  }
  if ("monthlyIncome" in changed) {
    changed.incomeDisclosureStatus = changed.monthlyIncome === "Do Not Want to Disclose" ? "undisclosed" : "disclosed";
    changed.excludeFromLowIncomeMIS = changed.incomeDisclosureStatus === "undisclosed";
  }
  if ("lastBloodDonationDate" in changed || "gender" in changed || "contactForBloodDonation" in changed) {
    // No stale previously computed medical eligibility date on profile changes.
    changed.nextWholeBloodDonationDate = "";
  }
  return changed;
}

function validateStructuredRecords(list, type) {
  const limit = type === "childrenDetails" ? 20 : type === "employmentRecords" ? 20 : 30;
  if (!Array.isArray(list) || list.length > limit) return null;
  const out = [];
  for (const entry of list) {
    if (!isObject(entry) || Object.keys(entry).length > 20) return null;
    const cleaned = {};
    for (const [key, value] of Object.entries(entry)) {
      if (!RECORD_KEYS[type]?.has(key) || !safeString(value, 500)) return null;
      cleaned[key] = value.trim();
    }
    if (type === "educationRecords" && cleaned.passingYear &&
        (!/^\d{4}$/.test(cleaned.passingYear) || Number(cleaned.passingYear) < 1900 ||
         Number(cleaned.passingYear) > new Date().getUTCFullYear() + 1)) return null;
    if (type === "childrenDetails" && (Number(cleaned.age) < 0 || Number(cleaned.age) > 60 ||
        !/^\d{1,2}$/.test(cleaned.age || "") || !["Male", "Female", "Other"].includes(cleaned.gender))) return null;
    out.push(cleaned);
  }
  if (type === "employmentRecords" &&
      (out.filter(x => x.currentlyWorkingHere === "Yes").length > 1 || !employmentDraftValid(out))) return null;
  return out;
}

function validateSpecialized(raw, profile, mainChanges, now = new Date()) {
  if (!Array.isArray(raw) || raw.length > 7) return null;
  const seen = new Set();
  const next = {...profile, ...mainChanges};
  const age = ageAt(profile.dob, now);
  const out = [];
  for (const item of raw) {
    if (!isObject(item) || Object.keys(item).sort().join("|") !== "revision|type|values" ||
        (item.revision !== null && (!Number.isSafeInteger(item.revision) || item.revision < 0)) ||
        typeof item.type !== "string" || !SPECIAL_FIELDS[item.type] || seen.has(item.type) || !isObject(item.values)) return null;
    seen.add(item.type);
    if (Object.keys(item.values).length > SPECIAL_FIELDS[item.type].length + 1) return null;
    if (Object.keys(item.values).some(k => k !== "bilingualFields" && !SPECIAL_FIELDS[item.type].includes(k))) return null;
    if (item.type === "career" && (age === null || age < 18 || next.lookingForJob !== "Yes")) return null;
    if (item.type === "matrimonial" && (age === null || age < 18 || next.interestedInMarriage !== "Yes" ||
        !["Male", "Female"].includes(next.gender) || (next.gender === "Female" && next.maritalStatus === "Married"))) return null;
    const cleaned = {};
    for (const [key, value] of Object.entries(item.values)) {
      if (key === "bilingualFields") continue;
      if (STRUCTURED[item.type]?.has(key)) {
        const records = validateStructuredRecords(value, key);
        if (records === null) return null;
        cleaned[key] = records;
      } else if (!safeString(value, key === "about" || key === "skills" || key === "description" ? 1600 : 1000)) return null;
      else cleaned[key] = value.trim();
    }
    if (Object.hasOwn(item.values, "bilingualFields")) {
      const translated = validateBilingualPatch(item.values.bilingualFields, cleaned, BILINGUAL_SPECIAL[item.type] || {});
      if (translated === null) return null;
      cleaned.bilingualFields = translated;
    }
    if (item.type === "career") delete cleaned.listingRequest;
    else if (cleaned.listingRequest != null && !["Private", "Request Review"].includes(cleaned.listingRequest) &&
      !(item.type === "matrimonial" && cleaned.listingRequest === "Owner Save")) return null;
    if (cleaned.photoConsent != null && !yesNo(cleaned.photoConsent)) return null;
    // Mirror the Android form's conditional choices. The server is authoritative;
    // callers may bypass the UI or submit malformed values directly.
    if (item.type === "matrimonial") {
      if (!require("./matrimonial_listing_fields").validNewListingFields(cleaned) || !require("./matrimonial_listing_fields").validFaithFields(cleaned, next.gender)) return null;
      if (cleaned.directSharingVersion !== undefined && (!["V35", "V36"].includes(cleaned.directSharingVersion) || cleaned.listingRequest !== "Owner Save")) return null;
      if (cleaned.incomeDefaultInitialized !== undefined && cleaned.incomeDefaultInitialized !== "Yes") return null;
      if (cleaned.faithListingVersion !== undefined && (cleaned.faithListingVersion !== "V34.4" || cleaned.listingRequest !== "Owner Save")) return null;
      if (cleaned.hasChildren !== undefined && !yesNo(cleaned.hasChildren)) return null;
      if (cleaned.currentlyEarning !== undefined && !yesNo(cleaned.currentlyEarning)) return null;
      if (cleaned.heightUnit && !["cm", "ft"].includes(cleaned.heightUnit)) return null;
      const boundedInteger = (value, min, max) => value === undefined || value === "" ||
        (/^\d+$/.test(value) && Number(value) >= min && Number(value) <= max);
      if (!boundedInteger(cleaned.partnerAgeMin, 18, 85) ||
          !boundedInteger(cleaned.partnerAgeMax, 18, 85) ||
          (cleaned.partnerAgeMin && cleaned.partnerAgeMax &&
            Number(cleaned.partnerAgeMin) > Number(cleaned.partnerAgeMax))) return null;
      if (!boundedInteger(cleaned.heightCm, 90, 250) ||
          !boundedInteger(cleaned.heightFeet, 3, 8) ||
          !boundedInteger(cleaned.heightInches, 0, 11) || !boundedInteger(cleaned.weightKg, 25, 250)) return null;
      if (cleaned.heightUnit === "cm" && (cleaned.heightFeet || cleaned.heightInches)) return null;
      if (cleaned.heightUnit === "ft" && (cleaned.heightCm ||
          (cleaned.heightInches && !cleaned.heightFeet))) return null;
    }
    if (item.type === "matrimonial" && cleaned.listingRequest === "Owner Save" &&
        !require("./matrimonial_owner_save_policy").validOwnerSaveDetails(next, cleaned)) return null;
    if (item.type === "career") {
      if (require("./career_profile_v33_policy").validateCareer(cleaned, now)) return null;
      if (cleaned.isFresher !== undefined && !yesNo(cleaned.isFresher)) return null;
      const fresher = cleaned.isFresher === "Yes" || cleaned.employmentStatus === "Fresher";
      if (Array.isArray(cleaned.employmentRecords)) {
        const experienceMonths = workExperienceMonths(cleaned.employmentRecords);
        // An unfinished history has no calculated experience; it does not block publication.
        cleaned.totalWorkExperienceMonths = fresher ? 0 : (experienceMonths ?? 0);
      }
      // Derived attributes cannot come from the caller.
    }
    out.push({type: item.type, values: cleaned, revision: item.revision});
  }
  return out;
}

/** A valid owner save is the publication action. No completeness or review gate. */
function careerPublicationEligible(member, values, now = new Date()) {
  const age = ageAt(member?.dob, now);
  return age !== null && age >= 18 && member?.lookingForJob === "Yes" &&
    !!values && typeof values === "object" && !Array.isArray(values) &&
    !require("./career_profile_v33_policy").validateCareer(values, now);
}

function validateSaveRequest(payload, profile, now = new Date(), customDisability=false) {
  if (!isObject(payload) || Object.keys(payload).some(k => !["main","revision","specialized","bilingualFields"].includes(k)) ||
      !Object.hasOwn(payload,"main") || !Object.hasOwn(payload,"revision") || !Object.hasOwn(payload,"specialized")) return null;
  if (payload.revision !== null && (!Number.isSafeInteger(payload.revision) || payload.revision < 0)) return null;
  // Dedicated matrimonial save validates its own eligibility without revalidating unrelated census form choices.
  const matrimonialOnly = isObject(payload.main) && !Object.keys(payload.main).length &&
    Array.isArray(payload.specialized) && payload.specialized.length === 1 &&
    payload.specialized[0]?.type === "matrimonial" && payload.specialized[0]?.values?.listingRequest === "Owner Save" &&
    isObject(payload.bilingualFields || {}) && !Object.keys(payload.bilingualFields || {}).length;
  const main = matrimonialOnly ? {} : validateMainChanges(payload.main, profile, now, customDisability);
  if (main === null) return null;
  const bilingualFields = validateBilingualPatch(payload.bilingualFields || {}, {...profile,...main}, BILINGUAL_MAIN);
  if (bilingualFields === null) return null;
  const specialized = validateSpecialized(payload.specialized, profile, main, now);
  if (specialized === null || (!Object.keys(main).length && !specialized.length && !Object.keys(bilingualFields).length)) return null;
  return {main, bilingualFields, specialized, revision: payload.revision};
}

module.exports = { EDITABLE, SPECIAL_FIELDS, stagingProfileSaveAllowed, validateMainChanges,
  validateDependents, validateSpecialized, validateSaveRequest, workExperienceMonths,
  validateBilingualPatch, BILINGUAL_MAIN, BILINGUAL_SPECIAL, activePrivacyOwner,
  careerPublicationEligible };
