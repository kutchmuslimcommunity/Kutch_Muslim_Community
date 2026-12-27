# KMC V34.9 — Jobs photo delivery fallback and diagnostics

Base V34.8. Existing Firebase project `kutchmuslimcommunity-12f45`, region asia-south1. No live deployment or data changes.

- V34.8 had only signed URL delivery: failed signing returned no URL, and failed HTTP download retried signing. V34.9 keeps the fast signed URL path, and adds a single-image authenticated callable response containing bounded JPEG bytes if signing or signed-link download fails. It reuses existing membership, owner, opt-out and path authorization; never returns private Storage paths, never changes rules. Existing CV behavior unchanged. No new approval process. Older genuinely private photos remain protected. Direct fallback limited to one candidate per callable, 6 MiB JPEG, in-memory decoding and two concurrent fallback coroutines in Android. This is not proof of the actual live cause.
- Own candidate rows can be constructed by the directory independently of materialized projection. Missing projection recovery now reconstructs only the authenticated viewer's own canonical candidate record and continues existing checks.
- Aggregate logging separates missing directory, ownership/eligibility, missing Storage object, invalid metadata, signing failure, and inline delivery failure. Android log tag `KMCJobPhoto` reports counts and error codes without URLs or member IDs.
- Backend configured test suite 730/730 passed (including mocked signing failure and authorized byte delivery, batch bound and private-photo denial); Jobs source-contract tests 14/14 passed. Final diagnostic-only change checked with focused tests. Android SDK and real Firebase credentials/device unavailable; actual compilation, deployment and live rendering not verified.

## Apply (existing project only)

Merge changed files; keep local configuration and secrets. Run:

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:getJobCandidatePhotosV2" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
adb shell am force-stop com.kutchmuslim.enterprise
adb logcat -c
```

Assumes V34.8 functions already deployed. Open app, Jobs > Looking for Candidates > Refresh > View Profile. If any authorized photo is still missing, collect the following after reproducing, and share only diagnostic lines (not private data):

```powershell
adb logcat -d -s KMCJobPhoto
firebase functions:log --only getJobCandidatePhotosV2 --project kutchmuslimcommunity-12f45 --lines 30
```

Look for KMC_JOB_PHOTO_ELIGIBILITY. `signedUrlFailed` with `inlinePhotos` indicates fallback worked. `objectNotFound`, `invalidObjectMetadata`, `missingDirectory`, `photoSharingOff`, `storageReadError`, `inlineReadFailed` distinguish other causes. `NOT_FOUND` on Android means callable endpoint missing or wrong region/project; do not loosen Storage rules. Existing private old photos may require an informed owner save to share; do not bulk expose them.
