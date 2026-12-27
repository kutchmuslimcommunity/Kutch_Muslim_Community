# Step 25 — Help and Feedback UI Architecture and Security

Date: 2026-11-13. Baseline: complete Step 24 source ZIP; no changes to live Firebase resources.

## Implemented in SOURCE (not yet end-to-end verified)

1. Help: `HelpUi.kt` owns the Compose presentation (Blood Donors, Ambulance, Doctors, Legal, booking dialog, filters); `KmcHelpScreen.kt` coordinates paginated state; `HelpRepository.kt` owns authenticated booking requests and server DTO mapping; `HelpModels.kt` owns UI DTO and request validation. Bilingual labels, shared blue theme, approved filtered server listings, and original navigation signature retained. Booking request UUID is stable for retries of the same dialog.
2. Feedback: `FeedbackUi.kt` owns bilingual Compose presentation, localized ticket categories and history; `KmcFeedbackScreen.kt` coordinates paging/form state; `FeedbackRepository.kt` owns callable transport; `FeedbackModels.kt` validates form and models ticket history. The client no longer directly reads private `users` or writes/queries `feedback_tickets`.
3. Backend: new staging-locked `submitMyFeedbackV2` and `listMyFeedbackV2`. Server independently derives UID, Member ID, name, locality and complaint routing; validates input, applies per-member 5/day rate limit, and returns only owner-scoped, allowlisted ticket fields/replies.
4. Firebase rules: complete staging Firestore rules deny all direct client access to `feedback_tickets` and `enterpriseMemberFeedbackLimitsV2`. Server Admin SDK requires active-member checks and App Check for the V2 callable. Old feedback records are retained; no destructive migration.
5. Debug-only design previews for Help and Feedback. UI isolation guard now verifies 6 screen families: Jobs, Polls, Updates, Members, Help, Feedback.

## Staging controls

New feedback endpoints stay CLOSED unless all hold:
- `GCLOUD_PROJECT` or `GOOGLE_CLOUD_PROJECT` identifies an isolated staging project other than `kutchmuslimcommunity-12f45`.
- `KMC_ENABLE_FEEDBACK_V2=true`.
- `KMC_FEEDBACK_STAGING_PROJECT_ID` matches the isolated staging project exactly.
- The client has valid Firebase Authentication and App Check tokens, and an activated eligible canonical member profile.

**Do not deploy these staging rules or new endpoints to the live Firebase project.** A controlled migration/validation of existing feedback records and moderator workflows is still required.

## Checks actually run here

- Node backend `npm --prefix functions test`: **215 pass, 0 fail** (including policy and isolated in-memory callable tests; not live Firebase).
- JavaScript syntax `npm --prefix functions run check`: PASS.
- `python tools/verify_ui_separation.py`: **6 UI contracts pass**.
- `kotlinc` compilation of HelpModels and FeedbackModels: PASS.
- `node tools/check_callable_contract.cjs`: **26 Kotlin names / 26 exported**, static match only.
- `node tools/audit_client_firestore_access.cjs --strict`: **0 known BLOCKER, 7 review items**, static detection only.
- Node source/tool regression: **18 pass, 0 fail**.
- Firebase Emulator test source syntax check: PASS. **Rules Emulator tests NOT executed** (Firebase CLI not installed).
- Actual Android `./gradlew :app:compileDebugKotlin --offline`: **FAILED before compilation** (Gradle distribution download unavailable); Android SDK 37 absent. No APK or signed AAB produced.
- Real phone SMS, live Firebase and Google Play Console: NOT TESTED.

## IMPORTANT known gaps

- Full Android compilation remains unverified and may reveal Kotlin/Compose errors; Step 25 source must not be labeled compiled or release-ready.
- Feedback callable endpoints are off until staging deployment and migration; there is currently no verified complete moderator ticket resolution/reply UI.
- Help approved directory and ambulance request require real staging records and runtime validation.
- Original Home/Login/Registration/Recovery/Profile appearance untouched in Step 25.
- All UI screens NOT yet isolated: Publish, Family Tree, Masjid/Madresa, Specialized Directories, Registration, Profile, Recovery, Login and possibly Home need extraction/review. Safety/Admin not complete in current release scope. Loan/Donation deferred.
- The 6 release blocker categories remain: OTP end-to-end; password recovery lock; App Check config; production rules migration; isolated staging; release optimization/build proof.

## Next milestone Step 26

Separate Publish + reviewer/moderation presentation from repository/state; then continue Family Tree/Masjid and large finalized screens. In parallel, run real Windows Android SDK/JDK/Gradle build and Firebase Emulator staging security tests, fix actual failures. Maintain complete project ZIP, file-path source handoff and no live Firebase deployments.

## Windows verification

From the project root:
```powershell
python .\tools\verify_ui_separation.py
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip "C:\Gradle\gradle-9.6.0-bin.zip"
```

Never claim the app is production-ready until full Android release builds, Firebase staging, physical device OTP, security and Play checks pass.
