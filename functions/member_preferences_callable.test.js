"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const load = Module._load;
class HttpsError extends Error { constructor(code, message) { super(message); this.code = code; } }
let create;
try {
  Module._load = function(id, ...args) {
    if (id === "firebase-functions/v2/https") return {onCall:(opts, handler)=>{assert.equal(opts.enforceAppCheck,true);return handler;}, HttpsError};
    if (id === "firebase-admin/firestore") return {FieldValue:{serverTimestamp:()=>"serverTime"}};
    if (id === "firebase-admin/auth") return {};
    return load.call(this,id,...args);
  };
  create = require("./member_preferences").createQuickPreferenceCallable;
} finally { Module._load = load; }
const {censusDiscovery} = require("./census_directory_policy");
const PROJECT = "kutchmuslimcommunity-12f45", UID = "example-account-uid", ID = "01234567";
const owner = {uid:UID,memberId:ID,censusMemberId:ID,mobile:"9876543210",name:"Example",dob:"01/01/1990",gender:"Female",maritalStatus:"Single",bloodGroup:"B+",status:"approved",accountStatus:"active",activationStatus:"active",accountActivated:true,phoneOwnershipVerified:true,registrationSchemaVersion:4,directoryPermissionConfirmed:true,discoveryId:"aaaaaaaaaaaaaaaaaaaaaaaa",lookingForJob:"No",interestedInMarriage:"No",contactForBloodDonation:"No"};
const userPath = `users/${UID}`, v2Path = `enterpriseCensusMembersV2/${ID}`, v4Path = `enterpriseCensusMembersV4/${ID}`, claimPath = `enterpriseMemberIdClaimsV2/${ID}`;
function fixture() {
  const docs = new Map([[userPath,{...owner}], [v2Path,{...owner}], [v4Path,{...owner}], [claimPath,{kind:"census",status:"active",memberId:ID,uid:UID}], [`${userPath}/specializedProfiles/doctor`,{qualification:"existing",ownerUid:UID}]]);
  let n=0;
  const db={collection:col=>({doc:(id=`audit-${++n}`)=>({path:`${col}/${id}`})}),runTransaction:async fn=>{
    const pending=[];
    const tx={get:async ref=>{assert.equal(pending.length,0,"reads must precede writes");return {data:()=>docs.get(ref.path)};},update:(ref,patch)=>pending.push(()=>docs.set(ref.path,{...docs.get(ref.path),...patch})),create:(ref,data)=>pending.push(()=>docs.set(ref.path,data))};
    await fn(tx);pending.forEach(apply=>apply());
  }};
  const auth={getUser:async uid=>({uid,email:`${ID}@kutchmuslim.com`,customClaims:{kmcMemberId:ID,kmcSharedPhoneActivated:true}})};
  return {docs,db,auth};
}
async function live(fn) {
  const env={GCLOUD_PROJECT:PROJECT,GOOGLE_CLOUD_PROJECT:PROJECT,KMC_ENABLE_PROFILE_PREFERENCES_PRODUCTION:"true",KMC_PROFILE_PREFERENCES_PRODUCTION_PROJECT_ID:PROJECT,KMC_ENABLE_CENSUS_DISCOVERY_V3:"true",KMC_CENSUS_STAGING_PROJECT_ID:PROJECT};
  const old=Object.fromEntries(Object.keys(env).map(k=>[k,process.env[k]]));Object.assign(process.env,env);
  try {await fn();}finally{for(const k of Object.keys(old)) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];}
}
const call=(f,key,value,revision=f.docs.get(userPath)?.updatedAt?.toMillis?.()??null)=>
  create(f)({auth:{uid:UID},data:{key,value,revision}});
