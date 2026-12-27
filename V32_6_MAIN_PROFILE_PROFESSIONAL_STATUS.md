# V32.6 — Main Profile professional field saving

Baseline: V32.5 supplied full-project archive. No changes to UI, navigation, Family Tree, registration, authentication, specialized profiles, Firebase configuration or feature gates. No live member data read or written.

## Implemented
- Existing saveMyProfileV2 production path accepts explicit built-in education, islamicQualification and occupation edits only after server validation of existing dropdown IDs, age and applicable gender conditions. Uses existing verified member ownership and revision protections. DOB and gender must agree across the three canonical records.
- Atomic updates to users/{uid}, enterpriseCensusMembersV2/{memberId} and enterpriseCensusMembersV4/{memberId}. Unchanged fields and identity are preserved. Education/occupation edits require the existing discovery gate; projection is asynchronous and its actual deployment/delivery is not verified.
- Custom catalog metadata in any canonical record blocks replacement of the corresponding field. Arbitrary text and Other are intentionally not enabled; custom catalog edits need a later verified workflow. No custom option is erased.
- Android save logic validates explicit changed selections against existing dropdown choices and prevents age-derived professional values from silently overwriting untouched historical values. Existing UI remains unchanged. Existing restrictions on other field groups remain.

## Verification
- Node 22.16.0: full suite 673/673 PASS, focused suite 97/97 PASS (subset of full suite); 7 new backend tests. Pure policies and mocked Firestore/Auth, not emulator/live Firebase.
- npm run check and new policy syntax check PASS.
- Android compilation, Kotlin SDK wiring and device testing NOT RUN in this environment (no Android SDK configured). Prior V32.5 Android build remained blocked.
- No deploy, feature gate activation or migration. Live deployment and security prerequisites from V32.1/V32.5 remain outstanding. Updated callable needs controlled deployment after review. This is not a production release.

## Next
Personal demographic field validation and sync (separate verified workflows for identity, mobile, DOB, family relations). Do not reopen Family Tree. Custom catalog edits and asynchronous directory verification remain pending.
