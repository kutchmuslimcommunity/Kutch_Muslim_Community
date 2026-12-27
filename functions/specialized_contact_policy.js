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
