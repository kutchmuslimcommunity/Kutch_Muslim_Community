# KMC 2.0 — App-Wide Rules Pass 26: Complete Changed Source / Rules

Baseline: Community Population Pass 25 complete source. Each section has the exact root-relative path and full replacement content. No production deployment.

## `functions/admin_roles.js`

```javascript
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
```

---

## `functions/admin_step_up_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// A fresh Firebase Phone Auth session is REQUIRED for every admin write.
// The proof must come from a separate, phone-authenticated FirebaseAuth instance.
const CHALLENGE_ID = /^[a-f0-9]{48}$/;
const PROOF_LIFETIME_MS = 5 * 60 * 1000;
const ACTIONS = new Set(["propose", "decide"]);

function parseBegin(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 1 && ACTIONS.has(raw.action) ? {action: raw.action} : null;
}
function parseStepUp(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 2 && CHALLENGE_ID.test(raw.challengeId) &&
    typeof raw.phoneIdToken === "string" && raw.phoneIdToken.length >= 100 &&
    raw.phoneIdToken.length <= 8192 ? raw : null;
}
function verifiedPhoneProof({token, uid, authUser, profile, createdAtMs, now = Date.now()}) {
  const seconds = token?.auth_time;
  const verified = token?.phone_number;
  return typeof uid === "string" && !!authUser && isUsableMemberAccount(profile) &&
    token.uid === uid && authUser.uid === uid && !authUser.disabled &&
    profile.accountStatus === "active" && profile.accountActivated === true &&
    profile.phoneOwnershipVerified === true &&
    token.firebase?.sign_in_provider === "phone" &&
    typeof verified === "string" && /^\+91[0-9]{10}$/.test(verified) &&
    verified === authUser.phoneNumber && verified === `+91${profile.mobile}` &&
    Number.isInteger(seconds) && Number.isFinite(createdAtMs) &&
    createdAtMs <= now && now - createdAtMs <= PROOF_LIFETIME_MS &&
    seconds * 1000 <= now + 5000 && now - seconds * 1000 <= PROOF_LIFETIME_MS &&
    seconds * 1000 >= createdAtMs - 5000;
}
function challengeActive(row, uid, action, now = Date.now()) {
  return !!row && row.status === "issued" && row.uid === uid &&
    row.action === action && Number.isFinite(row.createdAtMs) &&
    Number.isFinite(row.expiresAtMs) && row.createdAtMs <= now &&
    row.expiresAtMs > now && row.expiresAtMs - row.createdAtMs <= PROOF_LIFETIME_MS;
}
module.exports = {CHALLENGE_ID, PROOF_LIFETIME_MS, parseBegin, parseStepUp,
  verifiedPhoneProof, challengeActive};
```

---

## `functions/census_member_activation_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;
const FOUNDER_MEMBER_ID = "10527658";
const EMAIL_DOMAIN = "@kutchmuslim.com";
const RECENT_SIGN_IN_SECONDS = 10 * 60;

function activationStagingAllowed(env) {
  const projectId = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return env.KMC_ENABLE_CENSUS_ACTIVATION_V2 === "true" &&
    typeof projectId === "string" && projectId.length > 0 &&
    projectId !== "kutchmuslimcommunity-12f45" &&
    projectId === env.KMC_CENSUS_STAGING_PROJECT_ID;
}

/** Authentication and phone ownership MUST come from Admin Auth, not the callable input. */
function activationIdentityDecision({uid, memberId, authUser, tokenPhone, signInProvider,
  authTimeSeconds, nowSeconds = Math.floor(Date.now() / 1000)}) {
  if (typeof uid !== "string" || uid.length < 8 || !authUser || authUser.uid !== uid || authUser.disabled) {
    return "AUTH_REQUIRED";
  }
  if (!MEMBER_ID.test(memberId) || memberId === FOUNDER_MEMBER_ID) return "INVALID_MEMBER_ID";
  if (signInProvider !== "phone" || typeof authTimeSeconds !== "number" ||
    authTimeSeconds > nowSeconds + 60 || nowSeconds - authTimeSeconds > RECENT_SIGN_IN_SECONDS) {
    return "RECENT_PHONE_LOGIN_REQUIRED";
  }
  if (!authUser.phoneNumber || authUser.phoneNumber !== tokenPhone ||
    !/^\+91[6-9]\d{9}$/.test(authUser.phoneNumber)) return "PHONE_NOT_VERIFIED";
  const expectedEmail = `${memberId}${EMAIL_DOMAIN}`;
  if (authUser.email && authUser.email !== expectedEmail) return "AUTH_ACCOUNT_CONFLICT";
  return "ALLOW";
}

/** Trusted Firestore registry/claim/legacy state. Cannot be influenced by client-supplied fields. */
function censusClaimDecision({uid, memberId, registry, claim, legacyUids, userProfile}) {
  if (!registry || registry.status !== "approved" || registry.memberId !== memberId ||
    !MOBILE.test(registry.mobile || "")) return "CENSUS_RECORD_UNAVAILABLE";
  if (!isUsableMemberAccount(registry) || registry.disabled === true || registry.suspended === true ||
    ["disabled", "suspended"].includes(registry.accountStatus)) return "ACCOUNT_DISABLED";
  if (!claim || claim.kind !== "census" || claim.memberId !== memberId) return "CLAIM_CONFLICT";
  // A completed activation necessarily creates users/{uid}. A query for this
  // Member ID will therefore return that same UID on the next OTP retry.
  // Allow that exact, fully verified active record to be retried without
  // resetting the member's password or creating a second account.
  if (Array.isArray(legacyUids) && legacyUids.length === 1 && legacyUids[0] === uid &&
      registry.activationStatus === "active" && claim.status === "active" &&
      registry.uid === uid && claim.uid === uid && userProfile &&
      userProfile.uid === uid && userProfile.memberId === memberId &&
      userProfile.censusMemberId === memberId &&
      userProfile.accountActivated === true && userProfile.phoneOwnershipVerified === true &&
      isUsableMemberAccount(userProfile) && userProfile.accountStatus === "active" &&
      userProfile.suspended !== true && userProfile.disabled !== true) return "ACTIVE_SAME_UID";
  // Any other owner, duplicate member document or inconsistent pre-existing
  // profile must be escalated instead of being silently claimed/replaced.
  if (!Array.isArray(legacyUids) || legacyUids.length !== 0) return "LEGACY_CONFLICT";
  if (userProfile) return "PROFILE_ALREADY_EXISTS";
  if (registry.activationStatus === "active" || claim.status === "active") return "ALREADY_ACTIVE";
  if (registry.activationStatus === "unclaimed" && registry.accountStatus === "censusOnly" &&
    claim.status === "unclaimed" && (claim.uid === null || claim.uid === undefined) &&
    (registry.uid === null || registry.uid === undefined)) return "RESERVE";
  if (registry.activationStatus === "provisioning" && claim.status === "provisioning" &&
    claim.uid === uid && registry.uid === uid) return "RESUME";
  return "CLAIM_CONFLICT";
}

function canFinalize({uid, memberId, registry, claim, userProfile, legacyUids}) {
  if (userProfile || !Array.isArray(legacyUids) || legacyUids.length !== 0) return false;
  return !!registry && isUsableMemberAccount(registry) && !!claim && registry.status === "approved" &&
    registry.memberId === memberId && registry.activationStatus === "provisioning" &&
    registry.uid === uid && claim.kind === "census" && claim.memberId === memberId &&
    claim.uid === uid && claim.status === "provisioning" &&
    registry.accountStatus === "censusOnly" && !registry.disabled && !registry.suspended;
}

const PROFILE_FIELDS = Object.freeze([
  "name", "surname", "dob", "mobile", "gender", "bloodGroup", "maritalStatus",
  "hasDisability", "disabilityType", "disabilityPercentage", "fatherName", "fatherSurname",
  "fatherAadhaar", "fatherMobile", "isFatherAlive", "motherName", "motherAadhaar",
  "isMotherAlive", "husbandName", "husbandSurname", "husbandAadhaar", "brotherName",
  "brotherMobile", "taluka", "cityVillage", "samaj", "education", "islamicQualification",
  "occupation", "monthlyIncome", "isNRI", "catalogIds", "dependentsPendingMemberIds",
  "dependentNamesById", "incomeDisclosureStatus", "excludeFromLowIncomeMIS", "bilingualFields"
]);

function buildActivatedProfile(registry, uid, memberId) {
  const profile = {};
  for (const field of PROFILE_FIELDS) {
    if (Object.prototype.hasOwnProperty.call(registry, field)) profile[field] = registry[field];
  }
  return {
    ...profile, uid, memberId, censusMemberId: memberId,
    accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true,
    // Census was entered by someone else. Discovery requires member's own opt-in.
    contactForBloodDonation: "No", interestedInMarriage: "No",
    lookingForJob: "No", showPhotoInMatrimonial: "No",
    isAdmin: false, role: "member"
  };
}

module.exports = {
  activationStagingAllowed, activationIdentityDecision, censusClaimDecision,
  canFinalize, buildActivatedProfile
};
```

---

## `functions/community_statistics_policy.js`

```javascript
"use strict";

/**
 * Pure, tested definitions for the Community Statistics V2 counters.
 * These are members (not households), not official census / poverty figures.
 * Never infer poverty from zero personal income or unknown education from missing data.
 */
const crypto = require("node:crypto");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const DIMENSIONS = ["taluka", "city", "samaj", "gender"];
const SHARDS = 32;
const SCHEMA_VERSION = 2;
const LOW_INCOME = new Set(["₹2,000 - ₹5,000", "₹6,000 - ₹10,000"]);
const NO_EDUCATION = new Set(["uneducated", "no education", "illiterate", "અભણ"]);
const NOT_APPLICABLE = new Set(["", "no", "none", "not applicable", "not applicable (under 3)", "unknown", "don't know"]);
const METRIC_KEYS = Object.freeze([
  "total", "male", "female", "otherGender", "genderUnknown",
  "under18", "adult", "age18to25", "age26to35", "age36to50", "age51to65", "over65", "ageUnknown",
  "unemployed", "jobSeeking", "uneducated", "educationKnown", "educationUnknown", "islamicEducation",
  "married", "singleAdult", "widowed", "divorced", "maritalUnknownAdult", "unmarriedWidowDivorced",
  "disabled", "disabilityUnknown", "nri", "bloodDonorVolunteers", "marriageInterested",
  "lowReportedIncome", "noIncomeAdult", "above10kIncomeAdult", "incomeUndisclosedAdult", "incomeUnknownAdult"
]);
const SENSITIVE = new Set([
  "unemployed", "uneducated", "unmarriedWidowDivorced", "disabled", "nri", "marriageInterested",
  "widowed", "divorced", "lowReportedIncome", "noIncomeAdult", "incomeUndisclosedAdult",
  "bloodDonorVolunteers", "maritalUnknownAdult", "disabilityUnknown"
]);

const clean = (v) => typeof v === "string" ? v.trim() : "";
const normalize = (v) => clean(v).normalize("NFKC").replace(/\s+/g, " ").toLocaleLowerCase("en");
const yes = (v) => v === true || ["yes", "true", "હા"].includes(normalize(v));
const no = (v) => v === false || ["no", "false", "ના"].includes(normalize(v));

