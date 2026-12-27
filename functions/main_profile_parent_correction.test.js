'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {validRequest,plan}=require('./main_profile_parent_correction');
const owner={memberId:'01234567',dob:'01/01/2000',fatherAadhaar:'11111111',fatherName:'Old',fatherSurname:'Example',isFatherAlive:'Yes',dependentsPendingMemberIds:[]};
const target={memberId:'02222222',dob:'01/01/1960',status:'approved',gender:'Male',name:'New',surname:'Example'};
const correction={role:'Father',memberId:target.memberId,previewGiven:'New',previewSurname:'Example',alive:'Yes'};
const base={profile:owner,v2:owner,v4:{...owner,dependentMemberIds:[],dependentCount:0},target2:target,target4:target,targetClaim:{memberId:target.memberId,kind:'census',status:'unclaimed'},correction,now:new Date('2026-01-01')};
test('isolated parent correction payload only',()=>{
 const request={main:{parentCorrection:correction},revision:1,specialized:[],bilingualFields:{}};
 assert.ok(validRequest(request)); assert.equal(validRequest({...request,main:{...request.main,bio:'other'}}),false);
 assert.equal(validRequest({...request,main:{parentCorrection:{...correction,role:'Wife'}}}),false);
 assert.equal(validRequest({...request,main:{parentCorrection:{...correction,memberId:2222222}}}),false);
});
test('father correction updates only owner canonical fields and preserves leading zero',()=>{
 const p=plan(base);assert.ok(p);assert.equal(p.user.fatherAadhaar,target.memberId);assert.equal(p.fieldwise.fatherName,'New');assert.equal(p.user.memberId,undefined);assert.equal(p.registry.motherName,undefined);
});
test('mother correction retains combined name and split names',()=>{
 const o={...owner,motherName:'Old Example',motherAadhaar:'33333333',isMotherAlive:'Yes'};
 const m={...target,gender:'Female'};
 const p=plan({...base,profile:o,v2:{...o,motherGivenName:'Old',motherSurname:'Example'},v4:{...o,motherGivenName:'Old',motherSurname:'Example',dependentMemberIds:[],dependentCount:0},target2:m,target4:m,correction:{...correction,role:'Mother'}});
 assert.ok(p);assert.equal(p.user.motherName,'New Example');assert.equal(p.user.motherGivenName,'New');assert.equal(p.user.motherSurname,'Example');
});
test('rejects existing real old ID, stale census, wrong gender, insufficient age gap, death status, self, and preview mismatch',()=>{
 for(const patch of [{oldRecords:[{memberId:'11111111'}]},{v2:{...owner,fatherAadhaar:'33333333'}},{target4:{...target,gender:'Female'}},{target4:{...target,dob:'01/01/2001'}},{target4:{...target,isDeceased:true}},{correction:{...correction,alive:'No'}},{correction:{...correction,memberId:owner.memberId}},{correction:{...correction,previewGiven:'Wrong'}},{targetClaim:null}]) assert.equal(plan({...base,...patch}),null);
});
test('blocks old or new dependent reference until coordinated review',()=>{
 const o={...owner,dependentsPendingMemberIds:[owner.fatherAadhaar]};
 assert.equal(plan({...base,profile:o,v2:o,v4:{...o,dependentMemberIds:[owner.fatherAadhaar],dependentCount:1}}),null);
});
