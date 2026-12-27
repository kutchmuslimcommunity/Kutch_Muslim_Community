'use strict';
const {test}=require('node:test'),assert=require('node:assert/strict');
const {validateMediaRequest}=require('./specialized_write_policy');
const {directSaved,contactPhone,eligiblePaths,updatedDirectPhotoPaths}=require('./matrimonial_direct_policy');
const {validateSaveRequest}=require('./profile_save_policy');
const owner={uid:'synthetic-owner-01',memberId:'10000001',gender:'Female',dob:'1995-01-01',maritalStatus:'Single',interestedInMarriage:'Yes',accountStatus:'active',accountActivated:true,phoneOwnershipVerified:true,mobile:'9876543210'};
const path=n=>`specialized_photos/${owner.uid}/photo_${n}.jpg`;
const special={ownerUid:owner.uid,memberId:owner.memberId,type:'matrimonial',status:'published',publicationMode:'ownerSaveV34',directSharingVersion:'V35',photoUrls:[path(1),path(2)],directPhotoPaths:[path(1)]};
const gallery=(member,s)=>eligiblePaths({owner:member,special:s,member:null,candidateUid:'synthetic'});
test('V35 save is allowed for both eligible genders and publishes mobile without second approval',()=>{
 for (const gender of ['Male','Female']) {
 const member={...owner,gender};
 assert.ok(validateSaveRequest({main:{},revision:1,bilingualFields:{},specialized:[{type:'matrimonial',revision:null,values:{listingRequest:'Owner Save',directSharingVersion:'V35'}}]},member));
 assert.equal(directSaved(member,special),true);
 assert.equal(contactPhone(member,{...special,contactVisibility:'Private'},''),owner.mobile);
 }
});
test('legacy explicit private contact is not silently overridden',()=>assert.equal(contactPhone(owner,{...special,directSharingVersion:undefined,contactVisibility:'Private'},owner.mobile),''));
test('gallery includes only explicitly authorized current paths and rejects cross-owner and career files',()=>{
 assert.deepEqual(gallery(owner,special),[path(1)]);
 const forged='specialized_photos/different-owner/photo_1.jpg';
 assert.deepEqual(gallery(owner,{...special,photoUrls:[forged],directPhotoPaths:[forged]}),[]);
 assert.deepEqual(gallery(owner,{...special,ownerUid:'different-owner'}),[]);
});
test('opt-out removes gallery and unpublished profiles do not expose attachments',()=>{
 assert.deepEqual(gallery({...owner,interestedInMarriage:'No'},special),[]);
 assert.deepEqual(gallery(owner,{...special,status:'hidden'}),[]);
});
test('versioned new upload authorizes only newly added media; old clients do not publish new files',()=>{
 const base={type:'matrimonial',expectedRevision:1,photoUrls:[path(1),path(2),path(3)]};
 assert.deepEqual(updatedDirectPhotoPaths(special,validateMediaRequest(base,owner.uid)),[path(1)]);
 assert.deepEqual(updatedDirectPhotoPaths(special,validateMediaRequest({...base,directPhotoDisclosureVersion:1},owner.uid)),[path(1),path(3)]);
 assert.equal(validateMediaRequest({...base,directPhotoDisclosureVersion:2},owner.uid),null);
 assert.deepEqual(updatedDirectPhotoPaths(special,{photoUrls:[path(2)]}),[]);
});
