# Kutch Muslim Community 2.0 — Step 38 (Source Implementation)

Date: 13 November 2026. Baseline: uploaded Step 37 complete source ZIP.

## What was changed

- Created a bilingual **My institution submissions** UI accessible from the existing Masjid/Madresa directory. Pending, Approved and Rejected statuses and approved rejection reason codes are displayed for the authenticated **submitter only**.
- New `listMyInstitutionChangesV2` callable uses the trusted signed-in UID, server-side category filter, indexed queries and a strict cursor/limit (20 per page, scan at most 40). There is no client-controlled UID input and no client-side reading of the submission collection.
- Owner-only contact visibility workflow uses `getMyInstitutionContactConsentV2` and `setMyInstitutionContactConsentV2`. A member can publish a contact only if it matches the **verified Firebase Auth phone number** of the same active account and their UID is the approved institution's `ownerUid`. Revocation is supported. Changes are revision-checked in a transaction; private phone never appears in owner consent API response.
- Changed `institutionProjection` to always omit institution email (previously an unconsented public field). Phone remains hidden unless `publicContactConsent === true` and valid. Firestore staging rules already deny direct client reads of institution documents.
- Added owner-history composite index to **staging** indexes. No live rules/indexes/production functions changed. All institution services remain gated to a separate approved staging project.
- Preserved the existing directory design, editor and reviewer workflow. Split new visual-only `InstitutionHistoryUi.kt`, state-only `KmcInstitutionHistoryScreen.kt`, network-only `InstitutionHistoryRepository.kt`.

## Verification executed on provided source

- Node/backend automated tests: **323 passed**, 0 failed (309 Step 37 + 14 new).
- Offline security tests: **30 passed**, 0 failed.
- Step 37 + 38 UI/architecture contracts: **15 passed**, 0 failed.
- Step 36 institution static checks: **15/15 passed**.
- Other selected migration/client-access static tests: **20 passed**, 0 failed.
- Kotlin callable strings matched local JavaScript exports: **32/32 matched**, static check only (dynamic `CallablePages` is not included by this matcher).
- Node syntax check: **passed**.
- Source-level UI bilingual coverage checked; 13 of 18 required screens still show pending items (scope varies).
- Android debug build **BLOCKED before Kotlin/Compose compilation**: Gradle wrapper could not resolve services.gradle.org (`UnknownHostException`). Gradle, Firebase emulator, physical device, signing and Play checks unverified here.

## Important limitations

1. **NOT PRODUCTION READY**. The new server functions are not deployed. Client buttons will not work until deployed with indexes in a separately authorized staging project and tested with real App Check, OTP and Firestore Emulator rules.
2. Phone publication covers **only the owner's own verified number**. Institution phone numbers controlled by someone else cannot be published via Step 38. A future separately verified delegation process is required.
3. Approved institutions without reliable `ownerUid` cannot use contact management until ownership is established by a secure, audited process. Anyone may submit an update, but not anyone can change the phone consent.
4. Institution email remains **always hidden** pending a separately consented/verified email-publication workflow.
5. Existing consent is revocable through this flow by an active authorized owner. Account suspension/deletion recovery and owner phone changes require separate administrator remediation and privacy lifecycle checks.
6. Backend offline tests use mock Firebase; they do not prove live Firestore query indexes, App Check, authentication behavior, latency or device rendering.

## Next release gates

- Run `./gradlew :app:assembleDebug`, `:app:testDebugUnitTest`, `:app:bundleRelease` on Windows with a working local Gradle 9.6 distribution, JDK/SDK and dependencies; correct all compile errors.
- Use isolated staging Firebase project and approved claim provision to deploy and test new callables/indexes; run Firebase Emulator permission/owner tests and physical-device verification for both languages and phone consent.
- Complete Profile/Specialized Profile UI/architecture, Trust, Admin, Safety/Tracking, Settings, Recovery, legal directories and language coverage; no production Firebase deployment without explicit authorization.

The complete source ZIP, changed-files-only ZIP, full copy-paste Markdown and continuation handoff accompany this status file.
