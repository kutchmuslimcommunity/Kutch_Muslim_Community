# V59 — Whole-App Integration & Stability

## Baseline and reconciliation

Primary input: `Kutch_Muslim_Community(20261206-143753).zip`, the user's actual uploaded project snapshot. It contains 12,974 non-directory ZIP entries (including generated build output and dependencies). Compared against the earlier V58 complete-project reference: all 1,567 reference paths are present, 1,565 are byte-equivalent by size and CRC, and the remaining two are local IDE XML files. No V49–V58 source replacement or re-merge is needed. The actual project additionally contains Room schema exports for v3 and v4, startup/FLASH utility files, original benchmark scaffolding, artwork, instructions, and backups. Preserve them. The actual V56 `$homeNode` fix and retired instrumentation-test backup are already present.

`AGENTS.md` and `docs/performance/PROJECT_FLASH_STANDARD.md` were inspected. The user's project is the baseline; the old reference ZIP was used only for comparison. The implementation changes only tools/documentation. Existing Kotlin, Gradle, resources, manifests, Room schema, Firebase files, rules, authorization, business logic, Family Tree, and approved UI are unchanged. Some older source artifacts (including the offline Home lease/gate and FLASH resource policy) are present but no external references to those entry points were found in the inspected app sources; this is not evidence that the offline session policy is active. Room v4 declares reserved FLASH tables but exposes no flashDirectoryDao; no new DAO or migration is introduced.

## Changes
- Add `tools/benchmark_integration_v59.ps1`: run seven bounded existing benchmark stages in separate Windows PowerShell processes; build/install only in startup/navigation when requested; use same selected device; package fresh child ZIPs plus stage CSV/summary; stop on fatal exit, invalid/missing report, or unconfirmed restored device settings; distinguish completed execution from acceptance. No instrumentation APK needed.
- Update `tools/benchmark_adaptive_v58.ps1`: allow Battery Saver test on physical phones using wireless ADB as well as USB, while retaining emulator exclusion and original setting restoration. Offline radio tests still require USB.
- Add `tools/v59_room_migration_test.py`: host SQLite checks of actual migration DDL from v1, v2 and v3 to v4 using exported schemas; test preservation, foreign keys and idempotence; no device data touched.
- Add `tools/v59_integration_contract.test.cjs`: six source-level checks of integration runner and wireless saver guard.
- Add this handoff and `V59_ACTUAL_BASELINE_MANIFEST.json`.

## Windows usage
Back up the current project. Extract UPDATE ONLY into the existing project root and replace matching files. Keep Redmi A7 unlocked, online, signed in, no active Safety tracking, pending saves or unsaved forms. Use a dedicated USB physical phone for the full command:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_integration_v59.ps1 -BuildAndInstall -TestOffline -TestTrim -Runs 2
```

The seven stages: startup/navigation; photo cache; directory network/offline; list scrolling/search; background/recovery; memory/CPU; adaptive prefetch. V53.1 deliberate instrumentation overlap is not rerun. The first stage performs optimized debug build/install and tries profile installation/compilation; subsequent stages reuse the installed build. Stages restart/navigate the app as appropriate. `-TestOffline` changes airplane mode/Wi-Fi temporarily and checks restoration. `-TestTrim` injects optional memory pressure. `-TestBatterySaver` is optional and can be added if the phone supports it; begin with saver off. If using wireless ADB, omit `-TestOffline` (to avoid losing the ADB connection). For a targeted saver retest after V59, on an unmetered network and unplugged from USB power:
```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_adaptive_v58.ps1 -TestBatterySaver -Runs 2
```

Upload `tools\integration-results\V59-*.zip`. Inspect each nested stage's metrics/limitations; `COMPLETED_REVIEW_REQUIRED` does not mean all checks passed. If a host or device disconnects during radio or saver changes, check device settings manually before restarting. Do not clear app data, uninstall or deploy Firebase.

## Host verification
- Unmodified actual baseline: 297/335 Node source checks passed, 38 failed.
- V59: 303/341 Node source checks passed; same 38 failure names, none newly introduced. No old check removed or marked passed.
- Targeted V49–V58 source checks: 90/90 passed.
- New V59 source checks: 6/6 passed.
- Current Room migration host SQLite checks: 5/5 passed.
- Firebase `npm run check` (syntax-only): exit 0. No backend execution, emulator or production load test.
- Android compilation, PowerShell execution, physical device integration and actual battery consumption: not verified here. Windows PowerShell is not available in the host environment. No new performance claims.

## Release gates and risks
The 38 old test failures need review before any final certification. Some refer to obsolete DAO, earlier resource/source layout or superseded UI/approval behavior, but not all have been individually adjudicated; passing focused tests does not establish full regression safety. V59 preserves the actual source; this is not a bug-fix release for the older missing Job vacancy and Ambulance endpoints, empty institutions, unshared Blood Donor photos, or cold offline startup. Actual record matching on nonempty large datasets, Gujarati typing/device rendering, private/owner media, revocation, UID/account-switch isolation, session expiry, full authentication/registration, pending saves, Safety tracking, long-running stability, real thermal and energy, and multiple device tiers remain release gates. No full V60 certification or 100M capacity claim.

## Packaging
The full archive retains all original non-generated project files and local source additions plus V59 updates; it omits regenerable build output, Gradle/Kotlin caches, node_modules, earlier benchmark result folders, and four nested update ZIPs. Original upload remains unchanged. Existing `local.properties`, project settings, assets, backups, Room exports and backend sources are retained. The update ZIP contains only the changed/added files (root-relative), with no removal operations. Rollback by restoring the original V58 benchmark script and removing the V59-only tooling/docs.
