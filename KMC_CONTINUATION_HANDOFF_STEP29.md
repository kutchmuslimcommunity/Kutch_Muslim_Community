# Complete Development Handoff — Kutch Muslim Community 2.0 through Step 29

**Newest complete project ZIP:** `KMC_Step29_COMPLETE_NATIVE_SOURCE_20261113.zip`. Root directory: `Kutch_Muslim_Community/`. **Changes-only ZIP:** `KMC_Step29_RECOVERY_UI_PATCH_20261113.zip`. **Full changed files:** `KMC_Step29_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`.

## Current milestone: Step 29

Password Recovery UI refactored: `KmcPasswordRecoveryScreen.kt` still coordinates the same three-step flow (member details → Firebase phone OTP → new password), but every Compose widget, text input, localized text and visual style lives in `RecoveryUi.kt`, backed by immutable `RecoveryUiState.kt`. Three previews support English and Gujarati layout inspection without network access. Eight new source-boundary checks and 10 standalone Kotlin-state checks passed; global UI scanner now includes Recovery. No change to backend logic or live Firebase.

**Additional verification:** 215 backend Node tests, 33 tool/source regression tests, JS syntax and 26/26 named callable contract passed. `:app:compileDebugKotlin` could not start due to unavailable Gradle 9.6 distribution; Firebase Emulator, SMS on physical devices and signed release build have not been run. **Release source gate has six blockers; NOT production-ready.** See `STEP29_RECOVERY_UI_STATUS.md` and `verification/step29/` for logs.

## Standing requirements to preserve

- Develop native Kotlin/Jetpack Compose Kutch Muslim Community 2.0 enterprise Android app, package `com.kutchmuslim.enterprise`; region `asia-south1`; live Firebase project `kutchmuslimcommunity-12f45` MUST NOT be overwritten with staging code or rules.
- Flutter project and Word formula are intended feature/UI specification, NOT working production architecture.
- Registration is census-first: save basic community member details even for non-app users; do not force sign-in/OTP during census registration. At app activation, require OTP once for phone ownership; initial password convention is the registered 10-digit mobile number; subsequent Member ID/password logins do not require repeated OTP. OTP is used for sensitive credential changes. Predictability of this password is a serious security risk and requires staged verification/rate limiting.
- Home has 10 feature cards: Job; Matrimony; Emergency (Blood, Ambulance); Assistance (Doctors, Lawyers, Legal); Family Tree; Publish (Death, Job, Event); Masjid/Madresa/Trust; Members; Loan; Donations. Preserve screenshot design, correct icons and approved Home styling. Loans and Donations deferred, Trust and separate Lawyers/Legal remain incomplete.
- Full English/Gujarati; finalized Home/Login/Registration/Profile designs should be preserved; separation of UI presentation from repository/functionality is mandatory. Back arrow, centered localized title and Home icon on non-Home screens except any already finalized exceptions.
- Feature completion requires running UI actions + actual backend integration; pure source static checks DO NOT prove runtime success.
- User prefers no need for project ZIP re-upload when latest in conversation; provide complete revised source files with exact paths, cumulative project ZIP, small patch ZIP, test evidence and handoff with warning for long conversations.

## Current UI status

Separation implemented through Steps 24-29 for Jobs, Polls, Latest Updates, Members, Help, Feedback, Publish, Publication Review, Family Tree, Religious, Login and Password Recovery. Registration and Profile/Specialized Profile still have large mixed presentation/logic code; their UI separation is next. Real screens are NOT all functional/verified. Admin and Safety work remains unfinished; Loan/Donation deferred.

## Six release blocks to clear

1. Real end-to-end first-login OTP and UID/Member ID activation tests.
2. Backend password recovery updates disabled; require staged verification before enabling.
3. App Check enforcement disabled on callables.
4. Deny-by-default staging rules not reconciled/tested/deployed with actual rules.
5. No isolated staging Firebase environment.
6. Release R8/minification disabled and untested.

Also must obtain real Android debug and release builds, Emulator permission tests, physical Android OTP/device tests, privacy/Play policy compliance and signed AAB.

## Next Step 30

Continue Registration UI separation without changing its census-first behavior or its already finalized forms. Favor safe incremental edits and regression tests. Use the Step 29 ZIP as the latest baseline, not any earlier snapshots. Build verification in Windows: `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip "C:\Gradle\gradle-9.6.0-bin.zip"`, with the required Android SDK and JDK 21. Preserve and inspect actual build failures rather than claiming success.

---

## Earlier cumulative handoff (through Step 28; retained intact)

# KMC Complete Continuation Handoff — Step 27

**Newest complete source:** `KMC_Step27_COMPLETE_NATIVE_SOURCE_20261113.zip` (root: `Kutch_Muslim_Community/`). New changes-only ZIP: `KMC_Step27_UI_SEPARATION_PATCH_20261113.zip`. Full replacement file contents: `KMC_Step27_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`.

**What's new:** Completed visual/UI separation for Publish, reviewer, Religious Directory including editor/detail, and Family Tree. `PublishUi.kt`, `PublicationReviewUi.kt`, `ReligiousUi.kt`, `FamilyTreeUi.kt` own Compose presentation without Firebase/platform requests. Their existing screens continue to coordinate Firebase, native picker and state. Three debug-only Compose previews added. Existing Home 10-card navigation, login, registration, profiles, backend Cloud Functions, Firestore rules and family privacy backend remain unchanged. Fixed stale source-level Polls security test (now tests repository rather than expecting callables inside Screen).

