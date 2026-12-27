# Kutch Muslim Community 2.0 — Step 13: Server-Controlled Main Profile Save

Date: 12 November 2026. Source baseline: full Step 12 native project. **STAGING SOURCE ONLY, NOT DEPLOYED.**

## Source changes

1. `functions/profile_save_policy.js`: explicit allowlist for editable Main Profile fields, rejects account/member identity, DOB/mobile, roles, verification, derived MIS and protected relationship fields; age/eligibility checks, family IDs/dependents, private specialized profile field restrictions, bounded structured records, overlapping employment months and staging flag.
2. `functions/profile_save.js`: callable `saveMyProfileV2` with App Check, staged project guard, Auth + linked phone/email ownership, one Firestore transaction for Main and specialized updates; revision conflict checks; server-generated profile ownership/status/review fields; private audit without personal values.
3. `functions/index.js` and `functions/package.json`: staged callable export and test/syntax scripts.
4. `KmcMemberProfileScreen.kt`: Save All sends only changed editable fields and selected private specialized drafts to `saveMyProfileV2`; preserves UI and loaded data on failure; stops direct broad `users/{uid}` batch update. Mobile and DOB shown read-only during ordinary edit until verification-specific workflows are built. Specialized education/employment and matrimonial children structured records preserved.
5. Staging Firestore rules: explicitly deny `enterpriseMemberProfileAuditV2` client access; emulator and offline static checks updated.
6. `functions/profile_save_policy.test.js`: independent policy tests, including Kotlin schema agreement checks for specialized keys.

## Verified in this environment

- `npm --prefix functions run check` — passed (JavaScript syntax).
- `npm --prefix functions test` — **129 tests passed, 0 failed**.
- `npm --prefix security/staging/tests run test:offline` — **14 static security tests passed, 0 failed**.
- `npm --prefix security/staging/tests run test:syntax` — passed (emulator test source syntax).

## NOT verified — DO NOT CALL PRODUCTION READY

- No Android SDK or Gradle 9.6.0 distribution available here; full Kotlin build, Compose UI validation, APK/AAB build and install are unverified.
- No Firebase CLI / Emulator rules-unit-testing dependencies here; staging Firestore/Storage emulator tests and Cloud Function integration not executed.
- No real Firebase staging project is configured; `saveMyProfileV2` is **disabled by default**, and is hard-disabled on the live project `kutchmuslimcommunity-12f45`.
- No real SMS/OTP, Google Play, low-end device or performance measurements.
- No live Firebase data, deployed Cloud Functions, rules or member accounts were changed.

## Staging activation flags (do not use production)

- `KMC_ENABLE_PROFILE_SAVE_V2=true`
- `KMC_PROFILE_SAVE_STAGING_PROJECT_ID=<ISOLATED-STAGING-PROJECT>`
- `GCLOUD_PROJECT` or `GOOGLE_CLOUD_PROJECT` must match the isolated staging project; the live project ID is explicitly blocked.
- Backend callable options set `enforceAppCheck: true`. Test debug App Check with a registered debug token only in the isolated staging environment.

## Remaining caveats / blockers

1. **Direct specialized media metadata updates and matrimonial visibility changes** still use Firestore client writes; the staging rules allow some owner-specialized writes. A next milestone must move these through validated server callables and tighten specialized rules to server-owned writes only. No verified profession or official position can be inferred from self-reporting.
2. The member Profile Photo operation still saves a Firebase download URL and needs a token/privacy review.
3. Mobile-number and date-of-birth changes are held pending their own verified account/census correction workflows. Do not unprotect these fields to make Save All appear complete.
4. New callable's transaction is source-implemented but requires emulator integration tests for concurrency/conflicts, active owner verification, data loss/retries, permissions and mixed specialized saves.
5. Full app has additional release blockers: predictable initial mobile-number password (after first OTP by product choice), recovery lock, App Check rollout, census migration/reconciliation, stats backfill, legacy feature parity, tests and release builds.
6. The release-checker reports six source-level blockers. It is an older heuristic and must itself be updated as full staging/release evidence becomes available.

## Exact Windows validation commands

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

Do not deploy the staging rule file over the existing live rules. Complete staging identity records, emulator tests, Android builds and physical-device verification before any production rollout.

## Step 14 recommended

Server-authorized private media metadata and Matrimonial visibility with Storage path ownership checks, then deny direct specialized-profile client writes in staging rules and run actual Emulator Suite integration tests. Keep existing finalized UI unchanged.
