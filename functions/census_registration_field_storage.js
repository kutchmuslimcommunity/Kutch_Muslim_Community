"use strict";

/**
 * The V4 private census record is field-wise, not a single opaque form blob.
 * Keep the V2 registry during migration: existing readers still depend on it.
 * No user-provided value is allowed to become an arbitrary Firestore field path.
 */
const CENSUS_FIELDS = Object.freeze([
  "memberId", "name", "surname", "dob", "mobile", "gender", "bloodGroup",
  "maritalStatus", "hasDisability", "disabilityType", "disabilityPercentage",
  "contactForBloodDonation", "interestedInMarriage", "showPhotoInMatrimonial",
  "fatherName", "fatherSurname", "fatherAadhaar", "fatherMobile", "isFatherAlive",
  "motherName", "motherGivenName", "motherSurname", "motherAadhaar", "isMotherAlive",
  "husbandName", "husbandSurname", "husbandAadhaar", "wifeName", "wifeSurname", "wifeAadhaar",
  "brotherName", "brotherMobile", "taluka", "cityVillage", "samaj",
  "education", "islamicQualification", "occupation", "lookingForJob", "monthlyIncome",
  "incomeDisclosureStatus", "excludeFromLowIncomeMIS", "directoryPermissionConfirmed"
]);

const NAME_FIELDS = Object.freeze([
  "name", "surname", "fatherName", "fatherSurname", "motherName", "motherGivenName",
  "motherSurname", "husbandName", "husbandSurname", "wifeName", "wifeSurname", "brotherName"
]);
const CATALOG_FIELDS = Object.freeze([
  "samaj", "cityVillage", "education", "islamicQualification", "occupation", "disabilityType"
]);
const LANGUAGE_PROPERTIES = Object.freeze([
  ["original", "originalText"], ["english", "nameEn"], ["gujarati", "nameGu"],
  ["sourceLanguage", "sourceLanguage"], ["translationStatus", "counterpartStatus"]
]);
const CUSTOM_PROPERTIES = Object.freeze([
  "originalText", "nameEn", "nameGu", "sourceLanguage", "scope"
]);

function addBilingual(record, prefix, bilingual) {
  const source = bilingual || {};
  for (const [suffix, property] of LANGUAGE_PROPERTIES) {
    record[`${prefix}_${suffix}`] = typeof source[property] === "string" ? source[property] : "";
  }
}

function buildFieldWiseMemberRecord(member, {sourceSubmissionId, photoPath, discoveryId}) {
  const record = {};
  for (const key of CENSUS_FIELDS) {
    if (!Object.prototype.hasOwnProperty.call(member, key)) {
      throw Error(`Missing persisted census field: ${key}`);
    }
    record[key] = member[key];
  }
  // Each entry is independent so Gujarati name/surname can be queried or edited
  // without parsing a combined string. Unavailable translations are blank, never invented.
  for (const name of NAME_FIELDS) {
    addBilingual(record, name, member.bilingualFields?.[name]);
  }
  for (const category of CATALOG_FIELDS) {
    record[`catalog_${category}_id`] = member.catalogIds?.[category] || "";
    for (const property of CUSTOM_PROPERTIES) {
      record[`custom_${category}_${property}`] = member.pendingCatalogOptions?.[category]?.[property] || "";
    }
  }
  record.dependentCount = member.dependentsPendingMemberIds.length;
  record.dependentMemberIds = [...member.dependentsPendingMemberIds];
  record.registrationSchemaVersion = 4;
  record.sourceSubmissionId = sourceSubmissionId;
  record.discoveryId = discoveryId;
  record.photoPath = photoPath;
  record.photoUploaded = !!photoPath;
  if (member.bloodRegistrationPhotoAuthorized === true) record.bloodRegistrationPhotoAuthorized = true;
  if (member.jobsRegistrationPhotoAuthorized === true) record.jobsRegistrationPhotoAuthorized = true;
  if (member.matrimonialRegistrationPhotoAuthorized === true) record.matrimonialRegistrationPhotoAuthorized = true;
  record.status = "approved";
  record.accountStatus = "censusOnly";
  record.accountActivated = false;
  record.phoneOwnershipVerified = false;
  record.verifiedIdentity = false;
  record.activationStatus = "unclaimed";
  return record;
}

function buildFieldWiseDependentRecords(member, sourceSubmissionId) {
  return member.dependentsPendingMemberIds.map((memberId, index) => {
    const result = {
      parentMemberId: member.memberId,
      memberId,
      position: index,
      relationship: member.dependentRelationsById[memberId] || "",
      givenName: member.dependentGivenNamesById[memberId] || "",
      surname: member.dependentSurnamesById[memberId] || "",
      fullName: member.dependentNamesById[memberId] || "",
      sourceSubmissionId,
      verifiedIdentity: false,
      registrationSchemaVersion: 4
    };
    addBilingual(result, "givenName", member.dependentBilingualGivenNamesById[memberId]);
    addBilingual(result, "surname", member.dependentBilingualSurnamesById[memberId]);
    addBilingual(result, "fullName", member.dependentBilingualNamesById[memberId]);
    return result;
  });
}

module.exports = {
  CENSUS_FIELDS, NAME_FIELDS, CATALOG_FIELDS,
  buildFieldWiseMemberRecord, buildFieldWiseDependentRecords
};
