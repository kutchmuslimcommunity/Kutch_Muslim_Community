"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const uid = "admin-user-0010000";
const mobile = "9876543210";
const millis = 1_900_000_000_000;
const id = "a".repeat(48);
function load() {
  const old = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message);this.code=code;}}
  Module._load = function(name, parent, main) {
    if(name === "firebase-functions/v2/https")return {onCall:(_,fn)=>fn,HttpsError};
    if(name === "firebase-admin/auth")return {getAuth:()=>{throw Error("auth injected")}};
    if(name === "firebase-admin/firestore")return {getFirestore:()=>{throw Error("db injected")},
      Timestamp:{fromMillis:ms=>({ms})}};
    return old.call(this,name,parent,main);
  };
  try {delete require.cache[require.resolve("./admin_step_up")];return require("./admin_step_up");}
  finally {Module._load=old;}
}
const {createAdminStepUp} = load();
function setup() {
  const docs = new Map();const calls = [];
  const profile = {uid,memberId:"23456789",mobile,accountStatus:"active",
    accountActivated:true,phoneOwnershipVerified:true};
  const user = {uid,email:"23456789@kutchmuslim.com",disabled:false,phoneNumber:`+91${mobile}`,
    customClaims:{communityAdminDeskV2:true}};
  docs.set(`users/${uid}`,profile);
  docs.set(`enterpriseAdminAuthorityV2/${uid}`,{uid,memberId:"23456789",
    role:"admin",level:"taluka",samaj:"A",taluka:"Bhuj",cityVillage:"",status:"active"});
  const snap=p=>({exists:docs.has(p),data:()=>docs.get(p)});
  const ref=p=>({path:p,get:async()=>snap(p)});
  const db={collection:name=>({doc:key=>ref(`${name}/${key}`)}),
    runTransaction:async fn=>{const writes=[];const tx={get:async r=>snap(r.path),
      set:(r,data)=>writes.push(()=>docs.set(r.path,data)),
      create:(r,data)=>writes.push(()=>docs.set(r.path,data)),
      update:(r,patch)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...patch}))};
      const result=await fn(tx);writes.forEach(w=>w());return result;}};
  const auth={getUser:async()=>user,verifyIdToken:async token=>{
    if(token.startsWith("invalid"))throw Error("invalid");
    return {uid,phone_number:user.phoneNumber,auth_time:Math.floor((millis+1000)/1000),
      firebase:{sign_in_provider:"phone"}};
  }};
  const env={GCLOUD_PROJECT:"isolated-stage",KMC_ADMIN_STAGING_PROJECT_ID:"isolated-stage",
    KMC_ENABLE_ADMIN_DESK_V2:"true"};
  const service=createAdminStepUp({db,auth,env,now:()=>millis+2000,newId:()=>id});
  return {service,docs,env,user,profile,calls};
}
const fails = (promise,code)=>assert.rejects(promise,e=>e.code===code);
test("only authorized admin receives short-lived action-bound challenge",async()=>{
  const f=setup();
  const result=await f.service.begin({auth:{uid},data:{action:"propose"}});
  assert.equal(result.challengeId,id);
  assert.equal(f.docs.get(`enterpriseAdminOtpChallengesV2/${id}`).status,"issued");
  await fails(f.service.begin({auth:{uid},data:{action:"delete"}}),"invalid-argument");
  f.user.disabled=true;
  await fails(f.service.begin({auth:{uid},data:{action:"decide"}}),"permission-denied");
});
test("one-use OTP proof is consumed inside same Firestore transaction",async()=>{
  const f=setup();await f.service.begin({auth:{uid},data:{action:"propose"}});
  const stepUp={challengeId:id,phoneIdToken:"t".repeat(200)};
  const proof=await f.service.prepareProof(uid,"propose",stepUp,{user:f.user,profile:f.profile});
  const tx={get:async r=>({data:()=>f.docs.get(r.path)}),
    update:(r,patch)=>f.docs.set(r.path,{...f.docs.get(r.path),...patch})};
  await proof.consume(tx,f.profile);
  assert.equal(f.docs.get(`enterpriseAdminOtpChallengesV2/${id}`).status,"consumed");
  await fails(proof.consume(tx,f.profile),"permission-denied");
});
test("OTP action, linked phone, account eligibility and challenge status fail closed",async()=>{
  const f=setup();await f.service.begin({auth:{uid},data:{action:"propose"}});
  const raw={challengeId:id,phoneIdToken:"t".repeat(200)};
  await fails(f.service.prepareProof(uid,"decide",raw,{user:f.user,profile:f.profile}),"permission-denied");
  await fails(f.service.prepareProof(uid,"propose",raw,{user:f.user,
    profile:{...f.profile,mobile:"9999999999"}}),"permission-denied");
  await fails(f.service.prepareProof(uid,"propose",{...raw,phoneIdToken:"invalid"+"t".repeat(200)},
    {user:f.user,profile:f.profile}),"unauthenticated");
});
test("production gate blocks challenge creation and OTP preparation",async()=>{
  const f=setup();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_ADMIN_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await fails(f.service.begin({auth:{uid},data:{action:"propose"}}),"failed-precondition");
  await fails(f.service.prepareProof(uid,"propose",{challengeId:id,phoneIdToken:"t".repeat(200)},
    {user:f.user,profile:f.profile}),"failed-precondition");
});
