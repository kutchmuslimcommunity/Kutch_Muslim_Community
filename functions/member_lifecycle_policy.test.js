"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const {isLivingPerson, isUsableMemberAccount} = require("./member_lifecycle_policy");
const {isActiveMember} = require("./community_statistics_policy");
const {activePrivacyOwner, effectivePublicLeadership} = require("./member_privacy_policy");
const {activeRequester, optedInMember} = require("./member_directory_policy");
const {signInState} = require("./member_sign_in_policy");
const {activationDecision} = require("./member_activation_policy");
const {censusClaimDecision, canFinalize} = require("./census_member_activation_policy");
const {eligibleAccount} = require("./password_recovery_policy");
const {publicListing} = require("./public_listing_policy");
const {eligibleAppointmentTarget} = require("./leadership_publication_policy");
const {publicSpecializedProfile} = require("./specialized_projection");
const {active: activeContact} = require("./specialized_contact_policy");
const {canPublishMatrimonial} = require("./specialized_write_policy");
const {verifiedPhoneProof} = require("./admin_step_up_policy");
const {eligibleAudience} = require("./polls_policy");
const {familyProjection} = require("./family_tree_policy");
const {readFileSync} = require("node:fs");

const UID = "activated_user_0001", ID = "12345678", MOBILE = "9876543210";
const user = Object.freeze({uid:UID,memberId:ID,censusMemberId:ID,mobile:MOBILE,
  name:"Amina",surname:"Test",gender:"Female",maritalStatus:"Single",dob:"01/01/1990",
  accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
  memberSearchConsent:"Yes",familyTreeSharingConsent:"Yes",interestedInMarriage:"Yes",
  lookingForJob:"Yes",leadershipPublicListingConsent:"Yes",contactForBloodDonation:"Yes",
  bloodDonorListingConsent:"Yes", professionalListingConsent:"Yes", bloodGroup:"O+",
  professionalPhoneConsent:"Yes",bloodDonorPhoneConsent:"Yes"});
const firebaseUser = {uid:UID,email:`${ID}@kutchmuslim.com`,phoneNumber:`+91${MOBILE}`,disabled:false};
const census = {uid:UID,memberId:ID,mobile:MOBILE,status:"approved",activationStatus:"active",
  accountStatus:"active"};
const claim = {uid:UID,status:"active"};

const deathMarkers = [
  {isAlive:false}, {isAlive:"No"}, {isAlive:"false"}, {isAlive:"અવસાન પામેલ"},
  {isDeceased:true}, {lifeStatus:"deceased"}, {accountStatus:"Deceased"},
  {deathDate:"14/11/2026"}, {dateOfDeath:"2026-11-14"},
  {deceasedAt:{seconds:10}}, {deathRecordedAt:{seconds:10}}, {status:"Deceased"}
];

test("verified death excludes the same person from every active-member gate", () => {
  for (const death of deathMarkers) {
    const p = {...user,...death};
    const c = {...census,...death};
    assert.equal(isLivingPerson(p), false, JSON.stringify(death));
    assert.equal(isUsableMemberAccount(p), false, JSON.stringify(death));
    assert.equal(isActiveMember(p), false, JSON.stringify(death));
    assert.equal(activePrivacyOwner(UID,p,firebaseUser), false, JSON.stringify(death));
    assert.equal(activeRequester(UID,p,firebaseUser), false, JSON.stringify(death));
    assert.equal(optedInMember(ID,c,user,claim), null, JSON.stringify(death));
    assert.equal(optedInMember(ID,census,p,claim), null, JSON.stringify(death));
    assert.equal(signInState({uid:UID,email:firebaseUser.email,memberId:ID,
      firebasePhone:firebaseUser.phoneNumber,disabled:false,profile:p}),"deny",JSON.stringify(death));
    assert.equal(eligibleAccount({uid:UID,memberId:ID,dob:user.dob,mobile:MOBILE,
      profile:p,authUser:firebaseUser}), false, JSON.stringify(death));
    assert.equal(eligibleAppointmentTarget(ID,c,claim,user),false,JSON.stringify(death));
    assert.equal(eligibleAppointmentTarget(ID,census,claim,p),false,JSON.stringify(death));
    assert.equal(publicSpecializedProfile(p,{status:"published",jobTitle:"Engineer"},UID,"career"),null,JSON.stringify(death));
    assert.equal(activeContact(p),false,JSON.stringify(death));
    assert.equal(canPublishMatrimonial(p,{photoConsent:"No",about:"Looking for marriage"}),false,JSON.stringify(death));
    assert.equal(verifiedPhoneProof({uid:UID,authUser:firebaseUser,profile:p,
      token:{uid:UID,auth_time:1000,phone_number:firebaseUser.phoneNumber,firebase:{sign_in_provider:"phone"}},
      createdAtMs:1000000,now:1000000}),false,JSON.stringify(death));
  }
});

