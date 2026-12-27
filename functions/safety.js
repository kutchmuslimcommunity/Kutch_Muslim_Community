"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const crypto=require("node:crypto");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const {activePrivacyOwner} = require("./member_privacy_policy");
const P = require("./safety_policy");

const REL = "enterpriseSafetyRelationshipsV2";
const SIGNAL = "enterpriseSafetySignalsV2";
const SIGNAL_AUDIT = "enterpriseSafetySignalAuditV2";
const PUSH_DEVICES = "enterpriseSafetyPushDevicesV2";
const SOS_ACK = "enterpriseSafetySosAcknowledgementsV3";
const PUSH_RECEIPTS="enterpriseSafetyPushReceiptsV4";
const BUDGET = "enterpriseSafetyLimitsV2";
const PAIRS = "enterpriseSafetyInvitationPairsV2";
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
function fail(code, reason) {throw new HttpsError(code, reason);}
function enabled(env) {
  if (!P.safetyStagingAllowed(env)) fail("failed-precondition", "Safety is unavailable outside approved staging.");
}
async function active(uid, db, auth) {
  if (!uid) fail("unauthenticated", "Sign in required.");
  const [profile, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid).catch(() => null)
  ]);
  if (!activePrivacyOwner(uid, profile.data(), user))
    fail("permission-denied", "Verified, activated membership required.");
  return profile.data();
}
async function consumeBudget(db, uid, type, max, windowMs, now) {
  const ref = db.collection(BUDGET).doc(`${type}_${uid}`);
  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    const previous = snap.data() || {};
    const start = Number.isFinite(previous.startMs) && now - previous.startMs < windowMs ? previous.startMs : now;
    const count = start === previous.startMs ? (previous.count || 0) + 1 : 1;
    if (count > max) fail("resource-exhausted", "Safety request limit reached.");
    tx.set(ref, {startMs: start, count, expireAt: Timestamp.fromMillis(start + windowMs)});
  });
}
function createSafetyCallables({db = getFirestore(), auth = getAuth(),
  messaging = getMessaging(), env = process.env, clock = () => Date.now()} = {}) {
  const call = handler => onCall(OPTIONS, async request => {
    enabled(env);
    return handler(request);
  });
  const request = call(async request => {
    const payload = P.parseRequest(request.data);
    if (!payload) fail("invalid-argument", "Invalid tracking request.");
    const uid = request.auth?.uid;
    const requester = await active(uid, db, auth);
    if (requester.memberId === payload.targetMemberId)
      fail("invalid-argument", "Cannot track yourself.");
    const [claim, registry] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(payload.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(payload.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== registry.data()?.uid || targetUid === uid)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    const target = await active(targetUid, db, auth).catch(() => null);
    if (target?.memberId !== payload.targetMemberId)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    const now = clock();
    // Count only effective invitations: rejected, revoked and expired requests
    // must not permanently lock a member out of fresh family approvals.
    const [inbox, existing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", targetUid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    if (inbox.docs.filter(doc => P.activeInvitation(doc.data(), now)).length >= P.MAX_RELATIONSHIPS ||
        existing.docs.some(doc => doc.data()?.targetUid === targetUid &&
          P.activeInvitation(doc.data(), now)))
      fail("resource-exhausted", "Safety invitation not available for this member.");
    await consumeBudget(db, uid, "invite", 10, 24 * 60 * 60 * 1000, now);
    const ref = db.collection(REL).doc(payload.requestId);
    // One transactional pair key closes the two-UUID concurrent invitation
    // race. Only the person being watched may accept the resulting request.
    const pairId = crypto.createHash("sha256").update(`${uid}:${targetUid}`).digest("hex");
    const pairRef = db.collection(PAIRS).doc(pairId);
    await db.runTransaction(async tx => {
      const [prior, pairSnap] = await Promise.all([tx.get(ref), tx.get(pairRef)]);
      if (prior.exists) fail("already-exists", "Duplicate invitation ID.");
      const pair = pairSnap.data();
      if (pair?.requesterUid === uid && pair?.targetUid === targetUid &&
          P.UUID.test(pair.requestId || "")) {
        const old = (await tx.get(db.collection(REL).doc(pair.requestId))).data();
        if (P.activeInvitation(old, now))
          fail("resource-exhausted", "A tracking relationship already exists.");
      }
      tx.set(pairRef, {requestId: payload.requestId, requesterUid: uid,
        targetUid, updatedAtMs: now});
      tx.create(ref, {requestId: payload.requestId, requesterUid: uid,
        targetUid, requesterMemberId: requester.memberId, targetMemberId: target.memberId,
        mode: payload.mode, status: "pending", createdAtMs: now, expiresAtMs: now + P.REQUEST_LIFETIME_MS,
        expireAt: Timestamp.fromMillis(now + P.REQUEST_LIFETIME_MS + 30 * 24 * 60 * 60 * 1000)});
    });
    return {submitted: true};
  });
  const decide = call(async request => {
    const payload = P.parseDecision(request.data);
    if (!payload) fail("invalid-argument", "Invalid decision.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || row.targetUid !== uid) fail("permission-denied", "Only invited member may decide.");
      if (row.status !== "pending" || now > row.expiresAtMs)
        fail("failed-precondition", "Invitation is no longer pending.");
      tx.update(ref, {status: payload.decision === "accept" ? "accepted" : "rejected",
        decidedAtMs: now, approvedAtMs: payload.decision === "accept" ? now : null});
    });
    return {status: payload.decision === "accept" ? "accepted" : "rejected"};
  });
  const revoke = call(async request => {
    const payload = P.parseRevoke(request.data);
    if (!payload) fail("invalid-argument", "Invalid request ID.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || (row.targetUid !== uid && row.requesterUid !== uid))
        fail("permission-denied", "Not your relationship.");
      if (row.status === "revoked") return;
      tx.update(ref, {status: "revoked", revokedAtMs: clock()});
    });
    return {revoked: true};
  });
  const list = call(async request => {
    if (!P.parseEmpty(request.data)) fail("invalid-argument", "Invalid list request.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const [incoming, outgoing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    const now = clock();
    const dedup = new Map();
    for (const doc of [...incoming.docs, ...outgoing.docs]) {
      const row = doc.data();
      if (row && row.requestId === doc.id && (row.targetUid === uid || row.requesterUid === uid))
        dedup.set(doc.id, P.publicRelation(row, uid, now));
    }
    // Only active, consented watchers may see the latest signal. Each watched
    // member is reverified on every read so a suspended account is hidden.
    const records = [...dedup.values()].slice(0, 2 * P.MAX_RELATIONSHIPS);
    const withSignals = await Promise.all(records.map(async row => {
      if (row.direction !== "outgoing" || row.status !== "accepted") return row;
      const relation = outgoing.docs.find(d => d.id === row.requestId)?.data();
      if (!P.canReadSignal(relation, uid, relation?.targetUid, now)) return row;
      const checked = await active(relation.targetUid, db, auth).catch(() => null);
      if (!checked || checked.memberId !== row.memberId) return row;
      const signal = (await db.collection(SIGNAL).doc(relation.targetUid).get()).data();
      if (!P.freshSignal(signal, relation.targetUid, now) ||
          signal.atMs < relation.approvedAtMs) return row;
      const acknowledged = signal.kind === "SOS" &&
        (await db.collection(SOS_ACK).doc(`${relation.targetUid}_${uid}_${signal.atMs}`).get())
          .data()?.acknowledgedAtMs > 0;
      return {...row, signal: signal.kind, signalAtMs: signal.atMs,
        ...signal.kind === "SOS" ? {sosAcknowledged: !!acknowledged} : {},
        ...signal.kind === "SOS" && signal.location &&
          now - signal.atMs <= 15 * 60000 ? {sosLocation: signal.location} : {}};
    }));
    const device = (await db.collection(PUSH_DEVICES).doc(uid).get()).data();
    const pushEnabled = device?.ownerUid === uid && device.enabled === true &&
      Number(device.expiresAtMs || 0) > now;
    const mySignal=(await db.collection(SIGNAL).doc(uid).get()).data();
    let mySosStatus=null;
    if (P.freshSignal(mySignal,uid,now) && mySignal.kind==="SOS") {
      const eligible=incoming.docs.filter(doc=>P.canReadSignal(
        doc.data(),doc.data()?.requesterUid,uid,now));
      const verified=await Promise.all(eligible.map(async doc=>
        active(doc.data().requesterUid,db,auth).then(()=>true).catch(()=>false)));
      const watchers=eligible.filter((_,i)=>verified[i]);
      const results=await Promise.all(watchers.map(async doc=>{
        const watcher=doc.data().requesterUid;
        const ack=(await db.collection(SOS_ACK)
          .doc(`${uid}_${watcher}_${mySignal.atMs}`).get()).data();
        const receiptId=mySignal.receiptId;
        const receipt=receiptId && P.UUID.test(receiptId) ?
          (await db.collection(PUSH_RECEIPTS).doc(`${receiptId}_${watcher}`).get()).data() : null;
        return {acknowledged:Number(ack?.acknowledgedAtMs||0)>0,
          received:Number(receipt?.receivedAtMs||0)>0 && receipt.ownerUid===uid &&
            receipt.watcherUid===watcher};
      }));
      mySosStatus={atMs:mySignal.atMs,approvedCount:watchers.length,
        pushAcceptedCount:Math.min(watchers.length,Number(mySignal.pushAcceptedCount||0)),
        deviceReceivedCount:results.filter(r=>r.received).length,
        acknowledgedCount:results.filter(r=>r.acknowledged).length};
    }
    return {relationships: withSignals, pushEnabled, mySosStatus, truncated: incoming.docs.length === P.MAX_RELATIONSHIPS ||
      outgoing.docs.length === P.MAX_RELATIONSHIPS};
  });
  // Explicit opt-in. The Admin SDK stores one short-lived device token per account.
  // Disabling removes the token; clients cannot read this collection directly.
  const pushOptIn = call(async request => {
    const input = P.parsePushOptIn(request.data);
    if (!input) fail("invalid-argument", "Invalid notification consent.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const ref = db.collection(PUSH_DEVICES).doc(uid);
    if (!input.enabled) {
      await ref.delete();
      return {enabled: false};
    }
    const now = clock();
    await consumeBudget(db, uid, "push", 10, 24 * 60 * 60 * 1000, now);
    await ref.set({ownerUid: uid, token: input.token, enabled: true,
      enrolledAtMs: now, expiresAtMs: now + 7 * 24 * 60 * 60 * 1000,
      expireAt: Timestamp.fromMillis(now + 7 * 24 * 60 * 60 * 1000)});
    return {enabled: true};
  });
  const publish = call(async request => {
    const payload = P.parseSignal(request.data);
    if (!payload) fail("invalid-argument", "Invalid signal.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const rows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.MAX_RELATIONSHIPS).get();
    const approved = rows.docs.filter(doc => P.canReadSignal(
      doc.data(), doc.data()?.requesterUid, uid, now));
    const currentWatchers = await Promise.all(approved.map(async doc =>
      active(doc.data().requesterUid, db, auth).then(() => true).catch(() => false)));
    const watcherUids = approved.filter((_, i) => currentWatchers[i])
      .map(doc => doc.data().requesterUid);
    const count = watcherUids.length;
    if (!count) fail("failed-precondition", "You have no approved watchers.");
    await consumeBudget(db, uid, "signal", payload.kind === "SOS" ? 3 : 10,
      60 * 60 * 1000, now);
    const sosLocation = payload.kind === "SOS" && payload.location &&
      payload.location.sampledAtMs <= now + 10000 &&
      now - payload.location.sampledAtMs <= 120000 ?
        {latitude: Number(payload.location.latitude.toFixed(5)),
          longitude: Number(payload.location.longitude.toFixed(5)),
          accuracyMeters: Math.round(payload.location.accuracyMeters),
          atMs: payload.location.sampledAtMs,
          ...(payload.location.batteryPercent === undefined ? {} : {
            batteryPercent: payload.location.batteryPercent,
            speedKmh: payload.location.speedKmh})} : null;
    const receiptId=(payload.kind==="HELP" || payload.kind==="SOS") ?
      crypto.randomUUID() : null;
    const event = db.collection(SIGNAL_AUDIT).doc();
    await db.runTransaction(async tx => {
      tx.set(db.collection(SIGNAL).doc(uid), {ownerUid: uid, kind: payload.kind,
        atMs: now, location: sosLocation, receiptId, pushAcceptedCount:0, expireAt: Timestamp.fromMillis(now + P.SIGNAL_LIFETIME_MS)});
      tx.create(event, {ownerUid: uid, kind: payload.kind, atMs: now,
        expireAt: Timestamp.fromMillis(now + 30 * 24 * 60 * 60 * 1000)});
    });
    // Staging beta: a HELP signal may send a generic FCM notification to
    // explicitly opted-in *approved* watchers. The payload includes NO name,
    // member ID, position or private status. FCM acceptance is not delivery.
    let pushAcceptedCount = 0;
    if (receiptId && count) {
      try {
        const devices=await Promise.all(watcherUids.map(watcherUid =>
          db.collection(PUSH_DEVICES).doc(watcherUid).get()));
        const seen=new Set();
        const recipients=watcherUids.map((watcherUid,i)=>({watcherUid,
          device:devices[i].data()})).filter(({watcherUid,device})=>
          device?.ownerUid===watcherUid && device.enabled===true &&
          device.expiresAtMs>now && P.validPushToken(device.token) &&
          !seen.has(device.token) && !!seen.add(device.token));
        // Persist per-recipient receipts before attempting FCM. A push accepted
        // by FCM is not considered received or acknowledged.
        await Promise.all(recipients.map(({watcherUid})=>
          db.collection(PUSH_RECEIPTS).doc(`${receiptId}_${watcherUid}`).set({
            ownerUid:uid,watcherUid,signalAtMs:now,receiptId,receivedAtMs:null,
            expireAt:Timestamp.fromMillis(now+24*60*60*1000)})));
        if (recipients.length) {
          const result=await messaging.sendEachForMulticast({
            tokens:recipients.map(r=>r.device.token),
            data:{screen:"safety",receiptId},
            android:{priority:"high",ttl:15*60*1000}});
          pushAcceptedCount=Math.min(recipients.length,Number(result.successCount||0));
        }
        await db.runTransaction(async tx=>{
          const ref=db.collection(SIGNAL).doc(uid);
          const current=(await tx.get(ref)).data();
          if (current?.atMs===now && current?.receiptId===receiptId)
            tx.update(ref,{pushAcceptedCount});
        });
      } catch (_) {
        // A failed FCM request must never erase the recorded private SOS.
      }
    }
    return {recorded: true, watcherCount: count, pushAcceptedCount,
      deliveryConfirmed: false};
  });
  /** A receipt proves app callback invocation, not that a human saw or acted on it. */
  const pushReceived=call(async request=>{
    const input=request.data;
    if (!P.exact(input,["receiptId"]) || !P.UUID.test(input.receiptId))
      fail("invalid-argument","Invalid receipt.");
    const uid=request.auth?.uid;
    await active(uid,db,auth);
    const now=clock();
    const ref=db.collection(PUSH_RECEIPTS).doc(`${input.receiptId}_${uid}`);
    return db.runTransaction(async tx=>{
      const receipt=(await tx.get(ref)).data();
      if (!receipt || receipt.watcherUid!==uid || receipt.receiptId!==input.receiptId ||
          !Number.isSafeInteger(receipt.signalAtMs) ||
          receipt.signalAtMs>now || now-receipt.signalAtMs>60*60*1000)
        fail("permission-denied","Receipt is unavailable.");
      const rels=await db.collection(REL).where("requesterUid","==",uid)
        .limit(P.MAX_RELATIONSHIPS).get();
      // Prequery is not authoritative; consent refs are re-read in transaction.
      const refs=rels.docs.filter(doc=>doc.data()?.targetUid===receipt.ownerUid);
      const consent=[];
      for (const row of refs) consent.push(await tx.get(db.collection(REL).doc(row.id)));
      if (!consent.some(row=>P.canReadSignal(row.data(),uid,receipt.ownerUid,now)))
        fail("permission-denied","Safety permission ended.");
      const signal=(await tx.get(db.collection(SIGNAL).doc(receipt.ownerUid))).data();
      if (!P.freshSignal(signal,receipt.ownerUid,now) ||
          signal.atMs!==receipt.signalAtMs || signal.receiptId!==input.receiptId)
        fail("failed-precondition","Signal is no longer current.");
      if (!receipt.receivedAtMs) tx.update(ref,{receivedAtMs:now});
      return {received:true};
    });
  });
  /** Watcher explicitly acknowledges the currently active SOS; not rescue dispatch. */
  const acknowledgeSos = call(async request => {
    const input = P.parseSosAck(request.data);
    if (!input) fail("invalid-argument", "Invalid SOS acknowledgement.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const [claim, census] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(input.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(input.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== census.data()?.uid || targetUid === uid)
      fail("permission-denied", "No tracking consent.");
    await active(targetUid, db, auth);
    const rels = await db.collection(REL).where("requesterUid", "==", uid)
      .limit(P.MAX_RELATIONSHIPS).get();
    const relRefs = rels.docs.filter(d => d.data()?.targetUid === targetUid)
      .map(d => db.collection(REL).doc(d.id));
    if (!relRefs.length) fail("permission-denied", "No tracking consent.");
    const now = clock();
    const ackRef = db.collection(SOS_ACK).doc(`${targetUid}_${uid}_${input.sosAtMs}`);
    return db.runTransaction(async tx => {
      const rows = [];
      for (const ref of relRefs) rows.push(await tx.get(ref));
      if (!rows.some(doc => P.canReadSignal(doc.data(), uid, targetUid, now) &&
          doc.data()?.approvedAtMs <= input.sosAtMs))
        fail("permission-denied", "Tracking permission revoked.");
      const event = (await tx.get(db.collection(SIGNAL).doc(targetUid))).data();
      if (!P.freshSignal(event, targetUid, now) || event.kind !== "SOS" ||
          event.atMs !== input.sosAtMs)
        fail("failed-precondition", "SOS no longer available.");
      tx.set(ackRef, {targetUid, watcherUid: uid, sosAtMs: input.sosAtMs,
        acknowledgedAtMs: now, expireAt: Timestamp.fromMillis(now + 30 * 24 * 60 * 60 * 1000)});
      return {acknowledged: true};
    });
  });
  return {request, decide, revoke, list, publish, pushOptIn, acknowledgeSos, pushReceived};
}
module.exports = {createSafetyCallables};
