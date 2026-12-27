"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Pure allowlist: never copy a user document or specialized profile wholesale.
const VALID_TYPES = new Set(["career", "matrimonial"]);
const yes = (v) => v === true || ["yes", "true", "હા"].includes(String(v ?? "").trim().toLowerCase());
const text = (v, max = 180) => typeof v === "string" ? v.trim().slice(0, max) : "";

function ageFromDob(dob, today = new Date()) {
  const value = text(dob, 12);
  let match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(value);
  let day, month, year;
  if (match) {
    [, day, month, year] = match.map((v, i) => i === 0 ? v : Number(v));
  } else {
    match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
    if (!match) return null;
    year = Number(match[1]); month = Number(match[2]); day = Number(match[3]);
  }
  if (year < 1900 || year > today.getUTCFullYear()) return null;
  const exact = new Date(Date.UTC(year, month - 1, day));
  if (exact.getUTCFullYear() !== year || exact.getUTCMonth() + 1 !== month || exact.getUTCDate() !== day) return null;
  const india = new Date(today.getTime() + 330 * 60 * 1000);
  const age = india.getUTCFullYear() - year -
    Number(india.getUTCMonth() + 1 < month ||
      (india.getUTCMonth() + 1 === month && india.getUTCDate() < day));
  return age >= 0 && age <= 125 ? age : null;
}

function publicSpecializedProfile(user, special, uid, type, today = new Date()) {
  if (!VALID_TYPES.has(type) || !isUsableMemberAccount(user) || !special || !uid ||
    special.status !== "published" ||
    user.isDeleted === true || user.deleted === true ||
    // Census records and deactivated accounts must not remain discoverable.
    user.accountStatus !== "active" ||
    user.accountActivated !== true || user.phoneOwnershipVerified !== true ||
    user.disabled === true || user.suspended === true ||
    ["deleted", "suspended", "blocked", "inactive", "deactivated", "banned"]
      .includes(String(user.accountStatus ?? "").toLowerCase()) ||
    user.isAlive === false || ["No", "no", "false", "Deceased"].includes(user.isAlive) ||
    !/^\d{8}$/.test(text(user.memberId)) ||
    !text(user.name) ||
    (special.ownerUid && special.ownerUid !== uid) ||
    (special.memberId && special.memberId !== user.memberId) ||
    (special.type && special.type !== type)) return null;

  const age = ageFromDob(user.dob, today);
  if (age === null || age < 18) return null;

  const record = {
    uid,
    memberId: text(user.memberId, 8),
    name: text(user.name, 80),
    surname: text(user.surname, 80),
    gender: text(user.gender, 20),
    samaj: text(user.samaj, 100),
    taluka: text(user.taluka, 100),
    cityVillage: text(user.cityVillage, 100),
    type,
    // Self-reported entries must never be presented as verified credentials.
    verified: false
  };

  if (type === "career") {
    if (!yes(user.lookingForJob)) return null;
    const title = text(special.jobTitle, 160);
    if (!title) return null;
    return {
      ...record,
      jobTitle: title,
      industry: text(special.industry, 120),
      employmentType: text(special.employmentType, 80),
      workMode: text(special.workMode, 80),
      locationScope: text(special.locationScope, 100),
      education: text(user.education, 120),
      // No CV, salary, phone number, employer history, or attachment path.
    };
  }

  const female = text(user.gender).toLowerCase() === "female";
  if (user.directoryOptOut === true || user.directoryPermissionConfirmed === false || !yes(user.interestedInMarriage) ||
    !["male", "female"].includes(text(user.gender).toLowerCase()) ||
    (female && text(user.maritalStatus).toLowerCase() === "married") ||
    !["Yes", "No"].includes(text(special.photoConsent))) return null;

  return {
    ...record,
    age,
    maritalStatus: text(user.maritalStatus, 40),
    education: text(user.education, 120),
    occupation: text(user.occupation, 120),
    heightCm: text(special.heightCm, 12),
    partnerAgeMin: text(special.partnerAgeMin, 4),
    partnerAgeMax: text(special.partnerAgeMax, 4),
    partnerLocation: text(special.partnerLocation, 120),
    // Photo consent is respected, but photos are not copied to a publicly
    // readable document. A separate authenticated media service is required.
    photosConsented: text(special.photoConsent) === "Yes"
  };
}

module.exports = { publicSpecializedProfile, ageFromDob };
