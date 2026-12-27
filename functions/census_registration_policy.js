
"use strict";

const {
  validateBilingualFields
} = require("./bilingual_translation_policy");

const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;

const ALLOWED_CUSTOM = new Set([
  "samaj",
  "education",
  "islamicQualification",
  "occupation",
  "cityVillage",
  "disabilityType"
]);

const FIELDS = Object.freeze([
  "name", "surname", "dob", "mobile",
  "gender", "bloodGroup", "maritalStatus",
  "hasDisability", "disabilityType",
  "disabilityPercentage", "contactForBloodDonation",
  "interestedInMarriage", "showPhotoInMatrimonial",
  "fatherName", "fatherSurname", "fatherAadhaar",
  "fatherMobile", "isFatherAlive",
  "motherName", "motherAadhaar", "isMotherAlive",
  "husbandName", "husbandSurname", "husbandAadhaar",
  "brotherName", "brotherMobile",
  "taluka", "cityVillage", "samaj",
  "education", "islamicQualification",
  "occupation", "lookingForJob",
  "monthlyIncome", "isNri"
]);

// Optional for backward compatibility with already-installed registration clients.
const OPTIONAL_FAMILY_FIELDS = Object.freeze([
  "wifeName", "wifeSurname", "wifeAadhaar", "motherGivenName", "motherSurname"
]);

const RELATED_IDS = [
  "fatherAadhaar",
  "motherAadhaar",
  "husbandAadhaar",
  "wifeAadhaar"
];

const VALID_FORM_KEYS = new Set([
  "memberId",
  ...FIELDS,
  ...OPTIONAL_FAMILY_FIELDS,
  "dependentIds",
  "dependentNamesById",
  "dependentGivenNamesById",
  "dependentSurnamesById",
  "dependentRelationsById",
  "dependentBilingualNamesById",
  "dependentBilingualGivenNamesById",
  "dependentBilingualSurnamesById",
  "otherValues",
  "selectedCatalogIds",
  "photoJpegBase64",
  "bilingualFields",
  "directoryPermissionConfirmed",
  "jobsPhotoDisclosureVersion", "matrimonialPhotoDisclosureVersion", "bloodPhotoDisclosureVersion"
]);

/** Gender requirements for named familial relationships. */
function expectedDependentGender(relation) {
  if (["Father", "Husband", "Son", "Brother", "Grandfather"].includes(relation)) return "Male";
  if (["Mother", "Wife", "Daughter", "Sister", "Grandmother"].includes(relation)) return "Female";
  return null;
}

/** Returns true only on a demonstrable gender contradiction; missing gender
 * is not treated as proof of either sex. */
function dependentGenderMismatch(relation, actualGender) {
  const expected = expectedDependentGender(relation);
  return !!expected && actualGender != null && actualGender !== expected;
}

function validDate(raw, now = new Date()) {
  if (
    typeof raw !== "string" ||
    !/^\d{2}\/\d{2}\/\d{4}$/.test(raw)
  ) return false;

  const [dd, mm, yyyy] = raw
    .split("/")
    .map(Number);

  if (
    yyyy < 1900 ||
    yyyy > now.getUTCFullYear()
  ) return false;

  const date = new Date(
    Date.UTC(yyyy, mm - 1, dd)
  );

  const india = new Intl.DateTimeFormat(
    "en-GB",
    {
      timeZone: "Asia/Kolkata",
      day: "2-digit",
      month: "2-digit",
      year: "numeric"
    }
  ).formatToParts(now);

  const today = Object.fromEntries(
    india
      .filter(p => p.type !== "literal")
      .map(p => [
        p.type,
        Number(p.value)
      ])
  );

  const dayIndex =
    yyyy * 10000 + mm * 100 + dd;

  const currentIndex =
    today.year * 10000 +
    today.month * 100 +
    today.day;

  return date.getUTCDate() === dd &&
    date.getUTCMonth() === mm - 1 &&
    date.getUTCFullYear() === yyyy &&
    dayIndex <= currentIndex;
}

