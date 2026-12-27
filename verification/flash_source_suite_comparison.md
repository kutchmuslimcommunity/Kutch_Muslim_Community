# Source contract comparison

V49 baseline: 212/240 passed; 28 failed. Candidate: 218/246 passed; 28 failed. New failures by test title: []. Removed failures: [].

One existing Jobs cache-size assertion was updated from fixed 8 MiB to the intentional 4/8 MiB adaptive policy, with the remaining authorization and cache checks preserved. These are static source checks, not device tests.

## Existing failing test titles
- Step 20 migrated known forbidden client collection queries to reviewed callables
- career detail reuses supplied photo authorization instead of signing again
- client distinguishes Auth and App Check token failures without logging secrets
- bilingual login errors have matching labels
- tools/pass10_private_media_contract.test.cjs
- Career owner drafts are accepted locally without bypassing server publication eligibility
- Family graph UI preserves permission boundaries and interactive selection
- Institution UI retains all three tabs, reviewer/history, refresh, and approved-only notice
- Career and Matrimonial directories offer real filters, clear and contact request history
- Jobs page has working empty-state actions
- Home and approved auth/profile/registration still have their original source files
- Help state is keyed by current verified member
- directory layout and private thumbnail rendering delegate network operations
- updated screen coordinators no longer call Firebase directly
- all converted repositories remain free of composable visual widgets
- tools/pass29_final_boundaries_contract.test.cjs
- tools/pass7_profile_chrome_contract.test.cjs
- tools/pass8_member_profile_repository_contract.test.cjs
- tools/pass9_profile_validation_contract.test.cjs
- Registration screen still retains census submission and private member lookup
- Form preserves original registration fields and conditional family fields
- Dependent conditional validation and catalog synchronization remain in coordinator
- eight personal and family-name inputs reuse the isolated bilingual widget
- member data keeps the original and saves bilingual data privately
- home greeting displays stored bilingual value or legacy fallback
- directory shows reviewer action only for verified custom claim
- history reachable from existing institution directory
- Trust page is a real paginated callable directory, not a placeholder
