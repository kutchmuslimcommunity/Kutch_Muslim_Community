"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {parseSubmission, publicOwnerSubmission, validDeathIdentityEdit, publicationBudgetDecision, stagingAllowed} = require("./community_publication_policy");
const valid = {kind: "death", fields: {aadhaar: "12345678", nameOfDeceased: "Person", date: "10/11/2026", description: "Verified by the community"}};
const now = Date.UTC(2026,10,12);
test("death submission captures input for moderator verification", () => {
  assert.equal(parseSubmission(valid, now).kind, "death");
  assert.equal(parseSubmission({...valid, fields: {...valid.fields, date:"13/11/2026"}}, now), null);
});
test("refuses arbitrary fields and forbidden system metadata", () => {
  for (const extra of [{status:"Approved"},{uid:"another"},{isAdmin:"Yes"}]) {
    assert.equal(parseSubmission({...valid, ...extra}, now), null);
  }
  assert.equal(parseSubmission({...valid, fields: {...valid.fields, status:"Approved"}}, now), null);
  assert.equal(parseSubmission({...valid, id:"one", revision:0}, now), null);
});
test("validates real date calendar and age range", () => {
  assert.equal(parseSubmission({...valid, fields: {...valid.fields, date:"31/02/2026"}}, now), null);
  assert.equal(parseSubmission({...valid, fields: {...valid.fields, aadhaar:"1"}}, now), null);
  assert.equal(parseSubmission({...valid, fields: {...valid.fields, nameOfDeceased:""}}, now), null);
});
test("job must provide company/location/contact", () => {
  const job = {kind:"job",fields:{title:"Driver",company:"ABC",location:"Bhuj",contact:"9876543210",description:"Hiring driver"}};
  assert.equal(parseSubmission(job, now).kind,"job");
  assert.equal(parseSubmission({...job, fields:{...job.fields,contact:"123"}}, now), null);
});
test("event requires a valid future date", () => {
  const event = {kind:"event",fields:{title:"Community meeting",date:"13/11/2026",description:"At the hall"}};
  assert.equal(parseSubmission(event, now).kind,"event");
  assert.equal(parseSubmission({...event,fields:{...event.fields,date:"10/11/2026"}},now),null);
});
test("owner history response excludes UID and private audit notes", () => {
  const out = publicOwnerSubmission({kind:"job",status:"Pending",title:"Driver",uid:"secret",reviewerNotes:"private",revision:2},"job_01");
  assert.equal(out.title,"Driver");
  assert.equal(out.reviewerNotes,undefined);
  assert.equal(out.uid,undefined);
  assert.equal(out.revision,2);
});
test("submission endpoints disabled in live Firebase project", () => {
  assert.equal(stagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_PUBLICATIONS_V2:"true",KMC_PUBLICATIONS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(stagingAllowed({GCLOUD_PROJECT:"demo-staging",KMC_ENABLE_PUBLICATIONS_V2:"true",KMC_PUBLICATIONS_STAGING_PROJECT_ID:"demo-staging"}),true);
});

test("new publication budget is bounded without blocking edits", () => {
  assert.equal(publicationBudgetDecision({},1_000_000).count,1);
  assert.equal(publicationBudgetDecision({startMs:1_000_000,count:10},1_000_001),null);
  assert.equal(publicationBudgetDecision({startMs:1_000_000,count:10},90_000_000).count,1);
});

test("Step 21 job contact disclosure requires explicit boolean consent", () => {
  const job = {kind:"job", fields:{title:"Driver", company:"ABC", location:"Bhuj",
    contact:"9876543210",description:"Experienced driver needed"}};
  assert.equal(parseSubmission(job,now).contactConsent, false);
  assert.equal(parseSubmission({...job,contactConsent:true},now).contactConsent, true);
  assert.equal(parseSubmission({...job,contactConsent:"true"},now),null);
  assert.equal(parseSubmission({...valid,contactConsent:true},now),null);
});

test("pending death notice identity stays locked across edits and retries", () => {
  const previous={kind:"death",aadhaar:"12345678",status:"Pending",revision:1};
  assert.equal(validDeathIdentityEdit("death_12345678","death","12345678",previous),true);
  assert.equal(validDeathIdentityEdit("death_12345678","death","87654321",previous),false);
  assert.equal(validDeathIdentityEdit("death_87654321","death","87654321",previous),false);
  assert.equal(validDeathIdentityEdit("random123","death","12345678",previous),false);
  assert.equal(validDeathIdentityEdit("job_1","job",undefined,{}),true);
});
