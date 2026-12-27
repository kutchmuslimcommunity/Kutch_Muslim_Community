"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  feedbackRequest, feedbackListRequest, ownerTicket,
  feedbackBudget, feedbackStagingAllowed
} = require("./member_feedback_policy");

test("accepts a valid member suggestion", () => {
  assert.deepEqual(feedbackRequest({category:"Suggestion", message:"  Please improve the directory  "}),
    {category:"Suggestion", message:"Please improve the directory"});
});
test("rejects short ticket messages", () => assert.equal(
  feedbackRequest({category:"Complaint", message:"too short"}), null));
test("rejects forged ticket identity fields", () => assert.equal(
  feedbackRequest({category:"Complaint", message:"This needs attention", memberId:"87654321"}), null));
test("rejects forged ticket assignment", () => assert.equal(
  feedbackRequest({category:"Suggestion", message:"This needs attention", assignedLevel:"Master"}), null));
test("rejects unsupported categories", () => assert.equal(
  feedbackRequest({category:"Admin", message:"This needs attention"}), null));
test("rejects invalid and oversized page windows", () => {
  assert.equal(feedbackListRequest({limit:0}), null);
  assert.equal(feedbackListRequest({limit:26}), null);
  assert.deepEqual(feedbackListRequest({limit:20, cursor:"valid-id"}), {limit:20,cursor:"valid-id"});
});
test("owner-only DTO does not leak personal identity and admin routing", () => {
  const dto = ownerTicket({userId:"mine",memberId:"12345678",assignedLevel:"Master",
    status:"New",category:"Complaint",message:"Please review this problem",
    mobile:"9876543210",replies:[{message:"Review in progress",internalNote:"private"}]}, "ticket-01", "mine");
  assert.deepEqual(Object.keys(dto).sort(), ["category","id","message","replies","status"]);
  assert.deepEqual(dto.replies, [{message:"Review in progress"}]);
  assert.equal(ownerTicket({userId:"other",category:"Suggestion"},"ticket-01","mine"),null);
});
test("per-member feedback budget stops after five in one day", () => {
  assert.equal(feedbackBudget({startMs:1000,count:5},2000),null);
  assert.deepEqual(feedbackBudget({startMs:1000,count:3},2000), {startMs:1000,count:4});
  assert.deepEqual(feedbackBudget({startMs:1000,count:5},1000+86400001), {startMs:1000+86400001,count:1});
});
test("feedback callable is never enabled on live project", () => {
  assert.equal(feedbackStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_FEEDBACK_V2:"true",KMC_FEEDBACK_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(feedbackStagingAllowed({GCLOUD_PROJECT:"kmc-safe-staging",KMC_ENABLE_FEEDBACK_V2:"true",KMC_FEEDBACK_STAGING_PROJECT_ID:"kmc-safe-staging"}),true);
});

test("owner-only ticket replies preserve only validated bilingual counterpart", () => {
  const english = "We are reviewing your feedback";
  const translated = {originalText: english, nameEn: english,
    nameGu: "અમે તમારા પ્રતિસાદની સમીક્ષા કરી રહ્યા છીએ",
    sourceLanguage: "en", counterpartStatus: "manual"};
  const record = {userId:"owner", category:"Suggestion", status:"In Progress",
    message:"Please improve local services", replies:[
      {message:english, bilingualFields:{message:translated}, privatePhone:"9876543210", authorUid:"secret"},
      {message:english, bilingualFields:{message:{...translated, originalText:"MISMATCH"}}, adminNote:"hidden"},
      {text:"Legacy reply", internalSecret:"secret"}
    ]};
  const dto = ownerTicket(record, "ticket-1", "owner");
  assert.deepEqual(dto.replies, [
    {message:english, bilingualFields:{message:translated}},
    {message:english}, {message:"Legacy reply"}
  ]);
  assert.equal(JSON.stringify(dto).includes("9876543210"), false);
  assert.equal(JSON.stringify(dto).includes("secret"), false);
  assert.equal(ownerTicket(record, "ticket-1", "other"), null);
});

test("reply translations cannot be forged with other-language keys", () => {
  const dto = ownerTicket({userId:"owner", category:"Complaint", status:"New",
    message:"Please check my complaint", replies:[{message:"Help is coming",
      bilingualFields:{message:{originalText:"Help is coming", nameEn:"Help is coming",
        nameGu:"Fake english", sourceLanguage:"en", counterpartStatus:"manual"},
        phone:{secret:"data"}}}]}, "ticket-2", "owner");
  assert.deepEqual(dto.replies, [{message:"Help is coming"}]);
});

test("feedback accepts one valid v4 request id and rejects malformed duplicates", () => {
  const uuid="2a3b4c5d-1234-4abc-8def-1234567890ab";
  const input={category:"Suggestion",message:"Please improve directory",requestId:uuid};
  assert.equal(feedbackRequest(input).requestId,uuid);
  for (const requestId of ["other", "1".repeat(120),
    "2a3b4c5d-1234-1abc-8def-1234567890ab"])
    assert.equal(feedbackRequest({...input,requestId}),null);
});
