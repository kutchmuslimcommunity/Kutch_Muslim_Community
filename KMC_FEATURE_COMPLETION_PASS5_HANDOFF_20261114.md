# KMC 2.0 — Continuation Through Feature Completion Pass 5

**Date:** 14 November 2026. **Latest canonical source archive:** `KMC_FEATURE_COMPLETION_PASS5_COMPLETE_SOURCE_20261114.zip`. Previous 704-file Pass 4 snapshot is preserved apart from the exact Pass 5 change set.

## Fixed constraints
Native Kotlin/Jetpack Compose, do not redesign approved Home, standard non-Home AppBar and English/ગુજરાતી, UI-state-repository separation, census-first registration with first activation SMS OTP, permanent Founder Member ID 10527658 protections, private data by default, no production Firebase mutation, complete replacement-file code with exact paths, Loan and Donations deferred.

## Pass 5 implementation
Hardened Password Recovery: exact isolated-staging gate; enforce Firebase App Check; same Firebase Auth UID as verified phone and recovery session; activation checks, recent session-bound OTP proof, password policy, stale callbacks and temp-auth cleanup. Pure tests added. **Password update lock remains false**, so actual resets are still unavailable, pending protected emulator/device tests and UID linking migration plan. Do not simply turn this lock on for production.

## Verification
393 Node backend tests passed, 30 offline staging security tests passed, 5 new recovery source contracts passed, 8 old bilingual recovery UI static checks passed; syntax passed. Android debug build attempted and failed before compilation (`UnknownHostException services.gradle.org`). No Firebase Emulator, linked-phone OTP integration or real-device tests. No production deploy. Not production-ready.

## Next recommended work
1. Run Windows Android Gradle/JDK21/SDK37 build and fix all actual compiler errors, then emulator tests on a separate Firebase staging project.
2. Design secure UID-preserving phone-linking for activated email/password members; test real OTP, invalid/suspended member, Founder protection, dual-in-flight reset, expiry, retry semantics, token revocation, app lifecycle and no login bypass. Only then review activating recovery updates in isolated staging.
3. Finish Main/Specialized Profile UI business-logic separation and matrimonial/CV privacy, then continue Registration, Home, Family Tree, Job, Publish, Members, Trust, Admin and emergency/Safety gaps.
4. Keep unchanged Home design, no loan/donation work, and provide full modified-source files + full ZIP each pass.
