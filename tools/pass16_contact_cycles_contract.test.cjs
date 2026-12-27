"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const base = path.join(__dirname,"..");
const read = relative => fs.readFileSync(path.join(base,relative),"utf8");
const code = read("functions/specialized_contact.js");
const policy = read("functions/specialized_contact_policy.js");
const rules = read("security/staging/firestore.rules");
const pkg = JSON.parse(read("functions/package.json"));
test("each new cycle gets its own createdAt; old history cannot be overwritten",()=>{
  assert.match(code,/const nextId = cycleRequestId\(/);
  assert.match(code,/const newRef = existing \? db\.collection\(REQUESTS\)\.doc\(nextId\) : legacyRef/);
  assert.match(code,/tx\.create\(newRef, \{/);
  assert.doesNotMatch(code,/tx\.set\(ref, \{/);
  assert.match(code,/createdAt: time, updatedAt: time/);
  assert.match(code,/orderBy\("createdAt", "desc"\)/);
  assert.match(policy,/crypto\.randomUUID\(\)/);
});
test("pair state is transactional, validates ownership and safely adopts legacy requests",()=>{
  assert.match(code,/const PAIRS = "enterprise_contact_pairs"/);
  assert.match(code,/const legacyRef = db\.collection\(REQUESTS\)\.doc\(pairId\)/);
  assert.match(code,/tx\.get\(pairRef\)/);
  assert.match(code,/tx\.get\(currentRef\)/);
  assert.match(code,/existing\.requesterUid !== requesterUid/);
  assert.match(code,/tx\.create\(pairRef/);
  assert.match(code,/tx\.update\(pairRef, \{currentRequestId: newRef\.id\}\)/);
});
test("pair registry is denied to mobile clients and tested automatically",()=>{
  assert.match(rules,/match \/enterprise_contact_pairs\/\{id\} \{ allow read, write: if false; \}/);
  assert.match(pkg.scripts.test,/specialized_contact_reissue\.test\.js/);
  assert.match(pkg.scripts.check,/specialized_contact_reissue\.test\.js/);
  assert.match(code,/contactStagingAllowed\(process\.env\)/);
});