function indiaDate(today = new Date()) {
  const values = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Kolkata", year: "numeric", month: "2-digit", day: "2-digit"
  }).formatToParts(today);
  const x = Object.fromEntries(values.filter((v) => v.type !== "literal").map((v) => [v.type, Number(v.value)]));
  return { year: x.year, month: x.month, day: x.day };
}
function parseDob(raw) {
  const s = clean(raw);
  let m = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(s);
  let day, month, year;
  if (m) { day = +m[1]; month = +m[2]; year = +m[3]; }
  else {
    m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s);
    if (!m) return null;
    year = +m[1]; month = +m[2]; day = +m[3];
  }
  if (year < 1900 || year > 2200) return null;
  const exact = new Date(Date.UTC(year, month - 1, day));
  return exact.getUTCFullYear() === year && exact.getUTCMonth() + 1 === month && exact.getUTCDate() === day
    ? {year, month, day} : null;
}
function ageAt(dob, today = new Date()) {
  const date = parseDob(dob);
  if (!date) return null;
  const now = indiaDate(today);
  const age = now.year - date.year - Number(
    now.month < date.month || (now.month === date.month && now.day < date.day)
  );
  return age >= 0 && age <= 125 ? age : null;
}
function nextBirthdayDate(dob, today = new Date()) {
  const date = parseDob(dob);
  if (!date || ageAt(dob, today) === null) return null;
  const now = indiaDate(today);
  for (const year of [now.year, now.year + 1]) {
    // 29 February birthdays transition on 1 March in non-leap years.
    const candidate = new Date(Date.UTC(year, date.month - 1, date.day));
    const y = candidate.getUTCFullYear();
    const m = candidate.getUTCMonth() + 1;
    const d = candidate.getUTCDate();
    if (y > now.year || (y === now.year && (m > now.month || (m === now.month && d > now.day)))) {
      return `${y}-${String(m).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    }
  }
  return null;
}
function isActiveMember(data) {
  if (!data || !/^\d{8}$/.test(clean(data.memberId)) || !clean(data.name)) return false;
  // Every page must use the same living/disabled/deleted rule as the population count.
  // Never erase historical relationships when someone dies.
  if (!isUsableMemberAccount(data)) return false;
  return true;
}
function memberMetrics(data, today = new Date()) {
  if (!isActiveMember(data)) return null;
  const metrics = Object.fromEntries(METRIC_KEYS.map((key) => [key, 0]));
  const age = ageAt(data.dob, today);
  const adult = age !== null && age >= 18;
  const education = normalize(data.education);
  const income = clean(data.monthlyIncome);
  const disclosed = normalize(data.incomeDisclosureStatus);
  const marital = normalize(data.maritalStatus);
  const gender = normalize(data.gender);
  metrics.total = 1;
  if (gender === "male") metrics.male = 1;
  else if (gender === "female") metrics.female = 1;
  else if (gender === "other") metrics.otherGender = 1;
  else metrics.genderUnknown = 1;

  if (age === null) metrics.ageUnknown = 1;
  else if (age < 18) metrics.under18 = 1;
  else {
    metrics.adult = 1;
    const band = age <= 25 ? "age18to25" : age <= 35 ? "age26to35" : age <= 50 ? "age36to50" : age <= 65 ? "age51to65" : "over65";
    metrics[band] = 1;
  }
  if (adult && normalize(data.occupation) === "unemployed") metrics.unemployed = 1;
  if (adult && yes(data.lookingForJob)) metrics.jobSeeking = 1;
  // "Uneducated" is a confirmed selection, not inferred from missing values.
  if (age !== null && age >= 6) {
    if (NO_EDUCATION.has(education)) metrics.uneducated = 1;
    else if (education && !education.startsWith("not applicable") && education !== "unknown" &&
        (education !== "other" || clean(data.otherEducation))) metrics.educationKnown = 1;
    else metrics.educationUnknown = 1;
  }
  const islamic = normalize(data.islamicQualification);
  if (islamic && !NOT_APPLICABLE.has(islamic) &&
      (islamic !== "other" || clean(data.otherIslamicQualification))) metrics.islamicEducation = 1;
  if (adult) {
    if (marital === "married") metrics.married = 1;
    else if (marital === "single" || marital === "unmarried") metrics.singleAdult = 1;
    else if (["widowed", "widower", "widow"].includes(marital)) metrics.widowed = 1;
    else if (marital === "divorced") metrics.divorced = 1;
    else metrics.maritalUnknownAdult = 1;
    metrics.unmarriedWidowDivorced = metrics.singleAdult + metrics.widowed + metrics.divorced;

    if (disclosed === "undisclosed" || normalize(income) === "do not want to disclose") {
      metrics.incomeUndisclosedAdult = 1;
    } else if (normalize(income) === "no income") {
      metrics.noIncomeAdult = 1;
    } else if (LOW_INCOME.has(income)) {
      metrics.lowReportedIncome = 1;
    } else if (income.startsWith("₹") || normalize(income) === "above ₹1l") {
      metrics.above10kIncomeAdult = 1;
    } else {
      metrics.incomeUnknownAdult = 1;
    }
  }
  if (yes(data.hasDisability)) metrics.disabled = 1;
  else if (!no(data.hasDisability)) metrics.disabilityUnknown = 1;
  if (yes(data.isNRI)) metrics.nri = 1;
  if (adult && yes(data.interestedInMarriage)) metrics.marriageInterested = 1;
  // Volunteers ≠ currently medically eligible donors.
  if (age !== null && age >= 18 && age <= 65 && yes(data.contactForBloodDonation) &&
      /^(A|B|AB|O)[+-]$/.test(clean(data.bloodGroup))) metrics.bloodDonorVolunteers = 1;
  return metrics;
}
function dimensionsOf(data) {
  return {
    taluka: normalize(data.taluka),
    city: normalize(data.cityVillage),
    samaj: normalize(data.samaj),
    gender: normalize(data.gender)
  };
}
function rollupKey(filters = {}) {
  const parts = DIMENSIONS.filter((key) => filters[key]).map((key) => [key, filters[key]]);
  return crypto.createHash("sha256").update(JSON.stringify(parts)).digest("hex").slice(0, 40);
}
function rollupsFor(dimensions) {
  const keys = new Set();
  for (let mask = 0; mask < 16; mask++) {
    const filters = {};
    let usable = true;
    for (let index = 0; index < DIMENSIONS.length; index++) {
      if (mask & (1 << index)) {
        if (!dimensions[DIMENSIONS[index]]) { usable = false; break; }
        filters[DIMENSIONS[index]] = dimensions[DIMENSIONS[index]];
      }
    }
    if (usable) keys.add(rollupKey(filters));
  }
  return [...keys];
}
function shardFor(uid) {
  return crypto.createHash("sha256").update(uid).digest().readUInt32BE(0) % SHARDS;
}
function parseFilters(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return {};
  const filters = {};
  for (const key of DIMENSIONS) {
    if (raw[key] == null || raw[key] === "") continue;
    if (typeof raw[key] !== "string" || raw[key].length > 120) throw new Error(`Invalid ${key} filter`);
    const value = normalize(raw[key]);
    if (!value || value.length > 100 || /[\x00-\x1f]/.test(value)) throw new Error(`Invalid ${key} filter`);
    filters[key] = value;
  }
  if (filters.city && !filters.taluka) throw new Error("Choose a taluka before choosing a city/village");
  return filters;
}
function deltaFor(previous, next) {
  const changes = new Map();
  function add(projection, multiplier) {
    if (!projection) return;
    for (const key of rollupsFor(projection.dimensions)) {
      if (!changes.has(key)) changes.set(key, Object.fromEntries(METRIC_KEYS.map((name) => [name, 0])));
      const row = changes.get(key);
      for (const metric of METRIC_KEYS) row[metric] += multiplier * (projection.metrics[metric] || 0);
    }
  }
  add(previous, -1);
  add(next, 1);
  return new Map([...changes].map(([key, metrics]) => [key, Object.fromEntries(Object.entries(metrics).filter(([,v]) => v !== 0))])
    .filter(([,metrics]) => Object.keys(metrics).length > 0));
}
function sanitizeStats(metrics, minGroup = 25, minCell = 5) {
  const total = metrics.total || 0;
  const limited = total < minGroup;
  return Object.fromEntries(METRIC_KEYS.map((key) => {
    const value = Math.max(0, metrics[key] || 0);
    // A suppressed count is unknown to the client, never 0.
    if ((limited && key !== "total") || (SENSITIVE.has(key) && value > 0 && value < minCell)) return [key, null];
    return [key, value];
  }));
}

module.exports = {
  DIMENSIONS, SHARDS, SCHEMA_VERSION, METRIC_KEYS,
  indiaDate, parseDob, ageAt, nextBirthdayDate, isActiveMember,
  memberMetrics, dimensionsOf, rollupKey, rollupsFor, shardFor,
  parseFilters, deltaFor, sanitizeStats
};
```

---

## `functions/leadership_publication.js`

```javascript
"use strict";

const {onCall,HttpsError}=require("firebase-functions/v2/https");
const {getAuth}=require("firebase-admin/auth");
const {getFirestore,FieldValue}=require("firebase-admin/firestore");
const {activePrivacyOwner}=require("./member_privacy_policy");
const {
  validProposal,validAppointmentId,authorizedReviewer,eligibleAppointmentTarget,
  publicationRecord,leadershipStagingAllowed
}=require("./leadership_publication_policy");

const OPTIONS={region:"asia-south1",memory:"256MiB",maxInstances:5,
  timeoutSeconds:30,enforceAppCheck:true};
const APPOINTMENTS="enterpriseLeadershipAppointmentsV2";
const PROJECTIONS="enterprisePublicLeadershipV2";
const REVIEWERS="enterpriseLeadershipReviewerScopesV2";
const AUDIT="enterpriseLeadershipPublicationAuditV2";
const REGISTRY="enterpriseCensusMembersV2";
const CLAIMS="enterpriseMemberIdClaimsV2";
function enabled() {
  if (!leadershipStagingAllowed(process.env))
    throw new HttpsError("failed-precondition","Leadership publication not enabled.");
}
async function verifiedReviewer(request,db,auth,action,appointment) {
  const uid=request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated","Authorized reviewer sign-in required.");
  const [user,scopeSnap,profileSnap]=await Promise.all([
    auth.getUser(uid),db.collection(REVIEWERS).doc(uid).get(),
    db.collection("users").doc(uid).get()
  ]);
  if (!activePrivacyOwner(uid,profileSnap.data(),user) ||
      !authorizedReviewer(uid,user,scopeSnap.data(),action,appointment))
    throw new HttpsError("permission-denied","Insufficient appointment review authority.");
  return uid;
}

// A reviewer proposes a verified appointment; a DIFFERENT reviewer approves.
// Neither role may be supplied by the phone/member client.
function createProposeLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const input=validProposal(request.data);
    if (!input) throw new HttpsError("invalid-argument","Invalid leadership appointment.");
    const proposerUid=await verifiedReviewer(request,db,auth,"propose",input);
    const ref=db.collection(APPOINTMENTS).doc(input.appointmentId);
    await ref.create({...input,status:"pendingApproval",proposedByUid:proposerUid,
      proposedAt:FieldValue.serverTimestamp()});
    return {appointmentId:input.appointmentId,status:"pendingApproval"};
  });
}

function createApproveLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const appointmentId=request.data?.appointmentId;
    if (!validAppointmentId(appointmentId) || Object.keys(request.data||{}).length!==1)
      throw new HttpsError("invalid-argument","Invalid appointment reference.");
    const appointmentRef=db.collection(APPOINTMENTS).doc(appointmentId);
    const before=await appointmentRef.get();
    if (!before.exists) throw new HttpsError("not-found","Appointment unavailable.");
    const approverUid=await verifiedReviewer(request,db,auth,"approve",before.data());
    if (approverUid===before.data().proposedByUid)
      throw new HttpsError("permission-denied","A separate reviewer must approve.");
    await db.runTransaction(async tx=>{
      const appointmentSnap=await tx.get(appointmentRef);
      const appointment=appointmentSnap.data();
      if (!appointment || appointment.status!=="pendingApproval" ||
          appointment.proposedByUid===approverUid || !validProposal({
            appointmentId,...Object.fromEntries(["memberId","role","samaj","taluka","cityVillage"].map(k=>[k,appointment[k]]))
          })) throw new HttpsError("failed-precondition","Appointment requires re-review.");
      // Recheck reviewer's scope at commit time as appointments may change.
      const reviewerScope=await tx.get(db.collection(REVIEWERS).doc(approverUid));
      const reviewerProfile=await tx.get(db.collection("users").doc(approverUid));
      const reviewerUser=await auth.getUser(approverUid);
      if (!activePrivacyOwner(approverUid,reviewerProfile.data(),reviewerUser) ||
          !authorizedReviewer(approverUid,reviewerUser,reviewerScope.data(),"approve",appointment))
        throw new HttpsError("permission-denied","Reviewer authority was revoked.");
      const registry=await tx.get(db.collection(REGISTRY).doc(appointment.memberId));
      const claim=await tx.get(db.collection(CLAIMS).doc(appointment.memberId));
      const uid=registry.data()?.uid;
      if (typeof uid!=="string" || !/^[A-Za-z0-9_-]{8,128}$/.test(uid))
        throw new HttpsError("failed-precondition","Activated member identity unavailable.");
      const member=await tx.get(db.collection("users").doc(uid));
      if (!eligibleAppointmentTarget(appointment.memberId,registry.data(),claim.data(),member.data()))
        throw new HttpsError("failed-precondition","Member has not consented or is no longer eligible.");
      const projection=publicationRecord(appointment,member.data(),approverUid);
      if (!projection) throw new HttpsError("failed-precondition","Publication is not permitted.");
      tx.create(db.collection(PROJECTIONS).doc(appointmentId),{
        ...projection,appointmentId,approvedAt:FieldValue.serverTimestamp()
      });
      tx.update(appointmentRef,{status:"approved",approvedByUid:approverUid,
        approvedAt:FieldValue.serverTimestamp()});
      tx.create(db.collection(AUDIT).doc(),{action:"approve",appointmentId,
        actorUid:approverUid,memberId:appointment.memberId,at:FieldValue.serverTimestamp()});
    });
    return {appointmentId,status:"approved"};
  });
}

function createRevokeLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const appointmentId=request.data?.appointmentId;
    if (!validAppointmentId(appointmentId) || Object.keys(request.data||{}).length!==1)
      throw new HttpsError("invalid-argument","Invalid appointment reference.");
    const appointmentRef=db.collection(APPOINTMENTS).doc(appointmentId);
    const snap=await appointmentRef.get();
    if (!snap.exists) throw new HttpsError("not-found","Appointment unavailable.");
    const actorUid=await verifiedReviewer(request,db,auth,"approve",snap.data());
    await db.runTransaction(async tx=>{
      const appointmentSnap=await tx.get(appointmentRef);
      const current=appointmentSnap.data();
      const scopeSnap=await tx.get(db.collection(REVIEWERS).doc(actorUid));
      const reviewerProfile=await tx.get(db.collection("users").doc(actorUid));
      const authUser=await auth.getUser(actorUid);
      if (!current || !activePrivacyOwner(actorUid,reviewerProfile.data(),authUser) ||
          !authorizedReviewer(actorUid,authUser,scopeSnap.data(),"approve",current))
        throw new HttpsError("permission-denied","Reviewer authority changed.");
      if (current.status==="revoked") return;
      if (current.status!=="approved") throw new HttpsError("failed-precondition","Not a published appointment.");
      const projectionRef=db.collection(PROJECTIONS).doc(appointmentId);
      const currentProjection=await tx.get(projectionRef);
      tx.update(appointmentRef,{status:"revoked",revokedByUid:actorUid,
        revokedAt:FieldValue.serverTimestamp()});
      if (currentProjection.exists) tx.update(projectionRef,{status:"revoked",approved:false,
        revokedAt:FieldValue.serverTimestamp()});
      tx.create(db.collection(AUDIT).doc(),{action:"revoke",appointmentId,
        actorUid,memberId:current.memberId,at:FieldValue.serverTimestamp()});
    });
    return {appointmentId,status:"revoked"};
  });
}

module.exports={createProposeLeadershipCallable,createApproveLeadershipCallable,
  createRevokeLeadershipCallable};
```

---

## `functions/leadership_publication_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const MEMBER_ID=/^[0-9]{8}$/;
const APPOINTMENT_ID=/^[A-Za-z0-9_-]{16,80}$/;
const ROLES=new Set(["President","Vice President","Treasurer","Secretary","Joint Secretary"]);
const TEXT=/^[^\u0000-\u001f\u007f]{2,80}$/;

function validProposal(raw) {
  if (!raw || typeof raw!=="object" || Array.isArray(raw) ||
      Object.keys(raw).sort().join(",")!==["appointmentId","cityVillage","memberId","role","samaj","taluka"].sort().join(",")) return null;
  if (!APPOINTMENT_ID.test(raw.appointmentId) || !MEMBER_ID.test(raw.memberId) ||
      raw.memberId==="10527658" || !ROLES.has(raw.role)) return null;
  for (const key of ["samaj","taluka","cityVillage"]) {
    if (typeof raw[key]!=="string" || !TEXT.test(raw[key]) || raw[key]!==raw[key].trim()) return null;
  }
  return {appointmentId:raw.appointmentId,memberId:raw.memberId,role:raw.role,
    samaj:raw.samaj,taluka:raw.taluka,cityVillage:raw.cityVillage};
}
function validAppointmentId(value) {return typeof value==="string" && APPOINTMENT_ID.test(value);}
function authorizedReviewer(uid, authUser, reviewer, action, appointment) {
  if (!uid || !authUser || authUser.uid!==uid || authUser.disabled ||
      !reviewer || reviewer.status!=="active") return false;
  const expectedClaim=action==="propose" ? "leadershipReviewer" : "leadershipApprover";
  const expectedPermission=action==="propose" ? "canPropose" : "canApprove";
  if (authUser.customClaims?.[expectedClaim]!==true || reviewer[expectedPermission]!==true) return false;
  if (!appointment || typeof appointment.taluka!=="string" || typeof appointment.samaj!=="string") return false;
  if (reviewer.level==="district") return true;
  if (reviewer.taluka!==appointment.taluka) return false;
  if (reviewer.samaj && reviewer.samaj!==appointment.samaj) return false;
  return reviewer.level==="taluka" ||
    (reviewer.level==="village" && reviewer.cityVillage===appointment.cityVillage);
}
function eligibleAppointmentTarget(memberId, registry, claim, profile) {
  return MEMBER_ID.test(memberId) && memberId!=="10527658" &&
    isUsableMemberAccount(registry) && isUsableMemberAccount(profile) &&
    registry?.memberId===memberId && registry.status==="approved" &&
    registry.activationStatus==="active" && claim?.status==="active" &&
    claim.uid===registry.uid && typeof registry.uid==="string" &&
    profile?.uid===registry.uid && profile.memberId===memberId &&
    profile.censusMemberId===memberId && profile.accountStatus==="active" &&
    profile.accountActivated===true && profile.phoneOwnershipVerified===true &&
    profile.disabled!==true && profile.suspended!==true &&
    profile.leadershipPublicListingConsent==="Yes" &&
    typeof profile.name==="string" && profile.name.trim().length>0;
}
function publicationRecord(appointment, profile, reviewerUid) {
  if (!eligibleAppointmentTarget(appointment.memberId, {
    memberId:appointment.memberId,status:"approved",activationStatus:"active",uid:profile.uid
  },{status:"active",uid:profile.uid},profile)) return null;
  const record={memberUid:profile.uid,memberId:appointment.memberId,
    name:[profile.name,profile.surname].filter(x=>typeof x==="string"&&x.trim()).join(" ").trim().slice(0,100),
    role:appointment.role,samaj:appointment.samaj,taluka:appointment.taluka,
    cityVillage:appointment.cityVillage,status:"active",approved:true,
    publicListingConsent:true,verifiedByUid:reviewerUid,
    publicPhoneConsent:profile.leadershipPublicPhoneConsent==="Yes"};
  if (record.publicPhoneConsent && /^[6-9]\d{9}$/.test(profile.mobile||"")) record.phone=profile.mobile;
  return record;
}
function leadershipStagingAllowed(env) {
  const project=env.GCLOUD_PROJECT||env.GOOGLE_CLOUD_PROJECT;
  return !!project && project!=="kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_LEADERSHIP_PUBLICATION_V2==="true" && env.KMC_LEADERSHIP_STAGING_PROJECT_ID===project;
}
module.exports={validProposal,validAppointmentId,authorizedReviewer,eligibleAppointmentTarget,
  publicationRecord,leadershipStagingAllowed};
```

---

## `functions/member_activation_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;

/** Pure decision function. All user/profile/claim inputs must come from trusted backend reads. */
function activationDecision({ uid, memberId, firebasePhone, firebaseEmail, profile, claim, matchingUids }) {
  if (typeof uid !== "string" || uid.length < 8) return "UNAUTHENTICATED";
  if (typeof memberId !== "string" || !ID.test(memberId)) return "INVALID_MEMBER_ID";
  if (!profile || String(profile.memberId) !== memberId) return "PROFILE_MISMATCH";
  if (!isUsableMemberAccount(profile)) return "ACCOUNT_DISABLED";
  if (profile.disabled === true || profile.suspended === true ||
      ["disabled", "suspended"].includes(profile.accountStatus) ||
      ["disabled", "suspended"].includes(profile.status)) return "ACCOUNT_DISABLED";
  if (typeof profile.mobile !== "string" || !MOBILE.test(profile.mobile)) return "INVALID_REGISTERED_MOBILE";
  if (firebasePhone !== `+91${profile.mobile}`) return "PHONE_NOT_VERIFIED";
  if (firebaseEmail !== `${memberId}@kutchmuslim.com`) return "AUTH_IDENTITY_MISMATCH";
  if (!Array.isArray(matchingUids) || matchingUids.length !== 1 || matchingUids[0] !== uid) return "DUPLICATE_MEMBER_ID";
  if (claim && (claim.uid !== uid || (claim.memberId && claim.memberId !== memberId))) return "MEMBER_ID_CONFLICT";
  return "ALLOW";
}

module.exports = { activationDecision };
```

---

## `functions/member_directory.js`

```javascript
"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldPath, Timestamp } = require("firebase-admin/firestore");
const {
  MEMBER_ID, DOC_ID, activeRequester, optedInMember,
  publicLeadership, cleanDirectoryFilter, directoryStagingAllowed,
  lookupBudgetDecision
} = require("./member_directory_policy");

const { effectivePublicLeadership } = require("./member_privacy_policy");

const REGION = "asia-south1";
const REGISTRY = "enterpriseCensusMembersV2";
const CLAIMS = "enterpriseMemberIdClaimsV2";
const LEADERSHIP = "enterprisePublicLeadershipV2";
const LIMITS = "enterpriseMemberDirectoryRateLimitsV2";
const WINDOW_MS = 15 * 60 * 1000;
const SETTINGS = {
  region: REGION, memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true
};

function enabled() {
  if (!directoryStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Directory is not enabled.");
  }
}

async function verifiedCaller(request, db, auth) {
  const uid = request.auth?.uid;
  if (typeof uid !== "string" || !uid) {
    throw new HttpsError("unauthenticated", "Sign in to use this feature.");
  }
  const [profile, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  if (!activeRequester(uid, profile.data(), user)) {
    throw new HttpsError("permission-denied", "Active verified membership is required.");
  }
  return uid;
}

// Bounded authenticated lookups. Never return a census member's identity
// simply because a caller knows the Aadhaar-derived Member ID.
async function consumeLookupBudget(db, uid) {
  const ref = db.collection(LIMITS).doc(uid);
  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    const before = snap.data() || {};
    const now = Date.now();
    const next = lookupBudgetDecision(before, now, WINDOW_MS);
    if (!next) {
      throw new HttpsError("resource-exhausted", "Lookup limit reached. Try again later.");
    }
    tx.set(ref, {
      count: next.count, windowStartMs: next.windowStartMs,
      expireAt: Timestamp.fromMillis(next.windowStartMs + WINDOW_MS)
    });
  });
}

function createMemberReferenceLookupCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(SETTINGS, async request => {
    enabled();
    const data = request.data || {};
    const memberId = data.memberId;
    if (Object.keys(data).length !== 1 || typeof memberId !== "string" ||
        !MEMBER_ID.test(memberId) || memberId === "10527658") {
      throw new HttpsError("invalid-argument", "Invalid Member ID.");
    }
    const uid = await verifiedCaller(request, db, auth);
    await consumeLookupBudget(db, uid);
    const registryRef = db.collection(REGISTRY).doc(memberId);
    const claimRef = db.collection(CLAIMS).doc(memberId);
    const [registrySnap, claimSnap] = await Promise.all([registryRef.get(), claimRef.get()]);
    const registry = registrySnap.data();
    const claim = claimSnap.data();
    // Do not query or reveal legacy users: first reconcile them into the
    // reviewed canonical Member ID registry and obtain explicit consent.
    const targetUid = registry?.uid;
    if (typeof targetUid !== "string" || !DOC_ID.test(targetUid) ||
        claim?.uid !== targetUid) {
      throw new HttpsError("not-found", "Member details are not available.");
    }
    const [target, targetAuth] = await Promise.all([
      db.collection("users").doc(targetUid).get(),
      auth.getUser(targetUid).catch(() => null)
    ]);
    // A stale census/profile record must never expose a Firebase-disabled user
    // or a phone number no longer verified by its owner.
    const result = activeRequester(targetUid, target.data(), targetAuth) ?
      optedInMember(memberId, registry, target.data(), claim) : null;
    if (!result) {
      throw new HttpsError("not-found", "Member details are not available.");
    }
    return { member: result };
  });
}

function createLeadershipDirectoryCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(SETTINGS, async request => {
    enabled();
    const data = request.data || {};
    if (Object.keys(data).some(key => !["limit", "cursor", "samaj", "taluka"].includes(key))) {
      throw new HttpsError("invalid-argument", "Invalid directory request.");
    }
    const limit = data.limit == null ? 20 : Number(data.limit);
    const cursor = data.cursor == null ? "" : data.cursor;
    let samaj, taluka;
    try {
      samaj = cleanDirectoryFilter(data.samaj);
      taluka = cleanDirectoryFilter(data.taluka);
    } catch (_) {
      throw new HttpsError("invalid-argument", "Invalid directory filter.");
    }
    if (!Number.isSafeInteger(limit) || limit < 1 || limit > 25 ||
        typeof cursor !== "string" || (cursor && !DOC_ID.test(cursor))) {
      throw new HttpsError("invalid-argument", "Invalid directory pagination.");
    }
    const requesterUid = await verifiedCaller(request, db, auth);
    await consumeLookupBudget(db, requesterUid);
    let query = db.collection(LEADERSHIP);
    if (samaj) query = query.where("samaj", "==", samaj);
    if (taluka) query = query.where("taluka", "==", taluka);
    query = query.orderBy(FieldPath.documentId());
    if (cursor) query = query.startAfter(cursor);
    // Bounded over-fetch allows exclusions without doing a full collection scan.
    const fetchCount = Math.min(50, limit * 2);
    const snapshot = await query.limit(fetchCount).get();
    const members = [];
    let lastScanned = null;
    // A member may withdraw listing or phone consent after a projection is
    // published. Recheck the canonical profile on every directory response.
    // Never return a projection without the current consent and active status.
    const verified = await Promise.all(snapshot.docs.map(async doc => {
      const projected = doc.data();
      const memberUid = projected.memberUid;
      if (typeof memberUid !== "string" || !DOC_ID.test(memberUid)) return null;
      const [owner, ownerAuth] = await Promise.all([
        db.collection("users").doc(memberUid).get(),
        auth.getUser(memberUid).catch(() => null)
      ]);
      if (!activeRequester(memberUid, owner.data(), ownerAuth)) return null;
      return publicLeadership(effectivePublicLeadership(projected, owner.data()), doc.id);
    }));
    for (let i = 0; i < snapshot.docs.length; i++) {
      lastScanned = snapshot.docs[i].id;
      if (verified[i]) members.push(verified[i]);
      if (members.length >= limit) break;
    }
    const scannedAll = snapshot.empty || lastScanned === snapshot.docs[snapshot.docs.length - 1].id;
    const mayHaveMore = !scannedAll || snapshot.size === fetchCount;
    return { members, cursor: mayHaveMore ? lastScanned : null };
  });
}

