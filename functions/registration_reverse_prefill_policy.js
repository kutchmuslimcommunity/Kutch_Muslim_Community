"use strict";

// Another person's census entry is evidence of what they entered, not proof
// of this registrant's identity, marital status, or parentage.
const { clean } = require("./registration_family_lookup_policy");
const MEMBER_ID = /^[0-9]{8}$/;
const norm = value => clean(value, 100).toLocaleLowerCase("en").replace(/\s+/g, " ");
const validId = value => typeof value === "string" && MEMBER_ID.test(value);
const visible = owner => owner &&
  (owner.status === "approved" || (owner.accountActivated === true && owner.phoneOwnershipVerified === true)) &&
  owner.disabled !== true && owner.deleted !== true &&
  owner.familyTreeSharingConsent !== "No" &&
  owner.familyTreeVisibility !== false &&
  owner.directoryPermissionConfirmed !== false;

function matchPerson(ref, typedGiven, typedSurname) {
  const names = [ref.givenName, ref.givenDraft?.nameEn, ref.givenDraft?.nameGu]
    .map(norm).filter(Boolean);
  const surnames = [ref.surname, ref.surnameDraft?.nameEn, ref.surnameDraft?.nameGu]
    .map(norm).filter(Boolean);
  return !!norm(typedGiven) && names.includes(norm(typedGiven)) &&
    (!norm(ref.surname) || (!!norm(typedSurname) && surnames.includes(norm(typedSurname))));
}

function bilingual(owner, key, original) {
  const draft = owner?.bilingualFields?.[key];
  if (draft?.originalText === original) {
    return {originalText: original,
      nameEn: clean(draft.nameEn), nameGu: clean(draft.nameGu)};
  }
  // V4 stores translations in separate named Firestore fields.
  if (owner?.[`${key}_original`] === original) {
    return {originalText: original, nameEn: clean(owner[`${key}_english`]),
      nameGu: clean(owner[`${key}_gujarati`])};
  }
  return null;
}

function fromOwner(owner, targetId, role) {
  if (!visible(owner) || !validId(owner.memberId) || owner.memberId === targetId) return null;
  const specs = {
    father: ["fatherAadhaar", "fatherName", "fatherSurname", "Male", null],
    mother: ["motherAadhaar", "motherGivenName", "motherSurname", "Female", null],
    husband: ["husbandAadhaar", "husbandName", "husbandSurname", "Male", "Wife"],
    wife: ["wifeAadhaar", "wifeName", "wifeSurname", "Female", "Husband"]
  };
  const spec = specs[role];
  if (!spec || owner[spec[0]] !== targetId) return null;
  const givenName = clean(owner[spec[1]] || (role === "mother" ? owner.motherName : ""));
  if (!givenName) return null;
  const suggestion = spec[4] && clean(owner.name) ? {
    relation: spec[4], memberId: owner.memberId,
    givenName: clean(owner.name), surname: clean(owner.surname),
    source: "reverseFamilyReference", verified: false,
    givenDraft: bilingual(owner, "name", clean(owner.name)),
    surnameDraft: bilingual(owner, "surname", clean(owner.surname))
  } : null;
  return { givenName, surname: clean(owner[spec[2]]), gender: spec[3],
    maritalStatus: suggestion ? "Married" : null, suggestion,
    givenDraft: bilingual(owner, spec[1], givenName),
    surnameDraft: bilingual(owner, spec[2], clean(owner[spec[2]])) };
}

function fromDependent(owner, dependent, targetId) {
  if (!visible(owner) || !validId(owner.memberId) || owner.memberId === targetId ||
      dependent?.memberId !== targetId) return null;
  const relation = dependent.relationship;
  const gender = ({ Son: "Male", Daughter: "Female", Husband: "Male", Wife: "Female",
    Mother: "Female", Father: "Male" })[relation];
  if (!gender || !clean(dependent.givenName)) return null;
  let suggestion = null;
  if (relation === "Son" || relation === "Daughter") {
    const ownerRole = owner.gender === "Male" ? "Father" : owner.gender === "Female" ? "Mother" : null;
    if (ownerRole) suggestion = { relation: ownerRole, memberId: owner.memberId,
      givenName: clean(owner.name), surname: clean(owner.surname), source: "reverseDependentReference",
      verified: false };
  } else if (relation === "Husband" || relation === "Wife") {
    suggestion = { relation: relation === "Wife" ? "Husband" : "Wife", memberId: owner.memberId,
      givenName: clean(owner.name), surname: clean(owner.surname), source: "reverseDependentReference",
      verified: false };
  }
  return { givenName: clean(dependent.givenName), surname: clean(dependent.surname), gender,
    maritalStatus: relation === "Husband" || relation === "Wife" ? "Married" : null,
    suggestion: suggestion?.givenName ? suggestion : null,
    givenDraft: bilingual(dependent, "givenName", clean(dependent.givenName)),
    surnameDraft: bilingual(dependent, "surname", clean(dependent.surname)) };
}

function reconcile(candidates, typedGiven, typedSurname) {
  const matched = candidates.filter(ref => matchPerson(ref, typedGiven, typedSurname));
  if (!matched.length) return { found: false, reason: "no-matching-reference" };
  // Do not silently ignore a contradictory record that refers to the same ID.
  if (candidates.some(x =>
    (norm(x.givenName) && norm(x.givenName) !== norm(matched[0].givenName)) ||
    (norm(x.surname) && norm(matched[0].surname) &&
      norm(x.surname) !== norm(matched[0].surname)) ||
    (x.gender && matched[0].gender && x.gender !== matched[0].gender))) {
    return { found: false, reason: "conflicting-references" };
  }
  const genderSet = new Set(matched.map(x => x.gender).filter(Boolean));
  const names = new Set(matched.map(x => norm(x.givenName)));
  const surnames = new Set(matched.map(x => norm(x.surname)).filter(Boolean));
  if (genderSet.size !== 1 || names.size !== 1 || surnames.size > 1) {
    return { found: false, reason: "conflicting-references" };
  }
  const relationshipByType = new Map();
  for (const candidate of matched) {
    const s = candidate.suggestion;
    if (!s || !validId(s.memberId)) continue;
    const prior = relationshipByType.get(s.relation);
    if (prior && (prior.memberId !== s.memberId || norm(prior.givenName) !== norm(s.givenName))) {
      return { found: false, reason: "conflicting-references" };
    }
    relationshipByType.set(s.relation, s);
  }
  const suggestions = [...relationshipByType.values()];
  // These are unverified, editable hints. Do not return phone, DOB, Aadhaar or UID.
  return { found: true, verified: false, source: "familyReference", gender: [...genderSet][0],
    maritalStatus: matched.some(x => x.maritalStatus === "Married") ? "Married" : null,
    suggestions,
    givenDraft: matched.find(x => x.givenDraft)?.givenDraft || null,
    surnameDraft: matched.find(x => x.surnameDraft)?.surnameDraft || null };
}

module.exports = { validId, visible, fromOwner, fromDependent, reconcile };
