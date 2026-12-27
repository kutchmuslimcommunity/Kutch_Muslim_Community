"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldPath} = require("firebase-admin/firestore");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {createAdminStepUp} = require("./admin_step_up");
const {FOUNDER, adminStagingAllowed, authorizedAdmin} = require("./admin_desk_policy");
const {parseProposal, parseDecision, parseQueue, authorityCanManage,
  sameScope, projection} = require("./admin_roles_policy");

const AUTHORITY = "enterpriseAdminAuthorityV2";
const PROPOSALS = "enterpriseAdminProposalsV2";
const AUDIT = "enterpriseAdminAuditV2";
const RATE_LIMITS = "enterpriseAdminRequestLimitsV2";
const MAX_DAILY_PROPOSALS = 10;
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 60,
  maxInstances: 3, enforceAppCheck: true};

function error(code, message) {return new HttpsError(code, message);}
function stamp() {return new Date().toISOString();}
function baseAudit(row, action, uid) {
  return {requestId: row.requestId, kind: row.kind, action, actorUid: uid,
    proposerUid: row.proposerUid, targetUid: row.targetUid,
    targetMemberId: row.targetMemberId, role: row.role, scope: row.scope,
    timestamp: stamp()};
}
function equalTarget(a, b) {
  return !!a && a.memberId === b.targetMemberId && a.role === b.role &&
    sameScope(a, b.scope) && a.uid === b.targetUid;
}

