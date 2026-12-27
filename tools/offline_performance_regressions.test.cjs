// Source-level guardrails; not a substitute for Android instrumentation tests.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
const loader = read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt');
const paged = read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/PagedData.kt');
const dao = read('core/database/src/main/java/com/kutchmuslim/enterprise/core/database/DirectoryPageDao.kt');

test('duplicate directory requests share one remote callable for the same user and arguments', () => {
  assert.match(loader, /DirectoryNetworkReads\.read\(uid, callable, args/);
  assert.match(loader, /private suspend fun fetchOnce\(/);
  const transport = read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/DirectoryNetworkReads.kt');
  assert.match(transport, /flights\.read\(Key\(Viewer\(user\), uid, callable, exact\)/);
  assert.equal((transport.match(/getHttpsCallable\(callable\)\.call\(exact\)/g) || []).length, 1);
});

test('authorization denial invalidates the stored page and never falls back to stale data', () => {
  assert.match(dao, /suspend fun delete\(key: String\)/);
  assert.match(loader, /if \(permissionDenied\(failure\)\)/);
  assert.match(loader, /if \(allowed\) runCatching \{ invalidate\(uid, callable, args\) \}/);
  assert.match(loader, /throw failure \/\/ Denied permission is not a network outage/);
});

test('Firestore pages keep a server request in flight after a provisional cache hit', () => {
  assert.match(paged, /if \(inFlight \|\| !more\) return/);
  assert.match(paged, /if \(!cached\) inFlight = false/);
  assert.match(paged, /if \(request == generation && !serverCompleted/);
});

test('network reconciliation replaces the provisional page instead of appending stale entries', () => {
  assert.match(paged, /val baseRows = if \(pageStart == null\) emptyList\(\) else rows\.toList\(\)/);
  assert.match(paged, /rows\.clear\(\)\s*rows\.addAll\(merged\)/);
});

test('street addresses are stored only for public institutions, including nested translations', () => {
  assert.equal((loader.match(/\(name == "address" && callable != "listCommunityInstitutionsV2"\)/g) || []).length, 1);
  assert.equal((loader.match(/\(field == "address" && callable != "listCommunityInstitutionsV2"\)/g) || []).length, 1);
});