module.exports = { createMemberReferenceLookupCallable, createLeadershipDirectoryCallable };
```

---

## `functions/member_directory_policy.js`

```javascript
"use strict";

const { ageAt } = require("./community_statistics_policy");
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[6-9][0-9]{9}$/;
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const DOC_ID = /^[A-Za-z0-9_-]{1,128}$/;

function text(value, maximum = 100) {
  return typeof value === "string" ? value.trim().slice(0, maximum) : "";
}

function activeRequester(uid, profile, firebaseUser) {
  return UID.test(uid) && isUsableMemberAccount(profile) && firebaseUser &&
    firebaseUser.uid === uid && !firebaseUser.disabled &&
    profile.accountStatus === "active" &&
    profile.accountActivated === true &&
    profile.phoneOwnershipVerified === true &&
    profile.disabled !== true && profile.suspended !== true &&
    profile.deleted !== true && profile.isDeleted !== true &&
    MEMBER_ID.test(profile.memberId) && MOBILE.test(profile.mobile) &&
    firebaseUser.phoneNumber === `+91${profile.mobile}`;
}

// Explicit post-activation opt-in. Legacy/default records are NOT discoverable.
// A census registrant cannot opt in another person at basic registration.
function optedInMember(memberId, census, profile, claim, today = new Date()) {
  if (!MEMBER_ID.test(memberId) || memberId === "10527658" ||
      !isUsableMemberAccount(census) || !isUsableMemberAccount(profile) ||
      census?.status !== "approved" || census?.activationStatus !== "active" ||
      census?.memberId !== memberId || census?.accountStatus !== "active" ||
      !UID.test(census?.uid || "") ||
      claim?.uid !== census.uid || claim?.status !== "active" ||
      profile?.memberId !== memberId || profile?.censusMemberId !== memberId ||
      profile.accountStatus !== "active" || profile.accountActivated !== true ||
      profile.phoneOwnershipVerified !== true ||
      profile.memberSearchConsent !== "Yes" ||
      profile.disabled === true || profile.suspended === true ||
      profile.isDeleted === true || profile.deleted === true) return null;
  const age = ageAt(profile.dob, today);
  if (age === null || age < 18 || !text(profile.name, 80)) return null;
  const genderRaw = text(profile.gender, 20).toLowerCase();
  const gender = genderRaw === "male" ? "Male" : genderRaw === "female" ? "Female" : null;
  return {
    memberId,
    fullName: [text(profile.name, 80), text(profile.surname, 80)].filter(Boolean).join(" "),
    gender,
    age
  };
}

function cleanDirectoryFilter(value) {
  if (value === undefined || value === null || value === "") return "";
  if (typeof value !== "string" || value.length > 80 ||
      /[\u0000-\u001f]/.test(value)) throw Error("Invalid directory filter");
  return value.normalize("NFKC").trim();
}

// Enterprise public leadership projection is server-curated and opt-in.
// Do not trust/republish legacy samaj_members or users directly.
function publicLeadership(record, id) {
  if (!DOC_ID.test(id) || record?.status !== "active" ||
      record?.approved !== true || record?.publicListingConsent !== true ||
      !UID.test(record?.verifiedByUid || "") ||
      !text(record.name, 100) || !text(record.role, 100) ||
      !text(record.samaj, 100) || !text(record.taluka, 100)) return null;
  const result = {
    id,
    name: text(record.name),
    role: text(record.role),
    samaj: text(record.samaj),
    taluka: text(record.taluka),
    cityVillage: text(record.cityVillage),
    // This ID is already displayed in the established leadership directory.
    memberId: MEMBER_ID.test(record.memberId || "") ? record.memberId : ""
  };
  if (record.publicPhoneConsent === true && MOBILE.test(record.phone || "")) {
    result.phone = record.phone;
  }
  return result;
}

/** Pure per-UID sliding-window counter policy; all writes happen transactionally. */
function lookupBudgetDecision(previous, now, windowMs = 15 * 60 * 1000) {
  const lastStart = Number(previous?.windowStartMs);
  const lastCount = Number(previous?.count);
  const sameWindow = Number.isFinite(lastStart) && lastStart > 0 &&
    now >= lastStart && now - lastStart < windowMs;
  const count = sameWindow && Number.isSafeInteger(lastCount) && lastCount >= 0 ? lastCount : 0;
  if (count >= 15) return null;
  return { count: count + 1, windowStartMs: sameWindow ? lastStart : now };
}

function directoryStagingAllowed(env) {
  const projectId = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return env.KMC_ENABLE_PRIVATE_DIRECTORY_V2 === "true" &&
    !!projectId && projectId !== "kutchmuslimcommunity-12f45" &&
    projectId === env.KMC_DIRECTORY_STAGING_PROJECT_ID;
}

module.exports = {
  MEMBER_ID, DOC_ID, activeRequester, optedInMember, publicLeadership,
  cleanDirectoryFilter, directoryStagingAllowed, lookupBudgetDecision
};
```

---

## `functions/member_lifecycle_policy.js`

```javascript
"use strict";

/** One canonical life/access eligibility rule across member-facing services.
 * A verified death changes current eligibility, never historical family identity.
 * Check both the canonical census record (when available) and the linked user.
 * A missing life marker means unknown, NOT deceased; avoid inventing deaths.
 */
const normalize = (value) => typeof value === "string"
  ? value.normalize("NFKC").trim().replace(/\s+/g, " ").toLocaleLowerCase("en") : "";
const DEAD = new Set(["no", "false", "deceased", "dead", "expired", "passed away", "મૃત", "અવસાન પામેલ"]);
const DEAD_STATUS = new Set(["deceased", "dead", "expired", "passed away", "મૃત", "અવસાન પામેલ"]);
const ACCOUNT_BLOCKS = new Set(["disabled", "suspended", "blocked", "inactive", "deactivated", "banned", "deleted", "revoked"]);

