"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {validateBilingualMap} = require("./bilingual_entry_policy");
const {ageAt} = require("./community_statistics_policy");
const {publicPublicationBilingual, redactPublicText} = require("./publication_bilingual_policy");

// Public directory DTOs are explicit allowlists, never serialized member documents.
const CATEGORIES = new Set(["blood", "ambulance", "doctor", "lawyer", "legal", "job"]);
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const BLOOD = /^(?:A|B|AB|O)[+-]$/;
const PHONE = /^[6-9][0-9]{9}$/;
const clean = (v, max = 160) => typeof v === "string" ? v.trim().slice(0, max) : "";

function parsePageRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["category", "cursor", "limit", "bloodGroup", "taluka", "type", "location", "salary"].includes(k))) return null;
  const category = input.category;
  const cursor = input.cursor ?? "";
  const limit = input.limit ?? 20;
  if (!CATEGORIES.has(category) || typeof cursor !== "string" || (cursor && !ID.test(cursor)) ||
      !Number.isInteger(limit) || limit < 1 || limit > 25) return null;
  const filters = {};
  for (const key of ["bloodGroup", "taluka", "type", "location", "salary"]) {
    const v = input[key] ?? "";
    if (typeof v !== "string" || v.length > 90 || /[\u0000-\u001f]/.test(v)) return null;
    filters[key] = v.trim();
  }
  if (filters.bloodGroup && !BLOOD.test(filters.bloodGroup)) return null;
  if (category !== "blood" && (filters.bloodGroup || filters.taluka) && category !== "doctor" && category !== "lawyer" && category !== "legal") return null;
  if (category !== "job" && (filters.type || filters.location || filters.salary)) return null;
  return {category, cursor, limit, filters};
}

function isActiveOwner(owner, uid) {
  return isUsableMemberAccount(owner) && owner.uid === uid && owner.accountStatus === "active" &&
    owner.accountActivated === true && owner.phoneOwnershipVerified === true &&
    owner.suspended !== true && owner.disabled !== true && owner.deleted !== true &&
    owner.isDeleted !== true;
}

function publicListing(raw, id, category, owner) {
  if (!ID.test(id) || !raw || raw.category !== category || raw.approved !== true ||
      raw.status !== "active" || raw.publicListingConsent !== true) return null;
  const person = category === "blood" || category === "doctor" || category === "lawyer" || category === "legal";
  if (person) {
    if (typeof raw.ownerUid !== "string" || !isActiveOwner(owner, raw.ownerUid) ||
        raw.memberId !== owner.memberId || !/^\d{8}$/.test(raw.memberId)) return null;
    if (category === "blood" && (owner.contactForBloodDonation !== "Yes" || owner.bloodDonorListingConsent !== "Yes")) return null;
    if (category !== "blood" && owner.professionalListingConsent !== "Yes") return null;
  }
  // Never expose DOB, Member ID, verification documents, address, profile path or UID.
  const fields = {
    id, category, status: "Approved", name: clean(raw.name, 110),
    taluka: clean(raw.taluka, 90), cityVillage: clean(raw.cityVillage, 90),
    bloodGroup: category === "blood" ? clean(raw.bloodGroup, 4) : "",
    gender: category === "blood" ? clean(raw.gender, 16) : "",
    specialization: clean(raw.specialization, 120),
    organisation: clean(raw.organisation, 120), timings: clean(raw.timings, 80),
    serviceName: clean(raw.serviceName, 120), ambulanceType: clean(raw.ambulanceType, 80),
    title: clean(raw.title, 160), company: clean(raw.company, 120),
    location: clean(raw.location, 110), type: clean(raw.type, 70),
    salary: clean(raw.salary, 80), qualification: clean(raw.qualification, 130),
    description: clean(raw.description, 750), verified: raw.professionalCredentialsVerified === true
  };
  if (category === "job") {
    // Never copy arbitrary translated attributes from untrusted listing rows.
    fields.bilingualFields = publicPublicationBilingual(raw, "job", fields, (value, max) => redactPublicText(clean(value, max)));
  }
  if (category === "blood") {
    if (owner.bloodGroup !== fields.bloodGroup) return null;
    const age = ageAt(owner.dob);
    if (age === null || age < 18 || age > 65) return null;
    fields.age = age;
  }
  // For individual members, a public phone requires separate, revocable
  // owner consent. The curated provider/job phone must be independently approved.
  const phoneAllowed = !person || (category === "blood" ?
    owner.bloodDonorPhoneConsent === "Yes" : owner.professionalPhoneConsent === "Yes");
  if (phoneAllowed && raw.publicPhoneConsent === true && PHONE.test(raw.phone || "") &&
      (!person || raw.phone === owner.mobile)) fields.phone = raw.phone;
  return fields;
}

