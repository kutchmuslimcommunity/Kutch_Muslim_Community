"use strict";
// Transaction-level simulation: not a substitute for Firestore Emulator concurrency tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {requestId} = require("./specialized_contact_policy");
class HttpsError extends Error { constructor(code, message) { super(message); this.code = code; } }
const SELF = "requesterAccount123", OWNER = "ownerAccount123";
const PAIRS = "enterprise_contact_pairs", REQUESTS = "enterprise_contact_requests";
const collections = new Map();
const getMap = name => {
  if (!collections.has(name)) collections.set(name, new Map());
  return collections.get(name);
};
const now = () => Date.now();
const stamp = ms => ({toMillis: () => ms});
const member = uid => ({
  memberId: uid === OWNER ? "12345678" : "87654321",
  mobile: uid === OWNER ? "9876543210" : "9123456780",
  dob: "15/02/1995", name: "Member", surname: "Test",
  lookingForJob: "Yes", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true
});
const authUser = uid => ({uid, disabled: false,
  email: `${member(uid).memberId}@kutchmuslim.com`, phoneNumber: `+91${member(uid).mobile}`});
const profile = {status: "published", jobTitle: "Engineer", contactVisibility: "After Approval"};
function document(collection, id) {
  return {
    id, collectionName:collection, path: `${collection}/${id}`,
    collection(sub) {return {doc: name => document(`${this.path}/${sub}`,name)};},
    async get() {return snapshot(this);}
  };
}
function snapshot(ref) {
  let data;
  if (ref.path === `users/${SELF}` || ref.path === `users/${OWNER}`) data = member(ref.id);
  else if (ref.path === `users/${OWNER}/specializedProfiles/career`) data = profile;
  else data = getMap(ref.collectionName).get(ref.id);
  return {id:ref.id, exists:data !== undefined, data:()=>data,
    get: field=>data?.[field]};
}
function runTransaction(callback) {
  const writes = [];
  const tx = {
    get:async ref=>snapshot(ref),
    create:(ref,data)=>writes.push({op:"create",ref,data}),
    set:(ref,data,options)=>writes.push({op:"set",ref,data,options}),
    update:(ref,data)=>writes.push({op:"update",ref,data})
  };
  return Promise.resolve(callback(tx)).then(result=>{
    for(const {op,ref,data} of writes) {
      const map=getMap(ref.collectionName);
      if(op==="create") {assert.equal(map.has(ref.id),false,"create must never overwrite a request");map.set(ref.id,data);}
      else if(op==="update") {assert.equal(map.has(ref.id),true);map.set(ref.id,{...map.get(ref.id),...data});}
      else map.set(ref.id,{...(map.get(ref.id) || {}),...data});
    }
    return result;
  });
}
const db = {
  collection(name) {return {doc:id=>document(name,id)};}, runTransaction
};
const original = Module._load;
Module._load = function(id, parent, main) {
  if(id === "firebase-functions/v2/https")return {onCall:(_,fn)=>fn,HttpsError};
  if(id === "firebase-functions/v2/firestore")return {onDocumentWritten:(_,fn)=>fn};
  if(id === "firebase-admin/firestore")return {getFirestore:()=>db,
    FieldValue:{serverTimestamp:()=>stamp(now())}};
  if(id === "firebase-admin/auth")return {getAuth:()=>({getUser:async uid=>authUser(uid)})};
  if(id === "firebase-admin/storage")return {getStorage:()=>({})};
  return original.call(this,id,parent,main);
};
let api;
try {delete require.cache[require.resolve("./specialized_contact")];api=require("./specialized_contact");}
finally {Module._load=original;}
const envKeys=["GCLOUD_PROJECT","KMC_ENABLE_SPECIALIZED_CONTACT_V2","KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID"];
const saved=Object.fromEntries(envKeys.map(k=>[k,process.env[k]]));
process.env.GCLOUD_PROJECT="kmc-pass16-stage";
process.env.KMC_ENABLE_SPECIALIZED_CONTACT_V2="true";
process.env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID="kmc-pass16-stage";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) {
  if(v===undefined) delete process.env[k]; else process.env[k]=v;
}});
const payload={type:"career",targetUid:OWNER};
const request = ()=>api.requestEnterpriseContact({auth:{uid:SELF},data:payload});
const pairId=requestId("career",SELF,OWNER);
const clear=()=>collections.clear();
const pair=()=>getMap(PAIRS).get(pairId);
const records=()=>getMap(REQUESTS);
const finish=(id,status,ageDays=15)=>{
  const data=records().get(id);
  records().set(id,{...data,status,updatedAt:stamp(now()-ageDays*86400000)});
};

