"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  validateBilingualPatch, BILINGUAL_MAIN, BILINGUAL_SPECIAL,
  validateSaveRequest
} = require("./profile_save_policy");

const member = {memberId:"12345678", name:"Javed", surname:"Saiyad", mobile:"9876543210",
  dob:"01/01/1992", gender:"Male", maritalStatus:"Single", interestedInMarriage:"Yes",
  lookingForJob:"Yes", contactForBloodDonation:"No", fatherName:"Abdul", bio:"Hello"};
const en = (value, gu = "જાવેદ", status = "manual") => ({
  originalText:value, nameEn:value, nameGu:gu,
  sourceLanguage:"en", counterpartStatus:status
});
const gu = (value, translation = "Javed") => ({
  originalText:value, nameEn:translation, nameGu:value,
  sourceLanguage:"gu", counterpartStatus:"manual"
});
const form = (main = {}, bilingualFields = {}, specialized = []) =>
  ({main,bilingualFields,specialized,revision:null});

test("profile saves bilingual English name without modifying source spelling", () => {
  const parsed = validateSaveRequest(form({name:"Javed"},{name:en("Javed")}),member);
  assert.equal(parsed.bilingualFields.name.originalText,"Javed");
  assert.equal(parsed.main.name,"Javed");
});
test("Gujarati original is canonical and English counterpart is stored", () => {
  const parsed = validateSaveRequest(form({name:"જાવેદ"},{name:gu("જાવેદ")}),member);
  assert.equal(parsed.bilingualFields.name.nameEn,"Javed");
});
test("alternate language alone can be updated without unrelated main writes", () => {
  const parsed = validateSaveRequest(form({}, {name:en("Javed")}),member);
  assert.deepEqual(parsed.main,{});
});
test("unsaved original or spoofed canonical text is rejected", () => {
  assert.equal(validateSaveRequest(form({}, {name:en("Other")}),member),null);
  assert.equal(validateSaveRequest(form({name:"Karim"},{name:en("Javed")}),member),null);
});
test("identity, phone, roles and arbitrary paths cannot be bilingual fields", () => {
  for (const key of ["memberId","mobile","role","adminRole","status","bilingualFields.name"]) {
    assert.equal(validateSaveRequest(form({}, {[key]:en("Javed")}),member),null,key);
  }
});
test("wrong target script and misleading status are rejected", () => {
  assert.equal(validateSaveRequest(form({}, {name:en("Javed","John")}),member),null);
  assert.equal(validateSaveRequest(form({}, {name:en("Javed","જાવેદ","pending")}),member),null);
  assert.equal(validateSaveRequest(form({}, {name:{...en("Javed"),sourceLanguage:"gu"}}),member),null);
});
test("manual absent suggestion can be stored pending", () => {
  const pending=en("Javed","","pending");
  assert.equal(validateSaveRequest(form({}, {name:pending}),member).bilingualFields.name.nameGu,"");
});
test("mixed text retains its original without fabricated translation", () => {
  const input={originalText:"Gujarati ગુજરાતી",nameEn:"",nameGu:"",sourceLanguage:"mixed",counterpartStatus:"pending"};
  assert.ok(validateBilingualPatch({bio:input},{bio:"Gujarati ગુજરાતી"},BILINGUAL_MAIN));
});
test("oversized description is rejected", () => {
  const bio = en("A".repeat(501), "ગુજરાતી");
  assert.equal(validateSaveRequest(form({bio:bio.originalText},{bio}),member),null);
});
test("specialized career objective supports translation without role claims", () => {
  const values = {careerObjective:"I like coding",bilingualFields:{careerObjective:en("I like coding","મને કોડિંગ ગમે છે")}};
  const parsed=validateSaveRequest(form({}, {}, [{type:"career",revision:null,values}]),member);
  assert.equal(parsed.specialized[0].values.bilingualFields.careerObjective.nameEn,"I like coding");
});
test("specialized translation cannot be forged for a protected or absent field", () => {
  const values={careerObjective:"I like coding",bilingualFields:{moderationStatus:en("approved")}};
  assert.equal(validateSaveRequest(form({}, {},[{type:"career",revision:null,values}]),member),null);
  const missing={bilingualFields:{careerObjective:en("I like coding")}};
  assert.equal(validateSaveRequest(form({}, {},[{type:"career",revision:null,values:missing}]),member),null);
});
test("specialized translation must match changed text exactly", () => {
  const values={careerObjective:"Updated",bilingualFields:{careerObjective:en("Old")}};
  assert.equal(validateSaveRequest(form({}, {},[{type:"career",revision:null,values}]),member),null);
});
test("existing legacy Save payload remains compatible", () => {
  const old= {main:{bio:"New"},specialized:[],revision:null};
  assert.deepEqual(validateSaveRequest(old,member).bilingualFields,{});
});
test("Kotlin and backend allowlists agree", () => {
  const fs=require("node:fs"),path=require("node:path");
  const kt=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/bilingual/ProfileBilingualFields.kt"),"utf8");
  for (const key of Object.keys(BILINGUAL_MAIN))assert.ok(kt.includes(`"${key}" to (`),key);
  for (const spec of Object.values(BILINGUAL_SPECIAL))for (const key of Object.keys(spec))
    assert.ok(kt.includes(`"${key}" to (`),key);
});
