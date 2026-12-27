"use strict";
const test=require("node:test");const assert=require("node:assert/strict");
const {validProposal,authorizedReviewer,eligibleAppointmentTarget,publicationRecord,
 leadershipStagingAllowed}=require("./leadership_publication_policy");
const proposal={appointmentId:"approved_position_0001",memberId:"12345678",role:"President",samaj:"Saiyad",taluka:"Bhuj",cityVillage:"Madhapar"};
const uid="reviewerUid_002", reviewer={uid,customClaims:{leadershipReviewer:true,leadershipApprover:true},disabled:false};
const profile={uid:"memberUid_001",memberId:"12345678",censusMemberId:"12345678",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
 name:"Amina",surname:"Shah",mobile:"9876543210",leadershipPublicListingConsent:"Yes"};
const registry={uid:profile.uid,memberId:proposal.memberId,status:"approved",activationStatus:"active"};
const claim={uid:profile.uid,status:"active"};
test("appointment submission is strictly validated",()=>{
  assert.deepEqual(validProposal(proposal),proposal);
  for(const bad of [{...proposal,role:"Founder"},{...proposal,memberId:"10527658"},{...proposal,name:"Fake"},{...proposal,taluka:""}]) assert.equal(validProposal(bad),null);
});
test("scope and server claims control reviewer authority",()=>{
  assert.equal(authorizedReviewer(uid,reviewer,{status:"active",level:"district",canPropose:true},"propose",proposal),true);
  assert.equal(authorizedReviewer(uid,reviewer,{status:"active",level:"taluka",taluka:"Bhuj",canApprove:true},"approve",proposal),true);
  assert.equal(authorizedReviewer(uid,reviewer,{status:"active",level:"taluka",taluka:"Anjar",canApprove:true},"approve",proposal),false);
  assert.equal(authorizedReviewer(uid,{...reviewer,customClaims:{}},{status:"active",level:"district",canApprove:true},"approve",proposal),false);
  assert.equal(authorizedReviewer(uid,reviewer,{status:"disabled",level:"district",canPropose:true},"propose",proposal),false);
});
test("publication requires active verified member opt-in and canonical claim",()=>{
  assert.equal(eligibleAppointmentTarget(proposal.memberId,registry,claim,profile),true);
  assert.equal(eligibleAppointmentTarget(proposal.memberId,registry,claim,{...profile,leadershipPublicListingConsent:"No"}),false);
  assert.equal(eligibleAppointmentTarget(proposal.memberId,registry,{...claim,uid:"wrong"},profile),false);
  assert.equal(eligibleAppointmentTarget(proposal.memberId,registry,claim,{...profile,suspended:true}),false);
});
test("projection derives identity, with separate telephone consent",()=>{
  const hidden=publicationRecord(proposal,profile,uid);
  assert.equal(hidden.name,"Amina Shah");assert.equal(hidden.phone,undefined);
  assert.equal(hidden.memberUid,profile.uid);
  const shown=publicationRecord(proposal,{...profile,leadershipPublicPhoneConsent:"Yes"},uid);
  assert.equal(shown.phone,"9876543210");assert.equal(shown.role,"President");
});
test("leadership publisher can never enable on live project",()=>{
  assert.equal(leadershipStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_LEADERSHIP_PUBLICATION_V2:"true",KMC_LEADERSHIP_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(leadershipStagingAllowed({GCLOUD_PROJECT:"kmc-staging",KMC_ENABLE_LEADERSHIP_PUBLICATION_V2:"true",KMC_LEADERSHIP_STAGING_PROJECT_ID:"kmc-staging"}),true);
});
