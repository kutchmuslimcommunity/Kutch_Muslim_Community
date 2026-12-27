'use strict';
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, collection, getDoc, getDocs, query, where, setDoc, updateDoc, deleteDoc, serverTimestamp } = require('firebase/firestore');

const RULES = fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8');
const { PROJECT_ID: PROJECT } = require('./emulator_config.cjs');
const UID = 'verified-user-111';
const OTHER = 'verified-user-222';
const PHONE = '+919876543210';
let env;

const active = () => env.authenticatedContext(UID, { phone_number: PHONE }).firestore();
const outsider = () => env.authenticatedContext(OTHER, { phone_number: '+919876543211' }).firestore();
const phoneOnly = () => env.authenticatedContext('phone-only-333', { phone_number: '+919876543212' }).firestore();
const anonymous = () => env.unauthenticatedContext().firestore();

async function seed() {
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await setDoc(doc(db, 'users', UID), {
      uid: UID, memberId: '12345678', mobile: '9876543210',
      name: 'Test', surname: 'Member', bio: '', accountStatus: 'active',
      accountActivated: true, phoneOwnershipVerified: true,
      role: 'member', isAdmin: false
    });
    await setDoc(doc(db, 'users', OTHER), {
      uid: OTHER, memberId: '12345679', mobile: '9876543211',
      name: 'Other', accountStatus: 'active', accountActivated: true,
      phoneOwnershipVerified: true, role: 'member'
    });
    await setDoc(doc(db, 'users', 'pending-user-444'), {
      uid: 'pending-user-444', memberId: '12345680', mobile: '9876543213',
      accountStatus: 'pending', accountActivated: false, phoneOwnershipVerified: false
    });
    await setDoc(doc(db, 'news', 'approved-news'), { status: 'Approved', text: 'Event' });
    await setDoc(doc(db, 'news', 'pending-news'), { status: 'Pending', text: 'Private' });
    await setDoc(doc(db, 'users', UID, 'specializedProfiles', 'career'), {
      ownerUid: UID, memberId: '12345678', type: 'career', skills: 'Accountant'
    });
    await setDoc(doc(db, 'feedback_tickets', 'mine'), {
      userId: UID, status: 'New', category: 'Suggestion', message: 'My feedback'
    });
    await setDoc(doc(db, 'feedback_tickets', 'theirs'), {
      userId: OTHER, status: 'New', category: 'Suggestion', message: 'Their feedback'
    });
    for (const c of [
      'enterpriseCensusSubmissionsV2', 'enterpriseCensusMembersV2',
      'enterpriseMemberIdClaimsV2', 'enterpriseCensusSubmissionLimitsV2',
      'enterpriseCensusReviewAuditV2', 'enterpriseCensusActivationAuditV2',
      'enterpriseRecoverySessionsV2', 'enterpriseRecoveryLimitsV2',
      'community_statistics_member_index_v2', 'community_statistics_config_v2',
      'enterprise_specialized_directory',
      'enterprisePublicLeadershipV2', 'enterpriseMemberDirectoryRateLimitsV2',
      'enterpriseMemberPrivacyAuditV2', 'enterpriseMemberPreferenceAuditV2', 'enterpriseMemberProfileAuditV2', 'enterpriseLeadershipAppointmentsV2',
      'enterpriseLeadershipReviewerScopesV2', 'enterpriseLeadershipPublicationAuditV2',
      'enterprisePublicListingsV2', 'enterprisePublicListingRateLimitsV2',
      'enterpriseAmbulanceRequestsV2', 'enterpriseAmbulanceRequestLimitsV2',
      'enterpriseCommunitySubmissionsV2', 'enterpriseCommunitySubmissionLimitsV2',
      'registration_catalogs', 'catalogs',
      'enterpriseCommunityPollsV2', 'enterprisePollPublisherScopesV2',
      'enterprisePollPublishingAuditV2', 'enterprisePollRequestLimitsV2',
      'enterpriseMemberFeedbackLimitsV2'
    ]) await setDoc(doc(db, c, 'test-secret'), { ownerUid: UID, memberId: '12345678', secret: true });
    await setDoc(doc(db, 'community_statistics_rollups_v2', 'all', 'shards', 's0'), {count:1});
  });
}

test.before(async () => {
  env = await initializeTestEnvironment({projectId: PROJECT, firestore: {
    host: '127.0.0.1', port: 8080, rules: RULES
  }});
  await env.clearFirestore();
  await seed();
});
test.after(async () => { if (env) await env.cleanup(); });

test('active member reads own private profile', async () =>
  assertSucceeds(getDoc(doc(active(), 'users', UID))));
