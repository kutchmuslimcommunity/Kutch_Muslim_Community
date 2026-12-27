"use strict";

/**
 * Pure, tested definitions for the Community Statistics V2 counters.
 * These are members (not households), not official census / poverty figures.
 * Never infer poverty from zero personal income or unknown education from missing data.
 */
const crypto = require("node:crypto");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const DIMENSIONS = ["taluka", "city", "samaj", "gender"];
const SHARDS = 32;
const SCHEMA_VERSION = 2;
const LOW_INCOME = new Set(["₹2,000 - ₹5,000", "₹6,000 - ₹10,000"]);
const NO_EDUCATION = new Set(["uneducated", "no education", "illiterate", "અભણ"]);
const NOT_APPLICABLE = new Set(["", "no", "none", "not applicable", "not applicable (under 3)", "unknown", "don't know"]);
const METRIC_KEYS = Object.freeze([
  "total", "male", "female", "otherGender", "genderUnknown",
  "under18", "adult", "age18to25", "age26to35", "age36to50", "age51to65", "over65", "ageUnknown",
  "unemployed", "jobSeeking", "uneducated", "educationKnown", "educationUnknown", "islamicEducation",
  "married", "singleAdult", "widowed", "divorced", "maritalUnknownAdult", "unmarriedWidowDivorced",
  "disabled", "disabilityUnknown", "nri", "bloodDonorVolunteers", "marriageInterested",
  "lowReportedIncome", "noIncomeAdult", "above10kIncomeAdult", "incomeUndisclosedAdult", "incomeUnknownAdult"
]);
const SENSITIVE = new Set([
  "unemployed", "uneducated", "unmarriedWidowDivorced", "disabled", "nri", "marriageInterested",
  "widowed", "divorced", "lowReportedIncome", "noIncomeAdult", "incomeUndisclosedAdult",
  "bloodDonorVolunteers", "maritalUnknownAdult", "disabilityUnknown"
]);

const clean = (v) => typeof v === "string" ? v.trim() : "";
const normalize = (v) => clean(v).normalize("NFKC").replace(/\s+/g, " ").toLocaleLowerCase("en");
const yes = (v) => v === true || ["yes", "true", "હા"].includes(normalize(v));
const no = (v) => v === false || ["no", "false", "ના"].includes(normalize(v));

