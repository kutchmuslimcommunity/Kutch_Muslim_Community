
"use strict";

const {
  validateBilingualFields
} = require("./bilingual_translation_policy");

const MEMBER_ID = /^[0-9]{8}$/;

const ID_FIELDS = [
  "fatherAadhaar",
  "motherAadhaar",
  "husbandAadhaar",
  "wifeAadhaar"
];

const LIST_FIELDS = [
  "children",
  "siblings",
  "dependentsPendingMemberIds"
];

const NAME_FIELDS = [
  "fatherName",
  "motherName", "motherGivenName",
  "husbandName",
  "wifeName",
  "fatherSurname", "motherSurname", "husbandSurname", "wifeSurname"
];

const MAX_RECORDS = 128;

// Founder Member ID is valid in Family Tree.
function id(raw) {
  return typeof raw === "string" &&
    MEMBER_ID.test(raw)
      ? raw
      : "";
}

function text(
  raw,
  max = 80
) {
  return typeof raw === "string"
    ? raw.replace(
        /[\u0000-\u001f]/g,
        ""
      ).trim().slice(0, max)
    : "";
}

function safeRelationIds(profile) {
  const ids = new Set();

  for (const field of ID_FIELDS) {
    const memberId = id(
      profile?.[field]
    );

    if (memberId) {
      ids.add(memberId);
    }
  }

  for (const field of LIST_FIELDS) {
    if (
      !Array.isArray(profile?.[field])
    ) continue;

    for (
      const value of
      profile[field].slice(0, 40)
    ) {
      const memberId = id(value);

      if (memberId) {
        ids.add(memberId);
      }
    }
  }

  return [...ids];
}

function familyVisibility(
  profile,
  isSelf = false
) {
  if (
    !profile ||
    !id(profile.memberId) ||
    profile.deleted === true ||
    profile.isDeleted === true ||
    profile.disabled === true ||
    profile.suspended === true ||
    profile.status === "suspended" ||
    profile.accountStatus === "suspended" ||
    profile.familyTreeSharingConsent === "No" ||
    profile.familyTreeVisibility === false ||
    profile.directoryPermissionConfirmed === false ||
    profile.status === "pendingReview"
  ) {
    return false;
  }

  // Account activation is not required
  // for a registered family relationship.
  return isSelf ||
    profile.status === undefined ||
    profile.status === "approved" ||
    profile.status === "active" ||
    profile.accountStatus === "censusOnly" ||
    profile.accountStatus === "active";
}

function familyProjection(
  profile,
  isSelf = false
) {
  if (
    !familyVisibility(
      profile,
      isSelf
    )
  ) return null;

  const out = {
    memberId: profile.memberId,
    name: text(profile.name),
    surname: text(profile.surname),
    gender: text(
      profile.gender,
      20
    )
  };

  const bilingual = {};

  for (const key of ["name", "surname", "husbandName", "wifeName"]) {
    if (profile.bilingualFields?.[key] !== undefined) {
      bilingual[key] = profile.bilingualFields[key];
    }
  }

  try {
    out.bilingualFields =
      validateBilingualFields(
        bilingual,
        profile
      );
  } catch (_) {
    out.bilingualFields = {};
  }

  for (const key of ID_FIELDS) {
    out[key] = id(
      profile[key]
    );
  }

  for (const key of NAME_FIELDS) {
    out[key] = text(profile[key]);
  }

  // V4 field-wise records use flattened bilingual columns. Project only the
  // spouse's given-name variants needed to resolve a confirmed Member-ID edge.
  for (const key of ["husbandName", "wifeName"]) {
    for (const suffix of ["original", "english", "gujarati"]) {
      const field = `${key}_${suffix}`;
      if (profile[field]) out[field] = text(profile[field]);
    }
  }

  for (const key of LIST_FIELDS) {
    out[key] =
      Array.isArray(profile[key])
        ? [
            ...new Set(
              profile[key]
                .slice(0, 40)
                .map(id)
                .filter(Boolean)
            )
          ]
        : [];
  }

  // Dependents are stored separately from the explicit children array.
  // Project only named family relationships; no phone or private details.
  // A reference is NOT a verified membership or biological relationship.
  const roles = new Set([
    "Father", "Mother", "Husband", "Wife", "Son", "Daughter",
    "Brother", "Sister", "Grandfather", "Grandmother"
  ]);
  const rawIds = Array.isArray(profile.dependentsPendingMemberIds)
    ? profile.dependentsPendingMemberIds.slice(0, 40) : [];
  out.familyDependents = [...new Set(rawIds.map(id).filter(Boolean))]
    .flatMap(memberId => {
      if (memberId === out.memberId) return [];
      const relationship = text(profile.dependentRelationsById?.[memberId], 40);
      if (!roles.has(relationship)) return [];
      const givenName = text(profile.dependentGivenNamesById?.[memberId] ||
        profile.dependentNamesById?.[memberId]);
      const surname = text(profile.dependentSurnamesById?.[memberId]);
      const givenDraft = profile.dependentBilingualGivenNamesById?.[memberId] ||
        profile.dependentBilingualNamesById?.[memberId];
      const surnameDraft = profile.dependentBilingualSurnamesById?.[memberId];
      const translated = (draft, key) => text(draft?.[key], 80);
      const nameEn = [translated(givenDraft, "nameEn"),
        translated(surnameDraft, "nameEn")].filter(Boolean).join(" ");
      const nameGu = [translated(givenDraft, "nameGu"),
        translated(surnameDraft, "nameGu")].filter(Boolean).join(" ");
      return [{
        memberId, relationship, givenName, surname,
        nameEn, nameGu, verifiedIdentity: false
      }];
    });

  // No phone, date of birth, address,
  // income or private document is returned.
  return out;
}

function familyStagingAllowed(env) {
  const project =
    env.GCLOUD_PROJECT ||
    env.GOOGLE_CLOUD_PROJECT;

  return !!project &&
    env.KMC_ENABLE_FAMILY_TREE_V2 ===
      "true" &&
    env.KMC_FAMILY_STAGING_PROJECT_ID ===
      project;
}

module.exports = {
  id,
  safeRelationIds,
  familyVisibility,
  familyProjection,
  familyStagingAllowed,
  MAX_RECORDS
};
