# KMC 2.0 — Feature Completion Pass 11: Full replacement source files

Baseline: Pass 10 complete ZIP. These files contain the **entire new file content** for manual copy/paste.
All file paths below are relative to the Kutch_Muslim_Community project root. No live Firebase deployment was performed.

---

## `functions/profile_save_policy.js`

```javascript
"use strict";

// Step 13 — intentionally small, explicit write contract. Never accept arbitrary
// user document keys or client-controlled verification/publication fields.
const { ageAt } = require("./community_statistics_policy");
const { permittedQuickPreference } = require("./member_preferences_policy");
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
const MAX_TEXT = { bio: 2000, samajikPosition: 250, politicalPosition: 250 };
// Must mirror ProfileBilingualFields.kt. Catalogs, mobile, IDs and verified titles
// are deliberately excluded. Generated text is never treated as verified.
const BILINGUAL_MAIN = Object.freeze({
  name:100, surname:100, fatherName:100, fatherSurname:100,
  motherName:100, husbandName:100, husbandSurname:100, brotherName:100,
  bio:500, samajikPosition:160, politicalPosition:160
});
const BILINGUAL_SPECIAL = Object.freeze({
  career:{ jobTitle:100, skills:800, careerObjective:800, professionalIntroduction:800 },
  matrimonial:{ familyIntroduction:800, about:800, expectations:800, maritalDetails:800 },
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
  "career": ["isFresher", "jobTitle", "employmentStatus", "industry", "industryOther", "employmentType", "workMode", "experience", "skills", "qualifications", "locationScope", "preferredLocation", "expectedSalary", "availability", "currentSalary", "certifications", "languagesKnown", "careerObjective", "professionalIntroduction", "portfolio", "contactVisibility", "listingRequest", "educationRecords", "employmentRecords"],
  "matrimonial": ["currentlyEarning", "incomeRange", "incomeOther", "heightUnit", "heightCm", "heightFeet", "heightInches", "hasChildren", "childrenCount", "childrenLivingWith", "maritalDetails", "familyIntroduction", "about", "partnerAgeMin", "partnerAgeMax", "partnerEducation", "partnerEducationOther", "partnerLocationScope", "partnerLocation", "partnerLocationOther", "partnerMaritalStatus", "expectations", "preferredContactMethod", "photoConsent", "contactVisibility", "listingRequest", "childrenDetails"],
  "samajik": ["membershipType", "organization", "designation", "scope", "areaName", "memberSince", "servingSince", "appointmentReference", "responsibilities", "contribution", "publicIntroduction", "contactVisibility", "listingRequest"],
  "political": ["participationType", "organization", "designation", "level", "area", "servingSince", "electionYear", "responsibilities", "publicIntroduction", "contactVisibility", "listingRequest"],
  "other": ["category", "categoryOther", "profileTitle", "description", "services", "serviceScope", "area", "availability", "contact", "contactVisibility", "listingRequest"],
  "doctor": ["qualification", "specialization", "registrationNumber", "clinicName", "clinicAddress", "experience", "timings", "contact", "listingRequest"],
  "lawyer": ["qualification", "registrationNumber", "practiceArea", "experience", "officeAddress", "services", "contact", "listingRequest"]
});
const STRUCTURED = Object.freeze({
  career: new Set(["educationRecords", "employmentRecords"]),
  matrimonial: new Set(["childrenDetails"])
});
const RECORD_KEYS = Object.freeze({
  educationRecords: new Set(["qualification", "course", "institution", "passingYear"]),
  employmentRecords: new Set(["employer", "role", "startDate", "endDate", "currentlyWorkingHere", "responsibilities"]),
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
/** An owner may save an unfinished employment history privately. Malformed or
 * future-dated intervals are never accepted, and incomplete rows cannot publish. */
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
    env.KMC_ENABLE_PROFILE_SAVE_V2 === "true" && env.KMC_PROFILE_SAVE_STAGING_PROJECT_ID === project;
}

function validateDependents(raw, profile) {
  if (!Array.isArray(raw) || raw.length > 30) return null;
  const ids = new Set();
  const output = [];
  for (const item of raw) {
    if (!isObject(item) || Object.keys(item).some(k => !["memberId", "name", "relation", "registered", "linkStatus"].includes(k)) ||
        !/^[0-9]{8}$/.test(item.memberId) || item.memberId === profile.memberId || ids.has(item.memberId) ||
        !safeString(item.name, 120) || !item.name.trim() ||
        !safeString(item.relation, 80) || !item.relation.trim()) return null;
    ids.add(item.memberId);
    // Never import client-declared verified/registered relationships as truth.
    output.push({ memberId: item.memberId, name: item.name.trim(),
      relation: item.relation.trim(), registered: false, linkStatus: "pendingVerification" });
  }
  return output;
}

function validateMainChanges(raw, profile, now = new Date()) {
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
    } else if (!safeString(value, MAX_TEXT[key] || 300)) return null;
    else changed[key] = value.trim();
  }
  for (const key of BOOL_SELECT) {
    if (key in changed && !yesNo(changed[key])) return null;
  }
  if ("name" in changed && !changed.name) return null;
  if ("surname" in changed && !changed.surname) return null;
  if ("gender" in changed && !["Male", "Female", "Other"].includes(changed.gender)) return null;
  if ("bloodGroup" in changed && changed.bloodGroup && !/^(A|B|AB|O)[+-]$/.test(changed.bloodGroup)) return null;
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
    if (item.type === "career" && (age < 18 || next.lookingForJob !== "Yes")) return null;
    if (item.type === "matrimonial" && (age < 18 || next.interestedInMarriage !== "Yes")) return null;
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
    if (cleaned.listingRequest != null && !["Private", "Request Review"].includes(cleaned.listingRequest)) return null;
    if (cleaned.photoConsent != null && !yesNo(cleaned.photoConsent)) return null;
    // Mirror the Android form's conditional choices. The server is authoritative;
    // callers may bypass the UI or submit malformed values directly.
    if (item.type === "matrimonial") {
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
          !boundedInteger(cleaned.heightInches, 0, 11)) return null;
      if (cleaned.heightUnit === "cm" && (cleaned.heightFeet || cleaned.heightInches)) return null;
      if (cleaned.heightUnit === "ft" && (cleaned.heightCm ||
          (cleaned.heightInches && !cleaned.heightFeet))) return null;
    }
    if (item.type === "career") {
      if (cleaned.isFresher !== undefined && !yesNo(cleaned.isFresher)) return null;
      const fresher = cleaned.isFresher === "Yes" || cleaned.employmentStatus === "Fresher";
      if (Array.isArray(cleaned.employmentRecords)) {
        const experienceMonths = workExperienceMonths(cleaned.employmentRecords);
        // An unfinished private draft has no verified/calculated experience.
        // Publication eligibility independently requires complete records.
        cleaned.totalWorkExperienceMonths = fresher ? 0 : (experienceMonths ?? 0);
      }
      // Derived attributes cannot come from the caller.
    }
    out.push({type: item.type, values: cleaned, revision: item.revision});
  }
  return out;
}

/** Career Save publishes automatically ONLY when the complete directory form is eligible.
 * Incomplete owner drafts may be persisted privately for later completion. */
function careerPublicationEligible(member, values, now = new Date()) {
  const age = ageAt(member?.dob, now);
  if (age === null || age < 18 || member?.lookingForJob !== "Yes" ||
      !values || !["Yes", "No", ""].includes(values.isFresher ?? "") ||
      !values.jobTitle?.trim() || !values.industry?.trim() ||
      !values.employmentType?.trim() || !values.locationScope?.trim() ||
      (values.industry === "Other" && !values.industryOther?.trim())) return false;
  const education = values.educationRecords;
  if (!Array.isArray(education) || !education.length || education.length > 30 ||
      education.some(row => !row.qualification?.trim())) return false;
  const fresher = values.isFresher === "Yes" ||
    (!values.isFresher && values.employmentStatus === "Fresher");
  if (!fresher) {
    if (values.isFresher !== "No" || !Array.isArray(values.employmentRecords) ||
        !values.employmentRecords.length || values.employmentRecords.length > 20 ||
        workExperienceMonths(values.employmentRecords, now) === null) return false;
  }
  return true;
}

function validateSaveRequest(payload, profile, now = new Date()) {
  if (!isObject(payload) || Object.keys(payload).some(k => !["main","revision","specialized","bilingualFields"].includes(k)) ||
      !Object.hasOwn(payload,"main") || !Object.hasOwn(payload,"revision") || !Object.hasOwn(payload,"specialized")) return null;
  if (payload.revision !== null && (!Number.isSafeInteger(payload.revision) || payload.revision < 0)) return null;
  const main = validateMainChanges(payload.main, profile, now);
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
```