function indiaDate(today = new Date()) {
  const values = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Kolkata", year: "numeric", month: "2-digit", day: "2-digit"
  }).formatToParts(today);
  const x = Object.fromEntries(values.filter((v) => v.type !== "literal").map((v) => [v.type, Number(v.value)]));
  return { year: x.year, month: x.month, day: x.day };
}
function parseDob(raw) {
  const s = clean(raw);
  let m = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(s);
  let day, month, year;
  if (m) { day = +m[1]; month = +m[2]; year = +m[3]; }
  else {
    m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s);
    if (!m) return null;
    year = +m[1]; month = +m[2]; day = +m[3];
  }
  if (year < 1900 || year > 2200) return null;
  const exact = new Date(Date.UTC(year, month - 1, day));
  return exact.getUTCFullYear() === year && exact.getUTCMonth() + 1 === month && exact.getUTCDate() === day
    ? {year, month, day} : null;
}
function ageAt(dob, today = new Date()) {
  const date = parseDob(dob);
  if (!date) return null;
  const now = indiaDate(today);
  const age = now.year - date.year - Number(
    now.month < date.month || (now.month === date.month && now.day < date.day)
  );
  return age >= 0 && age <= 125 ? age : null;
}
function nextBirthdayDate(dob, today = new Date()) {
  const date = parseDob(dob);
  if (!date || ageAt(dob, today) === null) return null;
  const now = indiaDate(today);
  for (const year of [now.year, now.year + 1]) {
    // 29 February birthdays transition on 1 March in non-leap years.
    const candidate = new Date(Date.UTC(year, date.month - 1, date.day));
    const y = candidate.getUTCFullYear();
    const m = candidate.getUTCMonth() + 1;
    const d = candidate.getUTCDate();
    if (y > now.year || (y === now.year && (m > now.month || (m === now.month && d > now.day)))) {
      return `${y}-${String(m).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    }
  }
  return null;
}
function isActiveMember(data) {
  if (!data || !/^\d{8}$/.test(clean(data.memberId)) || !clean(data.name)) return false;
  // Every page must use the same living/disabled/deleted rule as the population count.
  // Never erase historical relationships when someone dies.
  if (!isUsableMemberAccount(data)) return false;
  return true;
}
function memberMetrics(data, today = new Date()) {
  if (!isActiveMember(data)) return null;
  const metrics = Object.fromEntries(METRIC_KEYS.map((key) => [key, 0]));
  const age = ageAt(data.dob, today);
  const adult = age !== null && age >= 18;
  const education = normalize(data.education);
  const income = clean(data.monthlyIncome);
  const disclosed = normalize(data.incomeDisclosureStatus);
  const marital = normalize(data.maritalStatus);
  const gender = normalize(data.gender);
  metrics.total = 1;
  if (gender === "male") metrics.male = 1;
  else if (gender === "female") metrics.female = 1;
  else if (gender === "other") metrics.otherGender = 1;
  else metrics.genderUnknown = 1;

  if (age === null) metrics.ageUnknown = 1;
  else if (age < 18) metrics.under18 = 1;
  else {
    metrics.adult = 1;
    const band = age <= 25 ? "age18to25" : age <= 35 ? "age26to35" : age <= 50 ? "age36to50" : age <= 65 ? "age51to65" : "over65";
    metrics[band] = 1;
  }
  if (adult && normalize(data.occupation) === "unemployed") metrics.unemployed = 1;
  if (adult && yes(data.lookingForJob)) metrics.jobSeeking = 1;
  // "Uneducated" is a confirmed selection, not inferred from missing values.
  if (age !== null && age >= 6) {
    if (NO_EDUCATION.has(education)) metrics.uneducated = 1;
    else if (education && !education.startsWith("not applicable") && education !== "unknown" &&
        (education !== "other" || clean(data.otherEducation))) metrics.educationKnown = 1;
    else metrics.educationUnknown = 1;
  }
  const islamic = normalize(data.islamicQualification);
  if (islamic && !NOT_APPLICABLE.has(islamic) &&
      (islamic !== "other" || clean(data.otherIslamicQualification))) metrics.islamicEducation = 1;
  if (adult) {
    if (marital === "married") metrics.married = 1;
    else if (marital === "single" || marital === "unmarried") metrics.singleAdult = 1;
    else if (["widowed", "widower", "widow"].includes(marital)) metrics.widowed = 1;
    else if (marital === "divorced") metrics.divorced = 1;
    else metrics.maritalUnknownAdult = 1;
    metrics.unmarriedWidowDivorced = metrics.singleAdult + metrics.widowed + metrics.divorced;

    if (disclosed === "undisclosed" || normalize(income) === "do not want to disclose") {
      metrics.incomeUndisclosedAdult = 1;
    } else if (normalize(income) === "no income") {
      metrics.noIncomeAdult = 1;
    } else if (LOW_INCOME.has(income)) {
      metrics.lowReportedIncome = 1;
    } else if (income.startsWith("₹") || normalize(income) === "above ₹1l") {
      metrics.above10kIncomeAdult = 1;
    } else {
      metrics.incomeUnknownAdult = 1;
    }
  }
  if (yes(data.hasDisability)) metrics.disabled = 1;
  else if (!no(data.hasDisability)) metrics.disabilityUnknown = 1;
  if (yes(data.isNRI)) metrics.nri = 1;
  if (adult && yes(data.interestedInMarriage)) metrics.marriageInterested = 1;
  // Volunteers ≠ currently medically eligible donors.
  if (age !== null && age >= 18 && age <= 65 && yes(data.contactForBloodDonation) &&
      /^(A|B|AB|O)[+-]$/.test(clean(data.bloodGroup))) metrics.bloodDonorVolunteers = 1;
  return metrics;
}
function dimensionsOf(data) {
  return {
    taluka: normalize(data.taluka),
    city: normalize(data.cityVillage),
    samaj: normalize(data.samaj),
    gender: normalize(data.gender)
  };
}
function rollupKey(filters = {}) {
  const parts = DIMENSIONS.filter((key) => filters[key]).map((key) => [key, filters[key]]);
  return crypto.createHash("sha256").update(JSON.stringify(parts)).digest("hex").slice(0, 40);
}
function rollupsFor(dimensions) {
  const keys = new Set();
  for (let mask = 0; mask < 16; mask++) {
    const filters = {};
    let usable = true;
    for (let index = 0; index < DIMENSIONS.length; index++) {
      if (mask & (1 << index)) {
        if (!dimensions[DIMENSIONS[index]]) { usable = false; break; }
        filters[DIMENSIONS[index]] = dimensions[DIMENSIONS[index]];
      }
    }
    if (usable) keys.add(rollupKey(filters));
  }
  return [...keys];
}
function shardFor(uid) {
  return crypto.createHash("sha256").update(uid).digest().readUInt32BE(0) % SHARDS;
}
function parseFilters(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return {};
  const filters = {};
  for (const key of DIMENSIONS) {
    if (raw[key] == null || raw[key] === "") continue;
    if (typeof raw[key] !== "string" || raw[key].length > 120) throw new Error(`Invalid ${key} filter`);
    const value = normalize(raw[key]);
    if (!value || value.length > 100 || /[\x00-\x1f]/.test(value)) throw new Error(`Invalid ${key} filter`);
    filters[key] = value;
  }
  if (filters.city && !filters.taluka) throw new Error("Choose a taluka before choosing a city/village");
  return filters;
}
function deltaFor(previous, next) {
  const changes = new Map();
  function add(projection, multiplier) {
    if (!projection) return;
    for (const key of rollupsFor(projection.dimensions)) {
      if (!changes.has(key)) changes.set(key, Object.fromEntries(METRIC_KEYS.map((name) => [name, 0])));
      const row = changes.get(key);
      for (const metric of METRIC_KEYS) row[metric] += multiplier * (projection.metrics[metric] || 0);
    }
  }
  add(previous, -1);
  add(next, 1);
  return new Map([...changes].map(([key, metrics]) => [key, Object.fromEntries(Object.entries(metrics).filter(([,v]) => v !== 0))])
    .filter(([,metrics]) => Object.keys(metrics).length > 0));
}
function sanitizeStats(metrics, minGroup = 25, minCell = 5) {
  const total = metrics.total || 0;
  const limited = total < minGroup;
  return Object.fromEntries(METRIC_KEYS.map((key) => {
    const value = Math.max(0, metrics[key] || 0);
    // A suppressed count is unknown to the client, never 0.
    if ((limited && key !== "total") || (SENSITIVE.has(key) && value > 0 && value < minCell)) return [key, null];
    return [key, value];
  }));
}

module.exports = {
  DIMENSIONS, SHARDS, SCHEMA_VERSION, METRIC_KEYS,
  indiaDate, parseDob, ageAt, nextBirthdayDate, isActiveMember,
  memberMetrics, dimensionsOf, rollupKey, rollupsFor, shardFor,
  parseFilters, deltaFor, sanitizeStats
};
