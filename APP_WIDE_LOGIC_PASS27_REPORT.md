# KMC 2.0 — App-Wide Business Rules and Incident Audit — Pass 27

**Date:** 15 November 2026  
**Exact baseline:** `KMC_APP_WIDE_RULES_AUDIT_PASS26_COMPLETE_SOURCE_20261115.zip` (full source, not the Pass 26 patch).  
**Scope:** All local Android feature Kotlin source, callable JavaScript modules and policy tests, staging Firestore/Storage policy, and client–backend form contracts. No live Firebase access or deployment.

## Critical interpretation

The phrase **app-wide scan** means that every feature source directory was included in a reproducible static inventory. It **does not** mean that every button, form, database transaction or Android behavior passed interactive testing. This pass **repairs seven specific cross-domain conditions** and records remaining risks rather than claiming an app-wide functional sign-off.

## Confirmed logic incidents corrected in source

1. **Ambulance scheduling — ambiguous or impossible dates.** Free-form `tomorrow`, past visits, impossible calendar values and dates over 30 days ahead are now rejected. Android and Node use the same `YYYY-MM-DD HH:mm` contract in **Asia/Kolkata** (30-minute scheduling grace). Client form labels state the format; invalid dates cannot be submitted.
2. **Ambulance booking — duplicate request ID with different details.** A booking UUID is bound to a SHA-256 fingerprint of service, patient, contact, pickup, destination, time, notes and bilingual fields. Exact network retries return the existing request without consuming another slot. Changed payloads on the same UUID are rejected rather than returning a misleading success.
3. **Ambulance booking — provider revoked between reads.** Server rechecks the service's active/approved/consented listing **inside the Firestore transaction**. New bookings are rejected if provider availability changes before committing. This is still a request, not confirmed dispatch.
4. **Publish death notice — wrong-person retargeting during edit.** A pending death submission is always `death_<eight-digit Member ID>` and cannot change its deceased Member ID on an edit. Reviewer identity checks and the Family Tree archival rules remain unchanged.
5. **Feedback — network retries and late callbacks.** Optional v4 request UUIDs give exactly one ticket for identical retries (with owner-scoped deterministic IDs), while changed content with the same UUID fails. Android now rotates the UUID on edits and protects new unsent text from an older callback. Existing legacy calls remain supported.
6. **Safety invitations — expired/rejected/revoked history.** Expired pending and inactive invitations no longer count as effective consent or permanently consume a target's finite inbox capacity. New invitations still require the target's explicit approval; no auto-tracking was added.
7. **Safety invitations — concurrent duplicate requests.** New requests for the same requester/target pair read and write a deterministic private transaction lock. A still-pending or accepted relationship blocks another UUID, even if two requests race. This new collection has explicit client read/write denial in isolated staging rules.

### Additional UI isolation

`KmcHelpScreen.kt` keys requests, form drafts and paging state to the verified Firebase UID, so an account switch cannot carry the previous member's local Help state. Feedback saves also preserve a newer in-progress draft when an older request finishes. Existing Home, Login, Registration, Main Profile and Safety screen appearance has not been changed.

## Verification executed

| Check | Pass 26 | Pass 27 |
|---|---:|---:|
| Node backend automated tests | 506 | **516 passed** |
| Offline staging security source checks | 31 | **32 passed** |
| Whole source-contract suite | 204 | **210 passed** |
| Standalone Kotlin Help validation smoke checks | — | **6 passed** |
| JavaScript syntax checks | Passed | **Passed** |
| Full Android build | Blocked before compile | **Blocked before compile** |
| Firebase Rules Emulator / isolated staging | Not run | **Not run** |
| Physical-device E2E | Not run | **Not run** |

`./gradlew :app:assembleDebug --offline --no-daemon` still stops downloading the wrapper with `UnknownHostException: services.gradle.org`. A standalone Kotlin file compile is **not** a Compose/Android build. The 516 Node tests and 210 source contracts are **not** equivalent to successful UI/button testing.

## Reproducible app-wide static scan

