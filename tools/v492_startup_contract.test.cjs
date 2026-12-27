'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const gradle=read('app/build.gradle.kts');
const script=read('tools/benchmark_startup_v492.ps1');
const legacy=read('tools/benchmark_startup_v491.ps1');
test('release optimization enabled and debug optimization opt-in',()=>{
 assert.match(gradle,/release\s*\{\s*optimization\s*\{\s*enable = true/);
 assert.match(gradle,/debug\s*\{\s*if \(kmcStartupBenchmark.get\(\)\)\s*\{\s*isDebuggable = false\s*optimization\s*\{\s*enable = true/);
 assert.match(gradle,/\.orElse\(false\)/);
 assert.match(gradle,/profileinstaller:1\.4\.1/);
});
test('seed profile files have matching narrow startup entries',()=>{
 const base=read('app/src/main/baselineProfiles/baseline-prof.txt');
 const startup=read('app/src/main/baselineProfiles/startup-prof.txt');
 const lines=base.trim().split('\n');
 for (const line of startup.trim().split('\n')) assert.ok(lines.includes(line));
 assert.match(base,/MainActivity;->onCreate\(Landroid\/os\/Bundle;\)V/);
 assert.match(base,/MemberLoginRepository;/);
 assert.match(base,/KmcHomeScreenKt;/);
 assert.ok(lines.length<30);
});
test('persisted worker identity preserved by R8',()=>{
 assert.match(read('app/src/main/keepRules/rules.keep'),/-keep,allowoptimization class com\.kutchmuslim\.enterprise\.features\.profile\.ProfileSaveWorker/);
});
test('benchmark checks profile and mapping before installing test artifact; no uninstall',()=>{
 assert.match(script,/assembleRelease/);
 assert.match(script,/assembleDebug -PkmcStartupBenchmark=true/);
 assert.ok(script.indexOf('Check-Apk $apk')<script.indexOf("@('install','-r',$apk)"));
 assert.match(script,/baseline\.profm/);
 assert.match(script,/INSTALL_PROFILE/);
 assert.match(script,/'speed-profile'/);
 assert.doesNotMatch(script,/'pm','clear'|'uninstall'|'speed'|'logcat','-c'/);
 assert.match(legacy,/@\('-f','0x10008000'\)/);
 assert.doesNotMatch(legacy,/--activity-new-task/);
});
