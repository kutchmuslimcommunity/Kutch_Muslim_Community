"use strict";

const { id } = require("./family_tree_policy");

/**
 * Relationships are keyed EXCLUSIVELY by the canonical 8-digit Member ID.
 * Names, surnames, photos and phonetic similarity are never lookup inputs.
 * This performs response-only canonicalization; no Firestore writes.
 */
function dependentIds(record, relation) {
  const dependents = Array.isArray(record?.familyDependents)
    ? record.familyDependents : [];
  return new Set(dependents
    .filter(item => typeof item?.relationship === "string" &&
      item.relationship.trim().toLowerCase() === relation.toLowerCase())
    .map(item => id(item?.memberId))
    .filter(Boolean));
}

function compatibleGender(record, expected) {
  return !record?.gender ||
    record.gender.trim().toLowerCase() === expected.toLowerCase();
}

function reconcileSpouseIds(records) {
  const resolved = new Map(records);
  const people = [...records.values()];
  for (const owner of people) {
    const ownerId = id(owner?.memberId);
    if (!ownerId) continue;
    let result = owner;
    for (const [role, gender, reverseField, reverseRole] of [
      ["wife", "Female", "husbandAadhaar", "Husband"],
      ["husband", "Male", "wifeAadhaar", "Wife"]
    ]) {
      const field = `${role}Aadhaar`;
      // A valid explicit ID is authoritative. Never override based on names
      // or a conflicting reverse claim. The graph may have multiple real IDs.
      if (id(result[field])) continue;

      const directIds = dependentIds(result, role);
      directIds.delete(ownerId);
      let target = "";
      if (directIds.size === 1) {
        const candidateId = [...directIds][0];
        if (compatibleGender(records.get(candidateId), gender)) target = candidateId;
      } else if (directIds.size === 0) {
        // Discover the same relationship from the other person's ID link.
        // Multiple distinct IDs are NOT duplicate identities.
        const matches = people.filter(candidate => {
          const candidateId = id(candidate?.memberId);
          if (!candidateId || candidateId === ownerId ||
              !compatibleGender(candidate, gender)) return false;
          return id(candidate[reverseField]) === ownerId ||
            dependentIds(candidate, reverseRole).has(ownerId);
        });
        if (matches.length === 1) target = matches[0].memberId;
      }
      if (target) result = { ...result, [field]: target };
    }
    resolved.set(ownerId, result);
  }
  return resolved;
}

/** Navigate parents of an ID-linked spouse to load in-law siblings. */
function spouseParentIds(root, records) {
  const spouseIds = new Set([
    root?.husbandAadhaar, root?.wifeAadhaar,
    ...(root?.familyDependents || [])
      .filter(x => x.relationship === "Husband" || x.relationship === "Wife")
      .map(x => x.memberId)
  ].filter(id));
  const result = new Set();
  for (const spouseId of spouseIds) {
    const spouse = records.get(spouseId);
    if (!spouse) continue;
    for (const parentId of [spouse.fatherAadhaar, spouse.motherAadhaar]) {
      if (id(parentId) && parentId !== root.memberId) result.add(parentId);
    }
  }
  return [...result].slice(0, 4);
}

module.exports = { spouseParentIds, reconcileSpouseIds };
