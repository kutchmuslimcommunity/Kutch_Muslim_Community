'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'); const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/';
const nav=read(base+'app/navigation/KmcNavigation.kt');
const screen=read(base+'features/home/KmcHomeScreen.kt');
const grid=read(base+'features/home/HomeFeatureGrid.kt');
const bench=read('tools/benchmark_navigation_v54.ps1');
test('Home row groups use lazy keyed rows and original feature routing',()=>{
  assert.match(screen,/itemsIndexed\(\s*HomeFeatureCatalog.rows,\s*key = \{ _, row -> "features-\$\{row.first\(\).id\}" \}/);
  assert.doesNotMatch(screen,/HomeFeatureGrid\(gu\)/);
  assert.match(screen,/"matrimonial" -> onMatrimonialDirectory\(\)/);
  assert.match(screen,/"loans", "donation" -> missing/);
  assert.match(grid,/\.height\(94.dp\)/);
  assert.match(grid,/painterResource\(/);
});
test('Home scroll coordinates are retained only in verified navigation scope',()=>{
  assert.match(nav,/val homeScrollState = remember\(verifiedUid\) \{ LazyListState\(\) \}/);
  assert.match(nav,/homeScrollState = homeScrollState/);
  assert.match(screen,/state = scrollState/);
  assert.doesNotMatch(nav,/rememberSaveable|SaveableStateHolder/);
  assert.match(nav,/if \(verifiedUid == null \|\| FirebaseAuth.getInstance\(\).currentUser\?\.uid != verifiedUid\) return/);
});
test('Home listeners still dispose and authorization/expiry logic stays in repository',()=>{
  assert.match(screen,/memberRegistration.remove\(\)\s*newsRegistration.remove\(\)/);
  assert.match(screen,/FirebaseAuth.getInstance\(\).currentUser\?\.uid == verifiedUid/);
  assert.match(screen,/statsRequestGeneration == activeRequest/);
  assert.match(screen,/stats = null/);
});
test('navigation benchmark does not mutate records or device network and profile is optional',()=>{
  assert.match(bench,/'install','-r'/);
  assert.match(bench,/Unconfirmed; benchmark continues/);
  assert.match(bench,/EntryCommitMs/);
  assert.match(bench,/ScrollStatus/);
  assert.match(bench,/Compress-Archive/);
  assert.doesNotMatch(bench,/'pm','clear'|'uninstall'|'logcat','-c'|'airplane-mode'|'svc','wifi'|assembleDebugAndroidTest/);
});
