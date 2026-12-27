'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {validRequest,plan}=require('./main_profile_family_self_service');
const draft=(originalText,nameGu='')=>({originalText,nameEn:originalText,nameGu,sourceLanguage:originalText?'en':'undetermined',counterpartStatus:nameGu?'manual':'pending'});
const owner={memberId:'01234567',gender:'Male',maritalStatus:'Married',surname:'Example',dob:'01/01/1990',fatherAadhaar:'01111111',fatherName:'Old',wifeAadhaar:'03333333',wifeName:'Old',dependentsPendingMemberIds:[]};
const v4={...owner,dependentMemberIds:[],dependentCount:0};
const baseEdit={role:'Father',memberId:'02222222',givenName:'New',surname:'Example',alive:'Yes',fatherMobile:'',bilingualFields:{givenName:draft('New','નવું'),surname:draft('Example','ઉદાહરણ')}};
const request=e=>({main:{familyReferenceEdit:e},bilingualFields:{},revision:1,specialized:[]});
const p=(e=baseEdit,patch={})=>plan({profile:owner,v2:owner,v4,e,...patch});
test('allow only explicit owner reference fields; Gujarati preserved, no identity mutation',()=>{
 assert.ok(validRequest(request(baseEdit))); assert.ok(!validRequest(request({...baseEdit,uid:'other'})));assert.ok(!validRequest(request({...baseEdit,memberId:2222222})));assert.ok(!validRequest(request({...baseEdit,bilingualFields:{...baseEdit.bilingualFields,givenName:draft('New','Wrong')}})));
 const out=p();assert.ok(out);assert.equal(out.user.fatherAadhaar,'02222222');assert.equal(out.user['bilingualFields.fatherName'].nameGu,'નવું');assert.equal(out.fieldwise.fatherSurname_gujarati,'ઉદાહરણ');assert.equal(out.user.memberId,undefined);assert.equal(out.registry.uid,undefined);
});
test('manual correction, including historical parent without ID and no manual approval',()=>{
 const out=p({...baseEdit,memberId:'',alive:'No'});assert.ok(out);assert.equal(out.user.fatherAadhaar,'');assert.equal(out.user.isFatherAlive,'No');assert.equal(out.user.fatherMobile,'');
 assert.ok(p(baseEdit,{v2:{...owner,fatherAadhaar:'04444444'}}));
});
test('mother retains separate name, surname and combined Gujarati spelling',()=>{
 const out=p({...baseEdit,role:'Mother'});assert.ok(out);assert.equal(out.user.motherName,'New Example');assert.equal(out.fieldwise.motherName_gujarati,'નવું ઉદાહરણ');assert.equal(out.fieldwise.motherGivenName,'New');
});
test('spouse correction may replace old recorded ID; validates known new identity',()=>{
 const e={...baseEdit,role:'Wife',alive:''}; const target={memberId:e.memberId,gender:'Female',dob:'01/01/1991',husbandAadhaar:owner.memberId};
 assert.ok(p(e,{records:[target]}));assert.equal(p(e,{records:[{...target,gender:'Male'}]}),null);assert.equal(p(e,{records:[{...target,husbandAadhaar:'09999999'}]}),null);assert.equal(p(e,{records:[{...target,dob:'01/01/2020'}]}),null);
});
test('reject self, other role duplicate, wrong role, unrelated claim, and target parent cycle',()=>{
 assert.equal(p({...baseEdit,memberId:owner.memberId}),null);assert.equal(p({...baseEdit,memberId:owner.wifeAadhaar}),null);assert.equal(p({...baseEdit,role:'Husband',alive:''}),null);assert.equal(p(baseEdit,{claim:{memberId:baseEdit.memberId,kind:'census',status:'active'}}),null);assert.equal(p(baseEdit,{records:[{memberId:baseEdit.memberId,gender:'Male',fatherAadhaar:owner.memberId}]}),null);
});
test('owner can correct a previously verified dependent reference; unrelated rows untouched',()=>{
 const old=owner.fatherAadhaar, other='05555555';
 const o={...owner,dependentsPendingMemberIds:[old,other],dependentsVerifiedMemberIds:[old,other],dependentNamesById:{[old]:'Old Example',[other]:'Child Example'},dependentRelationsById:{[old]:'Father',[other]:'Son'}};
 const oldDoc={memberId:old,parentMemberId:owner.memberId,registrationSchemaVersion:4,position:0,relationship:'Father',fullName:'Old Example',verifiedIdentity:true};
 const args={profile:o,v2:o,v4:{...o,dependentMemberIds:[old,other],dependentCount:2},oldDoc};
 const out=p(baseEdit,args);assert.ok(out);assert.deepEqual(out.fieldwise.dependentMemberIds,[baseEdit.memberId,other]);assert.deepEqual(out.user.dependentsVerifiedMemberIds,[other]);assert.equal(out.dependent.data.verifiedIdentity,false);assert.equal(out.registry.dependentNamesById[other],'Child Example');
 const dead=p({...baseEdit,alive:'No'},args);assert.ok(dead);assert.deepEqual(dead.fieldwise.dependentMemberIds,[other]);assert.deepEqual(dead.dependent.positions,[{id:other,position:0}]);assert.equal(dead.dependent.remove,true);
});


