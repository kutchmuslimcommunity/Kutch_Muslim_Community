"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const P = require("./admin_step_up_policy");
const now=Date.now();
const u="admin-uid-0000123";
const id="a".repeat(48);
const proof={challengeId:id,phoneIdToken:"x".repeat(250)};
const account={uid:u,disabled:false,phoneNumber:"+919876543210"};
const profile={mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true};
const token={uid:u,phone_number:account.phoneNumber,auth_time:Math.floor((now-1000)/1000),firebase:{sign_in_provider:"phone"}};
const session={uid:u,action:"propose",status:"issued",createdAtMs:now-2000,expiresAtMs:now+120000};
test("only strict admin-OTP begin/action shapes are accepted",()=>{
  assert.deepEqual(P.parseBegin({action:"propose"}),{action:"propose"});
  assert.deepEqual(P.parseBegin({action:"decide"}),{action:"decide"});
  for(const val of [{action:"approve"},{action:"decide",uid:u},[],{},null])assert.equal(P.parseBegin(val),null);
});
test("challenge and phone-id token cannot be bypassed or injected",()=>{
  assert.deepEqual(P.parseStepUp(proof),proof);
  for(const val of [null,{}, {challengeId:id,phoneIdToken:""},
    {...proof,verified:true},{...proof,challengeId:"a"},{...proof,phoneIdToken:"x".repeat(9000)}])
    assert.equal(P.parseStepUp(val),null);
});
test("challenge expiry, action/uid and replay fail closed",()=>{
  assert.equal(P.challengeActive(session,u,"propose",now),true);
  assert.equal(P.challengeActive({...session,status:"consumed"},u,"propose",now),false);
  assert.equal(P.challengeActive(session,"other","propose",now),false);
  assert.equal(P.challengeActive(session,u,"decide",now),false);
  assert.equal(P.challengeActive({...session,expiresAtMs:now},u,"propose",now),false);
  assert.equal(P.challengeActive({...session,expiresAtMs:now+999999},u,"propose",now),false);
});
test("OTP proves same Firebase uid, verified phone and recent provider authentication",()=>{
  const args={token,uid:u,authUser:account,profile,createdAtMs:session.createdAtMs,now};
  assert.equal(P.verifiedPhoneProof(args),true);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,uid:"attacker"}}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,firebase:{sign_in_provider:"password"}}}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,phone_number:"+919999999999"}}),false);
  assert.equal(P.verifiedPhoneProof({...args,profile:{...profile,phoneOwnershipVerified:false}}),false);
  assert.equal(P.verifiedPhoneProof({...args,authUser:{...account,disabled:true}}),false);
  assert.equal(P.verifiedPhoneProof({...args,createdAtMs:now+1000}),false);
  assert.equal(P.verifiedPhoneProof({...args,createdAtMs:now-300001}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,auth_time:Math.floor((now-600000)/1000)}}),false);
});
