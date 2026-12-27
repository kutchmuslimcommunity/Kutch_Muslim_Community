"use strict";
const test=require('node:test');const assert=require('node:assert/strict');
const {bloodOptIn,unclaimed,linkedOwner,contactPhone,directoryRow,registrationPath,eligiblePhotoPaths}=require('./blood_directory_policy');
const {censusDiscovery}=require('./census_directory_policy');const {publishedLegacyPhone}=require('./legacy_candidate_phone_policy');
const {parseQuickPreference}=require('./member_preferences_policy');
const now=new Date('2026-11-30T00:00:00Z');
const member={memberId:'12345678',discoveryId:'0123456789abcdef01234567',status:'approved',accountStatus:'censusOnly',accountActivated:false,activationStatus:'unclaimed',directoryPermissionConfirmed:true,name:'Test',surname:'Member',dob:'01/01/1995',gender:'Male',mobile:'9876543210',contactForBloodDonation:'Yes',bloodGroup:'AB+',sourceSubmissionId:'submission_01',photoPath:'census-intake-private/submission_01/0123456789abcdef.jpg'};
const uid='fakeUid_0001';const canonical={...member,uid,accountStatus:'active',accountActivated:true,activationStatus:'activated'};
const owner={...canonical,censusMemberId:member.memberId,phoneOwnershipVerified:true};
test('eligible census donor requires no account activation or extra approval',()=>{assert.ok(censusDiscovery(member,'blood',now));assert.ok(bloodOptIn(member,now));assert.ok(unclaimed(member));assert.equal(contactPhone(member),'9876543210');});
test('deceased, withdrawn, minor and invalid blood group fail closed',()=>{for(const patch of [{contactForBloodDonation:'No'},{directoryOptOut:true},{bloodDonorListingConsent:'No'},{isDeceased:true},{dob:'01/01/2015'},{dob:'01/01/1950'},{bloodGroup:'Unknown'},{suspended:true}]){assert.equal(bloodOptIn({...member,...patch},now),false);assert.equal(censusDiscovery({...member,...patch},'blood',now),null);}});
test('explicit phone withdrawal respected, verified opt-in legacy phone no second approval',()=>{assert.equal(contactPhone({...member,bloodDonorPhoneConsent:'No'}),'');assert.equal(contactPhone(member,{...owner,bloodDonorPhoneConsent:'No'}),'');assert.equal(publishedLegacyPhone({...owner,directoryPermissionConfirmed:undefined},'blood'),'9876543210');assert.equal(publishedLegacyPhone({...owner,contactForBloodDonation:'No'},'blood'),'');});
test('activated census source and verified owner must match',()=>{assert.ok(linkedOwner(owner,uid,canonical,'census',now));for(const patch of [{uid:'otherUid_123'},{memberId:'23456789'},{contactForBloodDonation:'No'},{bloodGroup:'O+'},{accountActivated:false},{directoryOptOut:true},{censusMemberId:'23456789'}])assert.equal(linkedOwner({...owner,...patch},uid,canonical,'census',now),false);});
test('donor Yes uses exact registration portrait without extra marker or activation',()=>{
 const args={member,source:'census',now};
 assert.deepEqual(eligiblePhotoPaths(args),[member.photoPath]);
 for(const patch of [{bloodRegistrationPhotoAuthorized:true},{gender:'Female'}])assert.deepEqual(eligiblePhotoPaths({...args,member:{...member,...patch}}),[member.photoPath]);
 for(const patch of [{bloodRegistrationPhotoAuthorized:false},{bloodDonorPhotoConsent:'No'},{contactForBloodDonation:'No'},{directoryOptOut:true},{photoPath:'census-intake-private/other/0123456789abcdef.jpg'},{photoPath:'member_profile_photos/fakeUid_0001/profile.jpg'},{photoPath:null}])assert.deepEqual(eligiblePhotoPaths({...args,member:{...member,...patch}}),[]);
});
test('linked donor uses current primary photo first and registration fallback without duplicate permission',()=>{
 const main=`member_profile_photos/${uid}/profile.jpg`;
 const args={owner,uid,member:canonical,source:'census',now};
 assert.deepEqual(eligiblePhotoPaths(args),[main,member.photoPath]);
 const next=`member_profile_photos/${uid}/photo_12345678-1234-1234-1234-123456789abc.jpg`;
 assert.deepEqual(eligiblePhotoPaths({...args,owner:{...owner,profilePhotoPath:next,bloodDirectoryPhotoPath:main}}),[next,member.photoPath]);
 assert.deepEqual(eligiblePhotoPaths({...args,owner:{...owner,bloodDirectoryPhotoPath:'member_profile_photos/otherUid_123/profile.jpg',profilePhotoPath:'member_profile_photos/otherUid_123/profile.jpg'}}),[main,member.photoPath]);
 for(const patch of [{bloodDonorPhotoConsent:'No'},{bloodDonorPhotoConsent:false},{contactForBloodDonation:'No'},{directoryOptOut:true},{uid:'otherUid_123'}])assert.deepEqual(eligiblePhotoPaths({...args,owner:{...owner,...patch}}),[]);
 assert.deepEqual(eligiblePhotoPaths({...args,member:{...canonical,bloodDonorPhotoConsent:'No'}}),[]);
 assert.deepEqual(eligiblePhotoPaths({...args,member:{...canonical,bloodRegistrationPhotoAuthorized:false}}),[main]);
});
test('legacy donor photo is limited to linked current primary portrait',()=>{
 const legacy={...owner,censusMemberId:undefined};const main=`member_profile_photos/${uid}/profile.jpg`;
 const args={owner:legacy,uid,source:'legacy',now};
 assert.deepEqual(eligiblePhotoPaths(args),[main]);
 assert.deepEqual(eligiblePhotoPaths({...args,owner:{...legacy,bloodDonorPhotoConsent:'No'}}),[]);
 assert.deepEqual(eligiblePhotoPaths({...args,owner:null}),[]);
});
test('bilingual output includes names only, no DOB, member ID or arbitrary profile fields',()=>{const record={name:'Test',surname:'Member',id:'blood_x',phone:'9876543210'};const source={...member,bilingualFields:{name:{originalText:'Test',nameEn:'Test',nameGu:'ટેસ્ટ'},surname:{originalText:'Member',nameEn:'Member',nameGu:'સભ્ય'}}};const row=directoryRow(record,source);assert.equal(row.nameGu,'ટેસ્ટ');assert.equal(row.surnameGu,'સભ્ય');assert.equal(row.memberId,undefined);assert.equal(row.dob,undefined);assert.equal(registrationPath(member),member.photoPath);});
test('informed quick-choice version is strictly blood Yes only',()=>{assert.equal(parseQuickPreference({key:'contactForBloodDonation',value:'Yes',revision:1,bloodPhotoDisclosureVersion:1}).bloodPhotoDisclosureVersion,1);for(const x of [{key:'lookingForJob',value:'Yes',bloodPhotoDisclosureVersion:1},{key:'contactForBloodDonation',value:'No',bloodPhotoDisclosureVersion:1},{key:'contactForBloodDonation',value:'Yes',bloodPhotoDisclosureVersion:2}])assert.equal(parseQuickPreference({...x,revision:1}),null);});
