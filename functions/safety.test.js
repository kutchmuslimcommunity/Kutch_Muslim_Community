"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const P = require("./safety_policy");
const UID = {a:"activated-user-00001", b:"activated-user-00002", c:"activated-user-00003"};
const MID = {a:"34567890", b:"34567891", c:"34567892"};
const UUID = n => `eeeeeeee-eeee-4eee-8eee-${String(n).padStart(12, "0")}`;
const NOW = 1_900_000_000_000;
function mockApi() {
  const old = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message); this.code = code;}}
  Module._load = function(id, parent, main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("inject auth")}};
    if (id === "firebase-admin/messaging") return {getMessaging: () => {throw Error("inject messaging")}};
    if (id === "firebase-admin/firestore") return {getFirestore: () => {throw Error("inject db")},
      Timestamp: {fromMillis: ms => ({ms})}};
    return old.call(this, id, parent, main);
  };
  try {delete require.cache[require.resolve("./safety")]; return require("./safety");}
  finally {Module._load = old;}
}
const api = mockApi();
function setup(time = NOW) {
  let now = time;
  const docs = new Map();
  const accounts = new Map(); let nextId = 0;
  for (const [key, uid] of Object.entries(UID)) {
    const memberId = MID[key];
    docs.set(`users/${uid}`, {uid, memberId, mobile:"9876543210",
      accountStatus:"active", accountActivated:true, phoneOwnershipVerified:true});
    docs.set(`enterpriseMemberIdClaimsV2/${memberId}`, {uid});
    docs.set(`enterpriseCensusMembersV2/${memberId}`, {uid});
    accounts.set(uid, {uid, email:`${memberId}@kutchmuslim.com`,
      phoneNumber:"+919876543210", disabled:false});
  }
  const snap = path => ({id:path.split("/").at(-1),exists:docs.has(path),data:()=>docs.get(path)});
  const ref = path => ({path,id:path.split("/").at(-1),get:async()=>snap(path),
    set:async row=>{docs.set(path,{...row});},delete:async()=>{docs.delete(path);}});
  const query = (name, filters=[], max=200) => ({
    where:(key,op,value)=>{assert.equal(op,"==");return query(name,[...filters,[key,value]],max);},
    limit:n=>query(name,filters,n),
    get:async()=>({docs:[...docs].filter(([path,row]) => path.startsWith(`${name}/`) &&
      filters.every(([k,v])=>row?.[k]===v))
      .sort(([a],[b])=>a.localeCompare(b)).slice(0,max).map(([path])=>({...snap(path)}))})
  });
  const db = {collection:name=>({doc:id=>ref(`${name}/${id || `auto-${++nextId}`}`),
    where:(key,op,value)=>query(name).where(key,op,value)}),
  runTransaction: async fn => {
    const writes=[];
    const tx = {get:async r=>snap(r.path),
      create:(r,row)=>writes.push(()=>{if (docs.has(r.path))throw Error("exists"); docs.set(r.path,{...row});}),
      set:(r,row)=>writes.push(()=>docs.set(r.path,{...row})),
      update:(r,changes)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...changes}))};
    const result=await fn(tx); writes.forEach(w=>w());return result;
  }};
  const auth = {getUser:async uid=>{if(!accounts.has(uid))throw Error("missing");return accounts.get(uid);}};
  const env = {GCLOUD_PROJECT:"private-test-staging", KMC_SAFETY_STAGING_PROJECT_ID:"private-test-staging",
    KMC_ENABLE_SAFETY_V2:"true"};
  const sent=[];
  const messaging={sendEachForMulticast:async payload=>{sent.push(payload);return {successCount:payload.tokens.length};}};
  const callables = api.createSafetyCallables({db,auth,messaging,env,clock:()=>now});
  const call = (type, member, data={}) => callables[type]({auth:member?{uid:UID[member]}:null,data});
  const invite = (requester="a", target="b", id=UUID(1)) =>
    call("request",requester,{requestId:id,targetMemberId:MID[target]});
  return {docs,accounts,env,call,invite,sent,advance:delta=>{now+=delta;}};
}
const rejects = (promise, code) => assert.rejects(promise, err=>err.code===code);

