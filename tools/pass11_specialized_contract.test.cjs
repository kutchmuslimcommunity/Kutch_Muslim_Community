"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const read = name => fs.readFileSync(path.resolve(__dirname, "..", name), "utf8");

test("Career owner drafts are accepted locally without bypassing server publication eligibility", () => {
  const form = read("app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRules.kt");
  const policy = read("functions/profile_save_policy.js");
  const endpoint = read("functions/profile_save.js");
  assert.match(form, /Missing records are allowed in an owner-only draft/);
  assert.match(policy, /employmentDraftValid\(out\)/);
  assert.match(policy, /workExperienceMonths\(values\.employmentRecords, now\) === null/);
  assert.match(endpoint, /careerPublicationEligible\(/);
  assert.match(endpoint, /value\.status = careerPublicationEligible[\s\S]*?"published" : "hidden"/);
});

test("Matrimonial publication remains a separate authorized operation", () => {
  const endpoint = read("functions/specialized_writes.js");
  const policy = read("functions/specialized_write_policy.js");
  assert.match(endpoint, /enforceAppCheck:\s*true/);
  assert.match(endpoint, /if \(parsed\.publish && !canPublishMatrimonial\(member, previous\)\)/);
  assert.match(policy, /validMatrimonialPublicationDetails\(profile, special\)/);
  assert.match(policy, /children\.length > 20/);
  assert.match(policy, /contactVisibility/);
});

test("Private specialized edits cannot be enabled in live Firebase", () => {
  const save = read("functions/profile_save_policy.js");
  const writes = read("functions/specialized_write_policy.js");
  const endpoint = read("functions/profile_save.js");
  assert.match(save, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(writes, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(endpoint, /enforceAppCheck:\s*true/);
});
