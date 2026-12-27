"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  validateMediaRequest, validateVisibilityRequest, validPath,
  ownedSpecializedDocument, canPublishMatrimonial, validStoredObject,
  stagingSpecializedWritesAllowed
} = require("./specialized_write_policy");

const uid = "firebase-user-123";
const cv = `specialized_profiles/${uid}/career/resume_95c44e90-7157-4629-b4b7-b482fdace893.pdf`;
const photo = `specialized_photos/${uid}/photo_95c44e90-7157-4629-b4b7-b482fdace893.jpg`;
const member = {
  gender:"Male",dob:"01/01/1990",memberId:"12345678",interestedInMarriage:"Yes",
  maritalStatus:"Single",accountStatus:"active"
};
const special = {ownerUid:uid,memberId:"12345678",type:"matrimonial",
  about:"Community introduction",photoConsent:"No",status:"draft"};
const env = {GCLOUD_PROJECT:"kmc-stage-only",KMC_ENABLE_SPECIALIZED_WRITES_V2:"true",
  KMC_SPECIALIZED_STAGING_PROJECT_ID:"kmc-stage-only"};

test("live project always blocked even with matching flags",()=>{
  assert.equal(stagingSpecializedWritesAllowed(env),true);
  assert.equal(stagingSpecializedWritesAllowed({...env,GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_SPECIALIZED_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(stagingSpecializedWritesAllowed({...env,KMC_ENABLE_SPECIALIZED_WRITES_V2:"false"}),false);
  assert.equal(stagingSpecializedWritesAllowed({...env,KMC_SPECIALIZED_STAGING_PROJECT_ID:"different"}),false);
});
test("canonical owner-only PDF and photo Storage paths",()=>{
  assert.equal(validPath("career",uid,cv),true);
  assert.equal(validPath("matrimonial",uid,photo),true);
  assert.equal(validPath("career","another-uid-123",cv),false);
  assert.equal(validPath("matrimonial",uid,`specialized_photos/other-member/photo_a.jpg`),false);
  assert.equal(validPath("matrimonial",uid,`specialized_photos/${uid}/../photo_a.jpg`),false);
  assert.equal(validPath("career",uid,`specialized_profiles/${uid}/career/resume_a.jpg`),false);
  assert.equal(validPath("career",uid,`https://server/files/test.pdf`),false);
});
test("CV set and removal are constrained to career field",()=>{
  assert.deepEqual(validateMediaRequest({type:"career",expectedRevision:null,cvUrl:cv},uid).verifyPaths,[cv]);
  assert.deepEqual(validateMediaRequest({type:"career",expectedRevision:1,cvUrl:""},uid).verifyPaths,[]);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:null,cvUrl:cv,status:"published"},uid),null);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:null,photoUrls:[photo]},uid),null);
});
test("photo list is owner-only, unique, bounded and cannot force publication",()=>{
  const valid = {type:"matrimonial",expectedRevision:25,photoUrls:[photo]};
  assert.deepEqual(validateMediaRequest(valid,uid).verifyPaths,[photo]);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,photo]},uid),null);
  assert.equal(validateMediaRequest({...valid,status:"published"},uid),null);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,`${photo}x`]},uid),null);
  assert.equal(validateMediaRequest({...valid,photoUrls:[photo,photo,photo,photo]},uid),null);
});
test("bad revisions and extra request fields are rejected",()=>{
  assert.equal(validateMediaRequest({type:"career",expectedRevision:-1,cvUrl:cv},uid),null);
  assert.equal(validateMediaRequest({type:"career",expectedRevision:"0",cvUrl:cv},uid),null);
  assert.equal(validateVisibilityRequest({publish:true,expectedRevision:null}).publish,true);
  assert.equal(validateVisibilityRequest({publish:"true",expectedRevision:null}),null);
  assert.equal(validateVisibilityRequest({publish:true,expectedRevision:7,admin:true}),null);
});
test("specialized record ownership is not inferred from client assertions",()=>{
  assert.equal(ownedSpecializedDocument(special,uid,"12345678","matrimonial"),true);
  assert.equal(ownedSpecializedDocument({...special,ownerUid:"another-member"},uid,"12345678","matrimonial"),false);
  assert.equal(ownedSpecializedDocument({...special,memberId:"99999999"},uid,"12345678","matrimonial"),false);
});
test("matrimonial publication requires adult opt-in and explicit photo consent",()=>{
  assert.equal(canPublishMatrimonial(member,special),true);
  assert.equal(canPublishMatrimonial({...member,interestedInMarriage:"No"},special),false);
  assert.equal(canPublishMatrimonial({...member,dob:"01/01/2014"},special),false);
  assert.equal(canPublishMatrimonial(member,{...special,photoConsent:""}),false);
  assert.equal(canPublishMatrimonial(member,{...special,about:"",familyIntroduction:""}),false);
});
test("restrict inappropriate matrimonial and inconsistent partner age",()=>{
  assert.equal(canPublishMatrimonial({...member,gender:"Female",maritalStatus:"Married"},special),false);
  assert.equal(canPublishMatrimonial(member,{...special,partnerAgeMin:"30",partnerAgeMax:"24"}),false);
  assert.equal(canPublishMatrimonial(member,{...special,partnerAgeMin:"17"}),false);
});
test("stored object metadata must have exact MIME type and size",()=>{
  assert.equal(validStoredObject({contentType:"application/pdf",size:"1024"},"career"),true);
  assert.equal(validStoredObject({contentType:"image/jpeg",size:1024},"matrimonial"),true);
  assert.equal(validStoredObject({contentType:"text/plain",size:1024},"career"),false);
  assert.equal(validStoredObject({contentType:"image/jpeg",size:7000000},"matrimonial"),false);
  assert.equal(validStoredObject({contentType:"application/pdf",size:0},"career"),false);
});

