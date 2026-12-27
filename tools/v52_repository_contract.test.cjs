'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/features/';
const room=read(base+'shared/OfflineDirectoryLoader.kt');
const disk=read(base+'religious/InstitutionDirectoryCache.kt');
const repo=read(base+'shared/LocalDirectoryRepository.kt');
const script=read('tools/benchmark_repositories_v52.ps1');
test('Room rechecks persisted identity, original timestamp and account before decoded reuse',()=>{
  assert.ok(room.indexOf('dao.find(cacheKey)')<room.indexOf('localPages.lookup(uid, cacheKey, identity)'));
  assert.ok(room.indexOf('record.refreshedAtMillis <= 0')<room.indexOf('localPages.lookup(uid, cacheKey, identity)'));
  assert.match(room,/PageIdentity\(record.recordsJson, field\)/);
  assert.match(room,/Saved\(mapOf\(field to reused, "cursor" to record.nextCursor\), record.refreshedAtMillis\)/);
  assert.match(room,/record.recordsJson.length <= MAX_DECODED_JSON_CHARS/);
});
test('institution reuse is based on exact disk text and valid snapshot metadata, not timestamps alone',()=>{
  assert.match(disk,/val text = readText\(category\)/);
  assert.match(disk,/f.readFully\(\).toString\(Charsets.UTF_8\).takeIf \{ current\(\) \}/);
  assert.match(disk,/decodedRows.lookup\(uid, category, raw\)/);
  assert.match(disk,/if \(!fresh\(reused.savedAt\) \|\| !current\(\)\) return@runCatching null/);
  assert.match(disk,/savedAt > 0/); assert.doesNotMatch(disk,/MAX_AGE/);
  assert.match(disk,/raw.length <= MAX_DECODED_CHARS && parsed.size <= MAX_DECODED_ROWS/);
  assert.match(disk,/MAX_DECODED_CHARS = 64_000/);
  assert.match(disk,/MAX_DECODED_ROWS = 200/);
});
test('both paths use bounded account-scoped repository with invalidation',()=>{
  assert.match(room,/localPages.accountChanged\(\)/);
  assert.match(disk,/addAuthStateListener \{ decodedRows.accountChanged\(\) \}/);
  assert.match(room,/localPages.remove\(uid, cacheKey\)/);
  assert.match(disk,/decodedRows.remove\(uid, key\); file\(key\).delete\(\)/);
  assert.match(repo,/entries\[key\]\?\.takeIf \{ it.identity == identity \}/);
  assert.match(repo,/if \(entries.size > capacity\) entries.remove\(entries.keys.first\(\)\)/);
});
test('benchmark reports decoded and nonempty reuse separately, without clearing data',()=>{
  assert.match(script,/NonemptyDecodedHits=/);
  assert.match(script,/PersistentReads=/);
  assert.match(script,/ReadP50Ms=/);
  assert.match(script,/TestOffline/);
  assert.match(script,/airplane-mode','disable'/);
  assert.doesNotMatch(script,/pm','clear'|'uninstall'/);
});
