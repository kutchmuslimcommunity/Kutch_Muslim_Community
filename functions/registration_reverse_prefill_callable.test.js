"use strict";
const test=require("node:test"),assert=require("node:assert/strict"),Module=require("node:module");
const originalLoad=Module._load;
class HttpsError extends Error { constructor(code,message){super(message);this.code=code;} }
Module._load=function(id,parent,isMain){
  if(id==="firebase-functions/v2/https") return {onCall:(options,handler)=>handler,HttpsError};
  if(id==="firebase-admin/firestore") return {getFirestore:()=>null,Timestamp:{fromMillis:v=>v}};
  return originalLoad.call(this,id,parent,isMain);
};
const {createRegistrationReversePrefillCallable}=require("./registration_reverse_prefill");
Module._load=originalLoad;
const env={GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",GOOGLE_CLOUD_PROJECT:"kutchmuslimcommunity-12f45",
  KMC_CENSUS_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",
  KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1:"true",KMC_ENABLE_REGISTRATION_REVERSE_PREFILL_V1:"true",KMC_CENSUS_RATE_SALT:"X".repeat(32)};
const memberId="64271835", owner="51357924";
const person={memberId:owner,status:"approved",name:"TestOwner",surname:"Example",gender:"Male",
  wifeAadhaar:memberId,wifeName:"TestPartner",wifeSurname:"Example"};
function fixture({v2={[owner]:person},v4={},users={}}={}) {
  const tables={enterpriseCensusMembersV2:v2,enterpriseCensusMembersV4:v4,users};const rate=new Map();
  function coll(name){return {doc(id){return { _id:id,async get(){const row=tables[name]?.[id];
    return {exists:!!row,data:()=>row};}, collection(sub){return {doc(key){return {async get(){
      const record=tables[name]?.[id]?.__dependents?.[key];return {exists:!!record,data:()=>record};}};}};}};},
    where(field,operator,value){return {limit(n){return {async get(){return {docs:Object.entries(tables[name]||{})
      .filter(([key,row])=>operator==="array-contains"?row[field]?.includes(value):row[field]===value)
      .slice(0,n).map(([id,row])=>({id,data:()=>row,ref:{collection:()=>({doc:key=>({get:async()=>{
        const r=row.__dependents?.[key];return {exists:!!r,data:()=>r};}})})}}))};}};}};}};}
  return {collection:coll,runTransaction:async fun=>fun({get:async ref=>({data:()=>rate.get(ref._id)}),set:(ref,data)=>rate.set(ref._id,data)})};
}
function call(db,data={memberId,givenName:"TestPartner",surname:"Example"}) {
  const prev={};for(const k of Object.keys(env)){prev[k]=process.env[k];process.env[k]=env[k];}
  const fn=createRegistrationReversePrefillCallable({db});
  const result=fn({data,rawRequest:{ip:"203.0.113.24"}});
  return result.finally(()=>Object.entries(prev).forEach(([k,v])=>v===undefined?delete process.env[k]:process.env[k]=v));
}
test("returns an unverified spouse suggestion from prior registration",async()=>{
  const r=await call(fixture());
  assert.equal(r.found,true);assert.equal(r.gender,"Female");assert.equal(r.maritalStatus,"Married");
  assert.equal(r.suggestions[0].relation,"Husband");assert.equal(r.suggestions[0].memberId,owner);
  assert.equal(r.suggestions[0].mobile,undefined);
});
test("does not reveal a name-mismatched person's spouse",async()=>{
  const r=await call(fixture(),{memberId,givenName:"Someone else",surname:"Example"});
  assert.equal(r.found,false);assert.equal(r.suggestions,undefined);
});
test("verified legacy user reference can suggest a spouse without exposing private fields",async()=>{
  const legacy = {...person,status:undefined,accountActivated:true,phoneOwnershipVerified:true,
    mobile:"9000000000"};
  const r=await call(fixture({v2:{},users:{[owner]:legacy}}));
  assert.equal(r.found,true);
  assert.equal(r.suggestions[0].givenName,"TestOwner");
  assert.equal(r.suggestions[0].mobile,undefined);
});
test("already registered member is not prefilled from other users",async()=>{
  const r=await call(fixture({v2:{[owner]:person,[memberId]:{memberId,status:"approved"}}}));
  assert.deepEqual(r,{found:false,reason:"already-registered"});
});
