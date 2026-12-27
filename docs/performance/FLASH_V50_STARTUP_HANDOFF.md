# V50 FLASH startup source candidate

Base: KMC_FLASH_V49_TO_V60_PROGRESS_PROJECT_HOTFIX1.zip plus the previously delivered SpecializedProfileSchemaTest.kt Hotfix 2. Existing project only. No production deployment. All Firebase functions, rules, authentication core, registration, Family Tree, and Room schema unchanged.

## Implemented
- Native AndroidX SplashScreen (existing launcher icon, Home blue, no forced delay).
- Firestore automatic cache index setup deferred until after two Compose frames, executed on IO. Main App Check initialization and durable profile worker recovery remain essential. Existing lazy recovery/admin Firebase apps and optimized release build retained.
- Existing server sign-in status remains authoritative. Startup screen does not compose login or authenticated navigation during verification. Prior verified login/activation creates private account-hashed, same-boot lease for a **read-only unfiltered aggregate community total only**. It lasts at most 12 hours from verification; saved total also max 12 hours. No name, photo, contact, private profile, directory or feature navigation before server verification. No lease from merely possessing a Firebase UID. Unknown boot count, reboot, account mismatch, expiry or large clock drift fail closed. A disconnected device cannot receive revocation; this limited exposure is the deliberate tradeoff. Local lease is not a server access token. Logout/account switch/known denial invalidate it. No lease refresh from offline data. No Firebase requests while connectivity is unvalidated at startup; connectivity callback triggers revalidation, with 12-second verification deadline, foreground transient retry and manual retry. Ambiguous credential errors clear preview and require fresh verification. This is intentionally not unrestricted offline Home; V51–V56 local authorized feature integration is still needed.
- ReportDrawnWhen markers for first useful saved preview or verified Home data; login reports when composed. TTFD for a resumed account may represent aggregate preview, not full Home; benchmark separately waits for verified Home marker. No invented timing results.
- ProfileInstaller dependency and small source-authored seed baseline/startup rules. These are NOT generated ART profiles. Optional separate macrobenchmark test module with release-like target; disabled by default to minimize normal Gradle risks. Real generator and cold/warm startup benchmarks require physical-device verification. Release-like test variant retains Play Integrity, so test signing/distribution must satisfy existing App Check. No disabling integrity.

## Checks performed
12/12 host Kotlin assertions passed on actual lease policy; 4/4 new source checks passed. Selected existing source checks: 29/31 passed; same two failed titles as Hotfix1 baseline (client distinguishes Auth and App Check token failures without logging secrets; bilingual login errors have matching labels). No Android SDK/Gradle distribution/device available here; Android compilation, JUnit suite, R8, actual profile generation and benchmarks remain unverified. No performance certification.

## Windows steps
Back up existing project, merge updated files (or use patch ZIP); don't clear data. From project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:installDebug
```

Test login, activation/recovery, Home, existing modules; login online, wait for unfiltered statistics, force-stop, switch airplane mode, reopen, verify saved total and no private navigation, reconnect and confirm automatic full Home. Repeat with no cache, expired lease, reboot, explicit denial, same-mobile different UIDs, logout. Reboot intentionally requires online verification. Check release:

```powershell
.\gradlew.bat :app:bundleRelease
```

## Profile generation and benchmark (dedicated authorized API 33+ test device/account)
Use an authorized test installation with compatible debug signing and valid existing Play Integrity configuration; don't uninstall a production app or change production integrity settings. For generation the optional target disables optimization to collect original descriptors, for benchmarking it is optimized. Gradle variant/API compatibility is unverified in this environment.

```powershell
.\gradlew.bat -PkmcEnableBenchmarks=true -PkmcGenerateProfiles=true :macrobenchmark:connectedBenchmarkAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.kutchmuslim.enterprise.benchmark.StartupProfileGenerator'
```

Locate generated baseline/startup text in macrobenchmark/build/outputs, review profile contents, then replace the seed app/src/main/baseline-prof.txt and startup-prof.txt with actual generated outputs. Do not claim generation if missing. Rebuild and run:

```powershell
.\gradlew.bat -PkmcEnableBenchmarks=true :macrobenchmark:connectedBenchmarkAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.kutchmuslim.enterprise.benchmark.StartupBenchmarks'
```

Use same signed test account and synchronized Home, network, device, thermal state and build settings. Capture JSON and Perfetto traces. Macrobenchmark failures on App Check or missing Home are real test blockers, not grounds for bypass. Compare cold/warm startup and verified Home reach, report P50/P95/P99 and sample sizes. Ten iterations are a smoke baseline, use larger samples for tail estimates. Review installed profile artifacts and release regression checks before marking V50 complete. See official Android guidance: https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile and https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview.

## File integrity
1493 unchanged files, 11 modified, 14 added, 0 deleted. 249 protected paths verified unchanged.

Changed paths:
- `app/build.gradle.kts`
- `app/src/benchmark/AndroidManifest.xml`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/baseline-prof.txt`
- `app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/MainActivity.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/app/startup/KmcStartupGate.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/app/startup/OfflineHomeLease.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/app/startup/OfflineHomeLeaseStore.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/app/startup/StartupConnectivity.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcLoginScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt`
- `app/src/main/res/values/themes.xml`
- `app/src/main/startup-prof.txt`
- `app/src/test/java/com/kutchmuslim/enterprise/app/startup/OfflineHomeLeaseTest.kt`
- `app/src/test/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchemaTest.kt`
- `docs/performance/FLASH_IMPLEMENTATION_STATUS.md`
- `docs/performance/FLASH_V50_STARTUP_HANDOFF.md`
- `macrobenchmark/build.gradle.kts`
- `macrobenchmark/src/main/AndroidManifest.xml`
- `macrobenchmark/src/main/java/com/kutchmuslim/enterprise/benchmark/StartupBenchmarks.kt`
- `settings.gradle.kts`
- `tools/flash_v50_startup.test.cjs`
- `tools/kotlin/flash_v50_lease_checks.kt`
