# KMC 2.0 — Continuation Handoff, App-Wide Rules Pass 26

**Baseline:** Community Population Pass 25 full source ZIP. **New output:** App-Wide Rules Pass 26 complete source.

The user asked for a full app source-wide check and for logical rules such as deceased-member exclusion to be consistent across pages, buttons, forms, backend and results. This pass audited feature Kotlin files, Node backend modules, security rule definitions and source-contract tests and fixed the confirmed cross-feature lifecycle and stale-Auth gaps. Read `KMC_APP_WIDE_RULES_AUDIT_PASS26_REPORT.md` for exact changes, areas covered and limitations. Preserve original approved UI and all Safety requirements. Family Tree historical records must remain available according to consent; deceased people are excluded from Community Population and active authority. No production Firebase changes.

**Verification:** 506 backend tests; 31 security offline checks; 204 source/tool contracts; 48/48 local callables; UI separation checks passed. Android build **not compiled** (services.gradle.org unavailable), staging Rules Emulator **not executed**, 10 bilingual areas remain incomplete. New Firestore/Storage staging rules must undergo real Rules Emulator tests, then authorized staging integration. Do not claim production readiness.

**Immediate gates:** Windows Gradle/Android build logs, isolated Firebase staging and Emulator policy tests (including deceased prior-token direct reads/writes), then device-by-device controls/forms/flows; continue original module checklist. Loan/Donations are still deferred.