function isLivingPerson(member) {
  if (!member || typeof member !== "object" || Array.isArray(member)) return false;
  if (member.isAlive === false || member.isDeceased === true) return false;
  if (DEAD.has(normalize(member.isAlive))) return false;
  if (["lifeStatus", "accountStatus", "status"].some(key => DEAD_STATUS.has(normalize(member[key])))) return false;
  if (["deathDate", "dateOfDeath"].some(key => typeof member[key] === "string" && member[key].trim())) return false;
  if (member.deceasedAt != null || member.deathRecordedAt != null) return false;
  return true;
}

function isUsableMemberAccount(member) {
  return isLivingPerson(member) &&
    !["disabled", "suspended", "deleted", "isDeleted"].some(key => member[key] === true) &&
    !ACCOUNT_BLOCKS.has(normalize(member.accountStatus)) &&
    !ACCOUNT_BLOCKS.has(normalize(member.status));
}

module.exports = { isLivingPerson, isUsableMemberAccount };
```

---

## `functions/member_lifecycle_policy.test.js`

```javascript
"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const {isLivingPerson, isUsableMemberAccount} = require("./member_lifecycle_policy");
const {isActiveMember} = require("./community_statistics_policy");
const {activePrivacyOwner, effectivePublicLeadership} = require("./member_privacy_policy");
const {activeRequester, optedInMember} = require("./member_directory_policy");
const {signInState} = require("./member_sign_in_policy");
const {activationDecision} = require("./member_activation_policy");
const {censusClaimDecision, canFinalize} = require("./census_member_activation_policy");
const {eligibleAccount} = require("./password_recovery_policy");
const {publicListing} = require("./public_listing_policy");
const {eligibleAppointmentTarget} = require("./leadership_publication_policy");
const {publicSpecializedProfile} = require("./specialized_projection");
const {active: activeContact} = require("./specialized_contact_policy");
const {canPublishMatrimonial} = require("./specialized_write_policy");
const {verifiedPhoneProof} = require("./admin_step_up_policy");
const {eligibleAudience} = require("./polls_policy");
const {familyProjection} = require("./family_tree_policy");
const {readFileSync} = require("node:fs");

const UID = "activated_user_0001", ID = "12345678", MOBILE = "9876543210";
const user = Object.freeze({uid:UID,memberId:ID,censusMemberId:ID,mobile:MOBILE,
  name:"Amina",surname:"Test",gender:"Female",maritalStatus:"Single",dob:"01/01/1990",
  accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
  memberSearchConsent:"Yes",familyTreeSharingConsent:"Yes",interestedInMarriage:"Yes",
  lookingForJob:"Yes",leadershipPublicListingConsent:"Yes",contactForBloodDonation:"Yes",
  bloodDonorListingConsent:"Yes", professionalListingConsent:"Yes", bloodGroup:"O+",
  professionalPhoneConsent:"Yes",bloodDonorPhoneConsent:"Yes"});
const firebaseUser = {uid:UID,email:`${ID}@kutchmuslim.com`,phoneNumber:`+91${MOBILE}`,disabled:false};
const census = {uid:UID,memberId:ID,mobile:MOBILE,status:"approved",activationStatus:"active",
  accountStatus:"active"};
const claim = {uid:UID,status:"active"};

const deathMarkers = [
  {isAlive:false}, {isAlive:"No"}, {isAlive:"false"}, {isAlive:"અવસાન પામેલ"},
  {isDeceased:true}, {lifeStatus:"deceased"}, {accountStatus:"Deceased"},
  {deathDate:"14/11/2026"}, {dateOfDeath:"2026-11-14"},
  {deceasedAt:{seconds:10}}, {deathRecordedAt:{seconds:10}}, {status:"Deceased"}
];

test("verified death excludes the same person from every active-member gate", () => {
  for (const death of deathMarkers) {
    const p = {...user,...death};
    const c = {...census,...death};
    assert.equal(isLivingPerson(p), false, JSON.stringify(death));
    assert.equal(isUsableMemberAccount(p), false, JSON.stringify(death));
    assert.equal(isActiveMember(p), false, JSON.stringify(death));
    assert.equal(activePrivacyOwner(UID,p,firebaseUser), false, JSON.stringify(death));
    assert.equal(activeRequester(UID,p,firebaseUser), false, JSON.stringify(death));
    assert.equal(optedInMember(ID,c,user,claim), null, JSON.stringify(death));
    assert.equal(optedInMember(ID,census,p,claim), null, JSON.stringify(death));
    assert.equal(signInState({uid:UID,email:firebaseUser.email,memberId:ID,
      firebasePhone:firebaseUser.phoneNumber,disabled:false,profile:p}),"deny",JSON.stringify(death));
    assert.equal(eligibleAccount({uid:UID,memberId:ID,dob:user.dob,mobile:MOBILE,
      profile:p,authUser:firebaseUser}), false, JSON.stringify(death));
    assert.equal(eligibleAppointmentTarget(ID,c,claim,user),false,JSON.stringify(death));
    assert.equal(eligibleAppointmentTarget(ID,census,claim,p),false,JSON.stringify(death));
    assert.equal(publicSpecializedProfile(p,{status:"published",jobTitle:"Engineer"},UID,"career"),null,JSON.stringify(death));
    assert.equal(activeContact(p),false,JSON.stringify(death));
    assert.equal(canPublishMatrimonial(p,{photoConsent:"No",about:"Looking for marriage"}),false,JSON.stringify(death));
    assert.equal(verifiedPhoneProof({uid:UID,authUser:firebaseUser,profile:p,
      token:{uid:UID,auth_time:1000,phone_number:firebaseUser.phoneNumber,firebase:{sign_in_provider:"phone"}},
      createdAtMs:1000000,now:1000000}),false,JSON.stringify(death));
  }
});

test("deceased census registrants cannot activate, retry, or finalize an account", () => {
  const c={...census,accountStatus:"censusOnly",activationStatus:"unclaimed",uid:null,isAlive:false};
  const cl={kind:"census",memberId:ID,status:"unclaimed",uid:null};
  const args={uid:UID,memberId:ID,registry:c,claim:cl,legacyUids:[],userProfile:null};
  assert.equal(censusClaimDecision(args),"ACCOUNT_DISABLED");
  assert.equal(canFinalize({...args,registry:{...c,activationStatus:"provisioning",uid:UID},
    claim:{...cl,status:"provisioning",uid:UID}}),false);
  assert.equal(activationDecision({uid:UID,memberId:ID,firebasePhone:firebaseUser.phoneNumber,
    firebaseEmail:firebaseUser.email,profile:{...user,isAlive:false},claim:{uid:UID},matchingUids:[UID]}),"ACCOUNT_DISABLED");
});

test("account deletion, suspension and revocation also deny access consistently", () => {
  for (const change of [{deleted:true},{isDeleted:true},{suspended:true},{disabled:true},
    {status:"deleted"},{accountStatus:"revoked"},{accountStatus:"banned"}]) {
    const p={...user,...change};
    assert.equal(isUsableMemberAccount(p),false,JSON.stringify(change));
    assert.equal(activePrivacyOwner(UID,p,firebaseUser),false,JSON.stringify(change));
    assert.equal(signInState({uid:UID,email:firebaseUser.email,memberId:ID,
      firebasePhone:firebaseUser.phoneNumber,disabled:false,profile:p}),"deny",JSON.stringify(change));
  }
});

test("death immediately hides public blood/doctor contact and leadership disclosures", () => {
  const blood={category:"blood",approved:true,status:"active",publicListingConsent:true,
    ownerUid:UID,memberId:ID,name:"Amina",bloodGroup:"O+",publicPhoneConsent:true,phone:MOBILE};
  assert.ok(publicListing(blood,"listing_1","blood",user));
  assert.equal(publicListing(blood,"listing_1","blood",{...user,isAlive:false}),null);
  const leadership={memberUid:UID,memberId:ID,status:"active",approved:true,
    publicListingConsent:true,publicPhoneConsent:true,phone:MOBILE};
  assert.ok(effectivePublicLeadership(leadership,user));
  assert.equal(effectivePublicLeadership(leadership,{...user,deathDate:"14/11/2026"}),null);
});

test("living and unknown-life records retain access where they otherwise qualify", () => {
  assert.equal(isUsableMemberAccount(user),true);
  assert.equal(activePrivacyOwner(UID,user,firebaseUser),true);
  assert.equal(activeRequester(UID,user,firebaseUser),true);
  assert.equal(isLivingPerson({...user,isAlive:"Yes"}),true);
  assert.equal(isLivingPerson({...user,isAlive:null}),true);
  assert.equal(isActiveMember(user),true);
});

test("family history is NOT erased when a relative is deceased", () => {
  const relative={...user,isAlive:false,deathDate:"14/11/2026",fatherAadhaar:"87654321"};
  const archived=familyProjection(relative,false);
  assert.ok(archived);
  assert.equal(archived.memberId,ID);
  assert.equal(archived.fatherAadhaar,"87654321");
});

test("leadership review uses a current activated member at every write path", () => {
  const src=readFileSync(require.resolve("./leadership_publication"),"utf8");
  assert.equal((src.match(/activePrivacyOwner\(/g)||[]).length,3);
  assert.match(src,/db\.collection\("users"\)\.doc\(uid\)\.get\(\)/);
});
```

---

## `functions/member_privacy_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Only an activated member can change their own discovery/privacy choices.
// Consent never implies administrative status or broad access to member records.
const ALLOWED = Object.freeze({
  memberSearch: "memberSearchConsent",
  familyTree: "familyTreeSharingConsent",
  leadershipListing: "leadershipPublicListingConsent",
  leadershipPhone: "leadershipPublicPhoneConsent",
  bloodDonorListing: "bloodDonorListingConsent",
  professionalListing: "professionalListingConsent",
  bloodDonorPhone: "bloodDonorPhoneConsent",
  professionalPhone: "professionalPhoneConsent"
});

function privacyRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length !== 2 || typeof raw.enabled !== "boolean" ||
      !Object.prototype.hasOwnProperty.call(ALLOWED, raw.kind)) return null;
  return { field: ALLOWED[raw.kind], value: raw.enabled ? "Yes" : "No", kind: raw.kind };
}

function privacyStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_MEMBER_PRIVACY_V2 === "true" &&
    env.KMC_PRIVACY_STAGING_PROJECT_ID === project;
}

function activePrivacyOwner(uid, profile, authUser) {
  return typeof uid === "string" && uid.length >= 8 &&
    !!authUser && authUser.uid === uid && !authUser.disabled &&
    isUsableMemberAccount(profile) && profile.accountStatus === "active" &&
    profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
    profile.disabled !== true && profile.suspended !== true &&
    profile.deleted !== true && profile.isDeleted !== true &&
    typeof profile.memberId === "string" && /^[0-9]{8}$/.test(profile.memberId) &&
    authUser.email === `${profile.memberId}@kutchmuslim.com` &&
    authUser.phoneNumber === `+91${profile.mobile}`;
}

function effectivePublicLeadership(record, memberProfile) {
  if (!record || !memberProfile || record.memberUid !== memberProfile.uid ||
      record.memberId !== memberProfile.memberId ||
      !isUsableMemberAccount(memberProfile) ||
      memberProfile.accountStatus !== "active" ||
      memberProfile.accountActivated !== true ||
      memberProfile.phoneOwnershipVerified !== true ||
      memberProfile.disabled === true || memberProfile.suspended === true ||
      memberProfile.leadershipPublicListingConsent !== "Yes") return null;
  const published = {...record};
  // Phone visibility has its own independent, revocable consent.
  if (memberProfile.leadershipPublicPhoneConsent !== "Yes") {
    published.publicPhoneConsent = false;
    delete published.phone;
  }
  return published;
}

module.exports = { ALLOWED, privacyRequest, privacyStagingAllowed,
  activePrivacyOwner, effectivePublicLeadership };
```

---

## `functions/member_sign_in_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

/** Never reveal the member's registered mobile or profile in sign-in status. */
function signInState({ uid, email, memberId, firebasePhone, disabled, profile }) {
  if (typeof uid !== "string" || uid.length < 8 || typeof memberId !== "string" ||
      !/^[0-9]{8}$/.test(memberId) || email !== `${memberId}@kutchmuslim.com` || disabled) return "deny";
  if (!isUsableMemberAccount(profile) || String(profile.memberId || "") !== memberId ||
      profile.disabled === true || profile.suspended === true ||
      ["disabled", "suspended"].includes(profile.accountStatus) ||
      ["disabled", "suspended"].includes(profile.status) ||
      typeof profile.mobile !== "string" || !/^[6-9][0-9]{9}$/.test(profile.mobile)) return "deny";
  return profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
      profile.accountStatus === "active" && firebasePhone === `+91${profile.mobile}` ? "active" : "pending";
}

module.exports = { signInState };
```

---

## `functions/package.json`

```json
{
  "name": "kmc-enterprise-recovery",
  "version": "1.0.0",
  "private": true,
  "description": "Kutch Muslim Community Enterprise Password Recovery",
  "main": "index.js",
  "engines": {
    "node": "22"
  },
  "scripts": {
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_directory_policy.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check admin_step_up_policy.js && node --check admin_step_up.js && node --check admin_step_up_policy.test.js && node --check admin_step_up.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js && node --check password_recovery_policy.js && node --check password_recovery_policy.test.js && node --check specialized_contact_pagination.test.js && node --check specialized_contact_reissue.test.js && node --check specialized_contact_revocation.test.js && node --check safety_location_policy.js && node --check safety_location.js && node --check safety_location.test.js && node --check safety_trip_policy.js && node --check safety_trip_policy.test.js && node --check safety_batch_policy.js && node --check safety_batch_policy.test.js && node --check safety_alert_policy.js && node --check safety_alert_policy.test.js && node --check member_lifecycle_policy.js && node --check member_lifecycle_policy.test.js",
    "test": "node --test specialized_directory_policy.test.js specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js admin_step_up_policy.test.js admin_step_up.test.js safety.test.js password_recovery_policy.test.js specialized_contact_pagination.test.js specialized_contact_reissue.test.js specialized_contact_revocation.test.js safety_location.test.js safety_trip_policy.test.js safety_batch_policy.test.js safety_alert_policy.test.js member_lifecycle_policy.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

---

## `functions/password_recovery_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Pure, testable recovery rules. These checks supplement Firebase Auth,
// Firestore transactions, App Check and the permanently separate production gate.
const PRODUCTION_PROJECT = "kutchmuslimcommunity-12f45";
const FOUNDER = "10527658";
const MEMBER_ID = /^[0-9]{8}$/;
const MOBILE = /^[0-9]{10}$/;
const SESSION = /^[a-f0-9]{64}$/i;
const MAX_PHONE_AUTH_AGE_MS = 5 * 60 * 1000;

function recoveryStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== PRODUCTION_PROJECT &&
    env.KMC_ENABLE_RECOVERY_V2 === "true" &&
    env.KMC_RECOVERY_STAGING_PROJECT_ID === project;
}

function validDateOfBirth(value, now = Date.now()) {
  if (typeof value !== "string" || !/^[0-9]{2}\/[0-9]{2}\/[0-9]{4}$/.test(value)) return false;
  const [day, month, year] = value.split("/").map(Number);
  const currentYear = new Date(now).getUTCFullYear();
  if (year < 1900 || year > currentYear) return false;
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
}

function parseBegin(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length !== 3 ||
      !["memberId", "dob", "mobile"].every(key => Object.hasOwn(raw, key))) return null;
  const {memberId, dob, mobile} = raw;
  if (typeof memberId !== "string" || typeof dob !== "string" || typeof mobile !== "string" ||
      !MEMBER_ID.test(memberId) || !validDateOfBirth(dob) || !MOBILE.test(mobile)) return null;
  return {memberId, dob, mobile};
}

