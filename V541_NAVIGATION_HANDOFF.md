# V54.1 — Targeted Home scroll restoration and navigation benchmark

Baseline: KMC_V54_NAVIGATION_COMPLETE_PROJECT.zip. The V54 device report shows 8 directory entries measured (53–82 ms), 7 Home commit measurements, 5 exact raw positions, 2 same-index/different-offset positions, and one Home title confirmed without commit/geometry markers. The two mismatches are both in the variable-height statistics item (index 2). This is consistent with the initial loading placeholder replacing the full statistics content, but the original report cannot prove causation. The final Android Back result may be an entry-effect timing/observation gap; it is not proof of failed navigation.

## Changes
- Capture numeric Home raw coordinates and the first visible stable feature heading/row before departure, prefer the stable visible anchor when restoring, with raw coordinates as fallback. Existing keys, feature order, layout, user actions, data refresh and Firebase logic are not modified.
- Store only a single session-scoped bookmark and one return correction; `remember(verifiedUid)` resets these on UID change. No private content or persisted scroll history is added. On Home return request position during the next layout and attempt correction on news/statistics readiness transitions for at most 900 ms. A touch or active scroll cancels further correction; no events are consumed. Exact raw offsets cannot be guaranteed when item geometry changes. No correction after the window. This approach intentionally favors stable visible features over a raw offset inside variable-height content.
- Independent root top-route marker and Home geometry sample at 1200 ms supplement the unchanged entry commit probe. Missing commits remain missing; a top marker and accessibility title are not presented as a latency measurement. Numeric logs only. Benchmark stops if Home title cannot be verified, but records missing timing/geometry separately rather than classifying it as failed navigation.
- New benchmark runs three process-cold online starts by default, reports authorized Home draw and session verification when observed, then eight directory navigation observations (four via Home, four via Android Back). Measures raw and feature-anchor geometry separately. Profile installation uses include-stopped-packages and is optional; does not install instrumentation, clear app data, or change radios. No pixel-level display measurement.
- Destination state and refresh behavior remain unchanged: changing these would require additional per-page regression and authorization testing. No change to startup authorization policy or speed-profile configuration. No assumption that V54.1 fixes slow server verification.

## Run from the existing project root

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_navigation_v541.ps1 -BuildAndInstall -Runs 2 -StartupRuns 3
```

Use update-only ZIP on the existing project to preserve local V53.1 script fixes and the legacy Room test backup. Keep a dedicated phone connected by USB, signed in, online and unlocked; no pending saves, active Safety tracking, or unsaved work. Accept device install prompt if shown. Upload `tools\navigation-results\V541-*.zip`. This includes results.csv, SUMMARY.txt and startup-results.csv if startup observations were collected. If compilation fails, send exact output; do not uninstall or clear data.

## Validation and limits
12 host Kotlin assertions passed, covering anchor conversion, raw fallback, one-use session bookmark, overwrite, cancellation, scrolling and time bound. 56 selected Node source checks (V49–V54.1) passed. Android SDK and Windows PowerShell execution are unavailable here. The Compose changes and script are not Android-compiled or device-tested. Actual anchor stability, visual parity, predictive Back behavior, and cold startup performance remain pending. Older complete-project baseline is not the user's local working directory, so local-only changes are not included in the full archive. No Firebase/backend, Room schema, permissions, approvals, Family Tree, auth implementation or destination files modified.
