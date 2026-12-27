# V49 — Project FLASH foundation and initial startup optimization

Baseline: supplied `KMC_V48_INSTITUTIONS_COMPLETE_PROJECT(1).zip`. Same project folder, app ID, Firebase project and codebase. No new project. No Firebase deployment. This is an incremental source candidate, not a fully implemented V60 or certified build.

## Implemented

- Permanent `AGENTS.md` and `docs/performance/PROJECT_FLASH_STANDARD.md` govern future features.
- Existing AGP 9.4.1 release DSL now enables optimization (R8 and resource shrinking). Debug unchanged. Release build, keep rules and signed App Check configuration must be verified on device.
- Recovery/admin named Firebase apps created on first relevant use, each installs the build-specific App Check provider and signs out orphaned isolated credentials before use. Main Firebase App Check and ProfileSaveWork initialization stay at startup. Existing login/session verification stays unchanged. Admin cancellation alone no longer initializes the isolated app. Existing recovery/admin OTP behavior needs device regression testing.
- 18 realistic Home PNG assets replaced by same-name 256px-or-smaller lossless WebP in drawable-nodpi. Resource IDs and artwork retained. Asset bytes 5,493,301 -> 1,293,492 (76.45% smaller); actual APK and decoded memory are not measured. Check high-density visual quality.
- Home statistics retain same-filter content during refresh, never display old filter values under new labels, and clear the filter-specific disk value on server permission denial/unauthenticated response. Existing Home statistics cache is otherwise unchanged.
- Institution list synchronizes active category only, with separate totals. Switching categories starts that category's sync. Manual/reconnection refresh generation applies when a category is opened; unopened categories no longer trigger simultaneous full walks. Existing V48 cache, details/editor and server API remain. This does not yet eliminate full pagination of a selected category or totals scans. First-ever open of an unvisited tab may load online.
- Existing ADB smoke measurement script extended for repeated cold and resume tests, percentiles, labels, CSV/JSON, memory and frame output. This is not Macrobenchmark/TTFD. New static FLASH checks integrated into existing CI.

## Verification performed

- 21/21 selected Node source contracts passed (FLASH, recovery isolation, admin/security, offline regression, specialized directory).
- Additional login App Check source suite 4/6 passed; 2 failures reproduced on original V48 (legacy token and localization assertions). Additional recovery UI suite 7/8 passed; 1 failure reproduced on V48 (old repository.sendOtp assertion after coordinator refactor). These checks were not suppressed. Review actual current login and recovery behavior on device, and reconcile stale assertions in a separately reviewed change.
- All 18 replacement WebP files decoded/verified at <=256px. ZIP integrity and file SHA-256 comparison performed. Family Tree, backend functions and security files unchanged. No actual app build, instrumented/device test, PowerShell execution, live backend test or measured latency in this environment (Android SDK, adb and PowerShell unavailable).

## Install / measure on Windows

1. Back up your current project and keep original V48 ZIP. Ideally measure V48 first, on the existing authenticated test account and device. The same updated measurement script can be used against V48 without changing its source.
2. Extract complete ZIP to a temporary folder. Use existing project only: copy changes into `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Remove the 18 replaced PNG files from `app/src/main/res/drawable` (see `V49_FLASH_CHANGED_FILES.json`); otherwise duplicate resource IDs can cause a build error. Copy the 18 WebP files into `drawable-nodpi`. Do not overwrite any local unarchived newer changes without reviewing them.
3. Run from project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:installDebug
.\gradlew.bat :app:bundleRelease
```

Debug smoke only; for release comparisons use a correctly signed test build with the same App Check configuration. Do not clear user data or change live Firebase settings. No Firebase deploy is required for this stage.

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\measure_android_performance.ps1 -Runs 20 -Baseline V49 -Mode cold -Build debug -Network online
```

Repeat with V48, warm/resume, and manually configured airplane/weak network. Use `-Build release` only for an installed release build. Results under `tools/kmc-perf-*` are diagnostic, not release certification. Run longer physical-device Macrobenchmark journeys in future. Do not share private account details.

4. Test normal login, activation, shared-mobile accounts, password recovery OTP, admin OTP, profile save, Home artwork and same-filter refresh, changed filter, offline/internet reconnection, rapid institution tab switching, detail/edit/add/save, totals, nearest-first location and denied access. Confirm Family Tree regression without modifying it.

## Remaining implementation (mandatory; not done in V49)

- Secure offline verified-session restore; actual baseline/startup profiles and Macrobenchmark; full Home repository/local data integration and lazy grid; normalized Room migrations and queryable data; scoped change feeds, tombstones and revision sync; shared authorized media loader and server thumbnails; Jobs/Matrimonial/Emergency/Institutions/Members migration; indexes/geospatial and maintained aggregate counters; broader secure outbox and conflict policy; adaptive low-RAM network/thermal budgets; backend load/cost/rollout and full physical device certification. V48 caching and current startup verification still apply outside the listed changes. No performance or 100M user guarantee.
- Do not merge new cache architectures into feature code. Implement one vertical slice at a time using the permanent FLASH contract, run regression and security checks, then expand. Family Tree changes require separate approval.