**Verified here:** 215 backend tests, 30 offline security checks, six Step 27 contracts, original six UI feature groups + five new presentation boundaries, 26/26 static callable-name checks, JS syntax and standalone pure Kotlin models passed. **NOT VERIFIED:** Android compilation because Gradle wrapper download fails DNS; Firebase Emulator, real Android OTP, release AAB and Google Play. See `STEP27_UI_ARCHITECTURE_STATUS.md` and `verification/step27/`. No live Firebase changes.

**Resume at Step 28:** Highest priority: actual Android build and Firebase Emulator validation in Windows/CI. Then remaining UI separation and real feature completeness. Keep the latest user's grouping exactly: Job, Matrimony, Emergency (Blood/Ambulance), Assistance (Doctors/Lawyers/Legal), Family Tree, Publish (Death/Job/Event), Masjid/Madresa/Trust, Members, Loan, Donations. Loan/Donations deferred; Trust is not yet real; Lawyers and Legal same underlying service pending separate model.

**Critical standing preferences:** User wants full code with exact file paths for every changed file, complete cumulative ZIP and continuation summary; don't waste credits or request old ZIP again. Avoid claiming release readiness without real build, Firebase integration, physical-device tests and Play readiness. User wants warning when chat gets long; cannot measure exact remaining limit. This conversation is already exceptionally long.

---

## Step 26 handoff and cumulative history (preserved)

# KMC Complete Continuation Handoff — Steps 1–25

**Latest complete source:** `KMC_Step25_COMPLETE_NATIVE_SOURCE_20261113.zip`, containing `Kutch_Muslim_Community/` and all cumulative source changes. **Latest changes-only ZIP:** `KMC_Step25_UI_FEEDBACK_PATCH_20261113.zip`. Full replacement texts: `KMC_Step25_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`.

**What the user wants:** Complete native Kotlin/Compose Android Kutch Muslim Community app for a future 100M-member scale ambition; Word manual and old Flutter source are feature/UI references, not functioning backend proof. Finish genuinely working, secure app with verified Firebase/real-device/Google Play release. Preserve finalized Home/Login/Registration/Profile designs. Each page's `*Ui.kt` must contain visual Compose components ONLY, with state in `*Screen.kt`/ViewModel, Firebase in `*Repository.kt`, standalone model/validation. English/Gujarati and responsive low-cost-device layouts. User requests full changed files + exact paths, complete source ZIP and handoff at each milestone. Chat already extremely long; do not claim an exact limit.

**Identity specification:** Basic registration is census intake for even non-app members. 8-digit Member ID. First attempt to activate app requires one-time SMS OTP ownership; initial password equals registered 10-digit mobile, ordinary later logins Member ID + password without repeated OTP; optional password/mobile changes with verification. The predictable default password remains a material security/abuse risk. Specialized Profile optional. Existing live Firebase project `kutchmuslimcommunity-12f45` must remain untouched without staged safe migration. Founder ID `10527658` is protected. Loans/Donations deferred; Admin/Safety not yet complete.

**Step 25 delivered:** Separate themed UI for Help/Emergency and Feedback, with controllers, models and transport repositories. Feedback now uses owner-authorized staging callables instead of direct Firebase user/ticket collection operations; private ticket owner query/allowlisted DTO, server-controlled status/routing/identity, per-user submission budget, denial staging rules and tests. Added bilingual category dropdown and two more debug-only previews. See `STEP25_UI_ARCHITECTURE_STATUS.md` for exact files and security flags.

**Evidence:** 215 backend tests passed; 18 combined static/tool tests; 6 UI isolation contracts passed; 2 pure Kotlin models compiled; 26/26 Kotlin callable names statically match server exports; 0 direct Firestore BLOCKER and 7 REVIEW calls. JavaScript syntax passed. Android compiler could NOT start because Gradle distribution unavailable; Android SDK 37 and Firebase CLI unavailable; Emulator, device and signed production AAB NOT verified. **DO NOT CLAIM RELEASE READY.**

**Next Step 26:** Separate Publish/moderator UI from backend logic and continue frontend isolation. More urgent production dependencies: run real Android compile and Firebase Rules Emulator in proper Windows/CI environment, resolve actual errors, configure staging/OTP and validate signed release/device readiness. Do not silently bypass fail-closed staging flags.

---

## Original Step 24 handoff with complete prior Steps 1–23 history

# KMC Continuation Handoff — Step 24 (UI Architecture)

**Latest project package:** `KMC_Step24_COMPLETE_NATIVE_SOURCE_20261113.zip` with root folder `Kutch_Muslim_Community/`. Earlier Step 23 ZIP is the baseline; complete cumulative source remains in this package.

**User requirement:** every future page UI in separate Kotlin `*Ui.kt`; change visual layouts without modifying Firebase/business logic. Preserve finalized Home/Login/Registration/Profile designs. Wants honest feature readiness and modern English/Gujarati blue UI. Full Android/device/Firebase tests mandatory before release.

**Step 24:** extracted Jobs, Polls, Updates, Leadership to separate UI/model/contracts. Polls callable logic moved into `PollsRepository.kt`, controllers still preserve navigation signatures. Added four Android Studio design-only previews (debug source) and `tools/verify_ui_separation.py` guard. Source audit details in `STEP24_UI_READINESS_AUDIT.md`. All previous live Firebase and backend source unchanged.

**Verification:** 202 Node backend tests passed; four pure Kotlin UI model files compiled with local `kotlinc`; UI separation guard passed for four features. **NO full Android build, emulator, signed AAB, real SMS/device test or Firebase production deployment.**

**Remaining UI architecture:** Help, Feedback, Publish, Religious, Family, Specialized Directory, Registration, Profile, Password Recovery, Login, Home still need final separation or assessment. Safety/Admin not implemented in native scope; Loan/Donation deferred. Do not call all screens complete.

