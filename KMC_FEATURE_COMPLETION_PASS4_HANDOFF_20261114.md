# KMC 2.0 — Continuation through Feature Completion Pass 4

**14 November 2026.** The latest source baseline is `KMC_FEATURE_COMPLETION_PASS4_COMPLETE_SOURCE_20261114.zip`, built from Pass 3 ZIP, preserving earlier steps and Passes 1–3.

## User requirements
Native Kotlin + Jetpack Compose; approved Home visual design unchanged; UI-state-Firebase separation; full English/ગુજરાતી experience; census-first registration and first-login OTP; protected Founder ID 10527658; offline-first; no production Firebase mutations, staged security; Loan and Donations deferred; full copy-paste code with paths and source ZIP on each handoff.

## Latest change
Pass 4 adds secure, opt-in invitation/approval/revocation + private manual SAFE/HELP staging status with no real emergency delivery, connected to the Home Safety shortcut. The direct 112 dialer is the emergency fallback. All private collections are closed to Android direct reads. Backend App Check and a hard exact staging-only project gate remain enforced.

## Verification
Backend tests 386 passed; offline security 30 passed; Safety source contracts 5 passed; previous feature contracts 13 passed; Android toolchain contracts 9 passed; client Firestore static tests 8 passed; local Firebase callable coverage 41/41; other UI separation checks passed. **Android build failed at Gradle bootstrap** (`UnknownHostException services.gradle.org`), so no Kotlin/Compose compile occurred. Firebase Emulator, real staging deploy, OTP and physical device tests not run. App **NOT PRODUCTION READY**.

## Immediate priorities
1. Build app on user's Windows workstation using JDK 21, local verified Gradle 9.6.0 zip and Android SDK 37, then fix actual compiler errors and run real-device QA.
2. Independently test approved Safety callables, Firestore security and request races in isolated staging; don't activate in production. Safety location timeline, geofence, push/Firebase Cloud Messaging delivery and SOS responder guarantees remain **unimplemented**.
3. Complete Password Recovery ownership/OTP flow; then Main/Specialized Profile and remaining feature checklist. Admin step-up, founder security and legal directories still require integration QA.
4. Keep full source, complete changed-source Markdown, patch ZIP and status report together when starting the next chat.