test("Pass 11: children disclosures are validated before Matrimonial publication", () => {
  const disclosed = { ...special, hasChildren: "Yes", childrenDetails: [
    { gender: "Female", age: "5" }, { gender: "Male", age: "8" } ], childrenCount: "2" };
  const divorced = { ...member, maritalStatus: "Divorced" };
  assert.equal(canPublishMatrimonial(divorced, disclosed), true);
  assert.equal(canPublishMatrimonial(member, disclosed), false, "Single not in configured children flow");
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenCount: "3" }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [{ gender: "X", age: "5" }] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [{ gender: "Male", age: "99" }] }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, hasChildren: "No" }), false);
  assert.equal(canPublishMatrimonial(divorced, { ...disclosed, childrenDetails: [null] }), false);
});

test("Pass 11: Matrimonial height and privacy settings cannot be forged at publication", () => {
  assert.equal(canPublishMatrimonial(member, { ...special, heightUnit: "cm", heightCm: "172" }), true);
  assert.equal(canPublishMatrimonial(member, { ...special, heightUnit: "ft", heightFeet: "5", heightInches: "8" }), true);
  for (const values of [
    { heightUnit: "ft", heightFeet: "5", heightInches: "12" },
    { heightUnit: "cm", heightCm: "280" },
    { heightUnit: "cm", heightCm: "169", heightFeet: "5" },
    { heightUnit: "ft", heightInches: "7" },
    { contactVisibility: "Public" },
    { hasChildren: "unknown" }
  ]) assert.equal(canPublishMatrimonial(member, { ...special, ...values }), false, JSON.stringify(values));
  assert.equal(canPublishMatrimonial(member, special), true, "older valid profile without children flow remains eligible");
});

 test("career photo is isolated from matrimonial and CV paths",()=>{
 const path=`specialized_photos/${uid}/photo_career_abc.jpg`;
 const raw={type:"career",expectedRevision:3,careerPhotoPath:path};
 assert.deepEqual(validateMediaRequest(raw,uid).verifyPaths,[path]);
 assert.equal(validateMediaRequest(raw,"other-user-123"),null);
 assert.equal(validateMediaRequest({...raw,careerPhotoPath:photo},uid),null);
 assert.equal(validateMediaRequest({...raw,cvUrl:cv},uid),null);
 assert.equal(validPath("matrimonial",uid,path),false);
 assert.equal(validStoredObject({contentType:"image/jpeg",size:100},"careerPhoto"),true);
 assert.equal(validStoredObject({contentType:"application/pdf",size:100},"careerPhoto"),false);
 });
