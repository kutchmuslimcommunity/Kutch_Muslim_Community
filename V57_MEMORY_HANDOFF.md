# V57 — RAM and CPU: optional cache pressure

Baseline: KMC_V56_BACKGROUND_COMPLETE_PROJECT.zip, with the known `$home` -> `$homeNode` benchmark correction. Apply the root-relative update-only ZIP to the existing project (back up first); the full ZIP has the `Kutch_Muslim_Community/` folder. No source deletion, Firebase deployment, Gradle clean, uninstall or app-data clearing.

## Scope
- Android memory callbacks trim only already-initialized optional caches. Ordinary UI-hidden events halve redundant decoded pages; preserve bitmap cache entries on that event. Legacy low/background pressure halves both types; critical/strong pressure evicts cache entries. Unknown pressure levels are ignored. Capacity is not permanently reduced. Active UI-held references are never recycled, and account/lease checks, authoritative Room/disk data and the existing live matrimonial cache are untouched. This can increase future decoding and, following stronger pressure, may require a fresh authorized photo retrieval if a disk thumbnail is unavailable.
- Institution account cache filenames retain the same SHA-256 UTF-8 lowercase hexadecimal hash, using the existing allocation-light implementation.
- `KMCMemoryPerf` logs aggregate cache entry/KiB counts, elapsed microseconds, and available cumulative process CPU and ART GC counters at memory callbacks; no member details. No forced GC or network access in trim hooks.
- Earlier V56 benchmark's PowerShell `$HOME` name conflict corrected, without changing V56 application logic. Local manual changes outside this archive aren't known; use update-only.

## Device test
`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_memory_v57.ps1 -BuildAndInstall -TestTrim -Runs 2`

Dedicated USB Redmi A7, unlocked, online, signed in; no active Safety tracking or pending saves. Profiles are attempted but not required. The test opens Jobs/Career, Matrimonial, Blood, and Institutions, samples PSS/RSS and same-process CPU ticks during settled windows, backgrounds the app, optionally requests legacy memory pressure, resumes and revisits directories. No radio changes. If Android rejects legacy trim requests or `/proc` access, report marks them unavailable/inconclusive, not zero. Natural UI-hidden callback is not guaranteed. GC counters are cumulative at pressure callbacks only. Evicted cache KiB are not guaranteed PSS reduction. Recovery visits don't certify data accuracy or complete visual rendering.

Report: `tools\memory-results\V57-*.zip`. To resume an installed build, omit `-BuildAndInstall`.

## Host verification
12 V57 Kotlin behavior checks + 8 prior V52 repository checks passed using `kotlinc` on `MemoryPressurePolicy.kt`, `LocalDirectoryRepository.kt` and the relevant `tools/v57_memory_smoke.kt` or `tools/v52_repository_smoke.kt`. Selected 39 Node source contract checks passed (V57, V56, V52, V51, V51.1, V50). These do not compile Android code. Android SDK, ADB device and Windows PowerShell execution not available here. Whole-app RAM/CPU gains, bitmap pressure delivery, background recovery, battery and full security/feature regression remain to be tested on device.
