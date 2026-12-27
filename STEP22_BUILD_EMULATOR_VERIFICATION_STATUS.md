# Step 22 — Verification, security revocation and CI evidence

**Date:** 2026-11-13. **State:** staging source milestone; NOT production ready.
**Source baseline:** `KMC_Step21_COMPLETE_NATIVE_SOURCE_20261113.zip`.

## Implementation

1. Corrected **Firebase Storage rules** so previously activated but now `suspended` or `disabled` users cannot read or write their private media. Existing optional flags may be absent on legacy users; absence is handled safely while true flags deny access. Firestore already checked these states.
2. Added **four Firebase Emulator test cases** (suspended/disabled each: denial of existing-media read and denial of new upload) plus seeded disabled/suspended members. These tests have not yet executed in a real Firebase Emulator.
3. Added one offline security regression to verify both flags and the Emulator-test definitions.
4. Updated GitHub Actions to preserve **actual Firebase Emulator and Android Gradle failure logs** as CI artifacts, with `set -o pipefail` so failures are not swallowed by `tee`.
5. Added six Step 22 source/tooling regression checks; wired them into Windows verification and GitHub Actions.
6. Corrected misleading release-check terminology: **basic census registration intentionally requires no OTP and must not create Firebase Auth accounts**; mandatory one-time OTP is on the first account activation. The release checker explicitly remains blocked until genuine OTP integration is verified.
7. Preserved all prior Kotlin UI files and backend services; no production data or Firebase rules changed.

## Actual verification in this environment

| Check | Result | Evidence |
|---|---|---|
| Backend tests | 193 passed | `verification/step22/backend_tests.log` |
| Offline security checks | 30 passed | `verification/step22/offline_security.log` |
| New Step 22 tests | 6 passed | `verification/step22/step22_regression.log` |
| JDK/Gradle toolchain static checks | 9 passed | `verification/step22/toolchain_tests.log` |
| Kotlin MemberProfileIdentity standalone checks | 8 passed | `tools/kotlin/MemberProfileIdentitySmoke.kt` and standalone execution |
| JavaScript syntax | Passed | `verification/step22/backend_syntax.log` |
| Callable declarations to local exports | 25/25 names matched | `verification/step22/callable_contract.log` |
| Client Firestore access static audit | 0 blocker calls, 10 review calls | `verification/step22/client_access_audit.log` |
| Release readiness | BLOCKED (6 gates) | `verification/step22/release_readiness.log` |
| Actual Gradle Android build | BLOCKED before compilation: `UnknownHostException: services.gradle.org` | `verification/step22/gradle_attempt.log` |
| Actual Firebase Emulator tests | BLOCKED: `firebase` CLI unavailable | `verification/step22/staging_emulator_attempt.log` |
| Real-device OTP / staging deployment / signed AAB | NOT DONE | No relevant environment or credentials |

**Important:** Static tests do not execute Firebase Storage rule expressions. This code needs genuine Firebase Emulator execution before any deployment.

## Windows verification

Project root:
```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```
Requires JDK 21, Gradle 9.6 (wrapper can download it on a networked PC), Android SDK platform 37, Node.js 22, and Firebase CLI/test dependencies. Logs and a summary JSON are written to `verification\windows\`. Do not point this at the production Firebase project.

## GitHub Actions

`.github/workflows/kmc-verification.yml` contains **three jobs**: source/security, isolated demo Firebase Emulator, and Android debug/test/release. Newly added artifacts `kmc-firebase-emulator-log` and `kmc-android-build-log` are uploaded even if the respective tests fail. GitHub Actions only runs when the project is pushed to a repository; the user's connected GitHub repos currently do not expose a matching KMC repository, so no CI execution was possible in this turn.

## Production blockers and next work

- Six source/verification blockers remain: unverified first-login OTP activation, disabled recovery, App Check disabled on legacy callables, unreconciled production security rules, no isolated staging Firebase project alias, and release optimization disabled.
- **Step 23:** Execute actual Android/Firebase CI jobs from an accessible repository or on Windows, inspect logs, repair real compiler and rules errors. Do not claim tests passed on the basis of these scripts alone.
- After stage tests: privacy-permission regression coverage; end-to-end census intake/approval/OTP/linking/password login; publish/review/Home/Jobs; signed optimized AAB, low-end Android physical-device tests and Play Console readiness.
- Predictable mobile-number initial passwords are a user-selected behavior; ensure security controls before public release.
- Loans and Donations deferred. No production resources were changed.
