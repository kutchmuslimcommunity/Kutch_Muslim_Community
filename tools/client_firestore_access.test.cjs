'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const {classify, scanCode, runAudit} = require('./audit_client_firestore_access.cjs');

test('private users queries are flagged', () => {
  const x = scanCode('val q = db.collection("users").whereEqualTo("memberId", id)', 'mock.kt');
  assert.equal(x[0].severity, 'BLOCKER');
  assert.equal(x[0].line, 1);
});
test('own user document is marked for manual review rather than guessed safe', () => {
  assert.equal(classify('users', '.document(uid).get()').severity, 'REVIEW');
});
test('owner-scoped specializedProfiles is not misidentified as a top-level collection', () => {
  const code = 'db.collection("users").document(uid).collection("specializedProfiles").document("career").get()';
  const result = scanCode(code, 'profile.kt');
  assert.equal(result[1].severity, 'REVIEW');
});
test('unlisted collections are treated as closed by default', () => {
  assert.equal(classify('job_postings', '.limit(10)').severity, 'BLOCKER');
});
test('approved news reads still need policy review', () => {
  assert.equal(classify('news', '.whereEqualTo("status", "Approved")').severity, 'REVIEW');
});
test('scanner detects calls and line numbers even across newlines', () => {
  const result = scanCode('fun f() {\n db.collection(\n "ambulances"\n )\n}', 'file.kt');
  assert.equal(result.length, 1);
  assert.equal(result[0].line, 2);
});
test('Step 20 migrated known forbidden client collection queries to reviewed callables', () => {
  const report = runAudit();
  assert.equal(report.blockers.length, 0,
    'New features must not reintroduce direct private Firestore collection queries');
  assert.equal(report.status, 'REVIEW_REQUIRED');
  // A green source scanner is not proof that dynamic collection access, rules
  // or deployed Firebase integration are secure; Emulator testing is mandatory.
});

// Step 25: feedback tickets are exclusively accessed through owner-checked callables.
test('feedback tickets block all direct client collection calls', () => {
  assert.equal(classify('feedback_tickets', '.whereEqualTo("userId", uid)').severity, 'BLOCKER');
});
