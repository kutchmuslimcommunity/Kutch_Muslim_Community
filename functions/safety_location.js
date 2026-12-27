"use strict";

const crypto = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {activePrivacyOwner} = require("./member_privacy_policy");
const P = require("./safety_location_policy");
const Trip = require("./safety_trip_policy");
const Batch = require("./safety_batch_policy");
const Alerts=require("./safety_alert_policy");

const SESSIONS = "enterpriseSafetyLocationSessionsV3";
const HISTORY = "enterpriseSafetyLocationTimelineV3";
const PLACES = "enterpriseSafetyPlacesV3";
const REL = "enterpriseSafetyRelationshipsV2";
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
function fail(code, message) {throw new HttpsError(code, message);}

function createSafetyLocationCallables({db = getFirestore(), auth = getAuth(), env = process.env,
  clock = () => Date.now(), uuid = () => crypto.randomUUID()} = {}) {
  const call = handler => onCall(OPTIONS, async request => {
    if (!P.safe.safetyStagingAllowed(env))
      fail("failed-precondition", "Location sharing requires isolated approved staging.");
    return handler(request);
  });
  async function member(uid) {
    if (!uid) fail("unauthenticated", "Sign in required.");
    const [record, account] = await Promise.all([
      db.collection("users").doc(uid).get(), auth.getUser(uid).catch(() => null)
    ]);
    if (!activePrivacyOwner(uid, record.data(), account))
      fail("permission-denied", "An activated, verified account is required.");
    return record.data();
  }
  async function approvedWatchers(uid, now) {
    const rows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.safe.MAX_RELATIONSHIPS).get();
    const eligible = rows.docs.filter(d => P.safe.canReadSignal(
      d.data(), d.data()?.requesterUid, uid, now));
    const verified = await Promise.all(eligible.map(async row => {
      try {await member(row.data().requesterUid); return row.data().requesterUid;}
      catch (_) {return null;}
    }));
    return verified.filter(Boolean);
  }
  function timeline(uid) {
    return db.collection(HISTORY).doc(uid).collection("safetySamplesV3");
  }
  const start = call(async request => {
    const input = P.parseStart(request.data);
    if (!input) fail("invalid-argument", "Invalid sharing duration/precision.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    if (!(await approvedWatchers(uid, now)).length)
      fail("failed-precondition", "Invite a watcher and obtain consent first.");
    const sessionId = uuid().toLowerCase();
    if (!P.SESSION_ID.test(sessionId)) fail("internal", "Invalid session identifier.");
    const ref = db.collection(SESSIONS).doc(uid);
    const placeRef = db.collection(PLACES).doc(uid);
    await db.runTransaction(async tx => {
      const [prevSnap, placeSnap] = await Promise.all([tx.get(ref), tx.get(placeRef)]);
      const prev = prevSnap.data();
      if (prev?.active === true && prev?.expiresAtMs > now)
        fail("already-exists", "Stop the current session before starting another.");
      tx.set(ref, {ownerUid: uid, sessionId, active: true, precision: input.precision,
        startsAtMs: now, expiresAtMs: now + input.minutes * 60000,
        speedLimitKmh: input.speedLimitKmh,
        distanceMeters: 0, movingMs: 0, stationaryMs: 0, maxSpeedKmh: 0,
        currentSpeedKmh: null, speedAlertStreak: 0, lastSpeedAlertAtMs: 0,
        batteryPercent: null, charging: null, lastLowBatteryWarningAtMs: 0,
        stopCandidate: null, confirmedStop: null,
        expectedRoute:null,routeDeviationStreak:0,lastRouteWarningAtMs:0,
        nightMovementStreak:0,lastNightWarningAtMs:0,
        latestAtMs: null, latitude: null, longitude: null, accuracyMeters: null,
        expireAt: Timestamp.fromMillis(now + P.HISTORY_MS)});
      if (placeSnap.exists && placeSnap.data()?.ownerUid === uid) {
        const items = Object.fromEntries(Object.entries(placeSnap.data().items || {})
          .map(([key, value]) => [key, {...value, inside: null, enteredAtMs: null}]));
        tx.update(placeRef, {items});
      }
    });
    return {sessionId, startsAtMs: now, expiresAtMs: now + input.minutes * 60000,
      precision: input.precision, speedLimitKmh: input.speedLimitKmh, active: true};
  });
  const stop = call(async request => {
    const input = P.parseSession(request.data);
    if (!input) fail("invalid-argument", "Invalid sharing session.");
    const uid = request.auth?.uid;
    await member(uid);
    const ref = db.collection(SESSIONS).doc(uid);
    await db.runTransaction(async tx => {
      const s = (await tx.get(ref)).data();
      if (!s || s.ownerUid !== uid || s.sessionId !== input.sessionId)
        fail("failed-precondition", "Sharing session no longer exists.");
      if (s.active !== false) tx.update(ref, {active: false, stoppedAtMs: clock(),
        latitude: null, longitude: null, accuracyMeters: null, latestAtMs: null});
    });
    return {stopped: true};
  });
  const publish = call(async request => {
    const input = P.parsePoint(request.data);
    if (!input) fail("invalid-argument", "Invalid GPS sample.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    if (input.sampledAtMs > now + 10000 || now - input.sampledAtMs > P.MAX_SAMPLE_AGE_MS)
      fail("failed-precondition", "GPS sample is too old or in the future.");
    if (!(await approvedWatchers(uid, now)).length)
      fail("failed-precondition", "No currently approved watchers.");
    const sessionRef = db.collection(SESSIONS).doc(uid);
    const placesRef = db.collection(PLACES).doc(uid);
    const pointRef = timeline(uid).doc(`${String(now).padStart(13, "0")}_${uuid()}`);
    let events = [];
    let advisory = {speedKmh: null, alert: false, distanceMeters: 0};
    // Query before the transaction, then re-read every consent document inside
    // the transaction so a concurrent revocation cannot authorize a write.
    const relRows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.safe.MAX_RELATIONSHIPS).get();
    await db.runTransaction(async tx => {
      const consentSnaps = [];
      for (const row of relRows.docs) consentSnaps.push(await tx.get(row.ref));
      if (!consentSnaps.some(row => P.safe.canReadSignal(
        row.data(), row.data()?.requesterUid, uid, now)))
        fail("permission-denied", "Live-location consent was revoked.");
      const [sessionSnap, placeSnap] = await Promise.all([
        tx.get(sessionRef), tx.get(placesRef)
      ]);
      const session = sessionSnap.data();
      if (!P.validSession(session, uid, input.sessionId, now))
        fail("failed-precondition", "Location session expired, was stopped, or changed.");
      if (session.latestAtMs && now - session.latestAtMs < P.MIN_SAMPLE_SPACING_MS)
        fail("resource-exhausted", "Location update too frequent.");
      const point = P.normalizePoint(input, session.precision);
      const spots = {...(placeSnap.data()?.items || {})};
      const geofences = Trip.evaluatePlaces(spots, point, now, P.insidePlace);
      const trip = Trip.evolve(session, point, now);
      events = [...geofences.events, ...trip.events];
      if (geofences.changed) tx.set(placesRef,
        {ownerUid: uid, items: geofences.items}, {merge: true});
      const speedAlert = !!trip.alert;
      advisory = {speedKmh: trip.speedKmh, alert: speedAlert,
        distanceMeters: Math.round(trip.state.distanceMeters)};
      tx.update(sessionRef, {...point, ...trip.state,
        batteryPercent: input.batteryPercent ?? null,
        charging: input.charging ?? null,
        latestAtMs: now, sampledAtMs: input.sampledAtMs});
      tx.create(pointRef, {ownerUid: uid, sessionId: input.sessionId, ...point,
        atMs: now, batteryPercent: input.batteryPercent ?? null,
        charging: input.charging ?? null,
        events, speedKmh: advisory.speedKmh,
        speedAlert: advisory.alert, expireAt: Timestamp.fromMillis(now + P.HISTORY_MS)});
    });
    return {recorded: true, atMs: now, placeEventCount: events.length,
      speedKmh: advisory.speedKmh, speedAlert: advisory.alert,
      distanceMeters: advisory.distanceMeters,
      events: events.slice(0, 8).map(item => ({kind: item.kind, place: item.place,
        ...Number.isFinite(item.durationMs) ? {durationMs: item.durationMs} : {}}))};
  });
  /** Optional user-drawn expected route; never infer a route or track secretly. */
  const configureRoute=call(async request=>{
    const input=Alerts.parseRoute(request.data);
    if (!input) fail("invalid-argument","Invalid expected route.");
    const uid=request.auth?.uid;
    await member(uid);
    const now=clock(),ref=db.collection(SESSIONS).doc(uid);
    await db.runTransaction(async tx=>{
      const session=(await tx.get(ref)).data();
      if (!P.validSession(session,uid,input.sessionId,now))
        fail("failed-precondition","Location session is not active.");
      tx.update(ref,{expectedRoute:input.action==="set"?
        {waypoints:input.waypoints,corridorMeters:input.corridorMeters}:null,
        routeDeviationStreak:0,lastRouteWarningAtMs:0});
    });
    return {configured:input.action==="set"};
  });
  /**
   * Offline recovery: samples are accepted only while the SAME consented session
   * remains active, at most ninety minutes late. No historical backfill after
   * revocation, stop, logout or expiry. A monotonically advanced server cursor
   * makes retrying the same encrypted queue idempotent.
   */
  const syncBatch = call(async request => {
    const input = Batch.parse(request.data);
    if (!input) fail("invalid-argument", "Invalid bounded location batch.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    const relationRows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.safe.MAX_RELATIONSHIPS).get();
    const relationRefs = relationRows.docs.map(row => row.ref);
    const sessionRef = db.collection(SESSIONS).doc(uid);
    const placesRef = db.collection(PLACES).doc(uid);
    return db.runTransaction(async tx => {
      const consents = [];
      for (const ref of relationRefs) consents.push(await tx.get(ref));
      if (!consents.some(doc => P.safe.canReadSignal(
        doc.data(), doc.data()?.requesterUid, uid, now)))
        fail("permission-denied", "All current tracking consent has ended.");
      const [sessionSnap, placesSnap] = await Promise.all([
        tx.get(sessionRef),tx.get(placesRef)]);
      let session = sessionSnap.data();
      if (!P.validSession(session, uid, input.sessionId, now))
        fail("failed-precondition", "Sharing has stopped or expired.");
      const accepted = [], alerts = [];
      let places = {...(placesSnap.data()?.items || {})};
      let placeChanged = false;
      for (const item of input.samples) {
        if (!Batch.withinSession(item, session, now))
          fail("failed-precondition", "A queued sample is too old or outside the session.");
        // Do not insert older or repeated samples into an already advanced route.
        if (Number.isFinite(session.sampledAtMs) &&
            item.sampledAtMs <= session.sampledAtMs) {
          accepted.push(item.id); continue;
        }
        if (Number.isFinite(session.sampledAtMs) &&
            item.sampledAtMs - session.sampledAtMs < P.MIN_SAMPLE_SPACING_MS) {
          // A second sensor fix within the spacing window is safely consumed,
          // not recorded. Otherwise this valid offline queue would be retried
          // forever and prevent later samples from being synchronized.
          accepted.push(item.id); continue;
        }
        const point = P.normalizePoint(item, session.precision);
        const trip = Trip.evolve({...session,latestAtMs:session.sampledAtMs},point,item.sampledAtMs);
        const placeResult = Trip.evaluatePlaces(places,point,item.sampledAtMs,P.insidePlace);
        places=placeResult.items;placeChanged ||= placeResult.changed;
        const warning=Alerts.evaluate(session,item,point,item.sampledAtMs);
        const events=[...trip.events,...placeResult.events,
          ...warning.alerts.map(code=>({kind:"warning",place:code}))];
        const mode = item.modeConfidence >= 65 ? item.transportMode : "unknown";
        const docRef=timeline(uid).doc(`${String(item.sampledAtMs).padStart(13,"0")}_${item.id}`);
        tx.create(docRef,{ownerUid:uid,sessionId:input.sessionId,...point,
          atMs:item.sampledAtMs,batteryPercent:item.batteryPercent??null,
          charging:item.charging??null,transportMode:mode,
          modeConfidence:item.modeConfidence, speedKmh:trip.speedKmh,
          speedAlert:trip.alert,events,
          expireAt:Timestamp.fromMillis(now+P.HISTORY_MS)});
        session={...session,...point,...trip.state,...warning.state,sampledAtMs:item.sampledAtMs,
          latestAtMs:item.sampledAtMs,batteryPercent:item.batteryPercent??null,
          charging:item.charging??null,transportMode:mode};
        if (trip.alert) alerts.push("overspeed");
        alerts.push(...warning.alerts);
        if (placeResult.events.length || trip.events.length) alerts.push("place");
        accepted.push(item.id);
      }
      if (placeChanged) tx.set(placesRef,{ownerUid:uid,items:places},{merge:true});
      if (accepted.length) tx.update(sessionRef,session);
      return {acknowledgedIds:accepted, more:false, alerts:[...new Set(alerts)],
        newestAtMs:session.sampledAtMs??null};
    });
  });
  const mine = call(async request => {
    if (!P.safe.parseEmpty(request.data)) fail("invalid-argument", "Invalid location request.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    const [sessionSnap, pointSnaps, placeSnap] = await Promise.all([
      db.collection(SESSIONS).doc(uid).get(),
      timeline(uid).orderBy("atMs", "desc").limit(P.MAX_TIMELINE).get(),
      db.collection(PLACES).doc(uid).get()
    ]);
    const session = sessionSnap.data();
    const isOwner = session?.ownerUid === uid;
    const sharing = isOwner && session?.active === true && session.expiresAtMs > now;
    const current = isOwner ? {
      active: sharing,
      ...sharing ? {sessionId: session.sessionId, expiresAtMs: session.expiresAtMs} : {},
      precision: session.precision,
      speedLimitKmh: session.speedLimitKmh || null,
      expectedRoute:session.expectedRoute||null,
      distanceMeters: Math.round(session.distanceMeters || 0),
      movingMs: session.movingMs || 0, stationaryMs: session.stationaryMs || 0,
      maxSpeedKmh: session.maxSpeedKmh || 0,
      currentSpeedKmh: sharing ? session.currentSpeedKmh ?? null : null,
      ...(sharing && P.freshPoint(session, now) ?
        {latitude: session.latitude, longitude: session.longitude,
          accuracyMeters: session.accuracyMeters, latestAtMs: session.latestAtMs,
          batteryPercent: session.batteryPercent ?? null,
          charging: session.charging ?? null} : {})
    } : {active: false};
    const history = pointSnaps.docs.map(doc => doc.data()).filter(row =>
      row.ownerUid === uid && Number.isFinite(row.atMs) && now >= row.atMs &&
      now - row.atMs <= P.HISTORY_MS && P.coordinates(row.latitude, row.longitude))
      .map(row => ({atMs: row.atMs, latitude: row.latitude, longitude: row.longitude,
        accuracyMeters: row.accuracyMeters,
        batteryPercent: row.batteryPercent ?? null,
        charging: row.charging ?? null,
        speedKmh: row.speedKmh ?? null, transportMode: row.transportMode || "unknown",
        speedAlert: row.speedAlert === true,
        events: Array.isArray(row.events) ? row.events.slice(0, P.MAX_PLACES)
          .filter(event => event && ["arrival", "departure", "warning"].includes(event.kind) &&
            typeof event.place === "string").map(event => ({place: event.place, kind: event.kind,
              ...Number.isFinite(event.durationMs) ? {durationMs: event.durationMs} : {}})) : []}));
    const savedPlaces = Object.entries(placeSnap.data()?.ownerUid === uid ?
      (placeSnap.data()?.items || {}) : {}).slice(0, P.MAX_PLACES).map(([placeId, row]) =>
      ({placeId, name: row.name, address: row.address || "", latitude: row.latitude, longitude: row.longitude,
        radiusMeters: row.radiusMeters}));
    return {session: current, history, places: savedPlaces, historyLimited: pointSnaps.docs.length === P.MAX_TIMELINE};
  });
  const historyPage = call(async request => {
    const input = P.parseHistory(request.data);
    if (!input) fail("invalid-argument", "Invalid timeline cursor.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    let query = timeline(uid).orderBy("atMs", "desc");
    if (input.beforeAtMs !== null) {
      if (input.beforeAtMs > now) fail("invalid-argument", "Timeline cursor in future.");
      query = query.startAfter(input.beforeAtMs);
    }
    const snapshots = await query.limit(P.MAX_TIMELINE).get();
    const points = snapshots.docs.map(doc => doc.data()).filter(row =>
      row.ownerUid === uid && Number.isFinite(row.atMs) && now >= row.atMs &&
      now - row.atMs <= P.HISTORY_MS && P.coordinates(row.latitude, row.longitude))
      .map(row => ({atMs: row.atMs, latitude: row.latitude, longitude: row.longitude,
        accuracyMeters: row.accuracyMeters,
        batteryPercent: row.batteryPercent ?? null,
        charging: row.charging ?? null,
        speedKmh: row.speedKmh ?? null, transportMode: row.transportMode || "unknown",
        speedAlert: row.speedAlert === true,
        events: Array.isArray(row.events) ? row.events.slice(0, P.MAX_PLACES)
          .filter(item => item && typeof item.place === "string" &&
            ["arrival", "departure", "warning"].includes(item.kind))
          .map(item => ({place: item.place, kind: item.kind,
              ...Number.isFinite(item.durationMs) ? {durationMs: item.durationMs} : {}})) : []}));
    return {history: points, nextBeforeAtMs: snapshots.docs.length === P.MAX_TIMELINE && points.length ?
      points.at(-1).atMs : null};
  });
  const view = call(async request => {
    const input = P.parseView(request.data);
    if (!input) fail("invalid-argument", "Invalid member ID.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    const [claim, census] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(input.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(input.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== census.data()?.uid || targetUid === uid)
      fail("permission-denied", "No active location-sharing consent.");
    const owner = await member(targetUid).catch(() => null);
    if (owner?.memberId !== input.targetMemberId)
      fail("permission-denied", "No active location-sharing consent.");
    const rel = await db.collection(REL).where("requesterUid", "==", uid)
      .limit(P.safe.MAX_RELATIONSHIPS).get();
    const candidateRefs = rel.docs.filter(doc => doc.data()?.targetUid === targetUid)
      .map(doc => doc.ref);
    if (!candidateRefs.length) fail("permission-denied", "No active location-sharing consent.");
    // Atomic consent + position read. A concurrent revocation invalidates/retries
    // this transaction instead of allowing a stale earlier query to grant access.
    return db.runTransaction(async tx => {
      const relationshipSnaps = [];
      for (const ref of candidateRefs) relationshipSnaps.push(await tx.get(ref));
      const snap = await tx.get(db.collection(SESSIONS).doc(targetUid));
      const session = snap.data();
      const accepted = relationshipSnaps.filter(doc => P.safe.canReadSignal(
        doc.data(), uid, targetUid, now));
      if (!accepted.length) fail("permission-denied", "No active location-sharing consent.");
      // Newly approved watchers cannot read points recorded before consent.
      const eligible = accepted.some(doc => doc.data().approvedAtMs <= session?.latestAtMs);
      if (!session || session.ownerUid !== targetUid || !session.active ||
          session.expiresAtMs <= now || !eligible || !P.freshPoint(session, now))
        return {available: false};
      return {available: true, latitude: session.latitude, longitude: session.longitude,
        accuracyMeters: session.accuracyMeters, atMs: session.latestAtMs,
        batteryPercent: session.batteryPercent ?? null,
        charging: session.charging ?? null,
        speedKmh: session.precision === "precise" ? session.currentSpeedKmh ?? null : null,
        expiresAtMs: session.expiresAtMs, precision: session.precision};
    });
  });
  /**
   * Approved watcher: current explicitly shared journey ONLY. Never expose old
   * sessions, pre-approval points, inactive sessions, or owner's saved locations.
   * A final transaction re-reads consent after the bounded history query.
   */
  const journey = call(async request => {
    const input = P.parseJourney(request.data);
    if (!input) fail("invalid-argument", "Invalid journey request.");
    const uid = request.auth?.uid;
    await member(uid);
    const now = clock();
    const [claim, census] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(input.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(input.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== census.data()?.uid || targetUid === uid)
      fail("permission-denied", "Tracking consent required.");
    const target = await member(targetUid).catch(() => null);
    if (target?.memberId !== input.targetMemberId)
      fail("permission-denied", "Tracking consent required.");
    const rels = await db.collection(REL).where("requesterUid", "==", uid)
      .limit(P.safe.MAX_RELATIONSHIPS).get();
    const refs = rels.docs.filter(doc => doc.data()?.targetUid === targetUid)
      .map(doc => doc.ref);
    if (!refs.length) fail("permission-denied", "Tracking consent required.");
    let query = timeline(targetUid).orderBy("atMs", "desc");
    if (input.beforeAtMs != null) {
      if (input.beforeAtMs > now) fail("invalid-argument", "Future cursor.");
      query = query.startAfter(input.beforeAtMs);
    }
    const candidates = await query.limit(P.MAX_TIMELINE).get();
    return db.runTransaction(async tx => {
      const consents = [];
      for (const ref of refs) consents.push(await tx.get(ref));
      const session = (await tx.get(db.collection(SESSIONS).doc(targetUid))).data();
      const authorized = consents.filter(doc => P.safe.canReadSignal(
        doc.data(), uid, targetUid, now));
      if (!authorized.length) fail("permission-denied", "Tracking consent was revoked.");
      if (!session || session.ownerUid !== targetUid || session.active !== true ||
          session.expiresAtMs <= now || !P.freshPoint(session, now))
        return {available: false, history: [], more: false};
      const allowedSinceMs = Math.max(session.startsAtMs,
        Math.min(...authorized.map(doc => doc.data().approvedAtMs)));
      const history = candidates.docs.map(doc => doc.data()).filter(row =>
        row.ownerUid === targetUid && row.sessionId === session.sessionId &&
        Number.isSafeInteger(row.atMs) && row.atMs >= allowedSinceMs &&
        row.atMs <= now && now - row.atMs <= P.HISTORY_MS &&
        P.coordinates(row.latitude, row.longitude))
        .map(row => ({latitude: row.latitude, longitude: row.longitude,
          accuracyMeters: row.accuracyMeters, atMs: row.atMs,
          batteryPercent: row.batteryPercent ?? null,
          charging: row.charging ?? null,
          speedKmh: session.precision === "precise" ? row.speedKmh ?? null : null,
          transportMode: session.precision === "precise" ? row.transportMode || "unknown" : "unknown",
          events: Array.isArray(row.events) ? row.events.filter(e =>
            e && ["arrival", "departure"].includes(e.kind) &&
            typeof e.place === "string").slice(0, P.MAX_PLACES)
            .map(e => ({kind: e.kind, place: e.place,
              ...Number.isFinite(e.durationMs) ? {durationMs: e.durationMs} : {}})) : []}));
      return {available: true, history, more: candidates.docs.length === P.MAX_TIMELINE &&
        history.length > 0, nextBeforeAtMs: history.length > 0 ? history.at(-1).atMs : null,
        session: {precision: session.precision,
          distanceMeters: session.precision === "precise" ? Math.round(session.distanceMeters || 0) : null,
          maxSpeedKmh: session.precision === "precise" ? session.maxSpeedKmh || 0 : null,
          movingMs: session.precision === "precise" ? session.movingMs || 0 : null,
          stationaryMs: session.precision === "precise" ? session.stationaryMs || 0 : null}};
    });
  });
  const place = call(async request => {
    const input = P.parsePlace(request.data);
    if (!input) fail("invalid-argument", "Invalid safe place.");
    const uid = request.auth?.uid;
    await member(uid);
    const ref = db.collection(PLACES).doc(uid);
    await db.runTransaction(async tx => {
      const snap = await tx.get(ref);
      const items = {...(snap.data()?.items || {})};
      if (input.action === "delete") delete items[input.placeId];
      else {
        if (!items[input.placeId] && Object.keys(items).length >= P.MAX_PLACES)
          fail("resource-exhausted", "Maximum three safe places.");
        items[input.placeId] = {name: input.name, address: input.address, latitude: input.latitude,
          longitude: input.longitude, radiusMeters: input.radiusMeters,
          inside: null};
      }
      tx.set(ref, {ownerUid: uid, items});
    });
    return {saved: true};
  });
  const clearHistory = call(async request => {
    if (!P.safe.parseEmpty(request.data)) fail("invalid-argument", "Invalid deletion request.");
    const uid = request.auth?.uid;
    await member(uid);
    // Bounded batches are necessary for large timelines. Repeat until more=false.
    const snapshot = await timeline(uid).orderBy("atMs", "desc").limit(100).get();
    const batch = db.batch();
    snapshot.docs.forEach(doc => batch.delete(doc.ref));
    await batch.commit();
    // Historical derived metrics are private location history too. Clear them.
    const sessionRef = db.collection(SESSIONS).doc(uid);
    await db.runTransaction(async tx => {
      const snap = await tx.get(sessionRef);
      if (snap.data()?.ownerUid === uid) tx.update(sessionRef, {
        distanceMeters: 0, movingMs: 0, stationaryMs: 0, maxSpeedKmh: 0,
        currentSpeedKmh: null, stopCandidate: null, confirmedStop: null,
        speedAlertStreak: 0, lastSpeedAlertAtMs: 0
      });
    });
    return {deleted: snapshot.docs.length, more: snapshot.docs.length === 100};
  });
  return {start, stop, publish, syncBatch, configureRoute, mine, historyPage, view, journey, place, clearHistory};
}
module.exports = {createSafetyLocationCallables};
