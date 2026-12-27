'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/features/';
const transport=read(base+'shared/DirectoryNetworkReads.kt');
const flights=read(base+'shared/InFlightReads.kt');
const loader=read(base+'shared/OfflineDirectoryLoader.kt');
const institutions=read(base+'religious/InstitutionDirectoryFirebase.kt');
const totals=read(base+'religious/InstitutionStatisticsRepository.kt');
const bench=read('tools/benchmark_network_v53.ps1');
test('only reviewed scalar reads share, with exact arguments and viewer object identity',()=>{
  assert.match(transport,/share && callable in reviewed && exact.values.all/);
  assert.match(transport,/user === other.user/);
  assert.match(transport,/Key\(Viewer\(user\), uid, callable, exact\)/);
  assert.match(transport,/auth.currentUser === user && auth.currentUser\?\.uid == uid/);
  assert.match(transport,/check\(current\(\)\)[\s\S]+getHttpsCallable\(callable\).call\(exact\)[\s\S]+check\(current\(\)\)/);
});
test('existing loader shares only reviewed in-flight reads; new institution paths bypass sharing on explicit refresh',()=>{
  assert.match(loader,/share = eligible\(callable, args\)/);
  assert.match(institutions,/share = !force/);
  assert.match(totals,/share = !force/);
});
test('only unfinished requests are shared, completion clears identity-matching slot',()=>{
  assert.match(flights,/!old.isCompleted && !old.isCancelled/);
  assert.match(flights,/if \(active\[key\] === created\) active.remove\(key\)/);
  assert.match(flights,/pending.await\(\)/);
});
test('transport remains direct existing regional Firebase callable; failures propagate',()=>{
  assert.match(transport,/FirebaseFunctions.getInstance\("asia-south1"\)/);
  assert.match(transport,/getHttpsCallable\(callable\).call\(exact\).await\(\)/);
  assert.match(transport,/catch \(failure: Exception\)[\s\S]+throw failure/);
});
test('benchmark records physical starts, joins, latency and offline state separately',()=>{
  assert.match(bench,/NetworkStarts=\$starts; NetworkJoins=\$joins/);
  assert.match(bench,/NetworkP50Ms=\$networkP50/);
  assert.match(bench,/TestOffline/);
  assert.match(bench,/airplane-mode','disable'/);
  assert.doesNotMatch(bench,/pm','clear'|'uninstall'/);
});
