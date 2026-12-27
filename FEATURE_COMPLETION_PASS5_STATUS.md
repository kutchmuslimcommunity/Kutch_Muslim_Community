# Kutch Muslim Community 2.0 — Feature Completion Pass 5: Recovery Hardening

Date: 14 November 2026. Source baseline: Feature Completion Pass 4 (704 files).

## Delivered (source only; password changes are still disabled)

1. Added isolated-staging-only recovery gate: an explicit `KMC_ENABLE_RECOVERY_V2=true` flag, exact `KMC_RECOVERY_STAGING_PROJECT_ID`, and project ID mismatch with production project `kutchmuslimcommunity-12f45`. **Both** recovery callables reject requests before state access when this gate is closed. App Check now enforced for both callables. No production environment, Firebase security rules, or stored data was modified or deployed.
2. Created pure `password_recovery_policy.js` with validation for Member ID, mobile, DOB, canonical input payloads and strict linked-account eligibility. Recovery only issues an actionable token for one activated, phone-ownership-verified, active member whose registered phone is actually linked to the **same Firebase Auth UID**. Founder `10527658` is excluded.
3. Completion requires a fresh (under five minutes) Firebase **phone-provider** sign-in, with `auth.uid` matching the recovery session UID, matching verified phone, and an OTP sign-in newer than session creation. Recheck current account ownership and active status before changing password.
4. Password validation is consistent across Kotlin client and backend: 10–128 UTF-16 characters, Unicode letter and digit, no control characters, and cannot contain Member ID or registered mobile. A fresh token is required; server rechecks session hashes and expiry.
5. Android controller ignores late PhoneAuth callbacks from a cancelled flow and clears temporary Firebase Auth on OTP credential/token-validation failures. English and Gujarati password hints updated. Approved recovery screen layout and its UI/state/repository separation remain unchanged.
6. The one-use recovery session and verified phone remain server-authorized; recovery Firestore session/rate-limit collections still deny direct client access.

## Verification evidence (source-level only)

| Check | Result |
|---|---|
| Node backend automated suite | **393/393 passed** (386 Pass 4 + 7 pure recovery-policy cases) |
| Security staging offline suite | **30/30 passed** |
| New recovery architecture contracts | **5/5 passed** |
| Existing Step 29 bilingual recovery UI static tests | **8/8 passed** |
| Node syntax checks | **Passed** |
| Android debug compilation | **BLOCKED**, wrapper download gets `java.net.UnknownHostException: services.gradle.org`; Kotlin compilation not reached |
| Firebase Emulator / staging recovery & transaction races | **NOT RUN** |
| Real SMS OTP, real-device recovery & Android UI | **NOT RUN** |
| Production Firebase deploy | **NOT PERFORMED** |

## Important remaining recovery blockers

- **`ENABLE_PASSWORD_UPDATES = false` remains deliberately unchanged.** Password reset is NOT operational. Only enable after successful isolated-staging Firebase Emulator end-to-end checks, Firebase Auth UID linking tests, Firestore transaction contention tests and device QA. Staging flag alone does NOT turn password changes on.
- Existing member accounts may authenticate using a synthetic email/password but have **no phone provider linked to the same UID**. This hardened flow fails closed for these accounts. A reviewed, verified, UID-preserving phone-linking / migration process is required; do not silently create or merge accounts.
- Recovery begin deliberately returns the same shape for eligible and ineligible details to resist account enumeration, but the client can still trigger an SMS attempt for an ineligible user-supplied number. Review Firebase Phone Auth anti-abuse protection, budgets, rate limiting, and UX in staging.
- A recovery session is consumed before Firebase Auth password update and refresh-token revocation; transient backend failures can require a new session. Needs staging integration review and an idempotent recovery-completion design before enabling the update lock.
- Firebase App Check must be installed/configured in a separate staging Android/Firebase setup; otherwise new recovery requests will be denied, as intended.
- The temporary phone-authenticated Firebase sign-in should never grant normal member access until server activation/authorization gate passes. Verify routing and sign-out in staging.

## Other project-wide release blockers

Android SDK and dependency-resolution build, live-device OTP and UI validation, full Firebase security integration, staging deployments, admin step-up, Safety/SOS (no real emergency delivery), Main and Specialized Profile UI separation/privacy/media tests, Registration/dependents/catalog QA, Home/statistics/cache, Family Tree, Jobs/Publish/Members, Trust, legal directory, Settings, translations, release AAB, Play listing and privacy policies. Loan and Donations stay deferred.

## Windows build command

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Do not treat a standalone Kotlin compile or local callable-name match as an Android build or real Firebase verification. **Not production-ready.**