function field(raw, key, max = 160) {
  const value = raw[key];

  if (
    typeof value !== "string" ||
    value.length > max
  ) {
    throw Error(`Invalid ${key}`);
  }

  const trimmed = value
    .normalize("NFKC")
    .trim();

  if (
    /[\u0000-\u0008\u000B\u000C\u000E-\u001F]/
      .test(trimmed)
  ) {
    throw Error(`Invalid ${key}`);
  }

  return trimmed;
}

function boundedMap(
  raw,
  name,
  maxKeys = 30,
  maxValue = 100
) {
  const obj = raw || {};

  if (
    typeof obj !== "object" ||
    Array.isArray(obj) ||
    Object.keys(obj).length > maxKeys
  ) {
    throw Error(`Invalid ${name}`);
  }

  const result = {};

  for (const [key, value] of Object.entries(obj)) {
    if (
      !/^[A-Za-z0-9_]{1,50}$/.test(key) &&
      !new Set(["dependentNamesById", "dependentGivenNamesById", "dependentSurnamesById"]).has(name)
    ) {
      throw Error(`Invalid ${name}`);
    }

    if (
      new Set(["dependentNamesById", "dependentGivenNamesById", "dependentSurnamesById"]).has(name) &&
      !MEMBER_ID.test(key)
    ) {
      throw Error(`Invalid ${name}`);
    }

    if (
      typeof value !== "string" ||
      value.length > maxValue
    ) {
      throw Error(`Invalid ${name}`);
    }

    result[key] = value
      .normalize("NFKC")
      .trim();
  }

  return result;
}

function photoFromInput(value) {
  if (value == null || value === "") {
    return null;
  }

  if (
    typeof value !== "string" ||
    value.length > 350000 ||
    !/^[A-Za-z0-9+/]+={0,2}$/.test(value)
  ) {
    throw Error(
      "Photo exceeds the private intake size limit"
    );
  }

  const bytes = Buffer.from(
    value,
    "base64"
  );

  if (
    bytes.length < 4 ||
    bytes.length > 256 * 1024 ||
    bytes[0] !== 0xff ||
    bytes[1] !== 0xd8 ||
    bytes[bytes.length - 2] !== 0xff ||
    bytes[bytes.length - 1] !== 0xd9
  ) {
    throw Error("Invalid JPEG photo");
  }

  return bytes;
}

/**
 * Registration confirms census membership and eligibility.
 * The registration declaration authorizes only the selected
 * basic directory information, not login or private documents.
 */
