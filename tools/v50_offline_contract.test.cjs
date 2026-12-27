'use strict';
// Source-level guardrails; device results still required.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const loader=read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt');
const repo=read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/LocalDirectoryRepository.kt');
const cache=read('app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionDirectoryCache.kt');
const perf=read('app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflinePerf.kt');
const script=read('tools/benchmark_offline_v50.ps1');
test('decoded cache is bounded, consults Room and preserves original snapshot metadata',()=>{
 assert.match(loader,/LocalDirectoryRepository<PageIdentity, List<Map<String, Any\?>>>\(4\)/);
 assert.match(loader,/MAX_DECODED_JSON_CHARS = 64_000/);
 assert.ok(loader.indexOf('.find(cacheKey)')<loader.indexOf('localPages.lookup(uid, cacheKey, identity)'));
 assert.ok(loader.indexOf('record.refreshedAtMillis <= 0')<loader.indexOf('localPages.lookup(uid, cacheKey, identity)'));
 assert.match(loader,/Saved\(mapOf\(field to rows, "cursor" to record.nextCursor\), record.refreshedAtMillis\)/);
 assert.doesNotMatch(loader,/MAX_OFFLINE_AGE_MS|purgeBefore\(/);
 assert.match(loader,/FRESH_MS = 15L \* 60 \* 1000/);
});
test('decoded page cache remains account scoped and denied pages are invalidated',()=>{
 assert.match(repo,/if \(viewer != active\) \{[\s\S]*?entries.clear\(\)[\s\S]*?viewer = active/);
 assert.match(repo,/if \(uid.isBlank\(\) \|\| active != uid\) return null/);
 assert.match(repo,/if \(uid.isBlank\(\) \|\| active != uid\) return\n/);
 assert.match(loader,/localPages.remove\(uid, cacheKey\)/);
 assert.match(loader,/directoryPageDao\(\).delete\(cacheKey\)/);
 assert.match(loader,/\.getOrNull\(\)\?\.takeIf \{ current\(uid\) \}/);
});
test('hash conversion retains byte-for-byte lowercase two digit SHA-256 representation',()=>{
 const crypto=require('node:crypto');
 const hex='0123456789abcdef';
 for(const text of ['public-v2:account:endpoint:limit=20','public-v2:અક્ષર','']) {
  const b=crypto.createHash('sha256').update(text).digest();
  const equivalent=Array.from(b,v=>hex[v>>>4]+hex[v&15]).join('');
  assert.equal(equivalent,b.toString('hex'));
 }
 assert.match(loader,/byte.toInt\(\) and 0xff/);
 assert.match(loader,/append\(hex\[value ushr 4\]\); append\(hex\[value and 15\]\)/);
});
test('institution reads and totals decoding use IO without age expiration',()=>{
 assert.match(cache,/suspend fun rows\(category: String\): List<PublicRecord>\? = withContext\(Dispatchers.IO\)/);
 assert.match(cache,/suspend fun totals\(\): List<Long>\? = withContext\(Dispatchers.IO\)/);
 assert.match(cache,/savedAt > 0/); assert.doesNotMatch(cache,/MAX_AGE/);
 assert.match(cache,/MAX_BYTES = 12 \* 1024 \* 1024/);
 assert.match(cache,/entries.length\(\) <= 20000/);
});
test('telemetry excludes identity/records and silent prefetch is not counted as emission',()=>{
 assert.match(perf,/callable !in endpoints/);
 assert.match(perf,/it in kinds/);
 assert.match(perf,/cache_read=\$label source=\$source elapsed_ms=\$elapsedMs rows=\$rows/);
 assert.match(loader,/reportCacheEmission = false, onSuccess = \{\}/);
 assert.match(loader,/if \(reportCacheEmission\) OfflinePerf.emit/);
});
test('test script uses opt-in offline toggle, restoration and preserves app data',()=>{
 assert.match(script,/\[switch\]\$TestOffline/);
 assert.match(script,/finally \{\s*if \(\$radioChanged\)/);
 assert.match(script,/airplane-mode','disable'/);
 assert.match(script,/install','-r'/);
 assert.doesNotMatch(script,/pm','clear'|'uninstall'/);
 assert.match(script,/CACHE_ROWS_EMITTED/);
});
