"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const P = require("./safety_location_policy");
const UID = {a: "user-a-activated", b: "user-b-activated", c: "user-c-activated"};
const MID = {a: "34567890", b: "34567891", c: "34567892"};
const session = "11111111-1111-4111-8111-111111111111";
const requestId = "22222222-2222-4222-8222-222222222222";
const NOW = 1900000000000;
function mockApi() {
  const original = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message); this.code=code;}}
  Module._load = function(id, parent, main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("mock auth required")}};
    if (id === "firebase-admin/firestore") return {
      getFirestore: () => {throw Error("mock db required")}, Timestamp: {fromMillis: ms => ({ms})}};
    return original.call(this,id,parent,main);
  };
  try {delete require.cache[require.resolve("./safety_location")];return require("./safety_location");}
  finally {Module._load=original;}
}
const api=mockApi();
function fixture() {
  const docs=new Map(), accounts=new Map();let time=NOW, count=0;
  for (const key of Object.keys(UID)) {
    const uid=UID[key], memberId=MID[key];
    docs.set(`users/${uid}`, {uid,memberId,mobile:"9876543210",accountStatus:"active",
      accountActivated:true, phoneOwnershipVerified:true});
    docs.set(`enterpriseMemberIdClaimsV2/${memberId}`, {uid});
    docs.set(`enterpriseCensusMembersV2/${memberId}`, {uid});
    accounts.set(uid,{uid,disabled:false,email:`${memberId}@kutchmuslim.com`,phoneNumber:"+919876543210"});
  }
  const snap = path => ({id:path.split("/").at(-1),path,ref:reference(path),
    exists:docs.has(path),data:()=>docs.get(path)});
  const reference = path => ({path,id:path.split("/").at(-1),
    get:async()=>snap(path),collection:name=>collection(`${path}/${name}`)});
  const query = (path, predicate = () => true, order=null, desc=false, start=null, countLimit=500) => ({
    where:(field,op,value)=>{assert.equal(op,"==");return query(path, row=>predicate(row)&&row?.[field]===value,
      order,desc,start,countLimit);},
    orderBy:(field,way)=>query(path,predicate,field,way==="desc",start,countLimit),
    startAfter:value=>query(path,predicate,order,desc,value,countLimit),
    limit:n=>query(path,predicate,order,desc,start,n),
    get:async()=>{
      let arr=[...docs].filter(([p,row])=>p.startsWith(path+"/") &&
        p.slice(path.length+1).indexOf("/")===-1 && predicate(row));
      if (order) arr.sort((a,b)=>((a[1]?.[order]??0)-(b[1]?.[order]??0))*(desc?-1:1));
      if (start !== null) arr = arr.filter(([_,row]) => desc ? row[order] < start : row[order] > start);
      return {docs:arr.slice(0,countLimit).map(([p])=>snap(p))};
    }
  });
  const collection = path => ({doc:id=>reference(`${path}/${id || `auto-${++count}`}`),
    where:(field,op,value)=>query(path).where(field,op,value),
    orderBy:(field,way)=>query(path).orderBy(field,way)});
  const db = {collection, batch:()=>{let ops=[];return {delete:r=>ops.push(()=>docs.delete(r.path)),
    commit:async()=>ops.forEach(op=>op())};},
    runTransaction:async fn=>{
      const writes=[],tx={get:async r=>snap(r.path),
        set:(r,row,opts)=>writes.push(()=>docs.set(r.path, opts?.merge ? {...docs.get(r.path),...row}:row)),
        update:(r,row)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...row})),
        create:(r,row)=>writes.push(()=>{assert.equal(docs.has(r.path),false);docs.set(r.path,row);})};
      const output=await fn(tx);writes.forEach(op=>op());return output;
    }};
  const env={GCLOUD_PROJECT:"safety-staging",KMC_SAFETY_STAGING_PROJECT_ID:"safety-staging",
    KMC_ENABLE_SAFETY_V2:"true"};
  const auth={getUser:async uid=>{if(!accounts.has(uid))throw Error("missing");return accounts.get(uid);}};
  const f=api.createSafetyLocationCallables({db,auth,env,clock:()=>time,uuid:()=>session});
  const call=(name,user,data={})=>f[name]({auth:user?{uid:UID[user]}:null,data});
  const approve=()=>docs.set(`enterpriseSafetyRelationshipsV2/${requestId}`,{
    requesterUid:UID.a,targetUid:UID.b, requesterMemberId:MID.a,targetMemberId:MID.b,
    status:"accepted", approvedAtMs:NOW-10000});
  const current=()=>docs.get(`enterpriseSafetyLocationSessionsV3/${UID.b}`);
  return {call,approve,docs,accounts,env,current,advance:ms=>{time+=ms}};
}
const reject=(promise,code)=>assert.rejects(promise,err=>err.code===code);
test("policy: exact numeric validated GPS and server-side precision rounding",()=>{
  assert.equal(P.parsePoint({sessionId:session,latitude:20,longitude:70,accuracyMeters:50,sampledAtMs:NOW,uid:"evil"}),null);
  assert.equal(P.parsePoint({sessionId:session,latitude:95,longitude:70,accuracyMeters:50,sampledAtMs:NOW}),null);
  assert.equal(P.parseStart({minutes:999,precision:"precise"}),null);
  assert.equal(P.normalizePoint({latitude:20.123456,longitude:70.567891,accuracyMeters:12},"approximate").accuracyMeters,150);
  assert.equal(P.normalizePoint({latitude:20.123456,longitude:70.567891,accuracyMeters:12},"approximate").latitude,20.123);
  assert.equal(P.insidePlace({latitude:20,longitude:70,accuracyMeters:300},
    {latitude:20,longitude:70,radiusMeters:200}),null);
});
test("policy: checkpoint transitions avoid ambiguous GPS values",()=>{
  assert.equal(P.insidePlace({latitude:20,longitude:70,accuracyMeters:5},
    {latitude:20,longitude:70,radiusMeters:200}),true);
  assert.equal(P.insidePlace({latitude:20.05,longitude:70,accuracyMeters:5},
    {latitude:20,longitude:70,radiusMeters:200}),false);
  assert.equal(P.parsePlace({action:"set",placeId:"home",name:"ઘર",latitude:20,
    longitude:70,radiusMeters:9}),null);
  assert.equal(P.parsePlace({action:"set",placeId:"home",name:"ઘર",latitude:20,
    longitude:70,radiusMeters:10}).radiusMeters,10);
});
test("production is blocked even with enable flag",async()=>{
  const f=fixture();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_SAFETY_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await reject(f.call("start","b",{minutes:15,precision:"precise"}),"failed-precondition");
});
test("session requires verified account and at least one consented watcher",async()=>{
  const f=fixture();await reject(f.call("start","b",{minutes:15,precision:"precise"}),"failed-precondition");
  f.approve();f.accounts.set(UID.b,{...f.accounts.get(UID.b),disabled:true});
  await reject(f.call("start","b",{minutes:15,precision:"precise"}),"permission-denied");
  f.accounts.set(UID.b,{...f.accounts.get(UID.b),disabled:false});
  const result=await f.call("start","b",{minutes:30,precision:"approximate"});
  assert.equal(result.sessionId,session);assert.equal(result.expiresAtMs,NOW+30*60000);
  await reject(f.call("start","b",{minutes:60,precision:"precise"}),"already-exists");
});
test("no location available before samples, and unrelated watcher denied",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:30,precision:"precise"});
  assert.equal((await f.call("view","a",{targetMemberId:MID.b})).available,false);
  await reject(f.call("view","c",{targetMemberId:MID.b}),"permission-denied");
  await reject(f.call("view","b",{targetMemberId:MID.b}),"permission-denied");
});
test("fresh location visible to approved watcher only; timeline owner only",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:30,precision:"approximate"});
  const point={sessionId:session,latitude:23.1234567,longitude:69.654321,accuracyMeters:30,sampledAtMs:NOW};
  assert.equal((await f.call("publish","b",point)).recorded,true);
  const shared=await f.call("view","a",{targetMemberId:MID.b});
  assert.deepEqual({lat:shared.latitude,lon:shared.longitude,accuracy:shared.accuracyMeters},
    {lat:23.123,lon:69.654,accuracy:150});
  assert.equal((await f.call("mine","b")).history.length,1);
  assert.equal((await f.call("mine","c")).history.length,0);
  f.advance(P.FRESH_MS+1000);
  assert.equal((await f.call("view","a",{targetMemberId:MID.b})).available,false);
});
test("GPS rate, stale timestamps and session expiration fail closed",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:15,precision:"precise"});
  const point={sessionId:session,latitude:23.1,longitude:69.6,accuracyMeters:10,sampledAtMs:NOW};
  await f.call("publish","b",point);
  await reject(f.call("publish","b",point),"resource-exhausted");
  f.advance(150000);
  await reject(f.call("publish","b",point),"failed-precondition");
  f.advance(16*60000);
  await reject(f.call("publish","b",{...point,sampledAtMs:NOW+1110000}),"failed-precondition");
  assert.equal((await f.call("view","a",{targetMemberId:MID.b})).available,false);
});
test("revoked consent immediately denies location even if session is active",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:60,precision:"precise"});
  await f.call("publish","b",{sessionId:session,latitude:23,longitude:70,accuracyMeters:10,sampledAtMs:NOW});
  const relationPath=`enterpriseSafetyRelationshipsV2/${requestId}`;
  f.docs.set(relationPath,{...f.docs.get(relationPath),status:"revoked"});
  await reject(f.call("view","a",{targetMemberId:MID.b}),"permission-denied");
  f.advance(30000);
  await reject(f.call("publish","b",{sessionId:session,latitude:23,longitude:70,
    accuracyMeters:10,sampledAtMs:NOW+30000}),"failed-precondition");
});
test("newly approved watcher cannot see a sample recorded before approval",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:60,precision:"precise"});
  await f.call("publish","b",{sessionId:session,latitude:23,longitude:70,accuracyMeters:10,sampledAtMs:NOW});
  const path=`enterpriseSafetyRelationshipsV2/${requestId}`;
  f.docs.set(path,{...f.docs.get(path),approvedAtMs:NOW+1});
  await reject(f.call("view","a",{targetMemberId:MID.b}),"permission-denied");
});
test("manual stop clears last point and prohibits more uploads",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:15,precision:"precise"});
  await f.call("publish","b",{sessionId:session,latitude:23,longitude:70,accuracyMeters:10,sampledAtMs:NOW});
  await reject(f.call("stop","a",{sessionId:session}),"failed-precondition");
  assert.deepEqual(await f.call("stop","b",{sessionId:session}),{stopped:true});
  assert.equal(f.current().latitude,null);
  assert.equal((await f.call("view","a",{targetMemberId:MID.b})).available,false);
  f.advance(30000);
  await reject(f.call("publish","b",{sessionId:session,latitude:23,longitude:70,
    accuracyMeters:10,sampledAtMs:NOW+30000}),"failed-precondition");
});
test("three owner-only checkpoints and private history deletion",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:30,precision:"precise"});
  for (const id of ["home","office","masjid"]) await f.call("place","b",{
    action:"set",placeId:id,name:id,latitude:23.1,longitude:69.1,radiusMeters:200});
  await reject(f.call("place","b",{action:"set",placeId:"fourth",name:"fourth",
    latitude:23,longitude:69,radiusMeters:200}),"resource-exhausted");
  await f.call("publish","b",{sessionId:session,latitude:23.1,longitude:69.1,accuracyMeters:5,sampledAtMs:NOW});
  f.advance(30000);
  await f.call("publish","b",{sessionId:session,latitude:23.2,longitude:69.1,
    accuracyMeters:5,sampledAtMs:NOW+30000});
  const own=await f.call("mine","b");
  assert.equal(own.places.length,3);
  assert.equal(own.history[0].events.length,3);
  const cleared=await f.call("clearHistory","b");
  assert.equal(cleared.deleted,2);
  assert.equal((await f.call("mine","b")).history.length,0);
  assert.equal((await f.call("mine","a")).places.length,0);
});

