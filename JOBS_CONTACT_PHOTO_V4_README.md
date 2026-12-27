# Jobs Candidate Phone + Photo V4 (18 November 2026)

## Integrated files
- `app/src/debug/java/com/kutchmuslim/enterprise/ui/previews/KmcFeatureUiPreviews.kt`: removes obsolete JobsPageUi arguments that broke `assembleDebug`.
- `app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobsUi.kt`: retains scrollable Job Statistics, tabs, filters and corporate candidate cards.
- `app/src/main/java/com/kutchmuslim/enterprise/features/jobs/KmcJobsScreen.kt`: requests short-lived authorized candidate photos for each loaded batch.
- `app/src/main/java/com/kutchmuslim/enterprise/features/jobs/CorporateCandidateCard.kt`: shows eligible photos and a 10-digit directory phone with ACTION_DIAL Call button.
- `app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobCandidatePhotoRepository.kt`: one authenticated batched photo-link callable request, 15 candidates/call.
- `app/src/main/java/com/kutchmuslim/enterprise/features/jobs/CandidatePhotoBitmap.kt`: bounded, RAM-only, downsampled HTTPS image loading.
- `app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt`: always revalidates career listings online after serving redacted offline rows, rather than suppressing phone retrieval for 15 minutes. No phone persisted to public Room cache.
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileQuickPreferencesUi.kt`: female member's optional job photo choice after login.
- `functions/legacy_directory_bridge.js`: verified active legacy job seekers with Looking for Job = Yes can expose current number without an additional contact-approval request.
- `functions/member_preferences_policy.js`, `.test.js`: validates female member photo preference.
- `functions/job_candidate_photo_policy.js`, `.test.js`: matches current career listing and prevents third-party/disabled/opted-out photos.
- `functions/job_candidate_photos.js`: new App Check protected `getJobCandidatePhotosV2` callable; returns 120-second Storage signed URLs for verified owners' uploaded main profile photos only. Male eligible automatically, female eligible if `jobPhotoConsent=Yes`.
- `functions/index.js`: exports new callable.
- `tools/job_candidate_contact_photo_contract.test.cjs`: source integration tests.

## Limitations and privacy
- No Cloud Functions deployed. **Android changes alone do not make photo URLs appear** until the corresponding backend has been deployed to a tested staging project and later explicitly approved for production.
- Census-only profiles (unactivated member, third-party uploaded private registration photo) use an avatar until the verified account holder activates and uploads their own profile photo. Do not publicly expose a photograph uploaded by someone registering someone else.
- Phone is shown only if the *live career directory response* provides a valid authorized number. A number is never invented from cached data or fetched from private Firestore directly.
- The original census directory is staging-flag gated. This patch does NOT remove the staging guard, change production rules, or alter Firebase production data.
- Photographs are downloaded only from signed Storage V4 URLs and held in bounded RAM; caching window is ~115 seconds. A shared link can still be accessed until its 120-second expiry, so do not use for highly sensitive pictures.
- Listing source validation, owner activation/verified phone, and photo sharing choice are rechecked on each signed-link request. Data may not appear for records that do not meet these criteria.

## Verification available in this environment
- `node --test functions/job_candidate_photo_policy.test.js functions/member_preferences_policy.test.js`: 12/12 PASS.
- `node --test tools/job_candidate_contact_photo_contract.test.cjs`: 5/5 PASS.
- `node --test tools/*.test.cjs`: 227/234 PASS, with the same 7 pre-existing failures as Performance V3 baseline. This does not certify runtime.
- `python tools/verify_ui_separation.py`: PASS.
- Android Gradle build NOT VERIFIED: wrapper could not download Gradle 9.6 because `services.gradle.org` was unavailable from this container. Build on Windows with `./gradlew.bat :app:assembleDebug`.
- No production deployment or live photo/phone tests performed.

## Deployment and test (do not deploy to live Firebase blindly)
1. Back up your current local workspace, then merge this full source into the correct project version. This ZIP was assembled from the latest project source *available in this conversation*, plus the subsequent Jobs UI and profile policy changes; it is **not** an inspection of another AI's unshared local ZIP.
2. Build in Android Studio or PowerShell: `./gradlew.bat :app:assembleDebug`.
3. Run Node tests locally in the `functions` and project root directories.
4. In an isolated staging Firebase project, enable the existing census-directory and profile-preference staging flags, deploy required Functions including `getJobCandidatePhotosV2`, and test with emulator/App Check properly configured.
5. Test verified male/female candidate photos and Call dialer, opt out, airplane mode, photo revocation and account changes. After audited staging sign-off, plan a separate controlled live rollout.
