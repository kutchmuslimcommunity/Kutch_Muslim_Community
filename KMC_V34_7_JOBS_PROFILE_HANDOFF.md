# KMC V34.7 — full Jobs candidate profile and direct Career load fix

Base: V34.6 complete project. Existing Firebase project `kutchmuslimcommunity-12f45`, region `asia-south1`, codebase `enterprise-recovery`. No new project or live data changes.

## Source changes
- `MemberProfileEffects.kt`: key specialized read effect by selected category eligibility. On direct Jobs entry the member profile initially has not loaded, so Career is not yet eligible. When the main member document arrives, the listener now starts and its existing 12-second timeout/retry path becomes active. This is a source-level root-cause finding, not a reproduced device trace.
- `JobsUi.kt` and `CorporateCandidateCard.kt`: View Profile now opens a full-screen read-only profile for both own and other candidates; separate edit action routes to the existing owner editor. Android system Back closes detail, app Home remains available. Opening detail uses the selected directory row, not the owner Firestore listener or a separate blocking profile fetch.
- `JobCandidateProfilePage.kt`: scrollable white/blue cards, photo, name/designation/employer/location/experience, mobile/email and dial/mail actions, PDF CV action, about, career preferences, professional details, education, work history, projects, IT skills, languages, records and fields that are present. No dummy data. Catalog labels in both languages, ASCII digits; unknown free text stays original if translation unavailable. Missing contact/CV actions disabled; signed media links requested through existing verified endpoint. No hardcoded contact details.
- `career_jobs_overlay.js`: existing authorized listing response now includes a bounded allowlisted structured career record projection for an informed owner save (existing `jobsMediaConsent` acknowledgement). Current pay/CTC, private identity fields, raw storage paths and arbitrary record keys remain excluded; previously private media still protected. Existing basic registration listing remains visible when eligible. Existing summaries retained as backward/offline fallback. Full nested record data is online-only and is not persisted by the existing offline cache; network response may be larger than V34.6. No new permission checkbox or admin approval. The Career save disclosure now explicitly mentions entered professional details and records.
- `DirectoryModels.kt` and `SpecializedDirectoryRepository.kt`: parse additional safe fields and structured records from the existing callable. No direct access to other members' private profiles.

## Checks
- 53/53 focused Node tests passed, including new structured-record allowlist/authorization tests.
- 725/725 full configured backend regression tests passed (`npm test`).
- Android SDK and adb unavailable in this environment; no Android compile, emulator or real-device test performed. Firebase not deployed. The profile page is not production-verified. Do not claim the observed loading issue is device-confirmed fixed until tested.

## Apply and deploy
Merge the changed source into the existing Windows project after backing up local changes; keep local configuration and secrets. V34.6 deployments remain a prerequisite if not already completed. From project root:

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:listCommunityCensusDiscoveriesV3" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```

If V34.6 was not deployed, deploy `saveMyProfileV2` and `getJobCandidatePhotosV2` as well (same project and codebase).

## Device checks
1. Open Jobs > Looking for Candidates > your own card > View Profile: full published detail should open without owner profile loader. Back returns to Jobs.
2. Tap Edit My Career Profile from Jobs, then compare the data and loader with Profile > Specialized Profile > Career; test cold and warm launches and retry with network disabled.
3. Open another eligible candidate with saved photo/CV/email/mobile and multiple records; verify contact actions, fresh signed PDF, missing field handling and EN/GU switching. No Gujarati digits. No real mail sent or call placed automatically.
4. Test a census-only candidate, a withdrawn listing, old privately saved media, invalid email, missing PDF, offline cached result, and account switch. Test real payload size and scrolling on lower-end device.
5. Verify that current CTC and private identity/storage details are never returned to other members. Existing default mobile-as-password creates security risk if mobile numbers are shown before password change; authentication unchanged.