test('unauthenticated client cannot read a member', async () =>
  assertFails(getDoc(doc(anonymous(), 'users', UID))));
test('phone-only UID cannot read a member', async () =>
  assertFails(getDoc(doc(phoneOnly(), 'users', UID))));
test('different active member cannot read private profile', async () =>
  assertFails(getDoc(doc(outsider(), 'users', UID))));
test('member ID lookup query cannot expose users', async () =>
  assertFails(getDocs(query(collection(active(), 'users'), where('memberId', '==', '12345679')))));
test('missing phone-number token blocks private profile', async () =>
  assertFails(getDoc(doc(env.authenticatedContext(UID).firestore(), 'users', UID))));
test('linked password login can read own profile without phone_number claim', async () =>
  assertSucceeds(getDoc(doc(env.authenticatedContext(UID,{email:'12345678@kutchmuslim.com'}).firestore(),'users',UID))));
test('unrelated email claim does not grant access', async () =>
  assertFails(getDoc(doc(env.authenticatedContext(UID,{email:'other@kutchmuslim.com'}).firestore(),'users',UID))));
test('mismatched token phone blocks own private profile', async () =>
  assertFails(getDoc(doc(env.authenticatedContext(UID, {phone_number:'+919876543999'}).firestore(), 'users', UID))));
test('pending user cannot read own pending profile', async () =>
  assertFails(getDoc(doc(env.authenticatedContext('pending-user-444', {phone_number:'+919876543213'}).firestore(), 'users','pending-user-444'))));
test('client may not create an activated member', async () =>
  assertFails(setDoc(doc(phoneOnly(), 'users', 'phone-only-333'), {accountStatus:'active',accountActivated:true, phoneOwnershipVerified:true})));
test('allowed low-risk self edit succeeds', async () =>
  assertSucceeds(updateDoc(doc(active(),'users',UID), {bio: 'Hello community'})));
test('member cannot promote themselves as admin', async () =>
  assertFails(updateDoc(doc(active(),'users',UID), {isAdmin: true,role:'admin'})));
test('member cannot spoof activation/phone ownership', async () =>
  assertFails(updateDoc(doc(active(),'users',UID), {accountActivated:false,phoneOwnershipVerified:false})));
test('member cannot edit canonical Member ID', async () =>
  assertFails(updateDoc(doc(active(),'users',UID), {memberId:'11111111'})));
test('member cannot change phone without verified backend workflow', async () =>
  assertFails(updateDoc(doc(active(),'users',UID), {mobile:'9999999999'})));
test('member cannot delete their account doc directly', async () =>
  assertFails(deleteDoc(doc(active(),'users',UID))));
test('owner can read private specialized profile', async () =>
  assertSucceeds(getDoc(doc(active(),'users',UID,'specializedProfiles','career'))));
test('other member cannot read specialized profile', async () =>
  assertFails(getDoc(doc(outsider(),'users',UID,'specializedProfiles','career'))));
test('owner cannot self-verify specialized professional status', async () =>
  assertFails(setDoc(doc(active(),'users',UID,'specializedProfiles','doctor'), {ownerUid:UID,memberId:'12345678',type:'doctor',verified:true})));
test('owner cannot directly rewrite specialized career draft', async () =>
  assertFails(setDoc(doc(active(),'users',UID,'specializedProfiles','career'), {ownerUid:UID,memberId:'12345678',type:'career',skills:'Updated'})));
test('owner cannot directly publish a matrimonial profile', async () =>
  assertFails(setDoc(doc(active(),'users',UID,'specializedProfiles','matrimonial'),
    {ownerUid:UID,memberId:'12345678',type:'matrimonial',status:'published'})));
test('owner cannot directly edit CV metadata or photo list', async () =>
  assertFails(updateDoc(doc(active(),'users',UID,'specializedProfiles','career'),
    {cvUrl:'specialized_profiles/verified-user-111/career/resume_fake.pdf'})));
test('own approved news is visible', async () =>
  assertSucceeds(getDoc(doc(active(),'news','approved-news'))));
test('pending news is not visible', async () =>
  assertFails(getDoc(doc(active(),'news','pending-news'))));
test('query constrained to approved news succeeds', async () =>
  assertSucceeds(getDocs(query(collection(active(),'news'),where('status','==','Approved')))));
test('unfiltered news query is rejected', async () =>
  assertFails(getDocs(collection(active(),'news'))));
test('client cannot publish a news item', async () =>
  assertFails(setDoc(doc(active(),'news','new-item'),{status:'Approved',text:'fake'})));