**Next development:** Continue isolation beginning with Help + Feedback, plus integration testing of restricted Firebase rules. Android compilation first once Windows/CI SDK and Gradle distribution are available. User explicitly asks for pre-limit handoff; include complete ZIP + this file in new chat.

---

## Complete previous handoff (Steps 1–23)

# CURRENT HANDOFF — Kutch Muslim Community 2.0 through Step 23

**Current complete project:** `KMC_Step23_COMPLETE_NATIVE_SOURCE_20261113.zip`. Project folder inside ZIP: `Kutch_Muslim_Community/`.

**Latest work:** Step 23 fixed the server-side census first-login idempotent retry defect, ensuring a verified existing UID and its own memberId query are accepted only when all registry/claim/profile states agree. Seven new in-memory callable tests added, two new policy tests, and a Windows local-Gradle build helper included. 202 backend tests, 30 offline staging tests and all 25 callable name checks pass. Android compilation still cannot start because Gradle is unavailable and services.gradle.org DNS resolution fails. No Firebase CLI/Emulator, no device, no staging deployment. Six release gates remain. `STEP23_ACTIVATION_RETRY_STATUS.md` contains exact commands, logs, changed files and security caveats.

**Product and architecture requirements:** native Kotlin/Jetpack Compose Android; one Member ID, English/Gujarati, census-first basic registration for community statistics, first-app-login SMS OTP, initial password ten-digit mobile (user choice), subsequent Member ID/password no repeat OTP, optional change with verification. Flutter and Word files are design/functional references, not vetted production architecture. Approved Home/Login/Registration/Profile UI preserved; large-scale ambition (100M users) not verified; offline-first and server-authorized privacy. Loans/Donations deferred. No live production Firebase mutation without safeguards.

**Next milestone Step 24:** Run `tools/verify_step23_windows.ps1` in a real Windows development environment with official Gradle 9.6.0 ZIP, JDK 21 and Android SDK 37, or run `.github/workflows/kmc-verification.yml` in an accessible private GitHub repository. Use *actual* Android build errors to fix source compilation. Install Firebase CLI/test dependencies and run Emulator tests on isolated `demo-kmc-step9`, then establish a separate staging Firebase project for OTP integration. Preserve completed code; do not fabricate build success or live-device results.

**Privacy and production:** The live project `kutchmuslimcommunity-12f45` remains untouched. Signed production AAB, real phone/SMS and Google Play release checks have NOT passed. Keep using a separate staging environment.

---

# CUMULATIVE HISTORY FROM PREVIOUS STEPS

# Kutch Muslim Community 2.0 — Continuation Handoff through Step 20

**LATEST FULL PROJECT**: `KMC_Step20_COMPLETE_NATIVE_SOURCE_20261112.zip`; contains `Kutch_Muslim_Community/` source folder. All earlier work through Step 19 retained, including original Gradle wrapper JAR, prior implementation notes and tests.

**Important workflow:** User wants us to continue each step autonomously; preserve approved Native Home/Login/Registration/Profile UI, server-first privacy, bilingual Gujarati+English, member census-first registration. Provide a complete cumulative project ZIP, changed-file copy/paste Markdown, and proactive chat-length handoff. User allows source edits but not unsafe production deletion or blind Firebase deployment. Chat is very long; recommend next chat begins with this ZIP and this handoff.

**Step 20 outcome:** The nine known direct Firestore violations in Help/Jobs/Publish/Registration catalogs were migrated to staging-only callables and curated projections; the source scanner now reports 0 BLOCKERS/10 REVIEW. Pub/Help/Jobs use `CallablePages`. Server-only publication submissions, owner-constrained private photos and separate listing/phone consent were introduced. Verified 175 backend unit tests, 27 offline security static tests, 24/24 named callables and six Step 20 contract tests. Actual Android build, Firebase Emulator, staging and real-device checks remain UNVERIFIED. See `STEP20_STAGING_DIRECTORY_PUBLISH_STATUS.md` for exact files, data contracts, flags, risks and commands.

**Next:** Step 21 server-side moderator approval and curated listing ingestion, then actual Android/Emulator validation. Do not mistake source code for a production-ready app. Live Firebase project `kutchmuslimcommunity-12f45` must not be modified as part of staging work.

---

## Full prior handoff (Steps 1–19 retained)

# Kutch Muslim Community 2.0 — Complete Continuation Handoff Through Step 19

**Preferred baseline**: `KMC_Step19_COMPLETE_NATIVE_SOURCE_20261112.zip`, not earlier incomplete ZIPs. Project root within archive is `Kutch_Muslim_Community/`. The user wants full source, changed file contents, truthful status and ongoing chat-limit warnings. The previous 18-step handoff is preserved verbatim below for exhaustive context.

## Step 19 latest additions

- **CRITICAL ZIP defect repaired**: The Step 18 complete ZIP omitted `gradle/wrapper/gradle-wrapper.jar`. Restored exact binary from original Step 18 working folder; Step 19 complete ZIP must include it. Wrapper now launches, but Gradle download is blocked by restricted DNS.
- **Native Profile first-phone-OTP fix**: `KmcMemberProfileScreen.kt` now delegates identity guard to `MemberProfileIdentity.kt`, supporting an exact registered Firebase phone match for the authenticated UID when synthetic email is temporarily absent, as well as exact Member ID email login. Eight standalone Kotlin checks pass. Eight JUnit methods are added but not executed.
- **Nine confirmed staging rule/direct-client access blockers** found across Help, Jobs, Publish and registration catalogs, detailed in `verification/step19/client-firestore-audit.json`. CI and Windows now run an explicitly failing strict release gate until those are fixed. Do NOT relax the deny-by-default rules.
- **Verification**: 154 Node backend tests PASS, 24 offline security checks PASS, 9 toolchain checks PASS, 7 scanner tests PASS, 8 standalone Kotlin checks PASS, 19/19 callable names matched; actual full Gradle build BLOCKED by DNS, Firebase Emulator/real device NOT TESTED. No Firebase production changes.
- **Next Step 20**: Migrate the nine blocked direct client access paths to audited server-side directory/publication/catalog endpoints, then run real Firebase Emulator and Android builds. Details in `STEP19_BUILD_AND_INTEGRATION_STATUS.md`.