// Synthetic identifiers only. Regression for a partially corrected V2
// record with an intact, owner-scoped old V4 dependent document.
test('reconcile only an explicitly corrected spouse missing from V2',()=>{
  const old=owner.wifeAadhaar, next='06666666', a='07777777', b='08888888';
  const e={...baseEdit,role:'Wife',alive:'',memberId:next};
  const ids=[a,old,b];
  const o={...owner,dependentsPendingMemberIds:ids,
    dependentsVerifiedMemberIds:[a,old,b],
    dependentNamesById:{[a]:'First Child',[old]:'Old Example',[b]:'Second Child'},
    dependentRelationsById:{[a]:'Son',[old]:'Wife',[b]:'Daughter'},
    dependentDetails:[{memberId:a,name:'First Child',relation:'Son'},{memberId:old,name:'Old Example',relation:'Wife'},{memberId:b,name:'Second Child',relation:'Daughter'}]};
  const v2={...o,wifeAadhaar:next,dependentsPendingMemberIds:[a,b],
    dependentNamesById:{[a]:'First Child',[b]:'Second Child'},
    dependentRelationsById:{[a]:'Son',[b]:'Daughter'}};
  const v4={...o,dependentMemberIds:ids,dependentCount:3};
  const oldDoc={memberId:old,parentMemberId:owner.memberId,registrationSchemaVersion:4,position:1,relationship:'Wife',fullName:'Old Example'};
  const records=[{memberId:next,gender:'Female',dob:'01/01/1991',husbandAadhaar:owner.memberId}];
  const args={profile:o,v2,v4,e,oldDoc,records};
  const out=plan(args);assert.ok(out);
  assert.deepEqual(out.fieldwise.dependentMemberIds,[a,next,b]);
  assert.equal(out.fieldwise.dependentCount,3);
  assert.equal(out.registry.wifeAadhaar,next);
  assert.equal(out.user.wifeAadhaar,next);
  assert.equal(out.fieldwise.wifeAadhaar,next);
  assert.equal(out.registry.dependentRelationsById[next],'Wife');
  assert.equal(out.registry.dependentNamesById[a],'First Child');
  assert.equal(out.registry.dependentNamesById[b],'Second Child');
  assert.equal(out.registry.dependentRelationsById[old],undefined);
  assert.deepEqual(out.user.dependentsVerifiedMemberIds,[a,b]);
  assert.equal(out.dependent.old,old);
  assert.equal(out.dependent.next,next);
  assert.equal(out.dependent.data.position,1);
  assert.equal(out.dependent.data.verifiedIdentity,false);
  assert.deepEqual(require('./main_profile_dependent_policy').oldIds(
        {...o,...out.user},{...v2,...out.registry},{...v4,...out.fieldwise}),[a,next,b]);
      assert.deepEqual(o.dependentsPendingMemberIds,ids);
  assert.equal(v2.dependentsPendingMemberIds.length,2);
  // Never silently accept another missing dependent, an unrelated map
  // change, a mismatched document, a collision, or an unknown new target.
  assert.equal(plan({...args,v2:{...v2,dependentsPendingMemberIds:[a]}}),null);
  assert.equal(plan({...args,v2:{...v2,dependentNamesById:{...v2.dependentNamesById,[a]:'Different'}}}),null);
  assert.equal(plan({...args,v4:{...v4,dependentMemberIds:[old,a,b]}}),null);
  assert.equal(plan({...args,oldDoc:undefined}),null);
  assert.equal(plan({...args,newDoc:{memberId:next}}),null);
  assert.equal(plan({...args,records:[]}),null);
  assert.equal(plan({...args,records:[{...records[0],husbandAadhaar:'09999999'}]}),null);
});
