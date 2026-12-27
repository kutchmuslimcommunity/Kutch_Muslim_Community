"use strict";

const {id, safeRelationIds, familyProjection, MAX_RECORDS} = require("./family_tree_policy");
const {reconcileSpouseIds} = require("./family_tree_spouse_policy");

/**
 * V28 bounded multi-pass connected-family discovery.
 * All identities are exact 8-digit Member IDs. Reverse lookups must be
 * indexed, not collection scans. Nothing is written back to census data.
 * Privacy-rejected records are never traversed through to other branches.
 */
async function discoverFamilyComponent({root, findRelative, reverseConnections}, options = {}) {
  const limit = Math.min(MAX_RECORDS, Math.max(1, options.maxRecords || MAX_RECORDS));
  const reverseBudget = Math.max(0, Math.min(36, options.reverseBudget ?? 36));
  const maxIds = Math.max(limit, Math.min(512, options.maxIds || 320));
  // A long ancestor-only chain may expose just one additional ID each pass.
  const maxRounds = Math.min(256, limit * 2);
  const batchSize = 12;
  const rootProjection = familyProjection(root, true);
  if (!rootProjection) return null;

  const records = new Map([[rootProjection.memberId, rootProjection]]);
  const fetched = new Set([rootProjection.memberId]);
  const searchedReverse = new Set();
  const pending = new Set();
  const reverseQueue = new Set();
  let truncated = false;

  function enqueue(rawId, reverse = false) {
    const key = id(rawId);
    if (!key || key === rootProjection.memberId && !reverse) return;
    if (reverse) {
      if (!searchedReverse.has(key)) reverseQueue.add(key);
    } else if (!fetched.has(key)) {
      if (pending.size + fetched.size < maxIds) pending.add(key);
      else truncated = true;
    }
  }

  function addRelations(person) {
    for (const relativeId of safeRelationIds(person)) enqueue(relativeId);
    // A reciprocal spouse can be found after both records have been loaded.
    const resolved = reconcileSpouseIds(records);
    const canonical = resolved.get(person.memberId) || person;
    for (const relativeId of [canonical.husbandAadhaar, canonical.wifeAadhaar]) enqueue(relativeId);
  }

  addRelations(rootProjection);
  enqueue(rootProjection.memberId, true);
  for (const ref of [rootProjection.fatherAadhaar, rootProjection.motherAadhaar]) {
    enqueue(ref, true);
  }

  for (let round = 0; round < maxRounds; round++) {
    const ids = [...pending].slice(0, Math.min(batchSize, limit - records.size));
    for (const key of ids) { pending.delete(key); fetched.add(key); }
    if (ids.length) {
      const sources = await Promise.all(ids.map(findRelative));
      for (let n = 0; n < ids.length; n++) {
        // Never let an incorrectly indexed or ambiguous source impersonate the target ID.
        if (id(sources[n]?.memberId) !== ids[n]) continue;
        if (sources[n]?.__familyDependentsTruncated ||
            (sources[n]?.dependentsPendingMemberIds?.length || 0) > 40) truncated = true;
        const person = familyProjection(sources[n], false);
        if (!person) continue;
        records.set(person.memberId, person);
        addRelations(person);
        enqueue(person.memberId, true);
        for (const parent of [person.fatherAadhaar, person.motherAadhaar]) enqueue(parent, true);
      }
    }

    const remainingReverse = reverseBudget - searchedReverse.size;
    const reverseKeys = [...reverseQueue].slice(0, Math.min(4, remainingReverse));
    for (const key of reverseKeys) { reverseQueue.delete(key); searchedReverse.add(key); }
    if (reverseKeys.length) {
      const groups = await Promise.all(reverseKeys.map(reverseConnections));
      for (const group of groups) {
        if (group?.incomplete) truncated = true;
        const relatives = Array.isArray(group) ? group : group?.ids || [];
        for (const item of relatives) enqueue(typeof item === "string" ? item : item?.memberId);
      }
    }

    // Newly loaded reciprocal relationships can discover spouse parents and in-laws.
    const resolved = reconcileSpouseIds(records);
    for (const person of resolved.values()) {
      for (const field of ["wifeAadhaar", "husbandAadhaar"]) {
        const partnerId = id(person[field]);
        if (partnerId) enqueue(partnerId);
      }
    }

    if (records.size >= limit) {
      if (pending.size || reverseQueue.size) truncated = true;
      break;
    }
    if (!pending.size && (!reverseQueue.size || searchedReverse.size >= reverseBudget)) break;
  }

  if (pending.size || reverseQueue.size) truncated = true;
  // If we exhausted reverse-scanning allowance, completeness is not guaranteed.
  if (searchedReverse.size >= reverseBudget && reverseBudget > 0 && records.size > 1) {
    truncated = true;
  }

  return {
    selfMemberId: rootProjection.memberId,
    records: [...reconcileSpouseIds(records).values()],
    truncated,
    privacyLimited: true
  };
}

module.exports = {discoverFamilyComponent};