function matchesFilters(record, f) {
  return (!f.bloodGroup || record.bloodGroup === f.bloodGroup) &&
    (!f.taluka || record.taluka === f.taluka) &&
    (!f.type || record.type === f.type) &&
    (!f.location || record.location === f.location) &&
    (!f.salary || record.salary === f.salary);
}

// Canonical India-local appointment time. A free-text value such as "tomorrow"
// cannot be compared to the real clock or reliably dispatched. The client
// and server use the identical YYYY-MM-DD HH:mm contract (Asia/Kolkata).
const INDIA_OFFSET_MS = 330 * 60 * 1000;
const MAX_BOOKING_AHEAD_MS = 30 * 24 * 60 * 60 * 1000;
const BOOKING_GRACE_MS = 30 * 60 * 1000;
function bookingTimeMs(value) {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/.test(value)) return null;
  const [year, month, day, hour, minute] = [value.slice(0,4), value.slice(5,7),
    value.slice(8,10), value.slice(11,13), value.slice(14,16)].map(Number);
  if (year < 2020 || year > 2100 || month < 1 || month > 12 ||
      day < 1 || day > 31 || hour > 23 || minute > 59) return null;
  const indiaWallMs = Date.UTC(year, month - 1, day, hour, minute);
  const roundtrip = new Date(indiaWallMs);
  if (roundtrip.getUTCFullYear() !== year || roundtrip.getUTCMonth() + 1 !== month ||
      roundtrip.getUTCDate() !== day || roundtrip.getUTCHours() !== hour ||
      roundtrip.getUTCMinutes() !== minute) return null;
  return indiaWallMs - INDIA_OFFSET_MS;
}
function validBookingTime(value, now = Date.now()) {
  const millis = bookingTimeMs(value);
  return millis !== null && Number.isSafeInteger(now) && now > 0 &&
    millis >= now - BOOKING_GRACE_MS && millis <= now + MAX_BOOKING_AHEAD_MS;
}

function bookingPayload(input, now = Date.now()) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["serviceId", "requestId", "patientName", "mobile", "pickupLocation", "dropLocation", "requiredDateTime", "notes", "bilingualFields"].includes(k)) ||
      !ID.test(input.serviceId || "") || !/^[a-f0-9-]{36}$/i.test(input.requestId || "")) return null;
  // Reject, never silently truncate, user-entered dispatch instructions.
  for (const [key, limit] of Object.entries({patientName: 120, pickupLocation: 180,
    dropLocation: 180, requiredDateTime: 60, notes: 300})) {
    if (input[key] !== undefined && (typeof input[key] !== "string" ||
        input[key].length > limit || /[\u0000-\u001f\u007f]/.test(input[key]))) return null;
  }
  const patientName = clean(input.patientName, 120);
  const mobile = clean(input.mobile, 10);
  const pickupLocation = clean(input.pickupLocation, 180);
  const dropLocation = clean(input.dropLocation, 180);
  const requiredDateTime = clean(input.requiredDateTime, 60);
  if (!patientName || !PHONE.test(mobile) || !pickupLocation || !dropLocation ||
      !validBookingTime(requiredDateTime, now) ||
      (typeof input.notes !== "undefined" && (typeof input.notes !== "string" || input.notes.length > 300))) return null;
  const notes = clean(input.notes, 300);
  const bilingualFields = validateBilingualMap(input.bilingualFields,
    {patientName, pickupLocation, dropLocation, notes},
    {patientName: 120, pickupLocation: 180, dropLocation: 180, notes: 300});
  if (!bilingualFields) return null;
  return {serviceId: input.serviceId, requestId: input.requestId,
    patientName, mobile, pickupLocation, dropLocation, requiredDateTime, notes,
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {})};
}

function pageBudgetDecision(previous, now, windowMs = 15 * 60 * 1000) {
  const start = Number(previous?.startMs);
  const prevCount = Number(previous?.count);
  const same = Number.isFinite(start) && start > 0 && now >= start && now - start < windowMs;
  const count = same && Number.isSafeInteger(prevCount) && prevCount >= 0 ? prevCount : 0;
  if (count >= 60) return null;
  return {startMs: same ? start : now, count: count + 1};
}

function stagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PUBLIC_LISTINGS_V2 === "true" && env.KMC_LISTINGS_STAGING_PROJECT_ID === project;
}

module.exports = {CATEGORIES, ID, parsePageRequest, publicListing, matchesFilters, bookingPayload, bookingTimeMs, validBookingTime,
  pageBudgetDecision, stagingAllowed};
