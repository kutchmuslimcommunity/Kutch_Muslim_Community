"use strict";
const {test}=require('node:test'), assert=require('node:assert/strict');
const {validateSaveRequest}=require('./profile_save_policy');
const {validateMediaRequest}=require('./specialized_write_policy');
const {ownerSavePublication}=require('./matrimonial_owner_save_policy');
const {matrimonialDirectoryOverlay}=require('./matrimonial_directory_overlay');
const {listingExtras,faithChoices}=require('./matrimonial_listing_fields');
const owner={uid:'synthetic-owner-01',memberId:'10000001',name:'Synthetic',surname:'Test',gender:'Female',dob:'1995-01-01',maritalStatus:'Single',interestedInMarriage:'Yes',accountStatus:'active',accountActivated:true,phoneOwnershipVerified:true};
const request=values=>({main:{},bilingualFields:{},revision:1,specialized:[{type:'matrimonial',revision:null,values:{listingRequest:'Owner Save',...values}}]});
const faith={faithListingVersion:'V34.4',selfNamaz:'Five daily prayers',selfIslamicEducation:'Maktab / Madresa',selfIslamicKnowledge:'Learning',selfHijab:'Usually',selfBurqa:'Sometimes',partnerBeard:'Full beard',partnerSalwarKurta:'Usually',partnerNamaz:'Any',partnerIslamicEducation:'Any',partnerIslamicKnowledge:'Basic'};
test('six distinct owner photos permitted, seventh and cross-owner/career paths rejected',()=>{
 const paths=Array.from({length:7},(_,i)=>`specialized_photos/${owner.uid}/photo_${i}.jpg`);
 const req={type:'matrimonial',expectedRevision:1,photoUrls:paths.slice(0,6)};
 assert.equal(validateMediaRequest(req,owner.uid).verifyPaths.length,6);
 assert.equal(validateMediaRequest({...req,photoUrls:paths},owner.uid),null);
 assert.equal(validateMediaRequest({...req,photoUrls:[...req.photoUrls.slice(0,5),paths[0]]},owner.uid),null);
 for(const p of ['specialized_photos/other-owner/photo_1.jpg',`specialized_photos/${owner.uid}/photo_career_1.jpg`]) assert.equal(validateMediaRequest({...req,photoUrls:[p]},owner.uid),null);
});
test('valid optional faith choices save for both genders and invalid gender options reject',()=>{
 assert.ok(validateSaveRequest(request(faith),owner));
 const male={...owner,gender:'Male'};
 assert.ok(validateSaveRequest(request({faithListingVersion:'V34.4',selfBeard:'Trimmed beard',selfSalwarKurta:'Sometimes',partnerHijab:'Any',partnerBurqa:'Usually'}),male));
 for(const v of [{selfBeard:'Full beard'},{partnerBurqa:'Usually'},{selfNamaz:'invented'},{partnerIslamicKnowledge:'invented'},{faithListingVersion:'invalid'}]) assert.equal(validateSaveRequest(request(v),owner),null);
 assert.equal(validateSaveRequest(request({selfHijab:'Usually'}),male),null);
});
test('faith choices remain optional, only explicit owner-save version projects, nondisclosure and gender mismatch suppressed',()=>{
 const projection={publicationMode:'ownerSaveV34',...faith,selfBurqa:'Prefer not to say',selfBeard:'Full beard'};
 assert.equal(listingExtras(projection,'Female').selfNamaz,'Five daily prayers');
 assert.equal(listingExtras(projection,'Female').selfBurqa,undefined);
 assert.equal(listingExtras(projection,'Female').selfBeard,undefined);
 assert.equal(listingExtras({...projection,faithListingVersion:undefined},'Female').selfNamaz,undefined);
 assert.equal(listingExtras({...projection,publicationMode:'legacy'},'Female').selfNamaz,undefined);
 assert.ok(validateSaveRequest(request({}),owner));
});
test('single adult parent can save valid child details, children remain private',()=>{
 const values={listingRequest:'Owner Save',...faith,hasChildren:'Yes',childrenDetails:[{gender:'Female',age:'0'},{gender:'Male',age:'12'}],weightKg:'65',incomeRange:'₹21,000 - ₹25,000',incomeDefaultInitialized:'Yes'};
 assert.ok(validateSaveRequest(request(values),owner));
 const pub=ownerSavePublication(owner,{},values);assert.equal(pub.status,'published');assert.equal(pub.reviewRequestStatus,'notRequired');
 const special={...values,...pub,ownerUid:owner.uid,memberId:owner.memberId,type:'matrimonial'};
 const result=matrimonialDirectoryOverlay({type:'matrimonial',id:'test'},owner.memberId,owner.uid,owner,special);
 assert.equal(result.selfNamaz,'Five daily prayers');assert.equal(result.partnerBeard,'Full beard');
 for(const key of ['childrenDetails','childrenCount','weightKg','incomeRange','incomeDefaultInitialized','faithListingVersion','photoUrls']) assert.equal(result[key],undefined,key);
 for(const child of [{gender:'X',age:'10'},{gender:'Female',age:'99'},{gender:'Male',age:''}]) assert.equal(validateSaveRequest(request({...values,childrenDetails:[child]}),owner),null);
 assert.equal(validateSaveRequest(request({...values,hasChildren:'No'}),owner),null);
});
test('typed weight is server bounded, no truncation or malformed numbers allowed',()=>{
 for(const v of ['2','3','24','251','500','1000','6.5','-60','abc']) assert.equal(validateSaveRequest(request({weightKg:v}),owner),null,v);
 for(const v of ['','25','65','250']) assert.ok(validateSaveRequest(request({weightKg:v}),owner),v);
});
test('registration income copied independently into allowed specialized field, no main updates',()=>{
 const parsed=validateSaveRequest(request({incomeRange:'₹21,000 - ₹25,000',currentlyEarning:'Yes',incomeDefaultInitialized:'Yes'}),owner);
 assert.ok(parsed);assert.deepEqual(parsed.main,{});assert.equal(parsed.specialized[0].values.incomeRange,'₹21,000 - ₹25,000');
 assert.equal(validateSaveRequest(request({incomeDefaultInitialized:'No'}),owner),null);
});
