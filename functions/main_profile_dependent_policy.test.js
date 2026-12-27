"use strict";
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {enabled,oldIds,planDependentUpdate}=require('./main_profile_dependent_policy');
const {validateMainChanges}=require('./profile_save_policy');
const owner={memberId:'01234567',gender:'Male',dob:'01/01/1990',surname:'Example',monthlyIncome:'Above ₹1L',occupation:'Business',maritalStatus:'Married',dependentsPendingMemberIds:[]};
const v4={...owner,dependentMemberIds:[],dependentCount:0};
const row={memberId:'08765432',name:'Test Example',givenName:'Test',surname:'Example',relation:'Son'};
const target={memberId:row.memberId,gender:'Male'};
const plan=(options={})=>planDependentUpdate({rows:[row],profile:owner,v2:owner,v4,previousDocs:new Map(),targets:new Map([[row.memberId,[target]]]),...options});
test('new dependent: exact ID, independent fields, no verified relationship',()=>{
 const p=plan(); assert.ok(p); assert.deepEqual(p.fieldwise,{dependentCount:1,dependentMemberIds:[row.memberId]});
 assert.equal(p.registry.dependentGivenNamesById[row.memberId],'Test'); assert.equal(p.writes[0].create,true);
 assert.equal(p.writes[0].patch.verifiedIdentity,false); assert.equal(p.user.dependentDetails[0].registered,false);
 assert.equal(p.user.dependentBilingualGivenNamesById[row.memberId].nameEn,'Test');
});
test('new dependency requires correct surname, gender, unique IDs, eligibility and living status',()=>{
 for(const r of [{...row,surname:'Different',name:'Test Different'},{...row,relation:'Husband'}, {...row,memberId:owner.memberId}])
   assert.equal(plan({rows:[r]}),null);
 assert.equal(plan({rows:[row,row]}),null);
 for(const t of [{...target,gender:'Female'},{...target,isDeceased:true},{...target,gender:''}])
   assert.equal(plan({targets:new Map([[row.memberId,[t]]])}),null);
 assert.equal(plan({nextOwner:{...owner,monthlyIncome:'No Income'}}),null);
});
test('unknown identity can remain self-reported, never verified',()=>{
 const p=plan({targets:new Map([[row.memberId,[]]])}); assert.ok(p); assert.equal(p.user.dependentDetails[0].registered,false);
});
test('existing inconsistent or independently corrected projection refuses write',()=>{
 assert.equal(plan({v4:{...v4,dependentCount:1}}),null);
 assert.equal(plan({v2:{...owner,dependentsPendingMemberIds:['00000001']}}),null);
 assert.equal(plan({v2:{...owner,surname:'Different'}}),null);
 assert.equal(plan({previousDocs:new Map([[row.memberId,{memberId:row.memberId}]])}),null);
});
test('deceased parent and known family ID conflict rejected',()=>{
 const parent={...owner,isMotherAlive:'No',motherAadhaar:row.memberId};
 assert.equal(plan({profile:parent,v2:parent,v4:{...v4,...parent},nextOwner:parent}),null);
 const p={...owner,fatherAadhaar:row.memberId};
 assert.equal(plan({profile:p,v2:p,v4:{...v4,...p},nextOwner:p}),null);
});
test('explicit owner removal revokes the previous link; targets only existing subdocument',()=>{
 const p=plan(); const before={...owner,...p.registry}; const d={...p.writes[0].patch};
 const base={rows:[],profile:before,v2:before,v4:{...v4,...p.fieldwise},nextOwner:before,previousDocs:new Map([[row.memberId,d]])};
 assert.deepEqual(plan(base).deletes,[row.memberId]);
 assert.deepEqual(plan({...base,previousDocs:new Map([[row.memberId,{...d,verifiedIdentity:true}]])}).deletes,[row.memberId]);
});
test('unchanged canonical name and bilingual maps are preserved verbatim',()=>{
 const p=plan(); const before={...owner,...p.registry}; const d=p.writes[0].patch;
 const result=plan({profile:before,v2:before,v4:{...v4,...p.fieldwise},nextOwner:before,previousDocs:new Map([[row.memberId,d]])});
 assert.ok(result); assert.deepEqual(result.registry,p.registry); assert.equal(result.writes.length,0);
 const corrected={...d,givenName_gujarati:'અલગ'};
 assert.equal(plan({profile:before,v2:before,v4:{...v4,...p.fieldwise},nextOwner:before,previousDocs:new Map([[row.memberId,corrected]])}),null);
});
test('explicit production gate and old request compatibility',()=>{
 assert.equal(enabled({}),false);assert.equal(enabled({KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION:'true',KMC_ENABLE_CENSUS_DISCOVERY_V3:'true',KMC_CENSUS_STAGING_PROJECT_ID:'kutchmuslimcommunity-12f45'}),true);
 const parsed=validateMainChanges({dependentDetails:[{...row,registered:true}]},owner); assert.ok(parsed); assert.equal(parsed.dependentDetails[0].registered,false);assert.equal(parsed.dependentDetails[0].givenName,'Test');
 assert.equal(oldIds(owner,owner,v4).length,0);
});

test('manual bilingual components are preserved and full translation is composed',()=>{
 const givenName={originalText:'Test',nameEn:'Test',nameGu:'પરીક્ષણ',sourceLanguage:'en',counterpartStatus:'manual'};
 const surname={originalText:'Example',nameEn:'Example',nameGu:'ઉદાહરણ',sourceLanguage:'en',counterpartStatus:'manual'};
 const parsed=validateMainChanges({dependentDetails:[{...row,bilingualFields:{givenName,surname}}]},owner);
 assert.ok(parsed);const p=plan({rows:parsed.dependentDetails});assert.ok(p);
 assert.equal(p.registry.dependentBilingualNamesById[row.memberId].nameGu,'પરીક્ષણ ઉદાહરણ');
 assert.equal(p.writes[0].patch.givenName_gujarati,'પરીક્ષણ');
 assert.equal(validateMainChanges({dependentDetails:[{...row,bilingualFields:{givenName:{...givenName,nameGu:'English'}}}]},owner),null);
});
