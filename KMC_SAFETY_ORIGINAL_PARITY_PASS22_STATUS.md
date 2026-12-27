# Kutch Muslim Community 2.0 — Safety Original Requirements Parity Pass 22

Date: 14 November 2026. Baseline: KMC Safety Advanced Pass 21 complete source.

## Scope lock

Only the native Android Safety module, its Firebase functions/rules, its necessary Android manifest/Gradle dependency declarations, and Safety tests were changed. All other approved module screens remain unchanged. No production Firebase changes or deployment occurred.

## Original requirement vs verified current source

| Original Safety requirement | Result in Pass 22 | Remaining limitations |
|---|---|---|
| Add member by eight-digit Member ID; confirmation; approve/decline | Source added/enhanced | Independent Firebase staging/device tests remain |
| Standard, Child, Elderly, Emergency modes | Four original mode labels and payloads supported | Role-specific guardian/student restrictions require separate legally reviewed policy; no covert or non-revocable tracking introduced |
| People I Track / People Tracking Me | Original separate lists; People Tracking Me strictly view-only | Approval inbox and privacy/withdrawal controls are deliberately outside that list |
| Snapchat-style live Family Map | Google Maps Compose markers, consent-aware position lookups and 20-second foreground polling | Restricted Maps API key required; no real-time stream or device UI verification |
| Member Details: Timeline, Places, Analytics, Geofence | Four-tab view-only member-details UI added | Restricted to active, consented session; no access to prior private sessions |
| Google-style timeline/map playback | Line route, playback slider, entry/departure/duration view | No full calendar/day wheel navigation or historic map playback beyond current active session; only 24-hour retention |
| Places visited / duration | Automatic stops plus named saved-place arrivals/departures | No verified reverse-geocoded place naming or offline timeline completeness |
| Distance, speed, moving/stopped durations | Existing server-owned trip analytics exposed in member details, speed in GPS updates | Walking/car/bus/train detection and reliable mode inference not implemented |
| Geofences 10–1000m, map/my/member selection, edit/delete | Android OS geofence opt-in; saved-place editor, name, address, radius, entry/exit monitoring | No confirmed on-device accuracy or timely watcher FCM event delivery |
| Low battery/overspeed alerts | Existing low-battery and speed/event notifications preserved | Late-night, route-deviation, offline, unknown-location intelligent alerts not complete |
| SOS with available location and acknowledgements | Dedicated confirmation, fresh cached/last known GPS, safe server-projection, approved-watcher acknowledgement and generic opt-in FCM attempts | FCM acceptance is not delivery; SMS or emergency dispatch are NOT implemented |
| Background sharing | Explicit timed 15–120 minute foreground service; persistent Stop action; optional OS geofencing permission | Device restrictions, battery optimizations, offline caching and app lifecycle require physical tests |
| English/Gujarati UI | New Safety screens and mode labels localized in source | Device visual QA and complete string audits still needed |
| Firebase privacy rules, approval, revocation | New callables are App Check enforced, staging-only; server checks ownership, current consent, session and time bounds | Firebase Emulator/staging integration tests and production-readiness audit not performed |

## Verification performed

- Node backend tests: **477 passed / 0 failed** (`verification/safety-original-parity-v22/backend_tests.log`).
- Offline staging security checks: **31 passed / 0 failed** (`security_tests.log`).
- Targeted Safety source contracts: **23 passed / 0 failed** (`safety_source_contracts.log`).
- Kotlin/Firebase callable declarations: **46/46 matched locally** (`callable_check.log`).
- UI architecture separation: source checks passed (`ui_sep.log`).
- Bilingual coverage check ran successfully, but its ledger still marks Safety pending real verification (`bilingual_check.log`).
- Standalone kotlinc scan with missing Android/Compose/Firebase classpath did not show parser-level 'expecting' errors. **This is not compilation** and produced unresolved dependencies (`kotlinc_without_android_deps.log`).
- Full Android build attempt failed **before compilation** because Gradle 9.6 wrapper download could not resolve `services.gradle.org` (`android_build_attempt.log`).

## Non-negotiable release gates / known gaps

1. Run `:app:assembleDebug` / `:app:testDebugUnitTest` and signed bundle on the user's Windows JDK, Android SDK and local Gradle 9.6; fix actual Kotlin errors.
2. Enable Maps Compose with a Google Maps API key restricted by Android package/signing certificate, stored outside committed source (`KMC_MAPS_API_KEY`).
3. Deploy safely to a separate authorized Firebase staging project with App Check, required Functions, rules, indexes, TTL and permitted test accounts; run emulator and concurrent consent-revocation tests.
4. Test real GPS/map/background location and geofences on budget Android and modern Android devices, including offline, weak GPS, Android 14+ foreground limits, force-stop, power saver and notification-denial cases.
5. Complete missing original features: date-based multi-day trip history, more automatic place recognition, accurate transport modes, unusual route, nighttime/offline/unknown-place alerts, SOS delivery/acknowledgement observability and safe offline sync.
6. Preserve member privacy: explicit revocable consent and visible location service. Child/student guardian-mode exceptions need product/legal policy, verification and safeguards; do not remove a person's right to stop sharing by silently enforcing a privileged tracker.

**Release status: NOT PRODUCTION READY.** No verified live Android use, real delivery, Firebase Emulator or staged integration completed. Source work is not a claim of end-to-end functionality.
