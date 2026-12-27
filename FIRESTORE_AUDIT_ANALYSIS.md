# KMC Family Tree Firestore audit: report-backed findings

Source: uploaded `FamilyTreeFirestoreAudit.zip` (generated 10 Dec 2026 19:20 IST).
Project (read-only observation): `kutchmuslimcommunity-12f45`. The scan is limited to 30 supplied IDs and three collection/lookup patterns. It is not an exhaustive Firestore inventory.

## Found documents

| Member ID | Name | Father ID | Mother ID | Spouse ID | Account status |
|---|---|---|---|---|---|
| `12345678` | Amirsha Saiyad | `11111111` | `22222222` | `24242424` | active |
| `24242424` | Salmama Saiyad | `14141414` | `15151515` | `12345678` | active |
| `33333333` | Ali Asgar Saiyad | `11111111` | `22222222` | `19191919` | censusOnly |
| `70707070` | Muhammad Saiyad | `12345678` | `24242424` | `—` | censusOnly |

## Verified facts
- `12345678` and `33333333` each record father `11111111` and mother `22222222`; they are documented siblings even though the two parent records were not found.
- `12345678` and `24242424` have reciprocal wife/husband Member IDs.
- `70707070` records father `12345678` and mother `24242424`.
- `24242424` records father `14141414` and mother `15151515`, but those parent documents were not found.
- `33333333` records wife `19191919`, but the spouse document was not found.
- The four source records reported no privacy-denial flags; two are `censusOnly`, which does not itself disqualify them from the Family Tree.

## Limitations and interpretation
- 26 IDs were not found by the audit queries. This does NOT establish the absence of all underlying family-reference data.
- The 54 reported anomalies are **26 missing-source records + 28 missing users projections**, not 54 proven graph defects.
- The audit omitted fields such as `fatherName`, `motherName`, `dependentGivenNamesById` and `dependentSurnamesById`, so whether fallback names are present remains unconfirmed.
- Only 3 of 29 assertions had bilateral/sufficient records; direct parent fields themselves remain factual even if the parent document is absent.
- No Firestore write is included in this package. Never turn missing family references into full registered members automatically.

## Source changes in this ZIP
- Drawing now uses **pink** for direct spouses and the **visual pair** of two independently documented parents; **black** for all parent–child paths and sibling connectors. No blue relationship lines.
- A documented two-parent child route shares the midpoint pink anchor and black sibling bus, even if a separate spouse ID was not saved. This is a visual pair, not a fabricated marital record.
- Explicitly unconfirmed spouse-derived parent edges are hidden from the drawn chart, without changing the existing relatives/household graph or server records.
- Known parent/spouse given names and surnames attached to the same Member ID are used for otherwise unnamed placeholders; registered member names take precedence.
- Parent visual pairs are kept side by side where unambiguous; moving pink-and-white arrows retain the original 1200 ms animation.
- The legacy unused chart stops drawing blue parent links.

## Validation performed here
- Kotlin CLI independent model/geometry + name fixtures passed.
- 28 existing and updated Kotlin JVM-style tests passed under a lightweight JUnit-compatible local harness (not Android Gradle).
- 30-member relationship-layout synthetic scenario passed (not verified against missing live Firestore records).
- Full Android Compose compilation and physical-device run still require the installer on the Windows project; this ZIP includes an automated runner.
- If any of the 7 source files differs from the exact verified prior version or this patch version, installer stops before changing source.
