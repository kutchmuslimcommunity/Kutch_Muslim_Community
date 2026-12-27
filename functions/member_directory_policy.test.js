"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {
  activeRequester, optedInMember, publicLeadership,
  cleanDirectoryFilter, directoryStagingAllowed, lookupBudgetDecision
} = require("./member_directory_policy");

const uid = "firebaseMemberUid_007";
const requester = {
  memberId: "12345678", mobile: "9876543210", accountStatus: "active",
  accountActivated: true, phoneOwnershipVerified: true
};
const auth = { uid, phoneNumber: "+919876543210", disabled: false };
const census = {
  memberId: "12345678", status: "approved", activationStatus: "active",
  accountStatus: "active", uid
};
const claim = { uid, status: "active" };
const profile = {
  memberId: "12345678", censusMemberId: "12345678",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true,
  memberSearchConsent: "Yes", name: "Amina", surname: "Shaikh",
  gender: "Female", dob: "01/01/1988", mobile: "9876543210"
};
const today = new Date("2026-11-12T12:00:00Z");

test("activated requester with matching Firebase phone is allowed", () => {
  assert.equal(activeRequester(uid, requester, auth), true);
});
test("pending/disabled and wrong-phone accounts cannot search", () => {
  assert.equal(activeRequester(uid, {...requester, accountActivated: false}, auth), false);
  assert.equal(activeRequester(uid, requester, {...auth, disabled: true}), false);
  assert.equal(activeRequester(uid, requester, {...auth, phoneNumber: "+919876543211"}), false);
});
test("explicit adult opt-in returns only four member fields", () => {
  assert.deepEqual(optedInMember("12345678", census, profile, claim, today), {
    memberId: "12345678", fullName: "Amina Shaikh", gender: "Female", age: 38
  });
});
test("unknown/no consent and unactivated census records remain private", () => {
  assert.equal(optedInMember("12345678", census, {...profile,memberSearchConsent:"No"}, claim, today), null);
  assert.equal(optedInMember("12345678", {...census, activationStatus:"unclaimed"}, profile, claim, today), null);
});
test("minors cannot be looked up by Member ID", () => {
  assert.equal(optedInMember("12345678", census, {...profile, dob:"01/01/2020"}, claim, today), null);
});
test("wrong Member ID claim or profile ownership cannot reveal an account", () => {
  assert.equal(optedInMember("12345678", census, profile, {...claim,uid:"otherUID123"}, today), null);
  assert.equal(optedInMember("12345678", census, {...profile,censusMemberId:"87654321"}, claim, today), null);
});
test("protected founder record cannot be returned", () => {
  assert.equal(optedInMember("10527658", {...census,memberId:"10527658"}, {...profile, memberId:"10527658",censusMemberId:"10527658"}, claim, today), null);
});
const leader = {
  status:"active", approved:true, publicListingConsent:true, verifiedByUid:uid,
  name:"Sara", role:"President", samaj:"Saiyad", taluka:"Bhuj", cityVillage:"Madhapar",
  memberId:"12345678", phone:"9876543210"
};
test("verified opted-in public leader projection removes phone by default", () => {
  assert.deepEqual(publicLeadership(leader,"office_10"), {
    id:"office_10", name:"Sara",role:"President",samaj:"Saiyad",taluka:"Bhuj",
    cityVillage:"Madhapar",memberId:"12345678"
  });
});
test("public phone is included only after separate explicit consent", () => {
  assert.equal(publicLeadership({...leader,publicPhoneConsent:true},"office_10").phone, "9876543210");
});
test("unapproved or unverified leadership never appears", () => {
  assert.equal(publicLeadership({...leader, approved:false},"office_10"), null);
  assert.equal(publicLeadership({...leader,verifiedByUid:""},"office_10"), null);
  assert.equal(publicLeadership({...leader,publicListingConsent:false},"office_10"), null);
});
test("directory filters enforce strict text bounds", () => {
  assert.equal(cleanDirectoryFilter("  Bhuj  "),"Bhuj");
  assert.throws(() => cleanDirectoryFilter("a".repeat(81)));
  assert.throws(() => cleanDirectoryFilter("Bhuj\n"));
});
test("directory can never be enabled for live Firebase project", () => {
  assert.equal(directoryStagingAllowed({
    KMC_ENABLE_PRIVATE_DIRECTORY_V2:"true", KMC_DIRECTORY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45",
    GCLOUD_PROJECT:"kutchmuslimcommunity-12f45"
  }), false);
  assert.equal(directoryStagingAllowed({
    KMC_ENABLE_PRIVATE_DIRECTORY_V2:"true", KMC_DIRECTORY_STAGING_PROJECT_ID:"kmc-staging-isolated",
    GCLOUD_PROJECT:"kmc-staging-isolated"
  }), true);
});

test("lookup budget permits 15 requests in one interval", () => {
  let state = null;
  for (let n = 1; n <= 15; n++) {
    state = lookupBudgetDecision(state, 1000 + n);
    assert.equal(state.count, n);
  }
  assert.equal(lookupBudgetDecision(state, 1016), null);
});
test("lookup budget renews after the fifteen-minute window", () => {
  const state = lookupBudgetDecision({ count:15, windowStartMs:1000 }, 1000 + 15 * 60 * 1000);
  assert.deepEqual(state, {count:1,windowStartMs:901000});
});
test("invalid counter data never grants unlimited free lookups", () => {
  assert.deepEqual(lookupBudgetDecision({count:"bad",windowStartMs:1000},1001),{
    count:1,windowStartMs:1000
  });
});
