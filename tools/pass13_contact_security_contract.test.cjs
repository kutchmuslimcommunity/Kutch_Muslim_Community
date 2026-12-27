"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const server = read("functions/specialized_contact.js");
const policy = read("functions/specialized_contact_policy.js");
const rules = read("security/staging/firestore.rules");
const ui = read("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactUi.kt");
const index = read("functions/index.js");

test("all four private contact functions require App Check", () => {
  assert.match(server, /enforceAppCheck:\s*true/);
  assert.doesNotMatch(server, /enforceAppCheck:\s*false/);
  for (const name of ["requestEnterpriseContact", "respondEnterpriseContact",
    "listEnterpriseContactRequests", "getEnterpriseApprovedMatrimonialPhotos"]) {
    assert.match(server, new RegExp(`exports\\.${name} = onCall\\(SETTINGS,`));
    assert.match(index, /require\("\.\/specialized_contact"\)/);
  }
});
test("private contact functions have explicit staging production lockout", () => {
  assert.match(server, /contactStagingAllowed\(process\.env\)/);
  assert.match(policy, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy, /KMC_ENABLE_SPECIALIZED_CONTACT_V2/);
  assert.match(policy, /KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID/);
});
test("Firestore rules explicitly deny actual contact and quota collections", () => {
  assert.match(server, /const REQUESTS = "enterprise_contact_requests"/);
  assert.match(server, /const RATE = "enterprise_contact_request_limits"/);
  assert.match(rules, /match \/enterprise_contact_requests\/\{id\} \{ allow read, write: if false; \}/);
  assert.match(rules, /match \/enterprise_contact_request_limits\/\{id\} \{ allow read, write: if false; \}/);
});
test("all contact entry points check current member and Auth identity", () => {
  assert.match(server, /requireActor\(requesterUid, requester, requesterAuth\)/);
  assert.match(server, /requireActor\(ownerUid, owner, ownerAuth/);
  assert.match(server, /requireActor\(uid, self, selfAuth\)/);
  assert.match(server, /approvedContactNumber\(/);
  assert.match(policy, /eligibleSpecializedViewer\(uid, member, authUser, now\)/);
});
test("outgoing phone cannot be returned from stored request without live consent", () => {
  assert.match(server, /const mobile = outgoing && live \? approvedContactNumber/);
  assert.match(policy, /request\.approvedMobile === current/);
  assert.match(policy, /contactPermitted\(request\.type/);
  assert.doesNotMatch(server, /mobile = safeMobile\(r\.approvedMobile\)/);
});
test("photo tokens require renewed permission and expire after one minute", () => {
  assert.match(server, /approvedContactNumber\(req, ownerUid/);
  assert.match(server, /expires: Date\.now\(\) \+ 60 \* 1000/);
  assert.match(server, /expiresInSeconds: 60/);
  assert.match(ui, /Access expires after one minute/);
});

test("pending and approved grants are revoked on account deletion and sensitive changes", () => {
  assert.match(server, /exports\.onEnterpriseContactMemberChanged = onDocumentWritten/);
  assert.match(server, /exports\.onEnterpriseContactProfileChanged = onDocumentWritten/);
  assert.match(server, /revokeOutstandingOwnerContacts\(event\.params\.uid/);
  assert.match(server, /status: "revoked", approvedMobile: ""/);
  assert.match(server, /\.where\("status", "in", \["pending", "approved"\]\)/);
  assert.match(server, /if \(!after \|\| sensitive\.some\(key => before\[key\] !== after\[key\]\)\)/);
  assert.match(server, /const sensitive = \["mobile", "accountStatus", "accountActivated"/);
  assert.match(server, /const sensitive = \["contactVisibility", "status", "photoConsent"\]/);
  const indexes = JSON.parse(read("security/staging/firestore.indexes.json"));
  for (const fields of ["ownerUid,status", "ownerUid,type,status"]) {
    assert.ok(indexes.indexes.some(idx => idx.collectionGroup === "enterprise_contact_requests" &&
      idx.fields.map(f => f.fieldPath).join(",") === fields));
  }
});