---

## `functions/profile_save_policy.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  EDITABLE, SPECIAL_FIELDS, validateMainChanges, validateDependents,
  validateSpecialized, validateSaveRequest, workExperienceMonths, stagingProfileSaveAllowed,
  careerPublicationEligible
} = require("./profile_save_policy");

const MEMBER = Object.freeze({
  memberId:"12345678", name:"A", surname:"B", mobile:"9876543210",
  dob:"01/01/1992", gender:"Male", bloodGroup:"A+", maritalStatus:"Single",
  lookingForJob:"No", interestedInMarriage:"No", contactForBloodDonation:"No",
  dependentDetails:[], dependentsVerifiedMemberIds:[]
});
const payload = (main={}, specialized=[],revision=null)=>({main,specialized,revision});
const career = [{type:"career",revision:null,values:{jobTitle:"Engineer",industry:"IT",educationRecords:[{qualification:"BSc"}]}}];

const env = {GOOGLE_CLOUD_PROJECT:"kmc-step13-staging",KMC_ENABLE_PROFILE_SAVE_V2:"true",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kmc-step13-staging"};
test("profile saving stays disabled on live Firebase even with matching flag",()=>{
  assert.equal(stagingProfileSaveAllowed({...env,GOOGLE_CLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
});
test("explicit same-project staging flag is required",()=>{
  assert.equal(stagingProfileSaveAllowed(env),true);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_ENABLE_PROFILE_SAVE_V2:"false"}),false);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"somewhere-else"}),false);
});
test("simple personal bio is validated and trimmed",()=>{
  assert.deepEqual(validateMainChanges({bio:" Hi! "}, MEMBER),{bio:"Hi!"});
});
test("unverified phone and DOB changes rejected",()=>{
  for(const field of ["mobile","dob","memberId","accountActivated","phoneOwnershipVerified","isAdmin","role","verified","dependentsVerifiedMemberIds","updatedAt"]){
    assert.equal(validateMainChanges({[field]:"hacked"}, MEMBER),null,field);
  }
});
test("all unsupported keys rejected",()=>{
  assert.equal(validateMainChanges({password:"123456"},MEMBER),null);
  assert.ok(!EDITABLE.has("mobile"));
});
test("identity names cannot be blank or unbounded",()=>{
  assert.equal(validateMainChanges({name:" "},MEMBER),null);
  assert.equal(validateMainChanges({name:"N".repeat(310)},MEMBER),null);
});
test("date and family Member ID validation",()=>{
  assert.equal(validateMainChanges({fatherAadhaar:"12345678"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"123"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321",motherAadhaar:"87654321"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321"},MEMBER).fatherAadhaar,"87654321");
});
test("cannot enable marriage/job when age ineligible",()=>{
  const minor = {...MEMBER, dob:"01/01/2014"};
  assert.equal(validateMainChanges({lookingForJob:"Yes"},minor),null);
  assert.equal(validateMainChanges({interestedInMarriage:"Yes"},minor),null);
});
test("job opt in allowed for adult and donor eligibility enforced",()=>{
  assert.equal(validateMainChanges({lookingForJob:"Yes"},MEMBER).lookingForJob,"Yes");
  assert.equal(validateMainChanges({contactForBloodDonation:"Yes"},{...MEMBER,bloodGroup:"Unknown"}),null);
});
test("dependent lookup result is always unverified, regardless of malicious input",()=>{
  const data=validateDependents([{memberId:"87654321",name:" X ",relation:"Child",registered:true,linkStatus:"verified"}],MEMBER);
  assert.deepEqual(data,[{memberId:"87654321",name:"X",relation:"Child",registered:false,linkStatus:"pendingVerification"}]);
});
test("duplicated, self and malformed dependent IDs blocked",()=>{
  const one={memberId:"87654321",name:"X",relation:"Child"};
  assert.equal(validateDependents([one,one],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:MEMBER.memberId}],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:"ABC"}],MEMBER),null);
});
test("dependent verified IDs cannot be chosen from client",()=>{
  const before={...MEMBER,dependentsVerifiedMemberIds:["87654321","11111111"]};
  const after=validateMainChanges({dependentDetails:[{memberId:"87654321",name:"X",relation:"Child"}]},before);
  assert.deepEqual(after.dependentsPendingMemberIds,["87654321"]);
  assert.deepEqual(after.dependentsVerifiedMemberIds,["87654321"]);
});
test("specialized arbitrary fields and verified status are rejected",()=>{
  assert.equal(validateSpecialized([{type:"doctor",revision:null,values:{verified:true}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"samajik",revision:null,values:{adminRole:"Master"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{ownerUid:"someone"}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("specialized roles are self-reported editable fields only",()=>{
  assert.ok(SPECIAL_FIELDS.samajik.includes("designation"));
  assert.ok(!SPECIAL_FIELDS.samajik.includes("verified"));
  assert.ok(SPECIAL_FIELDS.political.includes("designation"));
});
test("career save requires adult opt-in",()=>{
  assert.equal(validateSpecialized(career,MEMBER,{}),null);
  assert.equal(validateSpecialized(career,MEMBER,{lookingForJob:"Yes"}).length,1);
});
test("career education and employment record fields must be bounded",()=>{
  const tooMany=[{type:"career",revision:null,values:{educationRecords:Array.from({length:31},()=>({qualification:"BSc"}))}}];
  assert.equal(validateSpecialized(tooMany,MEMBER,{lookingForJob:"Yes"}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[{a:{nested:true}}]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("matrimonial private draft requires explicit interest",()=>{
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{interestedInMarriage:"Yes"}).length,1);
});
test("payload rejects injected keys and empty submission",()=>{
  assert.equal(validateSaveRequest(payload(),MEMBER),null);
  assert.equal(validateSaveRequest({...payload({bio:"A"}),uid:"someone"},MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Good"}),MEMBER).main.bio,"Good");
});
test("malformed revision is rejected",()=>{
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],"yesterday"),MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],123),MEMBER).revision,123);
});

test("overlapping career employment months count once", () => {
  const jobs=[
    {employer:"A",role:"Analyst",startDate:"01/01/2020",endDate:"01/12/2020",currentlyWorkingHere:"No"},
    {employer:"B",role:"Manager",startDate:"01/07/2020",endDate:"01/06/2021",currentlyWorkingHere:"No"}
  ];
  assert.equal(workExperienceMonths(jobs,new Date("2026-11-12T12:00:00Z")),18);
});
test("malformed employment intervals and duplicate current employment are rejected", () => {
  const invalid={employer:"A",role:"Analyst",startDate:"31/02/2020",endDate:"01/10/2020",currentlyWorkingHere:"No"};
  assert.equal(workExperienceMonths([invalid]),null);
  const current={employer:"A",role:"Analyst",startDate:"01/01/2020",currentlyWorkingHere:"Yes"};
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[current,current]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("future or fabricated donor dates do not enter the profile", () => {
  assert.equal(validateMainChanges({lastBloodDonationDate:"31/02/2024"},MEMBER),null);
  assert.equal(validateMainChanges({lastBloodDonationDate:"01/02/2024"},MEMBER).lastBloodDonationDate,"01/02/2024");
});
test("specialized draft carries a non-forgeable revision expectation", () => {
  assert.equal(validateSpecialized([{type:"samajik",revision:123,values:{organization:"Test"}}],MEMBER,{}).length,1);
  assert.equal(validateSpecialized([{type:"samajik",revision:"x",values:{organization:"Test"}}],MEMBER,{}),null);
});

test("backend specialized key contract includes every Kotlin profile form field", () => {
  const fs = require("node:fs");
  const path = require("node:path");
  const source = fs.readFileSync(path.join(__dirname,
    "../app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchema.kt"),"utf8");
  const segment = source.split("internal fun specializedSpecs(type: String)")[1].split("internal fun validateSpecialized")[0];
  for (const type of Object.keys(SPECIAL_FIELDS)) {
    const begin = segment.indexOf(`    "${type}" -> listOf(`);
    assert.ok(begin > -1,type);
    const remainder = segment.slice(begin+`    "${type}" -> listOf(`.length);
    const end = remainder.search(/\n    "(?:career|matrimonial|samajik|political|other|doctor|lawyer)" -> listOf\(|\n    else ->/);
    const group = end >= 0 ? remainder.slice(0,end) : remainder;
    const expected = [...group.matchAll(/SpecialSpec\("([^"]+)"/g)].map(x=>x[1]);
    for(const field of expected)assert.ok(SPECIAL_FIELDS[type].includes(field),`${type}.${field}`);
  }
});


test("invalid fresher input cannot bypass the Career profile form", () => {
  const send = values => validateSpecialized([{
    type: "career", revision: null, values
  }], MEMBER, { lookingForJob: "Yes" });
  assert.equal(send({ isFresher: "Sometimes", jobTitle: "Engineer" }), null);
  assert.equal(send({ isFresher: "Yes", jobTitle: "Engineer" }).length, 1);
});

test("Matrimonial age and height must be bounded and ordered", () => {
  const send = values => validateSpecialized([{
    type: "matrimonial", revision: null, values
  }], MEMBER, { interestedInMarriage: "Yes" });
  for (const values of [
    {partnerAgeMin: "x"}, {partnerAgeMax:"17"},
    {partnerAgeMin:"41",partnerAgeMax:"31"},
    {heightUnit:"cm",heightCm:"281"},
    {heightUnit:"ft",heightFeet:"7",heightInches:"12"},
    {heightUnit:"ft",heightInches:"4"},
    {hasChildren:"Maybe"}, {currentlyEarning:"Maybe"}
  ]) assert.equal(send(values), null, JSON.stringify(values));
  assert.equal(send({ partnerAgeMin:"23",partnerAgeMax:"32",heightUnit:"ft",
    heightFeet:"5",heightInches:"8",photoConsent:"Yes" }).length, 1);
});


test("Career auto-publication requires complete records, keeps partial owner drafts hidden", () => {
  const member = {...MEMBER, lookingForJob:"Yes"};
  const complete = { isFresher:"Yes", jobTitle:"Analyst", industry:"IT",
    employmentType:"Full-time", locationScope:"Anywhere in Kutch",
    educationRecords:[{qualification:"BCom"}] };
  assert.equal(careerPublicationEligible(member,complete),true);
  assert.equal(careerPublicationEligible(member,{...complete,jobTitle:""}),false);
  assert.equal(careerPublicationEligible(member,{...complete,educationRecords:[]}),false);
  assert.equal(careerPublicationEligible({...member,lookingForJob:"No"},complete),false);
  assert.equal(careerPublicationEligible(member,{...complete,isFresher:"No"}),false);
  const employed = {...complete,isFresher:"No",employmentRecords:[
    {employer:"Company",role:"Executive",startDate:"01/01/2024",
      currentlyWorkingHere:"Yes"}]};
  assert.equal(careerPublicationEligible(member, employed), true);
  assert.equal(careerPublicationEligible(member,{...employed,employmentRecords:[]}),false);
});

test("Pass 11: incomplete Career employment rows stay private drafts, not auto-published", () => {
  const owner = { ...MEMBER, lookingForJob: "Yes" };
  const incomplete = { employer: "Example Ltd", role: "", startDate: "01/06/2024", currentlyWorkingHere: "No" };
  const base = { isFresher: "No", jobTitle: "Analyst", industry: "Finance", employmentType: "Full-time",
    locationScope: "Anywhere in Kutch", educationRecords: [{ qualification: "Graduate" }] };
  const parsed = validateSpecialized([{ type: "career", revision: null,
    values: { ...base, employmentRecords: [incomplete] } }], owner, {});
  assert.ok(parsed, "incomplete history should be allowed as a private draft");
  assert.equal(parsed[0].values.totalWorkExperienceMonths, 0);
  assert.equal(careerPublicationEligible(owner, { ...base, employmentRecords: [incomplete] }), false);
  const ready = { ...incomplete, role: "Executive", endDate: "01/09/2025" };
  assert.equal(careerPublicationEligible(owner, { ...base, employmentRecords: [ready] }), true);
});

test("Pass 11: malformed, future, reversed and duplicate-current employment cannot save", () => {
  const member = { ...MEMBER, lookingForJob: "Yes" };
  const send = row => validateSpecialized([{ type: "career", revision: null,
    values: { employmentRecords: [row] } }], member, {});
  const base = { employer: "Company", role: "Analyst", currentlyWorkingHere: "No" };
  for (const row of [
    { ...base, startDate: "31/02/2023" },
    { ...base, startDate: "01/01/2099" },
    { ...base, endDate: "01/01/2099" },
    { ...base, startDate: "01/06/2025", endDate: "01/01/2024" },
    { ...base, currentlyWorkingHere: "Sometimes" }
  ]) assert.equal(send(row), null, JSON.stringify(row));
  assert.equal(validateSpecialized([{ type: "career", revision: null, values: {
    employmentRecords: [{ ...base, currentlyWorkingHere: "Yes" },
      { ...base, currentlyWorkingHere: "Yes" }]
  } }], member, {}), null);
});
```

---

## `functions/specialized_write_policy.js`

```javascript
"use strict";

const { ageFromDob } = require("./specialized_projection");

const MEDIA_TYPES = new Set(["career", "matrimonial"]);
const SAFE_UID = /^[A-Za-z0-9_-]{8,128}$/;
const SAFE_FILE = /^[A-Za-z0-9_-]{1,80}$/;
const MAX_PHOTOS = 3;

function isPlain(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value) &&
    Object.getPrototypeOf(value) === Object.prototype;
}
function sameKeys(value, keys) {
  return isPlain(value) && Object.keys(value).length === keys.length &&
    Object.keys(value).every(key => keys.includes(key));
}
function revisionValid(value) {
  return value === null || (Number.isSafeInteger(value) && value >= 0);
}
function uidValid(uid) { return typeof uid === "string" && SAFE_UID.test(uid); }

function validPath(type, uid, path) {
  if (!uidValid(uid) || typeof path !== "string") return false;
  const prefix = type === "career"
    ? `specialized_profiles/${uid}/career/resume_`
    : type === "matrimonial" ? `specialized_photos/${uid}/photo_` : null;
  const suffix = type === "career" ? ".pdf" : ".jpg";
  if (!prefix || !path.startsWith(prefix) || !path.endsWith(suffix)) return false;
  const name = path.slice(prefix.length, -suffix.length);
  return SAFE_FILE.test(name);
}

function validateMediaRequest(raw, uid) {
  if (!uidValid(uid) || !isPlain(raw) || !MEDIA_TYPES.has(raw.type) ||
      !revisionValid(raw.expectedRevision)) return null;
  if (raw.type === "career") {
    if (!sameKeys(raw, ["type", "expectedRevision", "cvUrl"]) ||
        (raw.cvUrl !== "" && !validPath("career", uid, raw.cvUrl))) return null;
    return { type: "career", expectedRevision: raw.expectedRevision,
      cvUrl: raw.cvUrl, verifyPaths: raw.cvUrl ? [raw.cvUrl] : [] };
  }
  if (!sameKeys(raw, ["type", "expectedRevision", "photoUrls"]) ||
      !Array.isArray(raw.photoUrls) || raw.photoUrls.length > MAX_PHOTOS ||
      new Set(raw.photoUrls).size !== raw.photoUrls.length ||
      !raw.photoUrls.every(path => validPath("matrimonial", uid, path))) return null;
  return { type: "matrimonial", expectedRevision: raw.expectedRevision,
    photoUrls: raw.photoUrls, verifyPaths: raw.photoUrls };
}

function validateVisibilityRequest(raw) {
  if (!sameKeys(raw, ["publish", "expectedRevision"]) ||
      typeof raw.publish !== "boolean" || !revisionValid(raw.expectedRevision)) return null;
  return { publish: raw.publish, expectedRevision: raw.expectedRevision };
}

function ownedSpecializedDocument(special, uid, memberId, type) {
  return !!special && uidValid(uid) && /^[0-9]{8}$/.test(memberId || "") &&
    special.ownerUid === uid && special.memberId === memberId && special.type === type;
}

/** Server-authoritative final publication check. Owner drafts may be incomplete,
 * but a public listing cannot contain contradictory children or height data. */
function validMatrimonialPublicationDetails(profile, special) {
  if (![undefined, "", "Private", "After Approval"].includes(special.contactVisibility)) return false;
  const status = String(profile.maritalStatus || "");
  const relevant = profile.gender === "Male"
    ? ["Married", "Divorced", "Widower", "Widowed"].includes(status)
    : ["Divorced", "Widowed", "Widow"].includes(status);
  const has = special.hasChildren ?? "";
  if (!["", "Yes", "No"].includes(has)) return false;
  const children = special.childrenDetails ?? [];
  if (!Array.isArray(children) || children.length > 20) return false;
  if (has === "Yes") {
    if (!relevant || children.length === 0 || !children.every(row =>
      row && typeof row === "object" && !Array.isArray(row) &&
      ["Male", "Female", "Other"].includes(row.gender) &&
      /^\d{1,2}$/.test(String(row.age ?? "")) && Number(row.age) <= 60)) return false;
  } else if (children.length !== 0) return false;
  if (special.childrenCount !== undefined && special.childrenCount !== "" &&
      String(special.childrenCount) !== String(children.length)) return false;
  const whole = (value, lo, hi) => value === undefined || value === "" ||
    (typeof value === "string" && /^\d+$/.test(value) && Number(value) >= lo && Number(value) <= hi);
  if (!whole(special.heightCm, 90, 250) || !whole(special.heightFeet, 3, 8) ||
      !whole(special.heightInches, 0, 11)) return false;
  if (special.heightUnit && !["cm", "ft"].includes(special.heightUnit)) return false;
  if (special.heightUnit === "cm" && (special.heightFeet || special.heightInches)) return false;
  if (special.heightUnit === "ft" && (special.heightCm ||
      (special.heightInches && !special.heightFeet))) return false;
  return true;
}

function canPublishMatrimonial(profile, special, now = new Date()) {
  if (!profile || !special || !["Male", "Female"].includes(profile.gender) ||
      profile.isAlive === false || profile.suspended === true || profile.disabled === true ||
      profile.interestedInMarriage !== "Yes" ||
      (profile.gender === "Female" && profile.maritalStatus === "Married") ||
      !["Yes", "No"].includes(special.photoConsent) ||
      !validMatrimonialPublicationDetails(profile, special)) return false;
  const age = ageFromDob(profile.dob, now);
  if (age === null || age < 18) return false;
  const min = special.partnerAgeMin ? Number(special.partnerAgeMin) : null;
  const max = special.partnerAgeMax ? Number(special.partnerAgeMax) : null;
  if ((min !== null && (!Number.isInteger(min) || min < 18 || min > 85)) ||
      (max !== null && (!Number.isInteger(max) || max < 18 || max > 85)) ||
      (min !== null && max !== null && min > max)) return false;
  // A directory listing must contain something substantive beyond the shared
  // member identity. Never treat private photos/CV alone as a public profile.
  return ["about", "familyIntroduction", "expectations", "partnerEducation", "partnerLocation"]
    .some(key => typeof special[key] === "string" && special[key].trim().length >= 3);
}

function validStoredObject(metadata, type) {
  const contentType = type === "career" ? "application/pdf" : "image/jpeg";
  const maximum = type === "career" ? 5 * 1024 * 1024 : 6 * 1024 * 1024;
  const size = Number(metadata?.size);
  return metadata?.contentType === contentType && Number.isSafeInteger(size) &&
    size > 0 && size <= maximum;
}

function stagingSpecializedWritesAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_WRITES_V2 === "true" &&
    env.KMC_SPECIALIZED_STAGING_PROJECT_ID === project;
}

module.exports = { validateMediaRequest, validateVisibilityRequest, validPath,
  ownedSpecializedDocument, canPublishMatrimonial, validMatrimonialPublicationDetails,
  validStoredObject, stagingSpecializedWritesAllowed };
```

---

## `functions/specialized_write_policy.test.js`

```javascript
"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  validateMediaRequest, validateVisibilityRequest, validPath,
  ownedSpecializedDocument, canPublishMatrimonial, validStoredObject,
  stagingSpecializedWritesAllowed
} = require("./specialized_write_policy");

const uid = "firebase-user-123";
const cv = `specialized_profiles/${uid}/career/resume_95c44e90-7157-4629-b4b7-b482fdace893.pdf`;
const photo = `specialized_photos/${uid}/photo_95c44e90-7157-4629-b4b7-b482fdace893.jpg`;
const member = {
  gender:"Male",dob:"01/01/1990",memberId:"12345678",interestedInMarriage:"Yes",
  maritalStatus:"Single",accountStatus:"active"
};
const special = {ownerUid:uid,memberId:"12345678",type:"matrimonial",
  about:"Community introduction",photoConsent:"No",status:"draft"};
const env = {GCLOUD_PROJECT:"kmc-stage-only",KMC_ENABLE_SPECIALIZED_WRITES_V2:"true",
  KMC_SPECIALIZED_STAGING_PROJECT_ID:"kmc-stage-only"};

test("live project always blocked even with matching flags",()=>{
  assert.equal(stagingSpecializedWritesAllowed(env),true);
  assert.equal(stagingSpecializedWritesAllowed({...env,GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_SPECIALIZED_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(stagingSpecializedWritesAllowed({...env,KMC_ENABLE_SPECIALIZED_WRITES_V2:"false"}),false);
  assert.equal(stagingSpecializedWritesAllowed({...env,KMC_SPECIALIZED_STAGING_PROJECT_ID:"different"}),false);
});
test("canonical owner-only PDF and photo Storage paths",()=>{
  assert.equal(validPath("career",uid,cv),true);
  assert.equal(validPath("matrimonial",uid,photo),true);
  assert.equal(validPath("career","another-uid-123",cv),false);
  assert.equal(validPath("matrimonial",uid,`specialized_photos/other-member/photo_a.jpg`),false);
  assert.equal(validPath("matrimonial",uid,`specialized_photos/${uid}/../photo_a.jpg`),false);
  assert.equal(validPath("career",uid,`specialized_profiles/${uid}/career/resume_a.jpg`),false);
  assert.equal(validPath("career",uid,`https://server/files/test.pdf`),false);
});
test("CV set and removal are constrained to career field",()=>{
  assert.deepEqual(validateMediaRequest({type:"career",expectedRevision:null,cvUrl:cv},uid).verifyPaths,[cv]);
  assert.deepEqual(validateMediaRequest({type:"career",expectedRevision:1,cvUrl:""},uid).verifyPaths,[]);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:null,cvUrl:cv,status:"published"},uid),null);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:null,photoUrls:[photo]},uid),null);
});
test("photo list is owner-only, unique, bounded and cannot force publication",()=>{
  const valid = {type:"matrimonial",expectedRevision:25,photoUrls:[photo]};
  assert.deepEqual(validateMediaRequest(valid,uid).verifyPaths,[photo]);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,photo]},uid),null);
  assert.equal(validateMediaRequest({...valid,status:"published"},uid),null);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,`${photo}x`]},uid),null);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,photo,photo,photo]},uid),null);
});
test("bad revisions and extra request fields are rejected",()=>{
  assert.equal(validateMediaRequest({type:"career",expectedRevision:-1,cvUrl:cv},uid),null);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:"0",cvUrl:cv},uid),null);
  assert.equal(validateVisibilityRequest({publish:true,expectedRevision:null}).publish,true);
  assert.equal(validateVisibilityRequest({publish:"true",expectedRevision:null}),null);
  assert.equal(validateVisibilityRequest({publish:true,expectedRevision:7,admin:true}),null);
});
test("specialized record ownership is not inferred from client assertions",()=>{
  assert.equal(ownedSpecializedDocument(special,uid,"12345678","matrimonial"),true);
  assert.equal(ownedSpecializedDocument({...special,ownerUid:"another-member"},uid,"12345678","matrimonial"),false);
  assert.equal(ownedSpecializedDocument({...special,memberId:"99999999"},uid,"12345678","matrimonial"),false);
});
test("matrimonial publication requires adult opt-in and explicit photo consent",()=>{
  assert.equal(canPublishMatrimonial(member,special),true);
  assert.equal(canPublishMatrimonial({...member,interestedInMarriage:"No"},special),false);
  assert.equal(canPublishMatrimonial({...member,dob:"01/01/2014"},special),false);
  assert.equal(canPublishMatrimonial(member,{...special,photoConsent:""}),false);
  assert.equal(canPublishMatrimonial(member,{...special,about:"",familyIntroduction:""}),false);
});
test("restrict inappropriate matrimonial and inconsistent partner age",()=>{
  assert.equal(canPublishMatrimonial({...member,gender:"Female",maritalStatus:"Married"},special),false);
  assert.equal(canPublishMatrimonial(member,{...special,partnerAgeMin:"30",partnerAgeMax:"24"}),false);
  assert.equal(canPublishMatrimonial(member,{...special,partnerAgeMin:"17"}),false);
});
test("stored object metadata must have exact MIME type and size",()=>{
  assert.equal(validStoredObject({contentType:"application/pdf",size:"1024"},"career"),true);
  assert.equal(validStoredObject({contentType:"image/jpeg",size:1024},"matrimonial"),true);
  assert.equal(validStoredObject({contentType:"text/plain",size:1024},"career"),false);
  assert.equal(validStoredObject({contentType:"image/jpeg",size:7000000},"matrimonial"),false);
  assert.equal(validStoredObject({contentType:"application/pdf",size:0},"career"),false);
});

