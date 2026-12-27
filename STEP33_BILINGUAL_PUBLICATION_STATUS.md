# Step 33 — Bilingual Publish, Jobs and Family Tree integration

Date: 13 November 2026. Baseline: `KMC_Step32_COMPLETE_NATIVE_SOURCE_20261113.zip`.

## Source changes made
- Published submissions (Death News, Job, Event) may include an optional `bilingualFields` map keyed only by eligible human-written fields. Canonical originals remain the fields used by the moderation/approval process. Phone, Member ID, role, status, verification and other privileged fields have **no** bilingual write path.
- Added presentation-only `PublicationBilingualInputUi.kt` for editable counterpart text, and `PublicationBilingualFields.kt` as a UI/controller allowlist. `KmcPublishScreen.kt` owns debounced suggestion requests, cancellation, save payload construction and edit/history restoration. Translation failures retain the original text.
- Backend `publication_bilingual_policy.js` validates field allowlist, exact canonical original, script, status, field length and source language. Existing submissions without bilingual data remain accepted.
- The existing approval transaction preserves validated bilingual metadata in consent-appropriate public News/Job projections. Public translations are redacted (including 10–12 Gujarati digits), and the current public listing endpoint returns only sanitized variants of fields already approved for the directory.
- Jobs translates public record presentation to selected app language in `KmcJobsScreen.kt`. `JobsUi.kt` remains Firebase-free and unchanged.
- Family Tree `familyProjection` exposes a minimal, validated bilingual name/surname map **only** for the same self/consented family records already allowed, without allowing arbitrary data. `FamilyGraph` and Family Tree visual components present localized names with fallback to original.
- Publication Review can show the alternative-language description to authorized moderators. A translation is a suggestion, not authoritative or automatically approved.
- No existing production Firebase resources, rules or member records were changed.

## Checks actually executed
- Backend automated tests: **264 passed**, including publication bilingual-policy, projection privacy and family consent tests.
- Node JS syntax checks: passed.
- Standalone Kotlin/JVM model compilation and execution: **9 assertions passed**; does not compile Compose or the full Android app.
- Source-level architecture checks: **11 passed**.
- Full Android build was attempted and **blocked before source compilation**: Gradle 9.6 distribution could not be downloaded by the wrapper; Android SDK/Compose verification remains unavailable here.
- Firebase Emulator, staging translation service, real-device OTP and UI, signed release AAB, and Google Play readiness: **NOT verified**.

## Important limits and release blockers
- Server translation callable stays staging-gated. Automatic translation may be unavailable; the user can enter or correct the other language manually. Long descriptions over the translation-service 800-character limit require manual counterpart entry.
- For existing legacy records, bilingual versions are absent unless collected or safely backfilled; display falls back to canonical original.
- The Home news feed and other free-text modules still require dedicated bilingual presentation work, alongside final Profile UI extraction.
- Mandatory next milestone: stage and run Android build, Firebase Emulator Security Rules, Cloud Functions integration and physical-device tests. Do not deploy staging rules to production.
- Loan/Donation are deferred; Trust and separate Lawyers/Legal behavior remain unverified.
- The app is NOT production-ready.
