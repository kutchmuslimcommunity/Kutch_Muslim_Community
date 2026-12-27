"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { familyProjection, safeRelationIds } = require("./family_tree_policy");

const source = {
  memberId: "31415926", name: "Parent A", surname: "Example", status: "approved",
  mobile: "9999999999", dependentsPendingMemberIds: ["27182818", "16180339"],
  dependentRelationsById: {"27182818":"Wife", "16180339":"Son"},
  dependentGivenNamesById: {"27182818":"Partner B", "16180339":"Child C"},
  dependentSurnamesById: {"27182818":"Example", "16180339":"Example"},
  dependentBilingualGivenNamesById: {
    "16180339": {nameEn: "Child C", nameGu: "બાળક"}
  },
  dependentBilingualSurnamesById: {
    "16180339": {nameEn: "Example", nameGu: "ઉદાહરણ"}
  }
};
test("projects Son and Wife from submitted dependents without member activation", () => {
  const value = familyProjection(source, true);
  assert.deepEqual(value.familyDependents.map(x => [x.memberId, x.relationship]),
    [["27182818", "Wife"], ["16180339", "Son"]]);
  assert.equal(value.familyDependents[1].nameGu, "બાળક ઉદાહરણ");
  assert.equal(value.familyDependents[1].verifiedIdentity, false);
  assert.deepEqual(safeRelationIds(source).sort(), ["27182818", "16180339"].sort());
});
test("does not expose private details through family projection", () => {
  const value = familyProjection(source, true);
  assert.equal(value.mobile, undefined);
  assert.equal(value.familyDependents[0].mobile, undefined);
  assert.equal(value.familyDependents[0].dob, undefined);
  assert.equal(value.familyDependents[0].phone, undefined);
});
test("respects explicit family-sharing opt out", () => {
  assert.equal(familyProjection({...source, familyTreeSharingConsent: "No"}, false), null);
});
test("ignores unknown and unrelated dependent IDs", () => {
  const value = familyProjection({
    ...source, dependentsPendingMemberIds: ["31415926", "12344321", "16180339"],
    dependentRelationsById: {"12344321": "Other Family Member", "16180339": "Son"}
  }, true);
  assert.deepEqual(value.familyDependents.map(x => x.memberId), ["16180339"]);
});
