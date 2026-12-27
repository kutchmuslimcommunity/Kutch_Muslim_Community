# V53 — Intelligent network, phase 1

Baseline: V52 complete project. Apply the update-only ZIP at the existing project root; back up first. No files are removed. No Firebase deployment. Room v4, Firebase backend, security rules, existing cache policy, photo leases, UI and Family Tree are untouched.

Changes: shared in-flight coordinator for reviewed directory callable reads, exact structural scalar arguments instead of string-concatenated key for transport (persistent cache key unchanged), FirebaseUser identity and UID checks, no replay of completed results, new institution page and aggregate read coalescing for non-forced requests. Existing loader refresh behavior remains: can join a currently unfinished identical authorized read, never a completed response. New institution forced refresh continues independently as before. Existing parsing, pagination, authorization error handling and caching remain at each caller. No new rate limits or retries. No photo authorization changes; their lease checks and retry behavior are retained. No server delta sync.

Run on unlocked signed-in Redmi A7 test device, connected by USB, with no active Safety tracking, pending saves or unsaved forms:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_network_v53.ps1 -BuildAndInstall -TestOffline -Runs 2
```

Script based on V52 benchmark. Temporarily toggles airplane mode/Wi-Fi with restoration in finally. Inspect device settings manually if interrupted. Reports in tools/offline-results/V53-*.zip. Physical starts, joined unfinished calls, completed calls and successful-call P50 are logged per visit window; events can straddle windows. Zero joins is inconclusive. Totals have no row cache result. Measurements exclude authentication, photo authorization and other unmodified transports. Existing V52 endpoint gaps remain unresolved. No member records, URLs, UIDs, cursors or tokens are included in new aggregate logs.

Verification: 5 host JVM coroutine behavior tests, 43 selected Node source contract tests passed. Android SDK and Windows PowerShell unavailable here: Android build, ADB script execution, actual device request reductions and full regression/security checks remain pending. Source tests are not Android instrumentation tests. No verified reduction in network latency is claimed. V52 had very small directories; large-directory performance remains untested.
