# V55 — Directory scrolling, search and filtering

Baseline: KMC_V54_1_NAVIGATION_COMPLETE_PROJECT.zip. Apply UPDATE ONLY over the current existing project to preserve local V53.1 test fixes. No backend deployment, data clearing, database migration or uninstall.

## Changes
- Jobs: prepare normalized query terms once per applied filter; skip inactive field construction; avoid repeated phrase padding and digit list allocations. Preserve NFKC, ROOT locale, Gujarati digit handling, aliases, numeric token boundaries, duration rules, AND matching, own profile separation, result order and existing pagination.
- Blood: immutable current snapshot; one ID-to-first-position map per snapshot; same 2-before / 10-row photo window, distinct UID ordering and authorization request path. Memoize facet options. Index construction is additional O(n) work/storage per changed snapshot.
- Matrimonial: stable list content type, reuse own-first displayed list and counts, memoize filter choices while open, avoid unnecessary translation lookups on raw search matches, use incoming UID set for page replacement (same order and dedup semantics).
- Institutions: reuse facet options while open; stable content type. Existing rank/filter/location rules unchanged.
- Aggregate logs KMCListPerf contain no query text, member IDs, record values or photos. Settled positions are sampled after scrolling, not on every animation frame. Existing row keys retained.

## Verification
`bash tools/run_v55_list_smoke.sh` uses actual Kotlin models and catalogs plus a renamed V54.1 candidate matching reference in tools only. 20 query variants × 150 synthetic rows matched exactly and in order. 416 blood window checks passed. Example host median (3 repeats): 5000 candidate rows, 77.50 ms baseline vs 25.90 ms V55. 10000 synthetic blood rows, 500 windows: 61.88 ms baseline vs 1.13 ms V55 (excludes index construction). Host timings vary, not device or network/render timing. 40 selected Node contract tests passed; existing pagination contract was updated to reference the prepared-filter API. No full Android build or PowerShell execution available here.

## Device test
Dedicated unlocked, online signed-in test device, no Safety tracking, unsaved forms or pending saves. Run from project root:

```
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_lists_v55.ps1 -BuildAndInstall -Runs 2 -ScrollSwipes 4
```

Eight scroll sessions, up to 32 gestures, across Jobs, Matrimony, Blood and institutions. Search attempts in Matrimony and institutions use only a temporary synthetic query if a verified empty field is found; clear exact synthetic text and restart process between search tests. No data writes, radio changes or test APK. Report `tools\scroll-results\V55-*.zip`. Profile verification is optional and reported separately. Unresolved fields or position samples are inconclusive; if test aborts, upload partial report. Scroll position change may include headers, so small real directories are not a large-list test. Filter timings measure calculation, not pixels. Real Jobs advanced filtering and Blood facet dropdown UI are not automated; synthetic candidate and blood window logic is covered on host. No new records, server-side search or pagination policy changes. The filtering pass remains synchronous over loaded data, not a full async/indexed database search architecture. Full regression, actual Android render and large real-directory testing pending.
