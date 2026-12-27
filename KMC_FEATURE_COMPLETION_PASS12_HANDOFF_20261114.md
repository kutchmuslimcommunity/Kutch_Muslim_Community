# KMC 2.0 — Feature Completion Pass 12 Continuation Handoff

**Latest complete baseline:** `KMC_FEATURE_COMPLETION_PASS12_COMPLETE_SOURCE_20261114.zip`, built from the actual uploaded Pass 11 complete source. Earlier passes are retained in the ZIP.

## Standing constraints

Native Android `com.kutchmuslim.enterprise`, Kotlin + Jetpack Compose, preserve finalized Home/Login/Registration/Profile UI, offline-first performance, English/ગુજરાતી bilingual handling, original-source field integrity, role hierarchy and permanent Founder member protection. No production Firebase changes or deployments. Save complete changed source and paths in the chat or copy-paste Markdown. Loan/Donations deferred until required core features are complete.

## What Pass 12 did

- Hardened Career/Matrimonial directory entry authorization: verified adult member, linked Auth identity and App Check; rejected malformed pagination.
- Revalidated each returned candidate against current source member and specialized profile records (2 canonical reads per candidate, maximum 25 candidates per page).
- Kept a strict response allowlist and excluded census-only/revoked owner projections.
- Added policy tests and source contracts. The UI and other functions remain unchanged.

## Verification

Backend Node 409 passed; offline static security 30 passed; source/tool contracts 126 passed; JS syntax and UI boundary checks passed. The separate source release gate still reports 7 blockers. **Full Android compilation did not run:** Gradle wrapper cannot download 9.6.0. No Firebase Emulator/staging, device QA, release signing, or real OTP verification.

## Next priority — Pass 13

1. On the user's Windows PC: run `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline`. Send actual `verification\windows-step39` compiler/task logs so Kotlin errors can be addressed.
2. Secure private specialized contact request lifecycle (verified requester identity; live consent checks on list/approved phone; App Check) and stage-test with emulator or dedicated staging project.
3. Verify full CV/photo private Storage rules, permission revocation and orphan-file cleanup on staging.
4. Continue Home, Registration, Profiles, Family Tree, Job/Publish/Members, Trust, Admin OTP, Safety/SOS, Recovery OTP update, Settings and bilingual/device tests. Loan and Donations remain deferred.

**No release readiness claim.**