function eligibleAccount({uid, memberId, dob, mobile, profile, authUser}) {
  return !!uid && isUsableMemberAccount(profile) && !!authUser &&
    MEMBER_ID.test(memberId) && memberId !== FOUNDER &&
    MOBILE.test(mobile) && validDateOfBirth(dob) &&
    profile.memberId === memberId && profile.dob === dob && profile.mobile === mobile &&
    profile.accountActivated === true && profile.phoneOwnershipVerified === true &&
    profile.accountStatus === "active" &&
    profile.disabled !== true && profile.suspended !== true &&
    authUser.uid === uid && authUser.disabled !== true &&
    authUser.phoneNumber === `+91${mobile}`;
}

function freshPhoneProof(auth, now = Date.now()) {
  const token = auth?.token;
  const issued = Number(token?.auth_time);
  return !!auth?.uid && typeof token?.phone_number === "string" &&
    /^\+91[0-9]{10}$/.test(token.phone_number) &&
    token.firebase?.sign_in_provider === "phone" &&
    Number.isInteger(issued) && issued * 1000 <= now &&
    now - issued * 1000 <= MAX_PHONE_AUTH_AGE_MS;
}

function proofMatchesSession(auth, session, now = Date.now()) {
  // The recovery OTP must be newer than the server-issued recovery session.
  // Five seconds allow for clock granularity without accepting old phone logins.
  return freshPhoneProof(auth, now) && !!session &&
    auth.uid === session.uid &&
    Number.isFinite(session.createdAtMs) && session.createdAtMs <= now &&
    auth.token.auth_time * 1000 >= session.createdAtMs - 5000;
}

/** Server-side OTP preflight. No password or account data is returned. */
function eligibleRecoveryProof({auth, session, profile, authUser, hash, now = Date.now()}) {
  if (!session || session.status !== "ready" ||
      Number(session.expiresAtMs || 0) <= now ||
      !proofMatchesSession(auth, session, now) ||
      !profile || !authUser || typeof hash !== "function") return false;
  const memberId = String(profile.memberId || "").trim();
  const dob = String(profile.dob || "").trim();
  const mobile = String(profile.mobile || "").trim();
  return eligibleAccount({uid: session.uid, memberId, dob, mobile, profile, authUser}) &&
    session.memberHash === hash(`member:${memberId}`) &&
    session.dobHash === hash(`dob:${dob}`) &&
    session.phoneHash === hash(`phone:+91${mobile}`) &&
    session.phoneHash === hash(`phone:${auth.token.phone_number}`);
}

function parseProof(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 1 && Object.hasOwn(raw, "sessionId") &&
    typeof raw.sessionId === "string" && SESSION.test(raw.sessionId) ?
    {sessionId: raw.sessionId} : null;
}

function validNewPassword(value, memberId, mobile) {
  return typeof value === "string" && value.length >= 10 && value.length <= 128 &&
    /\p{L}/u.test(value) && /\p{Nd}/u.test(value) &&
    !/[\x00-\x1f\x7f-\x9f]/.test(value) &&
    MEMBER_ID.test(memberId) && MOBILE.test(mobile) &&
    !value.toLowerCase().includes(memberId) && !value.includes(mobile);
}

function parseComplete(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 2 && Object.hasOwn(raw, "sessionId") &&
    Object.hasOwn(raw, "newPassword") &&
    typeof raw.sessionId === "string" && SESSION.test(raw.sessionId) &&
    typeof raw.newPassword === "string" && raw.newPassword.length <= 128 ?
    {sessionId: raw.sessionId, newPassword: raw.newPassword} : null;
}

module.exports = {PRODUCTION_PROJECT, FOUNDER, MEMBER_ID, MOBILE, SESSION,
  MAX_PHONE_AUTH_AGE_MS, recoveryStagingAllowed, validDateOfBirth, parseBegin,
  eligibleAccount, freshPhoneProof, proofMatchesSession, eligibleRecoveryProof, parseProof,
  validNewPassword, parseComplete};
```

---

## `functions/polls_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Pure policy. Callables still authenticate and recheck Firestore inside transactions.
const { createHash } = require("node:crypto");
const {validateBilingualMap} = require("./bilingual_entry_policy");
const POLL_ID = /^[A-Za-z0-9_-]{1,96}$/;
const AUDIENCES = new Set(["everyone", "taluka", "cityVillage", "samaj"]);
const SHARD_COUNT = 32;

function pollStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_POLLS_V2 === "true" && id === env.KMC_POLLS_STAGING_PROJECT_ID;
}
function canonical(value) {
  return typeof value === "string" ? value.normalize("NFKC").trim() : "";
}
function validPollId(id) { return typeof id === "string" && POLL_ID.test(id); }
function validOptions(options) {
  if (!Array.isArray(options) || options.length < 2 || options.length > 6) return false;
  const normalized = options.map(canonical);
  return normalized.every(x => x.length > 0 && x.length <= 160 && !/[\u0000-\u001f]/.test(x)) &&
    new Set(normalized.map(x => x.toLocaleLowerCase("en"))).size === normalized.length;
}
function validStoredPoll(poll) {
  if (!poll || poll.published !== true || !["active", "closed"].includes(poll.status) ||
      typeof poll.question !== "string" || !poll.question.trim() || poll.question.length > 2000 ||
      !validOptions(poll.options) || !AUDIENCES.has(poll.audienceType) ||
      !Number.isSafeInteger(poll.startAtMs) || !Number.isSafeInteger(poll.endAtMs) ||
      poll.endAtMs <= poll.startAtMs ||
      typeof poll.anonymous !== "boolean" || typeof poll.showResultsBeforeClose !== "boolean") return false;
  return poll.audienceType === "everyone" ? poll.audienceValue === "" :
    typeof poll.audienceValue === "string" && canonical(poll.audienceValue).length > 0 &&
    canonical(poll.audienceValue).length <= 80;
}
function eligibleAudience(poll, member) {
  if (!validStoredPoll(poll) || !isUsableMemberAccount(member)) return false;
  if (poll.audienceType === "everyone") return true;
  const key = poll.audienceType === "cityVillage" ? "cityVillage" : poll.audienceType;
  return canonical(member[key]) !== "" && canonical(member[key]) === canonical(poll.audienceValue);
}
function pollState(poll, member, hasVoted, now) {
  if (!eligibleAudience(poll, member) || !Number.isFinite(now)) return null;
  const expired = now >= poll.endAtMs;
  const started = now >= poll.startAtMs;
  const closed = poll.status === "closed" || expired;
  return {
    canVote: started && !closed && !hasVoted,
    hasVoted: hasVoted === true,
    resultsVisible: closed || poll.showResultsBeforeClose === true,
    status: closed ? "Closed" : started ? "Active" : "Scheduled"
  };
}
function publicPoll(id, poll, state) {
  if (!validPollId(id) || !state) return null;
  const fields = validateBilingualMap(poll.bilingualFields,
    {question: poll.question}, {question: 2000}) || {};
  const translations = validatedOptions(poll.optionTranslations, poll.options) || {};
  return { id, question: poll.question, options: poll.options,
    ...(Object.keys(fields).length ? {bilingualFields: fields} : {}),
    ...(Object.keys(translations).length ? {optionTranslations: translations} : {}),
    status: state.status, startAtMs: poll.startAtMs, endAtMs: poll.endAtMs,
    anonymous: poll.anonymous, canVote: state.canVote,
    hasVoted: state.hasVoted, resultsVisible: state.resultsVisible };
}
function validatedOptions(value, options) {
  if (value === undefined) return {};
  if (!value || typeof value !== "object" || Array.isArray(value) ||
      Object.keys(value).some(option => !options.includes(option))) return null;
  const canonical = Object.fromEntries(options.map(option => [option, option]));
  const lengths = Object.fromEntries(options.map(option => [option, 160]));
  return validateBilingualMap(value, canonical, lengths);
}
function selectedIndex(poll, option) {
  return typeof option === "string" && option.length <= 160 && validOptions(poll?.options)
    ? poll.options.indexOf(option) : -1;
}
function voteShard(uid) {
  if (typeof uid !== "string" || !uid) return null;
  return createHash("sha256").update(uid).digest().readUInt32BE(0) % SHARD_COUNT;
}
function aggregateVotes(shardDocuments, options) {
  if (!validOptions(options) || !Array.isArray(shardDocuments) || shardDocuments.length > SHARD_COUNT)
    return null;
  const counts = Object.fromEntries(options.map(option => [option, 0]));
  let total = 0;
  for (const doc of shardDocuments) {
    const data = doc || {};
    if (!Number.isSafeInteger(data.totalVotes) || data.totalVotes < 0) return null;
    total += data.totalVotes;
    if (!Number.isSafeInteger(total)) return null;
    for (let i = 0; i < options.length; i++) {
      const n = data[`o${i}`] ?? 0;
      if (!Number.isSafeInteger(n) || n < 0) return null;
      counts[options[i]] += n;
    }
  }
  if (Object.values(counts).reduce((a,b) => a+b,0) !== total) return null;
  return { voteCounts: counts, totalVotes: total };
}
function validPollCreation(input, now) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["question","options","audienceType","audienceValue","startAtMs","endAtMs","anonymous","showResultsBeforeClose","bilingualFields","optionTranslations"].includes(k))) return null;
  const question = canonical(input.question);
  const options = Array.isArray(input.options) ? input.options.map(canonical) : null;
  if (!question || question.length > 2000 || !validOptions(options) ||
      !AUDIENCES.has(input.audienceType) ||
      !Number.isSafeInteger(input.startAtMs) || !Number.isSafeInteger(input.endAtMs) ||
      input.startAtMs < now - 5 * 60 * 1000 || input.endAtMs <= input.startAtMs ||
      input.endAtMs > now + 366 * 24 * 60 * 60 * 1000 ||
      typeof input.anonymous !== "boolean" || typeof input.showResultsBeforeClose !== "boolean") return null;
  const audienceValue = input.audienceType === "everyone" ? "" : canonical(input.audienceValue);
  if (input.audienceType === "everyone" && input.audienceValue !== "" && input.audienceValue != null) return null;
  if (input.audienceType !== "everyone" && (!audienceValue || audienceValue.length > 80)) return null;
  const bilingualFields = validateBilingualMap(input.bilingualFields, {question}, {question: 2000});
  const optionTranslations = validatedOptions(input.optionTranslations, options);
  if (!bilingualFields || !optionTranslations) return null;
  return { question, options,
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {}),
    ...(Object.keys(optionTranslations).length ? {optionTranslations} : {}),
    audienceType: input.audienceType, audienceValue,
    startAtMs: input.startAtMs, endAtMs: input.endAtMs,
    anonymous: input.anonymous, showResultsBeforeClose: input.showResultsBeforeClose,
    published: true, status: "active" };
}
function authorizedPollPublisher(scope, input) {
  if (!scope || scope.status !== "active" || scope.canManagePolls !== true ||
      !Array.isArray(scope.allowedAudienceTypes) ||
      !scope.allowedAudienceTypes.includes(input.audienceType)) return false;
  if (input.audienceType === "everyone") return scope.districtWide === true;
  if (scope.districtWide === true) return true;
  if (input.audienceType === "taluka") return canonical(scope.taluka) === input.audienceValue;
  if (input.audienceType === "samaj") return canonical(scope.samaj) === input.audienceValue;
  if (input.audienceType === "cityVillage") return canonical(scope.cityVillage) === input.audienceValue;
  return false;
}
function budgetDecision(previous, now) {
  if (!Number.isSafeInteger(now) || now <= 0) return null;
  const elapsed = now - (previous?.windowStartMs || 0);
  const same = elapsed >= 0 && elapsed < 15 * 60 * 1000 &&
    Number.isSafeInteger(previous?.count) && previous.count >= 0;
  const count = same ? previous.count : 0;
  if (count >= 60) return null;
  return { count: count + 1, windowStartMs: same ? previous.windowStartMs : now };
}
module.exports = { pollStagingAllowed, validPollId, validOptions, validStoredPoll,
  eligibleAudience, pollState, publicPoll, selectedIndex, voteShard, aggregateVotes,
  validPollCreation, authorizedPollPublisher, budgetDecision, SHARD_COUNT };
```

---

## `functions/public_listing_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {validateBilingualMap} = require("./bilingual_entry_policy");
const {ageAt} = require("./community_statistics_policy");
const {publicPublicationBilingual, redactPublicText} = require("./publication_bilingual_policy");

// Public directory DTOs are explicit allowlists, never serialized member documents.
const CATEGORIES = new Set(["blood", "ambulance", "doctor", "lawyer", "legal", "job"]);
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const BLOOD = /^(?:A|B|AB|O)[+-]$/;
const PHONE = /^[6-9][0-9]{9}$/;
const clean = (v, max = 160) => typeof v === "string" ? v.trim().slice(0, max) : "";

function parsePageRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["category", "cursor", "limit", "bloodGroup", "taluka", "type", "location", "salary"].includes(k))) return null;
  const category = input.category;
  const cursor = input.cursor ?? "";
  const limit = input.limit ?? 20;
  if (!CATEGORIES.has(category) || typeof cursor !== "string" || (cursor && !ID.test(cursor)) ||
      !Number.isInteger(limit) || limit < 1 || limit > 25) return null;
  const filters = {};
  for (const key of ["bloodGroup", "taluka", "type", "location", "salary"]) {
    const v = input[key] ?? "";
    if (typeof v !== "string" || v.length > 90 || /[\u0000-\u001f]/.test(v)) return null;
    filters[key] = v.trim();
  }
  if (filters.bloodGroup && !BLOOD.test(filters.bloodGroup)) return null;
  if (category !== "blood" && (filters.bloodGroup || filters.taluka) && category !== "doctor" && category !== "lawyer" && category !== "legal") return null;
  if (category !== "job" && (filters.type || filters.location || filters.salary)) return null;
  return {category, cursor, limit, filters};
}

function isActiveOwner(owner, uid) {
  return isUsableMemberAccount(owner) && owner.uid === uid && owner.accountStatus === "active" &&
    owner.accountActivated === true && owner.phoneOwnershipVerified === true &&
    owner.suspended !== true && owner.disabled !== true && owner.deleted !== true &&
    owner.isDeleted !== true;
}

