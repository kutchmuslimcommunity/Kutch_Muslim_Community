# KMC V34.8 — Jobs candidate photo visibility

Base V34.7. Existing Firebase `kutchmuslimcommunity-12f45`, asia-south1, codebase enterprise-recovery. No live deployment or database updates performed.

## Findings and implementation
- Previous callable excluded unactivated census candidates, used only Career/Main Profile paths and had a legacy female opt-in gate. New ordinary photo upload authorizes Jobs display for either gender without a separate checkbox, and the updated ordinary registration declaration authorizes the uploaded photo when Looking for Job is Yes. Third-party registration declaration explicitly covers photo-sharing permission from the subject. New server-side flags are bound to the versioned ordinary registration/save requests. Explicit withdrawal, stale or invalid identity links, deceased/ineligible members and unverified viewers remain excluded.
- Candidate photo retrieval prefers the authorized Career photo, then authorized current Main Profile image, then authorized registration JPEG. If the preferred object is absent or invalid, the callable tries the next authorized source. Registration path is tied to canonical member, submission and discovery ID; no raw private paths are returned to clients. Unclaimed census-only candidates require canonical unclaimed state; activated candidates retain verified ownership checks. CV authorization remains unchanged. JPEG metadata and size validated; signed HTTPS URLs expire after 120 seconds. Existing private Storage access rules remain unchanged.
- Old registration photos were previously explicitly stored privately, and the earlier declaration did not mention photo sharing. Do not bulk-publish them or automatically override an existing refusal. Owners can use an ordinary Main Profile photo save or an informed Career Profile save/upload to publish an owned photo; no admin review or second permission checkbox. A registration-only older private photo cannot be automatically migrated without actual authorization. Previously authorized images continue to work. No separate gender-specific approval for new informed uploads.
- Android image cache distinguishes the current object path (rather than only member UID); an unsuccessful signed photo download requests a fresh authorized URL once. Both Jobs card and full profile use the shared image loader.
- Existing V34.7 UI, CV/contact actions, data and other feature modules unchanged. Updated stale V34.6 popup source contract to reflect V34.7 full-page navigation.

## Verification
- 17 changed source/test files, 963 original files unchanged; no original files removed. Full configured backend test suite 730/730 passed, including mocked photo callable test. Jobs source-contract tests 14/14 passed. These are local tests, not a real Firebase signed URL test. Android SDK/adb not available; Android compilation, actual image rendering and live Firebase tests pending. Actual root cause of the reported device failure is not confirmed without device/server logs. If signedUrlFailed remains nonzero, check runtime service account signing permissions and bucket configuration using aggregate KMC_JOB_PHOTO_ELIGIBILITY logs (do not expose URLs or IDs).

## Apply
Back up local project; merge changed files preserving configuration and secrets. In existing project root run:

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:getJobCandidatePhotosV2,functions:enterprise-recovery:submitCensusIntakeV3,functions:enterprise-recovery:saveMyProfileV2" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```

V34.6/V34.7 prior deployments must already be applied. Refresh Jobs and test male/female candidate with current Career image, newly uploaded Main Profile image, a new registration-only record with Yes and photo, legacy previously private photo, explicit No, no photo, deleted/ineligible owner, failed preferred photo fallback, own profile and another candidate; verify expired links retry and CV permissions unchanged. No public Storage rules, no mass migration, no new project.
