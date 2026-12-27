# V56 — Intelligent background processing (scoped first pass)

Baseline: KMC_V55_1_SEARCH_VERIFICATION_COMPLETE_PROJECT.zip. V53.1 observed unnecessary offline Jobs photo callable starts. V56 is limited to Jobs photo scheduling/transport; other features, Firebase, security rules, Room, Family Tree, approved UI and existing directory business rules are unchanged.

- KmcJobsScreen: foreground-lifecycle and default-network state drives authorization, lease-renew scheduling and optional prewarming. Offline known state defers before spending the existing screen retry budget. A deferred repository callback releases in-flight bookkeeping and restores unresolved attempt counters; existing denial/withdrawal behavior remains. Reconnect on the visible Jobs route triggers eligible work. The default network is not a guarantee of internet access; an unknown probe retains the old attempt behavior.
- JobsPhotoWorkState: one composition/lifecycle scoped callback, not per card, unregisters on stop/exit; no new manifest permission or background service.
- JobCandidatePhotoRepository: rechecks offline and consumer eligibility before physical batch acquisition, including the existing delayed retry. Preserves single-flight keys, account check, server calls, timestamp, and response processing. In-flight Firebase operations are not forcibly cancelled.
- CandidatePhotoBitmap: existing authorized RAM/disk reads precede transport deferral; signed and inline network calls in Jobs are guarded. Same-reference bitmap retry on reconnect is not guaranteed until normal reauthorization/re-entry. No lease or cache-retention extension.
- JobCandidateProfilePage: callback-to-cancellable coroutine adapter ignores results after route disposal and suppresses obsolete delayed retries. Detail page retains previous initial authorization behavior; it does not automatically reauthorize on reconnect.
- No changes to mandatory login, notifications, Safety tracking, pending saves, other directory photo repositories or background workers. Whole-app CPU/battery improvements are not established.

## Windows test
Back up V55.1, extract update-only into the existing project, replace matching files. Use dedicated USB phone online, unlocked, signed in, no active Safety tracking or pending saves.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_background_v56.ps1 -BuildAndInstall -TestOffline -Runs 2
```

The script verifies online Home, opens Jobs candidate tab, observes background/foreground, lets the 90-second warm-session age out without clearing data, disables airplane-sensitive connectivity, opens Jobs offline, restores connectivity while Jobs stays visible and checks a live success, then revisits. Radio settings are restored in finally; if interrupted, check them manually. It does not install an instrumentation APK. Baseline Profile confirmation is recorded, not required to run. Output: `tools\background-results\V56-*.zip`. Inconclusive if no actual photo work opportunity; no cold offline startup or pixel/CPU/battery certification.

## Verification
- Selected Node source contracts: 45/46, including all 8 new checks; the single failure (career detail reuses supplied authorization instead of signing again) also fails on the unmodified V55.1 baseline (8/9 old warm-return checks). Not a newly introduced assertion failure. No test was removed or weakened.
- Android SDK and Windows PowerShell not available in this environment; Android build, device benchmark and performance remain pending. Source contracts are not runtime tests.