function publicListing(raw, id, category, owner) {
  if (!ID.test(id) || !raw || raw.category !== category || raw.approved !== true ||
      raw.status !== "active" || raw.publicListingConsent !== true) return null;
  const person = category === "blood" || category === "doctor" || category === "lawyer" || category === "legal";
  if (person) {
    if (typeof raw.ownerUid !== "string" || !isActiveOwner(owner, raw.ownerUid) ||
        raw.memberId !== owner.memberId || !/^\d{8}$/.test(raw.memberId)) return null;
    if (category === "blood" && (owner.contactForBloodDonation !== "Yes" || owner.bloodDonorListingConsent !== "Yes")) return null;
    if (category !== "blood" && owner.professionalListingConsent !== "Yes") return null;
  }
  // Never expose DOB, Member ID, verification documents, address, profile path or UID.
  const fields = {
    id, category, status: "Approved", name: clean(raw.name, 110),
    taluka: clean(raw.taluka, 90), cityVillage: clean(raw.cityVillage, 90),
    bloodGroup: category === "blood" ? clean(raw.bloodGroup, 4) : "",
    gender: category === "blood" ? clean(raw.gender, 16) : "",
    specialization: clean(raw.specialization, 120),
    organisation: clean(raw.organisation, 120), timings: clean(raw.timings, 80),
    serviceName: clean(raw.serviceName, 120), ambulanceType: clean(raw.ambulanceType, 80),
    title: clean(raw.title, 160), company: clean(raw.company, 120),
    location: clean(raw.location, 110), type: clean(raw.type, 70),
    salary: clean(raw.salary, 80), qualification: clean(raw.qualification, 130),
    description: clean(raw.description, 750), verified: raw.professionalCredentialsVerified === true
  };
  if (category === "job") {
    // Never copy arbitrary translated attributes from untrusted listing rows.
    fields.bilingualFields = publicPublicationBilingual(raw, "job", fields, (value, max) => redactPublicText(clean(value, max)));
  }
  if (category === "blood") {
    if (owner.bloodGroup !== fields.bloodGroup) return null;
    const age = ageAt(owner.dob);
    if (age === null || age < 18 || age > 65) return null;
    fields.age = age;
  }
  // For individual members, a public phone requires separate, revocable
  // owner consent. The curated provider/job phone must be independently approved.
  const phoneAllowed = !person || (category === "blood" ?
    owner.bloodDonorPhoneConsent === "Yes" : owner.professionalPhoneConsent === "Yes");
  if (phoneAllowed && raw.publicPhoneConsent === true && PHONE.test(raw.phone || "") &&
      (!person || raw.phone === owner.mobile)) fields.phone = raw.phone;
  return fields;
}

function matchesFilters(record, f) {
  return (!f.bloodGroup || record.bloodGroup === f.bloodGroup) &&
    (!f.taluka || record.taluka === f.taluka) &&
    (!f.type || record.type === f.type) &&
    (!f.location || record.location === f.location) &&
    (!f.salary || record.salary === f.salary);
}

function bookingPayload(input) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["serviceId", "requestId", "patientName", "mobile", "pickupLocation", "dropLocation", "requiredDateTime", "notes", "bilingualFields"].includes(k)) ||
      !ID.test(input.serviceId || "") || !/^[a-f0-9-]{36}$/i.test(input.requestId || "")) return null;
  const patientName = clean(input.patientName, 120);
  const mobile = clean(input.mobile, 10);
  const pickupLocation = clean(input.pickupLocation, 180);
  const dropLocation = clean(input.dropLocation, 180);
  const requiredDateTime = clean(input.requiredDateTime, 60);
  if (!patientName || !PHONE.test(mobile) || !pickupLocation || !dropLocation || !requiredDateTime ||
      (typeof input.notes !== "undefined" && (typeof input.notes !== "string" || input.notes.length > 300))) return null;
  const notes = clean(input.notes, 300);
  const bilingualFields = validateBilingualMap(input.bilingualFields,
    {patientName, pickupLocation, dropLocation, notes},
    {patientName: 120, pickupLocation: 180, dropLocation: 180, notes: 300});
  if (!bilingualFields) return null;
  return {serviceId: input.serviceId, requestId: input.requestId,
    patientName, mobile, pickupLocation, dropLocation, requiredDateTime, notes,
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {})};
}

function pageBudgetDecision(previous, now, windowMs = 15 * 60 * 1000) {
  const start = Number(previous?.startMs);
  const prevCount = Number(previous?.count);
  const same = Number.isFinite(start) && start > 0 && now >= start && now - start < windowMs;
  const count = same && Number.isSafeInteger(prevCount) && prevCount >= 0 ? prevCount : 0;
  if (count >= 60) return null;
  return {startMs: same ? start : now, count: count + 1};
}

function stagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_PUBLIC_LISTINGS_V2 === "true" && env.KMC_LISTINGS_STAGING_PROJECT_ID === project;
}

module.exports = {CATEGORIES, ID, parsePageRequest, publicListing, matchesFilters, bookingPayload, pageBudgetDecision, stagingAllowed};
```

---

## `functions/public_listings.js`

```javascript
"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldPath, FieldValue} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parsePageRequest, publicListing, matchesFilters, bookingPayload, pageBudgetDecision, stagingAllowed} = require("./public_listing_policy");

const SETTINGS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true};
const COLLECTION = "enterprisePublicListingsV2";

async function caller(request, db, auth) {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in required.");
  const uid = request.auth.uid;
  const [profile, firebaseUser] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  if (!activePrivacyOwner(uid, profile.data(), firebaseUser)) {
    throw new HttpsError("permission-denied", "An active verified member account is required.");
  }
  return uid;
}

function gate() {
  if (!stagingAllowed(process.env)) throw new HttpsError("failed-precondition", "Directory is not enabled.");
}

async function consumePageBudget(db, uid) {
  const ref = db.collection("enterprisePublicListingRateLimitsV2").doc(uid);
  await db.runTransaction(async tx => {
    const before = await tx.get(ref);
    const next = pageBudgetDecision(before.data(), Date.now());
    if (!next) throw new HttpsError("resource-exhausted", "Too many directory requests. Try later.");
    tx.set(ref, next);
  });
}

function createListPublicListingsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const parsed = parsePageRequest(request.data);
    if (!parsed) throw new HttpsError("invalid-argument", "Invalid directory request.");
    const uid = await caller(request, db, auth);
    await consumePageBudget(db, uid);
    let query = db.collection(COLLECTION).where("category", "==", parsed.category)
      .orderBy(FieldPath.documentId());
    if (parsed.cursor) query = query.startAfter(parsed.cursor);
    // Deliberately bounded scan; cursor advances even when an item loses consent.
    const snapshot = await query.limit(50).get();
    const accepted = [];
    const ownerRefs = new Map();
    const ownerIds = [...new Set(snapshot.docs.map(d => d.data().ownerUid).filter(uid =>
      typeof uid === "string" && /^[A-Za-z0-9_-]{8,128}$/.test(uid)))];
    // Only person-owned listings need identity checks. Organization-owned
    // ambulance and job listings have their own approval rules.
    const personal = new Set(["blood", "doctor", "lawyer", "legal"]);
    if (personal.has(parsed.category) && ownerIds.length) {
      // A disabled Firebase identity must not remain publicly discoverable
      // even if its previously approved Firestore projection is still active.
      const identities = await auth.getUsers(ownerIds.map(uid => ({uid})))
        .catch(() => ({users: []}));
      const byUid = new Map(identities.users.map(user => [user.uid, user]));
      await Promise.all(ownerIds.map(async ownerUid => {
        const doc = await db.collection("users").doc(ownerUid).get();
        const current = doc.data();
        if (activePrivacyOwner(ownerUid, current, byUid.get(ownerUid))) {
          ownerRefs.set(ownerUid, current);
        }
      }));
    }
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const data = doc.data();
      const record = publicListing(data, doc.id, parsed.category, ownerRefs.get(data.ownerUid));
      if (record && matchesFilters(record, parsed.filters)) accepted.push(record);
      if (accepted.length >= parsed.limit) break;
    }
    const last = scanned ? snapshot.docs[scanned - 1].id : null;
    const hasMore = scanned < snapshot.docs.length || snapshot.size === 50;
    return {records: accepted, cursor: hasMore ? last : null};
  });
}

function createAmbulanceBookingCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(SETTINGS, async request => {
    gate();
    const input = bookingPayload(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid ambulance request.");
    const uid = await caller(request, db, auth);
    const listing = await db.collection(COLLECTION).doc(input.serviceId).get();
    const approved = publicListing(listing.data(), listing.id, "ambulance");
    if (!approved) throw new HttpsError("not-found", "Ambulance service is not available.");
    const ref = db.collection("enterpriseAmbulanceRequestsV2").doc(`${uid}_${input.requestId}`);
    const limitRef = db.collection("enterpriseAmbulanceRequestLimitsV2").doc(uid);
    await db.runTransaction(async tx => {
      const [prior, rate] = await Promise.all([tx.get(ref), tx.get(limitRef)]);
      if (prior.exists) return; // same request UUID is idempotent
      const now = Date.now();
      const before = rate.data() || {};
      const sameHour = Number.isFinite(before.startMs) && now >= before.startMs && now - before.startMs < 3600000;
      const count = sameHour ? Number(before.count || 0) : 0;
      if (!Number.isSafeInteger(count) || count >= 3) {
        throw new HttpsError("resource-exhausted", "Too many booking requests. Try later.");
      }
      tx.create(ref, {uid, serviceId: input.serviceId, patientName: input.patientName,
        mobile: input.mobile, pickupLocation: input.pickupLocation,
        dropLocation: input.dropLocation, requiredDateTime: input.requiredDateTime,
        notes: input.notes,
        ...(input.bilingualFields ? {bilingualFields: input.bilingualFields} : {}),
        status: "Pending", createdAt: FieldValue.serverTimestamp()});
      tx.set(limitRef, {startMs: sameHour ? before.startMs : now, count: count + 1});
    });
    return {requestId: input.requestId, status: "Pending"};
  });
}

module.exports = {createListPublicListingsCallable, createAmbulanceBookingCallable};
```

---

## `functions/specialized_contact_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const crypto = require("node:crypto");
const { publicSpecializedProfile, ageFromDob } = require("./specialized_projection");
const { eligibleSpecializedViewer } = require("./specialized_directory_policy");

const TYPES = new Set(["career", "matrimonial"]);
const AVAILABLE = new Set(["After Approval", "Verified Members"]);
const validUid = (uid) => typeof uid === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(uid);
const verified = (user) => user?.isVerifiedMember === true ||
  user?.verificationStatus === "verified" || user?.memberVerificationStatus === "verified";
const active = (user) => Boolean(isUsableMemberAccount(user) && user.accountStatus === "active" &&
  user.accountActivated === true && user.phoneOwnershipVerified === true &&
  !user.disabled && !user.suspended && !user.deleted && !user.isDeleted &&
  user.isAlive !== false && !["No", "no", "false", "Deceased"].includes(user.isAlive));
const adult = (user, now = new Date()) => active(user) &&
  /^\d{8}$/.test(String(user?.memberId ?? "")) &&
  (ageFromDob(user?.dob, now) ?? -1) >= 18;

/** Private contacts cannot be exercised on the live community Firebase project. */
function contactStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return Boolean(project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_CONTACT_V2 === "true" &&
    env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID === project);
}

/** Check current Auth ownership, canonical activation and verified phone binding. */
function eligibleContactActor(uid, member, authUser, now = new Date()) {
  return validUid(uid) && eligibleSpecializedViewer(uid, member, authUser, now) &&
    adult(member, now);
}

function contactPermitted(type, owner, specialized, requester, ownerUid, now = new Date()) {
  if (!TYPES.has(type) || !validUid(ownerUid) || !adult(owner, now) || !adult(requester, now)) return false;
  if (!publicSpecializedProfile(owner, specialized, ownerUid, type, now)) return false;
  const visibility = specialized?.contactVisibility;
  return AVAILABLE.has(visibility) &&
    (visibility !== "Verified Members" || verified(requester));
}

/** Revocation, deactivation, phone change or withdrawn publication hides old grants. */
function approvedContactNumber(request, ownerUid, owner, ownerAuth, specialized,
  requesterUid, requester, requesterAuth, now = new Date()) {
  if (request?.status !== "approved" || request.ownerUid !== ownerUid ||
      request.requesterUid !== requesterUid || !TYPES.has(request.type) ||
      !eligibleContactActor(ownerUid, owner, ownerAuth, now) ||
      !eligibleContactActor(requesterUid, requester, requesterAuth, now) ||
      !contactPermitted(request.type, owner, specialized, requester, ownerUid, now)) return "";
  const current = safeMobile(owner.mobile);
  // Legacy approvals without a stored number cannot grant new contact access.
  return current && request.approvedMobile === current ? current : "";
}

function approvedPhotoAccess(owner, specialized, requester, ownerUid, request, now = new Date()) {
  return Boolean(request?.type === "matrimonial" && request?.status === "approved" &&
    request?.ownerUid === ownerUid && validUid(request?.requesterUid) &&
    contactPermitted("matrimonial", owner, specialized, requester, ownerUid, now) &&
    specialized?.photoConsent === "Yes");
}
function requestId(type, requesterUid, ownerUid) {
  if (!TYPES.has(type) || !validUid(requesterUid) || !validUid(ownerUid)) throw new Error("Invalid request key");
  return `${type}_${crypto.createHash("sha256").update(`${requesterUid}:${ownerUid}`).digest("hex")}`;
}
/** A fresh immutable history ID for a new request cycle; the pair key stays deterministic. */
function cycleRequestId(type, requesterUid, ownerUid) {
  if (!TYPES.has(type) || !validUid(requesterUid) || !validUid(ownerUid)) {
    throw new Error("Invalid request key");
  }
  return `${type}_${crypto.createHash("sha256")
    .update(`cycle:${requesterUid}:${ownerUid}:${crypto.randomUUID()}`).digest("hex")}`;
}
function safePhotoPath(uid, path) {
  if (!validUid(uid) || typeof path !== "string") return false;
  return new RegExp(`^specialized_photos/${uid}/photo_[a-f0-9-]{1,60}\\.jpg$`).test(path);
}
function safeMobile(value) { return /^\d{10}$/.test(String(value ?? "")) ? String(value) : ""; }

module.exports = {
  active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, cycleRequestId, safePhotoPath, safeMobile, validUid
};
```

---

## `functions/specialized_directory.js`

```javascript
"use strict";

const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldPath } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { publicSpecializedProfile } = require("./specialized_projection");
const {
  parseSpecializedDirectoryRequest, eligibleSpecializedViewer,
  publicDirectoryEntry, UID_PATTERN
} = require("./specialized_directory_policy");

const COLLECTION = "enterprise_specialized_directory";
const REGION = "asia-south1";
const KINDS = new Set(["career", "matrimonial"]);

async function refreshProjection(uid, type) {
  if (!KINDS.has(type)) return;
  const db = getFirestore();
  const target = db.collection(COLLECTION).doc(`${type}_${uid}`);
  // Always load the current documents, rather than trusting an out-of-order event.
  const memberRef = db.collection("users").doc(uid);
  const specializedRef = memberRef.collection("specializedProfiles").doc(type);
  // Transaction retries if the member revokes consent during projection.
  // This prevents an older event from restoring a revoked listing.
  await db.runTransaction(async (transaction) => {
    const member = await transaction.get(memberRef);
    const specialized = await transaction.get(specializedRef);
    const projection = publicSpecializedProfile(
      member.data(), specialized.data(), uid, type
    );
    if (projection === null) {
      transaction.delete(target);
    } else {
      transaction.set(target, projection);
    }
  });
}

exports.onEnterpriseSpecializedWritten = onDocumentWritten({
  document: "users/{uid}/specializedProfiles/{type}",
  region: REGION,
  retry: true
}, async (event) => {
  await refreshProjection(event.params.uid, event.params.type);
});