## Development intent and irreversible-action safeguards

- Census-first basic member registration; no Firebase Auth account needed for non-app community members. Statistics include uniquely approved records, regardless of login. First login requires one phone OTP; later logins Member ID + initial 10-digit mobile password without repeat OTP; optional password/mobile changes need ownership verification. Default password is predictable and is a significant security risk requiring abuse defenses.
- Native Kotlin + Compose is implementation source; Word manual and unfinished Flutter source specify UI/features, not reliable production architecture. Preserve finalized Home/Login/Registration/Profile designs. English/Gujarati, family hierarchy, admin/consent rules. Exclude Loan/Donation until later.
- Live Firebase project: `kutchmuslimcommunity-12f45`, region `asia-south1`. NEVER deploy staging rules to it; no production data mutation without safeguards and explicit permission. Isolated staging only.
- The application remains NOT PRODUCTION-READY until full Android debug/release build, emulator permission tests, staging Firebase, physical OTP testing and Play requirements are fulfilled.

---

## Cumulative Step 18 handoff (preserved)

# Kutch Muslim Community 2.0 — Continuation Handoff (Step 16)

**Current code baseline:** Complete `KMC_Step16_COMPLETE_NATIVE_SOURCE_20261112.zip`, extracted project root `Kutch_Muslim_Community`.
**Windows project path:** `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`
**App package:** `com.kutchmuslim.enterprise`. **Functions region:** `asia-south1`. **LIVE PROJECT:** `kutchmuslimcommunity-12f45` (DO NOT DEPLOY THIS STAGING PATCH THERE).

## Key rules from user (continue without re-asking)
- App = native Kotlin/Jetpack Compose Android, source-of-truth: current Kotlin app; original Flutter and Word formula are design/feature references, not production architecture.
- Community registration = census-first approved member records, including non-app users. Activated user only: 8-digit Member ID; default password = 10-digit registered mobile number; first login must verify OTP once against saved mobile; ordinary subsequent logins use Member ID+password, optional password changes. This predictable password remains a major security risk; account activation and security reviews are required.
- Existing finalized Home, Login, Registration and Profile UI should not be redesigned casually. Home: no 'Let's Get Together', feature grid label 'Feature', remove extra nearby Masjid logo, six-row stats, hierarchy icon. Non-Home: back arrow, centered bilingual title, Home icon. English/Gujarati everywhere. Family tree and directories consent-controlled. 100M future scaling ambition is architectural, not verified capacity.
- Admin, Safety, Loan, Donation require phased review; Loan and Donation deferred. Protect Founder Master Admin from role changes. Keep production data untouched without authorization.
- User requests COMPLETE project ZIP, patch, full changed-source markdown, updated thorough continuation handoff each step, plus warnings as long chat nears context limits. Cannot know exact limit.

## Steps 1–15 (summary)
1. Project baseline audit, removed unsafe Home stats fallback.
2–3. Member identity policy and atomic Member ID reservation foundation.
4–6. Phone OTP coordinator; census activation and linked member login staging components.
7–8. Census-first intake/reviewer approval and approved member first OTP account activation; still needs real staging integration.
9. Deny-by-default staging Firestore/Storage rules and initial rule tests.
10. Consent-controlled Member ID lookup and paginated leadership directory.
11. Member privacy consent, Family Tree server lookup and dual-reviewed leadership publication.
12. Backend-controlled quick preferences and dependent lookup.
13. Server-authorized revision-checked Profile Save.
14. Owner-private Career CV, Matrimonial photo metadata and server-controlled visibility.
15. Local automated verification tools and detection of four dangling native callable references; Android/Emulator builds blocked by missing toolchain.

## Step 16 implemented
- `functions/polls_policy.js`: pure data, eligibility, audience, timing, publishing scope, rate and result-aggregation policies.
- `functions/polls.js`: staging-only `listPolls`, `getPollResults`, `votePoll` plus `createCommunityPollV2` and `closeCommunityPollV2` under a separately granted poll-publisher scope. Each request requires active Firebase membership, rate budget and App Check; vote writes are Firestore transactional to prevent duplicate UID votes; aggregates are 32 server-owned shards per poll. Anonymous vote documents omit selected option, though infrastructure-level anonymity is **not** cryptographically guaranteed.
- `functions/index.js`, `functions/package.json`: exports and tests wired.
- `functions/polls_policy.test.js`: security and data policy regression tests.
- `app/src/main/java/com/kutchmuslim/enterprise/features/shared/PagedData.kt`: removes unused `MemberProjectionPages` with a missing, unscoped `listMemberProjections` endpoint. Existing Leadership already uses `listCommunityLeadershipV2`; specialized directories use their own validated API. No UI rework.
- `security/staging/firestore.rules`: expressly denies client reads/writes to poll documents, vote records, aggregate shards, authorizations, rate counters and audit logs.
- Security offline and Emulator test source extended for those collections; Emulator execution still unavailable here.