test("Pass 11: children disclosures are validated before Matrimonial publication", () => {
  const disclosed = { ...special, hasChildren: "Yes", childrenDetails: [
    { gender: "Female", age: "5" }, { gender: "Male", age: "8" } ], childrenCount: "2" };
  const divorced = { ...member, maritalStatus: "Divorced" };
  assert.equal(canPublishMatrimonial(divorced, disclosed), true);
  assert.equal(canPublishMatrimonial(member, disclosed), false, "Single not in configured children flow");
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenCount: "3" }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [{ gender: "X", age: "5" }] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [{ gender: "Male", age: "99" }] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, hasChildren: "No" }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [null] }), false);
});

test("Pass 11: Matrimonial height and privacy settings cannot be forged at publication", () => {
  assert.equal(canPublishMatrimonial(member, { ...special, heightUnit: "cm", heightCm: "172" }), true);
  assert.equal(canPublishMatrimonial(member, { ...special, heightUnit: "ft", heightFeet: "5", heightInches: "8" }), true);
  for (const values of [
    { heightUnit: "ft", heightFeet: "5", heightInches: "12" },
    { heightUnit: "cm", heightCm: "280" },
    { heightUnit: "cm", heightCm: "169", heightFeet: "5" },
    { heightUnit: "ft", heightInches: "7" },
    { contactVisibility: "Public" },
    { hasChildren: "unknown" }
  ]) assert.equal(canPublishMatrimonial(member, { ...special, ...values }), false, JSON.stringify(values));
  assert.equal(canPublishMatrimonial(member, special), true, "older valid profile without children flow remains eligible");
});
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRules.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

