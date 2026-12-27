"use strict";
const {test} = require('node:test'), assert = require('node:assert/strict');
const {validateSaveRequest, validateSpecialized} = require('./profile_save_policy');
const {productionPatch} = require('./main_profile_production_policy');
const {ownerSavePublication} = require('./matrimonial_owner_save_policy');
const {matrimonialDirectoryOverlay} = require('./matrimonial_directory_overlay');
const owner={uid:'synthetic-owner-01',memberId:'10000001',name:'Synthetic',surname:'Test',gender:'Female',dob:'1995-01-01',maritalStatus:'Single',interestedInMarriage:'Yes',accountStatus:'active',accountActivated:true,phoneOwnershipVerified:true};
const env={GCLOUD_PROJECT:'kutchmuslimcommunity-12f45',KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID:'kutchmuslimcommunity-12f45',KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION:'true',KMC_ENABLE_MATRIMONIAL_PROFILE_PRODUCTION:'true'};
const values={listingRequest:'Owner Save',heightUnit:'cm',heightCm:'165',weightKg:'60',partnerAgeMin:'25',partnerAgeMax:'40'};
const request=(v=values)=>({main:{},bilingualFields:{},revision:1,specialized:[{type:'matrimonial',revision:null,values:v}]});
test('production allows matrimonial-only save independently of Career and registration',()=>{
 const parsed=validateSaveRequest(request(),owner); assert.ok(parsed); assert.deepEqual(productionPatch(parsed,owner,owner,owner,env),{registry:{},fieldwise:{}});
 assert.equal(productionPatch(parsed,owner,owner,owner,{...env,KMC_ENABLE_MATRIMONIAL_PROFILE_PRODUCTION:'false'}),null);
 assert.equal(productionPatch(parsed,owner,owner,owner,{...env,GCLOUD_PROJECT:'wrong-project'}),null);
 assert.equal(productionPatch({...parsed,main:{monthlyIncome:'No Income'}},owner,owner,owner,env),null);
 assert.equal(productionPatch({...parsed,specialized:[...parsed.specialized,{type:'doctor',values:{}}]},owner,owner,owner,env),null);
});
test('weight optional and bounded, age range and height modes validated',()=>{
 for(const weightKg of ['', '25','60','250']) assert.ok(validateSaveRequest(request({...values,weightKg}),owner));
 for(const weightKg of ['24','251','60.5','text','-1']) assert.equal(validateSaveRequest(request({...values,weightKg}),owner),null);
 assert.equal(validateSaveRequest(request({...values,partnerAgeMin:'41'}),owner),null);
 assert.equal(validateSaveRequest(request({...values,heightFeet:'5'}),owner),null);
 assert.ok(validateSaveRequest(request({...values,heightUnit:'ft',heightCm:'',heightFeet:'5',heightInches:'6'}),owner));
});
test('weight, income and photos stay private while eligible profile publishes',()=>{
 const publication=ownerSavePublication(owner,{},values); assert.equal(publication.status,'published');
 const special={ownerUid:owner.uid,memberId:owner.memberId,type:'matrimonial',...values,...publication,photoUrls:['private'],incomeRange:'private'};
 const result=matrimonialDirectoryOverlay({type:'matrimonial',id:'synthetic'},owner.memberId,owner.uid,owner,special);
 assert.equal(result.heightCm,'165'); assert.equal(result.weightKg,undefined); assert.equal(result.incomeRange,undefined); assert.equal(result.photoUrls,undefined);
});
test('no eligibility bypass for underage, opt-out or married female',()=>{
 for(const patch of [{dob:'2015-01-01'},{interestedInMarriage:'No'},{maritalStatus:'Married'}]) assert.equal(validateSaveRequest(request(),{...owner,...patch}),null);
});
