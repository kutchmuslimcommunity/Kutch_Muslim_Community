# KMC V34.10 — Jobs warm-return performance

Base: V34.9, whose photo visibility is confirmed working by the user. Existing project `kutchmuslimcommunity-12f45`, region `asia-south1`. No backend or security rules changes.

## Changes
- Jobs retains the current signed-in account's candidate rows (including already-authorized contacts and structured career details), pagination, photo references and pending photo requests in RAM for a quick return within 60 seconds of the last reset. Reuse is limited to at most 150 loaded rows and a healthy session. The existing Room redacted-cache / live-fetch flow remains for cold, stale or failed sessions; no additional personal data is written to disk.
- The 8 MiB LRU thumbnail cache now saves both signed-URL images and authenticated inline fallback images. A cache hit seeds the first Compose frame. The same exact authorized reference is reused by the candidate card and complete profile. Thumbnail size limit remains 320 px and bitmap freshness remains 115 seconds. Explicit refresh, access denial and account changes invalidate the cache; generation checks reject late writes. Editing one's own Career profile marks the directory snapshot stale for the next entry. No longer signs the same photo again on opening the detail if a reference already exists.
- Existing CV, contact, photo authorization, eligibility, list design, translations and ASCII digits remain unchanged. New data/withdrawals from other members may not appear on a warm return until the 60-second window expires or Refresh is selected; a currently open screen still uses the existing manual refresh flow. App process restart clears RAM. No promise of measured subsecond loading; cold entry, expired sessions and uncached photos still require network.
- 22/22 focused source-contract tests passed (18 existing Jobs/pagination tests, 4 new tests). ZIP CRC and unchanged-file comparisons passed. Android SDK/device unavailable: compile, actual cache hit behavior, latency and cross-account UI behavior require real device testing. No live data modified; no new Firebase deployment required if V34.9 is deployed.

## Apply
Merge the 3 changed Kotlin files and optional test/handoff files into existing project only; preserve local settings and secrets.

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

## Device checks
1. Open Jobs > Looking for Candidates, wait for photo display; leave and re-enter within 60 seconds. Candidate rows and previously decoded photos should be visible from RAM without a second signing/delivery call for already-loaded images.
2. Open View Profile and return; verify the same image shows, and mobile/email/CV/actions still work.
3. Scroll to load more, leave and return within the window. Check no duplicates. Explicit Refresh should reauthorize, including new/removed candidates and updated photos. Test owner edit then return, and re-entry after >60 seconds.
4. Log out, switch account, and confirm old contact/photo state does not appear. Test English/Gujarati. Compare before/after warm return using real device screen recording or Android profiler if desired.
5. If still slow, collect `adb logcat -d -s KMCJobPhoto KMCJobsPhone` after repeating the above. Redact any personal information. Source tests are not device performance benchmarks.
