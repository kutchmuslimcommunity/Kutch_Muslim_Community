# Kutch Muslim Community 2.0 — Step 35 bilingual form integration

Date: 13 November 2026
Baseline: Complete Step 34 Kotlin/Firebase source. No live Firebase deployment.

## Implemented in source

1. Shared `BilingualEntryUi.kt`: reusable Compose-only English/Gujarati input and editable counterpart, using established blue app controls. Network translation and Firebase stay outside presentation files.
2. Feedback: description conversion state in `KmcFeedbackScreen`, optional validated `bilingualFields.message` in the private feedback callable, ticket-history display based on the selected app language, original-text fallback. Existing reviewer replies are *not* automatically bilingual.
3. Emergency Ambulance booking: the screen coordinator owns original and suggested inputs, cancellation/debounce and request identity; the visual dialog only renders input. Patient name, pickup, drop and notes may carry private validated bilingual pairs; mobile, timestamps, request IDs and service IDs remain unchanged. Server rejects forged or mismatched language metadata and still applies existing authentication, rate limit and idempotency protections.
4. Polls: optional reviewed question/option text metadata is accepted by authorized poll creation, validated by backend policy, projected only with correct original values and displayed in either language. Voting, tally keys and original option identifiers remain *unchanged*. The administrator poll authoring screen still needs bilingual editors.
5. Bilingual model reads allow the contract's 2,000-character upper bound for private descriptions/poll questions. Legacy records retain fallback display.

## Verified in THIS environment

- `npm --prefix functions test`: **274 passed, 0 failed**.
- `npm --prefix functions run check`: JavaScript syntax passed.
- `python tools/verify_step35_bilingual_forms.py`: 15/15 fast structural checks passed.
- `python tools/verify_ui_separation.py`: six primary UI groups and eight additional presentation boundaries passed.
- Existing Step 34 UI regression: 23/23 passed.
- `kotlinc` pure domain smoke (BilingualText, Feedback, Help, Polls): passed.
- `kotlinc` Kotlin repository smoke using isolated compile-only Firebase stubs: passed; these stubs are **not** production dependencies or a Firebase runtime test.
- Local callable-name check: 27/27 Kotlin names matched local backend exports (does not test deployment).
- Static Firestore scanner: zero known blockers, seven manual review items.
- `check_release_readiness.js`: **FAILED as intended**, seven release blockers remain.

## Explicitly NOT verified

- Full Android/Compose compilation, APK or release AAB (Gradle distribution/Android SDK unavailable here).
- Firebase staging deployment, Emulator Rules tests, real translation service or account integration.
- Real phone SMS/OTP flow, device UI and release performance, Google Play validation.

## Important unresolved work

- **Religious Masjid/Madresa editing**: still a direct client Firestore writer. Migrate to a server-authorized, audited update path and only then introduce validated bilingual edit metadata; do not weaken rules to make it work. Trust backend remains missing.
- Feedback ticket *replies*, Poll administrator editor, Family Tree relative editor, Profile legacy fields and other features still require bilingual coverage.
- Main Profile and Specialized Profiles need further UI/Firebase separation.
- User-defined default initial password = mobile number, first ownership-verified OTP activation, and future ID/password login remain the product workflow. This step did not change authentication.
- 20 tracked screen groups, 18 required, **13 required groups still incomplete at source level**. See `tools/ui_bilingual_coverage.json` and `tools/check_ui_bilingual_coverage.py`.

## Safety

All new or expanded callables continue to be staging gated, and no production Firebase rules, data or functions were modified. The application is NOT production ready.

## Suggested Step 36

Secure Masjid/Madresa editor via authenticated Cloud Functions with authorized approval/edit rights and verified Firestore Rules, then attach reviewed bilingual metadata to institution fields. Continue UI extraction for remaining Profile/Specialized/Profile screens and obtain real Android/Emulator build results.
