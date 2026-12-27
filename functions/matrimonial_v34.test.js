"use strict";
const test = require('node:test'), assert = require('node:assert/strict');
const {ownerSavePublication,validOwnerSaveDetails} = require('./matrimonial_owner_save_policy');
const {matrimonialDirectoryOverlay,privateSafeMatrimonialBase,matrimonialBaseEligible} = require('./matrimonial_directory_overlay');
const {safeListingText,listingExtras} = require('./matrimonial_listing_fields');
const {validateSpecialized} = require('./profile_save_policy');
const now = new Date('2026-11-29T12:00:00Z');
const uid='synthetic-owner-01', memberId='10000001';
const owner={uid,memberId,name:'Synthetic',surname:'Test',gender:'Female',dob:'1995-01-01',maritalStatus:'Single',interestedInMarriage:'Yes',accountStatus:'active',accountActivated:true,phoneOwnershipVerified:true};
const base={id:'synthetic-row',uid,type:'matrimonial',name:'Synthetic',age:31,phone:'private',mobile:'private',childrenDetails:[{age:5}],memberId};
const values={listingRequest:'Owner Save',publicAbout:'I enjoy reading.',publicExpectations:'Shared values.',partnerEmployment:'Any',partnerChildrenPreference:'Discuss',willingToRelocate:'No',partnerEducation:'Graduate',partnerLocationScope:'Kutch',partnerLocation:'Bhuj',partnerAgeMin:'25',partnerAgeMax:'40',heightUnit:'cm',heightCm:'165'};
const special=(v={})=>({ownerUid:uid,memberId,type:'matrimonial',...values,...v,...ownerSavePublication(owner,{}, {...values,...v},now)});
test('ordinary owner save publishes even empty optional fields without review or photo approval',()=>{
 const publication=ownerSavePublication(owner,{}, {},now); assert.equal(publication.status,'published'); assert.equal(publication.reviewRequestStatus,'notRequired'); assert.equal(publication.photoConsent,'No'); assert.equal(publication.contactVisibility,'Private');
});
test('valid new specialized fields pass server write contract',()=>{
 assert.ok(validateSpecialized([{type:'matrimonial',revision:null,values}],owner,{},now));
 for(const invalid of [{partnerEmployment:'invented'},{partnerChildrenPreference:'invented'},{willingToRelocate:'invented'},{partnerAgeMin:'41'},{publicAbout:'Call 99999 99999'}]) assert.equal(validateSpecialized([{type:'matrimonial',revision:null,values:{...values,...invalid}}],owner,{},now),null);
});
test('new public fields overlay census card while private details are excluded',()=>{
 const result=matrimonialDirectoryOverlay(base,memberId,uid,owner,special({about:'old private',familyIntroduction:'private',childrenDetails:[],photoUrls:['private'],mobile:'private',incomeRange:'private'}),now);
 for(const k of ['publicAbout','publicExpectations','partnerEmployment','partnerEducation','partnerChildrenPreference','willingToRelocate','partnerLocation','heightCm']) assert.ok(result[k],k);
 for(const k of ['about','familyIntroduction','childrenDetails','photoUrls','mobile','phone','incomeRange','memberId']) assert.equal(Object.hasOwn(result,k),false,k);
 assert.equal(result.verified,false);
});
test('no specialized data until informed save, and base census still works',()=>{
 const pending={...special(),status:'draft'}; assert.equal(matrimonialDirectoryOverlay(base,memberId,uid,owner,pending,now).publicAbout,undefined);
 const census={...owner,accountStatus:undefined,accountActivated:false,phoneOwnershipVerified:false}; assert.ok(matrimonialBaseEligible(census,now)); assert.equal(privateSafeMatrimonialBase(base).phone,undefined);
 assert.equal(listingExtras({publicAbout:'private legacy',about:'private'}).publicAbout,undefined);
});
test('opt out, underage, suspended, deceased, married female suppress current listing',()=>{
 for(const patch of [{interestedInMarriage:'No'},{directoryOptOut:true},{directoryPermissionConfirmed:false},{dob:'2015-01-01'},{suspended:true},{isAlive:false},{maritalStatus:'Married'}]) {
  assert.equal(ownerSavePublication({...owner,...patch},{},values,now).status,'hidden');
  assert.equal(matrimonialDirectoryOverlay(base,memberId,uid,{...owner,...patch},special(),now),null);
 }
});
test('only safe, matching translation is emitted; old notes are not reused',()=>{
 const publicAbout='I enjoy reading.'; const doc={publicationMode:'ownerSaveV34',publicAbout,bilingualFields:{publicAbout:{originalText:publicAbout,nameEn:publicAbout,nameGu:'મને વાંચન ગમે છે.'}}};
 assert.equal(listingExtras(doc).publicAboutGu,'મને વાંચન ગમે છે.'); assert.equal(listingExtras({...doc,publicAbout:'New text'}).publicAboutGu,undefined);
 assert.equal(listingExtras({...doc,bilingualFields:{publicAbout:{originalText:publicAbout,nameGu:'૯૯૯૯૯ ૯૯૯૯૯'}}}).publicAboutGu,undefined);
});
test('obvious phone, IDs, contact links and email patterns rejected in either script',()=>{
 for(const v of ['99999 99999','૯૯૯૯૯ ૯૯૯૯૯','ID 10000001','mail@example.test','https://example.test','wa.me/test']) assert.equal(safeListingText(v),false,v);
 assert.ok(safeListingText('I enjoy sports and reading.'));
 assert.equal(validOwnerSaveDetails(owner,{...values,bilingualFields:{publicAbout:{originalText:values.publicAbout,nameEn:values.publicAbout,nameGu:'૯૯૯૯૯ ૯૯૯૯૯'}}}),false);
});
test('wrong owner never receives another specialized overlay',()=>{
 const result=matrimonialDirectoryOverlay(base,memberId,uid,{...owner,uid:'synthetic-other-01'},special(),now);
 assert.equal(result.publicAbout,undefined); assert.equal(result.phone,undefined);
});
test('region outside Kutch suppresses contradictory taluka',()=>{
 const result=matrimonialDirectoryOverlay(base,memberId,uid,owner,special({partnerLocationScope:'Gujarat'}),now);
 assert.equal(result.partnerLocationScope,'Gujarat'); assert.equal(result.partnerLocation,undefined);
});
