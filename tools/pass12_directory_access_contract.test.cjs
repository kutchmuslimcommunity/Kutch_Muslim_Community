"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = name => fs.readFileSync(path.resolve(__dirname, "..", name), "utf8");

test("Pass 12: specialized directory requires App Check, verified auth and active adult membership", () => {
  const endpoint = read("functions/specialized_directory.js");
  assert.match(endpoint, /enforceAppCheck:\s*true/);
  assert.match(endpoint, /getAuth\(\)\.getUser\(uid\)/);
  assert.match(endpoint, /eligibleSpecializedViewer\(uid, viewer\.data\(\), authUser\)/);
  const android = read("app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt");
  assert.match(android, /KmcAppCheckFactory\.install\(FirebaseAppCheck\.getInstance\(\)\)/);
});

test("Pass 12: directory pagination rechecks current canonical owner and specialized records", () => {
  const endpoint = read("functions/specialized_directory.js");
  assert.match(endpoint, /db\.getAll\(\.\.\.refs\)/);
  assert.match(endpoint, /publicSpecializedProfile\(owner, specialized, row\.ownerUid, type\)/);
  assert.match(endpoint, /publicDirectoryEntry\(type, freshlyProjected\)/);
  assert.doesNotMatch(endpoint, /members:\s*page\.map\(\(doc\)\s*=>\s*\(\{\s*\.\.\.doc\.data\(\)/);
});

test("Pass 12: projections require activated phone ownership and active account", () => {
  const projection = read("functions/specialized_projection.js");
  assert.match(projection, /user\.accountStatus !== "active"/);
  assert.match(projection, /user\.accountActivated !== true/);
  assert.match(projection, /user\.phoneOwnershipVerified !== true/);
});
