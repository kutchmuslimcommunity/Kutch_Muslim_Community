# Step 20 — Private Firestore access remediation and staged public workflows

**Snapshot:** 12 November 2026. **Project:** Kutch Muslim Community 2.0, package `com.kutchmuslim.enterprise`.
**Baseline:** Cumulative Step 19 Kotlin source. **Live Firebase project:** `kutchmuslimcommunity-12f45` — NEVER deploy this staging patch to the live project.

## Source implementation performed

1. Replaced **all nine previously flagged** direct client queries/writes to private or restricted collections in Help, Jobs, Registration catalog loading and Publish. Strict source audit now reports **0 BLOCKER calls / 10 REVIEW calls** (REVIEW means manual Rules Emulator checks remain mandatory).
2. Added `CallablePages.kt`: bounds native directory requests to 20 items, uses opaque server cursors, handles refresh, deduplication, loading and errors. Used by Help, Jobs and Publish history.
3. Added `listCommunityRegistrationCatalogV2`: read-only allowlisted custom/legacy options for unauthenticated registration, with active+approved checks for custom entries, bilingual labels and Taluka scope. Native `RegistrationRepository.listSharedOptions()` uses the callable; bundled defaults remain available when staging is disabled.
4. Added `listCommunityPublicListingsV2`: server-curated and paginated blood donor, ambulance, medical, legal and job listing projections. Source collection `enterprisePublicListingsV2` is **not** the private `users` collection. Backend rechecks owner activation and revocable consent for people. It never serializes full member records, DOB, UID, Member ID or document paths. Donors must be aged 18–65, eligible and opted in. Telephone display requires separate owner/public projection consent. Bounded server reads and per-member rate budget protect costs.
5. Added `requestCommunityAmbulanceV2`: owner-verified, validated, private booking requests with per-member rate limits and idempotent UUID requests. The response is **Pending**, never confirmed ambulance dispatch.
6. Added server-owned `submitCommunityPublicationV2`, `listMyCommunitySubmissionsV2`, `deleteCommunityPublicationV2`, `attachCommunityPublicationPhotoV2`. Supports private, pending-review Death/Job/Event submissions; revision-check edits and owner-only deletion; deterministic death ID; daily submission budget; private JPEG attachment verification. Never auto-publishes news or marks a census member deceased. Replaced the Publish UI's private Member ID search with consent-controlled lookup and manual-name fallback for moderator review.
7. Added independent opt-in fields for blood/professional directory listing and contact numbers. Updated backend privacy policy, transaction and existing Profile consent card. Declining a listing automatically disables its public-phone consent.
8. Explicitly denied new staging Firestore collection reads/writes to clients; added owner-private JPEG-only Storage path. Added staging Firestore composite indexes for curated listings and owner publication history. No production rules or indexes changed.
9. Added 21 new pure backend tests across new policies and callable contract tests; extended offline security tests and Rules Emulator test **source**; wired tests into Windows and GitHub Actions verification. Actual Firebase Emulator execution remains unverified.

## Locally verified

- `npm --prefix functions test`: **175 passed / 0 failed** (policy and pre-existing in-process handler tests; NOT live Firebase).
- `npm --prefix functions run check`: **PASSED** syntax validation.
- `npm --prefix security/staging/tests run test:offline`: **27 passed / 0 failed** (offline static rules checks, NOT Rules Emulator).
- `npm --prefix security/staging/tests run test:syntax`: **PASSED** JS test-file syntax.
- `node --test tools/step20_contract.test.cjs`: **6 passed / 0 failed**.
- `node --test tools/client_firestore_access.test.cjs`: **7 passed / 0 failed**.
- `node --test tools/toolchain_consistency.test.cjs`: **9 passed / 0 failed**.
- `node tools/audit_client_firestore_access.cjs --strict`: **PASSED**, 0 blocked, 10 review findings.
- `node tools/check_callable_contract.cjs`: **24/24** Kotlin-referenced callable names exported in local source (presence only; schema/deployment not verified).
- `./gradlew --version`: **FAILED before compilation**, restricted runtime cannot download Gradle distribution. Full Android APK/AAB: NOT BUILT.
- Real Firebase Firestore/Storage Emulator tests: **NOT EXECUTED**; CLI/dependencies unavailable in runtime.
- Firebase staging deployment, live functions, real SMS OTP, user device, Play Console: **NOT EXECUTED**.

## Remaining critical release blockers

1. Staging Cloud Functions disabled by explicit nonproduction feature gates. Prepare a separate Firebase project and seed/review **approved curated** records in `enterprisePublicListingsV2`. Current listings may be empty until curated migration; never automatically expose donor/professional phone data from old private profiles.
2. Pending publications require a **server-authorized moderator review and approval-to-public-projection workflow** (including approved Job -> directory and Death/Event -> approved news) before they can appear on Home/Jobs. No public publishing was enabled in this step.
3. New composite indexes in `security/staging/firestore.indexes.json` must be deployed and evaluated in **staging**, not merged blindly into live. Secure migration/backfill needed for old `ambulances`, `legal_services`, `job_postings`, donor contacts and catalogs.
4. Run Firestore/Storage Rules Emulator tests with Firebase CLI and Java 21; fix real permission failures and review all 10 still-flagged source accesses and dynamic collection paths. The secure private upload rule must be tested with actual Firebase Storage Emulator.
5. Obtain successful Kotlin/Compose Android compilation and debug/release builds with JDK 21, pinned Gradle 9.6, Android SDK 37; then fix actual Kotlin compile errors. The wrapper JAR is INCLUDED in the full ZIP.
6. Test full census Registration -> reviewer approval -> OTP activation -> future Member ID/password login, Profile Save, consent, directories and Publish on a real Android device and isolated staging backend. Phone-as-default-password remains a predictable-password risk with explicit user request; further abuse defenses required.
7. Complete remaining modules/UX, account deletion, release optimization, signed AAB, privacy/permissions and Google Play readiness. No claim of production readiness.

## Staging feature flags (never use on LIVE project)

- `KMC_ENABLE_CATALOGS_V2=true` + `KMC_CATALOG_STAGING_PROJECT_ID=<isolated project>`.
- `KMC_ENABLE_PUBLIC_LISTINGS_V2=true` + `KMC_LISTINGS_STAGING_PROJECT_ID=<isolated project>`.
- `KMC_ENABLE_PUBLICATIONS_V2=true` + `KMC_PUBLICATIONS_STAGING_PROJECT_ID=<isolated project>`.
- Existing identity, preferences and other stage flags remain independently guarded.
- `enforceAppCheck: true` is set on the new callables; ensure native staging App Check credentials, not simply a bypass.

## Next development milestone — Step 21

Finish the **moderator review -> approved public projection** workflow and load safe curated directory data in an isolated staging project. Once a JDK 21/Gradle 9.6/Android SDK 37/Firebase CLI-capable environment is available, run actual CI/Emulator builds and fix real integration failures. Do not weaken security rules or mark the app released based on static tests.

## Windows verification

From `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

Tool dependencies (JDK 21, Gradle 9.6, SDK 37, Node 22 and Firebase CLI) must be installed/cached. Logs go to `verification\windows`.
