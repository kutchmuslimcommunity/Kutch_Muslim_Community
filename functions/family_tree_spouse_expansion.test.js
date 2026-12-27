"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { spouseParentIds, reconcileSpouseIds } = require("./family_tree_spouse_policy");
const { familyProjection } = require("./family_tree_policy");

const owner = {memberId: "31415926", name:"Person A", wifeName:"Old display"};
const partner = {memberId:"27182818", name:"Completely different name", gender:"Female",
  husbandAadhaar:"31415926"};
const dep = (memberId, relationship) => ({memberId, relationship});
const reconcile = (...items) => reconcileSpouseIds(new Map(items.map(p=>[p.memberId,p])));

test("reciprocal spouse Member ID works even when names and surnames differ", () => {
  const result = reconcile(owner, partner);
  assert.equal(result.get(owner.memberId).wifeAadhaar, partner.memberId);
  assert.equal(owner.wifeAadhaar, undefined);
});

test("dependent spouse ID takes priority without name comparison", () => {
  const a = {...owner, familyDependents:[dep(partner.memberId,"Wife")]};
  const result = reconcile(a, {...partner, husbandAadhaar:""});
  assert.equal(result.get(a.memberId).wifeAadhaar, partner.memberId);
});

test("reverse spouse dependent ID links without name comparison", () => {
  const result = reconcile(owner, {...partner, husbandAadhaar:"",
    familyDependents:[dep(owner.memberId,"Husband")]});
  assert.equal(result.get(owner.memberId).wifeAadhaar, partner.memberId);
});

test("different Members with same names never merge without Member ID edges", () => {
  const result = reconcile(owner, {...partner, name:owner.name, husbandAadhaar:""});
  assert.equal(result.get(owner.memberId).wifeAadhaar, undefined);
});

test("no identity is fabricated when only a spouse name exists", () => {
  assert.equal(reconcile(owner).get(owner.memberId).wifeAadhaar, undefined);
});

test("ambiguous distinct reciprocal spouse IDs do not select one", () => {
  const result = reconcile(owner, partner, {...partner, memberId:"47654321"});
  assert.equal(result.get(owner.memberId).wifeAadhaar, undefined);
});

test("two conflicting dependent wife IDs are not guessed", () => {
  const a = {...owner, familyDependents:[dep("27182818","Wife"),dep("47654321","Wife")]};
  assert.equal(reconcile(a, partner).get(owner.memberId).wifeAadhaar, undefined);
});

test("registered contradictory gender blocks reciprocal match", () => {
  const result = reconcile(owner, {...partner, gender:"Male"});
  assert.equal(result.get(owner.memberId).wifeAadhaar, undefined);
});

test("direct dependent spouse conflicting gender is not assigned", () => {
  const a = {...owner, familyDependents:[dep(partner.memberId,"Wife")]};
  const result = reconcile(a, {...partner, gender:"Male"});
  assert.equal(result.get(owner.memberId).wifeAadhaar, undefined);
});

test("authoritative valid spouse ID never overwritten", () => {
  const a = {...owner, wifeAadhaar:"47654321"};
  assert.equal(reconcile(a, partner).get(a.memberId).wifeAadhaar,"47654321");
});

test("spouse parents discovered via explicit Member ID", () => {
  const root = {...owner, wifeAadhaar:"27182818"};
  const records = new Map([[partner.memberId,{...partner,
    fatherAadhaar:"87654321",motherAadhaar:"76543210"}]]);
  assert.deepEqual(spouseParentIds(root, records), ["87654321", "76543210"]);
});

test("spouse parents discovered by dependent ID", () => {
  const root = {...owner, familyDependents:[dep("27182818","Wife")]};
  const records = new Map([[partner.memberId,{...partner, fatherAadhaar:"87654321"}]]);
  assert.deepEqual(spouseParentIds(root,records), ["87654321"]);
});

test("never links in-laws when spouse ID is absent", () => {
  assert.deepEqual(spouseParentIds(owner,new Map()),[]);
});

test("privacy-filtered output still uses IDs and excludes phone and DOB", () => {
  const a = {memberId:owner.memberId, name:owner.name, gender:"Male", status:"approved",
    mobile:"9876543299", wifeName:"Old display"};
  const b = {...partner,status:"approved",dob:"2000-01-01"};
  const out = reconcile(familyProjection(a,true),familyProjection(b,false));
  assert.equal(out.get(a.memberId).wifeAadhaar,b.memberId);
  assert.equal(out.get(a.memberId).mobile,undefined);
  assert.equal(out.get(b.memberId).dob,undefined);
});

test("dependent-only spouse and son keep both Member IDs", () => {
  const a = {memberId:owner.memberId,name:owner.name,gender:"Male",status:"approved",
    dependentsPendingMemberIds:["27182818","16180339"],
    dependentRelationsById:{"27182818":"Wife","16180339":"Son"}};
  const b = {...partner,status:"approved"};
  const out = reconcile(familyProjection(a,true),familyProjection(b,false));
  assert.equal(out.get(a.memberId).wifeAadhaar,"27182818");
  assert.deepEqual(out.get(a.memberId).familyDependents.map(x=>x.memberId),["27182818","16180339"]);
});