## Step 16 verification **actually performed**
- `npm --prefix functions test`: **150 passed, 0 failed**. These are policies and other backend unit tests; not real Firebase integration tests.
- `npm --prefix functions run check`: **passed** JavaScript syntax checks.
- `npm --prefix security/staging/tests run test:offline`: **23 passed, 0 failed** (static source checks, not rules execution).
- `node tools/check_callable_contract.cjs`: **19 Kotlin callable symbols checked, 19 locally exported, 0 missing**. This checks names only, not runtime schema/deployment.
- `node --check security/staging/tests/firestore.rules.test.cjs`: **passed syntax**.
- Android Gradle build, emulator Firestore rules, physical-device SMS/login, Firebase staging deployment, signed AAB and Play Console validation: **NOT RUN / NOT VERIFIED**. No production Firebase changes made.

## Poll contract and policy
- Collection `enterpriseCommunityPollsV2/{pollId}`: `published:true`, `status:'active'|'closed'`, `question`, `options` 2–6 unique text choices, `audienceType:'everyone'|'taluka'|'samaj'|'cityVillage'`, `audienceValue`, `startAtMs`,`endAtMs`, `anonymous` and `showResultsBeforeClose` booleans. Only backend-published docs are visible.
- Server `listPolls({limit:1..25,cursor?})` -> `{polls:[{id,question,options,status,startAtMs,endAtMs,anonymous,canVote,hasVoted,resultsVisible}],cursor?}`. Bounded server scanning and paged results.
- Server `votePoll({pollId,option})` -> `{voted:true,pollId}`, one vote per Firebase UID via a private transaction-created ballot doc; selected choice is not stored on anonymous ballots; server increment to one deterministic counter shard.
- Server `getPollResults({pollId})` -> `{pollId,voteCounts:{[option]:integer},totalVotes}` when audience-eligible and results enabled or poll ended/closed.
- `createCommunityPollV2` and `closeCommunityPollV2` are intended for FUTURE admin UI, only when a trusted operator issues `enterprisePollPublisherScopesV2/{uid}` with permitted audience scope. Native admin poll authoring UI is not implemented in this step.
- Staging-only flag: **all three** must hold: `KMC_ENABLE_POLLS_V2=true`, `KMC_POLLS_STAGING_PROJECT_ID=<isolated staging project>`, and project ID matches staging AND is not live project. `enforceAppCheck:true`.

## Highest-priority remaining blockers
1. Verify Firebase Functions runtime and Firestore/Storage Security Rules in a REAL isolated staging project/Emulator. Node modules/CLI and Android toolchain were unavailable in this environment; previously configured CI/Windows scripts exist but are unexecuted in real Android SDK.
2. Make the **first genuine Android debug/release compile** with logs and fix compiler errors; validate Kotlin UI and API parsing.
3. Test end-to-end census -> reviewer approval -> one-time SMS OTP -> same UID activation -> future Member ID/password -> protected profile save -> directory and polls; reconcile legacy users and Member IDs; NEVER alter live database without migration rehearsal.
4. Add authorized Admin Poll create/close UI or approved seeding tools; test voting under two simultaneous requests and validate `resultsVisible` and anonymous poll semantics on Firebase Emulator.
5. Implement user-visible security/privacy handling for the predictable default mobile password. Separate profile phone change with OTP and password recovery from registration; test abuse limits and account ownership.
6. Audit remaining modules (Jobs, Matrimonial, Masjid/Madresa, Emergency, Publish, Family Tree and leadership) for complete data integration, permissions, multilingual UI, pagination and cache.
7. Production readiness: App Check, performance benchmarking, safe indexes and statistics backfill, test coverage, signing/obfuscation, Play policies, real-device tests and a staged deployment/rollback plan.

## Commands on Windows (project root)
```powershell
node .\tools\check_callable_contract.cjs
npm --prefix .\functions test
npm --prefix .\functions run check
npm --prefix .\security\staging\tests run test:offline
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```
Use actual staging Emulator configuration with `firebase.staging.json`; never use live project as a test target. `tools/verify_step15_windows.ps1` is named for its creation step but remains applicable. Check `verification/windows` outputs.

## HONEST STATUS
Step 16 backend source compiles syntactically and unit tests pass. **It is not deployed, not integrated on physical devices, and not production-ready.** Keep prior snapshots/hand-offs for context. Do not promise background progress or assume access to user's Windows PC.

---

## Step 15 detailed handoff (verbatim reference)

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

---

# Step 17 — Source verification, authentication-rule correction, and executable callable integration tests

Snapshot date: 2026-11-12. This document contains the complete preceding Step 16 handoff above and this incremental Step 17 section.

**Implementation:** Safely handle optional Firebase JWT authentication claims in the *staging* Firestore and Storage rules. Firestore uses Map.get(key, default); Storage uses explicit key-presence checks because its rules map API differs. Added four actual Poll callable handler tests using an isolated in-memory Firebase stub. Updated `functions/package.json`, added regression checks and verification logs.

**Verified in this conversation and runtime:** `npm --prefix functions test` **154/154 pass**; `npm --prefix security/staging/tests run test:offline` **24/24 pass**; JS syntax **PASS**; source callable-name coverage **19/19**; standalone Kotlin model compilation **PASS**. The four new backend tests are in-process substitutes, not real Firestore Emulator tests.

**Unverified / hard blockers:** `./gradlew :app:assembleDebug` could not download Gradle 9.6.0 (`UnknownHostException` for `services.gradle.org`). Firebase Rules Emulator testing blocked because `firebase` CLI/packages are not installed. Android SDK, ADB, live Firebase staging, real OTP, release signing and physical Android devices not available in this runtime. Do not claim release readiness or make any production Firebase changes.

