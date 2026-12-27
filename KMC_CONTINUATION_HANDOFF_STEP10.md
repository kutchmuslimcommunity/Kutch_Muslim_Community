# Kutch Muslim Community 2.0 — Full continuation handoff through Step 10

Date: 12 November 2026. Use `KMC_Step10_COMPLETE_NATIVE_SOURCE_20261112.zip` as the starting project. This is a milestone handoff, not a transcript of every chat message or a claim that the app is release-ready.

## Project vision and constraints
- Native Android Kotlin / Jetpack Compose; package `com.kutchmuslim.enterprise`. Windows workspace `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`.
- Existing Firebase live project: `kutchmuslimcommunity-12f45`; Functions region `asia-south1`. Do not deploy new staging work to this live project or modify live member data without authorization.
- Original Flutter app was unfinished and is a source of UI/business-intent only, not a safe architecture to copy. Source-of-truth functionality is described in Word docs: `My Understanding.docx`, `Entire_App_Explained_Source_Audited_Nov_2026`, and recent user-specific requirements. Native Kotlin source is the implementation foundation.
- Full application includes Login, Registration, Password Recovery, Home and Statistics, Main/Specialized Profiles, Jobs, Matrimonial, Family Tree, Help/Blood/Ambulance/Doctors/Legal, Publish/News, Masjid/Madresa, Members/Leadership, Polls/Feedback and Settings/Notifications; Admin and Safety require their own gated work; Loans/Donations deferred.
- Preserve user-approved Login, Registration, Profile and screenshot-matched Home UI (Feature label rather than Explore; no Let's Get Together; no Masjid icon in nearby panel; family-hierarchy icon; six-row colored stats). English/Gujarati app-wide. Other screens use left Back arrow, centered localized title, right Home icon. Keep workflows, not dead buttons. Performance target smooth on cheap and high-end Android; 100M-user future growth is an unverified architectural objective.
- User grants wide routine coding authority but requires safe treatment of production data and truthful verification. Prefer full changed files with exact paths, short explanations, minimal repetitive scans, downloadable full project and patch. No need to request the old ZIP again.
- Proactively prepare handoff and full ZIP as chat context length grows. No exact remaining chat limit is visible.

## Finalized census and login design
1. Census-first basic Registration collects factual community data for statistics, even for people who never open the app. Approval required before inclusion. Never automatically opt nonusers into matrimonial, blood-donor or job searches.
2. Approved census-only records need not have Firebase Auth UIDs until first app activation.
3. First activation uses SMS OTP on registered phone, binds exactly one Firebase Auth UID to 8-digit Member ID (last 8 Aadhaar digits), and sets the initial password to the member's registered 10-digit mobile. The client-facing login remains Member ID + password.
4. Subsequent logins require Member ID + password, not repeated OTP. Password/mobile changes are optional, sensitive-action OTP required. Founder Member ID `10527658` is protected. Backend must reject role spoofing.
5. Predictable mobile-number passwords are **inherently unsafe**, even after one OTP. Require rate limiting, abuse controls, informed migration options and realistic risk acceptance before public release. The project does not yet meet this release requirement.

## Development source timeline
- Step 1: Home screenshot parity + V2 statistics direction, audit and release baseline.
- Step 2: server phone identity policy.
- Step 3: atomic Member ID reservation foundation.
- Step 4: native SMS OTP coordinator.
- Step 5: server account activation policy.
- Step 6: Kotlin Login/Registration staging activation integration.
- Step 7: census-first registration intake/approval staging.
- Step 8: approved census -> first OTP -> one UID activation staging; two-phase Firebase Auth+Firestore reconciliation required.
- Step 9: isolated, restrictive staging rules, offline/emulator test sources, deny-by-default client privacy protection. Other legacy screens incompatible until separate APIs built.
- **Step 10:** staging-gated authenticated exact Member ID lookup (adult+explicit consent; no unauth census name disclosure), bounded lookup rate limit; server-curated paginated leadership directory with opt-in/approved projection and per-phone consent; Kotlin Registration and Members use callables instead of raw private users/3000 rows; correction to rules for post-OTP password-login identity tokens; staging indexes and tests. See `STEP10_SECURITY_AND_INTEGRATION_STATUS.md` for fields, contracts and detailed limitations.

## Source paths and ownership
- `functions/member_directory_policy.js`, `.test.js`, `member_directory.js`: new Step 10 policy, functions and tests.
- `functions/index.js`, `functions/package.json`: new callable exports, check/test scripts.
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt`: client secure lookup.
- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/KmcRegistrationScreen.kt`: manual dependent status when lookup unavailable; finalized UI otherwise preserved.
- `app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt`: paginated leadership listing.
- `security/staging/{firestore.rules,storage.rules,firestore.indexes.json}` and `firebase.staging.json`: isolated staging rules and indexes.
- `security/staging/tests/{firestore.rules.test.cjs,storage.rules.test.cjs,offline.guard.test.cjs}`: future auth-token and collection protection test cases.
- `STEP10_SECURITY_AND_INTEGRATION_STATUS.md`: testing and deployment caveats.

## Verification through Step 10
- Node backend test suite: **84/84 passed** (including 15 new pure policy tests).
- Syntax checks: passed.
- Staging offline source tests: **9/9 passed** (NOT actual rules evaluation).
- Full Android Kotlin compilation: **not verified**, Gradle 9.6.0 wrapper download blocked by network. No device testing.
- Firebase emulator permissions: **not verified** (emulator/deps unavailable).
- Firebase deployment, live OTP and signed production AAB: **not performed**. Production state unchanged.
- The new callables are gated to a different staging project; they intentionally cannot run against the production Firebase project.

## Key remaining blockers
- Consent UI and authorized backend for enabling member ID lookup; as of Step 10, no target may be searchable until opt-in is explicitly set.
- Authorized, curated leadership approval/publication pipeline; do not copy or expose legacy `samaj_members` wholesale. Page may be empty until published records exist.
- Family Tree, Help, Publish, Profile, professional directories and shared catalogs still use direct private Firestore queries or lack complete restricted rules, leaving those screens incompatible with the intended security posture.
- Full registration activation staging tests, account recovery enablement, statistics rollout/backfill, backend IAM, App Check, rules deployment, proper indexes, release optimization, Android version compatibility, low-end device performance, privacy/account deletion and Google Play release acceptance remain unresolved.

## Next action in a fresh chat
"Continue Kutch Muslim Community 2.0 from Step 10 full native source ZIP and `KMC_CONTINUATION_HANDOFF_STEP10.md`. Do not ask for the old Flutter/native ZIP again. Begin Step 11: test Step 10 staging rules with Firebase emulator, verify Android Gradle build in a networked environment, then implement secure leadership curation and member-search consent and replace Family Tree direct users queries. Provide full changed files with exact paths and new ZIP, and report measured tests honestly."
