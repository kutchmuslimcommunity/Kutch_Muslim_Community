"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { parsePhotoRequest, eligibleCareerPhoto } = require("./job_candidate_photo_policy");

const id = "a".repeat(24);
const censusUid = `census_${id}`;
const legacyUid = `legacy_${id}`;
const ownerUid = "validOwnerUid_1234";
const member = {
  discoveryId: id, memberId: "12345678", uid: ownerUid,
  name: "A", dob: "15/02/1995", status: "approved",
  directoryPermissionConfirmed: true, mobile: "9876543210",
  gender: "Male", lookingForJob: "Yes"
};
const owner = {
  memberId: "12345678", censusMemberId: "12345678", mobile: "9876543210",
  gender: "Male", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true, lookingForJob: "Yes"
};
const projection = { uid: censusUid, source: "census", type: "career" };
const eligible = (changes = {}) => eligibleCareerPhoto({
  candidateUid: censusUid, projection, member, owner, ownerUid, ...changes
});

test("only unique valid career candidate IDs in a bounded batch are accepted", () => {
  assert.deepEqual(parsePhotoRequest({uids: [censusUid, legacyUid]}), [censusUid, legacyUid]);
  for (const invalid of [{uids: []}, {uids: [censusUid, censusUid]},
    {uids: Array(16).fill(1).map((_, i) => `census_${String(i).padStart(24, "0")}`)},
    {uids: ["users/someone"]}, {uids: [censusUid], path: "secret"},
    {uids: [null]}, null]) assert.equal(parsePhotoRequest(invalid), null);
});

test("verified male owner photo eligible for a living, listed, approved census record", () => {
  assert.equal(eligible(), true);
  assert.equal(eligible({member: {...member, lookingForJob: "No"}}), false);
  assert.equal(eligible({member: {...member, status: "pending"}}), false);
  assert.equal(eligible({member: {...member, uid: "someoneElse"}}), false);
  assert.equal(eligible({owner: {...owner, accountActivated: false}}), false);
  assert.equal(eligible({owner: {...owner, mobile: "9999999999"}}), false);
});

test("female candidate photo requires the verified owner's profile preference", () => {
  const femaleMember = {...member, gender: "Female"};
  const femaleOwner = {...owner, gender: "Female"};
  assert.equal(eligible({member:femaleMember, owner:femaleOwner}), false);
  assert.equal(eligible({member:femaleMember, owner:{...femaleOwner,jobPhotoConsent:"Yes"}}), true);
  assert.equal(eligible({member:femaleMember, owner:{...femaleOwner,jobPhotoConsent:"No"}}), false);
});

test("third-party census uploads and malformed records cannot create public photo paths", () => {
  assert.equal(eligible({member:{...member, uid:null, photoPath:"census-intake-private/xyz.jpg"}}), false);
  assert.equal(eligible({owner:{...owner, suspended:true}}), false);
  assert.equal(eligible({owner:{...owner, deleted:true}}), false);
  assert.equal(eligible({candidateUid:"census_a"}), false);
});

test("dedicated Career photo and CV sharing do not expose an unshared Main Profile photo",()=>{
 const femaleMember={...member,gender:"Female"};
 const femaleOwner={...owner,uid:ownerUid,dob:member.dob,gender:"Female"};
 const career={ownerUid,memberId:member.memberId,type:"career",status:"published",jobsMediaConsent:"Yes",careerPhotoPath:`specialized_photos/${ownerUid}/photo_career_example.jpg`};
 const {careerSharingAllowed}=require("./job_candidate_photo_policy");
 assert.equal(eligible({member:femaleMember,owner:femaleOwner,career}),true);
 assert.equal(careerSharingAllowed(femaleOwner,ownerUid,career),true);
 const withoutPhoto={...career,careerPhotoPath:""};
 assert.equal(eligible({member:femaleMember,owner:femaleOwner,career:withoutPhoto}),false);
 assert.equal(eligible({member:femaleMember,owner:femaleOwner,career:withoutPhoto,cvRequest:true}),true);
 assert.equal(eligible({member:femaleMember,owner:femaleOwner,career:{...withoutPhoto,jobsMediaConsent:"No"},cvRequest:true}),false);
 assert.equal(eligible({member:femaleMember,owner:{...femaleOwner,jobPhotoConsent:"Yes"},career:withoutPhoto}),true);
 assert.equal(eligible({member:femaleMember,owner:{...femaleOwner,lookingForJob:"No"},career}),false);
 assert.equal(eligible({member:femaleMember,owner:femaleOwner,career:{...career,ownerUid:"wrong-owner"}}),false);
 assert.equal(careerSharingAllowed(femaleOwner,ownerUid,{...career,status:"hidden"}),false);
 assert.equal(eligible({career:{...career,jobsMediaConsent:"No"}}),false);
});


test("new registration declaration authorizes the same bounded photo path for either gender",()=>{
 const {registrationPhotoPath}=require("./job_candidate_photo_policy");
 const path="census-intake-private/submission123/"+"a".repeat(16)+".jpg";
 const proj={...projection,sourceMemberId:member.memberId};
 const record={...member,sourceSubmissionId:"submission123",photoPath:path,jobsRegistrationPhotoAuthorized:true};
 for(const gender of ["Male","Female"]) assert.equal(registrationPhotoPath(censusUid,proj,{...record,gender}),path);
 for(const patch of [{jobsRegistrationPhotoAuthorized:undefined},{lookingForJob:"No"},{directoryOptOut:true},{isDeceased:true},{dob:"01/01/2020"},{photoPath:"census-intake-private/wrong/"+"a".repeat(16)+".jpg"},{photoPath:"member_profile_photos/other/profile.jpg"}]) assert.equal(registrationPhotoPath(censusUid,proj,{...record,...patch}),null);
 assert.equal(registrationPhotoPath(censusUid,{...proj,sourceMemberId:"99999999"},record),null);
 assert.equal(eligible({projection:proj,member:{...record,gender:"Female"},owner:{...owner,gender:"Female"}}),true);
 assert.equal(eligible({projection:proj,member:{...record,gender:"Female"},owner:{...owner,gender:"Female",jobPhotoConsent:"No"}}),false);
});

