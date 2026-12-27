"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {
  parseReviewRequest, parseQueueRequest, authorizedPublicationReviewer,
  isPendingReview, validForApproval, jobProjection, newsProjection, queueProjection,
  reviewStagingAllowed
} = require("./publication_review_policy");
const uid = "reviewer001";
const user = {uid, disabled: false, customClaims: {communityPublicationReviewer: true}};
const scope = {status: "active", canReview: true, kinds: ["death", "job", "event"], level: "taluka", taluka: "Bhuj"};
const job = {uid: "author002", kind: "job", status: "Pending", revision: 2,
  taluka: "Bhuj", cityVillage: "Madhapar", title: "Driver", company: "ABC",
  location: "Bhuj", contact: "9876543210", description: "Driver required for company"};
const approve = {id: "job123", action: "approve", revision: 2};

test("review rejects forged metadata, unknown actions and stale revisions", () => {
  assert.equal(parseReviewRequest(approve).id, "job123");
  for (const bad of [
    {...approve, uid: "another"}, {...approve, status: "Approved"},
    {...approve, revision: 0}, {...approve, action: "publish"},
    {...approve, reason: "INCOMPLETE"}, {...approve, identityConfirmed: "yes"},
    {id: "wrong/id", action: "approve", revision: 1}
  ]) assert.equal(parseReviewRequest(bad), null);
  assert.equal(parseReviewRequest({...approve, action: "reject", reason: "DUPLICATE"}).reason, "DUPLICATE");
  assert.equal(parseReviewRequest({...approve, action: "reject", reason: "OTHER"}), null);
});
test("bounded review queue parameters", () => {
  assert.equal(parseQueueRequest({kind: "death", limit: 20}).limit, 20);
  for (const data of [{kind: "event"}, {kind: "x", limit: 20},
    {kind: "job", limit: 1000}, {kind: "job", limit: 10, cursor: "a/b"},
    {kind: "job", limit: 10, uid: "other"}]) assert.equal(parseQueueRequest(data), null);
});
test("reviewer needs auth claim, server scope and geographic match", () => {
  assert.equal(authorizedPublicationReviewer(uid, user, scope, job), true);
  assert.equal(authorizedPublicationReviewer(uid, {...user, customClaims: {}}, scope, job), false);
  assert.equal(authorizedPublicationReviewer(uid, {...user, disabled: true}, scope, job), false);
  assert.equal(authorizedPublicationReviewer(uid, user, {...scope, canReview: false}, job), false);
  assert.equal(authorizedPublicationReviewer(uid, user, {...scope, taluka: "Anjar"}, job), false);
  assert.equal(authorizedPublicationReviewer(uid, user, {...scope, level: "village", cityVillage: "Another"}, job), false);
  assert.equal(authorizedPublicationReviewer(uid, user, {...scope, level: "district"}, job), true);
});
test("a member cannot approve their own submission or stale revisions", () => {
  assert.equal(isPendingReview(job, uid, approve), true);
  assert.equal(isPendingReview({...job, uid}, uid, approve), false);
  assert.equal(isPendingReview({...job, status: "Approved"}, uid, approve), false);
  assert.equal(isPendingReview({...job, revision: 3}, uid, approve), false);
});
test("death approval requires reviewer evidence confirmation", () => {
  const death = {kind: "death", aadhaar: "12345678", nameOfDeceased: "Example Person",
    date: "10/11/2026", description: "Community notice verified"};
  assert.equal(validForApproval(death, {identityConfirmed: false}), false);
  assert.equal(validForApproval(death, {identityConfirmed: true}), true);
  assert.equal(validForApproval({...death, aadhaar: "123"}, {identityConfirmed: true}), false);
});
test("expired events cannot be approved", () => {
  const event = {kind: "event", title: "Meetup", date: "10/11/2026",
    description: "Community meeting tonight"};
  assert.equal(validForApproval(event, {}, Date.UTC(2026, 10, 13)), false);
  assert.equal(validForApproval({...event, date: "13/11/2026"}, {}, Date.UTC(2026, 10, 12)), true);
});
test("job phone remains private unless explicit author consent", () => {
  assert.equal(jobProjection(job).phone, undefined);
  assert.equal(jobProjection({...job, contactConsent: true}).phone, "9876543210");
  assert.equal(jobProjection({...job, contactConsent: false}).publicPhoneConsent, false);
});
test("public news excludes private identity and contact", () => {
  const news = newsProjection({...job, aadhaar: "12345678", imagePath: "private.jpg"});
  assert.equal(news.status, "Approved");
  assert.equal(news.uid, undefined);
  assert.equal(news.contact, undefined);
  assert.equal(news.aadhaar, undefined);
  assert.equal(news.imagePath, undefined);
});
test("queue returns scoped review information but not author UID", () => {
  const output = queueProjection(job, "job123");
  assert.equal(output.id, "job123");
  assert.equal(output.uid, undefined);
  assert.equal(output.description, job.description);
  assert.equal(queueProjection({...job, status: "Approved"}, "job123"), null);
});
test("review workflow cannot enable on original production project", () => {
  assert.equal(reviewStagingAllowed({GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_ENABLE_PUBLICATION_REVIEW_V2: "true",
    KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"}), false);
  assert.equal(reviewStagingAllowed({GCLOUD_PROJECT: "kmc-sandbox",
    KMC_ENABLE_PUBLICATION_REVIEW_V2: "true",
    KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID: "kmc-sandbox"}), true);
});

test("free-text cannot bypass public contact opt-in with phone or Aadhaar", () => {
  const raw = {...job, description: "Reach 9876543210; document 123456789012"};
  const listed = jobProjection(raw);
  const news = newsProjection(raw);
  assert.equal(listed.description.includes("9876543210"), false);
  assert.equal(news.text.includes("123456789012"), false);
});
