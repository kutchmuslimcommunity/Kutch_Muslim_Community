"use strict";
const {publicSpecializedProfile, ageFromDob} = require("./specialized_projection");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {yes} = require("./census_directory_policy");
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const MID = /^\d{8}$/;
const locations = new Set(["Any", "Same Taluka", "Abdasa", "Anjar", "Bhachau", "Bhuj", "Gandhidham", "Lakhpat", "Mandvi", "Mundra", "Nakhatrana", "Rapar", "Other"]);
function matrimonialBaseEligible(member, now = new Date()) {
  return isUsableMemberAccount(member) && (ageFromDob(member.dob, now) ?? -1) >= 18 &&
    ["Male", "Female"].includes(member.gender) && !(member.gender === "Female" && member.maritalStatus === "Married") &&
    yes(member.interestedInMarriage) && member.directoryOptOut !== true && member.directoryPermissionConfirmed !== false;
}
function privateSafeMatrimonialBase(base) {
  if (!base || base.type !== "matrimonial") return null;
  const safe = {};
  for (const key of ["id", "uid", "type", "source", "name", "surname", "age", "gender", "samaj", "taluka", "cityVillage", "maritalStatus", "education", "occupation"]) {
    if (typeof base[key] === "string" || (key === "age" && Number.isInteger(base[key]))) safe[key] = base[key];
  }
  return {...safe, verified:false, photosConsented:false};
}
function matrimonialDirectoryOverlay(base, memberId, uid, owner, special, now = new Date()) {
  const result = privateSafeMatrimonialBase(base);
  if (!result || !UID.test(uid || "") || !MID.test(memberId || "") || owner?.uid !== uid || owner.memberId !== memberId) return result;
  if (!matrimonialBaseEligible(owner, now)) return null;
  const direct = require("./matrimonial_direct_policy");
  for (const key of ["name","surname"]) {
    const value = owner.bilingualFields?.[key];
    if (value?.originalText === owner[key]) for (const [suffix,field] of [["En","nameEn"],["Gu","nameGu"]]) {
      if (typeof value[field] === "string" && value[field].trim().length && value[field].length <= 100) result[key+suffix] = value[field];
    }
  }
  const phone = direct.contactPhone(owner, special, base.phone);
  if (phone) result.phone = phone;
  if (special?.ownerUid !== uid || special?.memberId !== memberId || special?.type !== "matrimonial" ||
      !publicSpecializedProfile(owner, special, uid, "matrimonial", now)) return result;
  result.matrimonialProfileAvailable = true;
  const bounded = (v, min, max) => typeof v === "string" && /^\d+$/.test(v) && +v >= min && +v <= max;
  if (special.heightUnit !== "ft" && bounded(special.heightCm,90,250)) result.heightCm = special.heightCm;
  if (special.heightUnit === "ft" && bounded(special.heightFeet,3,8) && (!special.heightInches || bounded(special.heightInches,0,11))) {
    const cm = Math.round((+special.heightFeet*12 + +(special.heightInches || 0))*2.54);
    if (cm >= 90 && cm <= 250) result.heightCm = String(cm);
  }
  if ((!special.partnerAgeMin || bounded(special.partnerAgeMin,18,85)) && (!special.partnerAgeMax || bounded(special.partnerAgeMax,18,85)) &&
      (!special.partnerAgeMin || !special.partnerAgeMax || +special.partnerAgeMin <= +special.partnerAgeMax)) {
    if (special.partnerAgeMin) result.partnerAgeMin = special.partnerAgeMin;
    if (special.partnerAgeMax) result.partnerAgeMax = special.partnerAgeMax;
  }
  if ((!special.partnerLocationScope || special.partnerLocationScope === "Kutch") && locations.has(special.partnerLocation)) result.partnerLocation = special.partnerLocation;
  // Only new, explicitly labelled public text and bounded choices; legacy notes stay private.
  return {...result, ...require("./matrimonial_listing_fields").listingExtras(special, owner.gender)};
}
module.exports = {matrimonialBaseEligible, privateSafeMatrimonialBase, matrimonialDirectoryOverlay};
