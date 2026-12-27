"use strict";
// Exercising actual callable functions against an in-memory transactional store.
// This does NOT replace Firebase Emulator, Auth/App Check, or real-device testing.
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {constructor(code, message) {super(message); this.code = code;}}
const reviewerUid = "mod001234";
const authorUid = "author001234";
const auth = {getUser: async uid => ({uid, disabled: false,
  email: "87654321@kutchmuslim.com", phoneNumber: "+919876543210",
  customClaims: {communityPublicationReviewer: true}})};
function functions() {
  const original = Module._load;
  Module._load = function(id, parent, main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => auth};
    if (id === "firebase-admin/firestore") return {
      getFirestore: () => {throw Error("DB must be injected");},
      FieldPath: {documentId: () => "__name__"},
      FieldValue: {serverTimestamp: () => "SERVER_TIME"}
    };
    return original.call(this, id, parent, main);
  };
  try {
    delete require.cache[require.resolve("./publication_review")];
    return require("./publication_review");
  } finally {Module._load = original;}
}
const {createReviewPublicationCallable, createListPendingPublicationsCallable} = functions();
function dbFixture(kind = "job") {
  const docs = new Map();
  const item = {uid: authorUid, kind, status: "Pending", revision: 1,
    taluka: "Bhuj", cityVillage: "Madhapar", description: "Approved community announcement",
    title: "Driver required", company: "ABC", location: "Bhuj",
    contact: "9876543210", contactConsent: false};
  if (kind === "death") Object.assign(item, {aadhaar: "12345678", nameOfDeceased: "Example Person", date: "10/11/2026"});
  if (kind === "event") Object.assign(item, {date: "31/12/2026"});
  docs.set("enterpriseCommunitySubmissionsV2/submission01", item);
  docs.set("enterprisePublicationReviewerScopesV2/" + reviewerUid,
    {status: "active", canReview: true, kinds: ["job", "death", "event"], level: "taluka", taluka: "Bhuj"});
  docs.set("enterpriseCensusMembersV2/12345678", {memberId: "12345678", status: "approved", isAlive: true, name: "Example Person"});
  docs.set(`users/${reviewerUid}`, {uid: reviewerUid, memberId: "87654321",mobile: "9876543210",
    accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
  const snap = path => ({id: path.split("/").at(-1), exists: docs.has(path),
    data: () => docs.get(path) && structuredClone(docs.get(path))});
  const ref = path => ({path, id: path.split("/").at(-1), get: async () => snap(path)});
  let auditSequence = 0;
  const collection = path => ({
    doc: id => ref(`${path}/${id ?? `audit_${++auditSequence}`}`),
    where: (k, op, v) => {
      const state = {conditions: [[k,v]], cursor:"", limit:100};
      const query = {
        where: (key, operation, value) => {state.conditions.push([key,value]);return query;},
        orderBy: () => query,
        startAfter: cursor => {state.cursor = cursor; return query;},
        limit: n => {state.limit = n; return query;},
        get: async () => {
          const rows = [...docs.keys()].filter(k => k.startsWith(`${path}/`) &&
            !k.slice(path.length + 1).includes("/"))
            .filter(k => k.split("/").at(-1) > state.cursor)
            .map(k => ({id:k.split("/").at(-1), data:()=>structuredClone(docs.get(k))}))
            .filter(v => state.conditions.every(([field,value]) => v.data()[field] === value))
            .sort((a,b) => a.id.localeCompare(b.id)).slice(0,state.limit);
          return {docs:rows, size:rows.length};
        }
      };
      return query;
    }
  });
  const db = {collection, runTransaction: async callback => {
    const operations = [];
    const tx = {
      get: async r => snap(r.path),
      set: (r,data) => operations.push(()=>docs.set(r.path,data)),
      update: (r, changes) => operations.push(() => {
        assert.ok(docs.has(r.path)); docs.set(r.path, {...docs.get(r.path),...changes});
      }),
      create: (r, data) => operations.push(() => {
        assert.equal(docs.has(r.path),false,`duplicate ${r.path}`); docs.set(r.path,data);
      })
    };
    const output = await callback(tx);
    for(const op of operations) op();
    return output;
  }};
  return {docs, db};
}
function stage(run) {
  const names = ["GCLOUD_PROJECT", "GOOGLE_CLOUD_PROJECT", "KMC_ENABLE_PUBLICATION_REVIEW_V2", "KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID"];
  const previous = Object.fromEntries(names.map(key => [key, process.env[key]]));
  process.env.GCLOUD_PROJECT = "kmc-step21-sandbox";
  delete process.env.GOOGLE_CLOUD_PROJECT;
  process.env.KMC_ENABLE_PUBLICATION_REVIEW_V2 = "true";
  process.env.KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID = "kmc-step21-sandbox";
  return Promise.resolve().then(run).finally(() => {
    for(const key of names) if(previous[key] === undefined) delete process.env[key]; else process.env[key] = previous[key];
  });
}
const request = (data, uid = reviewerUid) => ({data, auth: uid ? {uid} : null});
test("approved job creates Home and Jobs projections atomically", () => stage(async () => {
  const fixture = dbFixture();
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  const response = await handler(request({id:"submission01",revision:1,action:"approve"}));
  assert.equal(response.status,"Approved");
  assert.equal(fixture.docs.get("enterpriseCommunitySubmissionsV2/submission01").status,"Approved");
  assert.equal(fixture.docs.get("news/community_submission01").status,"Approved");
  assert.equal(fixture.docs.get("enterprisePublicListingsV2/publication_submission01").approved,true);
  assert.equal(fixture.docs.get("enterprisePublicListingsV2/publication_submission01").phone,undefined);
}));
test("reviewer cannot approve twice or act on stale revision", () => stage(async () => {
  const fixture = dbFixture();
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"approve"}));
  const after = fixture.docs.size;
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve"})),
    e => e.code === "failed-precondition");
  assert.equal(fixture.docs.size, after); // no extra review, projection or journal event
}));
test("review rejects self-approval, wrong scope and absent permission", () => stage(async () => {
  const fixture = dbFixture();
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  fixture.docs.get("enterpriseCommunitySubmissionsV2/submission01").uid = reviewerUid;
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve"})),
    e => e.code === "failed-precondition");
  fixture.docs.get("enterpriseCommunitySubmissionsV2/submission01").uid = authorUid;
  fixture.docs.get("enterprisePublicationReviewerScopesV2/"+reviewerUid).taluka = "Anjar";
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve"})),
    e => e.code === "permission-denied");
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve"}, null)),
    e => e.code === "unauthenticated");
  assert.equal(fixture.docs.has("news/community_submission01"), false);
}));
test("rejection records reason but does not create public content", () => stage(async () => {
  const fixture = dbFixture();
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"reject",reason:"UNVERIFIED"}));
  assert.equal(fixture.docs.get("enterpriseCommunitySubmissionsV2/submission01").status,"Rejected");
  assert.equal(fixture.docs.has("news/community_submission01"),false);
}));
test("death approval requires confirmed evidence and approved member", () => stage(async () => {
  const fixture = dbFixture("death");
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve"})),
    e => e.code === "failed-precondition");
  fixture.docs.delete("enterpriseCensusMembersV2/12345678");
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true})),
    e => e.code === "failed-precondition");
  fixture.docs.set("enterpriseCensusMembersV2/12345678",{memberId:"12345678",status:"approved"});
  await handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true}));
  assert.equal(fixture.docs.get("news/community_submission01").type,"death");
  const census = fixture.docs.get("enterpriseCensusMembersV2/12345678");
  assert.equal(census.isAlive, false);
  assert.equal(census.deathDate, "10/11/2026");
  assert.equal(census.deathNoticeSubmissionId, "submission01");
  assert.equal(census.deathVerifiedByUid, reviewerUid);
}));

