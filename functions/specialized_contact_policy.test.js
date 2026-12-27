"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, cycleRequestId, safePhotoPath, safeMobile } = require("./specialized_contact_policy");
const now = new Date("2026-11-10T00:00:00Z");
const owner = { memberId: "12345678", name: "Member", dob: "15/02/1995", gender: "Female", maritalStatus: "Single", interestedInMarriage: "Yes", lookingForJob: "Yes", isVerifiedMember: true, accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const applicant = { memberId: "87654321", name: "Applicant", dob: "15/02/1995", gender: "Male",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const match = { status: "published", photoConsent: "Yes", contactVisibility: "After Approval" };
const job = { status: "published", jobTitle: "Engineer", contactVisibility: "After Approval" };
const agreement = { requesterUid: "requester", ownerUid: "owner", type: "matrimonial", status: "approved" };
test("only active adults can make or receive requests", () => {
  assert.equal(adult(owner, now), true);
  assert.equal(adult({ ...owner, dob: "15/02/2012" }, now), false);
  assert.equal(active({ ...owner, suspended: true }), false);
  assert.equal(contactPermitted("career", owner, job, applicant, "owner", now), true);
  assert.equal(contactPermitted("career", { ...owner, suspended: true }, job, applicant, "owner", now), false);
});
test("private and unpublished profiles cannot receive requests", () => {
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Private" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, status: "draft" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("matrimonial", { ...owner, interestedInMarriage: "No" }, match, applicant, "owner", now), false);
});
test("verified-member restriction is enforced", () => {
  assert.equal(verified(applicant), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, { ...applicant, verificationStatus: "verified" }, "owner", now), true);
});
test("approved photos require live consent, publication, and matching parties", () => {
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", agreement, now), true);
  assert.equal(approvedPhotoAccess(owner, { ...match, photoConsent: "No" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, { ...match, status: "hidden" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "other", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", { ...agreement, status: "revoked" }, now), false);
});
test("request IDs are deterministic, not guessable contact details", () => {
  assert.equal(requestId("career", "requester", "owner"), requestId("career", "requester", "owner"));
  assert.notEqual(requestId("career", "requester", "owner"), requestId("matrimonial", "requester", "owner"));
});
test("only owner-scoped image paths and valid contact numbers pass", () => {
  assert.equal(safePhotoPath("owner", "specialized_photos/owner/photo_a1234.jpg"), true);
  assert.equal(safePhotoPath("owner", "specialized_photos/other/photo_a1234.jpg"), false);
  assert.equal(safePhotoPath("owner", "https://example.com/private.jpg"), false);
  assert.equal(safeMobile("1234567890"), "1234567890");
  assert.equal(safeMobile("+91 12345"), "");
});

const ownerUid = "ownerAccount123";
const requesterUid = "requesterAccount123";
const activeOwner = { ...owner, mobile: "9876543210" };
const activeRequester = { ...applicant, mobile: "9123456780" };
const ownerAuth = { uid: ownerUid, disabled: false,
  email: "12345678@kutchmuslim.com", phoneNumber: "+919876543210" };
const requesterAuth = { uid: requesterUid, disabled: false,
  email: "87654321@kutchmuslim.com", phoneNumber: "+919123456780" };
const grant = { status: "approved", type: "career", ownerUid,
  requesterUid, approvedMobile: activeOwner.mobile };
const phone = (record = grant, ownerData = activeOwner, auth = ownerAuth,
  special = job, requesting = activeRequester, requestAuth = requesterAuth) =>
  approvedContactNumber(record, ownerUid, ownerData, auth, special,
    requesterUid, requesting, requestAuth, now);

test("contact feature is enabled only in named non-production staging", () => {
  const env = { GCLOUD_PROJECT: "kmc-test-stage", KMC_ENABLE_SPECIALIZED_CONTACT_V2: "true",
    KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "kmc-test-stage" };
  assert.equal(contactStagingAllowed(env), true);
  assert.equal(contactStagingAllowed({ ...env, GCLOUD_PROJECT: "kutchmuslimcommunity-12f45" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_ENABLE_SPECIALIZED_CONTACT_V2: "false" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "other" }), false);
  assert.equal(contactStagingAllowed({}), false);
});
test("contacts require current Auth linkage and activated membership", () => {
  assert.equal(eligibleContactActor(ownerUid, activeOwner, ownerAuth, now), true);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, disabled: true }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, phoneNumber: "+918888888888" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, email: "wrong@email.com" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountActivated: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, phoneOwnershipVerified: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountStatus: "suspended" }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, dob: "01/01/2015" }, ownerAuth, now), false);
});
test("approved contact is live and unavailable after revocation", () => {
  assert.equal(phone(), "9876543210");
  for (const status of ["revoked", "declined", "withdrawn", "pending"]) {
    assert.equal(phone({ ...grant, status }), "");
  }
  assert.equal(phone({ ...grant, ownerUid: requesterUid }), "");
  assert.equal(phone({ ...grant, requesterUid: ownerUid }), "");
  assert.equal(phone({ ...grant, approvedMobile: "" }), "");
});
test("approved contact disappears after phone, identity, consent or publication change", () => {
  assert.equal(phone(grant, { ...activeOwner, mobile: "9999999999" }), "");
  assert.equal(phone(grant, activeOwner, { ...ownerAuth, phoneNumber: "+919999999999" }), "");
  assert.equal(phone(grant, { ...activeOwner, accountStatus: "inactive" }), "");
  assert.equal(phone(grant, { ...activeOwner, phoneOwnershipVerified: false }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, contactVisibility: "Private" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, status: "draft" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, { ...activeRequester, suspended: true }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, activeRequester,
    { ...requesterAuth, disabled: true }), "");
});
test("contact policy rejects census-only and unverified adult callers", () => {
  assert.equal(adult({ ...applicant, accountActivated: false }, now), false);
  assert.equal(adult({ ...applicant, phoneOwnershipVerified: false }, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountActivated: false }, ownerUid, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountStatus: "inactive" }, ownerUid, now), false);
});

test("new request cycles use fresh opaque IDs in the same allowlisted format", () => {
  const first = cycleRequestId("career", "requester", "owner");
  const second = cycleRequestId("career", "requester", "owner");
  assert.match(first, /^career_[a-f0-9]{64}$/);
  assert.notEqual(first, second);
  assert.notEqual(first, requestId("career", "requester", "owner"));
  assert.throws(() => cycleRequestId("other", "requester", "owner"));
});