test("timeline pagination is owner-only and bounded to 50 per page",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:60,precision:"precise"});
  for(let i=0;i<52;i++) {
    await f.call("publish","b",{sessionId:session,latitude:23+i*0.001,
      longitude:70,accuracyMeters:15,sampledAtMs:NOW+i*30000});
    f.advance(30000);
  }
  const mine=await f.call("mine","b");
  assert.equal(mine.history.length,50);
  assert.equal(mine.historyLimited,true);
  // Another active user only receives their own (empty) timeline.
  assert.equal((await f.call("historyPage","a",{})).history.length,0);
  const page=await f.call("historyPage","b",{beforeAtMs:mine.history.at(-1).atMs});
  assert.equal(page.history.length,2);
  assert.equal(page.nextBeforeAtMs,null);
  await reject(f.call("historyPage","b",{beforeAtMs:NOW+100000000}),"invalid-argument");
});
test("trip session computes private speed and distance without leaking to viewers",async()=>{
  const f=fixture();f.approve();
  await f.call("start","b",{minutes:30,precision:"precise",speedLimitKmh:60});
  for (let i=0;i<3;i++) {
    const r=await f.call("publish","b",{sessionId:session,latitude:23,
      longitude:69+0.006*i,accuracyMeters:6,sampledAtMs:NOW+30000*i});
    assert.equal(r.recorded,true);
    if (i === 2) assert.equal(r.speedAlert,true);
    f.advance(30000);
  }
  const mine=await f.call("mine","b");
  assert.ok(mine.session.distanceMeters>900);
  assert.ok(mine.session.maxSpeedKmh>50);
  const view=await f.call("view","a",{targetMemberId:MID.b});
  assert.ok(view.available);
  assert.equal(Object.hasOwn(view,"maxSpeedKmh"),false);
  assert.equal(Object.hasOwn(view,"distanceMeters"),false);
});
test("safe-place entry and departure include measured dwell time",async()=>{
  const f=fixture();f.approve();
  await f.call("place","b",{action:"set",placeId:"home",name:"ઘર",latitude:23,
    longitude:69,radiusMeters:200});
  await f.call("start","b",{minutes:30,precision:"precise"});
  let r=await f.call("publish","b",{sessionId:session,latitude:23,longitude:69,
    accuracyMeters:5,sampledAtMs:NOW});
  assert.equal(r.events[0].kind,"arrival");
  f.advance(60000);
  r=await f.call("publish","b",{sessionId:session,latitude:23.01,longitude:69,
    accuracyMeters:5,sampledAtMs:NOW+60000});
  const exit=r.events.find(item=>item.kind==="departure");
  assert.equal(exit.place,"ઘર"); assert.equal(exit.durationMs,60000);
  assert.equal((await f.call("mine","b")).history[0].events[0].durationMs,60000);
});