test("approved death updates the linked profile without deleting family records", () => stage(async () => {
  const fixture = dbFixture("death");
  fixture.docs.get("enterpriseCensusMembersV2/12345678").uid = "person_uid";
  fixture.docs.set("users/person_uid", {uid: "person_uid", memberId: "12345678", censusMemberId: "12345678", isAlive: true});
  const handler = createReviewPublicationCallable({db: fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true}));
  assert.equal(fixture.docs.get("enterpriseCensusMembersV2/12345678").isAlive, false);
  assert.equal(fixture.docs.get("users/person_uid").isAlive, false);
  assert.equal(fixture.docs.get("enterpriseCensusMembersV2/12345678").name, "Example Person");
  assert.equal(fixture.docs.has("news/community_submission01"), true);
}));

test("death approval fails closed on an inconsistent linked-account identity", () => stage(async () => {
  const fixture = dbFixture("death");
  fixture.docs.get("enterpriseCensusMembersV2/12345678").uid = "person_uid";
  fixture.docs.set("users/person_uid", {uid:"person_uid", censusMemberId:"87654321"});
  const handler = createReviewPublicationCallable({db:fixture.db, auth});
  await assert.rejects(() => handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true})),
    e => e.code === "failed-precondition");
  assert.equal(fixture.docs.get("enterpriseCensusMembersV2/12345678").isAlive, true);
  assert.equal(fixture.docs.has("news/community_submission01"), false);
}));

