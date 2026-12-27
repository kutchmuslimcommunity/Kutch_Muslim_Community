const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const root='app/src/main/java/com/kutchmuslim/enterprise/';
const read=p=>fs.readFileSync(p,'utf8');
const nav=read(root+'app/navigation/KmcNavigation.kt');
const home=read(root+'features/home/CachedStartupHome.kt');
const activity=read(root+'MainActivity.kt');
test('cached Home reuses approved UI without live repositories or live-only routes',()=>{
  const screen=read(root+'features/home/KmcHomeScreen.kt');
  assert.doesNotMatch(home,/HomeRepository|NearbyMasjid\(|FirebaseFirestore|FirebaseFunctions|navigate\(/);
  assert.match(home,/onProfile = \{ if \(allowed\(\)\) onOpenFeature\("profile"\) \}/);
  assert.match(nav,/KmcMemberProfileScreen\(localUid, home, home,[\s\S]*?cachedReadOnly = true, stillAllowed = stillAllowed/);
  assert.match(home,/OfflineFeaturePolicy\.permits\(feature\)/);
  assert.match(home,/cachedOnly = true/);
  assert.match(home,/offlineNumbers = numbers/);
  assert.match(screen,/if \(cachedOnly\) null else HomeRepository/);
  assert.match(screen,/if \(sessionValid && !cachedOnly\)/);
  assert.match(screen,/if \(!sessionValid \|\| repository == null\)/);
  assert.match(screen,/if \(sessionValid && repository != null\)/);
  assert.match(nav,/HomeOfflineCache\.readStatistics\(context, uid, CommunityFilters\(\)\)/);
  assert.match(nav,/if \(localAllowed && localUid != null\)/);
  assert.match(nav,/cachedReadOnly = true, stillAllowed = stillAllowed/);
});
test('cached draw never reports fresh Home verification, and indexing stays on fresh draw',()=>{
  assert.match(activity,/activity_to_cached_home_draw_ms=/);
  assert.match(activity,/activity_to_home_draw_ms=/);
  const cached=activity.slice(activity.indexOf('private fun recordCachedHomeDraw'),activity.indexOf('override fun onResume'));
  assert.doesNotMatch(cached,/enableFirestoreIndexingAfterHome|activity_to_home_draw_ms/);
  assert.match(nav,/auth.currentUser\?\.uid == localUid && cachedAccess/);
  assert.match(nav,/drawWithContent \{ if \(stillAllowed\(\)\) drawContent\(\) \}/);
  assert.match(home,/onHomeDrawn = \{ if \(allowed\(\)\) onDrawn\(\) \}/);
});
test('lease invalidation and generation checks guard stale restoration',()=>{
  assert.match(nav,/restoreUid != uid \|\| accountGeneration != generation \|\| auth.currentUser\?\.uid != uid/);
  assert.match(nav,/if \(confirmedOfflineRevocation\(reason\)\) \{[\s\S]*?leaseStore.clear\(\)/);
  assert.match(nav,/val logout: \(\) -> Unit = \{[\s\S]*?accountGeneration\+\+[\s\S]*?leaseStore.clear\(\)[\s\S]*?repository.signOut\(\)/);
  assert.match(read(root+'app/startup/OfflineHomeLeaseStore.kt'),/kmc_offline_home_lease_v61_1b/);
});
test('offline startup benchmark checks network and distinguishes verified from cached draw',()=>{
  const bench=read('tools/benchmark_startup_v611b.ps1');
  assert.equal((bench.match(/if \(\$OfflineCachedOnly\) \{ Assert-Offline \}/g)||[]).length,2);
  assert.match(bench,/CACHED_HOME_DRAWN_OFFLINE/);
  assert.match(bench,/CachedHomeDrawP50Ms/);
  assert.match(bench,/VERIFIED_HOME_DRAWN/);
  assert.doesNotMatch(bench,/'pm','clear'|'uninstall'|'logcat','-c'/);
});