function validateCensusIntake(
  raw,
  now = new Date()
) {
  if (
    !raw ||
    typeof raw !== "object" ||
    Array.isArray(raw)
  ) {
    throw Error("Invalid registration");
  }

  if (
    Object.keys(raw).some(
      k => !VALID_FORM_KEYS.has(k)
    )
  ) {
    throw Error(
      "Unexpected registration field"
    );
  }

  if (
    !MEMBER_ID.test(raw.memberId) ||
    raw.memberId === "10527658"
  ) {
    throw Error("Invalid Member ID");
  }

  if (
    raw.directoryPermissionConfirmed !== true
  ) {
    throw Error(
      "Registration permission declaration required"
    );
  }

  const result = {
    memberId: raw.memberId,
    directoryPermissionConfirmed: true
  };

  for (const name of FIELDS) {
    result[name] = field(raw, name);
  }
  for (const name of OPTIONAL_FAMILY_FIELDS) {
    result[name] = raw[name] === undefined ? "" : field(raw, name);
  }

  if (
    !result.name ||
    !result.surname ||
    !result.gender ||
    !result.taluka ||
    !result.cityVillage ||
    !result.samaj
  ) {
    throw Error(
      "Missing required member details"
    );
  }

  if (!MOBILE.test(result.mobile)) {
    throw Error("Invalid mobile");
  }

  if (!validDate(result.dob, now)) {
    throw Error("Invalid date of birth");
  }

  for (const key of RELATED_IDS) {
    if (
      result[key] &&
      !MEMBER_ID.test(result[key])
    ) {
      throw Error(`Invalid ${key}`);
    }
  }

  if (
    result.fatherMobile &&
    !MOBILE.test(result.fatherMobile)
  ) {
    throw Error("Invalid fatherMobile");
  }

  if (
    result.brotherMobile &&
    !MOBILE.test(result.brotherMobile)
  ) {
    throw Error("Invalid brotherMobile");
  }

  const related = [
    result.memberId,
    ...RELATED_IDS
      .map(k => result[k])
      .filter(Boolean)
  ];

  if (
    new Set(related).size !== related.length
  ) {
    throw Error(
      "Duplicate family relationships"
    );
  }

  if (
    !Array.isArray(raw.dependentIds) ||
    raw.dependentIds.length > 30
  ) {
    throw Error("Invalid dependents");
  }

  result.dependentsPendingMemberIds =
    raw.dependentIds.map(id => {
      if (
        typeof id !== "string" ||
        !MEMBER_ID.test(id) ||
        id === result.memberId
      ) {
        throw Error(
          "Invalid dependent ID"
        );
      }

      return id;
    });

  if (
    new Set(
      result.dependentsPendingMemberIds
    ).size !==
    result.dependentsPendingMemberIds.length
  ) {
    throw Error("Duplicate dependents");
  }

  // Parents declared deceased are kept for family history, never Dependents.
  // Check both the family ID and relationship so an incorrect ID cannot bypass it.
  const deceasedFather = result.isFatherAlive === "No";
  const deceasedMother = result.isMotherAlive === "No";
  if (result.dependentsPendingMemberIds.some(id =>
    (deceasedFather && result.fatherAadhaar && id === result.fatherAadhaar) ||
    (deceasedMother && result.motherAadhaar && id === result.motherAadhaar)
  )) {
    throw Error("Deceased members cannot be added as dependents");
  }

  // V3 keeps given name and surname independently, alongside V2 full names.
  const separateNames = raw.dependentGivenNamesById !== undefined ||
    raw.dependentSurnamesById !== undefined;
  result.dependentGivenNamesById = boundedMap(
    raw.dependentGivenNamesById, "dependentGivenNamesById", 30, 100
  );
  result.dependentSurnamesById = boundedMap(
    raw.dependentSurnamesById, "dependentSurnamesById", 30, 100
  );
  result.dependentNamesById = boundedMap(
    raw.dependentNamesById,
    "dependentNamesById",
    30,
    100
  );

  if (
    Object.keys(
      result.dependentNamesById
    ).some(
      id =>
        !result.dependentsPendingMemberIds
          .includes(id)
    )
  ) {
    throw Error(
      "Unreferenced dependent name"
    );
  }

  if (separateNames) {
    const ids = result.dependentsPendingMemberIds;
    if (Object.keys(result.dependentGivenNamesById).length !== ids.length ||
        Object.keys(result.dependentSurnamesById).length !== ids.length ||
        ids.some(id => {
          const given = result.dependentGivenNamesById[id];
          const surname = result.dependentSurnamesById[id];
          if (!given || surname === undefined) return true;
          const lower = given.toLocaleLowerCase("en");
          const lowerSurname = surname.toLocaleLowerCase("en");
          const full = !surname || lower === lowerSurname ||
            lower.endsWith(` ${lowerSurname}`) ? given : `${given} ${surname}`;
          return full !== result.dependentNamesById[id];
        })) {
      throw Error("Dependent given names, surnames and complete names must match");
    }
  }

  if (separateNames && result.dependentsPendingMemberIds.some(id =>
    ["Son", "Daughter"].includes(raw.dependentRelationsById?.[id]) &&
    result.dependentSurnamesById[id] !== result.surname)) {
    throw Error("Son and Daughter must inherit the registering member's surname");
  }

  const allowedRelations = new Set([
    "Mother", "Father", "Wife", "Husband", "Son", "Daughter",
    "Brother", "Sister", "Grandfather", "Grandmother", "Other Family Member"
  ]);
  result.dependentRelationsById = boundedMap(raw.dependentRelationsById,
    "dependentRelationsById", 30, 40);
  if (Object.keys(result.dependentRelationsById).some(id =>
    !result.dependentsPendingMemberIds.includes(id) ||
    !allowedRelations.has(result.dependentRelationsById[id]))) {
    throw Error("Invalid dependent relationship");
  }
  if (raw.dependentRelationsById !== undefined &&
      result.dependentsPendingMemberIds.some(id => !result.dependentRelationsById[id])) {
    throw Error("Missing dependent relationship");
  }
  const knownFamilyIds = {
    [result.fatherAadhaar]: "Father",
    [result.motherAadhaar]: "Mother",
    [result.husbandAadhaar]: "Husband",
    [result.wifeAadhaar]: "Wife"
  };
  delete knownFamilyIds[""];
  if (result.dependentsPendingMemberIds.some(id => {
    const relation = result.dependentRelationsById[id];
    return (result.gender === "Male" && relation === "Husband") ||
      (result.gender === "Female" && relation === "Wife") ||
      (relation && knownFamilyIds[id] && relation !== knownFamilyIds[id]);
  })) {
    throw Error("Dependent Member ID, gender, and relationship are incompatible");
  }
  if (result.dependentsPendingMemberIds.some(id =>
    (deceasedFather && result.dependentRelationsById[id] === "Father") ||
    (deceasedMother && result.dependentRelationsById[id] === "Mother")
  )) {
    throw Error("Deceased members cannot be added as dependents");
  }

  const bilingualDependents = raw.dependentBilingualNamesById || {};
  if (!bilingualDependents || typeof bilingualDependents !== "object" ||
    Array.isArray(bilingualDependents) || Object.keys(bilingualDependents).length > 30) {
    throw Error("Invalid dependent bilingual names");
  }
  result.dependentBilingualNamesById = {};
  for (const [id, bilingual] of Object.entries(bilingualDependents)) {
    if (!result.dependentsPendingMemberIds.includes(id) ||
      !result.dependentNamesById[id]) throw Error("Unreferenced dependent bilingual name");
    result.dependentBilingualNamesById[id] = validateBilingualFields(
      {name: bilingual}, {name: result.dependentNamesById[id]}
    ).name;
  }

  // Validate the per-component translations without inventing Gujarati spelling.
  function parseDependentBilingual(fieldName, componentNames) {
    const entries = raw[fieldName] || {};
    if (!entries || typeof entries !== "object" || Array.isArray(entries) ||
        Object.keys(entries).length > 30) throw Error(`Invalid ${fieldName}`);
    const output = {};
    for (const [id, bilingual] of Object.entries(entries)) {
      if (!result.dependentsPendingMemberIds.includes(id) || !componentNames[id])
        throw Error(`Unreferenced ${fieldName}`);
      output[id] = validateBilingualFields(
        {name: bilingual}, {name: componentNames[id]}
      ).name;
    }
    return output;
  }
  result.dependentBilingualGivenNamesById = parseDependentBilingual(
    "dependentBilingualGivenNamesById", result.dependentGivenNamesById
  );
  result.dependentBilingualSurnamesById = parseDependentBilingual(
    "dependentBilingualSurnamesById", result.dependentSurnamesById
  );

  const values = raw.otherValues || {};

  if (
    typeof values !== "object" ||
    Array.isArray(values) ||
    Object.keys(values).length >
      ALLOWED_CUSTOM.size
  ) {
    throw Error(
      "Invalid custom catalog selections"
    );
  }

  result.pendingCatalogOptions = {};

  for (
    const [key, item] of Object.entries(values)
  ) {
    if (
      !ALLOWED_CUSTOM.has(key) ||
      !item ||
      typeof item !== "object" ||
      Array.isArray(item)
    ) {
      throw Error(
        "Invalid custom catalog selection"
      );
    }

    result.pendingCatalogOptions[key] = {};

    for (
      const fieldName of [
        "originalText",
        "nameEn",
        "nameGu",
        "sourceLanguage",
        "scope"
      ]
    ) {
      const text = item[fieldName] ?? "";

      if (
        typeof text !== "string" ||
        text.length > 80
      ) {
        throw Error(
          "Invalid custom option"
        );
      }

      result.pendingCatalogOptions[key][fieldName] =
        text.trim();
    }

    if (
      result.pendingCatalogOptions[key]
        .originalText.length < 2
    ) {
      throw Error(
        "Invalid custom option"
      );
    }

    if (
      key === "cityVillage" &&
      !result.pendingCatalogOptions[key].scope
    ) {
      throw Error(
        "City/Village must have a Taluka"
      );
    }
  }

  // Older Android versions contain a combined motherName only. New versions
  // also send the exact given name and surname as separate private fields.
  if (result.motherGivenName && result.motherSurname &&
      result.motherName !== (result.motherGivenName.toLocaleLowerCase("en") ===
        result.motherSurname.toLocaleLowerCase("en") ||
        result.motherGivenName.toLocaleLowerCase("en").endsWith(
          ` ${result.motherSurname.toLocaleLowerCase("en")}`)
        ? result.motherGivenName : `${result.motherGivenName} ${result.motherSurname}`)) {
    throw Error("Mother given name and surname do not match the full name");
  }
  result.bilingualFields =
    validateBilingualFields(
      raw.bilingualFields,
      result
    );

  result.catalogIds = boundedMap(
    raw.selectedCatalogIds,
    "selectedCatalogIds",
    12,
    90
  );

  result.incomeDisclosureStatus =
    result.monthlyIncome ===
    "Do Not Want to Disclose"
      ? "undisclosed"
      : "disclosed";

  result.excludeFromLowIncomeMIS =
    result.incomeDisclosureStatus ===
    "undisclosed";

  result.isNRI = result.isNri;
  delete result.isNri;

  const photo = photoFromInput(raw.photoJpegBase64);
  if (raw.jobsPhotoDisclosureVersion === 1 && photo && require("./census_directory_policy").yes(result.lookingForJob)) {
    result.jobsRegistrationPhotoAuthorized = true;
  }
  if (raw.matrimonialPhotoDisclosureVersion === 1 && photo && result.showPhotoInMatrimonial === "Yes" && require("./census_directory_policy").yes(result.interestedInMarriage)) result.matrimonialRegistrationPhotoAuthorized = true;
  if (raw.bloodPhotoDisclosureVersion === 1 && photo && require("./census_directory_policy").yes(result.contactForBloodDonation)) result.bloodRegistrationPhotoAuthorized = true;
  return {member: result, photo};
}

