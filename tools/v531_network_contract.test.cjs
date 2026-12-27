'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/features/';
const jobs=read(base+'jobs/JobCandidatePhotoRepository.kt');
const slots=read(base+'shared/PendingReadSlots.kt');
const device=read('app/src/androidTest/java/com/kutchmuslim/enterprise/features/shared/V531NetworkDeviceTest.kt');
const bench=read('tools/benchmark_network_v531.ps1');
test('Jobs batch key includes exact ordered IDs and authenticated object identity',()=>{
 assert.match(jobs,/user === other.user/);
 assert.match(jobs,/auth.currentUser === viewer && auth.currentUser\?\.uid == viewerUid/);
 assert.match(jobs,/BatchKey\(Viewer\(viewer\), viewerUid, batches\[index\]\.toList\(\)\)/);
 assert.match(jobs,/pending = \{ !it.task.isComplete \}/);
 assert.match(slots,/previous != null && pending\(previous\)/);
});
test('sharing retains physical authorization issue time, original backend and retry',()=>{
 assert.match(jobs,/PendingBatch\(service.getHttpsCallable\("getJobCandidatePhotosV2"\)[\s\S]*?\.withTimeout\(32L, TimeUnit.SECONDS\)[\s\S]*?\.call\(mapOf\("uids" to key.ids\)\), issued\)/);
 assert.match(jobs,/val authorizedAt = batch.authorizedAt/);
 assert.match(jobs,/JobPhotoReference.pack\(url, versions\?\.get\(uid\) as\? String, authorizedAt\)/);
 assert.match(jobs,/requestBatch\(index, 1, done\)/);
 assert.match(jobs,/if \(!stillSignedIn\(\)\)/);
 assert.match(slots,/active\[key\] === value/);
});
test('device test uses a gated synthetic overlap and verified live totals',()=>{
 assert.match(device,/calls.get\(\) == 1 && joins.get\(\) == 2/);
 assert.match(device,/restoreVerifiedSession\(\) is MemberLoginResult.Success/);
 assert.match(device,/List\(3\) \{ async\(start = CoroutineStart.UNDISPATCHED\) \{ InstitutionStatisticsRepository.fetch\(uid, force = false\)/);
 assert.match(device,/results.all \{ it == results.first\(\) \}/);
});
test('script requires actual successful live overlap, preserves app and restores radios',()=>{
 assert.match(bench,/\$physical -eq 1 -and \$shared -eq 2 -and \$success -eq 1 -and \$failed -eq 0/);
 assert.match(bench,/assembleDebugAndroidTest/);
 assert.match(bench,/PhotoBatchStarts=\$photoStarts; PhotoBatchJoins=\$photoJoins/);
 assert.match(bench,/airplane-mode','disable'/);
 assert.doesNotMatch(bench,/pm','clear'/);
 assert.match(bench,/'uninstall',"\$\{package\}\.test"/);
});
