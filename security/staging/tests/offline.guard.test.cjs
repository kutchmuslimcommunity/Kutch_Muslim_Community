'use strict';
// Fast static regressions; these DO NOT evaluate/compile Firebase rules.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname,'../../..');
const config = JSON.parse(fs.readFileSync(path.join(root,'firebase.staging.json'),'utf8'));
const firestore = fs.readFileSync(path.join(root,config.firestore.rules),'utf8');
const storage = fs.readFileSync(path.join(root,config.storage.rules),'utf8');
const liveConfig = JSON.parse(fs.readFileSync(path.join(root,'firebase.json'),'utf8'));

test('staging config has explicit Firestore and Storage rule paths', () => {
  assert.equal(config.firestore.rules,'security/staging/firestore.rules');
  assert.equal(config.storage.rules,'security/staging/storage.rules');
  assert.ok(!config.functions,'staging rules test config should not deploy Cloud Functions');
});
test('existing deployment config remains rules-free', () => {
  assert.ok(!liveConfig.firestore && !liveConfig.storage);
});
test('client rules have a global deny by default', () => {
  assert.match(firestore,/match \/\{document=\*\*\} \{ allow read, write: if false; \}/);
  assert.match(storage,/match \/\{allPaths=\*\*\} \{ allow read, write: if false; \}/);
});
test('privileged census collections have explicit deny rules', () => {
  for (const name of [
    'enterpriseCensusMembersV2','enterpriseCensusSubmissionsV2',
    'enterpriseMemberIdClaimsV2','enterpriseCensusReviewAuditV2',
    'enterpriseCensusActivationAuditV2','community_statistics_member_index_v2'
  ]) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('profile access requires one-time activation and verified phone', () => {
  for (const key of ['accountActivated','phoneOwnershipVerified','accountStatus','phone_number']) {
    assert.ok(firestore.includes(key),key);
  }
  assert.match(firestore,/allow list, create, delete: if false;/);
});
test('census intake files have no client allow rule', () => {
  assert.ok(storage.includes('census-intake-private'));
  assert.ok(!/match \/census-intake-private/.test(storage));
});
test('no unconditional grants', () => {
  for (const source of [firestore,storage]) {
    assert.doesNotMatch(source,/allow\s+[^;]+:\s*if\s+true\s*;/);
    assert.doesNotMatch(source,/allow\s+(?:read|write|create|delete)\s*;/);
  }
});

test('directory and lookup rate limits are private under staging rules', () => {
  for (const name of ['enterprisePublicLeadershipV2','enterpriseMemberDirectoryRateLimitsV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('own profile and media permit linked email/password login after OTP', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com'"));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.ok(storage.includes("'@kutchmuslim.com'"));
});


test('Step 11 consent, appointments and reviewer scopes are server-only', () => {
  for (const name of ['enterpriseMemberPrivacyAuditV2','enterpriseLeadershipAppointmentsV2',
    'enterpriseLeadershipReviewerScopesV2','enterpriseLeadershipPublicationAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});


test('Step 12 preference changes produce private server-owned audit records', () => {
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
  assert.doesNotMatch(firestore,/allow update: if activeOwner\(uid\) \&\&.*interestedInMarriage/);
});


test('Step 12 Profile routes preferences and dependent lookup through callables', () => {
  const file = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'), 'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'), 'utf8');
  assert.match(repo,/getHttpsCallable\("setMyQuickPreferenceV2"\)/);
  assert.match(repo,/getHttpsCallable\("lookupCommunityMemberV2"\)/);
  assert.match(file,/MemberProfileRepository\.saveQuickPreference\(/);
  assert.match(file,/MemberProfileRepository\.lookupMember\(/);
  assert.doesNotMatch(file,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(file,/whereEqualTo\("memberId", memberId\)/);
  assert.ok(firestore.includes('match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }'));
});

test('Step 13 server-only audit is closed by staging rules', () => {
  assert.ok(firestore.includes('match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }'));
});
test('Step 13 Profile Save All uses one callable, not a users batch', () => {
  const source = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo, /getHttpsCallable\("saveMyProfileV2"\)/);
  const save = source.split('    fun saveAll() {')[1].split('    fun setMatrimonialVisibility(')[0];
  const repoSave = repo.split('    fun saveProfile(')[1].split('    fun changeMatrimonialVisibility(')[0];
  assert.match(save,/MemberProfileRepository\.saveProfile\(/);
  assert.doesNotMatch(save,/db\.batch\(|batch\.update\(|getHttpsCallable|\.collection\(/);
  assert.doesNotMatch(repoSave,/\.collection\(|\.document\(|\.batch\(|\.update\(/);
});


test('Step 14 specialized profiles are owner-readable but never directly client-writeable', () => {
  const block = firestore.split('match /specializedProfiles/{type} {')[1].split('\n    }')[0];
  assert.match(block,/allow get, list: if activeOwner\(uid\);/);
  assert.match(block,/allow create, update, delete: if false;/);
  assert.doesNotMatch(block,/allow create, update: if activeOwner\(uid\)/);
});
test('Step 14 attachment and visibility metadata cannot bypass callables', () => {
  const profile = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt'),'utf8');
  const media = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedPrivateMedia.kt'),'utf8');
  const repo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt'),'utf8');
  assert.match(repo,/getHttpsCallable\("setMyMatrimonialVisibilityV2"\)/);
  assert.match(profile,/MemberProfileRepository\.changeMatrimonialVisibility\(/);
  assert.match(media,/getHttpsCallable\("updateMyPrivateSpecializedMediaV2"\)/);
  assert.doesNotMatch(profile,/\.document\("matrimonial"\)\.update\(/);
  assert.doesNotMatch(media,/\.collection\("specializedProfiles"\)/);
  for (const name of ['enterpriseSpecializedMediaAuditV2','enterpriseMatrimonialVisibilityAuditV2']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`));
  }
});


test('Step 16 server-owned poll documents and nested votes never have client grants', () => {
  for (const name of [
    'enterpriseCommunityPollsV2', 'enterprisePollPublisherScopesV2',
    'enterprisePollPublishingAuditV2', 'enterprisePollRequestLimitsV2'
  ]) assert.ok(firestore.includes(name), name);
  assert.match(firestore,/match \/enterpriseCommunityPollsV2\/\{pollId\} \{[\s\S]*?allow read, write: if false;/);
  assert.match(firestore,/match \/votes\/\{uid\} \{ allow read, write: if false; \}/);
  assert.match(firestore,/match \/voteShards\/\{shard\} \{ allow read, write: if false; \}/);
});
test('Step 16 Poll UI delegates to a repository with private callables', () => {
  const directory = 'app/src/main/java/com/kutchmuslim/enterprise/features/polls/';
  const screen = fs.readFileSync(path.join(root, directory, 'KmcPollsScreen.kt'),'utf8');
  const repository = fs.readFileSync(path.join(root, directory, 'PollsRepository.kt'),'utf8');
  for (const action of ['listPolls','votePoll','getPollResults'])
    assert.ok(repository.includes(`getHttpsCallable("${action}")`), action);
  assert.match(screen,/PollsRepository\(/);
  assert.doesNotMatch(screen,/getHttpsCallable|FirebaseFirestore|\.collection\(/);
  assert.doesNotMatch(repository,/\.collection\("enterpriseCommunityPollsV2"\)/);
});
test('Step 16 directory does not use removed legacy public Member projections callable', () => {
  const adapter = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/shared/PagedData.kt'),'utf8');
  assert.doesNotMatch(adapter,/getHttpsCallable\("listMemberProjections"\)/);
  const leaders = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/members/KmcLeadershipScreen.kt'),'utf8');
  const leadershipRepo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/members/LeadershipRepository.kt'),'utf8');
  assert.match(leaders,/LeadershipRepository\.load/);
  assert.match(leadershipRepo,/getHttpsCallable\("listCommunityLeadershipV2"\)/);
  assert.doesNotMatch(leaders,/FirebaseFirestore|FirebaseFunctions|getHttpsCallable/);
});

// Step 17: Firebase password-login tokens may omit phone_number; phone
// sessions may omit email. Firestore supports Map.get with defaults; Storage
// instead guards optional keys with the documented Map `in` operator.
test('Step 17 optional auth claims are safe for both rule languages', () => {
  assert.ok(firestore.includes("request.auth.token.get('email', '')"));
  assert.ok(firestore.includes("request.auth.token.get('phone_number', '')"));
  assert.doesNotMatch(firestore, /request\.auth\.token\.(?:email|phone_number)\b/);
  assert.ok(storage.includes("'phone_number' in request.auth.token && request.auth.token.phone_number =="));
  assert.ok(storage.includes("'email' in request.auth.token && request.auth.token.email =="));
  assert.doesNotMatch(storage, /request\.auth\.token\.get\(/);
});

// Step 20 static checks are NOT substitutes for Rules Emulator execution.
test('Step 20 curated service, catalog, publication and rate collections are closed', () => {
  for (const name of ['enterprisePublicListingsV2','enterprisePublicListingRateLimitsV2',
    'enterpriseAmbulanceRequestsV2','enterpriseAmbulanceRequestLimitsV2',
    'enterpriseCommunitySubmissionsV2','enterpriseCommunitySubmissionLimitsV2',
    'registration_catalogs','catalogs']) {
    assert.ok(firestore.includes(`match /${name}/{id} { allow read, write: if false; }`),name);
  }
});
test('Step 20 publication JPEGs are owner-only and size-limited', () => {
  assert.ok(storage.includes('match /community_publication_photos/{uid}/{name}'));
  assert.ok(storage.includes('jpegUnder(3 * 1024 * 1024)'));
  assert.ok(storage.includes("name.matches('draft_"));
  assert.doesNotMatch(storage,/match \/community_publication_photos\/[\s\S]*?allow read: if true;/);
});
test('Step 20 client sources do not query private collections', () => {
  const audit = require('../../../tools/audit_client_firestore_access.cjs').runAudit();
  assert.equal(audit.blockers.length,0);
  assert.equal(audit.status,'REVIEW_REQUIRED');
});

// Step 21: reviewers use a separate claim and private allowlisted scope. Both
// moderator decisions and source submissions remain server-owned.
test('Step 21 publication reviewer and audit collections stay server-only', () => {
  assert.ok(firestore.includes('match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }'));
  assert.ok(firestore.includes('match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }'));
  const source = fs.readFileSync(path.join(root, 'functions/publication_review.js'), 'utf8');
  assert.match(source, /enforceAppCheck: true/);
  assert.match(source, /activePrivacyOwner\(/);
  assert.match(source, /authorizedPublicationReviewer\(/);
  assert.match(source, /tx\.create\(newsRef/);
  assert.match(source, /tx\.create\(jobRef/);
});
test('Step 21 pending review and job phone consent are explicitly wired', () => {
  const publish = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublishScreen.kt'), 'utf8');
  const queue = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublicationReviewScreen.kt'), 'utf8');
  const updates = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/content/KmcUpdatesScreen.kt'), 'utf8');
  assert.match(publish, /payload\["contactConsent"\] = contactConsent/);
  const reviewRepo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/PublicationReviewRepository.kt'),'utf8');
  assert.match(queue, /PublicationReviewRepository\.decide/);
  assert.match(reviewRepo, /getHttpsCallable\("reviewCommunityPublicationV2"\)/);
  assert.match(queue, /listPendingCommunityPublicationsV2/);
  const updatesRepo = fs.readFileSync(path.join(root,
    'app/src/main/java/com/kutchmuslim/enterprise/features/content/UpdatesRepository.kt'),'utf8');
  assert.match(updates, /UpdatesRepository\.pages/);
  assert.match(updatesRepo, /whereEqualTo\("status", "Approved"\)/);
});

// Step 22: revoking a member must revoke Storage permissions, not only Firestore.
test('Step 22 suspended and disabled accounts are denied private Storage access', () => {
  assert.match(storage,/\('suspended' in firestore\.get\(/);
  assert.match(storage,/data\.suspended != true/);
  assert.match(storage,/\('disabled' in firestore\.get\(/);
  assert.match(storage,/data\.disabled != true/);
  const suite = fs.readFileSync(path.join(root, 'security/staging/tests/storage.rules.test.cjs'),'utf8');
  assert.match(suite,/const SUSPENDED = 'suspended-user-555'/);
  assert.match(suite,/const DISABLED = 'disabled-user-666'/);
  assert.match(suite,/\$\{state\} member loses access to existing private media/);
});

// Pass 16: immutable contact history generation state must stay backend-only.
test('Pass 16 contact pair registry is never client accessible', () => {
  assert.ok(firestore.includes('match /enterprise_contact_pairs/{id} { allow read, write: if false; }'));
  assert.ok(firestore.includes('match /enterprise_contact_requests/{id} { allow read, write: if false; }'));
});

test('Pass 27 tracking invitation pair lock is server-only', () => {
  assert.match(firestore,
    /match \/enterpriseSafetyInvitationPairsV2\/\{id\} \{ allow read, write: if false; \}/);
});
