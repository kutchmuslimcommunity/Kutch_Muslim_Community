
"use strict";

const TYPES = new Set(["blood", "career", "matrimonial"]);
const MEMBER_ID = /^[0-9]{8}$/;
const DISCOVERY_ID = /^[a-f0-9]{24}$/;
const PHONE = /^[6-9][0-9]{9}$/;
const BLOOD = /^(?:A|B|AB|O)[+-]$/;

const yes = value =>
  value === true ||
  ["yes", "true", "હા"].includes(
    String(value ?? "").trim().toLowerCase()
  );

const clean = (value, max = 100) =>
  typeof value === "string"
    ? value.replace(/[\u0000-\u001f\u007f]/g, "")
        .trim().slice(0, max)
    : "";

function years(dob, now = new Date()) {
  const match =
    /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(dob ?? "");

  if (!match) return null;

  const day = Number(match[1]);
  const month = Number(match[2]);
  const year = Number(match[3]);

  const date = new Date(Date.UTC(year, month - 1, day));

  if (
    year < 1900 ||
    date.getUTCDate() !== day ||
    date.getUTCMonth() !== month - 1 ||
    date.getUTCFullYear() !== year
  ) return null;

  const india = new Date(
    now.getTime() + 330 * 60 * 1000
  );

  const age = india.getUTCFullYear() - year -
    Number(
      india.getUTCMonth() + 1 < month ||
      (
        india.getUTCMonth() + 1 === month &&
        india.getUTCDate() < day
      )
    );

  return age >= 0 && age <= 125 ? age : null;
}

function approvedCensusRecord(member) {
  return !!member &&
    member.status === "approved" &&
    member.directoryPermissionConfirmed === true &&
    member.disabled !== true &&
    member.suspended !== true &&
    member.deleted !== true &&
    member.isDeleted !== true &&
    member.isAlive !== false &&
    !["no", "deceased", "false"].includes(
      clean(member.isAlive).toLowerCase()
    ) &&
    !["blocked", "deleted", "suspended"].includes(
      clean(member.accountStatus).toLowerCase()
    ) &&
    MEMBER_ID.test(member.memberId || "") &&
    DISCOVERY_ID.test(member.discoveryId || "") &&
    member.memberId !== "10527658" &&
    clean(member.name).length > 0 &&
    PHONE.test(member.mobile || "");
}

function censusDiscovery(
  member,
  type,
  now = new Date()
) {
  if (
    !TYPES.has(type) ||
    !approvedCensusRecord(member)
  ) return null;

  const age = years(member.dob, now);

  if (age === null || age < 18) return null;

  if (
    type === "blood" &&
    (
      age > 65 ||
      member.directoryOptOut === true || member.bloodDonorListingConsent === "No" ||
      !require("./member_lifecycle_policy").isUsableMemberAccount(member) ||
      !yes(member.contactForBloodDonation) ||
      !BLOOD.test(member.bloodGroup || "")
    )
  ) return null;

  if (
    type === "career" &&
    (!yes(member.lookingForJob) || member.directoryOptOut === true)
  ) return null;

  if (
    type === "matrimonial" &&
    !yes(member.interestedInMarriage)
  ) return null;

  const common = {
    id: `${type}_${member.discoveryId}`,
    uid: `census_${member.discoveryId}`,
    sourceMemberId: member.memberId,
    type,
    name: clean(member.name, 80),
    surname: clean(member.surname, 80),
    age,
    gender: clean(member.gender, 20),
    samaj: clean(member.samaj),
    taluka: clean(member.taluka),
    cityVillage: clean(member.cityVillage),
    phone: member.mobile,
    verified: false,
    source: "census"
  };

  if (type === "blood") {
    return {
      ...common,
      category: "blood",
      status: "Approved",
      bloodGroup: member.bloodGroup
    };
  }

  if (type === "career") {
    const occupation = clean(
      member.occupation,
      120
    );

    return {
      ...common,
      jobTitle:
        occupation.toLowerCase() === "unemployed"
          ? "Job Seeker"
          : occupation || "Job Seeker",
      education: clean(member.education),
      occupation
    };
  }

  return {
    ...common,
    maritalStatus: clean(
      member.maritalStatus,
      50
    ),
    education: clean(member.education),
    occupation: clean(member.occupation, 120),
    photosConsented: false
  };
}

function parseDirectoryRequest(input) {
  if (
    !input ||
    typeof input !== "object" ||
    Array.isArray(input) ||
    Object.keys(input).some(
      x => ![
        "type", "category", "cursor",
        "limit", "bloodGroup", "taluka", "cityVillage", "bloodFacetsOnly"
      ].includes(x)
    )
  ) return null;

  const type = input.type || input.category;

  if (
    !TYPES.has(type) ||
    (
      input.type &&
      input.category &&
      input.type !== input.category
    )
  ) return null;

  const limit = input.limit === undefined
    ? 15
    : input.limit;

  const cursor = input.cursor ?? "";

  if (
    !Number.isSafeInteger(limit) ||
    limit < 1 ||
    limit > 25 ||
    typeof cursor !== "string" ||
    (
      cursor &&
      !new RegExp(
        `^${type}_[a-f0-9]{24}$`
      ).test(cursor)
    )
  ) return null;

  const bloodGroup = input.bloodGroup ?? "";
  const taluka = input.taluka ?? "";
  const cityVillage = input.cityVillage ?? "";
  const bloodFacetsOnly = input.bloodFacetsOnly ?? false;
  if (typeof cityVillage !== "string" || cityVillage.length > 100 || /[\u0000-\u001f\u007f]/.test(cityVillage) ||
      typeof bloodFacetsOnly !== "boolean" ||
      ((cityVillage || bloodFacetsOnly) && type !== "blood") ||
      (bloodFacetsOnly && (bloodGroup || taluka || cityVillage))) return null;

  if (
    (
      bloodGroup &&
      (
        !BLOOD.test(bloodGroup) ||
        type !== "blood"
      )
    ) ||
    typeof taluka !== "string" ||
    taluka.length > 100 ||
    /[\u0000-\u001f]/.test(taluka) ||
    (
      taluka &&
      type !== "blood"
    )
  ) return null;

  return {
    type,
    limit,
    cursor,
    bloodGroup,
    taluka,
    ...(type === "blood" ? {cityVillage, bloodFacetsOnly} : {})
  };
}

function directoryOutput(record) {
  if (
    !record ||
    !TYPES.has(record.type) ||
    !MEMBER_ID.test(
      record.sourceMemberId || ""
    ) ||
    !DISCOVERY_ID.test(
      record.uid?.slice(7) || ""
    )
  ) return null;

  // Aadhaar-derived Member ID stays on the server.
  const {
    sourceMemberId,
    ...safe
  } = record;

  return safe;
}

module.exports = {
  censusDiscovery,
  parseDirectoryRequest,
  directoryOutput,
  approvedCensusRecord,
  years,
  yes
};
