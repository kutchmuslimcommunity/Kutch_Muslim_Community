# KMC 2.0 — Build Fix Pass 30 (16 November 2026)

## Baseline

`KMC_UI_ARCHITECTURE_PASS29_COMPLETE_SOURCE_20261115.zip`, plus the user's successful Kotlin version alignment (`kotlin = "2.4.10"`). No app feature redesign or production Firebase deployment.

## Input and diagnosis

The actual Gradle output in `Pasted text(20261116-050039).txt` confirms `:core:sync:compileDebugKotlin` completed with a warning, then `:app:compileDebugKotlin` failed. There were **37 reported compiler errors** in 10 app Kotlin files. The Kotlin 2.2 versus stdlib 2.4 metadata failures shown in the previous log are absent.

## Targeted code repairs

- Updated two debug-preview files for current Help, Feedback, Publish and Religious visual component signatures, including the new bilingual reply model.
- Corrected `MemberPhoneActivation.sendOtp` to pass `onEvent` as a named argument before the optional resend token; callbacks are unchanged.
- Updated the Nearby Masjid `ReligiousData.load` call for its `cursor`, `force`, and 3-argument callback contract.
- Accepted nullable revision metadata in specialized Profile payloads without changing values being sent to Firebase.
- Replaced nonexistent FirebaseUser `getIdTokenResult` with `getIdToken` in three callers, keeping existing claim comparisons.
- Bound Registration `lookupBusy` to the existing screen state.
- Allowed Safety timeline playback to call existing `safetyTime` by making it module-internal, without changing output.
- Updated two stale source-contract tests to check the correct Firebase Auth SDK method.

## Verified here

- `node --test tools/*.test.cjs`: **220 passed, 0 failed** (includes two corrected contract assertions).
- Diff/patch produced from the complete Pass 29 archive; only the specified files changed.
- ZIP archive CRC checks passed.

## Not verified

- Full Android compilation was **not executed here**. This environment lacks the full Android SDK, Gradle distribution and resolved Android dependencies. The changes address the 37 logged diagnostics but could expose further errors on the next compilation.
- No Firebase staging deployment, Android emulator/physical device or Play release checks performed.

## Windows instructions

1. From the complete Pass 29 project already in your Windows folder, replace only files listed in the patch ZIP, maintaining their project-relative paths. If additional local edits were made since Pass 29, review conflicts rather than overwriting them.
2. Keep installed JDK 21, Gradle 9.6.0, AGP 9.4.1 and Kotlin 2.4.10 for this first repair.
3. Run `./gradlew.bat :app:assembleDebug --console=plain` from the project root.
4. If build passes, run `./gradlew.bat :app:installDebug` on an authorized connected test device. If build fails, capture the first new Kotlin errors for the next targeted repair.
