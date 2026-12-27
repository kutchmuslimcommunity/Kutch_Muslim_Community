# KMC Project FLASH — V60 final engineering audit

**Disposition: audit candidate, NOT production certified.** This report distinguishes measured prior device results from fresh host verification. No production Kotlin, UI, Firebase backend/rules, permissions, approval logic, data, authentication, Safety or Family Tree changes were made. No deployment or production load test was performed.

## Baseline and scope
The latest V59 complete project is based on the user's actual `Kutch_Muslim_Community(20261206-143753).zip`. All 368 Kotlin files under production `src/main/java` (app and core modules) were directly compared byte-for-byte with the actual upload; all match. V60 makes only two precise test corrections in one file, plus audit tooling and documentation. The complete archive inherits V59's exclusion of regenerable caches/build outputs, earlier benchmark archives and nested update ZIPs; it retains the actual source and resources. Use the update-only archive on the existing project to retain local changes.

## Fresh host verification
| Check | Result |
|---|---|
| V59 baseline Node source suite, rerun | 303/341 passed; 38 failed |
| V60 Node source suite | 305/341 passed; 36 failed |
| Login diagnostics source tests | 6/6 passed, including two corrected tests |
| SQLite migration routes/constraints | 5/5 passed |
| Firebase JS syntax, independent `node --check` per top-level JS file | 199/199 passed |
| Direct Firestore client source scanner | 2 flagged blocker paths; 10 review entries |
| Prior V59 integration archive integrity and stage count | 7/7 completed execution, reviewed separately |
| Android compilation / PowerShell execution / fresh V60 physical device | Not available on audit host |
| Backend unit/emulator and deployed rules | Not run; dependencies not installed, no deployment |

No failed assertion was suppressed, deleted or relabeled as passed. Two obsolete assertions were updated to test the actual mandatory Auth/App Check token retrieval including both initial and retry paths, and the actual bilingual diagnostic resource locations. The other 36 unresolved failures remain executable. `V60_REGRESSION_TRIAGE.csv` records the first failing check for each of the 38 original failures with its initial classification and follow-up. This is first-failure triage, not proof that every later assertion in those modules is obsolete or safe; module-load failures may conceal additional checks. The 305/341 ratio is not an application readiness score.

## Prior physical-device evidence: V59 on Redmi A7
The supplied consolidated V59 archive and all seven child archives were reopened. Seven stages ran for 2,219.4 seconds (37 minutes); no fatal stage exit. The navigation entry median was 55.5 ms, Home return 65.5 ms, exact Home position and feature anchor 8/8. Cold authorized Home observations: 3,869 / 1,050 / 1,007 ms (median 1,050). Scroll: 24 observed position changes, 2,274 reported frames, zero janky frames on small tested lists. Cache: 22 decoded reuse hits; zero signed or inline photo attempts during the recorded photo visits. Directory calls: 31 starts, 23 successes, eight failures. Peak measured PSS 188.9 MiB. Search: 32 local filter samples, limited/empty data. See `V60_PRIOR_DEVICE_EVIDENCE.json` and original V59 reports. These timings are entry/frame callbacks, cache operations and small-sample measurements; not TTFD, fresh download speed, long-session stability or a comparison with commercial apps. The earlier live V53.1 concurrency result is evidence for one overlapping totals call (3 consumers, 1 physical request), not all traffic.

## Release blockers and unresolved work (no production changes authorized here)
1. Direct legacy Masjid Firestore reads: `features/home/HomeMasjidRepository.kt:54` and `features/home/NearbyMasjid.kt:105`. Bundled `security/staging/firestore.rules:161` explicitly denies direct masjids reads/writes; the actual deployed production rules were not queried. Verify callable-only behavior and reconcile fallback safely; do not grant broad read access. This is a source contract conflict, not proof of a production breach.
2. Job vacancy and Ambulance `NOT_FOUND`: V59 recorded eight endpoint failures; `functions/index.js` contains an export for `listCommunityPublicListingsV2`, which does not prove deployment, enablement or caller configuration. Check existing production callable availability, region, flags and access using read-only diagnostics. Empty institution datasets and unshared donor photos must be separately verified, not fabricated or silently treated as passes.
3. Current startup actively verifies server session before protected Home; `app/startup/KmcStartupGate.kt` is present but not wired into current navigation. Do not bypass Auth/App Check or claim cold offline Home. An explicitly approved bounded verified offline session design plus runtime revocation/reboot/account switch tests are still required. Current navigation observes sign-out; direct UID transition and late-result races need targeted runtime tests. Startup also enables Firestore cache indexing in `KmcApplication.onCreate`, not the deferred pattern an older test expects.
4. Home currently sets stats to null on refresh/filter changes, with generation/UID callback guard; same-filter stale display target not demonstrated. Institution screen starts three category syncs and totals concurrently. Preserve approved functionality until a measured and explicitly scoped change is agreed. Existing 18 WebP assets and matching older PNG resources need resource-selection and size verification, not blind removal.
5. Room v4 SQL migrations pass synthetic host SQLite tests. Legacy JSON directory snapshots still serve current paths; normalized Room observable source, indexed large-data paging and server revision/tombstone delta feeds are not fully implemented. Current account-scoped decoded cache and authorization checks are useful but not full offline policy certification. Test real Room migration on device, expiry, deletion, authorization revocation and account separation including two members sharing a mobile.
6. Real large datasets, English/Gujarati matching and typing on physical devices, full UI/navigation/feature regression, fresh photo download, owner/private media and cross-account isolation remain unverified. Family Tree source is frozen; only non-mutating regression testing is appropriate. No synthetic records should be written to production.
7. Battery Saver, thermal and unrestricted prefetch recovery, sustained battery and network data usage, 60–120 Hz scrolling, endurance and leak testing, budget/mid-range/flagship comparisons and Macrobenchmark/Perfetto remain outstanding. ADB metrics are not a substitute for traces or generated representative profiles. Release build/signing, valid production App Check, backend unit/emulator and controlled capacity/load/cost tests remain separate gates. No claim of 10M/100M user readiness.

## Run on Windows
Back up V59. Extract the update ZIP into the existing project root. Use Python 3 and Node installed on the PC. To reuse the actual prior V59 evidence (no new phone test) and compile the release variant without installing it:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_final_v60.ps1 -ReuseIntegrationReport .\tools\integration-results\V59-20261206-201836-98c10331.zip -BuildRelease
```

Or, to rerun the existing read-only integrated device tests on a dedicated USB phone:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_final_v60.ps1 -BuildAndInstall -BuildRelease -TestOffline -TestTrim -Runs 2
```

Keep the phone signed in, unlocked, no Safety tracking or pending saves. Radio testing requires USB and restores original settings where possible; manually verify after disconnect. For Battery Saver separately use an unmetered Wi-Fi network and wireless ADB with the existing V58 benchmark (no `-TestOffline`). The wrapper records host results, prior/fresh device report and release build status; exit 2 is expected while unresolved source checks remain. It cannot certify the missing runtime gates. No data clearing, Firebase deployment or release APK installation. Upload `tools\final-results\V60-*.zip`. For host-only cross-platform audit use `python tools/audit_release_v60.py --out tools/final-results/host-only`. Neither command fixes production blockers.

## Rollback and scope
Restore the original `tools/login_appcheck_contract.test.cjs` and remove V60-only scripts/docs if needed. All production files remain unchanged. The project remains an engineering audit candidate until the unresolved test and runtime gates are separately addressed. Review the full checklist in `docs/performance/PROJECT_FLASH_STANDARD.md`.
