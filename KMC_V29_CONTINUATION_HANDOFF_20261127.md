# KUTCH MUSLIM COMMUNITY 2.0 — V29 FULL-APP CONTINUATION HANDOFF

**Date:** 27 November 2026 (Asia/Kolkata)  
**Checkpoint label:** **V29 — continuation/handoff checkpoint, documentation only**  
**Application source baseline:** **V28.1 Family Tree deployment hotfix** (`KMC_V28_1_FAMILY_TREE_DEPLOY_FIX_FULL_PROJECT_20261127.zip`)  
**Packaged project:** `KMC_V29_FULL_PROJECT_AND_CONTINUATION_HANDOFF_20261127.zip`  
**Scope of V29:** preserve the V28.1 Android/Kotlin and Firebase source byte-for-byte and add this full-app handoff, release notes and fresh-chat starter. **V29 does not introduce, compile, deploy, or claim any new application-code fix.**  
**Live environment:** original Firebase project **`kutchmuslimcommunity-12f45`**, functions region **`asia-south1`**, functions codebase **`enterprise-recovery`**. No new project.

> **HARD STOP / CONTINUATION NOTE:** The user has confirmed that the duplicate Salma spouse issue now **works on their actual app after a targeted, backup-first Firestore reference correction**. Family Tree is intentionally **PAUSED/CLOSED for now**. Start a fresh chat by letting the user name a **different app feature**. Do not reopen Family Tree, undo the correction, recreate identities, or silently redeploy Family Tree.

---

## A. STATUS: WHAT IS REALLY CONFIRMED

### Confirmed by user or specific CLI outputs

1. **V24 shared-mobile login/activation — real Android test PASS (5/5, 23 Nov 2026):** an original activated member signed in with Member ID + password; a second member sharing the SAME registered contact mobile activated with genuine SMS OTP; the second signed in with their separate Member ID and the exact same 10-digit initial mobile-as-password; the first could still sign in; both retained independent Firebase Auth UIDs and profiles. This is feature-scoped E2E evidence, not whole-app certification.
2. **V17 registration / field-wise census storage:** a successful census registration with V2/V4/claim/submission documents was previously reported. The user confirmed **V20 Registration Family Details Fetch** works once its callable was deployed.
3. **V28 Android application installed:** user's PowerShell log on 27 Nov 2026 showed `:app:installDebug`, `Installed on 1 device`, `BUILD SUCCESSFUL` (174 actionable tasks). This verifies installation at that point, not each feature.
4. **V28 initial Family Tree Cloud Function deployment FAILED:** `ReferenceError: spouseParentIds is not defined` at `functions/family_tree.js:239` during source analysis. The V28.1 source hotfix removed the undefined export, added module-load smoke coverage and local tests. **There is no pasted CLI log independently proving the V28.1 callable was subsequently deployed**; do not invent a successful deployment claim. Inspect actual revision only if a future task needs it.
5. **27 Nov 2026 duplicate spouse root cause identified via READ-ONLY Firestore diagnostic:** the owner recorded a wife/dependent using one incorrect eight-digit Member ID, while the actual registered spouse had a **different** correct eight-digit Member ID and reciprocally referred to the owner. The wrong ID had no V2/V4 person record and no registered account in the diagnostic. The user confirmed the mistake. A backup-first, targeted correction was provided and the user then reported: **“done, it works now.”** Treat **the specific duplicate-spouse incident as user-verified resolved**. No further changes requested.
6. **Local source-level tests reported for earlier versions:** V28 Family Graph 22/22 and Node 63/63, V28.1 focused module-load/Family Tree suite 33/33; these are **local source tests**, not evidence of full E2E or overall production readiness. V29 handoff adds no new source functionality.

### Accuracy boundaries

