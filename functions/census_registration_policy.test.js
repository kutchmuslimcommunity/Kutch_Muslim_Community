"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const { validateCensusIntake, censusApprovalDecision, stagingConfigAllows, validDate, photoFromInput,
  expectedDependentGender, dependentGenderMismatch } = require("./census_registration_policy");

const base = {
  memberId: "12345678", name: "Example", surname: "Member", dob: "12/05/1995",
  mobile: "9876543210", gender: "Female", bloodGroup: "O+", maritalStatus: "Single",
  hasDisability: "No", disabilityType: "", disabilityPercentage: "",
  contactForBloodDonation: "No", interestedInMarriage: "No", showPhotoInMatrimonial: "No",
  fatherName: "", fatherSurname: "", fatherAadhaar: "", fatherMobile: "", isFatherAlive: "Yes",
  motherName: "", motherAadhaar: "", isMotherAlive: "Yes", husbandName: "",
  husbandSurname: "", husbandAadhaar: "", wifeName: "", wifeSurname: "", wifeAadhaar: "", brotherName: "", brotherMobile: "",
  taluka: "Bhuj", cityVillage: "Madhapar", samaj: "Saiyad", education: "B.A.",
  islamicQualification: "No", occupation: "Student", lookingForJob: "No",
  monthlyIncome: "Do Not Want to Disclose", isNri: "No", dependentIds: [],
  dependentNamesById: {}, dependentRelationsById: {}, dependentBilingualNamesById: {},
  otherValues: {}, selectedCatalogIds: {}, directoryPermissionConfirmed: true
};
const input = overrides => ({...base, ...overrides});
const validate = v => validateCensusIntake(input(v), new Date("2026-11-12T10:00:00Z"));

test("accepts basic census data without passwords, user UIDs or roles", () => {
  const {member, photo} = validate({});
  assert.equal(member.memberId, "12345678");
  assert.equal(member.mobile, "9876543210");
  assert.equal(member.incomeDisclosureStatus, "undisclosed");
  assert.equal(member.excludeFromLowIncomeMIS, true);
  assert.equal(member.role, undefined);
  assert.equal(member.accountActivated, undefined);
  assert.equal(photo, null);
});
test("rejects forged activation, UID, role, and password fields", () => {
  for (const field of ["accountActivated", "role", "uid", "password", "isAdmin", "status"]) {
    assert.throws(() => validate({[field]: field === "role" ? "admin" : true}), /Unexpected/);
  }
});
test("rejects founder Member ID, malformed ID and mobile", () => {
  for (const memberId of ["10527658", "012345678", "12345", "abcd5678"]) {
    assert.throws(() => validate({memberId}), /Member ID/);
  }
  for (const mobile of ["1234567890", "987654321", "+919876543210"]) {
    assert.throws(() => validate({mobile}), /mobile/);
  }
});
test("strict date validation and future DOB", () => {
  for (const date of ["31/02/2002", "01/01/2099", "0/1/2000", "10/13/1990"]) {
    assert.equal(validDate(date, new Date("2026-11-12T10:00:00Z")), false);
    assert.throws(() => validate({dob: date}), /date of birth/);
  }
  assert.equal(validDate("29/02/2000", new Date("2026-11-12T10:00:00Z")), true);
});
test("rejects self parenting or duplicate family member ID", () => {
  assert.throws(() => validate({fatherAadhaar: base.memberId}), /Duplicate family/);
  assert.throws(() => validate({fatherAadhaar: "22345678", motherAadhaar: "22345678"}), /Duplicate family/);
});
test("rejects invalid or duplicated dependents", () => {
  assert.throws(() => validate({dependentIds: ["22345678", "22345678"]}), /Duplicate dependents/);
  assert.throws(() => validate({dependentIds: [base.memberId]}), /Invalid dependent/);
  assert.throws(() => validate({dependentNamesById: {"22345678":"A"}}), /Unreferenced dependent/);
});
test("allows only recognized custom catalog fields pending review", () => {
  const otherValues = {cityVillage: {
    originalText: "New Village", nameEn: "New Village", nameGu: "નવું ગામ",
    sourceLanguage: "en", scope: "Bhuj"}};
  assert.equal(validate({otherValues}).member.pendingCatalogOptions.cityVillage.scope, "Bhuj");
  assert.throws(() => validate({otherValues: {adminRole: {originalText: "Owner"}}}), /Invalid custom/);
});
test("rejects oversized, fake or malformed JPEG photos", () => {
  assert.throws(() => photoFromInput(Buffer.from("hello").toString("base64")), /Invalid JPEG/);
  assert.throws(() => photoFromInput("x".repeat(360000)), /size limit/);
  const tiny = Buffer.from([0xff,0xd8,0x00,0xff,0xd9]);
  assert.deepEqual(photoFromInput(tiny.toString("base64")), tiny);
});
test("review permits unique pending intake; refuses conflicts", () => {
  const submission = {status:"pendingReview",member:{memberId:base.memberId}};
  const choose = extras => censusApprovalDecision({submission,claim:null,canonical:null,existingLegacyIds:[],...extras});
  assert.equal(choose(), "ALLOW");
  assert.equal(choose({claim:{uid:"123"}}), "MEMBER_ID_CONFLICT");
  assert.equal(choose({canonical:{memberId:base.memberId}}), "MEMBER_ID_CONFLICT");
  assert.equal(choose({existingLegacyIds:["legacy-uid"]}), "MEMBER_ID_CONFLICT");
  assert.equal(choose({submission:{...submission,status:"rejected"}}), "NOT_PENDING");
});

