'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/features/';
const loader=read(base+'shared/OfflineDirectoryLoader.kt');
const script=read('tools/benchmark_offline_v50.ps1');
const server=read('functions/census_directory.js');
test('network count uses requested list field, not first list present',()=>{
 assert.match(server,/records:\s*parsed.type === "blood"\s*\? results\s*: \[\],\s*members:\s*parsed.type === "blood"\s*\? \[\]/);
 assert.match(loader,/val count = \(response\[recordsField\] as\? List<\*>\)\?\.size \?: -1/);
 assert.doesNotMatch(loader,/response\["members"\].*size/);
});
test('online-only full matrimonial memory, offline sanitized policy',()=>{
 assert.match(loader,/hasConnection\(\) && System.currentTimeMillis\(\) - it.savedAt in 0\.\.90_000L/);
 assert.match(loader,/deliverCached\(memory.payload, "live_memory", true\)/);
 assert.match(loader,/deliverCached\(prior.payload, "sanitized_cache", connected\)/);
 assert.match(loader,/if \(prior != null\) deliverCached\(prior.payload, "sanitized_cache", false\)/);
});
test('required live refresh overlaps cache read for all three directories',()=>{
 assert.match(loader,/args\["type"\] in setOf\("career", "matrimonial", "blood"\)/);
 assert.match(loader,/val parallelLive = if \(needsLivePhone && hasConnection\(\)\) networkScope.async/);
 assert.ok(loader.indexOf('val parallelLive')<loader.indexOf('val prior = if (allowed) read'));
 assert.match(loader,/val result = parallelLive\?\.await\(\) \?: fetchOnce\(uid, callable, args, recordsField\)/);
});
test('unchanged Blood list is not rewritten; full fresh list still replaces changed rows',()=>{
 assert.match(read(base+'emergency/Blood/BloodRepository.kt'),/if \(donors.toList\(\) != fresh\) \{ donors.clear\(\); donors.addAll\(fresh\) \}/);
});
test('benchmark distinguishes each endpoint and online memory from offline delivery',()=>{
 for(const endpoint of ['listCommunityPublicListingsV2/job','listCommunityCensusDiscoveriesV3/career','listCommunityCensusDiscoveriesV3/matrimonial','listCommunityCensusDiscoveriesV3/blood','listCommunityPublicListingsV2/ambulance','institutions/masjids','institutions/madresas','institutions/trusts']) assert.ok(script.includes(endpoint));
 assert.match(script,/foreach \(\$endpoint in \$Feature.Endpoints\)/);
 assert.match(script,/Groups\[1\].Value -eq 'sanitized_cache' -and \$_\.Groups\[2\].Value -eq 'false'/);
 assert.match(script,/LIVE_MEMORY_OBSERVED/);
 assert.match(script,/callback_ms/);
});
test('institution snapshot save reports actual count only after atomic write',()=>{
 const c=read(base+'religious/InstitutionDirectoryCache.kt');
 assert.match(c,/write\(category, rows.size\)/);
 assert.ok(c.indexOf('f.finishWrite(stream)')<c.indexOf('"save", "success", rowCount'));
});