test("safety policy rejects production and mismatched staging environment",()=>{
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
    KMC_ENABLE_SAFETY_V2:"true",KMC_SAFETY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"other",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"private",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),true);
});
test("payloads must use exact allowlisted fields",()=>{
  assert.equal(P.parseRequest({requestId:UUID(1),targetMemberId:MID.b,uid:"other"}),null);
  assert.equal(P.parseDecision({requestId:UUID(1),decision:"approve"}),null);
  assert.equal(P.parseRevoke({requestId:"not-uuid"}),null);
  assert.equal(P.parseSignal({kind:"HELP",latitude:12}),null);
  assert.equal(P.parseEmpty({uid:"evil"}),null);
});
test("unauthenticated and nonactivated accounts cannot request or list",async()=>{
  const f=setup();
  await rejects(f.call("list",null),"unauthenticated");
  f.docs.set(`users/${UID.a}`,{...f.docs.get(`users/${UID.a}`),accountActivated:false});
  await rejects(f.invite(),"permission-denied");
  await rejects(f.call("list","a"),"permission-denied");
});
test("invitation cannot be self targeted or sent to census-only account",async()=>{
  const f=setup();
  await rejects(f.invite("a","a"),"invalid-argument");
  f.docs.delete(`enterpriseMemberIdClaimsV2/${MID.b}`);
  await rejects(f.invite(),"failed-precondition");
});
test("requester can invite, only invited target can approve; no auto opt-in",async()=>{
  const f=setup();
  assert.deepEqual(await f.invite(),{submitted:true});
  const before=await f.call("list","a");
  assert.equal(before.relationships[0].status,"pending");
  assert.equal(before.relationships[0].signal,undefined);
  await rejects(f.call("decide","a",{requestId:UUID(1),decision:"accept"}),"permission-denied");
  assert.equal((await f.call("decide","b",{requestId:UUID(1),decision:"accept"})).status,"accepted");
  assert.equal((await f.call("list","a")).relationships[0].status,"accepted");
});
test("unrelated account cannot reject or revoke another member's consent",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.call("decide","c",{requestId:UUID(1),decision:"reject"}),"permission-denied");
  await rejects(f.call("revoke","c",{requestId:UUID(1)}),"permission-denied");
});
test("rejected request cannot be approved later",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"reject"});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("replay ID and forged extra input are rejected",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.invite("a","b",UUID(2)),"resource-exhausted");
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.invite(),"already-exists");
  await rejects(f.call("request","a",{requestId:UUID(2),targetMemberId:MID.b,
    approved:true}),"invalid-argument");
});
test("pending consent expires and late acceptance fails",async()=>{
  const f=setup();await f.invite();
  f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(1)}`,{
    ...f.docs.get(`enterpriseSafetyRelationshipsV2/${UUID(1)}`),expiresAtMs:NOW-1});
  assert.equal((await f.call("list","b")).relationships[0].status,"expired");
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("manual HELP status requires consent, no emergency delivery claimed",async()=>{
  const f=setup();
  await rejects(f.call("publish","b",{kind:"HELP"}),"failed-precondition");
  await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  const result=await f.call("publish","b",{kind:"HELP"});
  assert.equal(result.recorded,true);
  assert.equal(result.deliveryConfirmed,false);
  assert.equal(result.watcherCount,1);
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships.length,0);
});
test("watcher cannot read a status after either side revokes",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  await f.call("revoke","b",{requestId:UUID(1)});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
  assert.equal((await f.call("list","a")).relationships[0].status,"revoked");
});
test("withdrawal by watcher is allowed but reapproval fails",async()=>{
  const f=setup();await f.invite();await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("disabled watched member is not exposed by stale approved consent",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.accounts.set(UID.b,{...f.accounts.get(UID.b),disabled:true});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
});
test("rate limiting bounds invitation and signal frequency",async()=>{
  const f=setup();
  for (let i=1;i<=10;i++) {
    await f.invite("a","b",UUID(i));
    await f.call("revoke","a",{requestId:UUID(i)});
  }
  await rejects(f.invite("a","b",UUID(11)),"resource-exhausted");
  await f.invite("c","b",UUID(20));
  await f.call("decide","b",{requestId:UUID(20),decision:"accept"});
  for (let i=0;i<10;i++) await f.call("publish","b",{kind:"SAFE"});
  await rejects(f.call("publish","b",{kind:"HELP"}),"resource-exhausted");
});
test("safety cannot be used in live project even when enabled",async()=>{
  const f=setup();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_SAFETY_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await rejects(f.call("list","a"),"failed-precondition");
});

test("new watchers cannot read status recorded before their consent",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.advance(2000);
  await f.invite("c","b",UUID(2));
  await f.call("decide","b",{requestId:UUID(2),decision:"accept"});
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships[0].signal,undefined);
});
test("the target inbox has a finite capacity",async()=>{
  const f=setup();
  for(let i=1;i<=P.MAX_RELATIONSHIPS;i++) {
    f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(i)}`,
      {requestId:UUID(i),targetUid:UID.b,requesterUid:`other-${i}`,status:"pending"});
  }
  await rejects(f.invite("a","b",UUID(100)),"resource-exhausted");
});

