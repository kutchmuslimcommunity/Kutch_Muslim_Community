# KMC 2.0 — Feature Completion Pass 13 Status

Date: 14 November 2026. Baseline: Pass 12 complete source ZIP.

## Implemented in source

- Enforced App Check on all four private Career/Matrimonial contact callables. Disabled these callables on production and unconfigured staging; requires a distinct verified staging Firebase project with `KMC_ENABLE_SPECIALIZED_CONTACT_V2=true` and `KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID=<staging-project-id>`.
- Verified current Firebase Auth UID, enabled user, canonical 8-digit member record, active activated status, verified matching mobile number and adult age for requester and owner at request/approval/list and private photo retrieval boundaries.
- Outgoing approved contact numbers require fresh owner identity, current phone number matching the original private approval, current requester identity, published profile and valid sharing consent. Disabled, suspended, changed-phone, unpublished or opted-out records produce no phone number.
- Added private contact-grant and rate-limit Firestore denial rules for the **actual** backend collection names. Existing naming mismatch fixed in isolated staging rules.
- Added staged Firestore triggers to permanently revoke currently approved contact grants after member mobile/account/activation changes, or when specialized status, contact visibility or photo consent change. Read-time checks still prevent disclosure while triggers run. Added required staging composite indexes.
- Reduced signed Matrimonial photo URL lifetime from 300 to 60 seconds, with updated English/Gujarati UX text. Already issued signed links cannot be revoked until expiration.
- Kept approved screens, Home, Login, Registration and other unrelated modules unchanged. No production deployment or data mutation.

## Verification executed

- Node backend unit tests: **414 passed**.
- Offline staging security tests: **30 passed**. They are source/static checks, not emulator verification.
- Source and tool contract tests: **133 passed**.
- JavaScript syntax check: **passed**.
- UI presentation boundary static check: **passed** (6 existing groups + 8 boundaries).
- Release **source** gate: **6 blocked checks remain** (`AUTH-003`, `AUTH-002`, `SEC-002`, `DEPLOY-001`, `BUILD-001`, `UI-001`). `SEC-001` source check is now OK, but does NOT certify all callables or actual App Check enforcement.
- **Not run:** full Android compilation, Firestore/Storage Emulator, isolated staging deployment, real-phone OTP, signed release bundle, physical-device QA. Local Gradle ZIP and Android SDK remain unavailable to this environment.

## Important limitations

- Contacts are intentionally unavailable by default and on live Firebase. This staging-only code must not be enabled until end-to-end authorization, transactional conflict, rule deployment and private-photo tests pass on a **separate** staging project.
- Revocation Firestore triggers are asynchronous; current approval access is independently checked at response time, but any previously read number cannot be retrieved from the recipient, and already issued photo URLs remain valid for up to 60 seconds.
- Contact listing currently returns only the latest 50 requests and reads up to 100 canonical documents for 50 approved requests. Pagination, indexes, quotas, latencies, rate limits and scaling need staging measurement.
- `getAuth().getUsers` and Firestore transaction behavior need integration tests. No evidence from these static/unit checks proves Firebase deployability.
- Password recovery updates, Safety GPS/SOS delivery, several UI/bilingual workflows, Admin OTP and other original checklist items remain incomplete. Loan and Donations remain deferred.

**NOT PRODUCTION READY.**
