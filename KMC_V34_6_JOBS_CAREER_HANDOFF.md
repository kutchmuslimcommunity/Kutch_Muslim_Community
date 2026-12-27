# KMC V34.6 — Jobs & Career integration

Base: V34.5. Existing project only (`kutchmuslimcommunity-12f45`, asia-south1). No deployment or live data modifications performed.

## Changes
- Jobs > Looking for Candidates: pinned My Candidate Profile, separate from the loaded candidate filters, one card per opaque candidate identity; direct View/Edit My Career Profile opens the existing owner editor. The server resolves the authenticated viewer's own census/legacy row independently of page order; first page may contain one additional self row. Basic records stay visible from registration Yes. Existing extended Career data, mobile dial action, CV and short-lived photo links remain available through the existing authorized endpoints.
- A new ordinary informed adult owner Career save sets Looking for Job Yes even if previously No; writes the owner preference and matched V2/V4 census data and candidate projection in the same server transaction. No added manual review or checkbox. Existing directory opt-out, identity checks, adult eligibility, protected founder handling and opt-out via Looking for Job No are retained. A previously disabled job preference can be re-enabled by explicitly saving the Career profile. Legacy accounts without matched production ownership remain subject to their existing access requirements.
- New owner save discloses dedicated Career photo, or Main Profile photo if no Career photo is present, email and CV to eligible signed-in members. No gender-specific extra approval after this save. Previously private photos are not silently migrated; third-party private census uploads are not exposed. Save the Career profile before adding a photo/CV if job preference was off; uploads remain owner-validated. All media URLs are short-lived and the directory does not expose raw storage paths. Offline caches omit phone numbers and private media; refresh online for current sharing.
- Candidate photo callable failure shown with an actionable diagnostic code. English/Gujarati UI text and ASCII digits maintained. Candidate filtering remains loaded-page filtering, not global search. Other features untouched except targeted shared navigation, Career controls and directory cache allowlist.

## Tests and limitations
- 82/82 targeted Node tests passed (own row, census directory, career overlay, photo authorization, profile save validation, legacy phone, preferences, and existing career sharing policies). Changed JS syntax checks passed. Android SDK/device and installed Firebase Node dependencies unavailable; full Android compilation, full backend regression suite, emulator/callable transaction tests, rules tests, and live verification were not run. These are required before declaring release ready.
- Existing registration Yes publishes basic candidate details/mobile under the existing registration declaration. A missing/invalid number or unavailable/unauthorized photo is not fabricated. Existing unactivated private census photo requires owner authorization before publishing. Existing account/default-password design is unchanged; exposing a mobile number that is also an unchanged default password raises account-takeover risk if a Member ID becomes known. Review account security before broad rollout.

## Install and deploy (Windows PowerShell)
Back up your local project first. Merge changed files only, preserving local google-services.json, signing keys and functions environment settings. Use existing Firebase CLI login and project only. Verify these existing flags in `functions/.env.kutchmuslimcommunity-12f45` (preserve all other values):
```
KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION=true
KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID=kutchmuslimcommunity-12f45
KMC_ENABLE_CAREER_PROFILE_PRODUCTION=true
KMC_ENABLE_CAREER_CV_PRODUCTION=true
KMC_ENABLE_CENSUS_DISCOVERY_V3=true
KMC_CENSUS_STAGING_PROJECT_ID=kutchmuslimcommunity-12f45
KMC_ENABLE_PROFILE_PREFERENCES_PRODUCTION=true
KMC_PROFILE_PREFERENCES_PRODUCTION_PROJECT_ID=kutchmuslimcommunity-12f45
```
The existing discovery gate uses a historical STAGING variable name even for the current project. Do not create a different project. Run tests and compile before deployment:
```powershell
cd 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community'
cd functions
npm ci
npm run check
npm test
cd ..
.\gradlew.bat :app:assembleDebug
firebase deploy --only 'functions:enterprise-recovery:saveMyProfileV2,functions:enterprise-recovery:listCommunityCensusDiscoveriesV3,functions:enterprise-recovery:getJobCandidatePhotosV2' --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```
If earlier V34.4 deployments are pending, complete those separately. Existing rules and registration functions are unchanged. Use the existing debug App Check token. Verify deployed endpoints with `firebase functions:list --project kutchmuslimcommunity-12f45`.

## Required device acceptance checks
1. Census-only eligible registration Yes appears with name, age, location, education and valid contact. Registration No does not list.
2. Activated member with Yes sees their own card at top of Candidates even when pagination or filters exclude them; never duplicate after Load More.
3. Adult with No opens Career from Jobs, edits and saves once; server sets Yes and profile appears on second verified device with updated details and mobile.
4. Dedicated Career photo and CV upload after first save; signed links show on a second verified device. Main Profile fallback after new disclosed owner save works for male/female; old private photos/third-party uploads remain inaccessible.
5. Set Looking for Job No; refresh on both devices and confirm candidate disappears and new photo/CV requests are denied. Previously issued links expire; offline caches may retain stale non-contact summary data until refresh.
6. Test both languages, English digits, candidate Call button, empty state, retry, pagination, and back/home navigation. Test no network and unauthenticated/blocked access. Never use real member data for test fixtures.

Source change count: 20 files; 957 original files unchanged; no original files removed. Handoff documentation is added to the new archive.
