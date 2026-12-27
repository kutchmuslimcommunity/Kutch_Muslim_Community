# Kutch Muslim Community 2.0 — Step 34 UI and bilingual coverage

**Date:** 13 November 2026  
**Baseline:** Step 33 complete native source ZIP  
**Scope:** Display existing reviewed bilingual metadata in Home Latest Updates and other relevant public views, separate Nearby Masjid UI, establish application-wide coverage gate.

## Principle and implementation

- The bilingual entry schema remains `bilingualFields.<field>.{originalText,nameEn,nameGu,sourceLanguage,counterpartStatus}`. Source text is authoritative; suggested text is editable but never assumed correct. No new network translation logic has been added in this milestone.
- `features/shared/LocalizedPublicFields.kt` provides the single Firebase-independent display adapter for public DTOs, including two-language search and legacy fallback.
- `HomeRepository` reads approved news title/description and reviewed bilingual metadata; `HomeModels` chooses user-facing text. `HomeComponents` and the update dialog render the value in the selected language. Title/description data and UI are kept separate.
- `All Updates`, `Members/Leadership`, `Help`, `Religious directory/details`, `Nearby Masjid`, and `Publication Review` now use the shared adapter instead of blindly presenting only the raw English/Gujarati source text.
- `NearbyMasjidUi.kt` is a separate visual component; `NearbyMasjid.kt` owns location permission, lifecycle and data/prayer coordination. The layout and Home theme are preserved.
- Raw backend filters (Taluka, Samaj, location) are not mutated by changing the display language. Member ID, mobile, Waqf number, geographic coordinates, time, role authorization and status do not undergo translation.
- All automatic English/Gujarati conversion remains a *suggestion* requiring the previously approved safe review/correction mechanism. Legacy records lacking reviewed pairs are displayed exactly as stored.

## Honest per-page implementation status

A machine-readable `tools/ui_bilingual_coverage.json` tracks 20 screen groups (18 required, 2 deferred). **Four required groups are source-level complete for basic view/layout separation and current applicable input fields; 14 have pending coverage.** All remain subject to device and Firebase testing. Full list and outstanding actions: `python tools/check_ui_bilingual_coverage.py`.

| Group | UI separate | Bilingual status | Remaining significant work |
|---|---|---|---|
| Login / Recovery | Yes | Labels; identifiers intentionally not translated | Live OTP/password recovery and Android QA |
| Registration | Yes | Partial: eight name fields | Other eligible typed fields, related records |
| Home / Nearby Masjid | Partial overall, Nearby Masjid UI newly separated | Welcome, news and nearest Masjid read reviewed pairs | Home Scaffold extraction; runtime QA |
| All Updates | Yes | Bilingual approved listing | Live staging query |
| Main Profile | Partial | Partial | Main Profile extraction, complete inputs |
| Specialized Profiles | No complete separation | Partial | Career, Matrimonial, Medical, Legal, Official |
| Jobs | Yes | Listings bilingual | Candidate/editor forms |
| Family Tree | Yes | Shared names bilingual | Relative add/edit translation and tests |
| Emergency / Assistance | Yes | Directory display bilingual | Ambulance request bilingual input/save |
| Feedback | Yes | Static labels; dynamic text not yet bilingual | Message conversion, storage and ticket replies |
| Members / Leadership | Yes | Consent-controlled directory display bilingual | Authorized office-entry workflow |
| Polls | Yes | Static labels only | Poll questions/options localization and administration |
| Publish / Review | Yes | Bilingual submission and moderation | Remaining location inputs and real workflow QA |
| Masjid/Madresa/Trust | Yes | Directory/details partially bilingual | Institution editing schema, Trust service |
| Admin, Safety, Settings | No complete native UI | Incomplete | Dedicated production-ready modules |
| Loans, Donations | Deferred | Deferred | Not a core-release requirement |

## Tests and boundaries

- `npm test` in `functions/` — 264 backend tests passing, no backend changes.
- `python tools/verify_step34_bilingual_ui.py` — 23 source-level UI/bilingual guards passing.
- `python tools/verify_ui_separation.py` — 6 prior groups + 8 presentation boundaries passing.
- `python tools/verify_step34_kotlin.py` — 17 Kotlin bilingual model checks passing with test-only PublicRecord stub.
- `node tools/check_callable_contract.cjs` — 27/27 known local exports matched.
- `node tools/audit_client_firestore_access.cjs` — 0 known blockers, 7 review calls.
- `node tools/check_release_readiness.js` — intentionally fails: **7 blockers** (the 6 earlier blockers plus **UI-001** until all required bilingual/UI boundaries are complete).
- `bash ./gradlew :app:assembleDebug --offline --no-daemon` — cannot run source compilation because the wrapper tries to download Gradle 9.6 from an unreachable `services.gradle.org`.
- Firebase Emulator, device, release AAB, and Google Play checks **not performed**.

**No live Firebase deployment/data/rules change.** This source ZIP is not a production-ready app.
