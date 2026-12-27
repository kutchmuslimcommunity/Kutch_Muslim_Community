'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const base=path.join(__dirname,'../app/src/main/java/com/kutchmuslim/enterprise/features');
const read=p=>fs.readFileSync(path.join(base,p),'utf8');
const worker=read('shared/DirectoryPhotoWork.kt');
const jobs=read('jobs/CandidatePhotoBitmap.kt');
test('shared bounded IO and decode with independent slots',()=>{
 assert.match(worker,/downloadSlots = Semaphore\(2\)/); assert.match(worker,/decodeSlots = Semaphore\(2\)/); assert.match(worker,/withContext\(Dispatchers.IO\)/);
 assert.match(jobs,/DirectoryPhotoWork.transport/); assert.match(jobs,/DirectoryPhotoWork.decode \{ decode\(bytes\) \}/); assert.match(jobs,/if \(it is CancellationException\) throw it/);
});
test('existing RAM limits, epoch and version lease checks preserved',()=>{
 assert.match(jobs,/LruCache<String, Entry>\(8 \* 1024\)/); assert.match(jobs,/token != epoch/); assert.match(jobs,/reference.fresh\(\)/); assert.match(jobs,/image\?\.version != reference.version/); assert.match(jobs,/instanceFollowRedirects = false/);
});
for (const [dir,name] of [['jobs','Job'],['matrimonial','Matrimonial'],['emergency/Blood','Blood']]) {
 test(name+' persistent disk namespace, authorization and per-image size bounds',()=>{
  const s=read(`${dir}/${name}PhotoReference.kt`);
  assert.match(s,/noBackupFilesDir/); assert.match(s,/MAX_FILE = 256L \* 1024/); assert.doesNotMatch(s,/MAX_AGE|total > MAX_BYTES/); assert.match(s,/reference.version != null && reference.fresh\(\)/); assert.match(s,/if \(!authorized\(viewer, reference, token\)\)/); assert.match(s,/DirectoryPhotoWork.hash\(value\)/); assert.match(s,/DirectoryPhotoWork.readThumbnail\(item\)/);
 });
}
test('disk decode validates dimensions before allocating full bitmap',()=>{
 assert.match(worker,/inJustDecodeBounds = true/); assert.match(worker,/bounds.outWidth !in 1\.\.320 \|\| bounds.outHeight !in 1\.\.320/);
});
test('owner memory-only decode off main, cancellation and account generation',()=>{
 const s=read('profile/common/media/PrivateThumbnailRepository.kt'); assert.match(s,/FRESH_MS = 5L \* 60 \* 1000/); assert.match(s,/DirectoryPhotoWork.decode/); assert.match(s,/generation != requestGeneration/); assert.match(s,/observerScope.cancel\(\)/); assert.doesNotMatch(s,/cacheDir|FileOutputStream/);
});
test('aggregate telemetry only and test retains device data and network settings',()=>{
 assert.match(worker,/feature=\$feature stage=\$stage elapsed_ms=\$elapsed/);
 const s=fs.readFileSync(path.join(__dirname,'benchmark_photos_v51.ps1'),'utf8'); assert.match(s,/PROCESS_RESTART/); assert.match(s,/AuthorizationAttempts/); assert.doesNotMatch(s,/\bpm','clear|adb uninstall|airplane-mode','enable|svc','wifi','disable/);
});
