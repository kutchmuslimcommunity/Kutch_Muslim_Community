# V50.4 — Local-first cache delivery and consistency

Base: V50.3 complete archive, with the legacy FlashDirectoryPage.kt and FlashDirectoryDao.kt excluded (as in the V50.3.1 local fix). Room v4 migration and V49 build optimization are unchanged.

Evidence: V503-optimized-or-installed-20261206-120720.zip. Career offline run 1 delivered 2 rows; matrimonial and blood each delivered nonempty rows twice. The Blood discrepancy was an instrumentation defect: census_directory.js returns records for blood and an empty members list. The old diagnostic counted members first, while cache save correctly used records. No changes to Firebase or donor policy.

Changes: exact response-field counts, parallel required Career live fetch and cache read, offline entry uses sanitized Room instead of briefly delivering full matrimonial online memory, unchanged Blood rows avoid list mutation, aggregate cache-delivery timing (including institution memory/snapshot callbacks), institution atomic save counts, per-endpoint benchmark outcomes. Existing freshness/expiry, authorization, account isolation, permissions, UI, database schema and functions unchanged. Offline startup remains subject to existing online verification.

Test command from the project root (dedicated unlocked signed-in USB test phone, stable internet, no unsaved work, pending saves or active Safety tracking):

    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_offline_v50.ps1 -BuildAndInstall -TestOffline -Runs 2

Report: tools/offline-results/V504-*.zip. Radio settings restored in finally on normal script termination; check phone manually after disconnect/interruption. The benchmark does not clear app data or test cold offline login. The reported callback time does not prove actual screen drawing or row visibility; unvisited tabs may have no event. Zero records and endpoint NOT_FOUND remain unresolved backend results and are not performance fixes.

Validation: 22 source-level contract tests passed locally; Android Gradle build, PowerShell execution, actual device timings and complete regression/authorization tests not performed in this environment. No claims of production certification.