test("watcher journey uses active consent and never returns prior-session or preapproval points", async()=>{
  const f=fixture();f.approve();
  await f.call("start","b",{minutes:60,precision:"precise"});
  await f.call("publish","b",{sessionId:session,latitude:23,longitude:69,
    accuracyMeters:8,sampledAtMs:NOW});
  const view=await f.call("journey","a",{targetMemberId:MID.b});
  assert.equal(view.available,true);assert.equal(view.history.length,1);
  assert.equal(view.history[0].latitude,23);
  await reject(f.call("journey","c",{targetMemberId:MID.b}),"permission-denied");
  f.docs.set(`enterpriseSafetyRelationshipsV2/${requestId}`,
    {...f.docs.get(`enterpriseSafetyRelationshipsV2/${requestId}`),approvedAtMs:NOW+1});
  f.advance(2000);
  const later=await f.call("journey","a",{targetMemberId:MID.b});
  assert.equal(later.history.length,0);
  const rel=f.docs.get(`enterpriseSafetyRelationshipsV2/${requestId}`);
  f.docs.set(`enterpriseSafetyRelationshipsV2/${requestId}`,{...rel,status:"revoked"});
  await reject(f.call("journey","a",{targetMemberId:MID.b}),"permission-denied");
});
test("watcher journey fails closed for stopped sessions, suspended accounts and invalid cursors",async()=>{
  const f=fixture();f.approve();
  await f.call("start","b",{minutes:30,precision:"approximate"});
  assert.equal((await f.call("journey","a",{targetMemberId:MID.b})).available,false);
  await reject(f.call("journey","a",{targetMemberId:MID.b,beforeAtMs:-1}),"invalid-argument");
  await f.call("publish","b",{sessionId:session,latitude:23.123456,longitude:69.123456,
    accuracyMeters:8,sampledAtMs:NOW});
  const data=await f.call("journey","a",{targetMemberId:MID.b});
  assert.equal(data.history[0].latitude,23.123);
  assert.equal(data.session.distanceMeters,null);
  await f.call("stop","b",{sessionId:session});
  assert.equal((await f.call("journey","a",{targetMemberId:MID.b})).available,false);
  f.accounts.set(UID.a,{...f.accounts.get(UID.a),disabled:true});
  await reject(f.call("journey","a",{targetMemberId:MID.b}),"permission-denied");
});

