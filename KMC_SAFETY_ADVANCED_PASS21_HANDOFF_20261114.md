# KMC 2.0 — Safety Advanced Pass 21 continuation handoff

Authoritative baseline for this new work: `KMC_SAFETY_ADVANCED_PASS21_COMPLETE_SOURCE_20261114.zip`. It includes Feature UI Pass 20, the previous Safety Completion pass and Pass 21. Never revert to Pass 20 or earlier Safety source when applying changes.

## Focus
Finish *Security/Safety*, not unrelated pages. One-to-one Flutter behavior is a design reference, but real Android GPS, consent and Firestore security are mandatory. Current source includes explicit tracking requests/approvals/revocations, timed location sharing, latest position, timeline, three geofences, automatic stop recognition, dwell estimates, owner-only route and speed metrics, optional speed warnings, SAFE/HELP, FCM opt-in and an Android user-started foreground service. No remote deployment.

## Local verification
472 backend tests, 31 offline security tests, 177 source contracts, syntax/UI checks passed. Isolated Kotlin repository stub compilation passed. Android Gradle bootstrap failed because services.gradle.org DNS is inaccessible; Android compiler was not reached. Firebase Emulator, FCM and real device verification are not complete. See `SAFETY_ADVANCED_PASS21_STATUS.md` for exact limitations.

## Next required gates
1. Windows Android build with JDK 21, SDK37 and locally available Gradle9.6 ZIP; capture actual compile errors. Run instrumentation tests and resolve any Kotlin/Compose errors.
2. Provision a separate Firebase staging project; deploy only after reviewing V2/V3 Safety functions, rules, TTL and claims; run Firebase Emulator and real staging permission/revocation races.
3. Test on budget/flagship physical Android devices with location permissions, OS battery restrictions, network interruptions, disabled location, tracking expiry, first OTP activation, logout and actual FCM. Validate UI on small screens in Gujarati and English.
4. Add reverse-geocoded names, native OS geofence API (only with permitted background access/policy approval), map SDK basemap and route playback *only if* privacy, API keys and deployment rules are prepared. Source currently provides owner-only GPS sketch and named checkpoints, **not Snapchat/Google feature parity**.
5. No new features or production deployment until privacy, functionality, signed AAB and Play policy release gates pass.

User preferences: preserve approved Home/Login/Registration/Profile UI; keep other screens' Back/centered title/Home navigation; bilingual English/Gujarati; return complete changed-file code with exact paths. Keep production Firebase `kutchmuslimcommunity-12f45` unchanged. Loan/Donations deferred.
