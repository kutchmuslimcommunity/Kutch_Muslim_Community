# Step 32 — Profile bilingual editing and isolated UI

Date: 13 November 2026. Baseline: Step 31 complete Kotlin source ZIP.

## Implementation completed in SOURCE
- Added a presentation-only, reusable `BilingualProfileInput.kt` with both editable language versions, state indicators, existing blue/white profile styling, and no Firebase coupling.
- Added `ProfileBilingualFields.kt`, an explicit main/specialized allowlist: 11 main fields and 20 specialized fields. This includes personal/family names, Bio, self-reported positions, career text, matrimonial introductions, selected professional addresses and descriptions. Excludes Member IDs, mobile, passwords, role claims, license IDs and other protected fields.
- Added two English/Gujarati standalone Compose previews in `BilingualProfilePreview.kt`.
- Main Profile and the existing SpecializedProfileContent use shared bilingual metadata for view mode, while retaining existing fields, layout, navigational behavior, eligibility, publication policies and Firebase calls.
- The UI controller debounces translation suggestions, cancels stale requests, supports manual corrections and does not overwrite the actual source input. It displays the original text when translation is unavailable.
- `saveMyProfileV2` accepts validated *optional* bilingual metadata in a single revision-checked transaction; dotted writes preserve unrelated main-profile bilingual variants, and specialized merge writes preserve the other metadata fields.
- Backend guards require an allowed field, exact canonical original matching, correct language/script, bounded text and consistent review state. No backend role/identity fields can be injected; prior save payloads remain compatible.
- Existing bilingual records are not backfilled or overwritten; initial draft is taken from saved metadata or source-text fallback.

## Performed verification
- `npm test`: 253 backend tests passed, including 14 new profile-policy tests and three direct callable in-memory tests.
- `npm run check`: passed JS syntax checks.
- `kotlinc`/JDK21: 13 pure Kotlin bilingual model assertions passed.
- 12 additional UI separation/protected-field source assertions passed.
- Source archive ZIP integrity verified; modified-file list is in the generated manifest.

## Not yet verified — mandatory release gates
Full Android compilation (Gradle 9.6 distribution unavailable here), Firebase Emulator Security Rules execution, App Check and Firebase staging integration, cloud translator rollout, actual device/OTP end-to-end tests, release signing/AAB and Play policies. The `saveMyProfileV2` function and translation callable remain staging-gated; no production Firebase resource or live member record was changed.

## Limitations and continuation
Automatic translation depends on device transliteration or a staging-enabled server translation service. It can fail; suggestions remain editable and non-authoritative. Bilingual adoption across Jobs, Publish, Family Tree, and remaining free-text screens is still pending. Existing large Profile UI screen is not fully extracted to presentation-only files: only its new bilingual controls are separated in this milestone. Continue with Step 33, targeting Jobs/Publish/Family Tree bilingual data contracts, screen separation, staging build and Emulator verification. Preserve baseline screens and do not turn off security rules.
