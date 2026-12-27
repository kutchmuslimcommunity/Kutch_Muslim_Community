"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  institutionProjection, institutionReviewer, institutionStagingAllowed} = require("./institution_policy");

const id = "e11ad55d-07da-4dfd-854b-0b98d5e841bc";
const base = () => ({category: "masjids", requestId: id,
  values: {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
    fajrAzan: "05:15 AM", fajrJamat: "05:45 AM", contactNo: "9876543210"}});

test("valid Masjid request retains canonical source", () => {
  const p = parseInstitutionInput(base());
  assert.equal(p.values.name, "Noor Masjid");
  assert.equal(p.category, "masjids");
});
test("accept Gujarati primary with paired original metadata", () => {
  const p = base(); p.values.name = "નૂર મસ્જિદ";
  p.bilingualFields = {name: {originalText: "નૂર મસ્જિદ", nameGu: "નૂર મસ્જિદ",
    nameEn: "Noor Masjid", sourceLanguage: "gu", counterpartStatus: "manual"}};
  assert.equal(parseInstitutionInput(p).bilingualFields.name.nameEn, "Noor Masjid");
});
test("reject forged English original against Gujarati name", () => {
  const p = base();p.bilingualFields={name:{originalText:"Wrong",nameEn:"Wrong",nameGu:"ખોટું",
    sourceLanguage:"en",counterpartStatus:"manual"}};
  assert.equal(parseInstitutionInput(p), null);
});
test("reject privileged or extra keys", () => {
  const p=base();p.values.ownerUid="forged";assert.equal(parseInstitutionInput(p),null);
  delete p.values.ownerUid;p.status="Approved";assert.equal(parseInstitutionInput(p),null);
});
test("reject malformed Member-authored request ID", () => {
  const p=base();p.requestId="1234";assert.equal(parseInstitutionInput(p),null);
});
test("reject unknown Taluka", () => {const p=base();p.values.taluka="Atlantis";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid paired coordinates", () => {const p=base();p.values.latitude="22.9";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid coordinate range", () => {const p=base();p.values.latitude="91";p.values.longitude="69";assert.equal(parseInstitutionInput(p),null);});
test("reject invalid time and accept clear", () => {
  const p=base();p.values.fajrJamat="25:99";assert.equal(parseInstitutionInput(p),null);
  p.values.fajrJamat="";assert.ok(parseInstitutionInput(p));
});
test("reject invalid Indian mobile", () => {const p=base();p.values.contactNo="1234567890";assert.equal(parseInstitutionInput(p),null);});
test("reject private role/identity metadata", () => {const p=base();p.values.role="founder";assert.equal(parseInstitutionInput(p),null);});
test("reject edit missing expected revision", () => {
  const p=base();p.institutionId="masjid1";assert.equal(parseInstitutionInput(p),null);
  p.baseRevision=0;assert.ok(parseInstitutionInput(p));
});
test("Madresa allows course fields but not prayer fields", () => {
  const p=base();p.category="madresas";p.values={name:"Academy",taluka:"Bhuj",cityVillage:"Madhapar",courses:"Urdu"};
  assert.ok(parseInstitutionInput(p));p.values.fajrAzan="05:00 AM";assert.equal(parseInstitutionInput(p),null);
});
test("directory pages are bounded and cannot access arbitrary collections", () => {
  assert.deepEqual(parseDirectoryRequest({category:"masjids",limit:20}),{category:"masjids",limit:20,cursor:""});
  assert.equal(parseDirectoryRequest({category:"users",limit:20}),null);
  assert.equal(parseDirectoryRequest({category:"masjids",limit:500}),null);
});
test("approved projection redacts sensitive owner and unconsented contact", () => {
  const row=institutionProjection({...base().values,status:"Approved",ownerUid:"sensitive"},"masjid1","masjids");
  assert.ok(row);assert.equal(row.ownerUid,undefined);assert.equal(row.contactNo,undefined);
});
test("consented contact is visible in projection", () => {
  const row=institutionProjection({...base().values,status:"Approved",publicContactConsent:true},"masjid1","masjids");
  assert.equal(row.contactNo,"9876543210");
});
test("draft and missing-status records are never exposed", () => {
  assert.equal(institutionProjection({...base().values,status:"Pending"},"masjid1","masjids"),null);
  assert.equal(institutionProjection({...base().values},"masjid1","masjids"),null);
});
test("reviewer must have claim, scope, and be different from author", () => {
  const reviewer={uid:"reviewer",disabled:false,customClaims:{communityInstitutionReviewer:true}};
  const scope={status:"active",canReview:true,level:"taluka",taluka:"Bhuj"};
  const item={uid:"author",values:base().values};
  assert.equal(institutionReviewer("reviewer",reviewer,scope,item),true);
  assert.equal(institutionReviewer("author",{...reviewer,uid:"author"},scope,item),false);
  assert.equal(institutionReviewer("reviewer",reviewer,{...scope,taluka:"Mandvi"},item),false);
  assert.equal(institutionReviewer("reviewer",{...reviewer,customClaims:{}},scope,item),false);
});
test("review request requires version and reason on rejection", () => {
  assert.ok(parseReviewRequest({id:"item1",revision:1,action:"approve"}));
  assert.equal(parseReviewRequest({id:"item1",revision:1,action:"reject"}),null);
  assert.ok(parseReviewRequest({id:"item1",revision:1,action:"reject",reason:"UNVERIFIED"}));
  assert.equal(parseReviewRequest({id:"item1",revision:0,action:"approve"}),null);
});
test("staging cannot accidentally target production", () => {
  assert.equal(institutionStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(institutionStagingAllowed({GCLOUD_PROJECT:"kmc-stage",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"kmc-stage"}),true);
});

test("Trust request accepts bounded bilingual services but rejects Masjid/Madresa and forged fields", () => {
  const trust = {category:"trusts",requestId:id, values:{name:"Noor Charitable Trust",
    taluka:"Bhuj",cityVillage:"Madhapar",registrationNo:"TR-2026-87",
    trustType:"Charitable",chairpersonName:"Ayesha",services:"Community education"}};
  assert.equal(parseInstitutionInput(trust)?.category,"trusts");
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,waqfNo:"forged"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,maulanaName:"forged"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,fajrJamat:"05:40 AM"}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,services:"a".repeat(501)}}),null);
  assert.equal(parseInstitutionInput({...trust,values:{...trust.values,adminUid:"forged"}}),null);
  assert.equal(parseDirectoryRequest({category:"trusts",limit:20}).category,"trusts");
});

