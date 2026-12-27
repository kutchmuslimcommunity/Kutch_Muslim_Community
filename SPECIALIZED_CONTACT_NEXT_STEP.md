# Specialized Milestone: Consent-controlled contact requests and private matrimonial photos

Date: 10 Nov 2026. Base: `Kutch_Muslim_Community_Specialized_Directory_Next_20261110`.

## User-facing functionality
- Browse Career or Matrimonial profiles -> **Request contact**.
- **Contact requests** -> Received / Sent, status, withdraw, approve, decline, revoke.
- Approval is a separate explicit action, with a warning that it shares the profile owner's registered mobile number with the requesting member.
- The phone number is never placed in the public directory. The callable returns it only to the approved requester, while the owner's specialized profile remains eligible and accepting contacts.
- For approved matrimonial contact requests, **View approved photos** obtains short-lived (5 minute) Storage signed read URLs for the primary photo (if separately opted in) and up to 3 additional private photos. Consent must still be Yes, the matrimonial profile published, and both accounts active and adult.
- Existing CV upload, matrimonial photo upload, Specialized tabs, personal/family/professional Profile, login, and registration remain intact.
- Bilingual English/ગુજરાતી text and existing blue/white Profile style.

## Security / architecture
- Server-only collection: `enterprise_contact_requests/{deterministicHash}`. Do not permit clients to read/write it directly.
- Server-only rate limits: `enterprise_contact_request_limits/{uid_day}`. Daily cap 10 new requests per user, minimum 14-day pause after decline/revoke/withdraw before a new request to that same person. Previously pending/approved requests are idempotent.
- Account validity, age, member opt-in, publication status, contact-privacy choice and member verification (for Verified Members mode) are checked server-side; requester cannot approve their own request.
- Signed photo URLs can be forwarded or saved while still valid; 5-minute validity does not prevent screenshots or copies. Do not imply absolute protection.
- No live Firebase deployment or Firestore/Storage rules modification has been performed.
- Existing Flutter collections are *not* automatically merged or rewritten. A careful, consent-respecting migration remains a separate milestone.

## Mandatory steps before deploying to production
1. **Merge**, don't replace, the following Firestore rules into your currently deployed rules under `/databases/{database}/documents`:
   ```
   match /enterprise_contact_requests/{id} { allow read, write: if false; }
   match /enterprise_contact_request_limits/{id} { allow read, write: if false; }
   match /enterprise_specialized_directory/{id} { allow read, write: if false; }
   ```
   The Cloud Functions Admin SDK bypasses client rules. Review existing broader wildcard matches: Firestore allows access if ANY matching rule permits it.
2. **Merge** the two indexes from `FIRESTORE_CONTACT_INDEXES_MERGE.json` into your existing Firestore indexes (do **not** deploy this isolated file as a complete replacement of your indexes). Both `ownerUid + type + updatedAt` and `requesterUid + type + updatedAt` indexes are required.
3. Verify Storage rules deny all direct reads of other users' `specialized_photos/{uid}/...`, `specialized_profiles/{uid}/career/...`, and the private member profile image unless the requester is the owner. **Do not** add broadly public read access just because signed URLs are used; signed URLs work via Storage IAM, not Storage Rules.
4. Verify the Cloud Functions 2nd-gen service account has `storage.objects.get` and `iam.serviceAccounts.signBlob` ability (Token Creator role for the signer; apply least privilege). The Cloud Storage API / IAM Credentials API may need enabling. Without signing permissions, the app will show 'Temporary photo access unavailable'. See Google Cloud signing documentation.
5. Deploy and test these callable functions in **staging** before live rollout: `requestEnterpriseContact`, `respondEnterpriseContact`, `listEnterpriseContactRequests`, `getEnterpriseApprovedMatrimonialPhotos`, alongside the previous directory functions and triggers. This folder is the existing `enterprise-recovery` codebase; review all exports before deployment and avoid replacing other functions.
6. Configure Firebase App Check for native Android and then enforce it on the new callables. Current code has `enforceAppCheck: false` for compatibility with the existing build; that is **not** production hardened.
7. Run multi-account tests: anonymous/underage/suspended user denied; private/unpublished/married-female profile denied; sender cannot accept; owner can accept/decline/revoke; phone visible only after approval, and hidden after revoke/hide; photos require consent and signed-link expiry; daily limit and repeated requests; signed URL permissions.
8. Consider consent/audit retention, blocking/reporting, notification/FCM and broader abuse prevention before release. List currently retrieves the latest 50 requests, without pagination.

## Local verification completed
- `node --check` for all existing/new Cloud Function JS files: passed.
- `npm test` for 12 pure backend policy and projection tests: passed.
- XML parse of AndroidManifest and JSON parse of index instructions: passed.
- Kotlin integration references and ZIP integrity verified statically.
- **No Android SDK, Gradle distribution or device is available here:** Android compile, instrumented tests, Firebase staging and device end-to-end tests are NOT verified.

## Commands on your Windows PC
```
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```
After verified rules/indexes and staging Cloud Functions are deployed, test with two adult member accounts. Avoid deploying changes directly to the shared live Firebase project until all checks pass.
