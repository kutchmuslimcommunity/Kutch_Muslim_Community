# KMC 2.0 — Step 40: Verified institution contact visibility

Date: **14 November 2026**. **Baseline: Step 39 full native source**, not an earlier ZIP.

## Implemented

- `listCommunityInstitutionsV2` now removes the public contact field from each projected record BEFORE any identity check. For consented records only, it performs **one batched Firebase Admin Auth `getUsers` lookup per page**, with unique owner UIDs, and returns a number only when the owner account still exists, is not disabled, and its current Firebase Auth verified phone matches the institution contact precisely.
- The directory **fails closed**: changed, disabled, missing or malformed owners, an invalid contact, revoked consent, or an unavailable identity service all result in a redacted phone. Other approved directory data remains visible to authorized members, with no owner UID or private email.
- Institution history phone-consent dialog explicitly displays **visibility suspended** when the stored opt-in no longer matches the verified account phone. It retains the **Hide phone** action so owners can revoke stale consent.
- No changes to approved Home, login or registration UI. No live Firebase deployment, data writes, security-rule changes, custom-claim updates or account mutations.

## Verification from this environment

| Check | Actual result |
| --- | --- |
| Node backend tests | **332 passed, 0 failed** (325 baseline + 7 new directory-contact cases) |
| Offline staging security tests | **30 passed, 0 failed** |
| Institution UI/source contracts (Step 37 and 38) | **15 passed, 0 failed** |
| Toolchain consistency source tests | **9 passed, 0 failed** |
| Backend JS syntax | **Passed** |
| Kotlin callable declarations / local exports | **32/32 match** (static only) |
| Gradle Android build | **Blocked before compilation**; wrapper could not download Gradle; Android SDK absent in current runtime |
| Firebase Emulator, deployed staging, real OTP / phone device, signed AAB / Play | **Not run** |

Logs: `verification/step40/*.log`. Full replacement code: `KMC_Step40_ALL_CHANGED_FILES_COPY_PASTE_20261114.md`.

## Known limitations / release blockers

- This is **read-time contact redaction**, not permanent revocation of historic consent. If the owner's Auth phone moves away and later moves back, the stored old consent can become effective again unless explicitly revoked. A trusted Auth phone-change revocation mechanism and migration/cleanup of legacy records is still required before production.
- A directory page may add an Auth lookup latency/cost. Actual staging throughput, quotas, rate limits, partial failures, privacy behavior under concurrency and large-scale requirements have **not** been verified.
- Existing owner records use a project-specific Firebase Auth phone verification convention. Testing with real phone lifecycle and Firebase Emulator/staging identities is mandatory. App Check is enforced by callable configuration but has not been verified end-to-end.
- No Android build passed. The rest of the release blockers documented in `KMC_CONTINUATION_HANDOFF_STEP39.md` remain.

## Recommended next steps

1. Run `tools/verify_step39_android_windows.ps1` on Windows with real Gradle/JDK 21/Android SDK, then fix *actual compiler output*.
2. In isolated staging, validate auth-identity changes, consent, owner deactivation and App Check. Add a trusted revocation lifecycle that prevents stale opt-in from reactivating, with data migration.
3. Complete unfinished required modules / bilingual UI and device/regression tests; keep Loan/Donations deferred.

**Not production-ready.**