/** Structured records stay in the owner's specialized Firestore document. */
internal fun structuredRecords(source: Map<String, Any?>, key: String): List<Map<String, String>> =
    (source[key] as? List<*>)?.mapNotNull { item ->
        val raw = item as? Map<*, *> ?: return@mapNotNull null
        raw.entries.mapNotNull entry@{ (k, v) ->
            val name = k as? String ?: return@entry null
            name to (v?.toString().orEmpty())
        }.toMap()
    }.orEmpty().take(30)

internal fun recordsFor(
    type: String, key: String, saved: Map<String, Any?>,
    drafts: Map<String, List<Map<String, String>>>
): List<Map<String, String>> = drafts["$type.$key"] ?: structuredRecords(saved, key)

private fun monthIndex(c: Calendar): Int =
    c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)

/** Count calendar months once even if two employment records overlap. */
internal fun totalExperienceMonths(records: List<Map<String, String>>): Int {
    val today = Calendar.getInstance()
    val intervals = records.mapNotNull { record ->
        val start = parseDate(record["startDate"].orEmpty()) ?: return@mapNotNull null
        val current = record["currentlyWorkingHere"] == "Yes"
        val end = if (current) today else
            (parseDate(record["endDate"].orEmpty()) ?: return@mapNotNull null)
        if (start.after(end)) return@mapNotNull null
        monthIndex(start) to monthIndex(end) + 1
    }.sortedBy { it.first }
    if (intervals.isEmpty()) return 0
    var first = intervals.first().first
    var last = intervals.first().second
    var total = 0
    for (i in 1 until intervals.size) {
        val (from, until) = intervals[i]
        if (from > last) {
            total += last - first
            first = from
            last = until
        } else {
            last = maxOf(last, until)
        }
    }
    return total + last - first
}

