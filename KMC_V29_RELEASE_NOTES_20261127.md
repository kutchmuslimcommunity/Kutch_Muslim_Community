# KMC 2.0 V29 — Continuation Checkpoint Release Notes

**Date:** 27 November 2026

## Version definition

**V29 is DOCUMENTATION-ONLY.** It packages the exact application source already present in the V28.1 full-project ZIP and adds:

- `KMC_V29_CONTINUATION_HANDOFF_20261127.md` — complete application handoff and module-by-module status.
- `KMC_V29_RELEASE_NOTES_20261127.md` — these version/verification notes.
- `KMC_V29_NEW_CHAT_STARTER_20261127.txt` — compact prompt for the next feature conversation.

No Kotlin, Compose, Firebase/Node.js source, Gradle dependencies, Firestore rules, Firebase project settings, UID records or live cloud data were modified to create V29. The existing app remains at **V28.1 code level**. V29 is a convenient handoff/recovery package, **not** a new APK or deployed release.

## Family Tree incident closure (user-confirmed)

The apparent duplicate wife was ultimately caused by an **incorrect eight-digit Wife/dependent Member ID** in a source member's V2/V4/profile/dependent references, not by two nodes for the same canonical Member ID. The correct spouse was independently registered and linked reciprocally. After a read-only diagnosis and a targeted correction (with pre-change backup/safety checks), the user stated that **the Family Tree works now** and explicitly requested to stop Family Tree work. Respect that request.

This live correction was performed on the user's Firebase data and is **not copied into source archives**. Do not run the repair script again or modify other records because it worked once.

## Evidence and remaining limits

- V28 Android `:app:installDebug`: **user-provided BUILD SUCCESSFUL / Installed on 1 device**.
- V28 first function deploy: **failed** due to undefined `spouseParentIds` export during source analysis.
- V28.1 hotfix: removed the invalid export; local 33/33 focused tests reported passed; final live deploy revision **not independently verified in chat**.
- Specific duplicate wife corrected: **user-reported live success** after data correction.
- Full application build/readiness: **not re-tested or certified for V29**.

## Important use instructions

1. This archive is based on the latest assistant-visible **V28.1 full ZIP**, not a fresh sync of the PC. Compare local files before replacing any part of the Windows workspace.
2. **Do not reinstall the Android app or deploy Firebase just to adopt this V29 documentation checkpoint.**
3. If the next feature is to be implemented, start from the newer of the local working source and V28.1 baseline, preserving the source and UID/data state.
4. Never treat historical handoffs inside the project as current state when they disagree with the attached V29 handoff or newer user-confirmed evidence.
5. No illustrative family examples, repair backup JSON, personal data, `.env` secrets or production service-account files were added to this package.

See `KMC_V29_CONTINUATION_HANDOFF_20261127.md` for full product rules, statuses, file map, deployment caution, and the next-chat starter.
