"use strict";
const {test}=require('node:test'),assert=require('node:assert/strict');
const {registrationPhoto,eligiblePaths}=require('./matrimonial_direct_policy');
const {photoTransport}=require('./matrimonial_photo_transport');
const candidateUid='census_'+'a'.repeat(24);
const photoPath='census-intake-private/synthetic-submission/'+'b'.repeat(16)+'.jpg';
const member={uid:null,memberId:'10000001',name:'Synthetic',dob:'01/01/1995',gender:'Female',maritalStatus:'Single',mobile:'9876543210',interestedInMarriage:'Yes',showPhotoInMatrimonial:'Yes',discoveryId:'a'.repeat(24),status:'approved',directoryPermissionConfirmed:true,sourceSubmissionId:'synthetic-submission',photoPath,accountStatus:'censusOnly',accountActivated:false,activationStatus:'unclaimed'};
test('explicit older registration photo Yes works without a new marker; no/absent/optout/mismatch remain private',()=>{
 assert.equal(registrationPhoto(member,candidateUid),photoPath);
 assert.deepEqual(eligiblePaths({member,candidateUid}),[photoPath]);
 for(const patch of [{showPhotoInMatrimonial:'No'},{showPhotoInMatrimonial:undefined},{directoryPermissionConfirmed:false},{directoryOptOut:true},{interestedInMarriage:'No'},{sourceSubmissionId:'other'},{dob:'01/01/2020'},{isDeceased:true}]) assert.equal(registrationPhoto({...member,...patch},candidateUid),null);
 assert.equal(registrationPhoto(member,'census_'+'c'.repeat(24)),null);
});
test('version is stable across URL rotation and changes when Storage generation changes',async()=>{
 const file=(generation)=>({name:photoPath,getMetadata:async()=>[{generation,contentType:'image/jpeg',size:'6'}],getSignedUrl:async opts=>{assert.equal(opts.queryParams.generation,generation);return ['https://storage.googleapis.com/bucket/photo?expiry='+opts.expires]}});
 const a=await photoTransport(file('10'),{now:1}),b=await photoTransport(file('10'),{now:2}),c=await photoTransport(file('11'),{now:3});
 assert.notEqual(a.url,b.url);assert.match(a.version,/^[a-f0-9]{64}$/);assert.equal(a.version,b.version);assert.notEqual(a.version,c.version);
});
