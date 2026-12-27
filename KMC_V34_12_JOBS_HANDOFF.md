# KMC V34.12 — Jobs versioned local photo caching

Base: V34.11 Jobs-only overlay on the V34.10 complete source. Merge only this overlay into your current project; newer Matrimonial changes are not part of this baseline and must not be overwritten. Firebase project kutchmuslimcommunity-12f45, region asia-south1, codebase enterprise-recovery.

## Implementation
- The previous RAM cache used temporary signed URLs as keys and discarded bitmaps on directory reset. V34.12 separates photo identity from access authorization. The callable provides a SHA-256 identifier of the authorized Storage object path and immutable object generation. Signed requests and inline byte delivery are generation-bound. Unchanged photo versions reuse cached thumbnails; changed versions do not. Missing generation or an older backend retains the original nonpersistent photo transport.
- Jobs keeps versioned thumbnails in an 8 MiB RAM LRU and an app-private, backup-excluded, 32 MiB disk cache. Thumbnails are downsampled to at most 320 px and stored as bounded JPEGs, under hashed viewer and candidate/version names. No signed URLs, authorization tokens or contact data are persisted by the photo cache. Entries are aged out after seven days without access during cache maintenance; Android may remove cache files earlier. No cloud data is changed. The cached thumbnail is not a permanent access permission; current server authorization for that exact version is required before reading or rendering it.
- A still-valid authorized page returns from RAM. A new authorization for an unchanged version reuses RAM/disk bytes instead of downloading/decoding the original again. Ordinary directory resets invalidate authorization without discarding immutable versioned RAM content. Explicit denial and observed logout/account switches clear the Jobs RAM and schedule private disk cache removal; other account cache directories are pruned on writes. A fresh photo authorization lease is limited to 110 seconds from request start. References approaching expiry are renewed while the page is active; old valid photos stay visible during renewal. No stale reference is renewed merely by reading the disk cache. A successful response with no authorized photo withdraws the old reference. Existing two-attempt recovery, signed URL + authenticated inline fallback, first-four-photo prewarm, CV, mobile/email and Matrimonial compatibility remain.
- Server avoids the separate object-exists request before metadata lookup. No changes to eligibility, App Check, auth, Firestore, or Storage rules. No new admin review/permission checkbox. Existing intentional opt-outs remain respected.

## Apply
Back up the current project. Merge the overlay app and functions folders; optional tools test can be merged too. Four Kotlin files (one new), one production JS file, two test files. Do not replace the full project or Firebase configuration.

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:getJobCandidatePhotosV2" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
adb logcat -c
```

Deployment required for stable versioned caching. Older clients can continue using the original response fields. A new client against the older backend retains nonpersistent fallback behavior.

## Verification
- 8/8 focused backend policy tests passed (mock Storage: unchanged generation, changed generation, signed/inline version parity, withdrawal, generation binding).
- 26/26 focused Jobs/pagination source-contract tests passed.
- Kotlin helper compiled against minimal local Android/Firebase stubs; executed reference pack/parse, malformed reference rejection, inline fallback and lease expiration checks. Not a real Android compile or instrumentation test.
- Android SDK, actual device and live Firebase unavailable here. No deployment or actual latency benchmark performed. Full application/backend regression not run against the user's newer local branch. No guarantee of WhatsApp-level measured latency; cold starts/new images and expired authorization still need a network round trip. This patch addresses repeat photo byte downloads, not a comprehensive app-wide performance migration.

## Device checks
1. Open Jobs, wait for photos once; return Home and immediately reopen. No visible-photo network download should be necessary within the valid session. Open the same candidate's full profile; it should reuse the thumbnail.
2. Reopen after two minutes, then force-stop and reopen. Fresh authorization may take time, but unchanged authorized thumbnails should use local bytes rather than signed/inline image delivery. Change a Career photo and refresh; a new generation must fetch the new photo. Disable the listing/photo and refresh; the old photo must not appear. Logout and sign in as another member; verify no old private data appears. Verify Matrimonial still works unchanged.
3. For diagnostics:
```powershell
adb logcat -d -s KMCJobsPerf KMCJobPhoto
```
Look for JOBS_WARM_RETURN and JOBS_PHOTO_DISK_HIT (disk reuse), and compare Inline photo delivered messages across first and repeat loads. Redact identifiers/tokens before sharing logs. Device benchmark targets, not measured claims: warm page under 200 ms and cached photos in first frame when RAM and authorization remain valid; after cold start, render basic cached rows promptly and reauthorize asynchronously.
