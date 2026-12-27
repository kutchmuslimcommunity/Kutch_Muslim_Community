"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = p => fs.readFileSync(path.join(root, p), "utf8");
const jobs = source("app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobsUi.kt");
const card = source("app/src/main/java/com/kutchmuslim/enterprise/features/jobs/CorporateCandidateCard.kt");
const repo = source("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedDirectoryRepository.kt");
test("Employer contact and call action are always visible in job cards", () => {
  assert.match(jobs, /Employer Contact/);
  assert.match(jobs, /Call Employer/);
  assert.ok(jobs.indexOf('Call Employer') < jobs.indexOf('if (expanded)', jobs.indexOf('private fun VacancyCard')));
});
test("Candidate phone and visible call candidate button use only published directory data", () => {
  assert.match(card, /Call Candidate/);
  assert.match(card, /verifiedDirectoryMobile\(person\.publicDetails\["phone"\]\)/);
  assert.match(card, /Intent\.ACTION_DIAL/);
});
test("Approved directory variants and logging include counts, never contact values", () => {
  assert.match(repo, /"contactNumber", "contactMobile", "publicPhone"/);
  assert.match(repo, /Directory returned \$\{members.size\}/);
  assert.doesNotMatch(repo, /Log\.[a-z]+\([^\n]*publishedPhone/);
});
test("Photo callable is locally exported but requires deployment", () => {
  assert.match(source("functions/index.js"), /exports\.getJobCandidatePhotosV2/);
});
test("XML login error string no longer contains unescaped apostrophe", () => {
  const xml = source("core/localization/src/main/res/values/strings.xml");
  assert.match(xml, /kmc_login_verification_rejected/);
  assert.doesNotMatch(xml, /installation's/);
});
