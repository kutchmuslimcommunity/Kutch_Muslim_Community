# KMC 2.0 — Continuation handoff through Step 14

**Authoritative source:** `KMC_Step14_COMPLETE_NATIVE_SOURCE_20261112.zip`; use this ZIP plus `STEP14_PRIVATE_MEDIA_STATUS.md`. The following earlier handoff remains as full historical context, not current pending work. **NOT PRODUCTION READY.**

## Step 14 completed in source

- Server-authorized private Career CV and Matrimonial additional-photo metadata using real owner-only Storage paths, content metadata checks and versioned Firestore transactions.
- Server-authorized explicit Matrimonial Publish/Hide, with age, interest, gender/marital, photo consent and nonempty-profile validation.
- Specialized Profile Firestore client writes denied in **isolated staging** rules; private reads restricted to activated owners.
- Existing Profile UI preserved, client actions wired to the new callables, revision timestamps maintained.
- Private audit collections denied to clients; staging function flags block the real Firebase project.
- Backend unit checks: 138 passed; static rules checks: 16 passed; JavaScript/test syntax passed. Android compile, Firebase Emulator tests, staging deployment and real devices UNVERIFIED.

## Next action — Step 15

Provision an isolated staging Firebase project, then execute rules-unit-testing Emulator tests, explicit App Check and Storage integration, Android Gradle debug/release compilation and real-device OTP/profile/media flows. Fix actual failures before expanding scope. Preserve original profile/home UI, English/Gujarati, the user-approved census-first Member ID and mobile-password-with-first-OTP model. Don't change the live project without express production authorization. This conversation is long; preserve handoff and complete ZIP at each milestone.

---

# Kutch Muslim Community 2.0 — Complete Development Continuation, through Step 14

**Current authoritative source:** `KMC_Step14_COMPLETE_NATIVE_SOURCE_20261112.zip` produced from the complete Step 12 source ZIP plus Step 13 patch. Treat older ZIPs as reference only. **Production release readiness is NOT attained.**

## User's goal and project

Deliver a genuinely working Android-native Kutch Muslim Community application, **not merely a Flutter clone or a set of screens**. Android-first Kotlin + Jetpack Compose; existing Firebase project ID `kutchmuslimcommunity-12f45`, region `asia-south1`; package `com.kutchmuslim.enterprise`. User's Windows workspace: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Support English/Gujarati, budget-to-flagship phones, offline-first speed and eventual architecture suitable for very large scale (100M aspirational). Finalized Login, Registration, main/specialized Profile and Home designs should be preserved while securing functionality. Flutter ZIP is untested/unfinished: **feature and UI reference only, not trustworthy backend or production schema.**

**User workflow preference:** Automatically make safe project changes without constant approval; edit/add/delete/refactor files as required, but never destroy live Firebase data or change production security/deploy untested work without safeguards and permission. Provide **entire changed file contents with exact paths** (all in companion `KMC_Step13_ALL_CHANGED_FILES_COPY_PASTE_20261112.md`) and complete updated project ZIP. Keep commentary brief, save AI credits where possible. User wants proactive chat-length warnings and a complete project ZIP + continuation summary before a conversation ends; the exact chat limit is not observable.

## Application requirements

- Census-first basic member registration provides community statistics, including non-app users; eight-digit Aadhaar-suffix Member ID, conditional dependents, location/samaj/taluka catalogs, guardian/family, eligibility checks, bilingual text. Do not infer account activation or discovery opt-in from registration.
- **Approved authentication decision:** Initial password convention is registered 10-digit mobile number. First real app login/activation requires **one-time SMS OTP** proving phone ownership; later logins Member ID + existing password, no routine OTP. User may optionally change password/mobile with secure OTP-based ownership checks. Because the initial password is predictable, pre-activation access must be denied and abuse protections required. Avoid duplicate UIDs when activating approved census members.
- Single canonical UID/Member ID; verified privacy controls; eligibility-based optional Specialized Profiles for Career/Matrimonial/Medical/Legal/Official Position. Career has multiple education/employment records, PDF CV, correct overlapping experience calculation and auto-publication when opted in; matrimonial has protected optional photos and explicit publishing/consent.
- Home screenshot parity: remove 'Let's Get Together'; keep blue AppBar and approved card styling; remove nearby Masjid logo; Explore renamed Feature; family hierarchy icon; genuine backend community statistics. Non-home screens use standard Back / localized title / Home AppBar.
- Features: Registration/Login/Recovery, Home, Profile, Jobs, Matrimonial, Family Tree, Help (blood/ambulance/doctor/legal), Publish (death/job/event), Masjid/Madresa, Member/Leadership directories, Polls, Feedback, Settings, notifications; Safety/Admin modules eventually with consent and strict roles. **Loan/Donation deferred** until core release.
- Performance, strict backend access controls, paging, caching, verified app integration, emulator tests, real devices, signed release AAB and Google Play readiness are actual gates. Do not claim success on unrun checks.

## Previous source development progression

