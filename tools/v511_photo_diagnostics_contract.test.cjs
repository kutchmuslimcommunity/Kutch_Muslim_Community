'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const base=path.join(__dirname,'../app/src/main/java/com/kutchmuslim/enterprise/features');
const read=p=>fs.readFileSync(path.join(base,p),'utf8');
test('constrained-device RAM cache is reduced without changing freshness or decoding bounds',()=>{
 const worker=read('shared/DirectoryPhotoWork.kt'); const jobs=read('jobs/CandidatePhotoBitmap.kt');
 assert.match(worker,/manager\.isLowRamDevice \|\| manager\.memoryClass <= 128/);
 assert.match(jobs,/if \(DirectoryPhotoWork\.lowMemoryDevice\(\)\) thumbnails\.resize\(4 \* 1024\)/);
 assert.match(jobs,/LruCache<String, Entry>\(8 \* 1024\)/);
 assert.match(jobs,/token != epoch/); assert.match(jobs,/in 0\.\.freshness\(reference\)/);
 assert.match(jobs,/MAX_BITMAP_PX = 320/);
});
test('lookup timing uses monotonic clock after account check',()=>{
 const s=read('jobs/CandidatePhotoBitmap.kt'); const start=s.indexOf('@Synchronized fun cached('); const end=s.indexOf('@Synchronized fun store(',start); const block=s.slice(start,end);
 assert.match(block,/token != epoch[\s\S]*elapsedRealtimeNanos\(\)[\s\S]*thumbnails.get\(key\)[\s\S]*freshness\(reference\)[\s\S]*lookupHit\(feature, started\)/);
 assert.match(read('shared/DirectoryPhotoWork.kt'),/metric=memory_lookup_us value=\$elapsed/);
});
for(const [file,feature] of [['emergency/Blood/BloodPhotoRepository.kt','blood'],['matrimonial/MatrimonialPhotoRepository.kt','matrimonial']]) test(feature+' diagnostics are after UID/epoch check and before existing cache write',()=>{
 const s=read(file); assert.match(s,/epoch != requestEpoch[\s\S]*DirectoryPhotoWork.authorizationSummary[\s\S]*fresh.forEach/);
 assert.match(s,/requested.count \{ \(values\[it\] as\? List<\*>\)\?\.isNotEmpty\(\) == true \}/);
 assert.match(s,/fresh.count \{ it.value.isNotEmpty\(\) \}/);
 assert.match(s,/"PERMISSION_DENIED", "UNAUTHENTICATED"\)\) clear\(\)/);
});
test('benchmark retains aggregate data only, distinguishes errors and records separate scroll windows',()=>{
 const s=fs.readFileSync(path.join(__dirname,'benchmark_photos_v511.ps1'),'utf8');
 assert.match(s,/AuthorizationSummaries/); assert.match(s,/NO_ACCEPTED_REFERENCE_OBSERVED/); assert.match(s,/AUTHORIZATION_ISSUE_OBSERVED/);
 assert.match(s,/MemoryLookupP50Us/); assert.match(s,/NO_LARGE_SCROLL_REGION/); assert.match(s,/GESTURES_ATTEMPTED/); assert.match(s,/scroll-results.csv/);
 assert.match(s,/gfxinfo',\$package,'reset'/); assert.doesNotMatch(s,/\bpm','clear|adb uninstall|airplane-mode','enable|svc','wifi','disable/);
});