test('feedback read is server-only, including ticket owner', async () =>
  assertFails(getDoc(doc(active(),'feedback_tickets','mine'))));
test('member cannot read another feedback ticket', async () =>
  assertFails(getDoc(doc(active(),'feedback_tickets','theirs'))));
test('direct feedback query is denied even when owner-constrained', async () =>
  assertFails(getDocs(query(collection(active(),'feedback_tickets'),where('userId','==',UID)))));
test('unfiltered feedback list is rejected', async () =>
  assertFails(getDocs(collection(active(),'feedback_tickets'))));
test('direct feedback status updates are denied', async () =>
  assertFails(updateDoc(doc(active(),'feedback_tickets','mine'),{status:'Resolved'})));
test('direct feedback creation is denied, even with correct identity', async () =>
  assertFails(setDoc(doc(active(),'feedback_tickets','new-feedback'),{
    userId:UID,memberId:'12345678',name:'Test Member',category:'Suggestion',
    message:'My detailed feedback',status:'New',assignedLevel:'Sub-admin',
    createdAt:serverTimestamp(),replies:[]
  })));
test('client cannot forge an admin reply in a feedback ticket', async () =>
  assertFails(setDoc(doc(active(),'feedback_tickets','forged'),{
    userId:UID,status:'New',category:'Suggestion',message:'Please review this',
    replies:[{message:'Admin approved'}]
  })));

for (const c of [
  'enterpriseCensusSubmissionsV2', 'enterpriseCensusMembersV2',
  'enterpriseMemberIdClaimsV2', 'enterpriseCensusSubmissionLimitsV2',
  'enterpriseCensusReviewAuditV2', 'enterpriseCensusActivationAuditV2',
  'enterpriseRecoverySessionsV2', 'enterpriseRecoveryLimitsV2',
  'community_statistics_member_index_v2', 'community_statistics_config_v2',
  'enterprise_specialized_directory',
  'enterprisePublicLeadershipV2', 'enterpriseMemberDirectoryRateLimitsV2',
  'enterpriseMemberPrivacyAuditV2', 'enterpriseMemberPreferenceAuditV2', 'enterpriseMemberProfileAuditV2', 'enterpriseLeadershipAppointmentsV2',
  'enterpriseLeadershipReviewerScopesV2', 'enterpriseLeadershipPublicationAuditV2',
  'enterprisePublicListingsV2', 'enterprisePublicListingRateLimitsV2',
      'enterpriseAmbulanceRequestsV2', 'enterpriseAmbulanceRequestLimitsV2',
      'enterpriseCommunitySubmissionsV2', 'enterpriseCommunitySubmissionLimitsV2',
      'registration_catalogs', 'catalogs',
      'enterpriseCommunityPollsV2', 'enterprisePollPublisherScopesV2',
  'enterprisePollPublishingAuditV2', 'enterprisePollRequestLimitsV2',
      'enterpriseMemberFeedbackLimitsV2'
]) {
  test(`${c}: no direct client read`, async () =>
    assertFails(getDoc(doc(active(),c,'test-secret'))));
  test(`${c}: no direct client write`, async () =>
    assertFails(setDoc(doc(active(),c,'other'),{claimed:true})));
}

test('statistics rollup shards cannot be read', async () =>
  assertFails(getDoc(doc(active(),'community_statistics_rollups_v2','all','shards','s0'))));
test('statistics rollup shards cannot be forged', async () =>
  assertFails(setDoc(doc(active(),'community_statistics_rollups_v2','all','shards','s1'),{count:999999})));
test('unreviewed admin_roles records are not readable by normal members', async () =>
  assertFails(getDoc(doc(active(),'admin_roles',UID))));

test('feedback cannot forge a different Member ID', async () =>
  assertFails(setDoc(doc(active(),'feedback_tickets','forged-member'),{
    userId:UID,memberId:'99999999',category:'Suggestion',message:'This looks like a valid report',
    status:'New',assignedLevel:'Sub-admin',createdAt:serverTimestamp(),replies:[]
  })));
test('feedback cannot forge an admin escalation', async () =>
  assertFails(setDoc(doc(active(),'feedback_tickets','forged-assignment'),{
    userId:UID,memberId:'12345678',category:'Suggestion',message:'This looks like a valid report',
    status:'New',assignedLevel:'Master',createdAt:serverTimestamp(),replies:[]
  })));
test('minor or unverified user cannot change discovery consent directly', async () =>
  assertFails(updateDoc(doc(active(),'users',UID),{interestedInMarriage:'Yes'})));

