'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '..');
const tests = path.join(root, 'security', 'staging', 'tests');
const config = require(path.join(tests, 'emulator_config.cjs'));
const firebase = JSON.parse(fs.readFileSync(path.join(root, 'firebase.staging.json'), 'utf8'));
const pkg = JSON.parse(fs.readFileSync(path.join(tests, 'package.json'), 'utf8'));

test('the two staging suites use the same isolated Firebase emulator project', () => {
  assert.ok(config.PROJECT_ID.startsWith('demo-'));
  assert.equal(config.BUCKET, `gs://${config.PROJECT_ID}.appspot.com`);
  for (const source of ['firestore.rules.test.cjs','storage.rules.test.cjs']) {
    assert.match(fs.readFileSync(path.join(tests, source), 'utf8'), /emulator_config\.cjs/);
  }
  assert.ok(pkg.scripts['test:emulator'].includes(`--project ${config.PROJECT_ID}`));
});

test('both emulator test suites run sequentially to avoid resetting each other', () => {
  assert.match(pkg.scripts['test:emulator'], /--test-concurrency=1/);
});

test('emulator tests and config share the same ports', () => {
  assert.equal(firebase.emulators.firestore.port, config.FIRESTORE_PORT);
  assert.equal(firebase.emulators.storage.port, config.STORAGE_PORT);
  assert.equal(firebase.emulators.firestore.host, config.FIRESTORE_HOST);
});

test('staging rule test command cannot deploy any resources', () => {
  assert.ok(!firebase.functions);
  assert.doesNotMatch(pkg.scripts['test:emulator'], /\bdeploy\b/);
});