test("Trust public records are approved-only and never reveal private contact or owner", () => {
  const data={name:"Noor Charitable Trust",taluka:"Bhuj",cityVillage:"Madhapar",
    registrationNo:"TR-2026-87",chairpersonName:"Ayesha",services:"Education",
    status:"Approved",ownerUid:"member-uid",email:"secret@example.com",
    contactNo:"9876543210",publicContactConsent:false};
  const result=institutionProjection(data,"trust1","trusts");
  assert.equal(result.registrationNo,"TR-2026-87");
  assert.equal(result.services,"Education");
  for(const secret of ["ownerUid","email","contactNo"])assert.equal(result[secret],undefined);
  assert.equal(institutionProjection({...data,status:"Pending"},"trust1","trusts"),null);
});


test("production read gate requires exact project and explicit read-only flags", () => {
  const {institutionDirectoryReadAllowed} = require("./institution_policy");
  const live = {GCLOUD_PROJECT:"kutchmuslimcommunity-12f45", KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION:"true", KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45"};
  assert.equal(institutionDirectoryReadAllowed(live),true);
  assert.equal(institutionStagingAllowed(live),false);
  assert.equal(institutionDirectoryReadAllowed({...live,KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION:"false"}),false);
  assert.equal(institutionDirectoryReadAllowed({...live,KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID:"other"}),false);
  assert.equal(institutionDirectoryReadAllowed({...live,GCLOUD_PROJECT:"other"}),false);
  assert.equal(institutionDirectoryReadAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(institutionDirectoryReadAllowed({GCLOUD_PROJECT:"stage",KMC_ENABLE_INSTITUTIONS_V2:"true",KMC_INSTITUTIONS_STAGING_PROJECT_ID:"stage"}),true);
});
