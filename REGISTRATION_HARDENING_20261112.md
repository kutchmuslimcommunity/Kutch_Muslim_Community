# Kutch Muslim Community 2.0 — Registration hardening (12 Nov 2026)

## Implemented in this source snapshot
- Registration no longer sets the Firebase email/password user's initial password to the registered mobile number.
- On registration review, members create and confirm a login password, using bilingual English/Gujarati labels and errors. The password is masked while typing and is never written into the `users/{uid}` profile map.
- A shared Kotlin policy validates the password again in RegistrationRepository, rejecting passwords without mixed letters/digits, fewer than 10 or more than 128 characters, containing the Member ID or mobile number, or containing control characters.
- The successful-registration message now directs users to the password they created, not their mobile number.
- Removes the misleading `incomeAssumedAbove30000ForStats` field for people declining to disclose income; `incomeDisclosureStatus=undisclosed` remains available for correct aggregation.
- Adds `MemberPasswordPolicyTest.kt` and strengthens source-level pre-release checks to explicitly flag lack of phone ownership verification.

## Tests actually executed
- Kotlin JVM standalone password-policy smoke checks: 9 cases passed.
- Existing Node backend unit tests: 24 passed.
- English/Gujarati XML parsing: passed.
- Static grep confirmed `RegistrationData` has one call site updated with password argument.

## Important incomplete release gates
1. **Phone ownership:** Registration still needs OTP-based ownership assurance coupled to a trusted backend with server-side Member ID reservation, before any public rollout.
2. **Recovery:** Final password recovery remains blocked deliberately (`ENABLE_PASSWORD_UPDATES=false`). Do not enable until staging OTP integration and negative tests pass.
3. **Firebase:** Live rules and Storage permissions not verified; App Check enforcement still off for some callables. Nothing was deployed.
4. **Build:** No Android SDK/Gradle distribution is available in this sandbox, therefore full Android compile, APK/AAB, emulator and physical-device tests have NOT been performed.
5. **Other modules:** Remaining features are not production validated. This patch is one step in hardening, not a production-ready app.

## Local test commands
At the project root on your Windows development machine:

```powershell
.\gradlew.bat :core:authentication:testDebugUnitTest :app:assembleDebug
cd functions
npm test
```

Do not run production deployment commands for this patch without staging approval.
