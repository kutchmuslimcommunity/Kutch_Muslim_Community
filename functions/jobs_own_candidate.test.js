"use strict";
const test=require("node:test"),assert=require("node:assert/strict");
const {ownCandidate,includeOwnCandidate}=require("./jobs_own_candidate");
const {careerPhotoEligibility}=require("./job_candidate_photo_policy");
const {censusDiscovery}=require("./census_directory_policy");
const uid="test-owner-uid",memberId="12345678",mobile="9876543210";
const registry={uid,memberId,mobile,name:"Example",dob:"01/01/1990",gender:"Female",lookingForJob:"Yes",status:"approved",directoryPermissionConfirmed:true,discoveryId:"a".repeat(24)};
const owner={...registry,censusMemberId:memberId,accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true};
const career={ownerUid:uid,memberId,type:"career",status:"published",jobsMediaConsent:"Yes",jobsMainPhotoConsent:"Yes",jobTitle:"Driver"};
const input={uid,owner,registry,career,legacy:()=>null};
test("own row is pinned once using canonical identity; no raw IDs",()=>{
 const own=ownCandidate(input);assert.equal(own.isOwnProfile,true);assert.equal(own.phone,mobile);assert.equal(own.jobTitle,"Driver");assert.equal(own.memberId,undefined);assert.equal(own.ownerUid,undefined);assert.equal(own.sourceMemberId,undefined);
 const other={uid:"census_"+"b".repeat(24)};assert.deepEqual(includeOwnCandidate([other,{uid:own.uid}],own),[own,other]);assert.deepEqual(includeOwnCandidate([other],null),[other]);
});
test("owner link mismatch, withdrawal, and underage are rejected",()=>{
 for (const patch of [{uid:"other-owner"},{mobile:"9999999999"},{lookingForJob:"No"},{directoryOptOut:true},{accountStatus:"suspended"}]) assert.equal(ownCandidate({...input,owner:{...owner,...patch}}),null);
 for(const patch of [{uid:"other-owner"},{lookingForJob:"No"},{directoryOptOut:true},{dob:"01/01/2020"}]) assert.equal(ownCandidate({...input,registry:{...registry,...patch}}),null);
});
test("owner's new informed save authorizes main photo without gender-specific approval; old private remains private",()=>{
 const projection=censusDiscovery(registry,"career");const params={candidateUid:projection.uid,projection,member:registry,owner,ownerUid:uid,career};
 assert.equal(careerPhotoEligibility(params),null);
 assert.equal(careerPhotoEligibility({...params,career:{...career,jobsMainPhotoConsent:undefined}}),"PHOTO_SHARING_OFF");
 assert.equal(careerPhotoEligibility({...params,career:{...career,jobsMediaConsent:"No"}}),"PHOTO_SHARING_OFF");
 assert.equal(careerPhotoEligibility({...params,member:{...registry,uid:null}}),"CENSUS_LINK_MISMATCH");
});
