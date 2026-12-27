# Jobs V7 — candidate and employer contact UI

Implemented against the existing V6 Kotlin source. No Firebase login, OTP, App Check, security rules, or live data modified.

## Confirmed live problem

The device log reports `getJobCandidatePhotosV2 failed: NOT_FOUND`, and `firebase functions:list` does not show the endpoint. The source already exports the function in `functions/index.js`, but the endpoint is NOT deployed. Android code cannot fix NOT_FOUND on its own.

## Updated UI

- Candidate card always displays a Call Candidate button; enabled only when verified directory returns valid published phone.
- Job card always displays employer contact and Call Employer; enabled only when the reviewed job listing returns the publisher-authorized phone.
- Phone normalization accepts Indian 10-digit, +91-prefixed and initial 0 formats.
- Directory parses published `phone`, `contactNumber`, `contactMobile`, `publicPhone` from the approved callable result, without private Firestore reads.
- Directory logs only aggregate record/phone availability counts using `KMCJobsPhone`.
- Corrected the resource apostrophe regression in `strings.xml` that blocked Android resource merge.

## Why some candidates still lack a number

`OfflineDirectoryLoader` intentionally excludes all phone numbers from on-disk cached results. The server response is refreshed when online; offline pages may display Not shared. The backend may also intentionally return no mobile for unverified/opted-out legacy records. Do NOT add a direct private Firestore fallback.

## Photo backend integration — not deployed

1. Test the photo callable in an isolated Firebase staging project with active App Check, a verified member, male owner-uploaded profile photo and opted-in female owner-uploaded photo. Verify 404 vs PERMISSION_DENIED vs FAILED_PRECONDITION.
2. Only after review, deploy the selected callable (never all functions) to the intended project. For live project the operator's command is:
   `firebase deploy --only functions:getJobCandidatePhotosV2 --project kutchmuslimcommunity-12f45`
   Do not run until the security rules, backend environment gate, and project data handling are approved for live use.
3. Confirm: `firebase functions:list --project kutchmuslimcommunity-12f45 | Select-String getJobCandidatePhotosV2`
4. The callable uses `discoveryEnabled()` which requires matching `KMC_CENSUS_STAGING_PROJECT_ID` and `KMC_ENABLE_CENSUS_DISCOVERY_V3=true`. It is intentionally staging-gated. Do not bypass this in production without a separately reviewed production authorization policy.
5. Authenticated candidates must own their uploaded `member_profile_photos/{uid}/profile.jpg`. Male owner photo may display when eligibility passes; female owner additionally requires `jobPhotoConsent=Yes`; third-party uploaded census photos remain private.

## Verification

Passed: 14/14 Jobs UI and directory source contract tests; 7/7 photo/census policy tests; 6 standalone mobile number Kotlin checks; XML parsed successfully.
Unable to complete Android build in container because Gradle 9.6 distribution could not be downloaded (DNS disabled). Real-device runtime/UI and Firebase deployment not verified.

## Local validation

```
.\gradlew.bat :app:assembleDebug
node --test tools/job_candidate_contact_photo_contract.test.cjs tools/jobs_candidate_card_contract.test.cjs tools/jobs_contact_v7_contract.test.cjs
adb logcat -d -s KMCJobPhoto:W KMCJobsPhone:I "*:S"
```

If `KMCJobsPhone` reports zero published phones in live responses, the missing number is a backend record/projection issue, not a Compose card issue. Avoid logging or sharing numbers directly.
