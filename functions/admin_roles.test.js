"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const policy = require("./admin_roles_policy");
const {FOUNDER} = require("./admin_desk_policy");

const U = {founder:"founder-uid-001", master:"master-uid-011", admin:"admin-uid-002",
  admin2:"admin-uid-020", sub:"subadmin-uid-003", user:"normal-uid-010"};
const M = {founder:FOUNDER, master:"23456780", admin:"23456781",admin2:"23456782",
  sub:"23456783",user:"23456784"};
const SC = {level:"taluka",samaj:"A",taluka:"Bhuj",cityVillage:""};
const VILLAGE = {level:"village",samaj:"A",taluka:"Bhuj",cityVillage:"Madhapar"};
const SCOPE_ALL = {level:"community",samaj:"",taluka:"",cityVillage:""};
const role = (uid, title, scope) => ({uid,memberId:M[Object.keys(U).find(k=>U[k]===uid)],
  role:title,...scope,protectedFounder:uid===U.founder,status:"active"});
const uuid = (n=1) => `bbbbbbbb-bbbb-4bbb-8bbb-${String(n).padStart(12,"0")}`;
const STEP_UP = {challengeId:"a".repeat(48),phoneIdToken:"t".repeat(200)};
const request = (n, kind, targetKey, title, scope) => ({requestId:uuid(n),kind,
  targetMemberId:M[targetKey],role:title,scope,stepUp:STEP_UP});

function mockApi() {
  class HttpsError extends Error {constructor(code,message) {super(message);this.code=code;}}
  const orig = Module._load;
  Module._load = function(id,parent,main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_,fn) => fn,HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject auth");}};
    if (id === "firebase-admin/firestore") return {getFirestore:()=>{throw Error("Inject db");},
      FieldPath:{documentId:()=>"__name__"}};
    return orig.call(this,id,parent,main);
  };
  try {delete require.cache[require.resolve("./admin_roles")];return require("./admin_roles");}
  finally {Module._load=orig;}
}
const api=mockApi();

function fixture() {
  const docs=new Map();const accounts=new Map(); let autoId=0;
  const profile = (key) => ({uid:U[key],memberId:M[key],mobile:"9876543210",
    accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
  for (const key of Object.keys(U)) {
    docs.set(`users/${U[key]}`,profile(key));
    accounts.set(U[key],{uid:U[key],email:`${M[key]}@kutchmuslim.com`,
      phoneNumber:"+919876543210",disabled:false,customClaims:key==="user"?{}:{communityAdminDeskV2:true}});
  }
  const authorities={founder:role(U.founder,"master",SCOPE_ALL),master:role(U.master,"master",SC),
    admin:role(U.admin,"admin",SC),admin2:role(U.admin2,"admin",SC),
    sub:role(U.sub,"subadmin",VILLAGE)};
  Object.values(authorities).forEach(a=>docs.set(`enterpriseAdminAuthorityV2/${a.uid}`,a));
  const snapshot=(id)=>({id:id.split("/").at(-1),exists:docs.has(id),data:()=>docs.get(id)});
  const ref=(path)=>({path, id:path.split("/").at(-1),get:async()=>snapshot(path)});
  const query=(name,filters=[],after="",take=100)=>({
    where:(field,op,val)=> {assert.equal(op,"==");return query(name,[...filters,[field,val]],after,take);},
    orderBy:()=>query(name,filters,after,take),
    startAfter:v=>query(name,filters,v,take),limit:n=>query(name,filters,after,n),
    get:async()=>({docs:[...docs].filter(([path,row])=>path.startsWith(`${name}/`) &&
      path.slice(name.length+1)>after && filters.every(([key,val])=>row[key]===val))
      .sort(([x],[y])=>x.localeCompare(y)).slice(0,take).map(([p])=>snapshot(p))})
  });
  const db={collection:name=>({doc:id=>ref(`${name}/${id || `generated-${++autoId}`}`),
    where:(field,op,value)=>query(name).where(field,op,value)}),
  runTransaction:async fn=>{
    const writes=[]; const tx={get:async r=>snapshot(r.path),
      create:(r,row)=>writes.push(()=>{if(docs.has(r.path)) throw Error("exists");docs.set(r.path,{...row});}),
      set:(r,row)=>writes.push(()=>docs.set(r.path,{...row})),
      update:(r,patch)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...patch}))};
    const result=await fn(tx);for(const w of writes) w();return result;
  }};
  const auth={getUser:async uid=>{
    if(!accounts.has(uid))throw Error("unknown user");return {...accounts.get(uid)};
  },setCustomUserClaims:async(uid,claims)=>{
    if(auth.failNext){auth.failNext=false;throw Error("Transient Auth outage");}
    accounts.set(uid,{...accounts.get(uid),customClaims:claims});
  }};
  const otp={prepareProof:async()=>({consume:async()=>{}})};
  const callables=api.createAdminRoleCallables({db,auth,otp});
  const call=(name,key,data)=>callables[name]({auth:key?{uid:U[key]}:null,
    data:name==="decide"?{...data,stepUp:data.stepUp || STEP_UP}:data});
  return {docs,accounts,auth,call,profile};
}
const original=Object.fromEntries(["GCLOUD_PROJECT","KMC_ENABLE_ADMIN_DESK_V2",
  "KMC_ADMIN_STAGING_PROJECT_ID"].map(n=>[n,process.env[n]]));