**Step 17 files:** `functions/polls_callable.test.js`, `functions/package.json`, `security/staging/firestore.rules`, `security/staging/storage.rules`, `security/staging/tests/offline.guard.test.cjs`, `STEP17_BUILD_AND_RULES_REPORT.md`, `STEP17_CHANGE_MANIFEST.json`, `verification/step17/*.log`. The complete `KMC_Step17_COMPLETE_NATIVE_SOURCE_20261112.zip` preserves all previous Steps 1–16 plus Step 17.

**Continue with Step 18:** Run actual Android/Firebase Emulator tests on a Windows or CI environment equipped with Gradle 9.6, Android SDK 37, JDK 21, Node 22 and Firebase CLI/test packages. Use `tools/verify_step15_windows.ps1`; fix compilation/permission errors identified by actual logs. Stage only; do not deploy existing experimental features to production. Once tests pass, verify census-first OTP and subsequent mobile-password sign-in on a physical Android device and finalize release gates.


---

# Step 18 continuation: toolchain alignment, offline verification and blocked full builds

This continuation is part of the cumulative Steps 1–18 project handoff. All Step 17 files, source and earlier status reports remain in this project ZIP.

**Key correction:** `gradle/gradle-daemon-jvm.properties` demanded JDK 25 while GitHub Actions used JDK 21. Updated the criteria to Java 21 and removed stale Java 25 download URLs. CI preflight and Windows verification now run seven consistency tests before Android builds. CI installs API 37 and Android Build Tools 36.0.0.

**Changed files:** `.github/workflows/kmc-verification.yml`; `gradle/gradle-daemon-jvm.properties`; `tools/verify_step15_windows.ps1`; new `tools/toolchain_consistency.test.cjs`. See `STEP18_CHANGE_MANIFEST.json` and `STEP18_INTEGRATION_VERIFICATION.md`.

**Actual results:** 154 backend tests PASS; 24 offline security tests PASS; 7 toolchain consistency tests PASS; JavaScript syntax PASS; 19/19 callable names MATCH; three self-contained Kotlin models COMPILE. Full Gradle build BLOCKED: restricted runtime cannot resolve services.gradle.org, so no compile result, APK, or AAB. Firebase emulator BLOCKED: CLI/dependencies absent. No physical Android device, no SMS OTP, no live staging and no Firebase production changes. No release certification.

**Next milestone Step 19:** Execute Android/Firebase jobs in an environment with JDK 21, Gradle 9.6.0, Android SDK 37, Build Tools 36.0.0, Node 22, Firebase CLI and Emulator Suite; fix compilation and rules failures based on actual logs; then verify staging OTP on real Android devices. If GitHub repository CI is available, run the checked-in workflow on a separate branch and inspect artifacts. Preserve approved UI, one Member ID, census-first + one-time OTP activation and the separate specialized-profile model.

**Long-chat handoff:** The current conversation has 18 numbered development milestones. The Step 18 complete ZIP contains the entire cumulative native source and earlier handoffs. The Word documents and Flutter source remain the feature/UI specification; the native project is the implementation source. No claim of production readiness. Start a new conversation by sharing this Step 18 ZIP and the Step 18 handoff document.


---

# STEP 21 CONTINUATION — 2026-11-13

All Steps 1–20 (source milestones, not verified production implementation) remain in this ZIP. The latest source is Step 21. See `STEP21_PUBLICATION_REVIEW_STATUS.md` and `verification/step21/` for full evidence.

**Source milestone delivered:** Staging-only reviewer-controlled approval/rejection of Death News, Jobs, and Events; authorized reviewer scopes, double enforcement through Auth custom claim + private scoped document; transactionally written approved `news` records consumed by Home and curated job listings consumed by Jobs; secure review queue, Kotlin UI, job contact consent, Firestore query/index updates, audit logs, new tests. No live deployments or Firebase data modifications.

**Verification:** 193 backend tests, 29 offline guard/staging contract checks, JS syntax pass, and 25/25 Kotlin-Firebase callable symbols matched. Android Gradle build unable to download Gradle 9.6 (`UnknownHostException`); it **has not compiled**. Firebase Emulator, real devices, real OTP, release AAB and Google Play verification **not done**. Six source release blockers still reported by `tools/check_release_readiness.js`; results are included in ZIP.

**Next Step 22:** In an environment with Android SDK, Gradle 9.6/JDK 21 and Firebase CLI, run actual Android debug/release compile and security rules Emulator tests, fix real Kotlin and rules errors; set up isolated staging Firebase project, seed authorized reviewer identities and verify publish/approve/reject, Home/Jobs, permissions and OTP end to end. Keep production isolated. Extend rejected status visibility and safe photo delivery after foundational tests.

**User workflow contract:** User wants full Kotlin source with exact paths, concise instructions, full project archive at milestones, and advance warning when the chat is very long. User wants a release-quality, bilingual, performant, community-focused Android app; Flutter is a UI/functional reference, not code/backend to blindly copy. Census-only basic registrations are separate from activated accounts; SMS OTP is required once on first activation; future Member ID/password logins do not repeatedly require OTP. No forced custom password at census signup, and the initial password convention is registered mobile number; protect against predictable-password abuse. Loans/Donations deferred. Protect live Firebase data.


---

# STEP 22 — 2026-11-13

# Step 22 — Verification, security revocation and CI evidence

**Date:** 2026-11-13. **State:** staging source milestone; NOT production ready.
**Source baseline:** `KMC_Step21_COMPLETE_NATIVE_SOURCE_20261113.zip`.

## Implementation

