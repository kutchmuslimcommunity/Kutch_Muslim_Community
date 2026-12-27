# KMC 2.0 — Step 12: Private Profile Actions and Dependent Lookup

Source baseline: complete Step 11 native project archive (`KMC_Step11_COMPLETE_NATIVE_SOURCE_20261112.zip`). All original source files and prior development are preserved unless explicitly listed as changed.
Date: November 12, 2026. This is an isolated *staging source patch*, not a deployed production release.

## Implemented in source

1. A staging-only Cloud Function `setMyQuickPreferenceV2` accepts exactly three keys (`interestedInMarriage`, `lookingForJob`, `contactForBloodDonation`) with exact `Yes`/`No` values. The Firebase UID comes from verified call context, **never from client input**. Before transactionally changing the user's record, the function reads the canonical profile and Firebase Auth account and validates activation, phone/email linkage, account status, age, marital eligibility, gender and/or blood type where applicable. Opting out remains possible. It writes only the specific preference plus `updatedAt`, and creates a private audit record when the value changes. App Check is enforced.
2. The native Profile screen sends non-editing Quick Preferences through `setMyQuickPreferenceV2` and only updates its displayed local preference after a successful function call. The existing Firestore listener remains the canonical source.
3. Profile dependent `Fetch Member` now calls the previously implemented, consent-controlled `lookupCommunityMemberV2`. Only explicit opt-in adults have projected names; census-only, minor and hidden members cannot be identified by this API. Missing/inaccessible results use a generic message and preserve manually entered details, never claim the person is unregistered.
4. Staging Firestore rules explicitly deny client access to `enterpriseMemberPreferenceAuditV2`. The existing client update restriction for `users/{uid}` remains in force. Added corresponding emulator test cases and offline checks.
5. JS unit tests and checks added; full-file copy/paste markdown and separate changed-files patch supplied.

## Feature flags (staging ONLY)

The new callable remains disabled unless ALL are true:

- `KMC_ENABLE_PROFILE_PREFERENCES_V2=true`
- `KMC_PROFILE_STAGING_PROJECT_ID=<ISOLATED_STAGING_FIREBASE_PROJECT_ID>`
- `GCLOUD_PROJECT` or `GOOGLE_CLOUD_PROJECT` equals that staging project ID
- Project ID is **not** `kutchmuslimcommunity-12f45`

The dependent lookup separately requires Step 10's `KMC_ENABLE_PRIVATE_DIRECTORY_V2`, `KMC_DIRECTORY_STAGING_PROJECT_ID` and vetted consent/registry records. It is additionally guarded by App Check and a per-UID request budget. No flags were enabled and no deployment took place in this task.

## Verified here

- `cd functions && npm test`: 105 passed, 0 failed (baseline 98; 7 new pure policy tests).
- `cd functions && npm run check`: passed JavaScript syntax checks.
- `cd security/staging/tests && npm run test:offline`: 12 passed, 0 failed (baseline 10; 2 added static checks).
- `cd security/staging/tests && npm run test:syntax`: passed JS emulator test source syntax.
- Android `./gradlew --offline :app:compileDebugKotlin --no-daemon`: **NOT RUN TO COMPILATION**. Wrapper attempted fetch of Gradle 9.6.0 and failed `UnknownHostException: services.gradle.org`; Android SDK is also unavailable in this environment.
- Firebase emulator: **NOT EXECUTED**; `npm run test:emulator` failed because Firebase CLI and `@firebase/rules-unit-testing` are not installed here. Static rule tests are not substitutes.
- Live Firebase, App Check, real SMS, physical Android device, release AAB and Play Console: **NOT VERIFIED**. No live data or rules were modified.

## Critical remaining blockers

1. **Main Profile Save All** still batches many updates directly to private `users/{uid}` and specialized profile documents; staging rules deny the general user-document update, so that save path requires a server-side validated, partial-update contract and staging integration tests before it can work safely. Updating a mobile number requires a dedicated verified-number-change workflow, not a general profile edit.
2. Other Profile special actions and private media path review remain unfinished, including publication/revocation verification and Storage download-token exposure risk.
3. Staging Firestore & Storage rule unit tests were authored but not executed, and neither Android compilation nor real-device OTP verification has passed.
4. The mobile-number initial password remains predictable (a user-selected product requirement). First-login OTP, rate limits and account-security hardening must be evaluated end-to-end before public launch.
5. Stats counter migration/backfill, census approval, consent backfill, broader modules, admin approval UI, localization completeness, emulator permissions, real-device testing and signed optimized release AAB remain open.

## Exact Windows verification commands

```powershell
cd 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community'
cd functions
npm install
npm run check
npm test
cd ..\security\staging\tests
npm install
npm run test:offline
npm run test:emulator
cd ..\..\..
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:assembleDebug
```

Run Firebase emulators using only a **demo/isolated staging** project. The script in `security/staging/tests/package.json` targets `demo-kmc-step9`; never point it to live Firebase. For release builds, configure signing separately and run a gated `bundleRelease` only after backend and on-device tests pass.

## Recommended Step 13

Build a **server-owned, validated Main Profile Save All** workflow. Split low-risk, server-validated editable fields from protected identity, DOB/member records, phone-number ownership, private specialized profiles and dependent relationship approval. Preserve existing Profile UI. Then run the real emulator and Android build from a provisioned Windows/Android SDK environment. Avoid activating staging functions in production.