- A user's working live Family Tree after the targeted correction does not prove every relationship/inference/privacy scenario works at 100-million-member scale.
- The actual current Firebase deploy state (individual function revisions/feature flags/indexes), the PC's possibly newer edits, and full security rules have **not been rechecked in this handoff**.
- This package is based on the **latest full source ZIP available to the assistant (V28.1)**, not a fresh dump of the user's Windows working directory. Compare before copying; **the live Firestore correction is not a source-file change and is intentionally not encoded in a ZIP**.
- No real/dummy individual family identifiers, Aadhaar-derived IDs, mobile numbers, credentials, private database exports or repair-backup contents have been added to this V29 handoff.

---

## B. PERMANENT PROJECT IDENTITY, ENVIRONMENT AND CHANGE POLICY

| Item | Contract |
|---|---|
| Product | Kutch Muslim Community 2.0 — native Android only |
| PC source root | `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community` |
| Package / Android application ID | `com.kutchmuslim.enterprise` |
| UI technology | Kotlin, Jetpack Compose, Navigation / Room, Firebase SDK |
| Cloud services | Firebase Auth, Firestore, Storage, App Check, 2nd Gen callable Cloud Functions |
| Firebase project | **`kutchmuslimcommunity-12f45` ONLY**, no replacement/staging project without explicit authorization |
| Functions region / codebase | `asia-south1` / `enterprise-recovery` |
| Device evidence | Android 16 phone installation (Redmi device) on V28 |
| Languages | English and Gujarati (ગુજરાતી), including proper script/transliteration handling |
| Primary goals | Reliable, fast, privacy-aware, scalable, offline-first, minimal network overhead |
| Android project structure | Keep the existing modules, package, navigation and approved screens; no blanket rewrite |
| Firebase data | Protect existing UID/member identity, census, profiles, claims, dependents, directory and historic records |
| Delivery style | Brief instructions; **complete content of every changed/new file plus exact relative path**; no partial snippets when implementing |

**Important project-version detail:** The available V28.1 ZIP's `gradle/libs.versions.toml` lists AGP `9.4.1`, Kotlin `2.4.10`, Compose BOM `2026.02.01`, Room `2.8.5`, and Firebase BOM `34.19.0`. Check the CURRENT local Gradle catalog, rather than relying on the older V24 handoff's Kotlin version. Functions `package.json` uses Node.js 22, although the user's local diagnostic ran under Node v24.20.0. Use the checked-in source and compatible toolchain.

### Non-negotiable account architecture

- **Member ID:** unique, exact 8-digit string; preserve leading zeros. It is the app's person identity; do not conflate it with UID.
- **Mobile:** valid 10-digit registered Indian contact. Many people, including family members, may share the **same** mobile number.
- **First activation:** Firebase Phone Auth verifies the shared registered mobile via genuine SMS OTP once per newly activated member.
- **Independent accounts:** every activated Member ID has a separate Firebase Auth UID, profile and sign-in identity. Never recycle another person's phone verifier UID for an activated member.
- **Default password:** **EXACT registered 10-digit mobile number** on activation, even for shared phone; user explicitly requires this. Do not silently replace with generated PIN or force a password change. User may voluntarily change it later.
- **Repeat sign-in:** Member ID + password, without repeated OTP. Protect the predictable-password risk with App Check, rate limits, server-side lifecycle checks and appropriately private rules. No false security claims.
- **Founder/Master Admin:** permanent protected Founder identity, not demotable/removable/suspendable; preserve already approved role system and founder exception paths.
- **Census versus activation:** census registration records a community member independently of app login. Third parties may submit census entries (with appropriate safeguards); activation establishes application login ownership, not basic census existence.

---

## C. FULL-APP MODULE STATUS / FEATURE REQUIREMENTS

These statuses separate **code present** from **end-to-end tested**. Older historical feature statuses may not fully reflect newly installed local revisions; inspect the relevant source and device when selecting a module.