/** Explicit opt-in for the strict field-wise V3 callable ONLY.
 * Never enable the older V2 endpoint in the live project.
 * Required app attestation, rate limit and transaction protections remain active.
 */
function productionV4ConfigAllows(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return project === "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_CENSUS_INTAKE_V4_PRODUCTION === "true" &&
    env.KMC_CENSUS_PRODUCTION_PROJECT_ID === project &&
    typeof env.KMC_CENSUS_RATE_SALT === "string" &&
    env.KMC_CENSUS_RATE_SALT.length >= 32;
}

function stagingConfigAllows(env) {
  const project =
    env.GCLOUD_PROJECT ||
    env.GOOGLE_CLOUD_PROJECT;

  return env.KMC_ENABLE_CENSUS_INTAKE_V2 === "true" &&
    !!project &&
    project !== "kutchmuslimcommunity-12f45" &&
    project ===
      env.KMC_CENSUS_STAGING_PROJECT_ID &&
    typeof env.KMC_CENSUS_RATE_SALT === "string" &&
    env.KMC_CENSUS_RATE_SALT.length >= 32;
}

/**
 * Kept for legacy submissions that were already pending
 * before automatic registration was introduced.
 */
function censusApprovalDecision({
  submission,
  claim,
  canonical,
  existingLegacyIds
}) {
  if (
    !submission ||
    submission.status !== "pendingReview" ||
    !submission.member ||
    !MEMBER_ID.test(
      submission.member.memberId
    )
  ) return "NOT_PENDING";

  if (
    claim ||
    canonical ||
    (existingLegacyIds || []).length > 0
  ) return "MEMBER_ID_CONFLICT";

  return "ALLOW";
}

module.exports = {
  expectedDependentGender,
  dependentGenderMismatch,
  validateCensusIntake,
  censusApprovalDecision,
  stagingConfigAllows,
  productionV4ConfigAllows,
  validDate,
  photoFromInput
};
