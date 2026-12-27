# KMC V40 — Emergency Design 10 (Signature Premium Directory)

Baseline: KMC_V39_EMERGENCY_COMPLETE_PROJECT.zip. Existing project `kutchmuslimcommunity-12f45`, region `asia-south1`, codebase `enterprise-recovery` preserved. No deployment or live data changes.

## UI-only changes
- Blue navigation and purple connected tabs, white statistics card with two large live loaded-count values and colored accent rules. Rules are decorative, not fictitious percentage progress. Existing pagination/count caveat and 112 helpline retained.
- Always-visible blood group and Taluka dropdowns, all eight groups plus All, bilingual catalog labels, staged Apply and Reset, refresh beside the directory heading (preserves V39 photo refresh). Narrow screens and larger font settings stack selectors.
- Signature white donor card, blue left accent, portrait, dark name/age/gender, city/village and Taluka on separate lines, large red double-layer blood drop with ABO/Rh group, shaded mobile panel and green Call button. Narrow screens/large font settings use a stacked card. Missing photo placeholder and unavailable contact behavior retained.
- No changes to existing donor/ambulance repositories, photo transport/cache/authorization, eligibility, consent, live contacts, call action, pagination, error handling, Ambulance booking UI, Jobs, Matrimonial, Family Tree or Firebase functions/rules/configuration.

## Changed Kotlin files (only two)
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/EmergencyShellUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodUi.kt`

## Apply
Back up existing project. Merge these two files from ZIP into existing project (or merge the complete V40 archive if V39 is the exact current baseline). From project root in PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

No new Firebase deployment for V40. If the V39 backend changes were never deployed, follow the included V39 handoff before testing its functionality; do not deploy unrelated functions for V40.

## Verification
Both modified files passed Kotlin PSI syntax parsing (not full Kotlin/Compose type checking). Archive comparison and CRC integrity checked. Android SDK and build dependencies are unavailable here, so actual Android compilation, device rendering and end-to-end behavior have not been verified. V39 backend files are identical; the V39 test result is historical, not a new V40 run. On device check both tabs, all blood groups including AB-, long Gujarati names, large font settings, dropdown Apply/Reset, refresh, load more, missing photo/number, donor Call and 112, and ambulance booking. No claim of measured speed improvements.
