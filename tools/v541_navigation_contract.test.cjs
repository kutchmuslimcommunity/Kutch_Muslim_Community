'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'); const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/';
const nav=read(base+'app/navigation/KmcNavigation.kt');
const geometry=read(base+'app/navigation/HomeScrollGeometry.kt');
const screen=read(base+'features/home/KmcHomeScreen.kt');
const bench=read('tools/benchmark_navigation_v541.ps1');
test('bookmark captures visible fixed feature geometry and is scoped to verified UID',()=>{
  assert.match(nav,/homeBookmark = remember\(verifiedUid\) \{ HomeReturnBookmark\(\) \}/);
  assert.match(nav,/homeRestore by remember\(verifiedUid\)/);
  assert.match(nav,/homeBookmark.depart\(bookmark\)/);
  assert.match(nav,/homeBookmark.consume\(SystemClock.elapsedRealtime\(\)\)/);
  assert.match(geometry,/key == "feature-heading" \|\| key\?\.startsWith\("features-"\)/);
  assert.match(geometry,/it.offset \+ it.size > layout.viewportStartOffset/);
});
test('restore applies only during Home return and yields to user gestures and scrolling',()=>{
  assert.match(screen,/if \(!homeActive \|\| !sessionValid\) \{ restore.cancel\(\)/);
  assert.match(screen,/restore.canAdjust\(SystemClock.elapsedRealtime\(\), scrollState.isScrollInProgress\)/);
  assert.match(screen,/PointerEventPass.Initial/);
  assert.match(screen,/event.changes.any \{ it.pressed \}\) homeRestore.cancel\(\)/);
  assert.match(screen,/snapshotFlow \{ scrollState.isScrollInProgress \}.first \{ it \}/);
  assert.match(screen,/requestScrollToItem\(restore.bookmark.restoreIndex, restore.bookmark.restoreOffset\)/);
  assert.doesNotMatch(screen,/\.consume\(\)/);
});
test('top observation is not fabricated timing and Home sample is separate',()=>{
  assert.match(nav,/LaunchedEffect\(topRoute, navigationProbe\)/);
  assert.match(nav,/stage=top_observed/);
  assert.match(nav,/delay\(1200\)/);
  assert.match(nav,/stage=home_sample/);
  assert.match(bench,/Ms=\$\(if \(\$timed\) \{\[long\]\$commit.Groups\[1\].Value\} else \{\$null\}\)/);
  assert.match(bench,/TOP_OBSERVED_ONLY/);
  assert.match(bench,/HomeTimingStatus/);
  assert.match(bench,/if \(-not \$homeVisible\) \{ throw/);
});
test('benchmark records cold authorization timings and real feature anchor outcomes',()=>{
  assert.match(bench,/\$StartupRuns = 3/);
  assert.match(bench,/session_restore_ms=/);
  assert.match(bench,/startup-results.csv/);
  assert.match(bench,/EXACT_FEATURE_ANCHOR/);
  assert.match(bench,/FEATURE_ANCHOR_NOT_VISIBLE/);
  assert.match(bench,/NO_VISIBLE_FEATURE_ANCHOR/);
  assert.match(bench,/--include-stopped-packages/);
  assert.doesNotMatch(bench,/'pm','clear'|'uninstall'|'logcat','-c'|'airplane-mode'|'svc','wifi'|assembleDebugAndroidTest/);
});
