"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {
  parseSpecializedDirectoryRequest, eligibleSpecializedViewer, publicDirectoryEntry
} = require("./specialized_directory_policy");
const uid = "verified-user-123";
const member = { memberId: "12345678", mobile: "9876543210", dob: "15/02/1992",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const auth = { uid, disabled: false, email: "12345678@kutchmuslim.com", phoneNumber: "+919876543210" };
const now = new Date("2026-11-14T10:00:00Z");

test("Pass 12: validates pagination without coercion or unknown parameters", () => {
  assert.deepEqual(parseSpecializedDirectoryRequest({ type: "career" }), { type: "career", limit: 15, cursor: "" });
  assert.deepEqual(parseSpecializedDirectoryRequest({ type: "matrimonial", limit: 25, cursor: "matrimonial_verified-user-123" }),
    { type: "matrimonial", limit: 25, cursor: "matrimonial_verified-user-123" });
  for (const raw of [
    { type: "matrimonial", limit: 1000 }, { type: "career", limit: "15" },
    { type: "career", limit: -1 }, { type: "career", cursor: "matrimonial_verified-user-123" },
    { type: "career", cursor: { value: "career_abc" } }, { type: "career", admin: true },
    { type: "other" }, null, [], { type: "matrimonial", cursor: "matrimonial_bad/uid" }
  ]) assert.equal(parseSpecializedDirectoryRequest(raw), null, JSON.stringify(raw));
});

test("Pass 12: only activated, currently linked adults may view", () => {
  assert.equal(eligibleSpecializedViewer(uid, member, auth, now), true);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, dob: "01/01/2012" }, auth, now), false);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, accountActivated: false }, auth, now), false);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, phoneOwnershipVerified: false }, auth, now), false);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, suspended: true }, auth, now), false);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, mobile: "9999999999" }, auth, now), false);
  assert.equal(eligibleSpecializedViewer(uid, member, { ...auth, disabled: true }, now), false);
  assert.equal(eligibleSpecializedViewer(uid, member, { ...auth, uid: "other-user-123" }, now), false);
  assert.equal(eligibleSpecializedViewer(uid, { ...member, isAlive: "No" }, auth, now), false);
});

test("Pass 12: directory response never leaks private or future fields", () => {
  const record = {
    uid, type: "matrimonial", memberId: "12345678", name: "Member", age: 30,
    photosConsented: true, maritalStatus: "Single", verified: true,
    mobile: "9876543210", dob: "15/02/1992", cvUrl: "private/file.pdf",
    photoUrls: ["private/photo.jpg"], childrenDetails: [{ age: "2" }], token: "secret"
  };
  const safe = publicDirectoryEntry("matrimonial", record);
  assert.deepEqual(Object.keys(safe).sort(), ["uid", "type", "memberId", "name", "age", "photosConsented", "maritalStatus", "verified"].sort());
  assert.equal(safe.verified, false);
  assert.equal(safe.photosConsented, true);
  assert.equal(publicDirectoryEntry("career", record), null);
  assert.equal(publicDirectoryEntry("matrimonial", { ...record, uid: "a/b" }), null);
  assert.equal(publicDirectoryEntry("matrimonial", { ...record, memberId: "bad" }), null);
});

test("Pass 12: projection cannot advertise bogus numeric age or private salary", () => {
  const row = { uid, type: "career", memberId: "12345678", name: "Member",
    jobTitle: "Teacher", currentSalary: "secret", cvUrl: "private/resume.pdf" };
  assert.deepEqual(publicDirectoryEntry("career", row), {
    uid, memberId: "12345678", name: "Member", type: "career", verified: false,
    jobTitle: "Teacher"
  });
});

test("Pass 12: textual verification flag and underage age are never echoed", () => {
  const safe = publicDirectoryEntry("matrimonial", {
    uid, memberId: "12345678", type: "matrimonial", name: "Member",
    verified: "true", photosConsented: "Yes", age: "15"
  });
  assert.equal(safe.verified, false);
  assert.equal(safe.photosConsented, false);
  assert.equal(Object.hasOwn(safe, "age"), false);
});
