// Static contracts, not an Android runtime test or performance measurement.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const root=path.resolve(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
const java='app/src/main/java/com/kutchmuslim/enterprise/';
test('permanent FLASH contract referenced at project root',()=>{
  assert.match(read('AGENTS.md'),/docs\/performance\/PROJECT_FLASH_STANDARD.md/);
  assert.match(read('docs/performance/PROJECT_FLASH_STANDARD.md'),/Family Tree is frozen/);
});
test('startup no longer initializes isolated apps; App Check remains before work',()=>{
  const a=read(java+'KmcApplication.kt');
  assert.doesNotMatch(a,/RECOVERY_FIREBASE_APP_NAME|ADMIN_OTP_FIREBASE_APP_NAME/);
  assert.ok(a.indexOf('KmcAppCheckFactory.install') < a.indexOf('ProfileSaveWork.install'));
  const b=read(java+'KmcIsolatedFirebaseApps.kt');
  for(const app of ['recoveryApp','adminOtpApp']){
    assert.ok(b.indexOf(`FirebaseAppCheck.getInstance(${app})`)<b.indexOf(`FirebaseAuth.getInstance(${app}).signOut()`));
  }
  assert.match(read(java+'features/auth/KmcPasswordRecoveryScreen.kt'),/prepareRecovery\(\)\s*PasswordRecoveryRepository\(\)/);
  assert.match(read(java+'features/admin/AdminOtpStepUpRepository.kt'),/if \(isolatedAuth.isInitialized\(\)\) auth.signOut\(\)/);
});
test('AGP release optimization enabled; all 18 optimized artwork IDs retained',()=>{
  assert.match(read('app/build.gradle.kts'),/release\s*\{\s*optimization\s*\{[^}]*enable = true/);
  const dir=path.join(root,'app/src/main/res/drawable-nodpi');
  const assets=fs.readdirSync(dir).filter(x=>/_realistic\.webp$/.test(x));
  assert.equal(assets.length,18);
  const old=fs.readdirSync(path.join(root,'app/src/main/res/drawable')).filter(x=>/_realistic\.png$/.test(x));
  assert.equal(old.length,0);
  assert.ok(assets.reduce((n,x)=>n+fs.statSync(path.join(dir,x)).size,0)<1500000);
});
test('Home retains only same-filter statistics and denies stale cache on auth rejection',()=>{
  const screen=read(java+'features/home/KmcHomeScreen.kt');
  assert.match(screen,/if \(statsFilter != filters\) stats = null/);
  assert.match(screen,/numbers = if \(cachedOnly\) offlineNumbers else stats.takeIf \{ statsFilter == filters && sessionValid \}/);
  assert.match(screen,/statsRequestGeneration == activeRequest && filters == requestedFilters/);
  assert.match(read(java+'features/home/HomeComponents.kt'),/loading && numbers == null/);
  const repo=read(java+'features/home/HomeRepository.kt');
  assert.match(repo,/code == FirebaseFunctionsException.Code.UNAUTHENTICATED \|\|\s*code == FirebaseFunctionsException.Code.PERMISSION_DENIED\) \{\s*withContext\(Dispatchers.IO\) \{ HomeOfflineCache.clearStatistics\(context\) \}/);
  assert.match(repo,/onResult\(if \(transient\) cached\?\.value else null, statisticsError\(error\), false\)/);
  assert.match(repo,/val result = task.await\(\)[\s\S]*?coroutineContext.ensureActive\(\)/);
  assert.match(repo,/catch \(cancelled: CancellationException\) \{\s*throw cancelled/);
  const cache=read(java+'features/home/HomeOfflineCache.kt');
  assert.match(cache,/fun clearStatistics\(context: Context\)[\s\S]*?\.edit\(\)\.clear\(\)\.apply\(\)/);
});
test('institution screen fetches selected category and separate totals, not all categories concurrently',()=>{
  const screen=read(java+'features/religious/KmcReligiousScreen.kt');
  assert.match(screen,/LaunchedEffect\(uid, refresh, tab\)/);
  assert.match(screen,/repository.sync\(institutionCategories\[index\]/);
  assert.doesNotMatch(screen,/institutionCategories.indices.forEach/);
  assert.match(screen,/repository.totals\(force = refresh > 0\)/);
});

test('Home news retains content only on transient errors and clears removed selections',()=>{
  const repo=read(java+'features/home/HomeRepository.kt');
  const screen=read(java+'features/home/KmcHomeScreen.kt');
  const components=read(java+'features/home/HomeComponents.kt');
  assert.match(repo,/val transient = error.code == FirebaseFirestoreException.Code.UNAVAILABLE \|\|\s*error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED/);
  assert.match(repo,/onNews\(if \(transient\) null else emptyList\(\), transient,/);
  assert.match(screen,/if \(!observing\) return@observeApprovedNews/);
  assert.match(screen,/if \(incoming != null\) \{\s*updates = incoming[\s\S]*?selectedUpdate = null/);
  assert.match(screen,/observing = false\s*memberRegistration.remove\(\)/);
  assert.match(components,/error != null && updates.isEmpty\(\) ->/);
});
