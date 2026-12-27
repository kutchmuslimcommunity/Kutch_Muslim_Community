# Step 16 — Polls and Member Directory

**Status:** staging-only implementation. Do not deploy to live Firebase.

## Delivered
- Secure, bounded `listPolls`, `getPollResults`, `votePoll` callable contracts, with matching Kotlin screen request/response names.
- Server-managed polling creation and closure APIs (`createCommunityPollV2`, `closeCommunityPollV2`) require private server-issued poll publisher scopes; future Admin UI is not yet integrated.
- Poll eligibility, timing, duplicate-vote prevention, hidden tally logic, anonymous member-facing ballots and atomic sharded counting.
- Removed dormant legacy `listMemberProjections` client adapter; the actual Leadership screen uses privacy-reviewed V2 paged directory.
- Deny-by-default staging rules plus security tests.

## Important limitations
- The 32-shard counter design is an initial scalable technique, **not** a 100M-user capacity proof; benchmark and shard-tune before high-volume deployment.
- Anonymous ballots do not store option selections per UID, but infrastructure administrators could potentially correlate sparse vote timing and tally changes. Do not promise cryptographic anonymity.
- Client Member ID/password first OTP activation remains unverified with real Firebase and devices.
- No live Firebase project touched. No Firebase CLI/Android SDK available here for staging build/emulator tests.

## Verified
- Backend Node unit tests: **150/150 passed**.
- Offline staging security source tests: **23/23 passed**.
- JavaScript syntax: passed.
- Static Kotlin/backend callable export contract: **19/19 names matched**.
- Firebase Emulator and Android build: **NOT RUN**.

## Next mandatory check
Run the real Emulator Suite and Android CI/Windows verification script, collect results, fix runtime security and Kotlin compile errors. Do not treat green unit tests as a finished app.