1. **Step 1:** Home design parity and V2 stats source improvements, general security audit; original Firebase and Room concerns identified.
2. **Step 2:** Identity validation policy, server-checked phone ownership approach.
3. **Step 3:** Atomic Member ID claim/reservation staging foundation, duplicate protections.
4. **Step 4:** Kotlin SMS phone verification coordinator, not initially connected to Login.
5. **Step 5:** One-time activation backend policy, separate checks, staging only.
6. **Step 6:** Kotlin/Cloud Function first-login OTP staged for existing member accounts; avoid duplicate Firebase UID and enforce activation status.
7. **Step 7:** Census-first registration intake, approved records count independently of Firebase Auth activation; intake + review staging functions.
8. **Step 8:** Approved census member phone-OTP activation using same phone UID, attach synthetic email/password and canonical member profile without second census count; staging source.
9. **Step 9:** Independent deny-by-default STAGING Firestore and Storage rules, initial static and authored emulator tests; no live deployment.
10. **Step 10:** Private member lookup callable and server-curated paginated leadership directory; explicit consent and rate budgets, generic not-found, no private `users` client scan.
11. **Step 11:** Owner privacy controls, consented bounded Family Tree callable, reviewer-scoped leadership proposal/approval/revocation audit; more staging rule lockdown; native Profile Privacy & Discovery and Family Tree integration.
12. **Step 12 (the Step 12 package):** `setMyQuickPreferenceV2` server-authorized and audited for three age/eligibility-sensitive Profile toggles; Profile now uses it. Dependent fetch uses consent-controlled member lookup instead of querying private users. Private preference audit collection denied in staging rules; 7 new backend policy tests and 2 new static security checks.

**Verification Step 12:** 105 backend pure/unit tests pass, 12 offline static security checks pass; JS syntax passes. Android build attempted but unavailable Gradle 9.6.0 download; no Android SDK here. Firebase Emulator test attempted but Firebase CLI/dependencies missing. No live deployment, OTP device check, optimized release AAB, or production verification. Full details: `STEP12_PROFILE_SECURITY_STATUS.md`.

## Unresolved important issues

- Main Profile `saveAll()` still writes broad `users/{uid}` fields using a client Firestore batch; staging rules deny. Must move to server-side identity-safe profile validation and partial updates; separately stage specialized profile data, dependent relationship approval and verified mobile changes.
- Client profile photo saving uses a Firebase Storage download URL; audit token exposure and Storage access.
- Password recovery safety flag is disabled; live App Check and staging callable environment keys require secure rollout. Member-ID/password after OTP still uses predictable initial mobile password and must be hardened against guessing.
- Firebase Emulator Suite rules tests not executed; `node_modules` and Firebase CLI absent. Standalone JS policy tests are **not** proof of deployed security behavior.
- Android code not compiled in this container because Gradle distribution missing/network restricted, so Kotlin code may still contain defects. Build using Windows Android Studio and Gradle cache/local distribution; complete automated tests before release.
- Existing data backfill and account reconciliation for the former Flutter schema, census registry, consent, historical records and member lookup needs explicit staging plan.
- Specialized directories and many remaining features are not yet end-to-end ready. Two-person leadership approval does not yet have complete admin UI. Family Tree is bounded and does not yet match full legacy desired relationship graph; sensitive relatives require own consent/guardian model.
- Current Firebase production project has not been modified by this work. **Do not turn flags on in production or deploy staging rules over existing live rules.**

## Step 13 implementation and verification

13. Server-controlled, version-checked `saveMyProfileV2` atomic main/profile and specialized draft transaction with field validation, self-reported status, audit log; Kotlin Save All no longer uses direct broad Firestore batch. Verified phone/mobile number and DOB are read-only until separate verification. Staging rules deny profile-audit access. Exact source and blocker details in `STEP13_PROFILE_SAVE_STATUS.md`.

**Step 13 verification:** 129 backend policy tests passed, 14 offline/static security checks passed, JS syntax passed. Firebase emulator, Android build, live backend and real device remain **UNVERIFIED**. Do not claim production readiness or turn on staging functions in production.

## Previous planned action (Step 14)

1. Replace direct specialized-media metadata and Matrimonial visibility client writes with secure, server-authorized functions; audit private Storage paths and preserve UI.
2. Tighten staging Firestore special-profile writes to server-only **after** all direct writes are migrated.
3. Execute Firebase Emulator permission and integration tests, then Android compilation and actual-device OTP/interaction tests in a provisioned Windows development environment.
4. Fix any compile/runtime issues found; keep complete source ZIP/handoff updated.

## Continuation instruction for a fresh ChatGPT conversation

> Continue Kutch Muslim Community 2.0 from `KMC_Step13_COMPLETE_NATIVE_SOURCE_20261112.zip` and this handoff. Read `STEP13_PROFILE_SAVE_STATUS.md`. Work through Step 14 secure specialized media and matrimonial visibility; do not touch production Firebase. Preserve finalized UI, include full changed-file source and paths, test what is available, distinguish unverified steps, and maintain updated project ZIP + continuation handoff.
