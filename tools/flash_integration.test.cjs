// Source contract tests only; Android integration must run separately.
const {test}=require('node:test');const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');
const r=path.resolve(__dirname,'..');const a='app/src/main/java/com/kutchmuslim/enterprise/';
const read=p=>fs.readFileSync(path.join(r,p),'utf8');
const loader=read(a+'features/shared/OfflineDirectoryLoader.kt');
const dao=read('core/database/src/main/java/com/kutchmuslim/enterprise/core/database/FlashDirectoryDao.kt');
test('directory replacement transaction preserves order, cursors and limits',()=>{
  assert.match(dao,/@Transaction\s+open suspend fun replace/);assert.match(dao,/putPage\(page\)\s+deleteRows\(page.cacheKey\)/);
  assert.match(dao,/ORDER BY position/);assert.match(dao,/LIMIT 128/);
  assert.match(loader,/cacheFields\(callable, fields\)/);assert.match(loader,/MAX_JSON_CHARS/);
});
test('shared cache scope and epoch checks protect prior responses',()=>{
  assert.match(loader,/flashDirectoryDao\(\).revoke\(accountKey\(uid\)\)/);assert.match(loader,/accessEpoch\.get\(\) != ticket/);
  assert.match(loader,/revokedDuringPurge/);assert.match(dao,/accountKey = :account/);
});
test('callable and ambulance pagination wait for settlement and reconcile from base',()=>{
  for(const p of ['features/shared/CallablePages.kt','features/emergency/Ambulance/AmbulanceRepository.kt']){
    const src=read(a+p);assert.match(src,/val base = if \(previousCursor == null\) emptyList\(\)/);assert.match(src,/onSettled =/);assert.match(src,/onAccessRevoked =/);
  }
});
test('shared media and directory limits retain current authorization',()=>{
  const p=read(a+'features/shared/FlashResourcePolicy.kt');assert.match(p,/Semaphore\(if \(lowMemory\) 2 else 4\)/);
  const m=read(a+'features/jobs/CandidatePhotoBitmap.kt');assert.match(m,/FlashResourcePolicy.image/);assert.match(m,/isCurrent\(viewer, token\)/);
});
test('Home denial clears both disk caches and never falls back on empty V2 response',()=>{
  const p=read(a+'features/home/NearbyMasjid.kt');assert.match(p,/InstitutionDirectoryFirebase.denied\(failure\)\) denied\(failure\)/);
  assert.match(p,/invalidateHomeMasjidCache\(context, accountUid\)/);assert.match(p,/val result = if \(!directoryUnavailable\) directory else/);
  assert.match(p,/Source.SERVER/);assert.match(p,/withContext\(Dispatchers.Default\)/);
});
test('outbox retains AES-GCM and size cap before allocating entire payload',()=>{
  const p=read(a+'features/profile/common/data/PrivateProfileSaveOutbox.kt');assert.match(p,/out.size\(\) \+ count <= MAX_BYTES/);assert.match(p,/AES\/GCM\/NoPadding/);
});