function createAdminRoleCallables({db = getFirestore(), auth = getAuth(), otp = createAdminStepUp({db, auth})} = {}) {
  const roles = db.collection(AUTHORITY);
  const proposals = db.collection(PROPOSALS);
  const audits = db.collection(AUDIT);

  async function actorFor(uid) {
    if (!uid) throw error("unauthenticated", "Sign-in required.");
    const [user, profile, assignment] = await Promise.all([
      auth.getUser(uid).catch(() => null), db.collection("users").doc(uid).get(), roles.doc(uid).get()
    ]);
    if (!authorizedAdmin(uid, user, profile.data(), assignment.data()))
      throw error("permission-denied", "Active administrator authorization required.");
    return {uid, user, profile: profile.data(), role: assignment.data()};
  }

  async function findTarget(memberId, forRevocation = false) {
    const snap = await db.collection("users").where("memberId", "==", memberId).limit(2).get();
    if (snap.docs.length !== 1) throw error("failed-precondition", "Unique activated member not found.");
    const doc = snap.docs[0];
    const authUser = await auth.getUser(doc.id).catch(() => null);
    // Inactive/deceased targets cannot RECEIVE authority, but an authorized
    // administrator must still be able to REVOKE their stale assignment.
    // The transaction below requires the exact active role/UID/scope match.
    if (doc.data().memberId !== memberId || memberId === FOUNDER ||
        (!forRevocation && !activePrivacyOwner(doc.id, doc.data(), authUser)))
      throw error("failed-precondition", "Target account is not eligible.");
    return {uid: doc.id, user: authUser};
  }

  async function propose(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseProposal(request.data);
    if (!input) throw error("invalid-argument", "Invalid appointment request.");
    const actor = await actorFor(request.auth?.uid);
    if (!authorityCanManage(actor.role, input.role, input.scope) ||
        actor.profile.memberId === input.targetMemberId)
      throw error("permission-denied", "Role or scope is outside your authority.");
    const verifiedOtp = await otp.prepareProof(actor.uid, "propose", request.data.stepUp, actor);
    const target = await findTarget(input.targetMemberId, input.kind === "revoke");
    const requestRef = proposals.doc(input.requestId);
    const targetRef = roles.doc(target.uid);
    const auditRef = audits.doc();
    const day = stamp().slice(0, 10);
    const rateRef = db.collection(RATE_LIMITS).doc(`${actor.uid}_${day}`);
    let replay = false;
    await db.runTransaction(async tx => {
      const [requestSnap, actorSnap, actorProfile, targetSnap, targetProfile, rateSnap] = await Promise.all([
        tx.get(requestRef), tx.get(roles.doc(actor.uid)),
        tx.get(db.collection("users").doc(actor.uid)), tx.get(targetRef),
        tx.get(db.collection("users").doc(target.uid)), tx.get(rateRef)
      ]);
      // Consume a one-use phone proof in the SAME transaction as the proposal.
      // Idempotent replay must not consume a second challenge.
      // Recheck the authoritative role and target identity inside the transaction.
      if (!authorizedAdmin(actor.uid, actor.user, actorProfile.data(), actorSnap.data()) ||
          !authorityCanManage(actorSnap.data(), input.role, input.scope) ||
          (input.kind === "grant" &&
            !activePrivacyOwner(target.uid, targetProfile.data(), target.user)) ||
          targetProfile.data()?.memberId !== input.targetMemberId)
        throw error("permission-denied", "Authority changed; retry after refreshing.");
      const current = targetSnap.data();
      if (requestSnap.exists) {
        const old = requestSnap.data();
        if (old.proposerUid === actor.uid && old.targetUid === target.uid &&
            old.kind === input.kind && old.role === input.role &&
            old.targetMemberId === input.targetMemberId && sameScope(old.scope, input.scope)) {
          replay = true; return;
        }
        throw error("already-exists", "Request ID already used for a different action.");
      }
      await verifiedOtp.consume(tx, actorProfile.data());
      if ((rateSnap.data()?.count || 0) >= MAX_DAILY_PROPOSALS)
        throw error("resource-exhausted", "Daily administrator request limit reached.");
      if (input.kind === "grant") {
        if (current && !["revoked"].includes(current.status))
          throw error("failed-precondition", "Target already has an active or pending authority.");
      } else if (!current || current.status !== "active" ||
          !equalTarget(current, {targetUid: target.uid, targetMemberId: input.targetMemberId,
            role: input.role, scope: input.scope}) || current.protectedFounder) {
        throw error("failed-precondition", "The target role or scope has changed.");
      }
      const proposal = {...input, proposerUid: actor.uid, targetUid: target.uid,
        status: "pending", createdAt: stamp()};
      tx.create(requestRef, proposal);
      tx.create(auditRef, baseAudit(proposal, "proposed", actor.uid));
      tx.set(rateRef, {count:(rateSnap.data()?.count || 0) + 1,
        ownerUid:actor.uid, day, updatedAt:stamp()});
    });
    return {requestId: input.requestId, status: replay ? "existing" : "pending"};
  }

  async function list(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseQueue(request.data);
    if (!input) throw error("invalid-argument", "Invalid queue request.");
    const actor = await actorFor(request.auth?.uid);
    if (actor.role.role === "subadmin") throw error("permission-denied", "Approver role required.");
    let query = proposals.where("status", "==", "pending").orderBy(FieldPath.documentId());
    if (input.cursor) query = query.startAfter(input.cursor);
    const snap = await query.limit(40).get();
    const result = [];
    let last = "";
    for (const doc of snap.docs) {
      last = doc.id;
      const row = doc.data();
      if (row.proposerUid === actor.uid || row.targetUid === actor.uid ||
          !authorityCanManage(actor.role, row.role, row.scope)) continue;
      result.push(projection(row));
      if (result.length === input.limit) break;
    }
    return {records: result, cursor: last && (result.length === input.limit ||
      snap.docs.length === 40) ? last : null};
  }

  async function decide(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseDecision(request.data);
    if (!input) throw error("invalid-argument", "Invalid approval request.");
    const actor = await actorFor(request.auth?.uid);
    const verifiedOtp = await otp.prepareProof(actor.uid, "decide", request.data.stepUp, actor);
    const ref = proposals.doc(input.requestId);
    const initial = (await ref.get()).data();
    if (!initial) throw error("not-found", "No pending request.");
    if (initial.targetMemberId === FOUNDER || initial.targetUid === actor.uid ||
        initial.proposerUid === actor.uid ||
        !authorityCanManage(actor.role, initial.role, initial.scope))
      throw error("permission-denied", "Independent second approver required.");
    // Only a matching, eligible current account can receive privileges.
    const targetUser = await auth.getUser(initial.targetUid).catch(() => null);
    const targetProfile = (await db.collection("users").doc(initial.targetUid).get()).data();
    if (initial.kind === "grant" &&
        (!activePrivacyOwner(initial.targetUid, targetProfile, targetUser) ||
          targetProfile.memberId !== initial.targetMemberId))
      throw error("failed-precondition", "Target verification has changed.");
    const proposerUser = initial.proposerUid && initial.proposerUid !== actor.uid ?
      await auth.getUser(initial.proposerUid).catch(() => null) : null;
    let state = "";
    await db.runTransaction(async tx => {
      const [proposedSnap, actorSnap, actorProfileSnap, proposerSnap, proposerProfileSnap,
        targetSnap, targetProfileSnap] = await Promise.all([
        tx.get(ref), tx.get(roles.doc(actor.uid)),
        tx.get(db.collection("users").doc(actor.uid)),
        tx.get(roles.doc(initial.proposerUid)),
        tx.get(db.collection("users").doc(initial.proposerUid)),
        tx.get(roles.doc(initial.targetUid)),
        tx.get(db.collection("users").doc(initial.targetUid))
      ]);
      const p = proposedSnap.data();
      if (!p || p.targetMemberId === FOUNDER || p.proposerUid === actor.uid ||
          p.targetUid === actor.uid || !authorizedAdmin(actor.uid, actor.user, actorProfileSnap.data(), actorSnap.data()) ||
          !authorityCanManage(actorSnap.data(), p.role, p.scope))
        throw error("permission-denied", "Administrator or scope is no longer eligible.");
      if (p.targetUid !== initial.targetUid || p.kind !== initial.kind ||
          p.role !== initial.role || !sameScope(p.scope, initial.scope))
        throw error("aborted", "Request was modified.");
      if (p.status !== "pending") {
        if (p.status === "approved" && p.decidedBy === actor.uid && input.decision === "approve") {
          // External Auth provisioning retries must ALSO consume a new OTP.
          await verifiedOtp.consume(tx, actorProfileSnap.data());
          state = "retry"; return;
        }
        throw error("failed-precondition", "Request already decided.");
      }
      if (input.decision === "approve" &&
          (!authorizedAdmin(p.proposerUid, proposerUser, proposerProfileSnap.data(),
            proposerSnap.data()) || !authorityCanManage(proposerSnap.data(), p.role, p.scope)))
        throw error("failed-precondition", "Requestor no longer has authority.");
      if (p.kind === "grant") {
        if (targetSnap.exists && targetSnap.data().status !== "revoked")
          throw error("failed-precondition", "Target already has an appointment.");
        if (!activePrivacyOwner(p.targetUid, targetProfileSnap.data(), targetUser) ||
            targetProfileSnap.data()?.memberId !== p.targetMemberId)
          throw error("failed-precondition", "Target account changed.");
      } else if (!targetSnap.exists || targetSnap.data().status !== "active" ||
          !equalTarget(targetSnap.data(), p) || targetSnap.data().protectedFounder) {
        throw error("failed-precondition", "Target authority changed.");
      }
      await verifiedOtp.consume(tx, actorProfileSnap.data());
      const auditRef = audits.doc();
      tx.update(ref, {status: input.decision === "approve" ? "approved" : "rejected",
        decidedBy: actor.uid, decidedAt: stamp()});
      tx.create(auditRef, baseAudit(p, input.decision, actor.uid));
      if (input.decision === "approve") {
        if (p.kind === "grant") {
          tx.set(roles.doc(p.targetUid), {uid:p.targetUid, memberId:p.targetMemberId,
            role:p.role, ...p.scope, protectedFounder:false, status:"provisioning",
            pendingRequestId:p.requestId, updatedAt:stamp()});
        } else {
          // Backend denial takes effect before external Auth claim cleanup.
          tx.update(roles.doc(p.targetUid), {status:"revoked", updatedAt:stamp(),
            revokedBy:actor.uid, lastRequestId:p.requestId, claimCleanupPending:true});
        }
      }
      state = "decided";
    });
    if (input.decision === "reject") return {status:"rejected"};
    const p = (await ref.get()).data();
    const authorityRef = roles.doc(p.targetUid);
    const current = (await authorityRef.get()).data();
    if (p.kind === "grant") {
      if (current?.lastRequestId === p.requestId && current.status === "active")
        return {status:"active"};
      if (current?.pendingRequestId !== p.requestId || current.status !== "provisioning")
        throw error("failed-precondition", "Provisioning must be reconciled securely.");
      const freshUser = await auth.getUser(p.targetUid).catch(() => null);
      const freshProfile = (await db.collection("users").doc(p.targetUid).get()).data();
      if (!activePrivacyOwner(p.targetUid, freshProfile, freshUser) ||
          freshProfile.memberId !== p.targetMemberId)
        throw error("failed-precondition", "Target lost verified eligibility; provisioning stays inactive.");
      await auth.setCustomUserClaims(p.targetUid, {...(freshUser.customClaims || {}),
        communityAdminDeskV2:true});
      await db.runTransaction(async tx => {
        const [roleSnap, profileSnap, proposalSnap] = await Promise.all([
          tx.get(authorityRef), tx.get(db.collection("users").doc(p.targetUid)), tx.get(ref)
        ]);
        const r = roleSnap.data();
        if (!r || r.status !== "provisioning" || r.pendingRequestId !== p.requestId ||
            !activePrivacyOwner(p.targetUid, profileSnap.data(), freshUser) ||
            profileSnap.data()?.memberId !== p.targetMemberId || proposalSnap.data()?.status !== "approved")
          throw error("failed-precondition", "Target changed during activation.");
        tx.update(authorityRef, {status:"active", pendingRequestId:null,
          lastRequestId:p.requestId, updatedAt:stamp()});
        tx.create(audits.doc(), baseAudit(p, "activated", actor.uid));
      });
      return {status:"active"};
    }
    if (current?.status !== "revoked" || current.lastRequestId !== p.requestId)
      throw error("failed-precondition", "Revocation state changed.");
    const freshUser = await auth.getUser(p.targetUid).catch(() => null);
    if (freshUser) {
      const claims = {...(freshUser.customClaims || {})};
      delete claims.communityAdminDeskV2;
      try {await auth.setCustomUserClaims(p.targetUid, claims);}
      catch (_) {return {status:"revoked", claimCleanup:"pending"};}
    }
    await db.runTransaction(async tx => {
      const snap = await tx.get(authorityRef);
      if (snap.data()?.status === "revoked" && snap.data()?.lastRequestId === p.requestId) {
        tx.update(authorityRef, {claimCleanupPending:false, updatedAt:stamp()});
        tx.create(audits.doc(), baseAudit(p, "claim-cleanup-complete", actor.uid));
      }
    });
    return {status:"revoked", claimCleanup:"complete"};
  }

  return {propose: onCall(OPTIONS, propose), list: onCall(OPTIONS, list),
    decide: onCall(OPTIONS, decide)};
}

module.exports = {createAdminRoleCallables};
