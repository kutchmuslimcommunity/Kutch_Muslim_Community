"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {privacyRequest,privacyStagingAllowed,activePrivacyOwner,effectivePublicLeadership} = require("./member_privacy_policy");
const uid="memberUid_001";
const profile={uid,memberId:"12345678",mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true};
const user={uid,email:"12345678@kutchmuslim.com",phoneNumber:"+919876543210",disabled:false};
test("only recognized two-key requests can change consent",()=>{
  assert.deepEqual(privacyRequest({kind:"memberSearch",enabled:true}),{kind:"memberSearch",field:"memberSearchConsent",value:"Yes"});
  assert.deepEqual(privacyRequest({kind:"familyTree",enabled:false}),{kind:"familyTree",field:"familyTreeSharingConsent",value:"No"});
  for(const raw of [{kind:"isAdmin",enabled:true},{kind:"memberSearch",enabled:"Yes"},{kind:"memberSearch",enabled:true,uid},{}]) assert.equal(privacyRequest(raw),null);
});
test("privacy is staging-only and rejects real Firebase project",()=>{
  assert.equal(privacyStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_MEMBER_PRIVACY_V2:"true",KMC_PRIVACY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(privacyStagingAllowed({GCLOUD_PROJECT:"test-kmc-staging",KMC_ENABLE_MEMBER_PRIVACY_V2:"true",KMC_PRIVACY_STAGING_PROJECT_ID:"test-kmc-staging"}),true);
});
test("active verified linked UID may update own privacy",()=>{
  assert.equal(activePrivacyOwner(uid,profile,user),true);
  assert.equal(activePrivacyOwner(uid,{...profile,accountActivated:false},user),false);
  assert.equal(activePrivacyOwner(uid,{...profile,suspended:true},user),false);
  assert.equal(activePrivacyOwner(uid,profile,{...user,phoneNumber:"+919876543211"}),false);
  assert.equal(activePrivacyOwner(uid,profile,{...user,disabled:true}),false);
});
test("leadership consent revoked immediately hides stale public projection",()=>{
  const record={memberUid:uid,memberId:"12345678",publicPhoneConsent:true,phone:"9876543210"};
  assert.equal(effectivePublicLeadership(record,{...profile,leadershipPublicListingConsent:"No"}),null);
  assert.equal(effectivePublicLeadership(record,{...profile,leadershipPublicListingConsent:"Yes",suspended:true}),null);
  const allowed=effectivePublicLeadership(record,{...profile,leadershipPublicListingConsent:"Yes",leadershipPublicPhoneConsent:"No"});
  assert.equal(allowed.phone,undefined);
  assert.equal(allowed.publicPhoneConsent,false);
  assert.equal(effectivePublicLeadership(record,{...profile,leadershipPublicListingConsent:"Yes",leadershipPublicPhoneConsent:"Yes"}).phone,"9876543210");
});

test("shared mobile account may update its own privacy only with signed Auth claims",()=>{
  const shared={...user,phoneNumber:null,customClaims:{
    kmcMemberId:"12345678",kmcSharedPhoneActivated:true}};
  assert.equal(activePrivacyOwner(uid,profile,shared),true);
  assert.equal(activePrivacyOwner(uid,profile,{...shared,customClaims:{}}),false);
  assert.equal(activePrivacyOwner(uid,profile,{...shared,customClaims:{
    kmcMemberId:"24242424",kmcSharedPhoneActivated:true}}),false);
  assert.equal(activePrivacyOwner(uid,{...profile,uid:"other"},shared),false);
});