test("first request creates immutable history and private pair pointer",async()=>{
  clear();
  const first=await request();
  assert.deepEqual(first,{id:pairId,status:"pending",created:true});
  assert.equal(records().size,1);
  assert.equal(pair().currentRequestId,pairId);
  assert.equal(pair().requesterUid,SELF);
  assert.ok(records().get(first.id).createdAt.toMillis());
  const replay=await request();
  assert.deepEqual(replay,{id:pairId,status:"pending",created:false});
  assert.equal(records().size,1);
  assert.equal([...getMap("enterprise_contact_request_limits").values()][0].count,1);
});

test("reissues after cooldown get new IDs and preserve earlier history",async()=>{
  clear();
  const first=await request();
  finish(first.id,"declined");
  const original=records().get(first.id);
  const second=await request();
  assert.match(second.id,/^career_[a-f0-9]{64}$/);
  assert.notEqual(second.id,first.id);
  assert.equal(second.created,true);
  assert.equal(pair().currentRequestId,second.id);
  assert.equal(records().size,2);
  assert.strictEqual(records().get(first.id),original);
  assert.ok(records().get(second.id).createdAt.toMillis()>=original.createdAt.toMillis());
  assert.deepEqual(await request(),{id:second.id,status:"pending",created:false});
  finish(second.id,"withdrawn");
  const third=await request();
  assert.notEqual(third.id,second.id);
  assert.equal(records().size,3);
  assert.equal(pair().currentRequestId,third.id);
});

test("cooldown and corrupted or missing timestamps fail closed",async()=>{
  clear();
  const first=await request();
  finish(first.id,"revoked",1);
  await assert.rejects(request(),e=>e.code==="resource-exhausted");
  assert.equal(records().size,1);
  records().set(first.id,{...records().get(first.id),updatedAt:null});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  assert.equal(records().size,1);
});

test("legacy pending requests are adopted without duplication",async()=>{
  clear();
  records().set(pairId,{requesterUid:SELF,ownerUid:OWNER,type:"career",status:"pending",
    createdAt:stamp(now()-1000),updatedAt:stamp(now()-1000)});
  const adopted=await request();
  assert.equal(adopted.created,false);
  assert.equal(adopted.id,pairId);
  assert.equal(pair().currentRequestId,pairId);
  assert.equal(records().size,1);
});

test("legacy terminal records are preserved on first new cycle",async()=>{
  clear();
  const older={requesterUid:SELF,ownerUid:OWNER,type:"career",status:"declined",
    createdAt:stamp(now()-20*86400000),updatedAt:stamp(now()-15*86400000)};
  records().set(pairId,older);
  const updated=await request();
  assert.notEqual(updated.id,pairId);
  assert.strictEqual(records().get(pairId),older);
  assert.equal(pair().currentRequestId,updated.id);
});

test("corrupted pair reference and orphan pointers cannot create new requests",async()=>{
  clear();
  getMap(PAIRS).set(pairId,{type:"career",requesterUid:SELF,ownerUid:OWNER,currentRequestId:"career_bad"});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  getMap(PAIRS).set(pairId,{type:"career",requesterUid:SELF,ownerUid:OWNER,currentRequestId:pairId});
  await assert.rejects(request(),e=>e.code==="failed-precondition");
  assert.equal(records().size,0);
});

test("production is blocked before any request-cycle write",async()=>{
  clear();
  process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  try {await assert.rejects(request(),e=>e.code==="failed-precondition");}
  finally {process.env.GCLOUD_PROJECT="kmc-pass16-stage";}
  assert.equal(records().size,0);
});
