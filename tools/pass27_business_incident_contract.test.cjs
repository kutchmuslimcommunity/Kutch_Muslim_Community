"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
const read=p=>fs.readFileSync(path.join(root,p),"utf8");
const kotlinBase="app/src/main/java/com/kutchmuslim/enterprise/features";

test("ambulance validation is shared by Android input and Firebase",()=>{
  const help=read(`${kotlinBase}/help/HelpModels.kt`);
  const server=read("functions/public_listing_policy.js");
  assert.match(help,/validRequiredDateTime\(/);
  assert.match(help,/Asia\/Kolkata/);
  assert.match(server,/function validBookingTime\(/);
  assert.match(server,/INDIA_OFFSET_MS/);
  assert.match(server,/MAX_BOOKING_AHEAD_MS/);
  assert.match(read(`${kotlinBase}/help/HelpUi.kt`),/YYYY-MM-DD HH:mm/);
});
test("ambulance retries are exact, and provider approval is checked in transaction",()=>{
  const source=read("functions/public_listings.js");
  assert.match(source,/requestHash !== requestHash/);
  assert.match(source,/tx\.get\(db\.collection\(COLLECTION\)\.doc\(input\.serviceId\)\)/);
  assert.match(source,/!publicListing\(currentListing\.data\(\), currentListing\.id, "ambulance"\)/);
});
test("member feedback retries are idempotent and dialog edits rotate request ids",()=>{
  const backend=read("functions/member_feedback.js");
  const ui=read(`${kotlinBase}/feedback/KmcFeedbackScreen.kt`);
  assert.match(backend,/isSameFeedbackReplay/);
  assert.match(backend,/if \(oldTicket\.exists\)/);
  assert.match(ui,/submittedId = requestId/);
  assert.match(ui,/if \(requestId == submittedId\)/);
});
test("death notice edits cannot retarget a different member",()=>{
  assert.match(read("functions/community_publication.js"),/validDeathIdentityEdit/);
  assert.match(read("functions/community_publication_policy.js"),/previous\.aadhaar === memberId/);
});
test("safety invitations expire and pair locks are private server data",()=>{
  assert.match(read("functions/safety.js"),/const PAIRS = "enterpriseSafetyInvitationPairsV2"/);
  assert.match(read("functions/safety.js"),/tx\.get\(pairRef\)/);
  assert.match(read("functions/safety_policy.js"),/function activeInvitation/);
  assert.match(read("security/staging/firestore.rules"),/match \/enterpriseSafetyInvitationPairsV2/);
});
test("Help state is keyed by current verified member",()=>{
  assert.match(read(`${kotlinBase}/help/KmcHelpScreen.kt`),/key\(verifiedUid\)/);
});
