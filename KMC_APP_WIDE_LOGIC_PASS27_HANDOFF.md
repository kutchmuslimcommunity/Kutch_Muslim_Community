# KMC 2.0 — Pass 27 Continuation Handoff

**Baseline:** `KMC_APP_WIDE_RULES_AUDIT_PASS26_COMPLETE_SOURCE_20261115.zip`. **Current complete source:** Pass 27 full ZIP. Do not apply the Pass 27 patch to an older project state.

User goal: every screen, button, form, Firebase function and result should respect all applicable real-world business rules, not only deceased-member eligibility. Original approved UI, member activation rule, role hierarchy and original Safety requirements are authoritative. Loan and Donations remain deferred.

Completed code fixes: ambulance India-local scheduling and transactional provider approval, booking UUID payload binding; death-notice identity-locked edits; feedback idempotent UUID submission and stale callback protection; safety invitation expiry and pair-lock transactional checks; account-scoped Help state. Staging Firestore rules explicitly deny clients access to the new pair-lock collection. Read `APP_WIDE_LOGIC_PASS27_REPORT.md` and `APP_WIDE_LOGIC_PASS27_INVENTORY.json` for exact results and unresolved audit points.

Verification: **516** Node backend tests; **32** offline security checks; **210** source contracts; **6** isolated Kotlin Help checks. Android build still fails before Kotlin compile because Gradle distribution cannot resolve `services.gradle.org`. Firebase Emulator, staging integration and on-device tests have **not** happened; release is not certified.

Next required action: compile this exact source using local Windows Gradle, run Firebase Rules Emulator against an isolated staging project, test each UI form/button and complete regression matrix; prioritize login/recovery, safety/SOS, Admin, data permissions and other unfinished bilingual areas. Do not modify the live Firebase project or claim finished product without actual build/staging/phone evidence.
