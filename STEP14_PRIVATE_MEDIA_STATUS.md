# Kutch Muslim Community 2.0 — Step 14: Private Attachments and Matrimonial Visibility

Date: 12 November 2026. Baseline: `KMC_Step13_COMPLETE_NATIVE_SOURCE_20261112.zip`. **STAGING SOURCE ONLY. NOT DEPLOYED.**

## What changed in this project snapshot

1. Added `functions/specialized_write_policy.js` with strict request/field/path/revision checks, owner-only attachment paths, size and MIME checks, matrimonial age/interest/photo-consent/partner-age validation and a fail-closed staging guard.
2. Added `functions/specialized_writes.js` with two App-Check-enforced Firebase v2 callables: `updateMyPrivateSpecializedMediaV2` and `setMyMatrimonialVisibilityV2`. Both require a Firebase-authenticated, active, verified owner tied to the SAME UID/Member ID. The media callable confirms the Storage object really exists and has an allowed content type and size before committing a private path; both use transactional revisions and private action audit records. No download-token URL is stored in a directory or user document.
3. Kotlin `SpecializedPrivateMedia.kt` no longer writes to the `specializedProfiles` Firestore collection; it submits attachment changes to the private media callable.
4. Kotlin `SpecializedMediaContent.kt` carries the existing specialized-record revision, updates local timestamps from a successful server response and keeps the approved CV/photo UI.
5. Kotlin `KmcMemberProfileScreen.kt` now calls `setMyMatrimonialVisibilityV2` instead of `document("matrimonial").update(...)`; published/hidden status is set by the server after ownership, consent and eligibility checks.
6. Staging Firestore rules now allow an activated owner to **read** private specialized records but deny **all direct client create/update/delete** on these records. Both audit collections are explicitly server-only. This is staging-only and **must not be deployed over the existing live rules**.
7. Added unit tests, security static checks and authored Firebase Emulator permission tests for direct specialized write denial.

## Verification performed in the available container

- `npm --prefix functions run check` — **PASSED** (JS syntax).
- `npm --prefix functions test` — **138 passed, 0 failed**.
- `npm --prefix security/staging/tests run test:offline` — **16 passed, 0 failed** (static checks, **not** real permission evaluation).
- `npm --prefix security/staging/tests run test:syntax` — **PASSED** (test source syntax).
- Reviewed Kotlin changed-file source and removed direct specialized-profile write call sites; **full Android compilation NOT possible** here: SDK/Gradle wrapper distribution unavailable.
- **Firebase Emulator rules tests NOT executed** here: Firebase CLI and test dependencies are unavailable.
- **No Firebase deployment or real-device SMS, Kotlin app runtime, Play Store or release AAB testing** took place.

## Callable staging controls

The new callables require all of the following:

- `KMC_ENABLE_SPECIALIZED_WRITES_V2=true`
- `KMC_SPECIALIZED_STAGING_PROJECT_ID=<ISOLATED_STAGING_FIREBASE_PROJECT>`
- Runtime `GOOGLE_CLOUD_PROJECT` (or `GCLOUD_PROJECT`) equals that staging project.
- The production Firebase project `kutchmuslimcommunity-12f45` is explicitly blocked.
- Firebase App Check enforcement is enabled on both callables. Configure valid App Check credentials in your dedicated staging environment.
- The Firebase Admin app must have an appropriately configured **default Storage bucket** for the staging project.

## Pending integration risks

1. **Do not turn on the staging function flag until the Staging Firestore rules, Android app, App Check and Backend callables have been deployed and verified together.** Otherwise client writes will be rejected.
2. The member must first save the Career/Matrimonial profile through `saveMyProfileV2` before attaching media or publishing. Older specialized docs missing canonical `ownerUid/memberId/type` require audited migration, not permission bypass.
3. Verify upload/metadata persistence, revision conflict, two-tab edits, expired session, suspended account, photo consent withdrawal, orphan-upload cleanup, nonexistent object and complete delete flow in Firebase Emulator and on physical phones.
4. Owner-only client Storage uploads still need anti-abuse budgets, lifecycle cleanup of orphaned files and malware/file-content scanning where appropriate. MIME type and size alone are not a full security/content guarantee.
5. Main Profile Photo uses a separate Firebase download URL workflow; it needs a separate privacy and token-exposure review. CV viewing through an Android external PDF viewer also requires a device privacy check.
6. Specialization publication projects public directory data asynchronously. Verify the trigger is deployed and removes entries after hidden/revoked status. The public projection deliberately **never includes private CV/photo paths**.
7. Other existing release blockers persist: predictable mobile-number initial password (intentional after first OTP by user decision), password recovery safety lock, identity/census data reconciliation, statistics backfill, full app integration, Firebase Security Rules emulator tests, Android release build, real SMS and physical-device tests.

## Windows validation commands

```powershell
cd 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community'
cd functions
npm ci
npm run check
npm test
cd ..\security\staging\tests
npm install
npm run test:offline
npm run test:emulator
cd ..\..\..
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:bundleRelease
```

`bundleRelease` output alone is not evidence of Play readiness: correct signing, Data Safety, real device testing and Google Play requirements are independent checks.

## Step 15 suggested

Stand up an isolated Firebase staging environment with rules-unit-testing dependencies, the callable flags, seeded test members and staging-only Storage bucket; run real Firebase Emulator rules tests and a full Android build, and fix actual integration errors before continuing more feature work. Never claim those checks passed until executed.
