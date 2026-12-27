# Kutch Muslim Community 2.0 — Continuation Handoff (Step 15)

**Project:** Native Android Kotlin + Jetpack Compose, package `com.kutchmuslim.enterprise`.
**Firebase project:** `kutchmuslimcommunity-12f45`, Functions region `asia-south1`.
**Windows workspace:** `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`.
**Baseline:** `KMC_Step14_COMPLETE_NATIVE_SOURCE_20261112.zip`. **This archive:** Step 15 source.
**State:** *NOT production-ready*. No live Firebase deployment, device SMS test, verified Android APK/AAB or Play Console submission.

## Core product intent and stable decisions
- Android first; aspire to 100M-member scale through server-side pagination, caching, privacy-reviewed projections, indexes and measured backend scaling, **not** Kotlin alone.
- Smooth on budget/flagship Android; complete bilingual English/Gujarati; preserve previously finalized Login, Registration, Profile and Home UX where possible.
- Basic Registration is primarily an approved community census record; it must NOT force an active Firebase Auth account or custom password just to count a member. Census statistics count eligible registered people independently of app activations and without duplication.
- Auth: 8-digit Member ID. Initial password convention is registered 10-digit mobile number. First active-account login requires ONE SMS OTP proving control of the registered number and linking exactly one Firebase UID; later Member ID + password login without OTP. Changing password/mobile is optional (sensitive changes require verification). Predictable mobile passwords are a KNOWN substantial account-takeover risk—mitigate with effective rate limits, monitoring, and enforce initial verified ownership; discuss stronger future option without silently overriding this requirement.
- Specialized Profiles (Career, Matrimonial, Medical, Legal, Official Position) are optional and separate from census registration.
- Admin, Security/Safety Tracking, Loan and Donation were temporarily excluded from bulk migration in earlier conversations. Loan and Donation are deferred. Any Admin and Safety work requires deliberate privacy-reviewed implementation, not superficial screen copies.
- Final Home: follow the supplied screenshot; remove “Let's Get Together”; remove extra nearby Masjid logo; “Feature” not “Explore”; family-hierarchy icon; 6-row community statistics; no invented values. Home layout should otherwise remain stable.
- On non-Home screens: left Back arrow, centered translated title, right Home icon; keep existing actions. Prefer minimal explanations and full copy-paste-ready changed file contents with exact paths. Don't ask repeatedly for ZIP or re-scan the whole repo for each small edit.
- Keep all project source in a complete ZIP and a thorough updated handoff near long-chat limits, without promising an exact visible token limit.

## Implementation history, Steps 1–14 (summary of prior snapshots)
1. Baseline native architecture inspection; V2 community statistics code reviewed and legacy fallback removed in source.
2. Server-side identity validation policy.
3. Atomic Member ID reservation foundation.
4. Kotlin Firebase phone verification coordinator.
5. First-login account activation backend policy.
6. Kotlin activation and backend linking staging integration.
7. Census-first intake: basic member record without immediate Firebase account; reviewer approval; separate statistics basis.
8. Approved census record -> first verified OTP -> activation and future password login staging flow.
9. Staging Firestore and Storage deny-by-default rules plus initial test suites.
10. Consent-controlled Member ID lookup and paged leadership directory.
11. Member privacy controls, consent-aware Family Tree and staging-only leadership publication/revocation workflow.
12. Server-controlled Profile quick preferences and dependent lookup.
13. Single server-authorized Profile Save transaction; old broad client writes blocked.
14. Owner-private CV and Matrimonial photos, server-controlled attachment metadata and Matrimonial publish/hide.

Previous milestone reports are retained in the ZIP (e.g. `KMC_CONTINUATION_HANDOFF_STEP14.md`, `STEP14_PRIVATE_MEDIA_STATUS.md`). Earlier status documents indicate *source implementation*, not Android/Firebase production verification.

## Step 15 — Source verification and toolchain preparation (THIS STEP)
**Observed in this runtime:** Node 22 and JDK 21, Kotlin CLI installed. Gradle 9.6.0 not cached, Android SDK absent, Firebase CLI and Firebase testing packages absent. Network DNS cannot resolve Gradle download host.