1. Corrected **Firebase Storage rules** so previously activated but now `suspended` or `disabled` users cannot read or write their private media. Existing optional flags may be absent on legacy users; absence is handled safely while true flags deny access. Firestore already checked these states.
2. Added **four Firebase Emulator test cases** (suspended/disabled each: denial of existing-media read and denial of new upload) plus seeded disabled/suspended members. These tests have not yet executed in a real Firebase Emulator.
3. Added one offline security regression to verify both flags and the Emulator-test definitions.
4. Updated GitHub Actions to preserve **actual Firebase Emulator and Android Gradle failure logs** as CI artifacts, with `set -o pipefail` so failures are not swallowed by `tee`.
5. Added six Step 22 source/tooling regression checks; wired them into Windows verification and GitHub Actions.
6. Corrected misleading release-check terminology: **basic census registration intentionally requires no OTP and must not create Firebase Auth accounts**; mandatory one-time OTP is on the first account activation. The release checker explicitly remains blocked until genuine OTP integration is verified.
7. Preserved all prior Kotlin UI files and backend services; no production data or Firebase rules changed.

## Actual verification in this environment

| Check | Result | Evidence |
|---|---|---|
| Backend tests | 193 passed | `verification/step22/backend_tests.log` |
| Offline security checks | 30 passed | `verification/step22/offline_security.log` |
| New Step 22 tests | 6 passed | `verification/step22/step22_regression.log` |
| JDK/Gradle toolchain static checks | 9 passed | `verification/step22/toolchain_tests.log` |
| Kotlin MemberProfileIdentity standalone checks | 8 passed | `tools/kotlin/MemberProfileIdentitySmoke.kt` and standalone execution |
| JavaScript syntax | Passed | `verification/step22/backend_syntax.log` |
| Callable declarations to local exports | 25/25 names matched | `verification/step22/callable_contract.log` |
| Client Firestore access static audit | 0 blocker calls, 10 review calls | `verification/step22/client_access_audit.log` |
| Release readiness | BLOCKED (6 gates) | `verification/step22/release_readiness.log` |
| Actual Gradle Android build | BLOCKED before compilation: `UnknownHostException: services.gradle.org` | `verification/step22/gradle_attempt.log` |
| Actual Firebase Emulator tests | BLOCKED: `firebase` CLI unavailable | `verification/step22/staging_emulator_attempt.log` |
| Real-device OTP / staging deployment / signed AAB | NOT DONE | No relevant environment or credentials |

**Important:** Static tests do not execute Firebase Storage rule expressions. This code needs genuine Firebase Emulator execution before any deployment.

## Windows verification

