"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {memberForStatistics,statsIndexId}=require("./community_statistics_sources");
const data={memberId:"12345678",name:"Person",status:"approved"};
test("approved census members counted before any app login",()=>{
  assert.deepEqual(memberForStatistics("census",data),{
    ...data,contactForBloodDonation:"No",interestedInMarriage:"No",lookingForJob:"No"
  });
  assert.equal(memberForStatistics("census",{...data,status:"pendingReview"}),null);
  assert.equal(memberForStatistics("census",{...data,status:"rejected"}),null);
  assert.deepEqual(memberForStatistics("census",{...data,activationStatus:"active"}),
    {...data,activationStatus:"active"});
});
test("newly activated account view never duplicates the census member",()=>{
  assert.equal(memberForStatistics("users",{...data,censusMemberId:data.memberId}),null);
  assert.deepEqual(memberForStatistics("users",{...data}),data);
});
test("index IDs are disjoint across legacy and census sources",()=>{
  assert.equal(statsIndexId("census",data.memberId),"census@12345678");
  assert.equal(statsIndexId("users","firebase-uid-123"),"firebase-uid-123");
  assert.throws(()=>statsIndexId("census","invalid"));
  assert.throws(()=>memberForStatistics("unknown",data));
});