exports.onEnterpriseMemberWritten = onDocumentWritten({
  document: "users/{uid}",
  region: REGION,
  retry: true
}, async (event) => {
  await Promise.all([
    refreshProjection(event.params.uid, "career"),
    refreshProjection(event.params.uid, "matrimonial")
  ]);
});

// App-Check-protected, verified-adult directory. Never trust a cached projection
// after an owner withdraws consent or deactivates their account.
exports.listEnterpriseSpecializedProfiles = onCall({
  region: REGION,
  memory: "256MiB",
  timeoutSeconds: 30,
  maxInstances: 10,
  enforceAppCheck: true
}, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in.");
  const parsed = parseSpecializedDirectoryRequest(request.data);
  if (!parsed) throw new HttpsError("invalid-argument", "Invalid directory request.");

  const db = getFirestore();
  let authUser, viewer;
  try {
    [authUser, viewer] = await Promise.all([
      getAuth().getUser(uid), db.collection("users").doc(uid).get()
    ]);
  } catch (_) {
    throw new HttpsError("permission-denied", "Active verified membership is required.");
  }
  if (!eligibleSpecializedViewer(uid, viewer.data(), authUser)) {
    throw new HttpsError("permission-denied", "Active verified adult membership is required.");
  }

  const { type, limit, cursor } = parsed;
  const prefix = `${type}_`;
  let query = db.collection(COLLECTION)
    .orderBy(FieldPath.documentId())
    .startAt(prefix)
    .endAt(prefix + "\uf8ff");
  if (cursor) query = query.startAfter(cursor);
  const snapshot = await query.limit(limit + 1).get();
  const page = snapshot.docs.slice(0, limit);

  // Bounded canonical rechecks prevent stale projection data being returned
  // after a membership/opt-in/status change, even if a trigger is delayed.
  const valid = page.map(doc => ({ doc, ownerUid: doc.id.slice(prefix.length) }))
    .filter(row => UID_PATTERN.test(row.ownerUid));
  let members = [];
  if (valid.length) {
    const refs = valid.flatMap(({ ownerUid }) => {
      const memberRef = db.collection("users").doc(ownerUid);
      return [memberRef, memberRef.collection("specializedProfiles").doc(type)];
    });
    const [current, identityResult] = await Promise.all([
      db.getAll(...refs),
      getAuth().getUsers([...new Set(valid.map(row => row.ownerUid))].map(uid => ({uid})))
        .catch(() => ({users: []}))
    ]);
    const identityByUid = new Map(identityResult.users.map(user => [user.uid, user]));
    members = valid.map((row, index) => {
      const owner = current[index * 2]?.data();
      const specialized = current[index * 2 + 1]?.data();
      // An inactive Auth user cannot stay in Career/Matrimonial discovery while
      // the Firestore projection/trigger catches up with their revocation.
      if (!eligibleSpecializedViewer(row.ownerUid, owner, identityByUid.get(row.ownerUid))) return null;
      const freshlyProjected = publicSpecializedProfile(owner, specialized, row.ownerUid, type);
      return publicDirectoryEntry(type, freshlyProjected);
    }).filter(Boolean);
  }
  return {
    members,
    cursor: snapshot.size > limit && page.length ? page[page.length - 1].id : null
  };
});
```

---

## `functions/specialized_projection.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Pure allowlist: never copy a user document or specialized profile wholesale.
const VALID_TYPES = new Set(["career", "matrimonial"]);
const yes = (v) => v === true || ["yes", "true", "હા"].includes(String(v ?? "").trim().toLowerCase());
const text = (v, max = 180) => typeof v === "string" ? v.trim().slice(0, max) : "";

function ageFromDob(dob, today = new Date()) {
  const value = text(dob, 12);
  let match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(value);
  let day, month, year;
  if (match) {
    [, day, month, year] = match.map((v, i) => i === 0 ? v : Number(v));
  } else {
    match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
    if (!match) return null;
    year = Number(match[1]); month = Number(match[2]); day = Number(match[3]);
  }
  if (year < 1900 || year > today.getUTCFullYear()) return null;
  const exact = new Date(Date.UTC(year, month - 1, day));
  if (exact.getUTCFullYear() !== year || exact.getUTCMonth() + 1 !== month || exact.getUTCDate() !== day) return null;
  const india = new Date(today.getTime() + 330 * 60 * 1000);
  const age = india.getUTCFullYear() - year -
    Number(india.getUTCMonth() + 1 < month ||
      (india.getUTCMonth() + 1 === month && india.getUTCDate() < day));
  return age >= 0 && age <= 125 ? age : null;
}

function publicSpecializedProfile(user, special, uid, type, today = new Date()) {
  if (!VALID_TYPES.has(type) || !isUsableMemberAccount(user) || !special || !uid ||
    special.status !== "published" ||
    user.isDeleted === true || user.deleted === true ||
    // Census records and deactivated accounts must not remain discoverable.
    user.accountStatus !== "active" ||
    user.accountActivated !== true || user.phoneOwnershipVerified !== true ||
    user.disabled === true || user.suspended === true ||
    ["deleted", "suspended", "blocked", "inactive", "deactivated", "banned"]
      .includes(String(user.accountStatus ?? "").toLowerCase()) ||
    user.isAlive === false || ["No", "no", "false", "Deceased"].includes(user.isAlive) ||
    !/^\d{8}$/.test(text(user.memberId)) ||
    !text(user.name) ||
    (special.ownerUid && special.ownerUid !== uid) ||
    (special.memberId && special.memberId !== user.memberId) ||
    (special.type && special.type !== type)) return null;

  const age = ageFromDob(user.dob, today);
  if (age === null || age < 18) return null;

  const record = {
    uid,
    memberId: text(user.memberId, 8),
    name: text(user.name, 80),
    surname: text(user.surname, 80),
    gender: text(user.gender, 20),
    samaj: text(user.samaj, 100),
    taluka: text(user.taluka, 100),
    cityVillage: text(user.cityVillage, 100),
    type,
    // Self-reported entries must never be presented as verified credentials.
    verified: false
  };

  if (type === "career") {
    if (!yes(user.lookingForJob)) return null;
    const title = text(special.jobTitle, 160);
    if (!title) return null;
    return {
      ...record,
      jobTitle: title,
      industry: text(special.industry, 120),
      employmentType: text(special.employmentType, 80),
      workMode: text(special.workMode, 80),
      locationScope: text(special.locationScope, 100),
      education: text(user.education, 120),
      // No CV, salary, phone number, employer history, or attachment path.
    };
  }

  const female = text(user.gender).toLowerCase() === "female";
  if (!yes(user.interestedInMarriage) ||
    !["male", "female"].includes(text(user.gender).toLowerCase()) ||
    (female && text(user.maritalStatus).toLowerCase() === "married") ||
    !["Yes", "No"].includes(text(special.photoConsent))) return null;

  return {
    ...record,
    age,
    maritalStatus: text(user.maritalStatus, 40),
    education: text(user.education, 120),
    occupation: text(user.occupation, 120),
    heightCm: text(special.heightCm, 12),
    partnerAgeMin: text(special.partnerAgeMin, 4),
    partnerAgeMax: text(special.partnerAgeMax, 4),
    partnerLocation: text(special.partnerLocation, 120),
    // Photo consent is respected, but photos are not copied to a publicly
    // readable document. A separate authenticated media service is required.
    photosConsented: text(special.photoConsent) === "Yes"
  };
}

module.exports = { publicSpecializedProfile, ageFromDob };
```

---

## `functions/specialized_write_policy.js`

```javascript
"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const { ageFromDob } = require("./specialized_projection");

const MEDIA_TYPES = new Set(["career", "matrimonial"]);
const SAFE_UID = /^[A-Za-z0-9_-]{8,128}$/;
const SAFE_FILE = /^[A-Za-z0-9_-]{1,80}$/;
const MAX_PHOTOS = 3;

function isPlain(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value) &&
    Object.getPrototypeOf(value) === Object.prototype;
}
function sameKeys(value, keys) {
  return isPlain(value) && Object.keys(value).length === keys.length &&
    Object.keys(value).every(key => keys.includes(key));
}
function revisionValid(value) {
  return value === null || (Number.isSafeInteger(value) && value >= 0);
}
function uidValid(uid) { return typeof uid === "string" && SAFE_UID.test(uid); }

function validPath(type, uid, path) {
  if (!uidValid(uid) || typeof path !== "string") return false;
  const prefix = type === "career"
    ? `specialized_profiles/${uid}/career/resume_`
    : type === "matrimonial" ? `specialized_photos/${uid}/photo_` : null;
  const suffix = type === "career" ? ".pdf" : ".jpg";
  if (!prefix || !path.startsWith(prefix) || !path.endsWith(suffix)) return false;
  const name = path.slice(prefix.length, -suffix.length);
  return SAFE_FILE.test(name);
}

function validateMediaRequest(raw, uid) {
  if (!uidValid(uid) || !isPlain(raw) || !MEDIA_TYPES.has(raw.type) ||
      !revisionValid(raw.expectedRevision)) return null;
  if (raw.type === "career") {
    if (!sameKeys(raw, ["type", "expectedRevision", "cvUrl"]) ||
        (raw.cvUrl !== "" && !validPath("career", uid, raw.cvUrl))) return null;
    return { type: "career", expectedRevision: raw.expectedRevision,
      cvUrl: raw.cvUrl, verifyPaths: raw.cvUrl ? [raw.cvUrl] : [] };
  }
  if (!sameKeys(raw, ["type", "expectedRevision", "photoUrls"]) ||
      !Array.isArray(raw.photoUrls) || raw.photoUrls.length > MAX_PHOTOS ||
      new Set(raw.photoUrls).size !== raw.photoUrls.length ||
      !raw.photoUrls.every(path => validPath("matrimonial", uid, path))) return null;
  return { type: "matrimonial", expectedRevision: raw.expectedRevision,
    photoUrls: raw.photoUrls, verifyPaths: raw.photoUrls };
}

function validateVisibilityRequest(raw) {
  if (!sameKeys(raw, ["publish", "expectedRevision"]) ||
      typeof raw.publish !== "boolean" || !revisionValid(raw.expectedRevision)) return null;
  return { publish: raw.publish, expectedRevision: raw.expectedRevision };
}

function ownedSpecializedDocument(special, uid, memberId, type) {
  return !!special && uidValid(uid) && /^[0-9]{8}$/.test(memberId || "") &&
    special.ownerUid === uid && special.memberId === memberId && special.type === type;
}

/** Server-authoritative final publication check. Owner drafts may be incomplete,
 * but a public listing cannot contain contradictory children or height data. */
function validMatrimonialPublicationDetails(profile, special) {
  if (![undefined, "", "Private", "After Approval"].includes(special.contactVisibility)) return false;
  const status = String(profile.maritalStatus || "");
  const relevant = profile.gender === "Male"
    ? ["Married", "Divorced", "Widower", "Widowed"].includes(status)
    : ["Divorced", "Widowed", "Widow"].includes(status);
  const has = special.hasChildren ?? "";
  if (!["", "Yes", "No"].includes(has)) return false;
  const children = special.childrenDetails ?? [];
  if (!Array.isArray(children) || children.length > 20) return false;
  if (has === "Yes") {
    if (!relevant || children.length === 0 || !children.every(row =>
      row && typeof row === "object" && !Array.isArray(row) &&
      ["Male", "Female", "Other"].includes(row.gender) &&
      /^\d{1,2}$/.test(String(row.age ?? "")) && Number(row.age) <= 60)) return false;
  } else if (children.length !== 0) return false;
  if (special.childrenCount !== undefined && special.childrenCount !== "" &&
      String(special.childrenCount) !== String(children.length)) return false;
  const whole = (value, lo, hi) => value === undefined || value === "" ||
    (typeof value === "string" && /^\d+$/.test(value) && Number(value) >= lo && Number(value) <= hi);
  if (!whole(special.heightCm, 90, 250) || !whole(special.heightFeet, 3, 8) ||
      !whole(special.heightInches, 0, 11)) return false;
  if (special.heightUnit && !["cm", "ft"].includes(special.heightUnit)) return false;
  if (special.heightUnit === "cm" && (special.heightFeet || special.heightInches)) return false;
  if (special.heightUnit === "ft" && (special.heightCm ||
      (special.heightInches && !special.heightFeet))) return false;
  return true;
}

function canPublishMatrimonial(profile, special, now = new Date()) {
  if (!isUsableMemberAccount(profile) || !special || !["Male", "Female"].includes(profile.gender) ||
      profile.isAlive === false || profile.suspended === true || profile.disabled === true ||
      profile.interestedInMarriage !== "Yes" ||
      (profile.gender === "Female" && profile.maritalStatus === "Married") ||
      !["Yes", "No"].includes(special.photoConsent) ||
      !validMatrimonialPublicationDetails(profile, special)) return false;
  const age = ageFromDob(profile.dob, now);
  if (age === null || age < 18) return false;
  const min = special.partnerAgeMin ? Number(special.partnerAgeMin) : null;
  const max = special.partnerAgeMax ? Number(special.partnerAgeMax) : null;
  if ((min !== null && (!Number.isInteger(min) || min < 18 || min > 85)) ||
      (max !== null && (!Number.isInteger(max) || max < 18 || max > 85)) ||
      (min !== null && max !== null && min > max)) return false;
  // A directory listing must contain something substantive beyond the shared
  // member identity. Never treat private photos/CV alone as a public profile.
  return ["about", "familyIntroduction", "expectations", "partnerEducation", "partnerLocation"]
    .some(key => typeof special[key] === "string" && special[key].trim().length >= 3);
}

function validStoredObject(metadata, type) {
  const contentType = type === "career" ? "application/pdf" : "image/jpeg";
  const maximum = type === "career" ? 5 * 1024 * 1024 : 6 * 1024 * 1024;
  const size = Number(metadata?.size);
  return metadata?.contentType === contentType && Number.isSafeInteger(size) &&
    size > 0 && size <= maximum;
}

function stagingSpecializedWritesAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_WRITES_V2 === "true" &&
    env.KMC_SPECIALIZED_STAGING_PROJECT_ID === project;
}

module.exports = { validateMediaRequest, validateVisibilityRequest, validPath,
  ownedSpecializedDocument, canPublishMatrimonial, validMatrimonialPublicationDetails,
  validStoredObject, stagingSpecializedWritesAllowed };
