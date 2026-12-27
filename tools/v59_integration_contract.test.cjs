'use strict';
const {test} = require('node:test');
const a = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const script = read('tools/benchmark_integration_v59.ps1');
const saver = read('tools/benchmark_adaptive_v58.ps1');
test('integration runs exactly seven existing child scripts', () => {
  const stages = [...script.matchAll(/Script='([^']+\.ps1)'/g)].map(m => m[1]);
  a.equal(stages.length, 7); a.equal(new Set(stages).size, 7);
  for (const stage of stages) a.ok(fs.existsSync(path.join(__dirname, stage)));
});
test('build is limited to first stage and child process exits are checked', () => {
  a.match(script, /\$stage.Name -eq 'StartupNavigation' -and \$BuildAndInstall/);
  a.equal((script.match(/\$arguments\+=@\('-BuildAndInstall'\)/g)||[]).length, 1);
  a.match(script, /& \$psExe @arguments \| Out-Host\s*\$exitCode=\$LASTEXITCODE/);
  a.match(script, /CHILD_FAILED/);
});
test('report requires fresh archive and a summary, and records unrun stages', () => {
  a.match(script, /\$before -notcontains \$_\.FullName/);
  a.match(script, /\$fresh\.Count -eq 1/);
  a.match(script, /GetEntry\('SUMMARY.txt'\)/);
  a.match(script, /REPORT_MISSING_OR_AMBIGUOUS/);
  a.match(script, /Status='NOT_RUN'/);
  a.match(script, /COMPLETED_REVIEW_REQUIRED/);
});
test('settings are checked after opt-in offline and saver stages; no network toggle over wireless ADB', () => {
  a.match(script, /\$TestOffline -and \(\$Serial -match ':\|_adb\|emulator-'/);
  a.match(script, /\(Read-Setting 'airplane_mode_on'\) -eq \$airBefore/);
  a.match(script, /\(Read-Setting 'wifi_on'\) -eq \$wifiBefore/);
  a.match(script, /\(Read-Setting 'low_power'\) -eq \$saverBefore/);
  a.match(script, /SETTINGS_RESTORATION_UNCONFIRMED/);
});
test('saver permits wireless physical devices but excludes emulators and retains restore', () => {
  a.match(saver, /\$TestBatterySaver -and \(\$Serial -match '\^emulator-'/);
  a.match(saver, /ro\.kernel\.qemu/); a.match(saver, /ro\.boot\.qemu/);
  a.doesNotMatch(saver, /\$TestBatterySaver -and \(\$Serial -match ':\|_adb/);
  a.match(saver, /finally\{[\s\S]*?'set-mode',\$saverBefore/);
});
test('wrapper contains no direct app-data clearing, uninstall, or backend deployment action', () => {
  a.doesNotMatch(script, /\b(?:firebase\s+deploy|adb\s+uninstall|pm\s+clear|assembleDebugAndroidTest)\b/i);
});