internal fun durationLabel(months: Int, gu: Boolean): String {
    val years = months / 12
    val remainder = months % 12
    return if (gu) "$years વર્ષ $remainder મહિના"
        else "$years ${if (years == 1) "year" else "years"} " +
            "$remainder ${if (remainder == 1) "month" else "months"}"
}

/** Used on Save; does not confuse private stored employment with public fresher status. */
internal fun validateStructuredSpecial(
    type: String, member: Map<String, Any?>, values: Map<String, String>,
    saved: Map<String, Any?>,
    drafts: Map<String, List<Map<String, String>>>
): String? {
    if (type == "career") {
        if ((currentAge(member.str("dob")) ?: -1) < 18) return "Career requires age 18 or above"
        if (member.str("lookingForJob") != "Yes") return "Enable Looking for Job in Personal first"
        val education = recordsFor(type, "educationRecords", saved, drafts)
        // Missing records are allowed in an owner-only draft. The server
        // publishes Career automatically only after eligibility is complete.
        if (education.size > 30) return "Maximum 30 education records"
        val year = Calendar.getInstance().get(Calendar.YEAR)
        for ((index, item) in education.withIndex()) {
            val name = item["qualification"].orEmpty()
            val passingYear = item["passingYear"].orEmpty()
            // A partially completed education row remains private until ready.
            if (name.length > 140) return "Education ${index + 1}: qualification too long"
            if (passingYear.isNotBlank() &&
                (passingYear.length != 4 || (passingYear.toIntOrNull() ?: -1) !in 1900..(year + 1))) {
                return "Education ${index + 1}: invalid passing year"
            }
        }
        val fresher = values["isFresher"] == "Yes" ||
            (values["isFresher"].isNullOrBlank() && values["employmentStatus"] == "Fresher")
        if (!values["isFresher"].isNullOrBlank() && values["isFresher"] !in listOf("Yes", "No")) {
            return "Choose Fresher: Yes or No"
        }
        if (!fresher) {
            val jobs = recordsFor(type, "employmentRecords", saved, drafts)
            if (jobs.size > 20) return "Maximum 20 employment records"
            if (jobs.count { it["currentlyWorkingHere"] == "Yes" } > 1) {
                return "Only one job can be marked current"
            }
            for ((index, job) in jobs.withIndex()) {
                // Incomplete rows are valid private drafts; malformed dates are not.
                if (job["employer"].orEmpty().length > 500 ||
                    job["role"].orEmpty().length > 500 ||
                    job["responsibilities"].orEmpty().length > 500) {
                    return "Employment ${index + 1}: too many characters"
                }
                if (!job["currentlyWorkingHere"].isNullOrBlank() &&
                    job["currentlyWorkingHere"] !in listOf("Yes", "No")) {
                    return "Employment ${index + 1}: select if currently working here"
                }
                val startRaw = job["startDate"].orEmpty()
                val endRaw = job["endDate"].orEmpty()
                val start = if (startRaw.isBlank()) null else (parseDate(startRaw)
                    ?: return "Employment ${index + 1}: enter valid start date")
                val end = if (endRaw.isBlank()) null else (parseDate(endRaw)
                    ?: return "Employment ${index + 1}: enter valid end date")
                if (start != null && end != null && start.after(end) &&
                    job["currentlyWorkingHere"] != "Yes") {
                    return "Employment ${index + 1}: end must follow start"
                }
            }
        }
    }
    if (type == "matrimonial") {
        val children = recordsFor(type, "childrenDetails", saved, drafts)
        if (children.size > 20) return "Maximum 20 children"
        if (matrimonialChildrenRelevant(member) && values["hasChildren"] == "Yes") {
            if (children.isEmpty()) return "Add children's age and gender"
            for ((index, child) in children.withIndex()) {
                val age = child["age"].orEmpty().toIntOrNull()
                if (age == null || age !in 0..60 || child["gender"] !in listOf("Male", "Female", "Other")) {
                    return "Child ${index + 1}: select gender and valid age"
                }
            }
        }
    }
    return null
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredContent.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.registration.RegOption

@Composable
private fun CompactSelect(
    label: String, value: String, gu: Boolean, choices: List<Triple<String, String, String>>,
    change: (String) -> Unit
) {
    SelectField(label, value, choices.map { RegOption(it.first, it.second, it.third) },
        if (gu) "gu" else "en", change)
}

@Composable
private fun RecordDate(
    title: String, value: String, gu: Boolean, editing: Boolean,
    change: (String) -> Unit
) {
    var wheel by remember { mutableStateOf(false) }
    if (editing) {
        DateEntry(title, value, change) { wheel = true }
    } else {
        ReadLine(title, value)
    }
    if (wheel) {
        DateWheel(value, gu, onCancel = { wheel = false }, onConfirm = {
            change(it)
            wheel = false
        })
    }
}

@Composable
internal fun CareerRecordContent(
    gu: Boolean, editing: Boolean, isFresher: Boolean,
    saved: Map<String, Any?>,
    recordDraft: Map<String, List<Map<String, String>>>,
    onRecordsChange: (String, List<Map<String, String>>) -> Unit
) {
    val education = recordsFor("career", "educationRecords", saved, recordDraft)
    val jobs = recordsFor("career", "employmentRecords", saved, recordDraft)

    Text(if (gu) "શિક્ષણ" else "Education history", color = Blue, fontWeight = FontWeight.Bold)
    education.forEachIndexed { index, rec ->
        HorizontalDivider(color = Border)
        if (editing) {
            CompactSelect(if (gu) "લાયકાત" else "Qualification", rec["qualification"].orEmpty(), gu,
                listOf(Triple("10th", "10th", "ધોરણ ૧૦"), Triple("12th", "12th", "ધોરણ ૧૨"),
                    Triple("Diploma", "Diploma", "ડિપ્લોમા"), Triple("ITI", "ITI", "આઈટીઆઈ"),
                    Triple("Graduate", "Graduate", "સ્નાતક"), Triple("Postgraduate", "Postgraduate", "અનુસ્નાતક"),
                    Triple("PhD", "PhD", "પીએચડી"), Triple("Islamic Education", "Islamic education", "દીની શિક્ષણ"),
                    Triple("Other", "Other", "અન્ય"))
            ) { next -> onRecordsChange("educationRecords", education.toMutableList().apply { set(index, rec + ("qualification" to next)) }) }
            listOf(Triple("course", "Degree / course", "ડિગ્રી / અભ્યાસક્રમ"),
                Triple("institution", "Institute / school", "શાળા / સંસ્થા"),
                Triple("passingYear", "Passing year", "પાસ થવાનું વર્ષ")
            ).forEach { (key, en, guLabel) ->
                EditField(if (gu) guLabel else en, rec[key].orEmpty(), { next ->
                    onRecordsChange("educationRecords", education.toMutableList().apply { set(index, rec + (key to next)) })
                }, numeric = key == "passingYear", limit = if (key == "passingYear") 4 else 140)
            }
            TextButton(onClick = { onRecordsChange("educationRecords", education.filterIndexed { i, _ -> i != index }) }) {
                Text(if (gu) "દૂર કરો" else "Remove education", color = ErrorRed)
            }
        } else {
            Text(listOf(rec["qualification"], rec["course"]).filterNot { it.isNullOrBlank() }
                .joinToString(" · ").ifBlank { "—" }, color = Ink)
            Text(listOf(rec["institution"], rec["passingYear"]).filterNot { it.isNullOrBlank() }
                .joinToString(" · "), fontSize = 12.sp, color = Muted)
        }
    }
    if (editing && education.size < 12) {
        OutlinedButton(onClick = { onRecordsChange("educationRecords", education + mapOf("qualification" to "")) }) {
            Text(if (gu) "+ શિક્ષણ ઉમેરો" else "+ Add education", color = Blue)
        }
    }

    if (!isFresher) {
        Spacer(Modifier.height(5.dp))
        Text(if (gu) "નોકરીનો અનુભવ" else "Employment history", color = Blue, fontWeight = FontWeight.Bold)
        jobs.forEachIndexed { index, job ->
            HorizontalDivider(color = Border)
            if (editing) {
                listOf(Triple("employer", "Company / employer", "કંપની / એમ્પ્લોયર"),
                    Triple("role", "Designation / role", "હોદ્દો / કામગીરી")
                ).forEach { (key, en, guLabel) ->
                    EditField(if (gu) guLabel else en, job[key].orEmpty(), { next ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + (key to next)) })
                    }, limit = 160)
                }
                RecordDate(if (gu) "શરૂઆતની તારીખ" else "Joining date", job["startDate"].orEmpty(), gu, true) { date ->
                    onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("startDate" to date)) })
                }
                CompactSelect(if (gu) "હાલ અહીં કામ કરો છો?" else "Currently working here?",
                    job["currentlyWorkingHere"].orEmpty(), gu,
                    listOf(Triple("Yes", "Yes", "હા"), Triple("No", "No", "ના"))
                ) { next ->
                    onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("currentlyWorkingHere" to next)) })
                }
                if (job["currentlyWorkingHere"] != "Yes") {
                    RecordDate(if (gu) "છેલ્લી તારીખ" else "Leaving date", job["endDate"].orEmpty(), gu, true) { date ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("endDate" to date)) })
                    }
                }
                EditField(if (gu) "જવાબદારીઓ" else "Responsibilities (optional)",
                    job["responsibilities"].orEmpty(), { next ->
                        onRecordsChange("employmentRecords", jobs.toMutableList().apply { set(index, job + ("responsibilities" to next)) })
                    }, multiline = true, limit = 500)
                TextButton(onClick = { onRecordsChange("employmentRecords", jobs.filterIndexed { i, _ -> i != index }) }) {
                    Text(if (gu) "નોકરી દૂર કરો" else "Remove employment", color = ErrorRed)
                }
            } else {
                Text(listOf(job["role"], job["employer"]).filterNot { it.isNullOrBlank() }.joinToString(" · "), color = Ink)
                val endLabel = if (job["currentlyWorkingHere"] == "Yes") {
                    if (gu) "હાલ કાર્યરત" else "Present"
                } else job["endDate"].orEmpty()
                Text("${job["startDate"].orEmpty()} – $endLabel", color = Muted, fontSize = 12.sp)
            }
        }
        if (editing && jobs.size < 20) {
            OutlinedButton(onClick = { onRecordsChange("employmentRecords", jobs + mapOf("currentlyWorkingHere" to "No")) }) {
                Text(if (gu) "+ નોકરીનો અનુભવ ઉમેરો" else "+ Add employment", color = Blue)
            }
        }
        if (jobs.isNotEmpty()) ReadLine(if (gu) "કુલ અનુભવ" else "Total experience",
            durationLabel(totalExperienceMonths(jobs), gu))
    }
}