```

---

## `security/staging/firestore.rules`

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // COMPLETE, ISOLATED STAGING RULESET — NEVER merge fragments into live rules.
    // Firebase Admin SDK bypasses client rules; privileged callables must still
    // authenticate/authorize every caller and be protected by IAM/App Check.

    function signedIn() {
      return request.auth != null;
    }

    function activeProfile(profile) {
      return profile.get('accountStatus', '') == 'active'
        && profile.get('accountActivated', false) == true
        && profile.get('phoneOwnershipVerified', false) == true
        && profile.get('suspended', false) != true
        && profile.get('disabled', false) != true
        && profile.get('deleted', false) != true
        && profile.get('isDeleted', false) != true
        // A reviewed death instantly invalidates direct client reads/writes,
        // even when an existing Firebase Auth token has not expired.
        && !(profile.get('isAlive', true) in [false, 'No', 'no', 'false', 'Deceased', 'deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ'])
        && profile.get('isDeceased', false) != true
        && !(profile.get('lifeStatus', '') in ['deceased', 'Deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ'])
        && !(profile.get('status', '') in ['deceased', 'Deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ'])
        && profile.get('deathDate', '') in ['', null]
        && profile.get('dateOfDeath', '') in ['', null]
        && profile.get('deceasedAt', null) == null
        && profile.get('deathRecordedAt', null) == null
        && profile.get('mobile', '') is string
        // Phone OTP activation tokens have phone_number. Later email/password
        // sessions may carry email rather than phone_number. Both are bound
        // to the same already-activated Firebase UID and server-owned profile.
        && (request.auth.token.get('phone_number', '') == '+91' + profile.get('mobile', '')
          || request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com');
    }

    function activeOwner(uid) {
      return signedIn() && request.auth.uid == uid
        && exists(/databases/$(database)/documents/users/$(uid))
        && activeProfile(get(/databases/$(database)/documents/users/$(uid)).data);
    }

    function activeMember() {
      return signedIn() && activeOwner(request.auth.uid);
    }

    function selfEditOnly() {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly([
        // Identity, consent, discovery and statistics edits need server checks.
        'bio', 'profilePhotoUrl', 'updatedAt'
      ]);
    }

    match /users/{uid} {
      // A Phone Auth UID alone is not an active community account.
      // NOTE: encrypted/PIN-protected data require a separate solution;
      // a guessed mobile-number password is still a high-risk credential.
      allow get: if activeOwner(uid);
      allow list, create, delete: if false;
      allow update: if activeOwner(uid) && selfEditOnly()
        && request.resource.data.get('bio', '') is string
        && request.resource.data.get('bio', '').size() <= 2000;

      match /specializedProfiles/{type} {
        // All specialized records are PRIVATE. Search uses a server-generated
        // allowlisted projection, not a client query of these documents.
        allow get, list: if activeOwner(uid);
        // ALL mutations are server-controlled. Profile Save, attachment
        // metadata and Matrimonial visibility use separately authorized
        // callables. Owner-only reads remain permitted.
        allow create, update, delete: if false;
      }
    }

    match /news/{id} {
      // Client queries must include whereEqualTo('status','Approved').
      // Firestore rules do not filter out pending records automatically.
      allow get, list: if activeMember() && resource.data.status == 'Approved';
      allow create, update, delete: if false;
    }

    match /feedback_tickets/{id} {
      // Server-owned identity, assignee, replies and status. A client must not
      // forge moderator routing, member details, or admin responses.
      // submitMyFeedbackV2/listMyFeedbackV2 expose only owner-approved fields.
      allow read, write: if false;
    }
    match /enterpriseMemberFeedbackLimitsV2/{uid} { allow read, write: if false; }


    // Admin SDK/Cloud Functions ONLY. Client-created submissions are NEVER
    // accepted; unauthenticated intake is restricted to the callable.
    // Server-approved opt-in leadership projections + lookup throttling state.
    // Step 11: all consent changes and appointment approvals are server-owned.
    match /enterpriseMemberPrivacyAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSpecializedMediaAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMatrimonialVisibilityAuditV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipAppointmentsV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipPublicationAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicLeadershipV2/{id} { allow read, write: if false; }
    match /enterpriseMemberDirectoryRateLimitsV2/{id} { allow read, write: if false; }
    // Step 16: poll publishing scopes, poll identities, ballots, aggregates and
    // rate budgets are server-owned. No client may enumerate vote/identity docs.
    match /enterpriseCommunityPollsV2/{pollId} {
      allow read, write: if false;
      match /votes/{uid} { allow read, write: if false; }
      match /voteShards/{shard} { allow read, write: if false; }
    }
    match /enterprisePollPublisherScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePollPublishingAuditV2/{id} { allow read, write: if false; }
    match /enterprisePollRequestLimitsV2/{uid} { allow read, write: if false; }
    match /enterpriseCensusSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusMembersV2/{id} { allow read, write: if false; }
    match /enterpriseMemberIdClaimsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusSubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusReviewAuditV2/{id} { allow read, write: if false; }
    match /enterpriseCensusActivationAuditV2/{id} { allow read, write: if false; }
    match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }
    match /enterpriseRecoveryLimitsV2/{id} { allow read, write: if false; }
    match /enterprise_specialized_directory/{id} { allow read, write: if false; }
    // Contact grants and quotas are private; only authorized callables expose them.
    match /enterprise_contact_requests/{id} { allow read, write: if false; }
    // Stable pair pointer is transaction-owned; clients never see UID links.
    match /enterprise_contact_pairs/{id} { allow read, write: if false; }
    match /enterprise_contact_request_limits/{id} { allow read, write: if false; }
    // Defensive legacy collection guard.
    match /enterprise_specialized_contact_requests/{id} { allow read, write: if false; }
    match /community_statistics_member_index_v2/{id} { allow read, write: if false; }
    match /community_statistics_rollups_v2/{id}/shards/{shard} { allow read, write: if false; }
    match /community_statistics_config_v2/{id} { allow read, write: if false; }

    // Step 20: moderated public listings, booking requests and catalogs are
    // Admin SDK-only. Only allowlisted Cloud Functions return approved fields.
    match /enterpriseCommunitySubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCommunitySubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingRateLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestLimitsV2/{id} { allow read, write: if false; }
    // Step 36: private moderation and audit documents. Legacy institution
    // collections stay closed; authorized callables serve approved projections.
    match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewAuditV2/{id} { allow read, write: if false; }
    match /masjids/{id} { allow read, write: if false; }
    match /madresas/{id} { allow read, write: if false; }
    // Step 41: reviewed Trusts are returned only by authenticated, allowlisted callables.
    match /trusts/{id} { allow read, write: if false; }
    match /registration_catalogs/{id} { allow read, write: if false; }
    match /catalogs/{id} { allow read, write: if false; }

    // Administration source is backend-only. No mobile client can self-appoint.
    match /enterpriseAdminAuthorityV2/{uid} { allow read, write: if false; }
    match /enterpriseAdminProposalsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminAuditV2/{id} { allow read, write: if false; }
    match /enterpriseAdminRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminOtpChallengesV2/{id} { allow read, write: if false; }
    match /enterpriseAdminOtpLimitsV2/{id} { allow read, write: if false; }

    // Safety consent and check-in signals: only callable APIs perform authorization.
    // Do not expose UID pairs, emergency status, or tracking relationships through Firestore.
    match /enterpriseSafetyRelationshipsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySosAcknowledgementsV3/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyPushDevicesV2/{id} { allow read, write: if false; }
    // Safety push delivery receipts are callable-only; no direct client access.
    match /enterpriseSafetyPushReceiptsV4/{id} { allow read, write: if false; }
    match /enterpriseSafetyLocationSessionsV3/{id} { allow read, write: if false; }
    match /enterpriseSafetyPlacesV3/{id} { allow read, write: if false; }
    match /enterpriseSafetyLocationTimelineV3/{uid}/{document=**} { allow read, write: if false; }


    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

---

## `security/staging/storage.rules`

```text
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    function eligibleLife(profile) {
      // Client media must stop being readable/writable after death, deletion,
      // suspension or revocation, regardless of a still-valid Auth token.
      return (!('isAlive' in profile) || !(profile.isAlive in [false, 'No', 'no', 'false', 'Deceased', 'deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ']))
        && (!('isDeceased' in profile) || profile.isDeceased != true)
        && (!('deleted' in profile) || profile.deleted != true)
        && (!('isDeleted' in profile) || profile.isDeleted != true)
        && (!('lifeStatus' in profile) || !(profile.lifeStatus in ['deceased', 'Deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ']))
        && (!('status' in profile) || !(profile.status in ['deceased', 'Deceased', 'DECEASED', 'dead', 'expired', 'મૃત', 'અવસાન પામેલ']))
        && (!('deathDate' in profile) || profile.deathDate == '' || profile.deathDate == null)
        && (!('dateOfDeath' in profile) || profile.dateOfDeath == '' || profile.dateOfDeath == null)
        && (!('deceasedAt' in profile) || profile.deceasedAt == null)
        && (!('deathRecordedAt' in profile) || profile.deathRecordedAt == null);
    }

    function activeOwner(uid) {
      return request.auth != null && request.auth.uid == uid
        && firestore.exists(/databases/(default)/documents/users/$(uid))
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.accountStatus == 'active'
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.accountActivated == true
        && firestore.get(/databases/(default)/documents/users/$(uid)).data.phoneOwnershipVerified == true
        && eligibleLife(firestore.get(/databases/(default)/documents/users/$(uid)).data)
        // A member whose activation was revoked must lose media access, too.
        // Older records may omit these optional flags, so first check presence.
        && (!('suspended' in firestore.get(/databases/(default)/documents/users/$(uid)).data)
            || firestore.get(/databases/(default)/documents/users/$(uid)).data.suspended != true)
        && (!('disabled' in firestore.get(/databases/(default)/documents/users/$(uid)).data)
            || firestore.get(/databases/(default)/documents/users/$(uid)).data.disabled != true)
        && (('phone_number' in request.auth.token && request.auth.token.phone_number == '+91' +
              firestore.get(/databases/(default)/documents/users/$(uid)).data.mobile)
          || ('email' in request.auth.token && request.auth.token.email ==
              firestore.get(/databases/(default)/documents/users/$(uid)).data.memberId +
              '@kutchmuslim.com'));
    }

    function jpegUnder(maxBytes) {
      return request.resource != null && request.resource.size <= maxBytes
        && request.resource.contentType == 'image/jpeg';
    }
    function pdfUnder(maxBytes) {
      return request.resource != null && request.resource.size <= maxBytes
        && request.resource.contentType == 'application/pdf';
    }

    match /member_profile_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name == 'profile.jpg';
      allow create, update: if activeOwner(uid) && name == 'profile.jpg'
        && jpegUnder(6 * 1024 * 1024);
      allow delete: if activeOwner(uid) && name == 'profile.jpg';
    }

    match /specialized_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name.matches('photo_[A-Za-z0-9_-]+\\.jpg');
      // Attachments are immutable: the server verifies metadata before saving
      // a pointer. Replacing an object after verification must not be possible.
      allow create: if activeOwner(uid)
        && name.matches('photo_[A-Za-z0-9_-]+\\.jpg')
        && jpegUnder(6 * 1024 * 1024);
      allow update: if false;
      allow delete: if activeOwner(uid) && name.matches('photo_[A-Za-z0-9_-]+\\.jpg');
    }

    match /specialized_profiles/{uid}/career/{name} {
      allow read: if activeOwner(uid) && name.matches('resume_[A-Za-z0-9_-]+\\.pdf');
      // New CV replacement generates a new UUID path. Existing bytes cannot
      // be modified after a callable verifies the original file's metadata.
      allow create: if activeOwner(uid)
        && name.matches('resume_[A-Za-z0-9_-]+\\.pdf')
        && pdfUnder(5 * 1024 * 1024);
      allow update: if false;
      allow delete: if activeOwner(uid) && name.matches('resume_[A-Za-z0-9_-]+\\.pdf');
    }

    // Submission photos are readable only by their active owner. Approval and
    // public publishing require a separately moderated server workflow.
    match /community_publication_photos/{uid}/{name} {
      allow read: if activeOwner(uid) && name.matches('draft_[A-Za-z0-9_-]{1,128}\\.jpg');
      allow create, update: if activeOwner(uid)
        && name.matches('draft_[A-Za-z0-9_-]{1,128}\\.jpg')
        && jpegUnder(3 * 1024 * 1024);
      allow delete: if activeOwner(uid);
    }

    // In particular: census-intake-private/* can be written only via Admin SDK.
    // No Storage download token is created by the census intake callable.
    match /{allPaths=**} { allow read, write: if false; }
  }
}
```

---

## `tools/app_wide_lifecycle_contract.test.cjs`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {readFileSync} = require("node:fs");
const {resolve} = require("node:path");
const root=resolve(__dirname,"..");
const read=(path)=>readFileSync(resolve(root,path),"utf8");

const policyFiles=[
  "community_statistics_policy.js", "member_privacy_policy.js", "member_directory_policy.js",
  "member_sign_in_policy.js", "member_activation_policy.js", "census_member_activation_policy.js",
  "password_recovery_policy.js", "public_listing_policy.js", "leadership_publication_policy.js",
  "specialized_projection.js", "specialized_contact_policy.js", "specialized_write_policy.js",
  "admin_step_up_policy.js", "polls_policy.js"
];

test("critical modules share exactly one canonical active-person lifecycle rule",()=>{
  for (const filename of policyFiles) {
    const code=read(`functions/${filename}`);
    assert.match(code,/require\("\.\/member_lifecycle_policy"\)/,filename);
    assert.match(code,/isUsableMemberAccount\(/,filename);
  }
});

test("member and leadership lookup reverify live Auth state before disclosure",()=>{
  const code=read("functions/member_directory.js");
  assert.match(code,/auth\.getUser\(targetUid\)/);
  assert.match(code,/activeRequester\(targetUid, target\.data\(\), targetAuth\)/);
  assert.match(code,/auth\.getUser\(memberUid\)/);
  assert.match(code,/activeRequester\(memberUid, owner\.data\(\), ownerAuth\)/);
});

test("public blood and professional discovery verifies live Auth separately from stale projections",()=>{
  const code=read("functions/public_listings.js");
  assert.match(code,/auth\.getUsers\(/);
  assert.match(code,/activePrivacyOwner\(ownerUid, current, byUid\.get\(ownerUid\)\)/);
  assert.match(code,/new Set\(\["blood", "doctor", "lawyer", "legal"\]\)/);
});

test("career and matrimonial discovery also verify owner Auth account",()=>{
  const code=read("functions/specialized_directory.js");
  assert.match(code,/getAuth\(\)\.getUsers\(/);
  assert.match(code,/eligibleSpecializedViewer\(row\.ownerUid, owner, identityByUid\.get\(row\.ownerUid\)\)/);
});

test("leadership reviewers need fresh member profile checks on submit, approve, and revoke",()=>{
  const code=read("functions/leadership_publication.js");
  assert.equal((code.match(/activePrivacyOwner\(/g)||[]).length,3);
});

test("historical family records remain separate from the deceased member active-access gate",()=>{
  const code=read("functions/family_tree_policy.js");
  assert.match(code,/function familyProjection\(/);
  assert.doesNotMatch(code,/isUsableMemberAccount\(/);
});


test("inactive/deceased administrators can be revoked but never newly granted authority",()=>{
  const code=read("functions/admin_roles.js");
  assert.match(code,/findTarget\(input\.targetMemberId, input\.kind === "revoke"\)/);
  assert.match(code,/input\.kind === "grant" &&\s*!activePrivacyOwner\(target\.uid/);
  assert.match(code,/Target authority changed|target role or scope has changed/i);
});

test("direct Firestore and Storage access also fail closed after a recorded death",()=>{
  const fs=read("security/staging/firestore.rules");
  const storage=read("security/staging/storage.rules");
  for (const key of ["isAlive", "isDeceased", "deathDate", "dateOfDeath", "deceasedAt", "deathRecordedAt", "deleted", "isDeleted"]) {
    assert.ok(fs.includes(`profile.get('${key}'`),`Firestore ${key}`);
    assert.ok(storage.includes(`'${key}' in profile`),`Storage ${key}`);
  }
  assert.match(fs,/activeOwner\(uid\)/);
  assert.match(storage,/eligibleLife\(firestore.get/);
});
```

---

