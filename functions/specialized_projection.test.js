"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { publicSpecializedProfile, ageFromDob } = require("./specialized_projection");
const date = new Date("2026-11-10T00:00:00Z");
const user = { memberId: "12345678", name: "Test", surname: "Member",
  dob: "10/11/1996", gender: "Female", maritalStatus: "Single",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true,
  taluka: "Bhuj", lookingForJob: "Yes", interestedInMarriage: "Yes",
  mobile: "9999999999", fatherMobile: "1111111111", monthlyIncome: "Private" };
const career = { status: "published", jobTitle: "Engineer", cvUrl: "specialized_profiles/uid/cv.pdf", currentSalary: "99999" };
const marriage = { status: "published", photoConsent: "Yes", photoUrls: ["private/1.jpg"], childrenDetails: [{age: 2}] };
test("valid age and invalid calendar dates", () => {
  assert.equal(ageFromDob(user.dob, date), 30);
  assert.equal(ageFromDob("31/02/1996", date), null);
});
test("career projection requires opt-in and publication", () => {
  assert.ok(publicSpecializedProfile(user, career, "uid", "career", date));
  assert.equal(publicSpecializedProfile({ ...user, lookingForJob: "No" }, career, "uid", "career", date), null);
  assert.equal(publicSpecializedProfile(user, { ...career, status: "draft" }, "uid", "career", date), null);
});
test("career projection never leaks private details", () => {
  const publicRecord = publicSpecializedProfile(user, career, "uid", "career", date);
  for (const key of ["cvUrl", "currentSalary", "mobile", "fatherMobile", "monthlyIncome", "dob"]) {
    assert.equal(Object.hasOwn(publicRecord, key), false, key);
  }
});
test("matrimonial respects opt-in, consent and marital conditions", () => {
  assert.ok(publicSpecializedProfile(user, marriage, "uid", "matrimonial", date));
  assert.equal(publicSpecializedProfile(user, { ...marriage, photoConsent: "" }, "uid", "matrimonial", date), null);
  assert.equal(publicSpecializedProfile({ ...user, maritalStatus: "Married" }, marriage, "uid", "matrimonial", date), null);
  assert.equal(publicSpecializedProfile({ ...user, interestedInMarriage: "No" }, marriage, "uid", "matrimonial", date), null);
});
test("matrimonial excludes private images and family details", () => {
  const publicRecord = publicSpecializedProfile(user, marriage, "uid", "matrimonial", date);
  for (const key of ["photoUrls", "mobile", "fatherMobile", "childrenDetails", "dob", "monthlyIncome"]) {
    assert.equal(Object.hasOwn(publicRecord, key), false, key);
  }
});
test("underage and suspended users never appear", () => {
  const child = { ...user, dob: "10/11/2010" };
  assert.equal(publicSpecializedProfile(child, marriage, "uid", "matrimonial", date), null);
  assert.equal(publicSpecializedProfile({ ...user, suspended: true }, career, "uid", "career", date), null);
  assert.equal(publicSpecializedProfile({ ...user, isAlive: "No" }, career, "uid", "career", date), null);
});

test("Pass 12: census-only or revoked activation removes both directory projections", () => {
  for (const property of ["accountActivated", "phoneOwnershipVerified"]) {
    for (const value of [false, undefined]) {
      const changed = { ...user, [property]: value };
      assert.equal(publicSpecializedProfile(changed, career, "uid", "career", date), null);
      assert.equal(publicSpecializedProfile(changed, marriage, "uid", "matrimonial", date), null);
    }
  }
  assert.equal(publicSpecializedProfile({ ...user, accountStatus: "inactive" }, career, "uid", "career", date), null);
});