test('member cannot directly grant discovery or family-sharing consent', async () => {
  await assertFails(updateDoc(doc(active(),'users',UID),{memberSearchConsent:'Yes'}));
  await assertFails(updateDoc(doc(active(),'users',UID),{familyTreeSharingConsent:'Yes'}));
  await assertFails(updateDoc(doc(active(),'users',UID),{leadershipPublicListingConsent:'Yes'}));
  await assertFails(updateDoc(doc(active(),'users',UID),{leadershipPublicPhoneConsent:'Yes'}));
});


test('Step 12 direct quick-preference edits are rejected; only callable may write', async () => {
  const ref = doc(active(), 'users', UID);
  await assertFails(updateDoc(ref, {interestedInMarriage: 'No'}));
  await assertFails(updateDoc(ref, {lookingForJob: 'Yes'}));
  await assertFails(updateDoc(ref, {contactForBloodDonation: 'Yes'}));
  await assertFails(setDoc(doc(active(), 'enterpriseMemberPreferenceAuditV2', 'forged'), {uid: UID}));
});

test('Step 13 profile-save audit cannot be read or forged by clients', async () => {
  await assertFails(getDoc(doc(active(), 'enterpriseMemberProfileAuditV2', 'test-secret')));
  await assertFails(setDoc(doc(active(), 'enterpriseMemberProfileAuditV2', 'fake'),
    {uid:UID, memberId:'12345678', changedFields:['role']}));
});
test('Step 13 direct broad client profile writes remain denied', async () =>
  assertFails(updateDoc(doc(active(),'users',UID), {name:'Unreviewed Change'})));

for (const collectionName of ['enterpriseSpecializedMediaAuditV2', 'enterpriseMatrimonialVisibilityAuditV2']) {
  test(`Step 14 ${collectionName} is server owned`, async () => {
    await assertFails(getDoc(doc(active(),collectionName,'secret')));
    await assertFails(setDoc(doc(active(),collectionName,'forged'),{uid:UID,approved:true}));
  });
}

test('Step 16 voting records and count shards cannot be read or altered by members', async () => {
  const vote = doc(active(),'enterpriseCommunityPollsV2','test-secret','votes',UID);
  const shard = doc(active(),'enterpriseCommunityPollsV2','test-secret','voteShards','00');
  await assertFails(getDoc(vote));
  await assertFails(setDoc(vote,{optionIndex:1}));
  await assertFails(getDoc(shard));
  await assertFails(setDoc(shard,{totalVotes:999}));
});

// Step 20: member-owned intake and curated public projections remain server-only.
test('Step 20 curated listings cannot be enumerated directly by members', async () => {
  await assertFails(getDoc(doc(active(),'enterprisePublicListingsV2','test-secret')));
  await assertFails(getDocs(collection(active(),'enterprisePublicListingsV2')));
  await assertFails(setDoc(doc(active(),'enterprisePublicListingsV2','forged'),
    {status:'active',approved:true,publicListingConsent:true,phone:'9876543210'}));
});
test('Step 20 private booking and publication collections deny direct writes', async () => {
  await assertFails(setDoc(doc(active(),'enterpriseAmbulanceRequestsV2','forged'),
    {uid:UID,status:'Approved'}));
  await assertFails(setDoc(doc(active(),'enterpriseCommunitySubmissionsV2','forged'),
    {uid:UID,status:'Approved',kind:'death'}));
  await assertFails(getDoc(doc(active(),'enterpriseCommunitySubmissionsV2','test-secret')));
});
test('Step 20 unauthenticated catalog access is limited to the callable', async () => {
  await assertFails(getDoc(doc(anonymous(),'catalogs','test-secret')));
  await assertFails(getDoc(doc(anonymous(),'registration_catalogs','test-secret')));
});

// V32.28: receipts and photo pointers are server-controlled, even for owner.
test('profile save receipt is private to the backend', async () => {
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(),'enterpriseProfileSaveReceiptsV1','fixture'),{uid:UID,result:{saved:true}});
  });
  for(const client of [active(), outsider(), anonymous()]) {
    const r=doc(client,'enterpriseProfileSaveReceiptsV1','fixture');
    await assertFails(getDoc(r));
    await assertFails(setDoc(r,{uid:UID,result:{saved:true}}));
    await assertFails(deleteDoc(r));
  }
});
test('owner cannot directly change server-confirmed photo pointer', async () =>
  assertFails(updateDoc(doc(active(),'users',UID),{profilePhotoPath:`member_profile_photos/${UID}/photo_01234567-89ab-4cde-8fab-0123456789ab.jpg`})));