| Module | Agreed behavior / notable existing source | Known verification / next work |
|---|---|---|
| **Login / OTP / Auth** | Member ID + default registered phone password after first SMS OTP; separate UIDs on shared phone | **V24 5/5 real device scenarios PASS.** Negative/abuse tests, optional password/mobile change, recovery and full security certification remain open |
| **Census Registration** | Primary app registration; individual Firestore field-wise V4 values, V2 shadow, dependent subdocs, English/Gujarati names, photo optional, father/mother/spouse/children/dependents and conditional validation | V17 registration storage reported operational; V20 Family Fetch confirmed. Full device conditional UI matrix, privacy and reverse prefill live test **not verified** |
| **Registration reverse prefill** | Suggestions for spouse/parent/child reference when previously recorded IDs are entered; preserve manual edits | V23 source included; `lookupRegistrationReversePrefillV1` deployment/feature gate not independently verified |
| **Main Profile** | Photo, user password change, biography, community/social/political roles; separate from basic census and specialized profiles | Existing source; saving, image permissions, mobile change/password recovery and visibility require end-to-end audit |
| **Specialized Profiles** | Career/matrimonial detail profiles, privacy-sensitive media; separate from census | Source exists; complete save/read/consent/privacy/photo tests pending |
| **Home** | Blue title bar; welcome name from Firestore; nearby Masjid card with logo and prayer details; Latest Updates; six colored horizontal Community Statistics rows and filters; compact 10-feature grid with realistic 3D PNG icons | Historical defects: Community Statistics not loading, Nearby Masjid not fetching, slow startup. User previously prioritized these. **No recent all-clear device confirmation**; validate against existing approved UI |
| **Community Statistics** | Samaj/Taluka/City-Village breakdown and living population; exclude deceased persons from living counts | Backend work present historically; source/read consistency and user-visible results must be verified with live data |
| **Family Tree** | Strict Member-ID node identity, reciprocal spouse/parent/child links, conditional view-only household child association, in-laws and multi-pass bounded traversal, V2/V4 census references | **PAUSED by user after duplicate-spouse fix verified working.** Do NOT revisit unless requested. Future long-tail edge cases remain untested |
| **Jobs** | Top statistics, candidate/employer tabs, scrollable stats/tabs/filter, candidate cards with photo, full name, age/gender, Taluka/city, occupation/education, contact and Call/Profile buttons; registration Yes auto-directory | Existing UI/backend source. Prior missing `getJobCandidatePhotosV2` callable and missing phone/photo reported; live remedy and permissions not verified |
| **Matrimonial** | Groom/Bride tabs, filters, bilingual UI, optional specialized profile; registration interest Yes directory pre-activation | Present source. Photo consent, visibility, contact privacy, matching logic and end-to-end listing tests open |
| **Emergency** | Blood donor and Ambulance tabs; blood Yes registration auto-discovery; ambulance request workflow | Existing source; historical app-wide audit covered ambulance scheduling/duplicate submission safety, but provider flows/device confirmation open |
| **Assistance** | Doctors, Lawyers, Legal independently; listing privacy and helpful contact/action flows | Source exists, complete real functionality and directory authorization unverified |
| **Members / Directory** | Samaj → Taluka → City/Village hierarchy; elected/social positions | Source exists; permissions, pagination, offline cache and large-scale discovery not certified |
| **Publish** | Death/Job/Event, moderation and role-based review; deceased handling | Source exists. Historical death-notice ID-locked edit improvements; complete moderation workflow device tests open |
| **Masjid / Madresa / Trust** | Institution profile, history, review, privacy, stats/filter, 7-day cache; Nearby Masjid for Home | Masjid/Madresa source exists. Trust workflow/back-end integration previously incomplete; on-device sync/navigation/privacy open |
| **Safety / Tracking** | Invitation-gated location sharing, People I Track / Tracking Me, live locations and timeline, geofences/speed, SOS, offline sync and alerts | Source exists; advanced transport-mode classification, unusual-route/night/offline alerting, historical timeline, SOS delivery verification and reliable offline sync not fully confirmed |
| **Settings / Recovery** | Preferences, permission controls, account controls, Member ID/password recovery and optional change flows | Recovery password mutation and shared-phone identity safety not fully E2E confirmed; settings checks pending |
| **Admin Desk / Leadership** | Hierarchical role appointments, moderation and protected Founder Master Admin | Source exists, role enforcement/independent authorization tests and full UX pending |
| **Feedback / Help / Polls** | Feedback tickets, reviewer replies, public polls, Help, bilingual states | Source exists; app-wide older audit found account-scoped help/feedback improvements. Reviewer reply-entry workflow and end-to-end privacy may remain incomplete |
| **Loan / Donations** | Reserved grid features and future workflows | **Deferred** until core features are stable; do not claim production-ready |
| **Cross-feature bilingual** | English/ગુજરાતી field labels, validation, names, dynamic script switching; avoid black screen / lost form state | Some earlier static parity/source tests passed, but full UI/screen/device validation not complete |
| **Performance / offline** | Room cache-first repositories, selective realtime, pagination, image cache, background sync, resilient local display | Partial source implementations; benchmarking and reliable offline first-use/update tests still needed |

