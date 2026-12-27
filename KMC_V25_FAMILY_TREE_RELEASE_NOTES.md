# KMC 2.0 — V25 Family Tree Canonical Spouse Identity

Date: 23 November 2026 (Asia/Kolkata)
Baseline: V24 full project, SHA-256 `5b8d892ff2432c19c8431e2fbbd504acf0021d9ee0975d44932da1bd6854847b`
Target: **existing** Kutch Muslim Community Android/Kotlin project and Firebase project `kutchmuslimcommunity-12f45` (`asia-south1`, `enterprise-recovery`).

## Scope: only the Family Tree feature

This update addresses the case where a member originally records their wife/husband by name and the spouse later registers independently. Earlier code may retain a `virtual:{ownerId}:wife` placeholder alongside the newly registered spouse, particularly when the later registration records its reciprocal spouse link only through Family Dependents.

### Changes

1. `FamilyGraph.kt`: Discover reciprocal wife/husband records from BOTH the old `husbandAadhaar`/`wifeAadhaar` fields and the V4-projected `familyDependents` list. Resolve a virtual spouse only when there is an unambiguous explicit reciprocal link AND matching registered name/gender; honor direct dependent Member ID references. Handle full-name, separate surname, and approved English/Gujarati variants. Reject gender conflicts; never merge people based only on a name.
2. `family_tree_spouse_policy.js`: Added `reconcileSpouseIds`, a privacy-filtered, read-only, response-only canonical spouse ID resolver for existing older clients as well as V25. Source census records remain untouched.
3. `family_tree.js`: Apply canonical spouse IDs to callable output and *before* spouse-parent reverse expansion, enabling downstream sibling discovery where the spouse registered later.
4. `FamilyTreeUi.kt`: Do not draw a spouse/marriage line between two people just because both are recorded parents of one child. Explicit spouse edges still draw exactly once.
5. `family_tree_policy.js`: Withhold suspended or disabled profiles from family projections, retaining the existing census-first, explicit-opt-out, privacy-limited behavior.
6. Focused Kotlin and Node regression tests expanded, and four obsolete Family Tree policy assertions updated to the current user-approved census-first/Founder/single-project contract.

## Tests performed locally (without device or live Firebase)

- Kotlin/JVM: **15/15** FamilyGraph tests passed. Used the actual Graph/Layout/BilingualText source with a lightweight local JUnit-compatible runner, **not** a Gradle Android build.
- Node.js: **23/23** focused Family Tree policy/projection/spouse tests passed.
- JavaScript syntax: `family_tree.js`, `family_tree_policy.js`, `family_tree_spouse_policy.js` checked.
- Full Android Compose build, APK installation, Firebase deployment and live real-data verification: **NOT performed** in this environment.

## Protection rules

- No registration, login, OTP, independent-UID or default-password behavior changed.
- No new project, Firebase deployment, deletion, bulk migration, schema rewrite, or real family-data insertion.
- Test data contains unrelated synthetic sample identifiers only; no user-provided dummy-family records were inserted anywhere.
- The logic does not silently merge ambiguous matching names, contradictory genders, or different canonical Member IDs. Those cases need manual correction/review in a future feature.
- The callable requires existing project gates, valid Firebase Auth, App Check, and privacy checks. Production readiness is NOT certified.

## Safe verification in the user's existing Windows workspace

1. Back up the current workspace. Compare files against this archive; do not replace newer unuploaded local changes or any runtime secret configuration.
2. Run local focused tests:

   ```powershell
   Push-Location functions
   node --test family_tree_policy.test.js family_tree_dependent_projection.test.js family_tree_spouse_expansion.test.js
   Pop-Location
   .\gradlew.bat :app:assembleDebug
   .\gradlew.bat :app:installDebug
   ```
3. Sign in to the existing member account and open Family Tree. Confirm there is exactly one wife/husband node when a named spouse registers with an unambiguous reciprocal Member-ID relationship. Force refresh; test from each spouse's account. Also verify child, parents-in-law, Gujarati display, distinct same-name relatives and no co-parent-as-marriage connector.
4. The V25 `getMyFamilyTreeV2` *backend code* is changed. Its deployment is **not** proven. Before deploying, review your backup, private Firestore rules, safe project configuration, and existing callable revision. If you authorize deployment, use only the existing project/function:

   ```powershell
   firebase functions:list --project kutchmuslimcommunity-12f45
   firebase deploy --project kutchmuslimcommunity-12f45 --only 'functions:enterprise-recovery:getMyFamilyTreeV2'
   ```

   The above deploy is an instruction for explicit review and deliberate use, **not an action performed by this package**. Do not paste private `.env` or authentication tokens into chat.

## Known remaining risks / next V26 choices

- A deployed older backend might not return the later-registered spouse in the tree; confirm backend function revision and return shape before attributing continued duplication to the client.
- Different name spelling without authoritative shared Member ID, ambiguous reciprocals, and conflicting legacy references remain intentionally unresolved; require a managed identity-correction workflow.
- General Family Tree limit (30 records/two expansion rounds), pagination, offline/realtime, detailed per-relative privacy, and production device/security verification remain future work.
- Registration reverse-prefill V23 deployment and end-to-end validation are separate and **not** changed in V25.

## Changed/new files relative to V24

```
app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyGraph.kt
app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyTreeUi.kt
app/src/test/java/com/kutchmuslim/enterprise/features/family/FamilyGraphTest.kt
functions/family_tree.js
functions/family_tree_policy.js
functions/family_tree_policy.test.js
functions/family_tree_spouse_policy.js
functions/family_tree_spouse_expansion.test.js
KMC_V25_FAMILY_TREE_RELEASE_NOTES.md (new)
```
