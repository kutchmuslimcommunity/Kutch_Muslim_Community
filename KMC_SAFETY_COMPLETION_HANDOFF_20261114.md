# KMC 2.0 Security/Safety continuation handoff

**Current baseline:** `KMC_SAFETY_COMPLETION_COMPLETE_SOURCE_20261114.zip` (complete Feature UI Pass 20 + this Safety pass). Do not use older Pass 18/19 archives as a new base.

**Main implementation:** `functions/safety_location.js`, `functions/safety_location_policy.js`, `functions/safety_location.test.js`, all new Kotlin files in `app/src/main/java/com/kutchmuslim/enterprise/features/safety/`, plus the existing Safety files, AndroidManifest.xml, functions/index.js, staging firestore rules/indexes, and source contract checks.

**What is source-complete:** server-enforced optional location sessions and private location viewing, owner timeline, server-sampled checkpoint transitions, consent approval/withdrawal, Android foreground collection service and visible stop, English/Gujarati UI and map-opening actions. **None of these are confirmed running on a compiled Android app.** Old emergency manual SAFE/HELP flow and FCM remain.

**Tests:** backend 464 pass, security 31 pass, source 169 pass. Full Gradle bootstrapping is blocked. Logs `verification/safety-completion/`.

**Next mandatory work:** Windows Gradle build and compilation error correction; isolated Firebase Auth/Firestore/Functions emulator tests for consent and session races; actual device tests including permission denial, one-time permission, screen off, force-stop, logout, revoked consent, real push, and 24-hour TTL. Evaluate Play location foreground service compliance and privacy notice. No production rollout until validated.

**Remaining product parity:** no in-app Snapchat-style tiled map SDK, no routes/transport classification like Google Timeline, no reliable OS geofences, no guaranteed SOS message delivery, no automatic response dispatch. Add only if separately provisioned/tested. Loans and Donations remain deferred. Preserve finalized Home/Login/Registration/Profile UI.
