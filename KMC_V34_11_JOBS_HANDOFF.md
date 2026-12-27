# KMC Jobs V34.11 — Jobs-only speed and photo recovery overlay

Base: Jobs V34.10 source. This is a targeted overlay, not a full project replacement. The conversation has a newer Matrimonial hotfix and the user's library contains a newer Matrimonial V37 branch; do not replace that work with the older V34.10 complete project. Copy only the three Kotlin files into the existing project. Existing Firebase project kutchmuslimcommunity-12f45, asia-south1. No deployment or live data changes.

## Changes
- Retain healthy candidate rows, photo references and pagination for a 90-second same-account warm-return window rather than 60 seconds; a transient photo failure no longer invalidates the entire directory. Account changes, manual refresh, owner editor return and directory authorization denial still invalidate/revalidate as appropriate. At most 150 rows retained for warm return. Recently authorized contact/photo data may remain visible during this bounded reuse window; no added persistent personal data.
- Batch photo requests independently, 15 IDs per request; one batch in flight, two attempts per unresolved ID per visit; retry on next warm visit. Successful photo results survive partial batch errors. Permission denial clears photo references and cache and stops automatic requests until a new refresh/reload.
- Separate Jobs bitmap memory from the previously shared Matrimonial cache; preserve old two-argument and four-argument photo loader APIs for compatibility. Keep signed URL and authenticated inline fallback, exact authorization-reference cache keys and 115-second bitmap freshness. No public Storage or relaxed eligibility rules.
- Prewarm at most four authorized images, including own listing first if available. Card and detail use common bounded locks and 8 MiB LRU bitmap cache, avoiding duplicate successful downloads. Rendering doesn't wait for photo downloads. HTTP connect/read timeouts 4/5 seconds; callable timeout 32 seconds (server limit 30 seconds); inline fallback timeout 34 seconds. First-load network delay still possible.
- Logs: KMCJobsPerf first rows and warm/cold return; KMCJobPhoto batch outcomes and inline decode/transport errors. Counts and timings only, not URLs/UIDs or personal details.

## Apply
Extract overlay ZIP, copy app folder into existing project root (merge folders, replace the three specified Kotlin files). Optional tools test file is provided. Preserve your current local code and back up the three files before overwriting. Do not extract an older full project. No Firebase deploy required if the V34.9 image fallback function is already deployed.

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
adb logcat -c
```

Open Jobs > Looking for Candidates; allow initial photos to load, return Home, then reopen within 90 seconds. Open own and another candidate profile; confirm photo, Call, Mail, CV. Also verify explicit Refresh, sign out/change account and bilingual mode. If photos remain absent or the warm visit is slow:

```powershell
adb logcat -d -s KMCJobsPerf KMCJobPhoto
firebase functions:log --only getJobCandidatePhotosV2 --project kutchmuslimcommunity-12f45 --lines 40
```

Redact identifiers, URLs and tokens before sharing output. These logs are needed to confirm whether the remaining failure is eligibility, missing storage object, signing, transport or decoding. No actual device or live Firebase test has been run here, so no guaranteed loading time. Android SDK unavailable. 25/25 focused source-contract tests passed on the V34.10 baseline after updating the warm-return contract, not an Android build or benchmark. Only three Kotlin sources and one optional source-contract test changed. Latest local branch may differ; inspect backup if any of these three files already contain later custom changes.
