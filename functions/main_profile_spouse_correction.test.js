'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {validRequest,context,plan}=require('./main_profile_spouse_correction');
const owner={memberId:'01234567',gender:'Male',maritalStatus:'Married',surname:'Example',wifeAadhaar:'11111111',wifeName:'Old',wifeSurname:'Example',dependentsPendingMemberIds:[]};
const target={memberId:'02222222',gender:'Female',status:'approved',dob:'01/01/1990',name:'New',surname:'Example',husbandAadhaar:owner.memberId};
const correction={memberId:target.memberId,previewGiven:'New',previewSurname:'Example'};
const base={profile:owner,v2:owner,v4:{...owner,dependentMemberIds:[],dependentCount:0},target2:target,target4:target,targetClaim:{memberId:target.memberId,kind:"census",status:"unclaimed"},correction};
test('isolated request only; rejects arbitrary keys, wrong ID and mixed changes',()=>{
 const data={main:{spouseCorrection:correction},revision:12,specialized:[],bilingualFields:{}};
 assert.ok(validRequest(data)); assert.ok(!validRequest({...data,main:{...data.main,bio:'x'}}));
 assert.ok(!validRequest({...data,main:{spouseCorrection:{...correction,memberId:2222222}}}));
 assert.ok(!validRequest({...data,revision:null}));
});
test('correct owner spouse references only and preserve leading zero',()=>{
 const p=plan(base);assert.ok(p);assert.equal(p.user.wifeAadhaar,'02222222');assert.equal(p.fieldwise.wifeName,'New');assert.equal(p.registry.wifeSurname,'Example');assert.equal(p.dependent,null);assert.equal(p.user.memberId,undefined);
});
test('reject conflicting, stale, self, wrong gender, deceased, underage and reciprocal old spouse',()=>{
 for(const patch of [{v2:{...owner,wifeAadhaar:'33333333'}},{target4:{...target,gender:'Male'}},{target4:{...target,isDeceased:true}},{target4:{...target,dob:'01/01/2020'}},{target4:{...target,husbandAadhaar:'33333333'}},{oldTargets:[{husbandAadhaar:owner.memberId}]},{correction:{...correction,previewGiven:'Wrong'}},{correction:{...correction,memberId:owner.memberId}},{targetUsers:[target,target]}]) assert.equal(plan({...base,...patch}),null);
});
test('unverified dependent is corrected without touching other rows or promoting identity',()=>{
 const old=owner.wifeAadhaar, other='33333333';
 const o={...owner,dependentsPendingMemberIds:[old,other],dependentRelationsById:{[old]:'Wife',[other]:'Son'},dependentNamesById:{[old]:'Old Example',[other]:'Child Example'},dependentGivenNamesById:{[old]:'Old',[other]:'Child'},dependentSurnamesById:{[old]:'Example',[other]:'Example'}};
 const oldDoc={memberId:old,parentMemberId:o.memberId,registrationSchemaVersion:4,relationship:'Wife',givenName:'Old',surname:'Example',fullName:'Old Example',verifiedIdentity:false,position:0};
 const args={...base,profile:o,v2:o,v4:{...o,dependentCount:2,dependentMemberIds:[old,other]},oldDoc};
 const p=plan(args);assert.ok(p);assert.deepEqual(p.fieldwise.dependentMemberIds,[target.memberId,other]);assert.equal(p.registry.dependentNamesById[other],'Child Example');assert.equal(p.dependent.old,old);assert.equal(p.dependent.data.verifiedIdentity,false);assert.equal(p.registry.dependentNamesById[old],undefined);
 assert.equal(plan({...args,oldDoc:{...oldDoc,verifiedIdentity:true}}),null);assert.equal(plan({...args,newDoc:{memberId:target.memberId}}),null);
});
test('husband correction and wife dependent-only fallback',()=>{
 const female={...owner,gender:'Female',husbandAadhaar:'11111111',husbandName:'Old',husbandSurname:'Example'};
 const male={...target,gender:'Male',wifeAadhaar:female.memberId};
 const p=plan({...base,profile:female,v2:female,v4:{...female,dependentCount:0,dependentMemberIds:[]},target2:male,target4:male});assert.ok(p);assert.equal(p.user.husbandAadhaar,target.memberId);
 const fallback={...owner,wifeAadhaar:'',dependentsPendingMemberIds:['11111111'],dependentRelationsById:{'11111111':'Wife'}};
 assert.equal(context(fallback,fallback,{...fallback,dependentCount:1,dependentMemberIds:['11111111']}).old,'11111111');
});
