"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {validatePublicationBilingual, publicPublicationBilingual} = require("./publication_bilingual_policy");
const {parseSubmission, publicOwnerSubmission} = require("./community_publication_policy");
const {jobProjection, newsProjection, queueProjection} = require("./publication_review_policy");
const {publicListing} = require("./public_listing_policy");

const now = Date.UTC(2026,10,12);
const en = (originalText, nameGu) => ({originalText, nameEn:originalText,nameGu,
  sourceLanguage:"en", counterpartStatus:nameGu ? "manual":"pending"});
const job = {kind:"job", fields:{title:"Driver",company:"City Cars",location:"Bhuj",
  contact:"9876543210",description:"Experienced driver required"},
  bilingualFields:{title:en("Driver","ડ્રાઇવર"),description:en("Experienced driver required","અનુભવી ડ્રાઇવર જોઈએ")}};

test("Step 33 bilingual fields travel through publication validation without changing originals",()=>{
  const parsed=parseSubmission(job,now);
  assert.equal(parsed.values.title,"Driver");
  assert.equal(parsed.bilingualFields.title.nameGu,"ડ્રાઇવર");
  assert.equal(parsed.bilingualFields.description.originalText,job.fields.description);
});

test("Step 33 original mismatch, forged identity, extra properties and bad scripts rejected",()=>{
  const mismatched={...job,bilingualFields:{title:en("Other","બીજું")}};
  assert.equal(parseSubmission(mismatched,now),null);
  for(const key of ["memberId","contact","status","role","bilingualFields.title"]){
    assert.equal(parseSubmission({...job,bilingualFields:{[key]:en("Driver","ડ્રાઇવર")}},now),null);
  }
  assert.equal(parseSubmission({...job,bilingualFields:{title:en("Driver","English")}},now),null);
  assert.equal(parseSubmission({...job,bilingualFields:{title:{...en("Driver","ડ્રાઇવર"),approved:true}}},now),null);
});

test("Step 33 no bilingual metadata remains backward compatible",()=>{
  assert.deepEqual(parseSubmission({...job,bilingualFields:undefined},now).bilingualFields,{});
  assert.deepEqual(parseSubmission({...job,bilingualFields:{}},now).bilingualFields,{});
});

test("Step 33 Gujarati original is retained and English variant may be corrected",()=>{
  const raw={title:"ડ્રાઇવર"};
  assert.deepEqual(validatePublicationBilingual({title:{originalText:"ડ્રાઇવર",nameGu:"ડ્રાઇવર",
    nameEn:"Driver",sourceLanguage:"gu",counterpartStatus:"manual"}},raw,"job").title.nameEn,"Driver");
});

test("Step 33 owner history carries only approved bilingual keys",()=>{
  const parsed=parseSubmission(job,now);
  const owner=publicOwnerSubmission({...parsed.values,bilingualFields:parsed.bilingualFields,kind:"job",status:"Pending",revision:1},"job_1");
  assert.equal(owner.bilingualFields.title.nameGu,"ડ્રાઇવર");
  assert.equal(owner.uid,undefined);
});

test("Step 33 moderator and public listing preserve a verified bilingual job title",()=>{
  const parsed=parseSubmission(job,now);
  const source={...parsed.values,bilingualFields:parsed.bilingualFields,kind:"job",status:"Pending",revision:1};
  assert.equal(queueProjection(source,"job_1").bilingualFields.title.nameGu,"ડ્રાઇવર");
  const publicJob=jobProjection(source);
  assert.equal(publicJob.bilingualFields.title.nameGu,"ડ્રાઇવર");
  const directory=publicListing(publicJob,"job_1","job");
  assert.equal(directory.bilingualFields.title.nameGu,"ડ્રાઇવર");
  assert.equal(directory.phone,undefined);
});

test("Step 33 public translations redact phone numbers and identity even in alternate language",()=>{
  const source={kind:"job",title:"Driver",description:"Contact office now",company:"City Cars",
    location:"Bhuj",qualification:"Any",contact:"9876543210",contactConsent:false,
    bilingualFields:{description:en("Contact office now","અત્યારે ફોન 9876543210 કરો")}};
  const publicJob=jobProjection(source);
  assert.equal(publicJob.bilingualFields.description.nameGu.includes("9876543210"),false);
  assert.equal(publicJob.bilingualFields.description.nameGu.includes("[phone removed]"),true);
});

test("Step 33 a death notice uses the localized deceased name as public title",()=>{
  const source={kind:"death",nameOfDeceased:"Javed",description:"A community notice",
    bilingualFields:{nameOfDeceased:en("Javed","જાવેદ")}};
  const result=newsProjection(source,now);
  assert.equal(result.title,"Javed");
  assert.equal(result.bilingualFields.title.originalText,"Javed");
  assert.equal(result.bilingualFields.title.nameGu,"જાવેદ");
});

test("Step 33 no unexpected fields or arbitrary translated data survive projection",()=>{
  const v=publicPublicationBilingual({kind:"job", title:"Driver",bilingualFields:{adminRole:en("Admin","એડમિન")}},"job",{title:"Driver"},x=>x);
  assert.deepEqual(v,{});
});

test("Step 33 Gujarati-digit phone numbers are redacted from public bilingual text",()=>{
  const source={kind:"job",title:"Driver",description:"Work available",company:"City Cars",location:"Bhuj",
    bilingualFields:{description:en("Work available","ફોન ૯૮૭૬૫૪૩૨૧૦ કરો")}};
  const row=jobProjection(source);
  assert.equal(row.bilingualFields.description.nameGu.includes("૯૮૭૬૫૪૩૨૧૦"),false);
  assert.match(row.bilingualFields.description.nameGu,/\[number removed\]/);
});
