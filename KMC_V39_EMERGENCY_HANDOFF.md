# KMC V39 — Emergency (Jobs-style redesign)

Baseline: `KMC_V38_MATRIMONIAL_COMPLETE_PROJECT(2).zip`. Existing Firebase project `kutchmuslimcommunity-12f45`, region `asia-south1`, codebase `enterprise-recovery`. Merge into the existing project, not a new project. No live deployment or database writes performed here.

## Changes
- Jobs-style blue top bar, scrollable statistics, connected gradient tabs, filters and rounded cards. The Blood Donors and Ambulance tabs both use one lazy scrolling list. Ambulance booking, search and backend are unchanged.
- Donor photo, full name, age/gender, city/village and taluka, mobile, Call action using ACTION_DIAL, and a 29sp contrasting ABO/Rh group badge. English/Gujarati labels and known geographic catalog values; stored name translations used when available, digits remain ASCII.
- Existing census opt-in automatically lists eligible adult donors, including unactivated census members, without separate manual listing approval. Current opt-out, invalid groups, deceased/blocked members and explicitly withdrawn phone access are respected. Existing 112 helpline remains available in both tab headers. A donor listing is not medical clearance or a dispatch guarantee.
- A dedicated App Check protected `getBloodDirectoryPhotosV1` callable authorizes only the current eligible donor's exact photo, with short-lived signed URL or bounded inline fallback and stable version. Viewport photo requests batched up to 10 donors. Reuse feature-scoped 320px RAM and app-private disk thumbnails after server authorization; disk cache bounded to 32 MB and 7 days, with 110-second lease and viewer scoping. No persistent URLs or contacts. New photos and renewed authorization still require network time.
- Blood-only shared-loader update always refreshes live contacts while allowing cached basic listings for first paint; offline phone numbers unavailable. Preserve other directory behavior.
- Previously private photos are not silently made visible. New registration Yes includes a bilingual disclosure and records an affirmative sharing version. For older private photos, the member can use the existing Main Profile > Quick Preferences > Contact for Blood Donation > Yes (including tapping the already selected Yes) or ordinary profile photo save, with a visible explanation. No new permission checkbox or administrator review. Registration and Main Profile changes are restricted to this disclosure and secure save integration; existing unrelated workflows retained.

## Verification
- Configured backend suite: **753/753 passed**, including 8 new blood policy tests. `npm run check` passed. Tests use existing mocked Firebase environment where applicable; no live Firebase verification. Fixed existing photo-save test dependency injection so the configured tests work without loading Firebase SDK at runtime in the fake test environment.
- Source/archive comparison: 1421 unchanged files, 28 modified, 5 added, 0 removed (excludes this handoff and manifest). Jobs and Matrimonial source files byte-for-byte unchanged. Android SDK unavailable here; Android compilation, actual layout, storage signing/IAM and device performance not verified. Do not treat the change as production-certified until these checks pass.

## Apply on Windows PowerShell
Back up the existing project, then merge the archive over the existing project directory. Keep the existing `.env` flags and Firebase configuration. `KMC_ENABLE_CENSUS_DISCOVERY_V3=true` and the existing production flags for registration/profile/preference writes must remain correctly configured. Run from the project root:

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:listCommunityCensusDiscoveriesV3,functions:enterprise-recovery:getBloodDirectoryPhotosV1,functions:enterprise-recovery:submitCensusIntakeV3,functions:enterprise-recovery:setMyQuickPreferenceV2,functions:enterprise-recovery:saveMyProfileV2,functions:enterprise-recovery:onCommunityCensusDiscoveryWritten,functions:enterprise-recovery:onCommunityLegacyDirectoryWritten" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```

Deploy only after the build succeeds; deploy backend before installing the new build. Check both tabs, filter and reset, empty pages/pagination, donor call, Gujarati labels, an existing eligible donor, opt-out, private-photo placeholder, new informed Yes/registration, app restart/revisit and account switch. For an unchanged authorized photo, `adb logcat -s KMCBloodPhoto` should show `BLOOD_PHOTO_DISK_HIT` after disk reuse; live Firebase aggregate `KMC_BLOOD_DIRECTORY_PHOTO` logs indicate returned/missing/notShared/failed counts. Do not post signed URLs or private identifiers. This is a directory, not confirmation that any person is presently medically eligible to donate.

## Changed and added files
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Ambulance/AmbulanceScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Ambulance/AmbulanceUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodModels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodPhotoReference.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodPhotoRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/EmergencyScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/EmergencyShellUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/data/ProfileSaveWorker.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/controller/MemberProfileController.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/CompactQuickPreference.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileQuickPreferencesUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/RegistrationUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt`
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/CensusIntakeClient.kt`
- `functions/blood_directory_photos.js`
- `functions/blood_directory_policy.js`
- `functions/blood_directory_v39.test.js`
- `functions/census_directory.js`
- `functions/census_directory_policy.js`
- `functions/census_registration_field_storage.js`
- `functions/census_registration_policy.js`
- `functions/index.js`
- `functions/legacy_candidate_phone_policy.js`
- `functions/legacy_directory_bridge.js`
- `functions/member_preferences.js`
- `functions/member_preferences_policy.js`
- `functions/package.json`
- `functions/profile_photo_revision.js`
- `functions/profile_save.js`
