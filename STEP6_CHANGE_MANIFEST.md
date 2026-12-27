# KMC Native — Phase 1 Step 6 / Existing-UID First Login Activation

## Source changes (full replacement paths)
- `app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcLoginScreen.kt`: routes unactivated sign-ins to first-login OTP dialog.
- `app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcFirstLoginOtpDialog.kt`: new bilingual OTP dialog and SMS resend.
- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/KmcRegistrationScreen.kt`: removes custom password requirement; informs registrant of mobile-number default and first-login OTP.
- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/RegistrationFormAndValidation.kt`: removes unused registration password state.
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt`: narrow server status check with `ActivationRequired` state, blocks unactivated Home.
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberPhoneActivation.kt`: links verified phone credential to existing Firebase UID then requests server activation.
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt`: initial password is registered mobile, new member status pendingActivation, atomic native claims write.
- `functions/index.js`: exports versioned status and activation callables.
- `functions/member_activation.js`: callable validates Firebase phone/identity/duplicates, atomically activates.
- `functions/member_activation_policy.js` / `.test.js`: pure activation authorization and tests.
- `functions/member_sign_in_status.js`: narrow server sign-in status callable.
- `functions/member_sign_in_policy.js` / `.test.js`: phone-linked sign-in status policy and tests.
- `functions/audit_member_id_claims_v2.js`: read-only staging legacy inventory.
- `functions/package.json`: registers tests/checks.
- `STEP6_SECURITY_GATES.md`: staging, data migration, Firestore/Storage rule, and release blockers.

## Verification evidence
- JavaScript check: passed (`npm --prefix functions run check`).
- Backend tests: **46 passed** (`npm --prefix functions test`).
- Attempted `./gradlew :app:compileDebugKotlin --offline`: **failed before compilation** because Gradle 9.6 distribution was unavailable locally and `services.gradle.org` could not be resolved.
- Staging Firebase deployment, rules emulator, physical-device SMS and Google Play build: **not performed**.

## Deployment warning
**STAGING SOURCE ONLY. DO NOT COPY TO YOUR CURRENT LIVE APP OR DEPLOY TO PRODUCTION AS-IS.**
Both new callables fail closed unless `KMC_ENABLE_MEMBER_ACTIVATION_V2=true` is explicitly set in a prepared staging environment. Applying only the Kotlin files would make Login depend on unavailable functions. Old Firestore/Storage rules have not been certified against the new preactivation model. Registration still creates an Auth account with a predictable initial password. Full release requires a server-owned census intake that does not create Firebase Auth users for non-active people, rule hardening, migration, real-device tests and signed build verification.