Run `node tools/pass27_audit_inventory.cjs`. The machine-readable output is `APP_WIDE_LOGIC_PASS27_INVENTORY.json`. It enumerates all feature groups and scans **136 feature Kotlin files**, **143 app Kotlin files**, **66 non-test backend JavaScript modules**, and **51 JavaScript test files**. It identifies **254 button-syntax patterns**, **75 input patterns** and **297 `onClick` bindings**. Two empty `onClick` callbacks are in Compose preview-only screens (not a verified runtime defect). These are lexical counts only; a static scan cannot establish that a button navigates or saves correctly.

## Feature-level follow-up matrix (do not label these complete)

| Feature | Business conditions to test in live integration | Current evidence |
|---|---|---|
| Home / Statistics | Derived totals, death reconciliation, live refresh, cache invalidation, population percentages | Pass 26 source checks; Android QA pending |
| Login / Activation / Recovery | OTP ownership, first login, disabled/revoked credentials, wrong number, rate limits | Source tests; real phone OTP pending; actual password reset disabled |
| Registration / Dependents | Conditional 1–7+ dependents, Aadhaar fetch, deduplication, conditional form and catalog rules | Source reviewed; Android workflow pending |
| Main Profile | Save/rollback, stale revisions, photo privacy, account switching, identity verification | Existing source checks; device QA pending |
| Career / Matrimonial | Draft vs publish, age/children/experience dates, media and contact consent, expiry | Existing source policies; staging QA pending |
| Family Tree | Consent, deceased history, unregistered relatives, recursive relationship bounds | Source reviewed; complex graph QA pending |
| Member/Leadership directories | Geographic scope, withdrawn consent, stale Auth and pagination | Existing source checks; staging QA pending |
| Jobs / Publish / Updates | Create/edit/review/reject, date/time, duplicate events, expiry and downstream news updates | **Death edit fixed**; remaining end-to-end QA pending |
| Emergency / Assistance | Real date/time, provider approval, idempotency, safety disclaimers, consent | **Ambulance fixed**; provider integration pending |
| Masjid / Madresa / Trust | Author/reviewer scope, institution changes, phone consent, prayers and indexes | Existing tests; staging QA pending |
| Admin Desk | Two-person roles, OTP, founder lock, role-claim synchronization, revocations | Source reviewed; race + OTP device QA pending |
| Safety / SOS | Two-way consent, pause/revoke, offline queue, geofence accuracy, SOS device/human acknowledgement | **Invitations fixed**; GPS/FCM tests pending |
| Polls | Audience rules, one vote, anonymity, start/end timestamps and results publication | Existing source tests; UI and concurrency QA pending |
| Feedback | Moderation separation, submit/retry and history, private replies | **Retry/UI callback fixed**; reviewer delivery pending |
| Settings / Notifications | Permission changes, logout, token subscriptions, account changes | Source reviewed; devices pending |
| English / Gujarati | Every input, conditional label, error, message and saved bilingual pair | **10 required areas still incomplete in prior coverage ledger** |
| Loan / Donations | Domain-specific eligibility, approval and financial rules | **Explicitly deferred; not modified** |

## Remaining risks and restrictions

- The current source does not prove **each button/action**, especially Android runtime permissions, navigation, external intents, screen rotations, retry interactions and UI accessibility. Automated end-to-end instrumentation tests are necessary.
- Existing safety history may include **legacy relationship rows not indexed by the new pair-lock collection**; the bounded legacy query helps but still needs staging reconciliation and concurrent transaction tests.
- The new 30-day ambulance scheduling horizon is a conservative operational limit, **not a confirmed provider service-level agreement**. Providers must independently confirm any request.
- Existing feedback tickets remain accessible through the member-owned callable; deterministic IDs are only applied to newly submitted UUID-bearing requests.
- Full validation of Firestore Rules Emulator, App Check, Firebase indexes, Android background behavior, physical-device performance and load scale has not happened.
- Phone number, membership credentials, histories and deletion/consent changes must be tested on **isolated Firebase staging**, never by experimental production rule changes.

## Release verdict

**NOT PRODUCTION READY.** Local automated source checks pass, but Firebase staging, complete Android compilation, UI interaction testing and release gates remain mandatory. There was **no production deployment or live-data mutation** in this pass.