test("ordinary new owner upload authorizes either gender; no separate photo permission required",()=>{
 for(const gender of ["Male","Female"]) {
  assert.equal(eligible({member:{...member,gender},owner:{...owner,gender,jobsOwnerPhotoAuthorized:true}}),true);
  assert.equal(eligible({member:{...member,gender},owner:{...owner,gender,jobsOwnerPhotoAuthorized:true,jobPhotoConsent:"No"}}),false);
 }
});

test("callable serves authorized unclaimed registration JPEG and refuses old private or CV requests", async ()=>{
 const Module=require("node:module"), original=Module._load;
 class HttpsError extends Error { constructor(code,message){super(message);this.code=code;} }
 let create;
 try {
  Module._load=function(name,...rest){
   if(name==="firebase-functions/v2/https") return {onCall:(_,fn)=>fn,HttpsError};
   if(name==="firebase-functions/logger") return {info:()=>{}};
   if(name==="firebase-admin/firestore") return {getFirestore:()=>({})};
   if(name==="firebase-admin/auth") return {getAuth:()=>({})};
   if(name==="firebase-admin/storage") return {getStorage:()=>({})};
   if(name==="./census_directory") return {discoveryEnabled:()=>true};
   return original.call(this,name,...rest);
  };
  create=require("./job_candidate_photos").createGetJobCandidatePhotosCallable;
 } finally {Module._load=original;}
 const path="census-intake-private/submission123/"+"b".repeat(16)+".jpg";
 const viewer={...owner,uid:ownerUid,dob:member.dob};
 const record={...member,uid:null,gender:"Female",accountActivated:false,accountStatus:"censusOnly",activationStatus:"unclaimed",sourceSubmissionId:"submission123",photoPath:path,jobsRegistrationPhotoAuthorized:true};
 const docs=new Map([[`users/${ownerUid}`,viewer],[`enterpriseCensusDiscoveryV3/career_${id}`,{...projection,sourceMemberId:member.memberId}],[`enterpriseCensusMembersV2/${member.memberId}`,record]]);
 const db={collection:c=>({doc:d=>({get:async()=>({data:()=>docs.get(`${c}/${d}`)})})})};
 const auth={getUser:async uid=>({uid,email:`${viewer.memberId}@kutchmuslim.com`,phoneNumber:`+91${viewer.mobile}`})};
 const signed="https://storage.googleapis.com/test/authorized.jpg";let reads=0, signingFails=false, generation; const jpeg=Buffer.from([255,216,1,2,255,217]);
 const storage={bucket:()=>({file:(p,options)=>{assert.equal(p,path);reads++;return {exists:async()=>[true],getMetadata:async()=>[{contentType:"image/jpeg",size:1024,generation}],getSignedUrl:async opts=>{if(generation) {assert.equal(options.generation,generation);assert.equal(opts.queryParams.generation,generation);} if(signingFails)throw Error("sign denied");return [signed];},download:async()=>{if(generation)assert.equal(options.generation,generation);return [jpeg];}};}})};
 const handler=create({db,auth,storage,enabled:()=>true});const request={auth:{uid:ownerUid},data:{uids:[censusUid]}};
 assert.deepEqual((await handler(request)).photos,{[censusUid]:signed});
 signingFails=true;
 const fallback=await handler(request);
 assert.deepEqual(fallback.photos,{});
 assert.deepEqual(fallback.fallbackUids,[censusUid]);
 const inline={...request,data:{...request.data,kind:"image"}};
 assert.deepEqual((await handler(inline)).images,{[censusUid]:jpeg.toString("base64")});
 await assert.rejects(handler({...inline,data:{uids:[censusUid,legacyUid],kind:"image"}}),e=>e.code==="invalid-argument");
 assert.deepEqual((await handler({...request,data:{...request.data,kind:"cv"}})).cvs,{});
 delete record.jobsRegistrationPhotoAuthorized;
 assert.deepEqual((await handler(request)).photos,{});
 assert.deepEqual((await handler(inline)).images,{});
 assert.equal(reads,3);
 // Persistent caching is allowed only with a server-authorized immutable generation.
 record.jobsRegistrationPhotoAuthorized=true;
 generation="1234567890123456";
 signingFails=false;
 const a=await handler(request), b=await handler(request);
 assert.match(a.photoVersions[censusUid],/^[a-f0-9]{64}$/);
 assert.equal(a.photoVersions[censusUid],b.photoVersions[censusUid]);
 signingFails=true;
 assert.equal((await handler(request)).photoVersions[censusUid],a.photoVersions[censusUid]);
 assert.equal((await handler(inline)).photoVersions[censusUid],a.photoVersions[censusUid]);
 generation="1234567890123457";
 assert.notEqual((await handler(inline)).photoVersions[censusUid],a.photoVersions[censusUid]);
 delete record.jobsRegistrationPhotoAuthorized;
 assert.deepEqual((await handler(request)).photoVersions,{});
 assert.deepEqual((await handler(inline)).photoVersions,{});
 await assert.rejects(handler({...request,auth:null}),e=>e.code==="unauthenticated");
});
