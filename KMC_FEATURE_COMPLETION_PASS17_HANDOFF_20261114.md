# KMC 2.0 — Feature Completion Pass 17 Handoff

**Authoritative complete source:** `KMC_FEATURE_COMPLETION_PASS17_COMPLETE_SOURCE_20261114.zip` includes all Pass 1–16 code and the Pass 17 source changes. Do not revert to earlier archives.

**Latest change:** pending and approved Career/Matrimonial contact grants are permanently revoked after a member or specialized profile is deleted; sensitive status/phone/consent changes also invalidate grants. This prevents a stale invitation from becoming actionable if a deleted record is recreated. Local query uses existing owner/status(/type) indexes.

**Verification performed:** 438 backend tests, 31 offline security tests, 140 source/tool contracts, JS syntax pass and 42/42 callable declarations. Gradle wrapper failed to download Gradle 9.6.0 (unknown host), so **the Android application has never been compiled or physically tested here**. New revocation tests are mocked and do not replace Firebase Emulator concurrency/integration tests.

**Release posture:** no production deployment, data/rules mutation, SMS or device actions. Staging project enablement remains gated off for production. Password reset update remains disabled. Admin OTP and live Safety GPS/SOS are unfinished, as are full end-to-end tests and bilingual coverage; Loan/Donations remain deferred.

**Highest priorities for Pass 18:** get verified Android build logs from Windows; test revocation triggers and transaction retries with Firestore Emulator, deploy only to isolated staging with authorization, and continue secure Admin OTP / Recovery / Safety integration.

**Files:** Patch ZIP includes four full changed source/test/config files and this handoff/report. The `KMC_FEATURE_COMPLETION_PASS17_CHANGED_FILES_COPY_PASTE_20261114.md` file provides full replacements with exact relative paths.