async function reject(f,key,value,code) {const before=structuredClone(f.docs);await assert.rejects(call(f,key,value),e=>e.code===code);assert.deepEqual(f.docs,before);}
for(const [key,type] of [["lookingForJob","career"],["interestedInMarriage","matrimonial"],["contactForBloodDonation","blood"]]) {
  test(`${key}: canonical sync and opt-out projection`,()=>live(async()=>{
    const f=fixture(); await call(f,key,"Yes");
    for(const path of [userPath,v2Path,v4Path])assert.equal(f.docs.get(path)[key],"Yes");
    assert.ok(censusDiscovery(f.docs.get(v2Path),type));
    await call(f,key,"No");
    for(const path of [userPath,v2Path,v4Path])assert.equal(f.docs.get(path)[key],"No");
    assert.equal(censusDiscovery(f.docs.get(v2Path),type),null);
    const before=structuredClone(f.docs);await call(f,key,"No");assert.deepEqual(f.docs,before);
  }));
}
for(const key of ["isDoctor","isLawyerAdvocate","isCommunityLeader","isPolitician"]) {
  test(`${key}: private flag only, no role or specialized deletion`,()=>live(async()=>{
    const f=fixture();const original=structuredClone(f.docs);await call(f,key,"Yes");
    assert.equal(f.docs.get(userPath)[key],"Yes");assert.deepEqual(f.docs.get(v2Path),original.get(v2Path));assert.deepEqual(f.docs.get(v4Path),original.get(v4Path));
    await call(f,key,"No");assert.equal(f.docs.get(userPath)[key],"No");assert.deepEqual(f.docs.get(`${userPath}/specializedProfiles/doctor`),original.get(`${userPath}/specializedProfiles/doctor`));assert.equal(f.docs.get(userPath).role,undefined);
  }));
}
test("disabled production flag rejects without writes",()=>live(async()=>{const f=fixture();delete process.env.KMC_ENABLE_PROFILE_PREFERENCES_PRODUCTION;await reject(f,"isDoctor","Yes","failed-precondition");}));
test("directory gate prevents partially synced preferences",()=>live(async()=>{const f=fixture();delete process.env.KMC_ENABLE_CENSUS_DISCOVERY_V3;await reject(f,"lookingForJob","Yes","failed-precondition");}));
test("wrong claim UID rejects even with valid shared-phone auth",()=>live(async()=>{const f=fixture();f.docs.get(claimPath).uid="other-account";await reject(f,"isDoctor","Yes","permission-denied");}));
test("wrong synthetic email rejects even with same phone",()=>live(async()=>{const f=fixture();f.auth.getUser=async uid=>({uid,email:"12345678@kutchmuslim.com",phoneNumber:"+919876543210"});await reject(f,"isDoctor","Yes","permission-denied");}));
test("minor cannot opt in to professional choice",()=>live(async()=>{const f=fixture();f.docs.get(userPath).dob="01/01/2020";await reject(f,"isDoctor","Yes","failed-precondition");}));
test("no arbitrary privilege mutation",()=>live(async()=>{const f=fixture();await reject(f,"isAdmin","Yes","invalid-argument");}));

test("quick save explicitly acknowledges the committed preference and an idempotent retry",()=>live(async()=>{
  const f=fixture();
  assert.deepEqual(await call(f,"lookingForJob","Yes"),{saved:true,key:"lookingForJob",value:"Yes"});
  const before=structuredClone(f.docs);
  assert.deepEqual(await call(f,"lookingForJob","Yes"),{saved:true,key:"lookingForJob",value:"Yes"});
  assert.deepEqual(f.docs,before);
}));

test("stale quick choices cannot overwrite a newer selection or create an audit",()=>live(async()=>{
  const f=fixture();
  f.docs.get(userPath).updatedAt={toMillis:()=>100};
  await call(f,"lookingForJob","Yes",100);
  f.docs.get(userPath).updatedAt={toMillis:()=>200};
  const before=new Map(f.docs);
  for(const value of ["No","Yes"]){
    await assert.rejects(call(f,"lookingForJob",value,100),e=>e.code==="aborted");
    assert.deepEqual(f.docs,before);
  }
  assert.deepEqual(await call(f,"lookingForJob","Yes",200),{saved:true,key:"lookingForJob",value:"Yes"});
  assert.deepEqual(f.docs,before);
}));

test("null revision cannot bypass a timestamped profile and legacy requests fail closed",()=>live(async()=>{
  const f=fixture();
  f.docs.get(userPath).updatedAt={toMillis:()=>200};
  const before=new Map(f.docs);
  await assert.rejects(call(f,"isDoctor","Yes",null),e=>e.code==="aborted");
  await assert.rejects(create(f)({auth:{uid:UID},data:{key:"isDoctor",value:"Yes"}}),e=>e.code==="invalid-argument");
  assert.deepEqual(f.docs,before);
}));

for(const key of ["lookingForJob","interestedInMarriage","contactForBloodDonation"]){
  test(`${key}: current revision repairs only the selected census preference`,()=>live(async()=>{
    const f=fixture();
    f.docs.get(v2Path)[key]="Yes";
    f.docs.get(v4Path)[key]="Yes";
    const otherKeys=["lookingForJob","interestedInMarriage","contactForBloodDonation"].filter(k=>k!==key);
    f.docs.get(userPath).updatedAt={toMillis:()=>250};
    assert.deepEqual(await call(f,key,"No",250),{saved:true,key,value:"No"});
    for(const path of [userPath,v2Path,v4Path]){
      assert.equal(f.docs.get(path)[key],"No");
      for(const other of otherKeys)assert.equal(f.docs.get(path)[other],"No");
      assert.equal(f.docs.get(path).name,owner.name);
    }
    assert.equal(f.docs.get(`${userPath}/specializedProfiles/doctor`).qualification,"existing");
  }));
}

test("V32.22: queued preference retries after lost acknowledgement without another write",()=>live(async()=>{
 const f=fixture();f.docs.get(userPath).updatedAt={toMillis:()=>100};
 const token="01234567-89ab-4cde-8fab-0123456789ab";
 const req={auth:{uid:UID},data:{key:"lookingForJob",value:"Yes",revision:100,queuedOwnerUid:UID,requestToken:token}};
 const first=await create(f)(req);assert.equal(first.requestToken,token);
 f.docs.get(userPath).updatedAt={toMillis:()=>200};
 const before=new Map(f.docs);
 assert.deepEqual(await create(f)(req),first);assert.deepEqual(f.docs,before);
 await assert.rejects(create(f)({...req,data:{...req.data,value:"No"}}),e=>e.code==="failed-precondition");
 assert.deepEqual(f.docs,before);
}));
