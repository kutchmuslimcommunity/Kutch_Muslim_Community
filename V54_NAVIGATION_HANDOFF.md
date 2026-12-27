# V54 — Home navigation performance, first phase

Baseline: KMC_V53_1_NETWORK_COMPLETE_PROJECT.zip. Use the root-relative UPDATE_ONLY ZIP to overlay the existing project, so local V53.1 benchmark fixes and legacy test backup remain intact. The full archive is built from the supplied V53.1 archive, not a copy of the user's Windows workspace; changes made locally after V53.1 are not included.

## Scope
- Home LazyColumn now has keyed welcome/news/statistics, feature heading, and five lazy two-card rows rather than a single eagerly composed grid. Existing card implementation, ordering, labels, images, margins and routing are retained. Visual parity must still be checked on Android.
- Retain only primary Home LazyListState in the verified-UID navigation scope, not private member data, dialogs, filters, or offscreen screens. Recreated on verified UID change. No new persistence across app process death. Existing destination screens, listeners, Home data refresh, session verification, rules, network policies, and data formats unchanged.
- Add bounded navigation event timer for four test directories and Home. Logs only whitelisted route labels, elapsed time and integer list coordinates. No member IDs, data or screenshots. Entry commit is next frame callback after target entry effect, not displayed pixels or finished remote data.
- Benchmark exercises Home button and Android Back return, reports coordinate match at sample time and Home accessibility title. Optional profile install/compilation does not abort navigation measurements. No instrumentation APK, database clearing, or network radio changes. If Back callback is not observed, report is incomplete; do not infer missing data.

## Run from the existing project root

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_navigation_v54.ps1 -BuildAndInstall -Runs 2
```

Keep dedicated phone connected via USB, signed in, online, unlocked, without active Safety tracking or unsaved/pending work. Upload `tools\navigation-results\V54-*.zip`. If build is already installed, omit `-BuildAndInstall`; profile state then unverified. No Firebase deployment or app data clear.

## Validation
Pure Kotlin JVM smoke checks (navigation timer and unchanged feature order) passed. Selected Node source regression tests (V49–V54) 52/52 passed. Android SDK/Gradle Android compilation and Windows PowerShell/device runs not available here. No evidence yet of navigation latency improvement, visual equivalence, Home coordinate restoration on device, or universal destination state retention. The older V53.1 locally repaired benchmark script is not in the update-only ZIP; the full archive retains the supplied baseline version. V54 does not implement all-page state retention, global recomposition changes, Home data caching policy changes, or full security regression.