Project root:
```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```
Requires JDK 21, Gradle 9.6 (wrapper can download it on a networked PC), Android SDK platform 37, Node.js 22, and Firebase CLI/test dependencies. Logs and a summary JSON are written to `verification\windows\`. Do not point this at the production Firebase project.

## GitHub Actions

`.github/workflows/kmc-verification.yml` contains **three jobs**: source/security, isolated demo Firebase Emulator, and Android debug/test/release. Newly added artifacts `kmc-firebase-emulator-log` and `kmc-android-build-log` are uploaded even if the respective tests fail. GitHub Actions only runs when the project is pushed to a repository; the user's connected GitHub repos currently do not expose a matching KMC repository, so no CI execution was possible in this turn.

## Production blockers and next work

- Six source/verification blockers remain: unverified first-login OTP activation, disabled recovery, App Check disabled on legacy callables, unreconciled production security rules, no isolated staging Firebase project alias, and release optimization disabled.
- **Step 23:** Execute actual Android/Firebase CI jobs from an accessible repository or on Windows, inspect logs, repair real compiler and rules errors. Do not claim tests passed on the basis of these scripts alone.
- After stage tests: privacy-permission regression coverage; end-to-end census intake/approval/OTP/linking/password login; publish/review/Home/Jobs; signed optimized AAB, low-end Android physical-device tests and Play Console readiness.
- Predictable mobile-number initial passwords are a user-selected behavior; ensure security controls before public release.
- Loans and Donations deferred. No production resources were changed.


## Latest deliverables and handoff

Latest complete ZIP: `KMC_Step22_COMPLETE_NATIVE_SOURCE_20261113.zip`. Patch ZIP: `KMC_Step22_STAGING_VERIFICATION_PATCH_20261113.zip`. Changed-file code: `KMC_Step22_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`. Preserve the source branch through Step 22 and continue at Step 23.


---

# KMC Step 26 — Feature Cards and Tab Navigation

**Baseline:** Step 25 complete native Kotlin source (13 November 2026)
**Scope:** UI and navigation grouping only. Existing Firebase Functions and core repositories are unchanged.

## Approved Home Feature Cards (exact order)

| # | Card label | Function / Tabs | Status |
|--:|---|---|---|
| 1 | Job | Existing Jobs directory | Existing route retained |
| 2 | Matrimony | Existing Matrimonial specialized directory | Existing route retained |
| 3 | Emergency | Blood, Ambulance | Existing Help functions, new grouped tabs |
| 4 | Assistance | Doctors, Lawyers, Legal | Existing public doctor/legal listings, new grouped tabs |
| 5 | Family Tree | Existing family tree | Existing route retained |
| 6 | Publish | Death, Job, Event | Original Publish tabs and moderation retained |
| 7 | Masjid / Madresa / Trust | Masjid, Madresa, Trust | Masjid/Madresa retained; Trust tab is intentionally not connected |
| 8 | Members | Existing member/leadership directory | Existing route retained |
| 9 | Loan | Deferred | Visible card, previous no-functionality notice |
| 10 | Donations | Deferred | Visible card, previous no-functionality notice |

## UI / Logic Separation

- `HomeFeatureCatalog.kt`: pure feature definitions; no Compose, Firebase or repositories
- `HomeFeatureGrid.kt`: two-column blue-theme-compatible 10-card UI with pastel icon backgrounds, bilingual text, accessibility labels, English/Gujarati previews
- `KmcHomeScreen.kt`: only feature click delegation updated; Welcome, latest updates, community statistics and layout otherwise unchanged
- `KmcNavigation.kt`: explicit Emergency/Assistance routes while preserving all older routes
- `HelpModels.kt`: pure tab mapping definitions; Lawyers and Legal are deliberately mapped to existing approved legal category
- `KmcHelpScreen.kt`: retains repository/booking state, exposes grouped tabs without modifying existing services
- `HelpUi.kt`: still presentation-only; renders context-specific header and labels
- `KmcReligiousScreen.kt`: adds Trust tab while preserving Masjid/Madresa lists and their edit/detail logic
- `TrustDirectoryUi.kt`: isolated Trust empty-state UI; **no fictitious data or unsecured collection reads**

**Important limitations:** The Lawyers and Legal tabs currently show the same consent-controlled legal directory until a dedicated, verified distinction is implemented. The Trust tab has no approved database/repository workflow yet. Loan and Donations remain deferred. Therefore the ten-card navigation layout is complete, but these three domain separations are not production-complete.

## Verification evidence

- Standalone Kotlin compiler executed on pure HomeFeatureCatalog + HelpModels: PASS
- Eight Kotlin contract assertions executed: PASS
- Thirteen independent source/route/security-preservation checks executed: PASS
- All 71 backend files in baseline archive are byte-identical: PASS
- Full Gradle Android build: NOT EXECUTED (Gradle/Android SDK unavailable in current environment)
- Firebase staging Emulator / real-device tests: NOT EXECUTED
- Firebase production deployment: NONE

## Remaining work and release gates

1. Build and test on your Windows machine using local Gradle, Android SDK and JDK 21; fix any compile issues identified.
2. Finish separating remaining mixed UI/repository screens, particularly Publish, Religious, Registration, Profile and Home coordinator.
3. Establish distinct secure Lawyers/Legal publication definitions, if required, without exposing private profile data.
4. Implement authorized Trust data model, create/edit/approval and directory before enabling Trust data.
5. Complete financial modules only when the deferred-release scope is approved.
6. Run Firebase Emulator allow/deny security tests, one-time OTP real-device testing and release AAB checks.

**Release status: NOT PRODUCTION READY.**

## Resume instruction

Continue from Step 26. Use the ZIP containing **this** file as the source of truth. Next, verify Android compilation and further UI/logic separation; do not blindly modify Firebase or change approved Home/Registration/Profile UI. The user's latest feature-card order is 1 Job, 2 Matrimony, 3 Emergency (Blood/Ambulance), 4 Assistance (Doctors/Lawyers/Legal), 5 Family Tree, 6 Publish (Death/Job/Event), 7 Masjid/Madresa/Trust, 8 Members, 9 Loan, 10 Donations.


---

# Step 28 — Login UI architecture separation

**Base:** Step 27 complete native Kotlin source. **Scope:** approved Login screen and Login Support UI. **Date:** 2026-11-13.

## Implementation
- Moved the existing login card, layout, Kutch map logo, language controls, error display, form fields and visual components into `app/src/main/java/com/kutchmuslim/enterprise/features/auth/LoginUi.kt`.
- Moved the existing support-dialog presentation into `app/src/main/java/com/kutchmuslim/enterprise/features/auth/LoginSupportUi.kt`.
- Retained `KmcLoginScreen.kt` as the event/state coordinator: existing Firebase repository, Member ID validation, remember-me policy, first-login OTP and census activation dialogs, login support intents and clipboard operations remain here.
- Added Android Studio previews for compact English and Gujarati login layouts. No Firebase network call is made by a preview.
- Extended offline UI-boundary guard and connected regression tests to source CI (GitHub Actions).
- Preserved exactly the public `KmcLoginScreen(onSignedIn, onRegister, onForgotPassword, onLanguageChange)` function signature, navigation, and the visual layout. No backend files or deployed Firebase resources were changed.

## Verification recorded in this work session
- `npm --prefix functions test`: **215 passed**.
- `npm --prefix functions run check`: **passed**.
- `npm --prefix security/staging/tests run test:offline`: **30 passed**.
- `node tools/check_callable_contract.cjs`: **26/26 declared callable names matched** (only static contract).
- `python tools/step28_login_ui_test.py`: **8 passed**.
- `python tools/verify_ui_separation.py`: **6 established groups + 7 presentation boundaries passed**.
- `python tools/step27_contract_test.py`: **6 passed**.
- Android Gradle invocation attempted but **distribution download failed** before Kotlin compilation (`services.gradle.org` is unavailable). No APK, AAB or device-verified proof was produced.
- Firebase Emulator Suite, live OTP, staged cloud deployment, Android UI instrumentation, physical-device testing and Google Play verification remain **not performed**.

## Remaining work / Step 29
1. Obtain Android compile results in JDK 21 + Gradle 9.6 + Android SDK 37-equipped Windows/CI environment and fix actual Kotlin errors, if any.
2. Refactor Password Recovery UI (currently large) while preserving verified OTP/recovery rules.
3. Refactor Registration and Main/Specialized Profile UI files using the same stateless UI/callback boundary, with minimal diffs and no changes to finalized UI unless separately approved.
4. Complete actual Firebase Emulator and real-device integration, reviewer/Admin modules, Trust and separate Lawyers/Legal contracts, and all release gates. Loan and Donations remain deferred.

**Security:** Current initial-password design uses the registered mobile number after one-time OTP activation, per product requirement; production hardening, rate limiting and staged activation tests remain mandatory.
**Status:** Source refactor and offline checks completed; app remains NOT production-ready.