test("staging release gate rejects production project, missing flag and weak salt", () => {
  const safe = {GCLOUD_PROJECT:"kmc-isolated-staging",KMC_CENSUS_STAGING_PROJECT_ID:"kmc-isolated-staging",
    KMC_ENABLE_CENSUS_INTAKE_V2:"true",KMC_CENSUS_RATE_SALT:"x".repeat(40)};
  assert.equal(stagingConfigAllows(safe),true);
  assert.equal(stagingConfigAllows({...safe,GCLOUD_PROJECT:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(stagingConfigAllows({...safe,KMC_ENABLE_CENSUS_INTAKE_V2:"false"}),false);
  assert.equal(stagingConfigAllows({...safe,KMC_CENSUS_RATE_SALT:"short"}),false);
});

test("census intake can never be enabled on the known live project", () => {
  assert.equal(stagingConfigAllows({GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_CENSUS_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45",
    KMC_ENABLE_CENSUS_INTAKE_V2: "true", KMC_CENSUS_RATE_SALT: "x".repeat(40)}), false);
});

test("accepts bilingual member names without changing original census values", () => {
  const {member} = validate({bilingualFields: {name: {
    originalText: "Example", nameEn: "Example", nameGu: "એક્ઝામ્પલ",
    sourceLanguage: "en", counterpartStatus: "suggested"
  }}});
  assert.equal(member.name, "Example");
  assert.equal(member.bilingualFields.name.nameGu, "એક્ઝામ્પલ");
});
test("rejects bilingual fields that contradict canonical submitted names", () => {
  assert.throws(() => validate({bilingualFields:{name:{
    originalText:"Another",nameEn:"Another",nameGu:"અન્ય",
    sourceLanguage:"en",counterpartStatus:"manual"
  }}}), /Mismatched bilingual original/);
});
test("allows census registration when translation is unavailable", () => {
  const {member} = validate({bilingualFields: {name: {
    originalText:"Example",nameEn:"Example",nameGu:"",
    sourceLanguage:"en",counterpartStatus:"unavailable"
  }}});
  assert.equal(member.name, "Example");
  assert.equal(member.bilingualFields.name.nameGu, "");
});

test("locally entered family member may be a pending dependent with a relationship and bilingual name", () => {
  const {member} = validate({
    gender:"Male", maritalStatus:"Married", wifeAadhaar:"22345678", wifeName:"Fatima", wifeSurname:"Banu",
    motherAadhaar:"32345678", motherName:"Amina Banu",
    dependentIds:["22345678", "32345678"],
    dependentNamesById:{"22345678":"Fatima Banu", "32345678":"Amina Banu"},
    dependentRelationsById:{"22345678":"Wife", "32345678":"Mother"},
    dependentBilingualNamesById:{"32345678":{
      originalText:"Amina Banu", nameEn:"Amina Banu", nameGu:"અમીના બાનુ",
      sourceLanguage:"en", counterpartStatus:"manual"
    }}
  });
  assert.equal(member.wifeAadhaar, "22345678");
  assert.equal(member.dependentRelationsById["22345678"], "Wife");
  assert.equal(member.dependentRelationsById["32345678"], "Mother");
  assert.equal(member.dependentBilingualNamesById["32345678"].nameGu, "અમીના બાનુ");
});
test("rejects dependent relationship for unknown IDs, missing relations, or fake bilingual originals", () => {
  assert.throws(() => validate({dependentIds:["22345678"], dependentRelationsById:{}}), /Missing dependent relationship/);
  assert.throws(() => validate({dependentRelationsById:{"22345678":"Wife"}}), /Invalid dependent relationship/);
  assert.throws(() => validate({dependentIds:["22345678"], dependentRelationsById:{"22345678":"Admin"}}), /Invalid dependent relationship/);
  assert.throws(() => validate({dependentIds:["22345678"], dependentRelationsById:{"22345678":"Mother"}, dependentNamesById:{"22345678":"Fatima"}, dependentBilingualNamesById:{"22345678":{
    originalText:"Another", nameEn:"Another", nameGu:"અન્ય", sourceLanguage:"en", counterpartStatus:"manual"
  }}}), /Mismatched bilingual original/);
});

test("older installed registration clients can omit the new optional family and dependent metadata", () => {
  const oldForm = input({dependentIds:["22345678"], dependentNamesById:{"22345678":"Amina"}});
  for (const key of ["wifeName", "wifeSurname", "wifeAadhaar", "dependentRelationsById", "dependentBilingualNamesById"]) {
    delete oldForm[key];
  }
  const {member} = validateCensusIntake(oldForm, new Date("2026-11-12T10:00:00Z"));
  assert.equal(member.wifeName, "");
  assert.equal(member.dependentsPendingMemberIds[0], "22345678");
  assert.deepEqual(member.dependentRelationsById, {});
});


test("deceased father and mother remain family members but are never eligible dependents", () => {
  const father = {isFatherAlive: "No", fatherAadhaar: "22345678"};
  const mother = {isMotherAlive: "No", motherAadhaar: "32345678"};
  assert.doesNotThrow(() => validate({...father, ...mother}));
  assert.throws(() => validate({...father, dependentIds: ["22345678"],
    dependentNamesById: {"22345678": "Late Father"},
    dependentRelationsById: {"22345678": "Father"}}), /Deceased members/);
  assert.throws(() => validate({...mother, dependentIds: ["32345678"],
    dependentNamesById: {"32345678": "Late Mother"},
    dependentRelationsById: {"32345678": "Mother"}}), /Deceased members/);
  // Even a mistaken ID cannot bypass the declared deceased relationship.
  assert.throws(() => validate({...father, dependentIds: ["42345678"],
    dependentNamesById: {"42345678": "Late Father"},
    dependentRelationsById: {"42345678": "Father"}}), /Deceased members/);
  assert.doesNotThrow(() => validate({isFatherAlive: "Yes", fatherAadhaar: "22345678",
    dependentIds: ["22345678"], dependentNamesById: {"22345678": "Living Father"},
    dependentRelationsById: {"22345678": "Father"}}));
  assert.doesNotThrow(() => validate({gender: "Male", isMotherAlive: "No", motherAadhaar: "32345678",
    dependentIds: ["42345678"], dependentNamesById: {"42345678": "Living Wife"},
    dependentRelationsById: {"42345678": "Wife"}}));
});


test("rejects spouse relation inconsistent with registering member gender", () => {
  assert.throws(() => validate({gender:"Male", dependentIds:["22345678"],
    dependentNamesById:{"22345678":"Example"}, dependentRelationsById:{"22345678":"Husband"}}), /incompatible/);
  assert.throws(() => validate({gender:"Female", dependentIds:["22345678"],
    dependentNamesById:{"22345678":"Example"}, dependentRelationsById:{"22345678":"Wife"}}), /incompatible/);
  assert.doesNotThrow(() => validate({gender:"Male", maritalStatus:"Married", wifeAadhaar:"22345678",
    wifeName:"Fatima Banu", dependentIds:["22345678"],
    dependentNamesById:{"22345678":"Fatima Banu"}, dependentRelationsById:{"22345678":"Wife"}}));
});

test("rejects reusing mother's ID under father relation or vice versa", () => {
  assert.throws(() => validate({motherAadhaar:"22345678", dependentIds:["22345678"],
    dependentNamesById:{"22345678":"Amina"}, dependentRelationsById:{"22345678":"Father"}}), /incompatible/);
  assert.throws(() => validate({fatherAadhaar:"32345678", dependentIds:["32345678"],
    dependentNamesById:{"32345678":"Ahmed"}, dependentRelationsById:{"32345678":"Mother"}}), /incompatible/);
});

test("compares registered Member ID gender with each relationship", () => {
  assert.equal(expectedDependentGender("Mother"), "Female");
  assert.equal(expectedDependentGender("Father"), "Male");
  assert.equal(expectedDependentGender("Wife"), "Female");
  assert.equal(expectedDependentGender("Husband"), "Male");
  assert.equal(expectedDependentGender("Other Family Member"), null);
  assert.equal(dependentGenderMismatch("Wife", "Male"), true);
  assert.equal(dependentGenderMismatch("Father", "Female"), true);
  assert.equal(dependentGenderMismatch("Wife", "Female"), false);
  assert.equal(dependentGenderMismatch("Other Family Member", "Female"), false);
  assert.equal(dependentGenderMismatch("Wife", null), false); // cannot guess unknown values
});
