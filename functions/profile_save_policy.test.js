"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  EDITABLE, SPECIAL_FIELDS, validateMainChanges, validateDependents,
  validateSpecialized, validateSaveRequest, workExperienceMonths, stagingProfileSaveAllowed,
  careerPublicationEligible
} = require("./profile_save_policy");

const MEMBER = Object.freeze({
  memberId:"12345678", name:"A", surname:"B", mobile:"9876543210",
  dob:"01/01/1992", gender:"Male", bloodGroup:"A+", maritalStatus:"Single",
  lookingForJob:"No", interestedInMarriage:"No", contactForBloodDonation:"No",
  dependentDetails:[], dependentsVerifiedMemberIds:[]
});
const payload = (main={}, specialized=[],revision=null)=>({main,specialized,revision});
const career = [{type:"career",revision:null,values:{jobTitle:"Engineer",industry:"IT",educationRecords:[{qualification:"BSc"}]}}];

const env = {GOOGLE_CLOUD_PROJECT:"kmc-step13-staging",KMC_ENABLE_PROFILE_SAVE_V2:"true",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kmc-step13-staging"};
test("profile saving stays disabled on live Firebase even with matching flag",()=>{
  assert.equal(stagingProfileSaveAllowed({...env,GOOGLE_CLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
});
test("explicit same-project staging flag is required",()=>{
  assert.equal(stagingProfileSaveAllowed(env),true);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_ENABLE_PROFILE_SAVE_V2:"false"}),false);
  assert.equal(stagingProfileSaveAllowed({...env,KMC_PROFILE_SAVE_STAGING_PROJECT_ID:"somewhere-else"}),false);
});
test("simple personal bio is validated and trimmed",()=>{
  assert.deepEqual(validateMainChanges({bio:" Hi! "}, MEMBER),{bio:"Hi!"});
});
test("unverified phone and DOB changes rejected",()=>{
  for(const field of ["mobile","dob","memberId","accountActivated","phoneOwnershipVerified","isAdmin","role","verified","dependentsVerifiedMemberIds","updatedAt"]){
    assert.equal(validateMainChanges({[field]:"hacked"}, MEMBER),null,field);
  }
});
test("all unsupported keys rejected",()=>{
  assert.equal(validateMainChanges({password:"123456"},MEMBER),null);
  assert.ok(!EDITABLE.has("mobile"));
});
test("identity names cannot be blank or unbounded",()=>{
  assert.equal(validateMainChanges({name:" "},MEMBER),null);
  assert.equal(validateMainChanges({name:"N".repeat(310)},MEMBER),null);
});

test("supported Main Profile text limits match the English and Gujarati bilingual contract",()=>{
  for(const [key,limit] of [["name",100],["surname",100],["bio",500],["samajikPosition",160],["politicalPosition",160]]){
    for(const character of ["A","અ"]){
      const value=character.repeat(limit);
      assert.equal(validateMainChanges({[key]:value},MEMBER)[key],value);
      assert.equal(validateMainChanges({[key]:value+character},MEMBER),null);
      assert.equal(validateMainChanges({[key]:" "+value},MEMBER),null,"raw input must be bounded before trimming");
    }
  }
});

test("Main Profile rejects control characters and multiline identity names",()=>{
  for(const key of ["name","surname","bio","samajikPosition","politicalPosition"]){
    for(const control of ["\u0000","\u0008","\u000b","\u000c","\u001f","\u007f"]){
      assert.equal(validateMainChanges({[key]:`A${control}B`},MEMBER),null);
    }
  }
  for(const key of ["name","surname"]){
    for(const control of ["\t","\r","\n"]){
      assert.equal(validateMainChanges({[key]:`A${control}B`},MEMBER),null);
    }
  }
  assert.equal(validateMainChanges({bio:"First line\nSecond line"},MEMBER).bio,"First line\nSecond line");
});

test("unrelated saves preserve historical text outside the new validation limits",()=>{
  const historical={...MEMBER,name:"N".repeat(150),surname:"S\nLegacy",bio:"B".repeat(1200),samajikPosition:"P".repeat(250)};
  assert.deepEqual(validateMainChanges({politicalPosition:"Member"},historical),{politicalPosition:"Member"});
  assert.equal(historical.name.length,150);
  assert.equal(historical.bio.length,1200);
});
test("date and family Member ID validation",()=>{
  assert.equal(validateMainChanges({fatherAadhaar:"12345678"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"123"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321",motherAadhaar:"87654321"},MEMBER),null);
  assert.equal(validateMainChanges({fatherAadhaar:"87654321"},MEMBER).fatherAadhaar,"87654321");
});
test("cannot enable marriage/job when age ineligible",()=>{
  const minor = {...MEMBER, dob:"01/01/2014"};
  assert.equal(validateMainChanges({lookingForJob:"Yes"},minor),null);
  assert.equal(validateMainChanges({interestedInMarriage:"Yes"},minor),null);
});
test("job opt in allowed for adult and donor eligibility enforced",()=>{
  assert.equal(validateMainChanges({lookingForJob:"Yes"},MEMBER).lookingForJob,"Yes");
  assert.equal(validateMainChanges({contactForBloodDonation:"Yes"},{...MEMBER,bloodGroup:"Unknown"}),null);
});
test("dependent lookup result is always unverified, regardless of malicious input",()=>{
  const data=validateDependents([{memberId:"87654321",name:" X ",relation:"Child",registered:true,linkStatus:"verified"}],MEMBER);
  assert.deepEqual(data,[{memberId:"87654321",name:"X",relation:"Child",registered:false,linkStatus:"pendingVerification"}]);
});
test("duplicated, self and malformed dependent IDs blocked",()=>{
  const one={memberId:"87654321",name:"X",relation:"Child"};
  assert.equal(validateDependents([one,one],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:MEMBER.memberId}],MEMBER),null);
  assert.equal(validateDependents([{...one,memberId:"ABC"}],MEMBER),null);
});
test("dependent verified IDs cannot be chosen from client",()=>{
  const before={...MEMBER,dependentsVerifiedMemberIds:["87654321","11111111"]};
  const after=validateMainChanges({dependentDetails:[{memberId:"87654321",name:"X",relation:"Child"}]},before);
  assert.deepEqual(after.dependentsPendingMemberIds,["87654321"]);
  assert.deepEqual(after.dependentsVerifiedMemberIds,["87654321"]);
});
test("specialized arbitrary fields and verified status are rejected",()=>{
  assert.equal(validateSpecialized([{type:"doctor",revision:null,values:{verified:true}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"samajik",revision:null,values:{adminRole:"Master"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{ownerUid:"someone"}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("specialized roles are self-reported editable fields only",()=>{
  assert.ok(SPECIAL_FIELDS.samajik.includes("designation"));
  assert.ok(!SPECIAL_FIELDS.samajik.includes("verified"));
  assert.ok(SPECIAL_FIELDS.political.includes("designation"));
});
test("career save requires adult opt-in",()=>{
  assert.equal(validateSpecialized(career,MEMBER,{}),null);
  assert.equal(validateSpecialized(career,MEMBER,{lookingForJob:"Yes"}).length,1);
});
test("career education and employment record fields must be bounded",()=>{
  const tooMany=[{type:"career",revision:null,values:{educationRecords:Array.from({length:31},()=>({qualification:"BSc"}))}}];
  assert.equal(validateSpecialized(tooMany,MEMBER,{lookingForJob:"Yes"}),null);
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[{a:{nested:true}}]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("matrimonial private draft requires explicit interest",()=>{
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{}),null);
  assert.equal(validateSpecialized([{type:"matrimonial",revision:null,values:{about:"Hello"}}],MEMBER,{interestedInMarriage:"Yes"}).length,1);
});
test("payload rejects injected keys and empty submission",()=>{
  assert.equal(validateSaveRequest(payload(),MEMBER),null);
  assert.equal(validateSaveRequest({...payload({bio:"A"}),uid:"someone"},MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Good"}),MEMBER).main.bio,"Good");
});
test("malformed revision is rejected",()=>{
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],"yesterday"),MEMBER),null);
  assert.equal(validateSaveRequest(payload({bio:"Test"},[],123),MEMBER).revision,123);
});

test("overlapping career employment months count once", () => {
  const jobs=[
    {employer:"A",role:"Analyst",startDate:"01/01/2020",endDate:"01/12/2020",currentlyWorkingHere:"No"},
    {employer:"B",role:"Manager",startDate:"01/07/2020",endDate:"01/06/2021",currentlyWorkingHere:"No"}
  ];
  assert.equal(workExperienceMonths(jobs,new Date("2026-11-12T12:00:00Z")),18);
});
test("malformed employment intervals and duplicate current employment are rejected", () => {
  const invalid={employer:"A",role:"Analyst",startDate:"31/02/2020",endDate:"01/10/2020",currentlyWorkingHere:"No"};
  assert.equal(workExperienceMonths([invalid]),null);
  const current={employer:"A",role:"Analyst",startDate:"01/01/2020",currentlyWorkingHere:"Yes"};
  assert.equal(validateSpecialized([{type:"career",revision:null,values:{employmentRecords:[current,current]}}],MEMBER,{lookingForJob:"Yes"}),null);
});
test("future or fabricated donor dates do not enter the profile", () => {
  assert.equal(validateMainChanges({lastBloodDonationDate:"31/02/2024"},MEMBER),null);
  assert.equal(validateMainChanges({lastBloodDonationDate:"01/02/2024"},MEMBER).lastBloodDonationDate,"01/02/2024");
});
test("specialized draft carries a non-forgeable revision expectation", () => {
  assert.equal(validateSpecialized([{type:"samajik",revision:123,values:{organization:"Test"}}],MEMBER,{}).length,1);
  assert.equal(validateSpecialized([{type:"samajik",revision:"x",values:{organization:"Test"}}],MEMBER,{}),null);
});

test("backend specialized key contract includes every Kotlin profile form field", () => {
  const fs = require("node:fs");
  const path = require("node:path");
  const root = path.join(__dirname,
    "../app/src/main/java/com/kutchmuslim/enterprise/features/profile");
  const names = {career:"Career", matrimonial:"Matrimonial", samajik:"SamajikLeader",
    political:"PoliticalLeader", other:"Other", doctor:"Doctor", lawyer:"Lawyer"};
  const router = fs.readFileSync(path.join(root, "specialized/common/model/SpecializedProfileSchema.kt"), "utf8");
  const navigation = fs.readFileSync(path.join(root, "specialized/common/SpecializedProfileNavigation.kt"), "utf8");
  for (const type of Object.keys(SPECIAL_FIELDS)) {
    const name = names[type];
    assert.ok(name, type);
    const schemaFunction = name[0].toLowerCase() + name.slice(1) + "ProfileSpecs()";
    assert.ok(router.includes(`"${type}" -> ${schemaFunction}`), type);
    assert.ok(navigation.includes(`"${type}" -> ${name}ProfileScreen(onBrowse)`), type);
    const source = fs.readFileSync(path.join(root, "specialized", type, `${name}ProfileLogic.kt`), "utf8");
    const expected = [...source.matchAll(/SpecialSpec\("([^"]+)"/g)].map(x => x[1]);
    assert.ok(expected.length > 0, type);
    assert.equal(new Set(expected).size, expected.length, type);
    for (const field of expected) assert.ok(SPECIAL_FIELDS[type].includes(field), `${type}.${field}`);
    for (const suffix of ["Screen", "Ui"]) {
      assert.ok(fs.existsSync(path.join(root, "specialized", type, `${name}Profile${suffix}.kt`)), type);
    }
  }
});


test("invalid fresher input cannot bypass the Career profile form", () => {
  const send = values => validateSpecialized([{
    type: "career", revision: null, values
  }], MEMBER, { lookingForJob: "Yes" });
  assert.equal(send({ isFresher: "Sometimes", jobTitle: "Engineer" }), null);
  assert.equal(send({ isFresher: "Yes", jobTitle: "Engineer" }).length, 1);
});

test("Matrimonial age and height must be bounded and ordered", () => {
  const send = values => validateSpecialized([{
    type: "matrimonial", revision: null, values
  }], MEMBER, { interestedInMarriage: "Yes" });
  for (const values of [
    {partnerAgeMin: "x"}, {partnerAgeMax:"17"},
    {partnerAgeMin:"41",partnerAgeMax:"31"},
    {heightUnit:"cm",heightCm:"281"},
    {heightUnit:"ft",heightFeet:"7",heightInches:"12"},
    {heightUnit:"ft",heightInches:"4"},
    {hasChildren:"Maybe"}, {currentlyEarning:"Maybe"}
  ]) assert.equal(send(values), null, JSON.stringify(values));
  assert.equal(send({ partnerAgeMin:"23",partnerAgeMax:"32",heightUnit:"ft",
    heightFeet:"5",heightInches:"8",photoConsent:"Yes" }).length, 1);
});


test("Career auto-publication accepts valid partial records without review", () => {
  const member = {...MEMBER, lookingForJob:"Yes"};
  const complete = { isFresher:"Yes", jobTitle:"Analyst", industry:"IT",
    employmentType:"Full-time", locationScope:"Anywhere in Kutch",
    educationRecords:[{qualification:"BCom"}] };
  assert.equal(careerPublicationEligible(member,complete),true);
  assert.equal(careerPublicationEligible(member, {...complete,jobTitle:""}), true);
  assert.equal(careerPublicationEligible(member, {...complete,educationRecords:[]}), true);
  assert.equal(careerPublicationEligible({...member,lookingForJob:"No"},complete),false);
  assert.equal(careerPublicationEligible(member, {...complete,isFresher:"No"}), true);
  const employed = {...complete,isFresher:"No",employmentRecords:[
    {employer:"Company",role:"Executive",startDate:"01/01/2024",
      currentlyWorkingHere:"Yes"}]};
  assert.equal(careerPublicationEligible(member, employed), true);
  assert.equal(careerPublicationEligible(member, {...employed,employmentRecords:[]}), true);
});

test("Incomplete Career employment rows do not block valid saved profile fields", () => {
  const owner = { ...MEMBER, lookingForJob: "Yes" };
  const incomplete = { employer: "Example Ltd", role: "", startDate: "01/06/2024", currentlyWorkingHere: "No" };
  const base = { isFresher: "No", jobTitle: "Analyst", industry: "Finance", employmentType: "Full-time",
    locationScope: "Anywhere in Kutch", educationRecords: [{ qualification: "Graduate" }] };
  const parsed = validateSpecialized([{ type: "career", revision: null,
    values: { ...base, employmentRecords: [incomplete] } }], owner, {});
  assert.ok(parsed, "incomplete history should be allowed as a private draft");
  assert.equal(parsed[0].values.totalWorkExperienceMonths, 0);
  assert.equal(careerPublicationEligible(owner, { ...base, employmentRecords: [incomplete] }), true);
  const ready = { ...incomplete, role: "Executive", endDate: "01/09/2025" };
  assert.equal(careerPublicationEligible(owner, { ...base, employmentRecords: [ready] }), true);
});

test("Pass 11: malformed, future, reversed and duplicate-current employment cannot save", () => {
  const member = { ...MEMBER, lookingForJob: "Yes" };
  const send = row => validateSpecialized([{ type: "career", revision: null,
    values: { employmentRecords: [row] } }], member, {});
  const base = { employer: "Company", role: "Analyst", currentlyWorkingHere: "No" };
  for (const row of [
    { ...base, startDate: "31/02/2023" },
    { ...base, startDate: "01/01/2099" },
    { ...base, endDate: "01/01/2099" },
    { ...base, startDate: "01/06/2025", endDate: "01/01/2024" },
    { ...base, currentlyWorkingHere: "Sometimes" }
  ]) assert.equal(send(row), null, JSON.stringify(row));
  assert.equal(validateSpecialized([{ type: "career", revision: null, values: {
    employmentRecords: [{ ...base, currentlyWorkingHere: "Yes" },
      { ...base, currentlyWorkingHere: "Yes" }]
  } }], member, {}), null);
});