process.env.GCLOUD_PROJECT="kmc-private-staging";
process.env.KMC_ADMIN_STAGING_PROJECT_ID="kmc-private-staging";
process.env.KMC_ENABLE_ADMIN_DESK_V2="true";
process.on("exit",()=>Object.entries(original).forEach(([k,v])=>v===undefined?
  delete process.env[k]:process.env[k]=v));

const fails=(promise,code)=>assert.rejects(promise,e=>e.code===code);
test("validators forbid founder, scope spoofing and injected keys",()=>{
  assert.equal(policy.parseProposal(request(1,"grant","user","subadmin",VILLAGE))?.kind,"grant");
  assert.equal(policy.parseProposal(request(1,"grant","founder","master",SCOPE_ALL)),null);
  assert.equal(policy.parseProposal({...request(1,"grant","user","subadmin",VILLAGE),uid:U.user}),null);
  assert.equal(policy.parseProposal(request(1,"grant","user","admin",{...SC,samaj:""})),null);
  assert.equal(policy.parseDecision({requestId:uuid(1),decision:"approve",force:true}),null);
  assert.equal(policy.parseQueue({limit:11}),null);
  assert.equal(policy.parseProposal({...request(1,"grant","user","subadmin",VILLAGE),stepUp:undefined}),null);
  assert.equal(policy.parseDecision({requestId:uuid(1),decision:"approve"}),null);
});
test("admin can propose only subadmin inside scope",async()=>{
  const {call}=fixture();
  await fails(call("propose","admin",request(1,"grant","user","master",SCOPE_ALL)),"permission-denied");
  await fails(call("propose","admin",request(1,"grant","user","subadmin",
    {...VILLAGE,taluka:"Mandvi"})),"permission-denied");
  await fails(call("propose","sub",request(1,"grant","user","subadmin",VILLAGE)),"permission-denied");
  const result=await call("propose","admin",request(1,"grant","user","subadmin",VILLAGE));
  assert.equal(result.status,"pending");
});
test("no anonymous, disabled, unverifiable or cross-scope appointments",async()=>{
  const f=fixture();const d=request(2,"grant","user","subadmin",VILLAGE);
  await fails(f.call("propose",null,d),"unauthenticated");
  f.accounts.set(U.admin,{...f.accounts.get(U.admin),disabled:true});
  await fails(f.call("propose","admin",d),"permission-denied");
  f.accounts.set(U.admin,{...f.accounts.get(U.admin),disabled:false});
  f.docs.set(`users/${U.user}`,{...f.profile("user"),phoneOwnershipVerified:false});
  await fails(f.call("propose","admin",d),"failed-precondition");
});
test("proposal replay is idempotent, changes with same request ID rejected",async()=>{
  const f=fixture();const d=request(3,"grant","user","subadmin",VILLAGE);
  assert.equal((await f.call("propose","admin",d)).status,"pending");
  assert.equal((await f.call("propose","admin",d)).status,"existing");
  await fails(f.call("propose","admin",{...d,kind:"revoke"}),"already-exists");
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,1);
});
test("requestor cannot approve; independent approver activates and audits",async()=>{
  const f=fixture();const d=request(4,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  await fails(f.call("decide","admin",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  await fails(f.call("decide","user",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  const pending=await f.call("list","admin2",{limit:10});
  assert.equal(pending.records.length,1);
  assert.equal(JSON.stringify(pending).includes(U.user),false);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"active");
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.user}`).status,"active");
  assert.equal(f.accounts.get(U.user).customClaims.communityAdminDeskV2,true);
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,3);
});
test("rejection does not grant access; replay not approved twice",async()=>{
  const f=fixture();const d=request(5,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"reject"})).status,"rejected");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
  await fails(f.call("decide","master",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
});
test("Auth outage leaves provisioning role inaccessible and retryable",async()=>{
  const f=fixture();const d=request(6,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);f.auth.failNext=true;
  await assert.rejects(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}));
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.user}`).status,"provisioning");
  assert.equal(f.accounts.get(U.user).customClaims.communityAdminDeskV2,undefined);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"active");
});
test("revoke needs two people and immediately disables authority",async()=>{
  const f=fixture();const d=request(7,"revoke","sub","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"revoked");
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.sub}`).status,"revoked");
  assert.equal(f.accounts.get(U.sub).customClaims.communityAdminDeskV2,undefined);
  await fails(f.call("list","sub",{limit:10}),"permission-denied");
});
test("failed Auth revocation still fails closed on server",async()=>{
  const f=fixture();const d=request(8,"revoke","sub","subadmin",VILLAGE);
  await f.call("propose","admin",d); f.auth.failNext=true;
  assert.deepEqual(await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),
    {status:"revoked",claimCleanup:"pending"});
  await fails(f.call("list","sub",{limit:10}),"permission-denied");
});
test("founder and self-approval protected even when profiles tampered",async()=>{
  const f=fixture();
  await fails(f.call("propose","master",request(9,"revoke","founder","master",SCOPE_ALL)),"invalid-argument");
  const d=request(10,"revoke","admin2","admin",SC);
  await f.call("propose","master",d);
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"permission-denied");
});
test("staging guard hard-disables live production regardless of feature flag",async()=>{
  const f=fixture();const old=process.env.GCLOUD_PROJECT;
  try {process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
    await fails(f.call("propose","founder",request(11,"grant","user","subadmin",VILLAGE)),"failed-precondition");
    await fails(f.call("decide","founder",{requestId:uuid(11),decision:"approve"}),"failed-precondition");
  } finally {process.env.GCLOUD_PROJECT=old;}
});

test("daily server-side proposal budget blocks repeated account enumeration", async () => {
  const f = fixture();
  for (let n = 100; n < 110; n++) {
    assert.equal((await f.call("propose", "admin", request(n,"grant","user","subadmin",VILLAGE))).status,"pending");
  }
  await fails(f.call("propose", "admin", request(110,"grant","user","subadmin",VILLAGE)),
    "resource-exhausted");
  assert.equal((await f.call("propose", "admin", request(100,"grant","user","subadmin",VILLAGE))).status,"existing");
});
test("stale approver profile blocks approval even when the role document remains active", async () => {
  const f=fixture();const d=request(120,"grant","user","subadmin",VILLAGE);
  await f.call("propose", "admin", d);
  f.docs.set(`users/${U.admin2}`, {...f.profile("admin2"),suspended:true});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  assert.equal(f.docs.get(`enterpriseAdminProposalsV2/${d.requestId}`).status,"pending");
});
test("stale target phone ownership blocks appointment before writing privileges", async () => {
  const f=fixture();const d=request(121,"grant","user","subadmin",VILLAGE);
  await f.call("propose", "admin", d);
  f.docs.set(`users/${U.user}`, {...f.profile("user"), phoneOwnershipVerified:false});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
});
test("replaying an activated approval is safe and does not append duplicate audits",async()=>{
  const f=fixture();const d=request(122,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"});
  const before=[...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length;
  assert.deepEqual(await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),
    {status:"active"});
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,before);
});

test("revoked proposer cannot have stale requests approved later", async()=>{
  const f=fixture();const d=request(130,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  f.docs.set(`enterpriseAdminAuthorityV2/${U.admin}`,
    {...f.docs.get(`enterpriseAdminAuthorityV2/${U.admin}`),status:"revoked"});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"reject"})).status,"rejected");
});
