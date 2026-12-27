'use strict';
// Guardrails for the functional correction, not a device or performance test.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const root='app/src/main/java/com/kutchmuslim/enterprise/';
const read=p=>fs.readFileSync(root+p,'utf8');
test('authorization is independent of the statistics snapshot',()=>{
  const nav=read('app/navigation/KmcNavigation.kt');
  assert.match(nav,/leaseStore\.hasGrant\(uid\) to cached\?\.takeIf/);
  assert.match(nav,/cachedAccess = saved.first[\s\S]*?cachedNumbers = if \(cachedAccess\) saved.second else null/);
  assert.match(nav,/if \(localAllowed && localUid != null\) \{/);
  assert.doesNotMatch(nav,/localAllowed && localUid != null &&/);
  assert.match(nav,/accountGeneration == generation/);
});
test('cached institution reads bypass connectivity, live memory, and server access',()=>{
  const repo=read('features/religious/InstitutionDirectoryRepository.kt');
  const start=repo.indexOf('suspend fun sync('), end=repo.indexOf('val requestedAt',start);
  const local=repo.slice(start,end);
  assert.match(local,/if \(cachedReadOnly\) \{[\s\S]*?cache.rows\(category\)[\s\S]*?if \(current\(\)\) emit[\s\S]*?return/);
  assert.doesNotMatch(local,/connected\(|InstitutionDirectoryMemory|InstitutionDirectoryFirebase/);
  const totals=repo.slice(repo.indexOf('suspend fun totals('));
  assert.match(totals,/if \(cachedReadOnly\) \{[\s\S]*?cache.totals\(\)[\s\S]*?return[\s\S]*?connected\(\)/);
});
test('complete online institution results are persisted before final delivery and storage failure is surfaced',()=>{
  const repo=read('features/religious/InstitutionDirectoryRepository.kt');
  assert.match(repo,/val persisted = cache.saveRows\(category, complete\)[\s\S]*?if \(!current\(\)\) return[\s\S]*?emit\(InstitutionSnapshot\(complete, loading = false, complete = true,[\s\S]*?INSTITUTION_CACHE_WRITE/);
  assert.match(repo,/val persisted = cache.saveTotals\(counts\)[\s\S]*?emit\(counts, !persisted, false\)/);
  const cache=read('features/religious/InstitutionDirectoryCache.kt');
  assert.match(cache,/val safe = publicJson\(rawRecord\)/);
  assert.match(cache,/f.finishWrite\(stream\)[\s\S]*?true[\s\S]*?catch \(e: CancellationException\) \{ throw e \}/);
  assert.match(read('features/home/HomeOfflineCache.kt'),/\.putString\(statsKey\(uid, filters\), serialized\)\.commit\(\)/);
});
test('read-only institution UI does not enable editor, directions, or contact action',()=>{
  const screen=read('features/religious/KmcReligiousScreen.kt');
  const detail=read('features/religious/InstitutionDetailUi.kt');
  const ui=read('features/religious/ReligiousUi.kt');
  assert.match(screen,/if \(editorOpen && !cachedReadOnly\)/);
  assert.match(screen,/if \(!stillAllowed\(\) \|\| cachedReadOnly\) return/);
  assert.match(screen,/cachedReadOnly = cachedReadOnly/);
  assert.match(detail,/val canEdit = !readOnly &&/);
  assert.match(detail,/if \(!readOnly\) PhoneDial/);
  assert.match(ui,/if \(!readOnly\) ExtendedFloatingActionButton/);
});
