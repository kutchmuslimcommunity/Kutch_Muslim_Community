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
