"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const T = require("./safety_trip_policy");
const P = require("./safety_location_policy");
const at = (lat, lon, t, acc=5) => ({latitude:lat, longitude:lon, accuracyMeters:acc, atMs:t});
const base = (t=1000000) => ({precision:"precise", speedLimitKmh:60,
  ...at(23,69,t), latestAtMs:t, distanceMeters:0});
test("speed limit is opt-in and invalid values are not accepted",()=>{
  assert.equal(T.limit(null),null); assert.equal(T.limit(60),60);
  assert.equal(T.limit(10),undefined); assert.equal(T.limit("60"),undefined);
  assert.equal(P.parseStart({minutes:30,precision:"approximate",speedLimitKmh:60}),null);
  assert.equal(P.parseStart({minutes:30,precision:"precise",speedLimitKmh:60}).speedLimitKmh,60);
});
test("stale, imprecise, teleporting samples do not create speed or distance",()=>{
  assert.equal(T.reliableStep(at(23,69,1000000),at(23.1,69,1030000)),null);
  assert.equal(T.reliableStep(at(23,69,1000000,120),at(23.1,69,1030000)),null);
  assert.equal(T.reliableStep(at(23,69,1000000),at(23,69,1400000)),null);
  assert.equal(T.reliableStep(at(23,69,1000000),at(23,69,1030000)).speedKmh,0);
});
test("two reliable overspeed samples trigger one alert with cooldown",()=>{
  const start=base(); let state=start;
  const one=T.evolve(state,at(23,69.006,1030000),1030000);
  assert.ok(one.speedKmh>60); assert.equal(one.alert,false);
  state={...state,...at(23,69.006,1030000),latestAtMs:1030000,...one.state};
  const two=T.evolve(state,at(23,69.012,1060000),1060000);
  assert.ok(two.speedKmh>60); assert.equal(two.alert,true);
  state={...state,...at(23,69.012,1060000),latestAtMs:1060000,...two.state};
  const three=T.evolve(state,at(23,69.018,1090000),1090000);
  assert.equal(three.alert,false);
});
test("approximate mode never computes speed or route analytics",()=>{
  const r=T.evolve({...base(),precision:"approximate",speedLimitKmh:null},
    at(23,69.01,1030000),1030000);
  assert.equal(r.speedKmh,null);assert.equal(r.state.distanceMeters,0);
});
test("automatic stop arrival and departure produce truthful duration",()=>{
  let state={...base(),speedLimitKmh:null};let arrivals=[],departures=[];
  // Stationary points, every 30s; slight GPS drift < uncertainty floor.
  for(let i=1;i<=6;i++) {
    const t=1000000+30000*i;
    const p=at(23,69 + 0.00001*i,t);
    const r=T.evolve(state,p,t);
    arrivals.push(...r.events.filter(e=>e.kind==="arrival"));
    state={...state,...p,latestAtMs:t,...r.state};
  }
  assert.equal(arrivals.length,1);
  const moving=at(23,69.004,1210000);
  const result=T.evolve(state,moving,1210000);
  departures.push(...result.events.filter(e=>e.kind==="departure"));
  assert.equal(departures.length,1);
  assert.ok(departures[0].durationMs>=120000);
});
test("geofence entry and departure duration, ignore uncertain GPS",()=>{
  const spot={home:{name:"Home",latitude:23,longitude:69,radiusMeters:200,inside:null}};
  const a=T.evaluatePlaces(spot,at(23,69,1000000),1000000,P.insidePlace);
  assert.equal(a.events[0].kind,"arrival");
  const b=T.evaluatePlaces(a.items,at(23.0017,69,1030000,80),1030000,P.insidePlace);
  assert.equal(b.events.length,0);
  const c=T.evaluatePlaces(a.items,at(23.01,69,1090000),1090000,P.insidePlace);
  assert.equal(c.events[0].durationMs,90000);
});
