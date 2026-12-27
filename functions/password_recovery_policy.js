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
