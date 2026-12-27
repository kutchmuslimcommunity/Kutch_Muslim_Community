# KMC 2.0 — Feature Completion Pass 15 Status

**Date:** 14 November 2026  
**Baseline:** `KMC_FEATURE_COMPLETION_PASS14_COMPLETE_SOURCE_20261114.zip`

## Implemented

- Fixed Career/Matrimonial **contact-history paging under approval and revocation updates**. `listEnterpriseContactRequests` now sorts by `createdAt` (descending), with document ID as deterministic tie-breaker. Returning a cursor verifies caller ownership, profile type and presence of the immutable sort field.
- The request's `updatedAt` value remains available for display; changing status no longer reorders the record across pages.
- Updated two Firestore composite indexes in the staging index configuration and the index-merge file.
- Added regressions for a status change on both sides of the pagination cursor, and a legacy/invalid marker without `createdAt`.
- Retained the maximum of 20 records per page, App Check, eligible membership, the staging-only gate and live privacy checks.
- No production Firebase writes, deploys or rule changes.

## Verification

- **421** backend automated tests passed; 2 new pagination tests.
- **30** offline staging security tests passed.
- **137** Node tools/source contract tests passed; updated the existing pagination contracts.
- JavaScript syntax checks passed.
- Local Firebase callable declarations **42/42 matched**; not a deployment or permission test.
- Attempted `./gradlew :app:assembleDebug --offline --no-daemon`, but the Gradle bootstrap failed at `services.gradle.org` with `java.net.UnknownHostException`. **No Android Kotlin/Compose compilation occurred.**

## Important limitations

- Requires the **new `createdAt` Firestore indexes** in an isolated staging project. Do not deploy this archive directly to production.
- All newly created contact requests contain `createdAt`. Any existing historical test/legacy requests lacking it must be audited/backfilled before staging enablement, since Firestore `orderBy` excludes missing fields.
- The same deterministic request ID is reused after a 14-day cooldown. A *new* request cycle can reset `createdAt`, so concurrent re-submissions may still cause a pagination shift. Tests in this pass specifically cover status changes to existing requests, not re-submissions/new writes.
- Concurrent inserts, Firestore Emulator integration, real contact-consent revocation, auth phone OTP, Android build and devices remain unverified.
- Existing release gate blockers remain: `AUTH-003`, `AUTH-002`, `SEC-002`, `DEPLOY-001`, `BUILD-001`, `UI-001`. Other app features still need end-to-end QA; Loan and Donations stay deferred.

## Build command on Windows

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

**NOT PRODUCTION READY.**
