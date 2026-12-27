'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/';
const activity=read(base+'MainActivity.kt');
const nav=read(base+'app/navigation/KmcNavigation.kt');
const home=read(base+'features/home/KmcHomeScreen.kt');
const repo=read(base+'features/home/HomeRepository.kt');
const bench=read('tools/benchmark_startup_v491.ps1');
test('disjoint restore and verified-session lease renewal, both account and generation scoped',()=>{
  assert.doesNotMatch(activity,/repository\.restoreVerifiedSession\(\)/);
  assert.equal((nav.match(/repository\.restoreVerifiedSession\(\)/g)||[]).length,2);
  assert.match(nav,/LaunchedEffect\(restoreUid, online, foreground, restoreAttempt, accountGeneration\)/);
  assert.match(nav,/LaunchedEffect\(verifiedUid, observedUid, foreground, online, accountGeneration\)/);
  assert.match(nav,/val uid = verifiedUid \?: return@LaunchedEffect/);
  assert.match(nav,/if \(verifiedUid != uid \|\| accountGeneration != generation \|\| auth.currentUser\?\.uid != uid\) return@LaunchedEffect/);
  assert.match(nav,/if \(restoreUid != uid \|\| accountGeneration != generation \|\| auth\.currentUser\?\.uid != uid\) return@LaunchedEffect/);
  assert.match(nav,/if \(result is MemberLoginResult\.Success && result\.uid == uid\) \{\s*leaseStore\.issue\(uid\)\s*verifiedUid = uid/);
});
test('first authorized Home draw is distinct from session and activity launch timings',()=>{
  assert.match(home,/Modifier\.drawWithContent/);
  assert.match(home,/if \(sessionValid && \(!cachedOnly \|\| offlineNumbers != null\) && !drawRecorded\[0\]\)/);
  assert.match(home,/FirebaseAuth\.getInstance\(\)\.currentUser\?\.uid == verifiedUid/);
  assert.match(activity,/activity_to_home_draw_ms=/);
  assert.match(activity,/activity_resumed=true/);
  assert.match(bench,/LaunchState:/);
  assert.match(bench,/ActivityToHomeDrawMs/);
  assert.match(bench,/Compress-Archive/);
});
test('Home cache read moved off UI thread without changing cache rules or server query',()=>{
  assert.match(repo,/suspend fun requestStatistics/);
  assert.match(repo,/withContext\(Dispatchers\.IO\) \{\s*HomeOfflineCache\.readStatistics\(context, uid, filters\)\s*\}/);
  assert.match(repo,/if \(auth.currentUser\?\.uid != uid\) return/);
  assert.match(repo,/cached\?\.isFresh\(HomeOfflineCache\.STATS_FRESH_MS\)/);
  assert.match(repo,/getHttpsCallable\("getCommunityStatisticsV2"\)/);
});
test('benchmark preserves installed data and reports actual launch type',()=>{
  assert.match(bench,/'install','-r'/);
  assert.doesNotMatch(bench,/'pm','clear'|'uninstall'|'logcat','-c'/);
  assert.match(bench,/Group-Object Actual/);
  assert.match(bench,/HOME_NOT_CONFIRMED/);
});
