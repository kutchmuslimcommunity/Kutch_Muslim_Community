# Step 9 — Isolated staging security rules (NOT DEPLOYED)

## Source
This step starts from the actual `KMC_Step8_Census_First_OTP_SOURCE_20261112.zip` as uploaded. Existing production `firebase.json`, Firebase project configuration, database contents, functions, Kotlin UI and authentication flow are unchanged.

## Added files
- `firebase.staging.json`: **separate** local rules/emulator configuration; no functions deployment entry.
- `security/staging/firestore.rules`: whole-file, version 2, deny-by-default staging Firestore policy.
- `security/staging/storage.rules`: whole-file, version 2, deny-by-default Storage policy.
- `security/staging/tests/{firestore.rules.test.cjs,storage.rules.test.cjs}`: emulator allow/deny scenarios.
- `security/staging/tests/offline.guard.test.cjs`: small offline source checks. Not a rules compiler.
- `security/staging/tests/package.json`: isolated dev-only test dependencies and scripts.

## Threats covered by staging policy
- An Auth phone UID before approved census activation is forbidden from directly accessing any users document and Storage member media.
- An activated member may read only their own private profile and specialized records; user collection queries and cross-member reads are forbidden.
- Client writes to activation state, identity, UID, role, admin authority, or account phone number are denied. Self changes are limited to `bio`, `profilePhotoUrl` and `updatedAt`; other fields including discovery consent require audited server-mediated profile editing.
- Census intake, approved census registry, Member ID claims, reviewer audits, activation audits, rate-limit tables, recovery state, statistics index/rollups, and specialized public projections are Admin-SDK-only.
- Approved news may be read by verified members only, with server-verifiable query filtering. No direct client approval or publication writes.
- Feedback tickets must be owner-scoped. Client-created tickets cannot carry replies, forge a Member ID, choose unauthorized escalation or set arbitrary statuses.
- Member profile photo, private matrimonial photos and CV files are owner-scoped, with MIME/size constraints. Census-intake images have no client access.
- Everything else is **closed** until separate review. These are not drop-in complete production rules.

## Important compatibility implications
- Existing Registration dependent lookup, Family Tree, blood/doctor directory, Members, and Publish flows still query `users` directly. These will be **denied** by the secure staging rules; each requires a privacy-reviewed public member projection or backend callable before production.
- `KmcUpdatesScreen.kt` must add `whereEqualTo("status", "Approved")` before its query can succeed; the Home repository already does this.
- Profile full-save updates include fields not permitted by the staging self-edit allowlist. Move sensitive profile edits to server-validated operations or revise allowlists after field-by-field audit.
- Existing published jobs, Masjid/Madresa, feedback approval workflows and many other screens require collection-specific rules. They remain closed; do not add broad `allow read: if request.auth != null`.
- A shared mobile number can activate at most one Firebase Phone Auth UID without a separate guardian/linked-member access design.
- A member's **mobile number as a long-lived password remains predictable** despite one-time SMS activation. These rules cannot prevent someone who learns that password from logging in later. Add credential-abuse protections and a safer optional login method before public release.

## Run on Windows (isolated, local only)
1. Install JDK **21+**, Node.js 22, Firebase CLI dependencies; point `JAVA_HOME` to JDK 21+ for latest Firestore emulator.
2. In the project root, `cd security\staging\tests`.
3. `npm install`
4. `npm run test:offline` (static source checks only).
5. `npm run test:emulator` (Firestore and Storage Emulator Suite; real rule evaluations).
6. Observe all test cases and resolve any failing/unsupported rule syntax. Never mistake source checks for emulator testing.

The test runner uses the fictitious **demo-** emulator projects, not `kutchmuslimcommunity-12f45`.

## Staging deployment gate
**Do not deploy this staging policy to the existing live Firebase project.** Once the emulator tests actually pass, inspect the *current deployed* rules of an isolated staging Firebase project and perform an authorized staging-only deployment using the explicit staging project ID. A generic `firebase deploy --only firestore,storage` in the production workspace is NOT a safe deployment process.

Firebase Admin SDK/Cloud Functions bypass Security Rules. Server-side authorization, IAM and App Check require separate tests and do not become safe merely from these rules.

## Execution record in the current container
- Offline Node source tests: see accompanying verification output.
- Firebase Emulator Suite and Android Gradle builds unavailable here because npm registry and Gradle distribution network access are unavailable. No verified emulator rule evaluation, live Firebase integration, SMS send, physical device test, or Google Play build.

## Next engineering work
1. Run actual emulator tests in a connected Windows/CI environment; fix any syntax and policy issues.
2. Replace private `users` queries with narrow server-owned member-directory/search projections.
3. Reconcile existing Member IDs and verify staging census approval and OTP activation flows.
4. Revisit stored activation flags/custom claims and Firebase email-password account exposure; protect predictable default passwords.
