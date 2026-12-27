"use strict";
const {test}=require("node:test"),assert=require("node:assert/strict");
const A=require("./safety_alert_policy");
const id="11111111-1111-4111-8111-111111111111";
const route={action:"set",sessionId:id,corridorMeters:150,waypoints:[
  {latitude:23,longitude:69},{latitude:23,longitude:69.02}]};
const sample={sampledAtMs:Date.UTC(2026,10,14,19,0),timezoneOffsetMinutes:330,
  transportMode:"in_vehicle",modeConfidence:90,batteryPercent:12,charging:false};
const session={precision:"precise",expectedRoute:route};
test("route input rejects forged owner, global routes, invalid bends and radius",()=>{
 assert.ok(A.parseRoute(route));
 assert.equal(A.parseRoute({...route,ownerUid:"other"}),null);
 assert.equal(A.parseRoute({...route,corridorMeters:10}),null);
 assert.equal(A.parseRoute({...route,waypoints:[route.waypoints[0],route.waypoints[0]]}),null);
 assert.deepEqual(A.parseRoute({sessionId:id,action:"clear"}),{sessionId:id,action:"clear"});
});
test("route off-corridor detection only after consecutive reliable motion samples",()=>{
 const point={latitude:23.01,longitude:69.01,accuracyMeters:10};
 const first=A.evaluate(session,sample,point,sample.sampledAtMs);
 assert.deepEqual(first.alerts,["low_battery"]);
 const second=A.evaluate({...session,...first.state},sample,point,sample.sampledAtMs+30000);
 assert.ok(second.alerts.includes("route_deviation"));
 assert.ok(second.alerts.includes("night_travel"));
 const near=A.evaluate({...session,...second.state},sample,
   {latitude:23,longitude:69.01,accuracyMeters:10},sample.sampledAtMs+60000);
 assert.equal(near.state.routeDeviationStreak,0);
});
test("no route warning without explicit route, low confidence or poor GPS",()=>{
 const point={latitude:23.01,longitude:69.01,accuracyMeters:10};
 assert.equal(A.evaluate({precision:"precise"},sample,point,sample.sampledAtMs).alerts.includes("route_deviation"),false);
 assert.equal(A.evaluate(session,{...sample,modeConfidence:10},point,sample.sampledAtMs).state.routeDeviationStreak,0);
 assert.equal(A.evaluate(session,sample,{...point,accuracyMeters:120},sample.sampledAtMs).alerts.length,0);
});