test("notification opt-in requires server validated tokens and verified account",async()=>{
  const f=setup();
  await rejects(f.call("pushOptIn","a",{enabled:true,token:"short"}),"invalid-argument");
  await rejects(f.call("pushOptIn","a",{enabled:true,token:"a".repeat(120),uid:UID.c}),"invalid-argument");
  assert.equal((await f.call("pushOptIn","a",{enabled:true,token:"a".repeat(120)})).enabled,true);
  assert.equal((await f.call("list","a")).pushEnabled,true);
  f.accounts.set(UID.a,{...f.accounts.get(UID.a),disabled:true});
  await rejects(f.call("pushOptIn","a",{enabled:false}),"permission-denied");
  f.accounts.set(UID.a,{...f.accounts.get(UID.a),disabled:false});
  assert.equal((await f.call("pushOptIn","a",{enabled:false})).enabled,false);
  assert.equal((await f.call("list","a")).pushEnabled,false);
});
test("HELP sends only generic FCM notification to opted-in approved active watcher",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"T".repeat(120)});
  await f.call("pushOptIn","c",{enabled:true,token:"U".repeat(120)});
  const result=await f.call("publish","b",{kind:"HELP"});
  assert.equal(result.recorded,true);
  assert.equal(result.deliveryConfirmed,false);
  assert.equal(result.pushAcceptedCount,1);
  assert.equal(f.sent.length,1);
  assert.deepEqual(f.sent[0].tokens,["T".repeat(120)]);
  const delivery=f.sent[0].data;
  assert.equal(f.sent[0].notification,undefined);
  assert.equal(/345678|987654|HELP/.test(JSON.stringify(delivery)),false);
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("publish","b",{kind:"HELP"}),"failed-precondition");
  assert.equal(f.sent.length,1);
});
test("SAFE never sends push even when eligible watcher opted in",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"A".repeat(120)});
  const result=await f.call("publish","b",{kind:"SAFE"});
  assert.equal(result.pushAcceptedCount,0);
  assert.equal(f.sent.length,0);
});
test("expired push registration never receives notification",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"T".repeat(120)});
  f.advance(8*24*60*60*1000);
  const response=await f.call("publish","b",{kind:"HELP"});
  assert.equal(response.pushAcceptedCount,0);
  assert.equal(f.sent.length,0);
});

test("tracking modes remain exactly Standard, Child, Elderly and Emergency",()=>{
  const P=require("./safety_policy");
  const requestId="33333333-3333-4333-8333-333333333333";
  assert.deepEqual(P.TRACKING_MODES,["Standard","Child","Elderly","Emergency"]);
  for(const mode of P.TRACKING_MODES)
    assert.equal(P.parseRequest({requestId,targetMemberId:"12345678",mode}).mode,mode);
  assert.equal(P.parseRequest({requestId,targetMemberId:"12345678",mode:"Invisible"}),null);
});

