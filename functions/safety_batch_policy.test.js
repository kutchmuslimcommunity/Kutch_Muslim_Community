"use strict";
const {test}=require("node:test");const assert=require("node:assert/strict");
const P=require("./safety_batch_policy");
const id="11111111-1111-4111-8111-111111111111";
const base={id,latitude:23.25,longitude:69.55,accuracyMeters:12,sampledAtMs:1900000000000};
const session={startsAtMs:1899999600000,expiresAtMs:1900000800000};
function batch(samples){return {sessionId:id,samples};}
test("valid bounded queued sample accepted",()=>{
  assert.equal(P.parse(batch([base])).samples[0].transportMode,"unknown");
  assert.equal(P.withinSession(base,session,1900000010000),true);
});
test("reject arbitrary keys, forged sender, duplicate and non-monotonic time",()=>{
  assert.equal(P.parse({...batch([base]),ownerUid:"other"}),null);
  assert.equal(P.parse(batch([{...base,admin:true}])),null);
  assert.equal(P.parse(batch([base,base])),null);
  assert.equal(P.parse(batch([{...base,sampledAtMs:100},{...base,id:"22222222-2222-4222-8222-222222222222",sampledAtMs:99}])),null);
});
test("reject stale or out-of-session replay, even with valid UUID",()=>{
  assert.equal(P.withinSession({...base,sampledAtMs:1899999500000},session,1900000010000),false);
  assert.equal(P.withinSession(base,session,1900006000000),false);
  assert.equal(P.withinSession({...base,sampledAtMs:1900000800001},session,1900000800100),false);
});
test("recognition labels are advisory and confidence bounded",()=>{
  assert.equal(P.parse(batch([{...base,transportMode:"train",modeConfidence:95}])),null);
  assert.equal(P.parse(batch([{...base,transportMode:"walking",modeConfidence:80}])).samples[0].transportMode,"walking");
  assert.equal(P.parse(batch([{...base,transportMode:"in_vehicle",modeConfidence:110}])),null);
});
test("at most ten points in one request",()=>{
  const points=Array.from({length:11},(_,i)=>({...base,id:`${String(i).padStart(8,'0')}-1111-4111-8111-111111111111`,sampledAtMs:base.sampledAtMs+i*30000}));
  assert.equal(P.parse(batch(points)),null);
});
test("night travel is timezone aware, not inferred from user's identity",()=>{
  const date=Date.UTC(2026,10,14,19,0); // 00:30 IST
  assert.equal(P.nighttime(date,330),true);
  assert.equal(P.nighttime(date,0),false);
});
