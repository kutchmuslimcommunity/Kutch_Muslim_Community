# KMC 2.0 — Feature Completion Pass 12 Status

**Date:** 14 November 2026. **Baseline:** Pass 11 full project ZIP, not an earlier patch.

## Implemented in source

1. **Specialized directory caller authorization:** the Career/Matrimonial list callable now requires Firebase App Check, a Firebase Auth UID linked to the active member account, previously completed account activation and verified phone ownership, and adult age (18+). A disabled, suspended, deceased or identity-mismatched member is denied. Invalid directory request parameters are rejected rather than silently coerced.
2. **Current privacy rechecks:** each bounded page (maximum 25 published candidates) obtains the owner's canonical member and Specialized Profile documents in one batched Firestore `getAll` operation and computes a fresh consent-aware public projection. A stale directory record cannot alone expose an opted-out/deactivated member. At most 50 extra canonical document reads are used per page. Authentication-user-disabled state for each *listed owner* is not separately fetched: revocation workflows should also update member account state.
3. **Explicit response allowlist:** directory responses no longer spread raw projection documents; CV paths, photos, phones, DOB, children, salary, download tokens and unexpected fields are excluded. `verified: false` continues to mean professional credentials are not certified; it is never copied from untrusted data.
4. **Projection activation gate:** `publicSpecializedProfile` now requires `accountStatus=active`, `accountActivated=true`, and `phoneOwnershipVerified=true`. Revoked or census-only records are excluded from both Career and Matrimonial projections.
5. **Unit/source tests:** focused policy tests, revoked-activation cases, App Check source contracts and end-to-end-style source contracts added. Current Home/Login/Registration/Profiles/UI layout untouched.

## Verification executed

- Backend Node tests: **409 passed**.
- Staging offline security checks: **30 passed**; these are static/offline checks, not Firebase Emulator permission tests.
- Source/tool contract tests: **126 passed**.
- JavaScript syntax check: **passed**.
- UI separation source check: **passed** (existing 6 + 8 groups).
- Bilingual coverage report generated; required incomplete screens remain.
- Release source gate: **7 blockers remain** (`AUTH-003`, `AUTH-002`, `SEC-001`, `SEC-002`, `DEPLOY-001`, `BUILD-001`, `UI-001`). `SEC-001` remains because older contact callables still disable App Check; only this directory callable was hardened.
- Android debug build attempted; failed during Gradle 9.6.0 distribution bootstrap with `java.net.UnknownHostException: services.gradle.org`. **Kotlin/Compose compilation never began**.
- Firebase Emulator, authorized isolated staging deployment, end-to-end OTP/media, device QA, signed AAB and performance benchmarks **not run**.

## Known limitations / next actions

- **Pass 13:** complete secure contact request/revoke + App Check integration and verify that previously approved phone access is revoked when account/contact status changes. Use real Firebase Emulator/staging rules tests before enabling. Release remains blocked until the complete Android build succeeds.
- The new directory performs bounded additional Firestore reads (2 per candidate). Measure query load and latency on staging; introduce appropriate rate limiting before scale-up.
- There is no guarantee that out-of-band Firebase Auth account disabling immediately removes a listed owner's projection unless the canonical user document is also updated. Account-disable workflows must update it; integration-test this.
- Android toolchain cannot be validated in this environment (Gradle distribution inaccessible; no Android SDK). Use `tools/verify_step39_android_windows.ps1` on Windows with a checksum-verified Gradle 9.6.0 ZIP, JDK 21 and Android SDK.
- No production Firebase data, rules, deployments or secrets were changed. Loan and Donations stay deferred. **NOT PRODUCTION READY.**