test("SOS stores fresh optional GPS, only consented watcher can see it and acknowledge",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  const sos=await f.call("publish","b",{kind:"SOS", location:{latitude:23.25,
    longitude:69.66,accuracyMeters:12,sampledAtMs:NOW,batteryPercent:12,speedKmh:31}});
  assert.equal(sos.recorded,true);
  const view=(await f.call("list","a")).relationships[0];
  assert.equal(view.signal,"SOS");assert.equal(view.sosLocation.latitude,23.25);
  assert.equal(view.sosLocation.batteryPercent,12);
  assert.equal(view.sosAcknowledged,false);
  await rejects(f.call("acknowledgeSos","c",{targetMemberId:MID.b,sosAtMs:NOW}),"permission-denied");
  assert.equal((await f.call("acknowledgeSos","a",{
    targetMemberId:MID.b,sosAtMs:NOW})).acknowledged,true);
  assert.equal((await f.call("list","a")).relationships[0].sosAcknowledged,true);
  f.advance(16*60000);
  assert.equal((await f.call("list","a")).relationships[0].sosLocation,undefined);
  await f.call("revoke","a",{requestId:UUID(1)});
  assert.equal((await f.call("list","a")).relationships[0].sosLocation,undefined);
  await rejects(f.call("acknowledgeSos","a",{targetMemberId:MID.b,sosAtMs:NOW}),"permission-denied");
});
test("SOS cannot send forged location payloads, and stale fixes are not disclosed",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await rejects(f.call("publish","b",{kind:"SOS",location:{latitude:92,longitude:69,
    accuracyMeters:12,sampledAtMs:NOW}}),"invalid-argument");
  await f.call("publish","b",{kind:"SOS",location:{latitude:23,longitude:69,
    accuracyMeters:12,sampledAtMs:NOW-150000}});
  assert.equal((await f.call("list","a")).relationships[0].sosLocation,undefined);
});

test("SOS reports FCM acceptance separately from app receipts and actual acknowledgements",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"Q".repeat(120)});
  const published=await f.call("publish","b",{kind:"SOS"});
  assert.equal(published.pushAcceptedCount,1);
  const before=(await f.call("list","b")).mySosStatus;
  assert.deepEqual([before.approvedCount,before.pushAcceptedCount,
    before.deviceReceivedCount,before.acknowledgedCount],[1,1,0,0]);
  const payload=f.sent[0];
  assert.equal(payload.notification,undefined);
  assert.equal(payload.data.screen,"safety");
  assert.equal(/345678|987654|activated-user/.test(JSON.stringify(payload)),false);
  const receiptId=payload.data.receiptId;
  await rejects(f.call("pushReceived","c",{receiptId}),"permission-denied");
  assert.equal((await f.call("pushReceived","a",{receiptId})).received,true);
  const middle=(await f.call("list","b")).mySosStatus;
  assert.deepEqual([middle.deviceReceivedCount,middle.acknowledgedCount],[1,0]);
  const sosAt=(await f.call("list","a")).relationships[0].signalAtMs;
  assert.equal((await f.call("acknowledgeSos","a",{targetMemberId:MID.b,sosAtMs:sosAt})).acknowledged,true);
  const after=(await f.call("list","b")).mySosStatus;
  assert.equal(after.acknowledgedCount,1);
  assert.equal((await f.call("list","c")).mySosStatus,null);
});
test("receipt confirmation denied after consent revocation or another signal",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"Q".repeat(120)});
  await f.call("publish","b",{kind:"SOS"});
  const receiptId=f.sent[0].data.receiptId;
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("pushReceived","a",{receiptId}),"permission-denied");
});

test("expired invitations and revoked history do not permanently exhaust a safety inbox",async()=>{
  const f=setup();
  for(let i=1;i<=P.MAX_RELATIONSHIPS;i++) {
    f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(i)}`,
      {requestId:UUID(i),targetUid:UID.b,requesterUid:`old-${i}`,
        status:i % 2 ? "pending":"revoked",expiresAtMs:NOW-1000});
  }
  assert.deepEqual(await f.invite("a","b",UUID(100)),{submitted:true});
});
test("an old pair lock cannot override a valid accepted consent relationship",async()=>{
  const f=setup();await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await rejects(f.invite("a","b",UUID(2)),"resource-exhausted");
  await f.call("revoke","a",{requestId:UUID(1)});
  assert.deepEqual(await f.invite("a","b",UUID(3)),{submitted:true});
  assert.equal([...f.docs.keys()].filter(k=>k.startsWith("enterpriseSafetyInvitationPairsV2/")).length,1);
});
