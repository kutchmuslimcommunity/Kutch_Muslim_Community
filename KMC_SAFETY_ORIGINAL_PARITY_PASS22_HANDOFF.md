# KMC 2.0 — Safety Requirements Pass 22 Handoff

**Date:** 2026-11-14. **Current complete baseline:** `KMC_SAFETY_ORIGINAL_PARITY_PASS22_COMPLETE_SOURCE_20261114.zip` (not earlier patch archives).

## Original product constraints

The original documentation `Entire_App_Explained_Updated_2026(1).docx` and the audited Nov 2026 source outline: Member ID invitation, four Standard/Child/Elderly/Emergency tracking modes, separate People I Track and strictly view-only People Tracking Me, Family Map, Member Details with Timeline/Places/Analytics/Geofence, manual safe places with map pick/radius 10–1,000m, alerts, settings, and confirmed SOS with optional GPS. Do not alter the approved other pages. Avoid covert or automatically restarting tracking. Native Kotlin + Compose and Firebase in `asia-south1`.

## Pass 22 scoped changes

- New `SafetyFamilyMapUi.kt`, `SafetyMemberDetailsUi.kt`, `SafetyPlacesUi.kt`, `SafetyGeofenceManager.kt`, `SafetyGeofenceReceiver.kt`.
- Revised `SafetyUi.kt`, `SafetyLocationUi.kt`, `KmcSafetyScreen.kt`, `SafetyLocationService.kt`, `SafetyRepository.kt` and `SafetyLocationRepository.kt`.
- Revised backend `functions/safety.js`, `safety_policy.js`, `safety_location.js`, `safety_location_policy.js`, `safety_trip_policy.js`, `index.js` and tests.
- Revised staging-only privacy rules and native manifest/build Gradle dependencies; no deployment.
- Added source contract `tools/safety_original_spec_pass22.test.cjs` and updated preexisting contracts for newly authorized active-session journey sharing and opt-in OS geofence access.
- Protected People Tracking Me view-only, separate approvals and privacy management, allowed original 4 tracking mode keys; added SOS confirmation and acknowledgement.
- Protected journey viewer: current active session and approved time only; rejects revoked access.
- Fixed duplicate code and a hot polling loop during source review, protected foreground OFF lifecycle.

## Exact verified results

`npm --prefix functions test`: 477 tests passed. `npm --prefix security/staging/tests run test:offline`: 31 passed. `node --test tools/safety_location_contract.test.cjs tools/safety_trip_completion_contract.test.cjs tools/safety_original_spec_pass22.test.cjs`: 23 passed. 46 Kotlin Firebase callable names match local exports. **Full Android compilation still impossible here**: wrapper fetch fails with `UnknownHostException: services.gradle.org`.

## Next tasks (only Safety until user authorizes anything else)

1. Run Windows local Gradle build, fix compile failures from actual compiler log.
2. Firebase Emulator and isolated staging test all callables, database rules, current-session journey access, approvals and revocations, geo transitions and SOS acknowledgment concurrency.
3. Run physical Android tests for background GPS, maps, 10–1,000m geofences, safety notifications, battery use, old data removal and emergency flows.
4. Fill remaining original alerts and travel history features; audit i18n and approximate mode privacy.
5. Repackage full source, patch, exact file content and handoff. Do not deploy to live project `kutchmuslimcommunity-12f45` without explicit authorization.

`KMC_MAPS_API_KEY` must be configured privately in `gradle.properties` for restricted Google Maps Android SDK use; no API key is stored in ZIP.

**Not production ready.** Complete source does not equal a working tested device build.