### Critical registration/product rules to preserve

- **All eight-digit IDs are strings** including leading zeros; do not use names/surnames as family identity or duplicate keys.
- EN/GU entered proper names remain independently editable; preserve manually corrected transliterations. English first letters capitalized appropriately. Translation proposals must not override input.
- Conditional registration: relationship, gender, marriage and deceased status control options. No 'Are you NRI?' question.
- Father/mother/husband/wife and dependents have explicit linked ID fields where available. Children use registrant surname under the approved UI rule; spouse/parent surname defaults vary by registrant's sex and marital status, but never overwrite verified inputs silently.
- Dependents: count 1 to 7+, separate given name/surname, English/Gujarati parity, last-eight Member ID lookups. Deceased people may remain as historical relatives but may not be active dependents.
- Registration 'Yes' for Blood Donor, Looking for Job, and Matrimonial should show eligible basic census entries in appropriate discovery directories before OTP activation, subject to the approved policy. A Yes provided by a third party is **not automatically verified personal consent**; protect visibility, correction and opt-out.
- Job contact number publishing follows the approved registration directory choice; male photo per current product policy, female photo requires additional profile consent. Verify lawful, consent-aware handling before general exposure.
- Each registration field separately persisted in V4 Firestore; preserve legacy V2 read compatibility. Do not bulk backfill or erase existing records to fit UI.

---

## D. FIRESTORE, FUNCTION AND DATA CONTRACT

### Canonical / relevant collections from the source history

- `enterpriseCensusMembersV4/{memberId}` — field-wise census; `dependents/{dependentMemberId}` subcollection for indexed dependents.
- `enterpriseCensusMembersV2/{memberId}` — legacy/compatibility census mirror for Registration/Auth/Family Tree.
- `enterpriseCensusSubmissionsV2/{...}` — submission/audit.
- `enterpriseMemberIdClaimsV2/{memberId}` — uniqueness and activation link.
- `enterpriseCensusDiscoveryV3/{...}` — discovery projections.
- `users/{uid}` — independently activated member profile; UID never equals identity merely because mobile shared.
- `enterpriseCensusActivationAuditV2/{...}` — activation audit.
- Private Firebase Storage for registration/profile images; document content, permissions, collection names may include newer schemas and must be re-inspected for each new feature.

### Key callables / deployment status

| Function | Status per last reliable evidence |
|---|---|
| `submitCensusIntakeV3` | Previously deployed and real census save reported; uses V4 field-wise backend storage |
| `lookupRegistrationFamilyMemberV1` | Previously deployed and user-confirmed Family Fetch working |
| `activateApprovedCensusMemberV2` | V24 deployed, user 5/5 activation tests passed |
| `getMemberSignInStatusV2` | V24 deployed, user 5/5 sign-in tests passed |
| `getMyFamilyTreeV2` | Source V28.1 hotfix available; V28 first deploy failed at source analysis; exact final deployed revision **not independently confirmed**; actual duplicate spouse issue reported fixed after Firestore correction |
| `lookupRegistrationReversePrefillV1` | Source implementation exists; gate/deploy/device test not independently confirmed |
| `getJobCandidatePhotosV2` | Historical NOT_FOUND on device; do not assume resolved without functions list + test |

