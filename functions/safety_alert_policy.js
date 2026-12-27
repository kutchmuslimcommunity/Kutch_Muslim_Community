"use strict";
/** Advisory travel alerts; no fabricated destination, threat detection, or covert monitoring. */
const P=require("./safety_location_policy");
const B=require("./safety_batch_policy");
const MAX_WAYPOINTS=12;
const NOTICE_COOLDOWN_MS=30*60*1000;
function parseRoute(raw) {
  if (!raw || typeof raw!=="object" || Array.isArray(raw) || !P.SESSION_ID.test(raw.sessionId)) return null;
  if (P.exact(raw,["sessionId","action"]) && raw.action==="clear")
    return {sessionId:raw.sessionId.toLowerCase(),action:"clear"};
  if (!P.exact(raw,["sessionId","action","waypoints","corridorMeters"]) ||
      raw.action!=="set" || !Number.isInteger(raw.corridorMeters) ||
      raw.corridorMeters<100 || raw.corridorMeters>1000 ||
      !Array.isArray(raw.waypoints) || raw.waypoints.length<2 ||
      raw.waypoints.length>MAX_WAYPOINTS) return null;
  let length=0;
  for (let i=0;i<raw.waypoints.length;i++) {
    const item=raw.waypoints[i];
    if (!P.exact(item,["latitude","longitude"]) ||
        !P.coordinates(item.latitude,item.longitude)) return null;
    if (i>0) {
      const prior=raw.waypoints[i-1];
      const distance=P.distanceMeters(prior.latitude,prior.longitude,item.latitude,item.longitude);
      if (distance<30 || distance>100000) return null;
      length+=distance;
    }
  }
  if (length>200000) return null;
  return {action:"set",sessionId:raw.sessionId.toLowerCase(),
    waypoints:raw.waypoints,corridorMeters:raw.corridorMeters};
}
/** Local planar projection is sufficient for short segments; clamps to each waypoint. */
function distanceToSegment(point,a,b) {
  const latScale=111195;
  const lonScale=111195*Math.cos(point.latitude*Math.PI/180);
  const ax=(a.longitude-point.longitude)*lonScale,ay=(a.latitude-point.latitude)*latScale;
  const bx=(b.longitude-point.longitude)*lonScale,by=(b.latitude-point.latitude)*latScale;
  const dx=bx-ax,dy=by-ay;
  const ratio=dx*dx+dy*dy===0?0:Math.max(0,Math.min(1,-(ax*dx+ay*dy)/(dx*dx+dy*dy)));
  return Math.hypot(ax+ratio*dx,ay+ratio*dy);
}
function routeDistance(point,waypoints) {
  if (!Array.isArray(waypoints) || waypoints.length<2) return null;
  return Math.min(...waypoints.slice(1).map((item,i)=>
    distanceToSegment(point,waypoints[i],item)));
}
function evaluate(session,sample,point,now) {
  const state={routeDeviationStreak:session.routeDeviationStreak||0,
    lastRouteWarningAtMs:session.lastRouteWarningAtMs||0,
    nightMovementStreak:session.nightMovementStreak||0,
    lastNightWarningAtMs:session.lastNightWarningAtMs||0,
    lastLowBatteryWarningAtMs:session.lastLowBatteryWarningAtMs||0};
  const alerts=[];
  // Treat poor accuracy as unknown rather than mislabeling a person unsafe.
  if (session.precision!=="precise" || point.accuracyMeters>60) {
    state.routeDeviationStreak=0;state.nightMovementStreak=0;
    return {state,alerts};
  }
  const mode=sample.modeConfidence>=65?sample.transportMode:"unknown";
  const moving=["walking","running","cycling","in_vehicle"].includes(mode);
  if (moving && B.nighttime(now,sample.timezoneOffsetMinutes)) {
    state.nightMovementStreak++;
    if (state.nightMovementStreak>=2 &&
        now-state.lastNightWarningAtMs>=NOTICE_COOLDOWN_MS) {
      alerts.push("night_travel");state.lastNightWarningAtMs=now;
    }
  } else state.nightMovementStreak=0;
  const route=session.expectedRoute;
  const deviation=route?.waypoints?.length>=2?
    routeDistance(point,route.waypoints):null;
  if (moving && deviation!=null &&
      deviation>route.corridorMeters+point.accuracyMeters) {
    state.routeDeviationStreak++;
    if (state.routeDeviationStreak>=2 &&
        now-state.lastRouteWarningAtMs>=NOTICE_COOLDOWN_MS) {
      alerts.push("route_deviation");state.lastRouteWarningAtMs=now;
    }
  } else state.routeDeviationStreak=0;
  if (sample.batteryPercent!=null && sample.batteryPercent<=15 &&
      sample.charging===false && now-state.lastLowBatteryWarningAtMs>=NOTICE_COOLDOWN_MS) {
    alerts.push("low_battery");state.lastLowBatteryWarningAtMs=now;
  }
  return {state,alerts};
}
module.exports={parseRoute,distanceToSegment,routeDistance,evaluate};
