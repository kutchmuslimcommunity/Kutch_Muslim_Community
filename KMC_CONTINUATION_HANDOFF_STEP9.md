# Kutch Muslim Community 2.0 — Continuation handoff (12 November 2026)

This handoff is prepared from the current conversation and the **actual Step 9 complete native source archive**. It is a factual progress summary, NOT a claim of release readiness. Resume from this source in a new conversation without requesting the old project ZIP again.

## Vision, environment, non-negotiable requirements
- Enterprise native Android application, package `com.kutchmuslim.enterprise`, Kotlin/Jetpack Compose, Firebase/Cloud Functions, Room for judicious offline caching, English/Gujarati throughout. Future architecture target up to 100 million members; this is NOT proven capacity.
- Windows workspace: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`.
- Live Firebase project `kutchmuslimcommunity-12f45`, Functions region `asia-south1`. **No live functions, data, permissions or rules have been deployed or changed by these steps.**
- Flutter project is an incomplete/untested source of UI/business-intent only, NOT a production backend template. Word manual describes the full working formula. Kotlin native project is the implementation basis.
- Home UI follows finalized screenshot; no unnecessary 'Let's Get Together', section 'Feature' not 'Explore', family hierarchy icon, six-row statistics design, Nearby Masjid without logo. Do not overwrite finalized Login/Registration/Profile visual design.
- Main modules: registration/account recovery, Home, Main+Specialized profiles, Jobs, Matrimonial, Family Tree, Emergency Help, Publish/News, Masjid/Madresa, Members/Leadership, Polls/Feedback, Settings, Admin/Safety later as scope is clarified; Loan/Donation deferred.
- User allows routine project-wide editing, refactoring and testing; avoid destructive live Firebase changes. User prefers concise guidance, exact file paths and full copy-paste files. Preserve working local changes; use a separate branch when parallel assistants work.
- Proactively warn if chat context grows too long, provide complete source ZIP, detailed handoff, remaining work. The exact chat limit is not visible; do not promise precise cutoff detection.

## Registration and login requirements finalized by the user
1. Basic Registration collects census/community-statistics information, including members who will never use the app. It does not need to create a Firebase Auth UID.
2. Census submissions require approval. Approved census members count once in community statistics independently of app activation.
3. When an approved member first elects to use the app, send **one SMS OTP** to verify their registered mobile; link/create the single appropriate Firebase Auth identity, not an unrelated duplicate.
4. Member-facing sign-in remains 8-digit **Member ID + password**. The initial/default password is the registered 10-digit mobile number; once phone ownership has been verified, future ordinary sign-ins do NOT require recurring OTP. Member may optionally change mobile/password using verified sensitive-action workflows.
5. Mobile-number passwords are inherently guessable; one OTP does not prevent later credential abuse. Extra monitoring, throttling and safer authentication protections remain release blockers.
6. Specialized Profiles are opt-in and separate from census membership. No implicit donor, job or matrimonial discovery consent for people entered by others.
7. Founder Member ID `10527658` is protected; administrative role status must be server authoritative.

## Source implementation history through Step 9
- Step 1: Home screen/statistics source parity and baseline engineering audit; no verified production backend rollout.
- Step 2: Back-end phone-identity policy/validation helper.
- Step 3: Atomic Firestore Member ID claim/reservation policy and staging-only integration foundation.
- Step 4: Native Kotlin Firebase Phone Auth verification coordinator (SMS, automatic verification, resend).
- Step 5: One-time OTP account activation policy with authenticated-phone and Member ID validation.
- Step 6: Registration/Login Kotlin integration staging source, phone linking, login status callable; Firebase server gates remain off by default.
- Step 7: Census-first registration intake with approval workflow; unactivated census-only members do not have an Auth UID.
- Step 8: Approved census first-phone OTP activation; attaches hidden synthetic email + mobile-number default password to the same phone UID, finalizes profile/claim/registry atomically where Firestore permits. Two-phase Auth + Firestore provisioning requires reconciliation for partial failures.
- **Step 9 (this archive):** Adds an isolated deny-by-default Firestore and Storage staging ruleset, separate `firebase.staging.json`, 2 suites of emulator permission tests, 7 offline guard tests, and documentation. Existing live `firebase.json` unchanged. No deployments. Staging policy intentionally closes unsupported direct member lookups/public directories rather than exposing sensitive users documents.

## Real verification performed in this environment (Step 9)
- Existing JavaScript backend syntax checks: pass.
- Existing Node backend tests: **69 passed**.
- Added offline staging-policy regression tests: **7 passed** (source checks, not Firebase rules evaluation).
- Added JS test file syntax checks: pass.
- Actual Firebase Firestore/Storage Rules Emulator tests: **NOT RUN** (Firebase CLI/rules-unit-testing deps absent and npm registry unreachable). Rules may require syntax fixes from actual compilation.
- Full Android debug/release compilation: **NOT VERIFIED** due Gradle distribution/network unavailable in this environment.
- Firebase staging function deployment, end-to-end OTP, live SMS, real physical Android devices, signed AAB/Google Play acceptance: **NOT VERIFIED**.
- No Firebase databases/accounts/security rules were mutated.

## Explicit next engineering tasks (do not skip)
1. Install JDK 21+, Node22, required npm tooling in networked Windows/CI environment. Run `cd security\staging\tests; npm install; npm run test:offline; npm run test:emulator`. Correct any real rules compiler/test failures. Do not claim they pass until executed.
2. Verify an isolated **staging Firebase project** and staging-specific `google-services.json`. Never run staging rules against the live Firebase project. Audit its actual deployed rules, Storage paths, legacy members and ID reservations.
3. Build secure limited **member lookup/public directories** instead of querying the private `users` collection directly. Registration, Family Tree, emergency directories and Publish still have these insecure assumptions. Fix News list query to filter approved status. Audit consent/professional permissions.
4. Replace direct arbitrary profile updates with validated server-owned changes or carefully tested field-level rules. Specialized profile creation and media rules need emulator+device validation.
5. Run approved census approval -> first OTP -> activation -> later Member ID/password login without OTP -> password/mobile recovery end-to-end. Cover wrong phone, duplicate IDs, SMS failure, repeat activation, Auth provisioned but Firestore finalization failed, suspension, shared phones and offline states.
6. Complete missing feature workflows, release-optimized Android build, Firebase integration, production rules, physical devices, performance/security/privacy checks, Play Console requirements. Never call the app production-ready solely from source checks.

## Project file checklist
- `firebase.staging.json`: separate local/staging emulator config.
- `security/staging/firestore.rules`, `storage.rules`: restrictive staging client security baseline.
- `security/staging/tests/*`: reproducible emulator test suites and offline source guards.
- `security/staging/STEP9_SECURITY_STATUS.md`: detailed security rationale and compatibility gaps.
- `functions/*`, `core/*`, `app/*`: all carried forward from Step 8.
- Full changed-file contents are provided in the Step 9 copy-paste Markdown artifact.

## Review caveat
This handoff is a **detailed continuation summary**. It is not a verbatim full transcript of every user/assistant message. The actual conversation remains visible in ChatGPT where available; do not invent unseen dialogue or fabricate tests.