@Composable
internal fun MatrimonialChildrenContent(
    gu: Boolean, editing: Boolean, saved: Map<String, Any?>,
    recordDraft: Map<String, List<Map<String, String>>>,
    onRecordsChange: (String, List<Map<String, String>>) -> Unit
) {
    val children = recordsFor("matrimonial", "childrenDetails", saved, recordDraft)
    Text(if (gu) "સંતાનની ઉંમર અને લિંગ" else "Children's age and gender",
        color = Blue, fontWeight = FontWeight.Bold)
    children.forEachIndexed { index, child ->
        HorizontalDivider(color = Border)
        Text(if (gu) "સંતાન ${index + 1}" else "Child ${index + 1}", color = Muted, fontSize = 12.sp)
        if (editing) {
            CompactSelect(if (gu) "લિંગ" else "Gender", child["gender"].orEmpty(), gu,
                listOf(Triple("Male", "Male", "પુરુષ"), Triple("Female", "Female", "સ્ત્રી"),
                    Triple("Other", "Other", "અન્ય"))) { next ->
                onRecordsChange("childrenDetails", children.toMutableList().apply { set(index, child + ("gender" to next)) })
            }
            EditField(if (gu) "ઉંમર (વર્ષ)" else "Age (years)", child["age"].orEmpty(), { next ->
                onRecordsChange("childrenDetails", children.toMutableList().apply { set(index, child + ("age" to next)) })
            }, numeric = true, limit = 2)
            TextButton(onClick = { onRecordsChange("childrenDetails", children.filterIndexed { i, _ -> i != index }) }) {
                Text(if (gu) "દૂર કરો" else "Remove child", color = ErrorRed)
            }
        } else {
            val gender = when (child["gender"].orEmpty()) {
                "Male" -> if (gu) "પુરુષ" else "Male"
                "Female" -> if (gu) "સ્ત્રી" else "Female"
                "Other" -> if (gu) "અન્ય" else "Other"
                else -> child["gender"].orEmpty()
            }
            Text("$gender · ${child["age"].orEmpty()} ${if (gu) "વર્ષ" else "years"}", color = Ink)
        }
    }
    if (editing && children.size < 20) {
        OutlinedButton(onClick = { onRecordsChange("childrenDetails", children + mapOf("gender" to "", "age" to "")) }) {
            Text(if (gu) "+ સંતાન ઉમેરો" else "+ Add child", color = Blue)
        }
    }
}
```

---

## `tools/pass11_specialized_contract.test.cjs`

```javascript
"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = name => fs.readFileSync(path.resolve(__dirname, "..", name), "utf8");

