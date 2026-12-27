# Kutch Muslim Community 2.0 — V27 Family Tree Member-ID-Only Linking

**Date:** 24 November 2026  
**Baseline:** V26 complete source (`KMC_V26_FAMILY_TREE_DUPLICATE_SPOUSE_FULL_PROJECT_20261123.zip`).  
**Scope:** Family Tree only. Preserve the existing Kotlin project and Firebase project `kutchmuslimcommunity-12f45` in `asia-south1`; functions codebase `enterprise-recovery`.

## Contract

1. A person is identified by their **unique, exact eight-digit Member ID only**. Names, surnames, Gujarati/English transliterations, phone numbers, and Firebase UIDs never merge or discover family identities.
2. Wife/husband/father/mother fields containing valid Member IDs and Son/Daughter/etc. dependent entries containing valid Member IDs create typed relationships. Explicit reciprocal Member ID references link the same canonical graph node. A registered relative upgrades a previously reference-only node for that *same* Member ID; no additional spouse node is generated.
3. A name-only spouse or parent reference **does not create a person or relationship node**. The text remains in existing census data but is not treated as a distinct identity. This intentionally removes legacy `virtual:<owner>:wife` duplicates.
4. **Family-view child association:** if exactly one spouse is linked on both sides, and the child is linked to one parent by an explicit Member ID with no conflicting second parent, the spouse's Family Tree also displays that child. The inferred relationship is tagged in memory as `derivedChildren`/`derivedParents` and disclosed in the selected-person sheet. It does **not** claim independently verified biological parenthood, write to Firestore, or change the original family record.
5. No blind inference when a parent already lists another parent for that child, a spouse has multiple partner IDs, genders conflict, or IDs are invalid/ambiguous. Different Member IDs always mean different identities, even if names match.
6. This is **read-only** graph reconstruction. It does not edit profiles, existing Member IDs, live data, activation accounts, claims, Firestore rules or public directories.

## Implementation

- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyGraph.kt`: canonical ID-only graph, reciprocity, no name-based ghost nodes, conditional spouse child propagation, role/gender guardrails and derived link metadata.
- `app/src/main/java/com/kutchmuslim/enterprise/features/family/FamilyTreeUi.kt`: Member ID visible in relative details, with bilingual warning for spouse-inferred parent/child association.
- `app/src/test/java/com/kutchmuslim/enterprise/features/family/FamilyGraphTest.kt`: focused ID-only identity, spouse/child, duplicate prevention and blended-family tests with **synthetic IDs not taken from user example**.
- `functions/family_tree_spouse_policy.js`: canonicalization based on direct or unambiguous reciprocal Member IDs only; no name/surname/bilingual matching.
- `functions/family_tree_spouse_expansion.test.js`: source-level backend regressions for ID-only mapping and privacy.

## Local verification

- **16/16 Kotlin graph/layout regression tests passed**, using local Kotlin compiler, real production graph/layout/bilingual source and temporary JUnit-compatible test stubs. Not a full Android Gradle build.
- **56/56 Node tests passed**, including Family Tree policy/dependent/spouse plus Registration family lookup and reverse prefill tests.
- `node --check` for changed JS implementation and test files passed.
- Full ZIP contents and source delta verified during packaging.
- **Not performed:** Android SDK/Gradle APK build or installation (Android SDK unavailable here), deployment to Firebase, live member record inspection, live device confirmation. Do not report this as field-verified.

## Required steps on original Windows project

1. Back up your local project and verify the ZIP does not overwrite any newer local changes. Preserve your private `.env`, signing configuration, Firebase credentials and original UID-linked profiles.
2. Merge V27's five changed files into your **current** original project. Do not create a new Android/Firebase project.
3. Run from the existing project root:

```powershell
Push-Location .\functions
node --test family_tree_policy.test.js family_tree_dependent_projection.test.js family_tree_spouse_expansion.test.js registration_family_lookup_callable.test.js registration_family_lookup_policy.test.js registration_reverse_prefill_callable.test.js registration_reverse_prefill_policy.test.js
Pop-Location
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

4. Verify `getMyFamilyTreeV2` currently deployed revision and the *nonsecret* Family Tree feature gate; review Firestore rules and a recoverable backup of your live member data. Only after safe review and authorization, deploy the **single** changed callable:

```powershell
firebase deploy --project kutchmuslimcommunity-12f45 --only 'functions:enterprise-recovery:getMyFamilyTreeV2'
```

5. Sign in as each partner separately; open **Family Tree → Refresh** to bypass the approximately three-minute cache. Verify one node for each spouse Member ID; the child appears under both trees when the spouse/child ID edges meet the unambiguous conditions. Confirm conflicting-parent, multiple-spouse and privacy cases do not auto-attach.

## Known boundaries

- A duplicated spouse with **two genuinely different eight-digit IDs** will NOT be merged, even if names match. Inspect anonymized ID/reference paths and correct erroneous source relationships through an authorized, audited workflow; never delete live records just to hide a duplicate.
- A spouse relationship that exists **only by name** is intentionally not graphed until a valid Member ID reference exists.
- Household child association is **view-only inference**, not proof of biological/legal parentage. Real records are not amended automatically.
- Current backend graph traversal is capped (`MAX_RECORDS=30`, two rounds) and is not yet benchmarked for very large extended families or 100-million-member population. This update specifically fixes identity/relation logic, not that scaling architecture.
- Eight decimal digits encode a theoretical maximum of **100 million unique IDs** only if the entire range is usable. Long-term ID capacity should be reviewed separately before approaching that limit.