test("re-review of an existing death keeps the original recorded date", () => stage(async () => {
  const fixture = dbFixture("death");
  fixture.docs.set("enterpriseCensusMembersV2/12345678", {
    memberId:"12345678", name:"Example Person", status:"approved", isAlive:false,
    deathDate:"09/11/2026", deathNoticeSubmissionId:"older_notice"
  });
  const handler = createReviewPublicationCallable({db:fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true}));
  const census = fixture.docs.get("enterpriseCensusMembersV2/12345678");
  assert.equal(census.deathDate, "09/11/2026");
  assert.equal(census.deathNoticeSubmissionId, "older_notice");
}));
test("existing deceased census status also corrects an active linked user", () => stage(async () => {
  const fixture = dbFixture("death");
  fixture.docs.set("enterpriseCensusMembersV2/12345678", {
    memberId:"12345678", name:"Example Person", status:"approved", uid:"person_uid",
    isAlive:false, deathDate:"09/11/2026"
  });
  fixture.docs.set("users/person_uid", {uid:"person_uid", censusMemberId:"12345678", isAlive:true});
  const handler = createReviewPublicationCallable({db:fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true}));
  assert.equal(fixture.docs.get("enterpriseCensusMembersV2/12345678").deathDate,"09/11/2026");
  assert.equal(fixture.docs.get("users/person_uid").isAlive,false);
  assert.equal(fixture.docs.get("users/person_uid").deathDate,"09/11/2026");
}));

test("rejected death never affects Community Population", () => stage(async () => {
  const fixture = dbFixture("death");
  const handler = createReviewPublicationCallable({db:fixture.db, auth});
  await handler(request({id:"submission01",revision:1,action:"reject",reason:"UNVERIFIED"}));
  assert.equal(fixture.docs.get("enterpriseCensusMembersV2/12345678").isAlive,true);
}));

test("pending queue scopes and excludes own submissions", () => stage(async () => {
  const fixture = dbFixture();
  fixture.docs.set("enterpriseCommunitySubmissionsV2/other_submission",{
    ...fixture.docs.get("enterpriseCommunitySubmissionsV2/submission01"),uid:reviewerUid});
  const handler = createListPendingPublicationsCallable({db:fixture.db,auth});
  const output = await handler(request({kind:"job",limit:10}));
  assert.equal(output.records.length,1);
  assert.equal(output.records[0].id,"submission01");
}));

// Production environment strings, but the database and authentication are synthetic fixtures.
test("production review approves jobs but blocks death mutation until reconciliation release", async()=>{
 const flags={GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_PUBLICATIONS_V2_PRODUCTION:"true",KMC_PUBLICATIONS_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",KMC_ENABLE_PUBLICATION_REVIEW_V2_PRODUCTION:"true",KMC_PUBLICATION_REVIEW_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45"};
 const names=[...Object.keys(flags),"GOOGLE_CLOUD_PROJECT"];
 const old=Object.fromEntries(names.map(k=>[k,process.env[k]]));
 try {
   Object.assign(process.env,flags);delete process.env.GOOGLE_CLOUD_PROJECT;
   const job=dbFixture();const jobResult=await createReviewPublicationCallable({db:job.db,auth})(request({id:"submission01",revision:1,action:"approve"}));
   assert.equal(jobResult.status,"Approved");
   const death=dbFixture("death");const before=structuredClone([...death.docs]);
   await assert.rejects(createReviewPublicationCallable({db:death.db,auth})(request({id:"submission01",revision:1,action:"approve",identityConfirmed:true})),{code:"failed-precondition"});
   assert.deepEqual([...death.docs],before);
 } finally {for(const k of names) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];}
});

 test("review writes an owner-scoped journal event atomically",()=>stage(async()=>{
 const f=dbFixture("job");
 await createReviewPublicationCallable({db:f.db,auth})(request({id:"submission01",revision:1,action:"approve"}));
 const root=`enterprisePublicationSyncV1/${authorUid}/kinds/job`;
 assert.equal(f.docs.get(root).sequence,1);
 const event=f.docs.get(`${root}/events/000000000000001`);
 assert.equal(event.id,"submission01");assert.equal(event.record,undefined);
 assert.equal(f.docs.get("enterpriseCommunitySubmissionsV2/submission01").status,"Approved");
 }));
