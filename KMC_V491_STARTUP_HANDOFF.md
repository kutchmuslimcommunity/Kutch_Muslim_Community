# V49.1 — FLASH startup overlap + automated device benchmark

Base: V49 complete project. Android-side startup changes only; no Firebase deployment, backend, security rules, manifest permissions, database schema, authorization policy, approved UI design, Family Tree, or feature/business logic changes. No new dependency or release optimization settings. A verified, active server response remains mandatory before Home on each new Activity restoration. Existing OTP, login, explicit sign-out and retry behavior remain in place. The current policy still needs connectivity to verify a restored session.

## Changes
- `MainActivity.kt`: start the existing session restore in an Activity-lifecycle coroutine before Compose setup for a persisted account. Share the same repository and deferred result with navigation. Record activity-resume and first authorized Home draw elapsed time (no account identifiers).
- `KmcNavigation.kt`: consume the early verification once, validate its current account UID, preserve the full verifier for retry and mismatched results, retain the existing Home gate. Record navigation's remaining verification wait.
- `MemberLoginRepository.kt`: add timings for the unchanged mandatory token preflight and member verification callable (including the existing retry when used). No authentication logic changes.
- `KmcHomeScreen.kt`: invisible first-draw instrumentation on the existing Scaffold; callback checks the current UID before logging. Does not mean all Home data is loaded or fully interactive.
- `HomeRepository.kt`: move the existing statistics cache read/parse to Dispatchers.IO, retaining expiry, query, filtering and fallback behavior. Recheck UID after the suspended read.
- `tools/benchmark_startup_v491.ps1`: automated repeatable Windows ADB startup testing, no global log clearing, no credentials/data removal, no permission/network changes. Cold force-stop launch, requested warm task recreation, requested hot background/resume; group by Android's reported LaunchState rather than assuming the desired state. Record launch and first authorized Home draw separately; capture memory/frame diagnostics and P50/P95. Report saved even on failed startup. A dedicated test phone must be unlocked, connected, signed in, and not running Safety tracking or pending/unsaved work. Force-stop/task clearing interrupts in-flight work. Hot resume confirms onResume and process identity, not a new Home draw. The script does not perform OTP, account switching, offline/revocation testing or all-feature regression.

## Windows run
Back up V49, extract V49.1 into the existing project location, open PowerShell at the project root, and run:

```
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_startup_v491.ps1 -BuildAndInstall -Runs 5
```

If multiple devices are connected, add `-Serial <serial>` as shown by `adb devices`. It builds the existing debug variant, installs in place using `adb install -r`, then runs 15 startup attempts (stops and reports on first unconfirmed launch). No Firebase deployment or uninstall. Use the same signing key as the installed build. If installation fails, do not uninstall/clear data. If ADB launch has no valid Home marker, the report will not mark the run as successful. Share the generated `tools\startup-results\<timestamp>.zip` or `SUMMARY.txt`. To run on an already installed V49.1, omit `-BuildAndInstall`.

## Verification / limitations
- Existing selected source-level tests on V49: 43/49 passed; 6 pre-existing failures. Same 49 selected tests on V49.1: 43/49 passed, same failing test names. Four additional V49.1 source checks passed (47/53 overall).
- No Android SDK/Gradle build or physical device available here; Windows PowerShell/ADB script execution also not available. These are source contract checks, not runtime or security certification. Real-device performance must be measured; do not freeze the milestone until build and device results are satisfactory.
- V49 reference was a single cold launch: 2381 ms TotalTime, 257 ms application init, 1118 ms session restore. Not a median; V49 lacks the first Home draw marker. Compare on the same physical phone/network/build type. V49.1 Home marker measures Activity.onCreate to first authorized draw, not Activity launch or completion of all network data. No sub-second guarantee under mandatory server verification. Release/R8/Baseline Profiles remain separate work after debug regression testing.
