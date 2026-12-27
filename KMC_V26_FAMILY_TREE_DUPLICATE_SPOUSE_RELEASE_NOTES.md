# KMC 2.0 — V26 Family Tree Reciprocal Spouse Identity Patch

Date: 23 November 2026 (Asia/Kolkata)  
Baseline: **V25** full project `KMC_V25_FAMILY_TREE_FULL_PROJECT_20261123.zip`  
Destination: original Android Kotlin/Compose project; Firebase **kutchmuslimcommunity-12f45**, **asia-south1**, codebase **enterprise-recovery** only.

## Confirmed source issue and scope

V25 can display a registered spouse together with an older virtual wife/husband placeholder if their names differ slightly, surname changes, or an approved bilingual name is stored in a different schema. V25 requires name/surname agreement even after an explicit reciprocal Member-ID spouse link has been found. The source patch applies the same conservative remedy in Kotlin and Node so it works with compatible older callable responses and the updated callable.

### Repairs

1. Identify an unambiguous candidate **only when a reciprocal eight-digit Member ID link** exists (`husbandAadhaar`, `wifeAadhaar` or a matching `familyDependents` relationship).
2. Compare given names using stored EN/GU variants (nested V2 and flattened V4). Accept exact matching or a **single missing/extra internal character** in a name of at least six characters, provided its first/last two characters agree. Names alone, gender-contradictory candidates, multiple reciprocal candidates, and substitutions are **not automatically merged**.
3. A surname difference or old full-name-in-given-name field does not block a compatible unique reciprocal match. This matters when a surname changes between registrations.
4. Reconcile the old placeholder to a canonical, registered Member ID **only in graph output**, preserving all original census records, relationships, account UIDs, and third-party visibility limits. No bulk migration and no automatic deletion.
5. Include permissible spouse surname and bilingual name variants in the privacy-filtered Family Tree projection; no phone, exact DOB, personal documents or private profile data added.
6. Add direct regressions for late registration, dependent-only references, minor typo, name/full name, changed surname, bilingual name, privacy and ambiguous mismatches.

### Source inspection performed

- Registration UI/mapper -> census V2 shadow / V4 storage -> reverse family lookups -> `getMyFamilyTreeV2` Family Tree projection/reconciliation -> `FamilyGraph` -> chart layout -> in-memory cache/forced refresh.
- The renderer draws nodes by distinct graph IDs; the duplicate is an identity/reference matching case, not simply a duplicated Compose drawing call.
- Server and Android code both must be updated for consistent production behavior. Updating a ZIP alone does not change the installed APK or deployed Firebase callable.

### Tests performed here

- **21/21** JVM Kotlin FamilyGraph tests pass with locally compiled production Graph/Layout/BilingualText source and lightweight JUnit-compatible stubs, **not a Gradle Android build**.
- **61/61** Node tests pass: Family Tree policy/projection/spouse plus Registration reverse-prefill/family lookup.
- JS syntax checks passed for all 3 Family Tree JS implementation files.
- ZIP structural integrity, baseline retention, source delta checks to be verified during packaging.
- **NOT verified**: full Android build/install, current app/device Family Tree, actual live census record shapes, Firebase deployment/revision, privacy rules in live Firebase. Do **NOT** claim real Salmama case fixed on device yet.

### Important limits / conflict safety

- If the old wife placeholder and new registered wife have **different Member IDs recorded as authoritative**, completely different given names, missing reciprocal references, or multiple plausible reciprocal candidates, no automatic identity merge is safe. These require a narrowly scoped relationship correction/review workflow after inspecting sanitized relationship metadata. Never modify live member data to hide a drawing duplicate.
- Unverified third-party relationship claims are still not verified identities, even when two matching references are displayed as one.
- This patch does not change shared-mobile V24 auth, required mobile-based initial password, Registration, Jobs, Home, or any other feature.

### Safe deployment and verification — original Windows project ONLY

1. Preserve a backup of your *current* Windows project and compare this V26 source against any newer local edits; do not overwrite `.env`, local signing settings, Firebase service-account files, or app configuration secrets. Do not replace the Firebase project.
2. In the existing project root, run:

```powershell
Push-Location .\functions
node --test family_tree_policy.test.js family_tree_dependent_projection.test.js family_tree_spouse_expansion.test.js registration_reverse_prefill_policy.test.js registration_reverse_prefill_callable.test.js registration_family_lookup_policy.test.js registration_family_lookup_callable.test.js
Pop-Location
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

3. Review the live Firestore security rules and have a recoverable backup; confirm the existing `getMyFamilyTreeV2` callable and relevant **non-secret** feature gates. Do not post secrets or member data. Once reviewed and authorized, deploy **only** the affected callable to the same Firebase project:

```powershell
firebase functions:list --project kutchmuslimcommunity-12f45
firebase deploy --project kutchmuslimcommunity-12f45 --only 'functions:enterprise-recovery:getMyFamilyTreeV2'
```

4. On the Android app, sign in, open Family Tree and select **Refresh** (bypasses approximately 3-minute in-memory cache). Verify exactly one spouse in both accounts and that links to parents/children remain. Test a different same-name member separately.
5. If duplicate persists, do not delete records. Check **anonymized** relation information for the two displayed nodes: whether each ID is virtual vs registered; whether the older `wifeAadhaar` refers to the exact registered Member ID; whether a `familyDependents` entry contains a conflicting ID; whether the reciprocal `husbandAadhaar` is present; and whether the registered candidate appears in the callable records. No actual names, Aadhaar, passwords, DOB, phone or UIDs need to be shared.

### Changed files (relative to existing project)
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyGraph.kt`
- `app/src/test/java/com/kutchmuslim/enterprise/features/family/FamilyGraphTest.kt`
- `functions/family_tree_policy.js`
- `functions/family_tree_spouse_policy.js`
- `functions/family_tree_spouse_expansion.test.js`
