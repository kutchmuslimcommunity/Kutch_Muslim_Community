# KMC Enterprise — Continuation Handoff, Feature Completion Pass 6

**Date:** 14 November 2026. **Canonical source:** `KMC_FEATURE_COMPLETION_PASS6_COMPLETE_SOURCE_20261114.zip` (derived from Pass 5, no later source overlaid).

Native Android Kotlin/Jetpack Compose + Firebase. Preserve approved Home/Login/Registration/Profile UI, English/ગુજરાતી, non-Home standard AppBar, frontend UI/controller/repository separation, census-first registration with first activation SMS OTP, Member ID 10527658 Founder protection. Loan/Donations deferred. Never deploy to production as part of development-only passes. Return full changed-file code and exact paths plus full ZIP.

## Pass 6 changes
- Named separate FirebaseApp Auth+Functions, with matching App Check configured on app startup and session cleared. Recovery no longer uses primary FirebaseAuth to sign in via OTP.
- Server-only `checkMemberRecoveryProofV2` validates a fresh OTP for the exact unexpired, hashed, activated and linked existing UID; client must pass before password entry. Any failure signs out temporary Auth.
- Pure server policy tests and static source contracts added. No UI redesign, no live Firebase modifications.
- 395 backend, 30 security, 9 combined recovery contracts and 8 UI tests passed; callable matching 42/42; syntax passed.

## CRITICAL: still incomplete
- Password mutation lock stays **false**. Actual recover/reset NOT working. Do not silently remove lock.
- No Android compilation here; need Windows Gradle9.6/JDK21/SDK37 build + fix compiler errors.
- No Firebase Emulator or real phone tests, no verified same-UID phone migrations, no idempotent updates. Secondary Auth session may create a Firebase Auth account on unmatched number: needs staging cleanup/abuse review.
- After recovery QA: finish Main/Specialized Profiles, Registration/dependents, Home stats/caching, Family Tree, Jobs/Publish/Members, Trust, Safety/SOS, Admin step-up, Emergency/Legal, Settings, full bilingual coverage, then release/Play gates. Loan/Donations deferred.

## Continue next
1. Obtain full Android debug Kotlin compilation with real Gradle SDK environment; fix errors based on logs rather than guesses.
2. In separate staging Firebase project, test primary-vs-secondary Auth isolation, App Check, phone UID matching, wrong phone, expired session, token replay, suspended/founder and OTP event races.
3. Design safe account linking/backfill (existing synthetic email/password UID) and idempotent recovery completion; keep password update disabled until independently verified.
4. Continue remaining feature checklist without changing approved Home UI.