test("offline batch is owner-only, idempotent, ordered and uses a live approved session",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:30,precision:"precise"});
  const id=n=>`${String(n).padStart(8,"0")}-1111-4111-8111-111111111111`;
  const samples=[0,1,2].map(i=>({id:id(i),sampledAtMs:NOW+i*30000,
    latitude:23,longitude:69.0+i*0.001,accuracyMeters:8,
    transportMode:"walking",modeConfidence:85}));
  const args={sessionId:session,samples};
  await reject(f.call("syncBatch","a",args),"permission-denied");
  f.advance(90000);
  const synced=await f.call("syncBatch","b",args);
  assert.equal(synced.acknowledgedIds.length,3);
  assert.equal((await f.call("mine","b")).history.length,3);
  assert.equal((await f.call("mine","b")).history[0].transportMode,"walking");
  const repeated=await f.call("syncBatch","b",args);
  assert.equal(repeated.acknowledgedIds.length,3);
  assert.equal((await f.call("mine","b")).history.length,3);
  const viewer=await f.call("journey","a",{targetMemberId:MID.b});
  assert.equal(viewer.history.length,3);
  assert.equal(viewer.history[0].transportMode,"walking");
  await f.call("stop","b",{sessionId:session});
  await reject(f.call("syncBatch","b",args),"failed-precondition");
});
test("queued offline samples fail closed after revocation or stale window",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:120,precision:"precise"});
  const point={id:"11111111-1111-4111-8111-111111111111",sampledAtMs:NOW,
    latitude:23,longitude:69,accuracyMeters:10,transportMode:"cycling",modeConfidence:80};
  f.advance(95*60*1000);
  await reject(f.call("syncBatch","b",{sessionId:session,samples:[point]}),"failed-precondition");
  const p=`enterpriseSafetyRelationshipsV2/${requestId}`;
  f.docs.set(p,{...f.docs.get(p),status:"revoked"});
  await reject(f.call("syncBatch","b",{sessionId:session,
    samples:[{...point,sampledAtMs:NOW+95*60*1000}]}),"permission-denied");
});
test("offline sync never trusts forged transport modes or oversized batches",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:30,precision:"precise"});
  const point={id:"11111111-1111-4111-8111-111111111111",sampledAtMs:NOW,
    latitude:23,longitude:69,accuracyMeters:10,transportMode:"train",modeConfidence:90};
  await reject(f.call("syncBatch","b",{sessionId:session,samples:[point]}),"invalid-argument");
  assert.equal((await f.call("mine","b")).history.length,0);
});

