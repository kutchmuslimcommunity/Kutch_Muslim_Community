"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const P = require("./registration_family_lookup_policy");

const id = "31415926", relatedId = "27182818";
const base = {
  memberId: id, status: "approved", name: "First", surname: "Last", gender: "Male",
  accountActivated: false, phoneOwnershipVerified: false
};

test("correct project, flag and salt are required", () => {
  const options = {
    GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_CENSUS_PRODUCTION_PROJECT_ID: "kutchmuslimcommunity-12f45",
    KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1: "true",
    KMC_CENSUS_RATE_SALT: "z".repeat(32)
  };
  assert.equal(P.allowed(options), true);
  assert.equal(P.allowed({...options, KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1:"false"}), false);
  assert.equal(P.allowed({...options, KMC_CENSUS_RATE_SALT:"short"}), false);
  assert.equal(P.allowed({...options, GCLOUD_PROJECT:"another-project"}), false);
});

test("registered census-only member returns limited identity hint", () => {
  const actual = P.fromRegistered(id, base);
  assert.equal(actual.source, "census");
  assert.equal(actual.fullName, "First Last");
  assert.equal(actual.verifiedIdentity, false);
  assert.equal(actual.mobile, undefined);
  assert.equal(actual.uid, undefined);
  assert.equal(actual.dob, undefined);
  assert.equal(P.compatible(actual, "Husband"), true);
  assert.equal(P.compatible(actual, "Mother"), false);
});

test("activated member and exact Gujarati spellings survive V4 projection", () => {
  const enriched = P.fromRegistered(id, {...base,accountActivated:true,phoneOwnershipVerified:true}, {
    memberId:id, name:"First", surname:"Last", name_original:"First",
    name_english:"First", name_gujarati:"ફર્સ્ટ", name_sourceLanguage:"en",
    name_translationStatus:"manual", surname_original:"Last",
    surname_english:"Last", surname_gujarati:"લાસ્ટ", surname_sourceLanguage:"en"
  });
  assert.equal(enriched.verifiedIdentity, true);
  assert.equal(enriched.nameDraft.nameGu, "ફર્સ્ટ");
  assert.equal(enriched.surnameDraft.nameGu, "લાસ્ટ");
});

test("a referenced-only parent is a suggestion, not registration", () => {
  const parent = {
    memberId:relatedId, status:"approved", fatherAadhaar:id,
    fatherName:"Elder", fatherSurname:"Name", isFatherAlive:"No"
  };
  const result = P.fromFamilyReference(id,parent,null,"Father");
  assert.equal(result.source,"familyReference");
  assert.equal(result.verifiedIdentity,false);
  assert.equal(result.gender,"Male");
  assert.equal(result.lifeStatus,"deceased");
});

test("invalid and unapproved references do not leak names", () => {
  const data = {memberId:relatedId,status:"pending",fatherAadhaar:id,fatherName:"Hidden"};
  assert.equal(P.fromFamilyReference(id,data,null,"Father"),null);
  assert.equal(P.fromFamilyReference(id,{...data,status:"approved",fatherAadhaar:"00000000"},null,"Father"),null);
});

test("dependent-only references remain unverified", () => {
  const ref = P.fromDependentReference(id,{
    memberId:id,relationship:"Daughter",givenName:"First",surname:"Last"
  });
  assert.equal(ref.source,"familyReference");
  assert.equal(ref.gender,"Female");
  assert.equal(ref.verifiedIdentity,false);
});

test("contradictory third-party family references cannot silently autofill", () => {
  const reference = P.fromFamilyReference(id,{
    memberId:relatedId,status:"approved",fatherAadhaar:id,fatherName:"One",fatherSurname:"Name"
  },null,"Father");
  const conflicting = {...reference,givenName:"Other",fullName:"Other Name"};
  assert.equal(P.consolidate([reference,conflicting]).reason,"conflicting-references");
  assert.equal(P.consolidate([reference]).member.verifiedIdentity,false);
});

test("deceased and living family references conflict instead of overwriting", () => {
  const ref = {memberId:id,givenName:"First",surname:"Last",gender:"Male",lifeStatus:"deceased",
    nameDraft:{nameGu:""},surnameDraft:{nameGu:""}};
  assert.equal(P.consolidate([ref,{...ref,lifeStatus:"living"}]).reason,"conflicting-references");
});

test("bounded lookup budget limits requests", () => {
  let status = null;
  for (let i=0;i<10;i++) status=P.lookupBudgetDecision(status,1000+i);
  assert.equal(status.count,10);
  assert.equal(P.lookupBudgetDecision(status,1020),null);
  assert.equal(P.lookupBudgetDecision(status,901001).count,1);
});

test("8-digit ID validation and gender relation constants are stable", () => {
  assert.equal(P.MEMBER_ID.test("31415926"),true);
  assert.equal(P.MEMBER_ID.test("3141592"),false);
  assert.equal(P.RELATIONS.has("Husband"),true);
  assert.equal(P.RELATIONS.has("SpouseUnknown"),false);
});