test("deceased census registrants cannot activate, retry, or finalize an account", () => {
  const c={...census,accountStatus:"censusOnly",activationStatus:"unclaimed",uid:null,isAlive:false};
  const cl={kind:"census",memberId:ID,status:"unclaimed",uid:null};
  const args={uid:UID,memberId:ID,registry:c,claim:cl,legacyUids:[],userProfile:null};
  assert.equal(censusClaimDecision(args),"ACCOUNT_DISABLED");
  assert.equal(canFinalize({...args,registry:{...c,activationStatus:"provisioning",uid:UID},
    claim:{...cl,status:"provisioning",uid:UID}}),false);
  assert.equal(activationDecision({uid:UID,memberId:ID,firebasePhone:firebaseUser.phoneNumber,
    firebaseEmail:firebaseUser.email,profile:{...user,isAlive:false},claim:{uid:UID},matchingUids:[UID]}),"ACCOUNT_DISABLED");
});

test("account deletion, suspension and revocation also deny access consistently", () => {
  for (const change of [{deleted:true},{isDeleted:true},{suspended:true},{disabled:true},
    {status:"deleted"},{accountStatus:"revoked"},{accountStatus:"banned"}]) {
    const p={...user,...change};
    assert.equal(isUsableMemberAccount(p),false,JSON.stringify(change));
    assert.equal(activePrivacyOwner(UID,p,firebaseUser),false,JSON.stringify(change));
    assert.equal(signInState({uid:UID,email:firebaseUser.email,memberId:ID,
      firebasePhone:firebaseUser.phoneNumber,disabled:false,profile:p}),"deny",JSON.stringify(change));
  }
});

test("death immediately hides public blood/doctor contact and leadership disclosures", () => {
  const blood={category:"blood",approved:true,status:"active",publicListingConsent:true,
    ownerUid:UID,memberId:ID,name:"Amina",bloodGroup:"O+",publicPhoneConsent:true,phone:MOBILE};
  assert.ok(publicListing(blood,"listing_1","blood",user));
  assert.equal(publicListing(blood,"listing_1","blood",{...user,isAlive:false}),null);
  const leadership={memberUid:UID,memberId:ID,status:"active",approved:true,
    publicListingConsent:true,publicPhoneConsent:true,phone:MOBILE};
  assert.ok(effectivePublicLeadership(leadership,user));
  assert.equal(effectivePublicLeadership(leadership,{...user,deathDate:"14/11/2026"}),null);
});

test("living and unknown-life records retain access where they otherwise qualify", () => {
  assert.equal(isUsableMemberAccount(user),true);
  assert.equal(activePrivacyOwner(UID,user,firebaseUser),true);
  assert.equal(activeRequester(UID,user,firebaseUser),true);
  assert.equal(isLivingPerson({...user,isAlive:"Yes"}),true);
  assert.equal(isLivingPerson({...user,isAlive:null}),true);
  assert.equal(isActiveMember(user),true);
});

test("family history is NOT erased when a relative is deceased", () => {
  const relative={...user,isAlive:false,deathDate:"14/11/2026",fatherAadhaar:"87654321"};
  const archived=familyProjection(relative,false);
  assert.ok(archived);
  assert.equal(archived.memberId,ID);
  assert.equal(archived.fatherAadhaar,"87654321");
});

test("leadership review uses a current activated member at every write path", () => {
  const src=readFileSync(require.resolve("./leadership_publication"),"utf8");
  assert.equal((src.match(/activePrivacyOwner\(/g)||[]).length,3);
  assert.match(src,/db\.collection\("users"\)\.doc\(uid\)\.get\(\)/);
});