Tests actually run:
- `npm --prefix functions test` — **138 pass, 0 fail**.
- `npm --prefix functions run check` — **pass**, syntax only.
- `npm --prefix security/staging/tests run test:offline` — **20 pass, 0 fail** (16 pre-existing offline checks + 4 new consistency guards).
- `npm --prefix security/staging/tests run test:syntax` — **pass**, syntax of test JS only.
- `kotlinc` compiled `FamilyGraph.kt` and `MemberPasswordPolicy.kt` standalone — **pass**, no Android dependencies; this is NOT an Android build.
- `node tools/check_callable_contract.cjs` — **fails by design**: 4 native callable symbols absent from checked-in Firebase exports.
- `./gradlew --version` — **failed** fetching Gradle (DNS/network unavailable).
- Firestore/Storage Emulator rules tests, actual Android build, Google Play AAB, device SMS, staging deploy: **not executed**.

### Four release-blocking missing local callable exports
1. `listPolls` — called by `features/polls/KmcPollsScreen.kt`
2. `getPollResults` — same screen
3. `votePoll` — same screen
4. `listMemberProjections` — `features/shared/PagedData.kt`

These might be present in deployed legacy Flutter Cloud Functions. **Not proven**: do not assume they are exported/deployed/compatible for native staging. The source contract tool finds 20 named Kotlin-callable uses and only 16 exported locally; computed/dynamic names need manual review.

### Fixes to Firebase Emulator test harness
- Both rule test suites now use `security/staging/tests/emulator_config.cjs`: one isolated project ID `demo-kmc-step9` and matching default Storage bucket.
- `test:emulator` uses Node `--test-concurrency=1` because both suites reset and seed Firestore at setup, avoiding parallel reset collisions.
- Four dependency-free contract tests check shared project/bucket/ports/serialized execution/no-deployment config. Their checks pass. **Actual Emulator tests have NOT been executed here**.

### Automated build/test delivery
- `tools/verify_step15_windows.ps1`: Windows verification command with backend syntax/tests, offline security, strict native callable coverage, isolated Emulator security tests and Gradle debug/unit-test/release bundle build. Records PASS/FAIL/BLOCKED and logs under `verification/windows/`. Exits nonzero for any blockers. No live data modifications or Firebase deploy commands.
- `.github/workflows/kmc-verification.yml`: source/security job, Firebase Emulator job and Android build job for GitHub Actions. Committed workflow does not imply a CI run; it must be pushed to a repository and actually executed. Debug APK and release bundle are **not signed/production validated**.
- `tools/check_callable_contract.cjs`: checked-in source symbol audit. Its default failure on missing callable contracts is intended; `--report-only` emits a report without exiting nonzero.
- `tools/staging_contract.test.cjs`: the 4 isolated source safety checks.
- `STEP15_INTEGRATION_VERIFICATION.md`: exact commands and blockers.

### Run on Windows development machine
Open the project root in PowerShell and run:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

Requires network for Gradle/npm installs unless cached, JDK 21, Android SDK/API 37, Node 22. Read `verification/windows/STEP15_RESULTS.json` and log files. The expected callable coverage FAIL is a real gate until the four backend contracts exist; do not bypass to claim production readiness.

## Next implementation tasks (Step 16 onward)
1. Implement **secure poll callable contracts** (`listPolls`, `getPollResults`, `votePoll`) with appropriate policies, voting constraints, no duplicate votes, anonymous-vote privacy, server validation, limits and backend tests, or wire the native UI to an existing verified, privacy-reviewed endpoint. Implement `listMemberProjections` or replace the native calls with a local verified, allowlisted projection service. Keep results and directories consent-controlled.
2. Run genuine Firebase Emulator tests after installing deps, and fix real rule evaluation or Kotlin ↔ Firebase request/response contract errors.
3. Obtain first successful `:app:assembleDebug` and tests on Windows/CI; resolve errors based on actual compiler logs. Do not assert builds are complete without evidence.
4. Test end-to-end staged census approval / OTP / account activation / later Member ID login / password recovery; verify there are no second Auth UIDs or duplicate census stats. Ensure disabled staging feature flags are enabled **only in authorized isolated staging** after tests.
5. Validate Profile/Family/Directory/Masjid/Home data, correct security rules, caching, pagination, privacy and consent under staging; instrument/physical-device testing.
6. Enable release optimization safely (currently `optimization.enable=false` in `app/build.gradle.kts`), sign AAB with separately managed signing material, check policy/data-deletion/app-permission and Play Console launch requirements.
7. Do NOT push production rules/functions/backfills or real user data changes without protection, dry runs, backups and separate authorization.

## Safeguards and release claims
An exported callable name is not proof of deployment. A passing policy unit test is not a Firestore Rules Emulator test. A successful debug build is not a signed release. A generated AAB is not Play approval. All are separate release acceptance gates.