test("Career owner drafts are accepted locally without bypassing server publication eligibility", () => {
  const form = read("app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRules.kt");
  const policy = read("functions/profile_save_policy.js");
  const endpoint = read("functions/profile_save.js");
  assert.match(form, /Missing records are allowed in an owner-only draft/);
  assert.match(policy, /employmentDraftValid\(out\)/);
  assert.match(policy, /workExperienceMonths\(values\.employmentRecords, now\) === null/);
  assert.match(endpoint, /careerPublicationEligible\(/);
  assert.match(endpoint, /value\.status = careerPublicationEligible[\s\S]*?"published" : "hidden"/);
});

test("Matrimonial publication remains a separate authorized operation", () => {
  const endpoint = read("functions/specialized_writes.js");
  const policy = read("functions/specialized_write_policy.js");
  assert.match(endpoint, /enforceAppCheck:\s*true/);
  assert.match(endpoint, /if \(parsed\.publish && !canPublishMatrimonial\(member, previous\)\)/);
  assert.match(policy, /validMatrimonialPublicationDetails\(profile, special\)/);
  assert.match(policy, /children\.length > 20/);
  assert.match(policy, /contactVisibility/);
});

test("Private specialized edits cannot be enabled in live Firebase", () => {
  const save = read("functions/profile_save_policy.js");
  const writes = read("functions/specialized_write_policy.js");
  const endpoint = read("functions/profile_save.js");
  assert.match(save, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(writes, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(endpoint, /enforceAppCheck:\s*true/);
});
```

---

## `tools/pass11_structured_smoke.kt`

```kotlin
package com.kutchmuslim.enterprise.features.profile

/** Standalone fakes for the Android-only member/date functions. NOT app source. */
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
internal fun Map<String,Any?>.str(key:String):String = this[key]?.toString().orEmpty()
internal fun parseDate(s:String):Calendar? { return try {
    val p=SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).apply { isLenient=false }
    val date = p.parse(s) ?: return null
    Calendar.getInstance().apply { time=date; if(get(Calendar.YEAR)<1900 || after(Calendar.getInstance())) return null }
} catch(e:Exception){null}
}
internal fun currentAge(s:String):Int?=parseDate(s)?.let { Calendar.getInstance().get(Calendar.YEAR)-it.get(Calendar.YEAR) }
internal fun matrimonialChildrenRelevant(member: Map<String,Any?>): Boolean =
    member.str("maritalStatus") in setOf("Divorced","Widowed")

fun main() {
    val member=mapOf<String,Any?>("dob" to "01/01/1990","lookingForJob" to "Yes","maritalStatus" to "Single")
    val blank = validateStructuredSpecial("career",member, emptyMap(),emptyMap(), emptyMap())
    check(blank==null) { "incomplete Career private draft rejected: $blank" }
    val partial=mapOf("career.employmentRecords" to listOf(mapOf("employer" to "A","role" to "", "startDate" to "01/05/2024","currentlyWorkingHere" to "No")))
    check(validateStructuredSpecial("career",member,mapOf("isFresher" to "No"),emptyMap(),partial)==null)
    val bad=mapOf("career.employmentRecords" to listOf(mapOf("startDate" to "01/12/2099")))
    check(validateStructuredSpecial("career",member,mapOf("isFresher" to "No"),emptyMap(),bad)!=null)
    val kids=mapOf("matrimonial.childrenDetails" to listOf(mapOf("gender" to "Female","age" to "5")))
    val adult=member+mapOf("maritalStatus" to "Divorced")
    check(validateStructuredSpecial("matrimonial",adult,mapOf("hasChildren" to "Yes"), emptyMap(),kids)==null)
    check(durationLabel(18,false)=="1 year 6 months")
    check(durationLabel(1,false)=="0 years 1 month")
    println("6 Kotlin specialized structured smoke assertions passed")
}
```