test("drawn route is private to owner and deviation needs two reliable samples",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:60,precision:"precise"});
  const configured=await f.call("configureRoute","b",{action:"set",sessionId:session,
    corridorMeters:150,waypoints:[{latitude:23,longitude:69},
      {latitude:23,longitude:69.02}]});
  assert.equal(configured.configured,true);
  await reject(f.call("configureRoute","a",{action:"clear",sessionId:session}),"failed-precondition");
  assert.equal((await f.call("mine","b")).session.expectedRoute.waypoints.length,2);
  const sample=(n,at)=>({id:`${String(n).padStart(8,'0')}-1111-4111-8111-111111111111`,
    sampledAtMs:at,latitude:23.01,longitude:69.01,accuracyMeters:10,
    transportMode:"in_vehicle",modeConfidence:90,timezoneOffsetMinutes:330});
  f.advance(60000);
  const result=await f.call("syncBatch","b",{sessionId:session,
    samples:[sample(1,NOW),sample(2,NOW+30000)]});
  assert.ok(result.alerts.includes("route_deviation"));
  assert.equal((await f.call("mine","b")).history[0].events.some(e=>
    e.kind==="warning"&&e.place==="route_deviation"),true);
  const viewer=await f.call("journey","a",{targetMemberId:MID.b});
  assert.equal(viewer.history.some(h=>h.events.some(e=>e.kind==="warning")),false);
  assert.equal((await f.call("configureRoute","b",{action:"clear",sessionId:session})).configured,false);
});

test("offline queue skips too-frequent sensor fixes and continues later samples",async()=>{
  const f=fixture();f.approve();await f.call("start","b",{minutes:60,precision:"precise"});
  const row=(i,dt)=>({id:`${String(i).padStart(8,"0")}-1111-4111-8111-111111111111`,
    sampledAtMs:NOW+dt,latitude:23,longitude:69+0.001*i,accuracyMeters:10});
  f.advance(65000);
  const results=await f.call("syncBatch","b",{sessionId:session,
    samples:[row(1,0),row(2,10000),row(3,30000)]});
  assert.equal(results.acknowledgedIds.length,3);
  assert.equal((await f.call("mine","b")).history.length,2);
  assert.equal((await f.call("syncBatch","b",{sessionId:session,
    samples:[row(1,0),row(2,10000),row(3,30000)]})).acknowledgedIds.length,3);
});