**Do not deploy any function merely because it appears in the archive.** Check the real deployed revision and current non-secret flags, read the source, review permissions and back up live data before changing cloud state. Do not paste secret env values, Firebase private keys, member data, full Aadhaar numbers, OTPs, password, or backup snapshots into chat.

### Family Tree incident closure — essential context for next chat

- Original symptom: two Salma wife nodes in Amirsha's tree.
- Earlier attempts V25/V26 explored name/placeholder reconciliation; user finalized **exact 8-digit Member-ID-only identity** in V27, kept in V28.
- Read-only Firestore diagnostic found **two different spouse IDs**, not a duplicate for one canonical ID: owner's V2/V4/users and V4 dependent used a mistyped reference; independently registered spouse had the proper ID and her V2/V4 records pointed to owner as husband. Thus **correct ID matching correctly treated them as separate identities**.
- Owner confirmed mistyped dependent ID. Assistant provided conservative Firestore correction with read-only preview, backup, validation and transactional updates for owner V2/V4/UID profile/dependent subdocument only. User replied **“done, i works now”**. This is **user-confirmed resolution**. No additional Family Tree code patch is necessary for that specific incident.
- **Do not include the real identifiers in the handoff or copy user example/test data into Firestore**. Do not add name-only global merge. Do not revert this data correction via older database snapshots. Family Tree is paused until user requests its next iteration.
- If similar incidents recur, add a proper member reference correction/validation UI *only after user approval*; never silently reassign IDs across live family claims.

### Family graph technical boundaries

- V28 uses read-only, bounded connected-component traversal, indexed ID-based linkage, direct/reverse relationships and privacy-gated profile projections. It is **not** a global scan of 100M records per request.
- It has source-level limits (V28 notes: up to 128 returned profiles per request, bounded reverse lookup sets) and may report incomplete branches. It cannot infer unrecorded facts. Derived child-in-household is a presentation hint, **not proof of biological or legal parenthood**.
- Name-only contextual relatives may display as visibly unverified placeholders but cannot be matched to real people without correct IDs. Explicit historical links should be retained; no cross-person merge by spelling.

---

## E. CURRENT PROJECT FILE MAP — USE EXACT PATHS

All paths below are relative to the original Windows project root.

### Build / configuration

- `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradlew.bat`
- `app/build.gradle.kts`, `app/google-services.json` (existing Firebase client config; do not replace with another project)
- `functions/index.js`, `functions/package.json`, `functions/.env.kutchmuslimcommunity-12f45` (**local/private .env is not in shared ZIP**)
- `firestore.rules` / `firestore.indexes.json` if present; inspect actual configured rules; do not assume local development rules are secure for live data.

### Android feature modules (source directories present)

- `app/src/main/java/com/kutchmuslim/enterprise/features/admin/`
- `.../features/auth/`, `.../features/registration/`, `.../features/profile/`
- `.../features/home/`, `.../features/family/`, `.../features/jobs/`, `.../features/matrimonial/`
- `.../features/emergency/`, `.../features/directory/`, `.../features/members/`
- `.../features/publish/`, `.../features/religious/`, `.../features/safety/`
- `.../features/settings/`, `.../features/feedback/`, `.../features/help/`, `.../features/polls/`
- `.../features/content/`, `.../features/bilingual/`, `.../features/shared/`

### Core modules (source directories / Gradle settings)

- `core/authentication/` — Auth/Registration backend client/DTO, session, lifecycle.
- `core/database/` — Room/cache.
- `core/sync/` — selective/background synchronization.
- `core/localization/` — English/ગુજરાતી strings/resources.
- `core/designsystem/`, `core/common/`, `core/navigation/`.

### Relevant current Family Tree files — **do not modify while paused**

- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyGraph.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyTreeUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/KmcFamilyTreeScreen.kt`
- `functions/family_tree.js`, `functions/family_tree_discovery.js`, `functions/family_tree_policy.js`
- `functions/family_tree_spouse_policy.js`, `functions/family_tree_module_load.test.js`

Use ZIP inspection and the source tree, not this list alone, to find exact paths for the next feature.

---

## F. PRODUCTION READINESS AND TEST REQUIREMENTS

**Production readiness for the entire app: NOT VERIFIED / NOT CERTIFIED.** Several individual capabilities have working-device proof. Source files and isolated tests do not imply every screen, action, function, rule or end-to-end flow is complete.

Before marking a new feature ready:

1. Inspect only that feature's current source, business rules, related function exports and applicable Firestore/Storage rules. Never blindly copy legacy code over the V29 checkpoint.
2. Keep current UI style, English/ગુજરાતી and approved navigation behavior. Do not change Home/Auth/Family Tree unless the new feature genuinely requires and user permits it.
3. Write new focused Kotlin/backend tests and run actual Android Gradle build from Windows when applicable.
4. Test read/write/permission/opt-out/OTP/shared-mobile/UID edge cases as appropriate, as well as network timeout, offline cache, duplicate retry, account switch and large paginated lists.
5. Never deploy to the live Firebase project or perform bulk migrations without confirming exact source revision, permissions/backup, current flags and explicit project scope.
6. Show what is **source-prepared, test-passed, device-installed, cloud-deployed, user-verified** separately; do not infer one status from another.
7. Protect identity/privacy: no public access rules to private data, no untrusted direct client writes to critical census/claims, avoid logging contact IDs/OTP/PIN/mobile/sensitive records.

### Useful scoped commands (for the next chosen feature, not commands to run automatically)

```powershell
cd C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
firebase functions:list --project kutchmuslimcommunity-12f45
# Run only the target feature's Node tests from .\functions after inspecting package.json.
```

Never re-run the old member-ID correction against unrelated members. Do not post the private Firestore backup generated by that one-time correction.

---

## G. RECOMMENDED PROCESS FOR A FRESH CHAT

1. Upload/share **V29 FULL PROJECT ZIP** and this **V29 handoff** (both included, the handoff also distributed separately). This V29 ZIP already contains all source from V24 through the V28.1 family hotfix; **do not overlay older full ZIPs**.
2. State the **new target feature**. Family Tree is **closed** unless explicitly reopened.
3. If the Windows workspace has newer unshared files, compare first; preserve the current workspace as authoritative for local modifications. The archive is the most recent assistant-visible complete baseline.
4. Do a narrow source and business rule audit of that feature; report existing implementation versus missing/unverified functionality. Obtain user priorities if necessary, but generally act on provided requirements without repeated questions.
5. Make only scoped changes; preserve all existing modules and live data. Provide **complete updated file contents with exact paths** and a brief test/deploy checklist. For another project ZIP, package current source without removing historical files.
6. At a future handoff, update the version and explicitly explain whether it contains code changes or is a documentation-only checkpoint.

### READY-TO-PASTE NEW CHAT PROMPT

> Continue **Kutch Muslim Community 2.0** from the **V29 full-project continuation checkpoint**. I attached `KMC_V29_FULL_PROJECT_AND_CONTINUATION_HANDOFF_20261127.zip` and `KMC_V29_CONTINUATION_HANDOFF_20261127.md`. **V29 is a documentation-only checkpoint on unchanged V28.1 application source**, not a new Android feature update. Use my **existing** Kotlin/Jetpack Compose project at `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community` and **only** Firebase project `kutchmuslimcommunity-12f45` in `asia-south1`, codebase `enterprise-recovery`. **Family Tree is CLOSED for now**: the live duplicate Salma issue was traced to a mistakenly entered Wife dependent Member ID and the user confirmed a targeted Firestore correction fixed it. Do not rework or redeploy Family Tree. Preserve V24 verified shared-mobile OTP/independent UID login, 10-digit mobile default password, V4 field-wise census registration, Member-ID-only identity, existing UIs, English/ગુજરાતી and live data. Read the handoff for statuses and open risks; don't imply entire app production ready. I will now name the **next feature** to work on. First inspect its current source and provide the best scoped plan, then make required changes with **FULL contents and exact paths** for all changed files, focused tests and honest build/deploy status. No new project, blind migrations or ZIP rollback.

---

**End — V29 full-app handoff. Family Tree closed; new feature awaits the user’s selection.**
