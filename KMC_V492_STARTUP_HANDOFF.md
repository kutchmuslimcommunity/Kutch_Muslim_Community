# V49.2 — Production startup optimization candidate

Baseline: KMC V49.1. Real-device observed results: before full ART compilation cold launch P50 1828 ms, cold Home draw P50 1944 ms, warm launch P50 177 ms, warm Home draw P50 825 ms, hot resume P50 119 ms. After full ART compilation cold launch P50 819 ms, cold Home draw P50 1573 ms, warm launch P50 177 ms, warm Home draw P50 890 ms, hot resume P50 120 ms. Full ART speed compilation is diagnostic, not a production delivery mechanism.

## Changes
- `app/build.gradle.kts`: AGP 9.4.1 optimization DSL enables R8 and resource shrinking for release; opt-in `-PkmcStartupBenchmark=true` optimizes the existing debug build and disables its debugger while retaining debug signing and debug App Check factory. Ordinary debug remains unchanged. Release remains Play Integrity and is not installed by the test script. Explicit ProfileInstaller dependency 1.4.1 (Gradle can resolve a newer transitive version).
- `app/src/main/baselineProfiles/{baseline-prof.txt,startup-prof.txt}`: narrowly scoped, source-derived seed profile rules, not generated from runtime traces. Actual packaged rule coverage and DEX layout need verification. Library profiles are merged by AGP.
- `app/src/main/keepRules/rules.keep`: preserve persisted ProfileSaveWorker constructor and class identity.
- `tools/benchmark_startup_v491.ps1`: correct warm launch flags (`-f 0x10008000`).
- `tools/benchmark_startup_v492.ps1`: assemble release and test APK, check binary profile and R8 mapping existence, in-place debug-signed installation, explicit baseline profile install, speed-profile compilation, invoke existing 30-run benchmark and archive results. No full speed compilation, uninstall, clear data or Firebase deployment.
- `tools/v492_startup_contract.test.cjs`: static checks. Combined V49/V49.1/V49.2 contract tests: 10/10 passed.

## Run on Windows
Back up V49.1, extract this ZIP into the existing project, connect one unlocked authorized test device with the existing debug-signed app signed in. Do not run with active Safety tracking, unsaved forms or pending saves.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_startup_v492.ps1 -Runs 10
```

Upload the V492 report ZIP printed at completion, including on failure. If release build or profile artifact check fails, stop and report; do not bypass it by uninstalling or clearing data. The test APK is not a production release and must not be distributed. Existing Firebase rules, functions, Android manifest, Kotlin source and data policies are unchanged byte-for-byte. No session verification bypass. Android compilation, profile packaging, PowerShell execution and real-device behavior are not verified in the authoring environment. Production release testing needs the real signing/Play Integrity setup, all feature regressions and security tests. Source-derived profiles may need refinement using measured Macrobenchmark profiles. A successful profile installation and compilation command does not prove every seed rule is used. Performance targets remain provisional.

## Rollback
Rebuild the ordinary debug variant without the opt-in property and install using `adb install -r app/build/outputs/apk/debug/app-debug.apk` with the same signing certificate, or restore V49.1 from backup. Do not uninstall or clear data. For release rollback restore V49.1 build configuration and keep existing signing. No production rollout before regression validation.
