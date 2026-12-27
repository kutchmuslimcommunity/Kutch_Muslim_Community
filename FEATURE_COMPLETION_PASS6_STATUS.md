# Kutch Muslim Community 2.0 — Feature Completion Pass 6 Status

**Date:** 14 November 2026  
**Baseline:** Verified 717-file Pass 5 full-source archive.  
**Scope:** Isolated recovery authentication + OTP/session verification before password-entry stage. **Source-only, staging-only.**

## Implemented

1. Configured a named, separate FirebaseApp (`kmc-recovery-isolated`) with its own FirebaseAuth, FirebaseFunctions and App Check provider. This prevents Firebase PhoneAuth recovery sign-ins from replacing the app's **primary** FirebaseAuth session, including if a phone credential authenticates to an existing account. The named Auth session is cleared on app startup and on recovery exit/failure.
2. Existing recovery repository now uses that named FirebaseApp only, and refuses to begin, send OTP, verify OTP or update password when the main app is currently signed in.
3. Added staging-only, App Check-enforced `checkMemberRecoveryProofV2` callable. It validates session syntax, nonexpired/unused server session, recent **phone** provider proof, same Firebase UID, server profile status, phone linkage, server-side salted/HMAC identity hashes, and excludes Founder ID `10527658`. The callable returns only `verified: true` on success, otherwise a generic permission denial. It performs no writes.
4. Android now calls that server preflight after phone OTP sign-in and **before** advancing to New Password. Any failed preflight signs out the isolated temporary Auth session, not the primary Auth session.
5. Added positive/negative policy tests for session expiry, replay, UID, phone, profile, provider, and hashes, plus source architecture contracts. Approved recovery UI, Home and previous source remain unchanged.

## Verification performed locally

| Check | Result |
| --- | --- |
| Node backend automated tests | **395/395 passed** (Pass 5: 393) |
| Offline security tests | **30/30 passed** |
| Pass 5 + Pass 6 recovery source contracts | **9/9 passed** |
| Step 29 bilingual recovery UI checks | **8/8 passed** |
| Kotlin -> Node callable declaration check | **42/42 matched locally** |
| Node functions syntax | **Passed** |
| Android Gradle compilation | **NOT RUN:** this Linux runtime has neither Gradle distribution nor Android SDK, so Kotlin/Compose source is uncompiled |
| Firebase Emulator, real phone OTP, staging functions | **NOT RUN** |
| Production Firebase deploy, data writes or rule updates | **NOT PERFORMED** |

All verification logs are saved under `verification/feature-completion-pass6/`.

## Release blockers and risks

- `const ENABLE_PASSWORD_UPDATES = false` remains intact; **actual password reset is not operational**. Do not flip it without isolated Firebase Emulator and device testing, collision-safe UID migration, race protection and replay/idempotency recovery.
- Firebase PhoneAuth `signInWithCredential()` may create a separate Firebase Auth user when a phone number is not linked. Although the client now isolates and signs out that temporary session and the backend preflight denies it, **account-creation/cleanup and phone-linked UID migrations need an explicit reviewed design**.
- Secondary named FirebaseApp must use an enrolled App Check provider in a dedicated staging Firebase project; debug/Play Integrity and auth propagation require on-device confirmation.
- Recovery still creates a token for an ineligible account and attempts an SMS to the submitted number. Review abuse costs and quota controls before enabling the feature.
- A successful server preflight does not authorize an ordinary member login and must not be treated as one. Backend completion independently revalidates current state.
- Production is NOT ready: build, Firebase staging, account security, Safety/SOS, Main/Specialized Profiles, Admin step-up, live module integration, bilingual coverage, Play release gates remain.

## Windows build and test (run from project root)

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
node --test tools/pass5_recovery_contract.test.cjs tools/pass6_recovery_isolation_contract.test.cjs
npm --prefix functions test
npm --prefix security/staging/tests run test:offline
```

Note: an offline build also needs all dependencies cached; `-Offline` is not an automatic solution for missing artifacts.
