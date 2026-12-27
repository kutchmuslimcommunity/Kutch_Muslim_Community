# KMC V51 — shared photo execution, first stage

Base: V50.4 LOCAL_FIRST. Apply the update-only archive to the working V50.4 project root after backup. Complete archive is provided for recovery; do not merge unrelated legacy source trees.

## Changes
- Jobs, Matrimonial and Blood share two signed-HTTP transport permits and two decode permits. Existing per-feature request locks and cache namespaces remain. Jobs' inline fallback still has its existing two-permit limit. Firebase authorization calls are not suppressed.
- Disk reads use the common decode permits, check dimensions before decoding, and use an allocation-light equivalent lowercase SHA-256 key. Same directories, filenames, TTLs, max file size, eviction logic, JPEG settings, and authorization/version checks. No cache deletion/reset. No new persistent private photo storage.
- Owner-only thumbnail decoding runs on the shared background decode worker. Delivery resumes on Main; disposed observers are cancelled, UID and captured account generation checked before storing/delivering. Same owner memory cache limit and freshness. Other private/approved-contact media remains unchanged.
- Aggregate KMCPhotoPerf logs include memory/disk hits, signed attempt/success, inline attempt/decode and authorization attempts. No UID, URL, token, path or image bytes logged.
- No Firebase, database, authentication policy, page design, Family Tree or Gradle configuration edits. No cross-feature photo access or reuse without existing authorization. This is not a complete universal cache replacement; no guarantee of instant offline private image availability.

## Device test
Run from the current project root:
`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_photos_v51.ps1 -BuildAndInstall -Runs 2`

Use one dedicated USB Redmi A7, online, unlocked, signed in, without pending saves, active Safety tracking or unsaved forms. The script builds the optimized test APK, installs in place, installs the packaged profile, and navigates Jobs candidates, Matrimony groom, and Blood Donors. Initial visit, two revisits, and online process restart: 12 feature visits if completed. It does not clear caches or alter radios. Existing cache can be present at initial visit. If USB install is blocked, approve on the phone; rerun without BuildAndInstall only after V51 APK is installed. The optimized test APK is not a production release.

Reports: `tools\photo-results\V51-*.zip`. Counts are aggregate events including prefetch; they do not identify unique images. Exact accessibility label counts can undercount merged Compose nodes. No photo events are inconclusive; signed authorization calls are distinct from photo transfers, and inline responses can include bytes. PSS is a snapshot and jank cumulative, not a controlled scroll measurement. No actual screen first-draw timing. No offline authorization or full regression certification. Test with eligible photos available. Owner/private photos and approved contact media require separate tests.

## Verification here
Selected Node source-contract tests: 33/34 passed; all 8 new tests passed. One pre-existing failing assertion in jobs_warm_return_contract.test.cjs (career detail photo reuse; also fails on unchanged V50.4). No Android build or PowerShell/ADB device execution available here. Source contract tests are not runtime tests. Resource limits are conservative starting values; tune after device evidence.
