const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const p = 'app/src/main/java/com/kutchmuslim/enterprise/';
const read = (path) => fs.readFileSync(path, 'utf8');
test('cached startup surface cannot enter normal navigation before server verification', () => {
  const nav = read(p+'app/navigation/KmcNavigation.kt');
  const cached = read(p+'features/home/CachedStartupHome.kt');
  assert.match(nav, /if \(localAllowed && localUid != null\) \{[\s\S]*?cachedReadOnly = true[\s\S]*?CachedStartupHome\([\s\S]*?return[\s\S]*?NavDisplay\(/);
  assert.match(nav, /result is MemberLoginResult\.Success && result\.uid == uid/);
  assert.doesNotMatch(cached, /FirebaseFirestore|FirebaseFunctions|navigate\(|NearbyMasjid\(|HomeRepository\(/);
  assert.match(cached, /OfflineFeaturePolicy\.permits\(feature\)/);
  assert.match(cached, /cachedOnly = true/);
});
test('offline Home total has persistent account and snapshot checks', () => {
  const nav = read(p+'app/navigation/KmcNavigation.kt');
  assert.match(nav, /leaseStore\.hasGrant\(uid\)/);
  assert.match(nav, /OfflineHomeLease\.permitsSnapshot/);
  assert.match(nav, /auth\.currentUser\?\.uid == localUid/);
  assert.match(nav, /accountGeneration == generation/);
  assert.match(nav, /leaseStore\.clear\(\)/);
  const policy = read(p+'app/startup/OfflineHomeLease.kt');
  assert.match(policy, /account == accountNow/);
  assert.doesNotMatch(policy, /MAX_AGE|bootNow|wallNow|elapsedNow/);
});
test('startup defers Firestore indexing and retains App Check and worker recovery', () => {
  const app = read(p+'KmcApplication.kt');
  assert.match(app, /KmcAppCheckFactory\.install/);
  assert.match(app, /ProfileSaveWork\.install/);
  const startup = app.slice(app.indexOf('override fun onCreate'), app.indexOf('private val optionalStartupScope'));
  assert.doesNotMatch(startup, /persistentCacheIndexManager/);
  assert.ok(startup.indexOf('KmcAppCheckFactory.install') < startup.indexOf('ProfileSaveWork.install'));
  assert.match(app, /CoroutineScope\(SupervisorJob\(\) \+ Dispatchers.IO\)/);
  assert.match(app, /indexingStarted.compareAndSet\(false, true\)/);
  assert.match(app, /fun enableFirestoreIndexingAfterHome\(\)[\s\S]*?optionalStartupScope.launch[\s\S]*?persistentCacheIndexManager/);
  const activity = read(p+'MainActivity.kt');
  assert.match(activity, /private fun recordHomeDraw\(\)[\s\S]*?activity_to_home_draw_ms=[\s\S]*?enableFirestoreIndexingAfterHome\(\)/);
  assert.equal((activity.match(/enableFirestoreIndexingAfterHome\(\)/g)||[]).length,1);
});
test('benchmark configuration is opt-in and never uses debug App Check', () => {
  const gradle = read('app/build.gradle.kts');
  assert.match(gradle, /if \(enableFlashBenchmarks\)/);
  assert.match(gradle, /src\/release\/java/);
  assert.match(gradle, /isDebuggable = false/);
  assert.match(read('app/src/release/java/com/kutchmuslim/enterprise/KmcAppCheckFactory.kt'), /PlayIntegrityAppCheckProviderFactory/);
});
