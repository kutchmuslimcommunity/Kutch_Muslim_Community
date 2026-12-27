# Step 10 — Staging member lookup and leadership directory

## Scope and source

Starts from the **actual Step 9 complete source** (`KMC_Step9_COMPLETE_NATIVE_SOURCE_20261112.zip`, unpacked working directory); carries forward all previous Kotlin, Firebase, rules and tests. **No live Firebase change, deployment, Google Play publication, or device-side change has been performed.** All new callable entrypoints are explicitly staging-only. Do not assume they work in production until staging tests, indexes and consent publication are verified.

## Implemented in this step

1. `functions/member_directory_policy.js` and tests: active/phone-linked account check; consent-and-adult-scoped exact-ID member projection; server-curated, allowlisted, consented public leadership record; strict filters and staging gate.
2. `functions/member_directory.js`: `lookupCommunityMemberV2` with authenticated, activated requester and per-UID 15 attempts / 15 minutes; no direct client reads, no DOB/mobile disclosure, no unauthenticated census name search. Returns only name, Member ID, gender and age for eligible consented adults. Unknown and hidden members share a generic not-found result. `listCommunityLeadershipV2` returns bounded pages of reviewed public leadership records without private contact fields unless contact consent exists. Both require server-side Firebase Auth phone linkage and App Check; both gated to a separately named staging project.
3. Kotlin `RegistrationRepository.lookupMember`: uses the restricted callable instead of unrestricted `users.whereEqualTo(memberId)` query. Basic registration's manual family entry remains available. Registration screen no longer interprets an inaccessible record as *unregistered*; dependents may be manually marked *unverified*.
4. Kotlin `KmcLeadershipScreen`: replaces a single listener fetching 3000 `samaj_members` records with 20-record server pages and filters; visible results come from server-curated records only. Current search operates on loaded rows. Existing AppBar/Home/Back scaffold retained.
5. Staging Firestore and Storage rules: support linked Firebase email/password tokens on later logins (while retaining phone-based OTP first login) without allowing unactivated accounts. New internal leadership projection and lookup-rate collections remain closed to client reads and writes.
6. Staging Firestore index definitions for Samaj/Taluka filtering and emulator test cases for linked email-token access and denied private collections. `firebase.staging.json` points to the isolated index file.

## Non-obvious privacy requirements / limitations

- `enterpriseCensusMembersV2` and `users/{uid}` are private. The client no longer reads a `users` listing for Registration lookup or Leadership. The callable never returns the target's raw DOB, phone, father/mother Aadhaar-derived IDs, household details, CV or sensitive fields.
- `lookupCommunityMemberV2` **will find no members until** a separately audited, server-controlled action sets `memberSearchConsent: "Yes"` on an activated adult profile. No self-serving client write to this field has been permitted by this step. Census-only records are never exposed by exact Member ID lookup. Legacy users must be reconciled with canonical registry/claims before lookup.
- `listCommunityLeadershipV2` reads only `enterprisePublicLeadershipV2`; this step intentionally **does not automatically import or publish** legacy `samaj_members`, since leadership office, verification and phone-listing consent must be independently validated. The page may show an empty state in staging until records are curated by an authorized backend workflow. `publicListingConsent: true`, `approved: true`, `status: active`, and a server-verified `verifiedByUid` are required to return a listing. Phone requires separate `publicPhoneConsent: true`. These flags must not be client-writable.
- Registration is anonymous census intake. It cannot responsibly expose an Aadhaar-derived 8-digit Member ID to full-name lookup. Family details may be typed manually, and must be reviewed on the server before being linked/confirmed.
- `MemberProjectionPages`, `FamilyRepository`, Help donor/doctor directory, Publish, Profile and other routes still contain legacy direct `users` reads. Step 9 deny-by-default rules will block them; later steps must replace these with separate privacy-reviewed APIs. No claim of full directory or family-tree parity is made here.
- The one-time SMS verification + predictable mobile-number default password remains a **credential-stuffing/account-takeover risk**. Member sign-in abuse protection and optional stronger credentials remain public-launch blockers.
- Account activation currently requires Firebase Auth account+Firestore two-phase recovery. Rules and callables are *not deployed* and must be tested with real credential refresh, collision cases and OTP.

## Staging-only environment gate

Both callables require:

- `KMC_ENABLE_PRIVATE_DIRECTORY_V2=true`
- `KMC_DIRECTORY_STAGING_PROJECT_ID=<the actual isolated staging Firebase project ID>`
- `GCLOUD_PROJECT` or `GOOGLE_CLOUD_PROJECT` equals that staging ID and is **not** `kutchmuslimcommunity-12f45`.

Do not enable these by editing source hardcoded values or deploying against live data. Enforce App Check registration in staging and test server errors. No profile-data backfill or public curation has been performed.

## Verification in this container (12 Nov 2026)

- Backend `npm --prefix functions run check`: **passed** (syntax).
- Backend `npm --prefix functions test`: **84 passed** (69 existing + 15 policy tests).
- Staging offline security checks: **9 passed** (7 existing + 2 new).
- Staging JS emulator test file syntax: **passed**.
- Full Gradle Android build: **NOT VERIFIED**. `./gradlew :app:compileDebugKotlin --offline` attempted; wrapper tried to download Gradle 9.6.0 and failed due inaccessible `services.gradle.org` (`UnknownHostException`). This is an environment issue, **not** evidence Kotlin compiles.
- Actual Firestore/Storage Emulator Suite: **NOT VERIFIED** (Firebase CLI/test dependencies and runtime emulator unavailable). Offline static checks are not real security rules tests.
- Live Firebase integration, App Check, OTP, physical Android device, release AAB and Play Console: **NOT VERIFIED**.

## Next recommended step (Step 11)

1. Run emulator integration and Gradle build in Windows Android Studio; fix compiler/rules failures, if any.
2. Implement an authorized server-curated leadership publication/withdrawal workflow, with role assignment verification, consent and phone visibility audit. Do not import all legacy leadership rows without identity reconciliation.
3. Implement member lookup consent management for activated adults; preserve default non-discoverable status, and build consent/guardian-aware family-tree APIs.
4. Replace the other direct private `users` queries with purpose-specific APIs, prioritizing Family Tree and Help, and do not include mobile or family data in public listings without permission.
5. Continue full end-to-end staging verification of registration, phone OTP, activation, subsequent password login, recovery, statistics, specialized profiles, release builds and real-device tests.

## Windows local verification commands

From project root:

```powershell
cd functions
npm install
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

Do not deploy from the staging config into the live Firebase project. Real emulator rule compilation/test execution may expose defects that static source checks cannot detect.
