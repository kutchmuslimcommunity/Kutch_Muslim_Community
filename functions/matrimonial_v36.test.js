'use strict';
const {test}=require('node:test'), assert=require('node:assert/strict');
const {contactPhone,eligiblePaths,registrationPhoto,directSaved}=require('./matrimonial_direct_policy');
const {validateSaveRequest}=require('./profile_save_policy');
const {ownerSavePublication}=require('./matrimonial_owner_save_policy');
const owner={uid:'synthetic-owner-01',memberId:'10000001',gender:'Female',dob:'01/01/1995',maritalStatus:'Single',interestedInMarriage:'Yes',accountStatus:'active',accountActivated:true,phoneOwnershipVerified:true,mobile:'9876543210'};
const discoveryId='a'.repeat(24), candidateUid='census_'+discoveryId, photoPath='census-intake-private/synthetic-submission/'+'b'.repeat(16)+'.jpg';
const member={...owner,discoveryId,name:'Synthetic',status:'approved',directoryPermissionConfirmed:true,sourceSubmissionId:'synthetic-submission',photoPath};
const galleryPath=`specialized_photos/${owner.uid}/photo_1.jpg`;
const special={ownerUid:owner.uid,memberId:owner.memberId,type:'matrimonial',status:'published',publicationMode:'ownerSaveV34',directSharingVersion:'V36',directRegistrationPhotoPath:photoPath};
const paths=(o,s,m=member)=>eligiblePaths({owner:o,special:s,member:m,candidateUid});
test('verified eligible marriage opt-in recovers mobile even when legacy projection lacks it',()=>{
 assert.equal(contactPhone(owner,undefined,''),owner.mobile);
 for (const patch of [{interestedInMarriage:'No'},{directoryOptOut:true},{phoneOwnershipVerified:false},{matrimonialPhoneConsent:'No'},{accountActivated:false}]) assert.equal(contactPhone({...owner,...patch},undefined,''),'');
 assert.equal(contactPhone(owner,{contactVisibility:'Private'},owner.mobile),'');
});
test('V36 ordinary save authorizes exactly the owned registration fallback and mobile',()=>{
 assert.ok(validateSaveRequest({main:{},revision:1,bilingualFields:{},specialized:[{type:'matrimonial',revision:null,values:{listingRequest:'Owner Save',directSharingVersion:'V36'}}]},owner));
 assert.equal(ownerSavePublication(owner,{}, {directSharingVersion:'V36'}).directSharingVersion,'V36');
 assert.ok(directSaved(owner,special)); assert.equal(contactPhone(owner,special,''),owner.mobile);
 assert.equal(registrationPhoto(member,candidateUid),null); assert.equal(registrationPhoto(member,candidateUid,true),photoPath);
 assert.deepEqual(paths(owner,special),[photoPath]);
 for(const patch of [{directSharingVersion:'V35'},{directRegistrationPhotoPath:'wrong'},{ownerUid:'different-owner'},{status:'hidden'}]) assert.deepEqual(paths(owner,{...special,...patch}),[]);
 assert.deepEqual(paths(owner,special,{...member,uid:'different-owner'}),[]);
 assert.deepEqual(paths({...owner,interestedInMarriage:'No'},special),[]);
 assert.deepEqual(paths(null,special,{...member,uid:null,accountStatus:'censusOnly',accountActivated:false,activationStatus:'unclaimed'}),[]);
});
test('informed new photo upload is available for a draft without additional approval; hidden and old drafts remain private',()=>{
 const draft={...special,status:'draft',directPhotoPaths:[galleryPath],photoUrls:[galleryPath]};
 assert.deepEqual(paths(owner,draft),[]); assert.deepEqual(paths(owner,{...draft,directPhotoUploadVersion:1}),[galleryPath]);
 assert.deepEqual(paths(owner,{...draft,status:'hidden',directPhotoUploadVersion:1}),[]);
});
