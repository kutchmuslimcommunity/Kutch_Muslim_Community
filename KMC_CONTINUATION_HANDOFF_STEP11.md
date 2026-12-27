# Kutch Muslim Community 2.0 — Development Handoff (Through Step 11)

**Date:** 12 Nov 2026. **Canonical snapshot:** `KMC_Step11_COMPLETE_NATIVE_SOURCE_20261112.zip`.

## Mission and user instructions

Build a complete native Android (Kotlin + Jetpack Compose + Firebase) community app with the features, conditions and UI specified in the uploaded Word documents and the older, incomplete Flutter source. The old Flutter is a requirements/UI reference, NOT production code to clone. The native project is the baseline. Target Android phones from budget to flagship, complete English/Gujarati, efficient caching/offline synchronization, secure Firebase access, and eventual capacity planning for 100 million users. Production readiness requires actual Android release build, verified Firebase integration, real-device testing, Play Console/privacy review and passing security testing. Do not present source existence as production verification.

Working Windows location: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`; Android package: `com.kutchmuslim.enterprise`; **live** Firebase project: `kutchmuslimcommunity-12f45` (Cloud Functions primarily `asia-south1`). DO NOT overwrite/deploy to live resources while working from a local ZIP. User permits routine file additions/deletions/refactoring but wants full changed files with exact paths, and minimal repeated full scans/credit usage. Maintain the finalized Home UI; non-Home pages use Back / centered localized title / Home action. Preserve finalized Login, Registration and Profile UI unless a targeted issue requires change.

**Registration/auth decision:** Basic Registration collects community census data, including non-app users. Specialized Profiles are optional. Approved census member activates app on FIRST login via SMS OTP on their registered mobile, connecting to a single Firebase UID. Subsequent logins use Member ID + password; originally the 10-digit mobile number is the default, and password change is optional. OTP is required for sensitive account recovery/phone changes, not every sign-in. Predictable mobile-number password is a serious remaining security risk; backend controls, rate limits, secure activation and anti-abuse tests are essential. Only verified, eligible unique census records count toward community statistics; activation must not double-count.

## Scope

Login, Registration, Recovery, Home, Profile/Specialized Profiles (Career, Matrimonial, Medical, Legal, Official Position), Jobs, Family Tree, Help/Emergency, Publish/Updates, Masjid/Madresa, Members/Leadership, Polls/Feedback, notifications/settings; also Safety and Admin as approved project scope. Loan and Donation are deferred. Founder Member ID `10527658` is protected, but cannot obtain privileged claims through editable UI.

## Completed source milestones

- **Phase 1:** Baseline architecture audit; screenshot-aligned Home layout; V2 community statistics service usage. Existing stats backend still requires actual deployment/backfill validation.
- **Step 2:** Phone identity validation policy and tests.
- **Step 3:** Atomic Member ID reservation policy/foundation.
- **Step 4:** Native Firebase phone verification coordinator (not fully integrated then).
- **Step 5:** One-time OTP activation backend foundation.
- **Step 6:** Initial Kotlin and Firebase linking of OTP activation to existing member account (staging only).
- **Step 7:** Census-first intake, private review/approval; no immediate Firebase Auth account for census-only registrants.
- **Step 8:** First OTP activation for approved census records, creating linked account without double-counting (source only).
- **Step 9:** Isolated deny-by-default staging Firestore/Storage rules, static and emulator-test sources. Live rules untouched.
- **Step 10:** Rate-limited member reference lookup with consent and age checks; paginated leadership directory. This exposed incompatibility with old client-side private collection queries.
- **Step 11:** Server-owned member-search/Family Tree/leadership consent; bounded private Family Tree; server-owned two-person leadership publication and revocation, reviewer scope controls; dynamic consent checks in directory; bilingual Profile privacy settings; Family Tree native callable integration; staging rules private collections.

## Step 11 modified/new paths

- `functions/member_privacy_policy.js` (new)
- `functions/member_privacy.js` (new)
- `functions/member_privacy_policy.test.js` (new)
- `functions/family_tree_policy.js` (new)
- `functions/family_tree.js` (new)
- `functions/family_tree_policy.test.js` (new)
- `functions/leadership_publication_policy.js` (new)
- `functions/leadership_publication.js` (new)
- `functions/leadership_publication_policy.test.js` (new)
- `functions/member_directory.js` (updated)
- `functions/index.js` (updated)
- `functions/package.json` (updated)
- `security/staging/firestore.rules` (updated)
- `security/staging/tests/offline.guard.test.cjs` (updated)
- `security/staging/tests/firestore.rules.test.cjs` (updated)
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyRepository.kt` (replaced)
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/KmcFamilyTreeScreen.kt` (replaced)
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberPrivacyConsentCard.kt` (new)
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt` (updated)
- `STEP11_SECURITY_AND_DELIVERY_STATUS.md` (new)
- `KMC_CONTINUATION_HANDOFF_STEP11.md` (new)

## Verification

- 98/98 JS backend policy tests passing; JS syntax checks passing.
- 10/10 offline staging rule guard tests passing; NOT Firebase emulator tests.
- `FamilyGraph.kt` standalone Kotlin compilation passed.
- Android Gradle build attempted and blocked by absent Gradle 9.6.0 distribution and DNS/network failure accessing services.gradle.org. Native app compile, signed AAB, Firebase emulator, device OTP and Play readiness are NOT verified.
- No live Firebase deployment, data migration or rule changes done.

## Critical constraints for next assistant/chat

- **START WITH THIS STEP 11 ZIP**, not the old Flutter archive or prior step ZIP unless the user's local project is newer.
- Compare exact files and test before modifying. Avoid full project rescans and preserve UI.
- All new callables are disabled by default and explicitly reject the known production Firebase project.
- Current staging security rules intentionally block much old direct client-to-users code (notably legacy quick preferences and dependent lookup). Correct these via callables, not by opening user queries.
- Leadership reviewer claims and server reviewer-scopes must be provisioned in staging from a secure administrative process. No backend/admin production authorization has been set up or verified.
- One-time OTP / mobile-number default-password model is a product requirement but still needs a credible defense against credential stuffing and phone-number exposure.
- Before merging other development branches or newer local copies, reconcile changes carefully.
- The user asks for a warning when chat/context is getting long; exact remaining chat limit is unavailable. Supply a complete current source ZIP and continuation handoff proactively.

## Recommended Step 12

Validate Android Gradle build on the user's Windows machine, staging Firebase emulator rules and permission tests, activate/provision staging callables safely, then resolve the remaining Profile direct-write and dependent lookup paths. After that address admin approval UI and full end-to-end activation/Family Tree testing. These are blockers before any production claim.
