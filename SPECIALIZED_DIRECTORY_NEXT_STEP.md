# Specialized directory — next integration step (10 Nov 2026)

## Scope
This update adds **Career profile discovery** and **Matrimonial profile discovery** accessible from the corresponding Profile > Specialized tab. It does **not** change the Home design, Login, or Registration.

### Android
- Adds `features/directory/SpecializedDirectoryRepository.kt` for paginated Callable Functions results.
- Adds `features/directory/KmcSpecializedDirectoryScreen.kt` with consistent Profile colors, Gujarati/English, 3D-style emojis, basic local search and groom/bride chips.
- Adds `KmcRoutes.SpecializedDirectory` and the navigation entry.
- Adds a compact `Browse ... Profiles` action to Career/Matrimonial only when Profile is not in Edit mode.
- Does not use direct client-side reads of private `users` or `specializedProfiles` documents for directory discovery.

### Backend
- Adds two Firestore triggers to project owner records into `enterprise_specialized_directory/{career|matrimonial}_{uid}`.
- Adds authenticated Callable `listEnterpriseSpecializedProfiles` in `asia-south1`.
- Projection is allowlisted and revokes entries if users revoke opt-in, hide the profile, become ineligible or are suspended/deleted.
- No private CV, phone, date of birth, income, work history, children's details, photo paths, professional evidence or self-reported verification are included.
- No existing Cloud Function or collection is overwritten. Existing Flutter directory remains separate until an intentional migration.

## Security and deployment prerequisites
1. **Before backend deployment**, inspect your *currently deployed* Firestore and Storage rules. The new project ZIP does not know those rules. In your existing Firestore rules, add inside `match /databases/{database}/documents`:

```
match /enterprise_specialized_directory/{id} {
  allow read, write: if false;
}
```

This prevents direct client access; only Cloud Functions Admin SDK reads/writes these projections. **Merge into your deployed rules; do not replace the complete rules file.** If an earlier broad wildcard allows reads, review that rule too; matching rules are ORed.

2. Test the new Cloud Functions in a staging Firebase project first. Deploying functions from this folder updates the `enterprise-recovery` codebase: review all exports, not just the new ones.
3. `enforceAppCheck` is disabled for the new callable because the current Android project does not install an App Check provider. Configure App Check before production.
4. **Existing published specialized profiles require backfill**, or a fresh write to the member or specialized document after deployment, before they appear. The triggers only process new writes.
5. Review production Firestore permission rules for owner-only reads/writes to the private profile documents and Storage rules for CV/photos; this update does not change them.
6. Matrimonial images remain private. The directory currently displays no photographs (even with consent) until an authorized, short-lived media access service is added. Existing in-profile images and CV handling are unchanged.
7. This is a **member profile discovery** page, not the separate Jobs vacancy-posting directory or direct applicant messaging workflow.

## Verification completed here
- Node.js syntax check on new backend files and updated index.
- Six Node.js projection privacy/eligibility tests passed (`cd functions; npm test`).
- ZIP integrity and source linking checked.
- **Android Gradle build, Firebase deployment, and device testing have NOT been completed** in this environment; the Gradle distribution/Android SDK are unavailable.

## Windows checks
```
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

After setting rules/functions on staging: sign in, open Profile > Specialized > Career/Matrimonial > Browse, verify pagination, filters and that unpublished / revoked consent profiles disappear. Do not publish personal data until the permissions and backend have been reviewed.
