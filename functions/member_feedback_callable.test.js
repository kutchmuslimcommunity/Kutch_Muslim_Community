"use strict";

// In-memory callable contract tests. Firebase Rules Emulator must still run separately.
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const uid = "member-uid-100";
const mobile = "9876543210";
const auth = {getUser: async id => ({uid: id, disabled: false,
  email: "12345678@kutchmuslim.com", phoneNumber: `+91${mobile}`})};
const original = Module._load;
Module._load = function(id, parent, isMain) {
  if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
  if (id === "firebase-admin/auth") return {getAuth: () => auth};
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => {throw Error("Inject test Firestore");},
    FieldPath: {documentId: () => "__name__"},
    FieldValue: {serverTimestamp: () => "SERVER_TIME"}
  };
  return original.call(this, id, parent, isMain);
};
let handlers;
try {
  delete require.cache[require.resolve("./member_feedback")];
  handlers = require("./member_feedback");
} finally { Module._load = original; }

function fakeDb() {
  const data = new Map();
  data.set(`users/${uid}`, {
    uid, memberId: "12345678", mobile, name: "Example", surname: "Member",
    accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true
  });
  let index = 0;
  const snap = path => ({
    id: path.split("/").at(-1), exists: data.has(path),
    data: () => data.get(path)
  });
  const document = path => ({path, id: path.split("/").at(-1), get: async () => snap(path)});
  const collection = name => ({
    doc: id => document(`${name}/${id || `feedback-${++index}`}`),
    where: (field, op, value) => {
      assert.equal(field, "userId"); assert.equal(op, "==");
      return {
        orderBy: () => ({
          startAfter: cursor => query(cursor),
          limit: n => listing(value, "", n)
        })
      };
      function query(cursor) { return {limit: n => listing(value, cursor, n)}; }
    }
  });
  function listing(owner, cursor, count) {
    return {get: async () => {
      const docs = [...data.entries()].filter(([path, d]) =>
        path.startsWith("feedback_tickets/") && d.userId === owner &&
        path.split("/").at(-1) > cursor).sort(([a], [b]) => a.localeCompare(b))
        .slice(0, count).map(([path, doc]) => ({id: path.split("/").at(-1),data: () => doc}));
      return {docs, size: docs.length};
    }};
  }
  const db = {
    collection,
    runTransaction: async callback => callback({
      get: async ref => snap(ref.path),
      create: (ref, fields) => {assert.equal(data.has(ref.path), false);data.set(ref.path, fields);},
      set: (ref, fields) => data.set(ref.path, fields)
    })
  };
  return {db, data};
}
const request = (data, account = uid) => ({data, auth: {uid: account}});
const previousEnv = {
  GCLOUD_PROJECT: process.env.GCLOUD_PROJECT,
  KMC_ENABLE_FEEDBACK_V2: process.env.KMC_ENABLE_FEEDBACK_V2,
  KMC_FEEDBACK_STAGING_PROJECT_ID: process.env.KMC_FEEDBACK_STAGING_PROJECT_ID
};
process.env.GCLOUD_PROJECT = "kmc-safe-staging";
process.env.KMC_ENABLE_FEEDBACK_V2 = "true";
process.env.KMC_FEEDBACK_STAGING_PROJECT_ID = "kmc-safe-staging";
process.on("exit", () => {
  for (const [name, value] of Object.entries(previousEnv)) {
    if (value === undefined) delete process.env[name]; else process.env[name] = value;
  }
});

test("callable derives identity, escalation and metadata from server profile", async () => {
  const {db, data} = fakeDb();
  const submit = handlers.createSubmitFeedbackCallable({db, auth});
  const result = await submit(request({category: "Complaint against an admin", message: "Please investigate this issue"}));
  assert.equal(result.status, "New");
  const ticket = data.get(`feedback_tickets/${result.id}`);
  assert.equal(ticket.userId, uid);
  assert.equal(ticket.memberId, "12345678");
  assert.equal(ticket.assignedLevel, "Master");
  assert.deepEqual(ticket.replies, []);
  assert.ok(!Object.hasOwn(ticket, "phone"));
});

test("callable refuses spoofed fields and mismatched account", async () => {
  const {db} = fakeDb();
  const submit = handlers.createSubmitFeedbackCallable({db, auth});
  await assert.rejects(submit(request({category:"Suggestion", message:"Please review this issue", userId:"other"})),
    error => error.code === "invalid-argument");
  await assert.rejects(submit(request({category:"Suggestion", message:"Please review this issue"}, "not-authorized")),
    error => error.code === "permission-denied");
});

test("callable rate-limits a member after five submissions", async () => {
  const {db} = fakeDb();
  const submit = handlers.createSubmitFeedbackCallable({db, auth});
  for (let n = 0; n < 5; n++) {
    await submit(request({category:"Suggestion",message:`Please improve feature number ${n}`}));
  }
  await assert.rejects(submit(request({category:"Suggestion",message:"Please improve another feature"})),
    error => error.code === "resource-exhausted");
});

test("list callable shows only current member and safe response fields", async () => {
  const {db, data} = fakeDb();
  data.set("feedback_tickets/ticket-a", {userId:uid, category:"Suggestion", status:"New",
    message:"My own community feedback",memberId:"12345678",assignedLevel:"Master",
    replies:[{message:"We are reviewing",internalSecret:"do-not-leak"}]});
  data.set("feedback_tickets/ticket-b", {userId:"someone-else", category:"Complaint",
    status:"New",message:"Private complaint"});
  const list = handlers.createListMyFeedbackCallable({db, auth});
  const result = await list(request({limit:20}));
  assert.equal(result.records.length, 1);
  assert.equal(result.records[0].id, "ticket-a");
  assert.equal(result.records[0].memberId, undefined);
  assert.equal(result.records[0].assignedLevel, undefined);
  assert.deepEqual(result.records[0].replies,[{message:"We are reviewing"}]);
});

test("feedback callable stores reviewed text and only returns it to its owner", async () => {
  const {db} = fakeDb();
  const submit = handlers.createSubmitFeedbackCallable({db, auth});
  const list = handlers.createListMyFeedbackCallable({db, auth});
  const message = "Please improve community support";
  const bilingualFields = {message: {originalText: message, nameEn: message,
    nameGu: "સમુદાય સહાય સુધારો", sourceLanguage: "en", counterpartStatus: "manual"}};
  await submit(request({category:"Suggestion",message,bilingualFields}));
  const result = await list(request({limit:20}));
  assert.equal(result.records[0].message,message);
  assert.deepEqual(result.records[0].bilingualFields,bilingualFields);
  assert.equal(result.records[0].memberId,undefined);
  assert.equal(result.records[0].assignedLevel,undefined);
});

test("identical feedback retry has exactly one ticket and charges quota once", async () => {
  const {db,data}=fakeDb();
  const submit=handlers.createSubmitFeedbackCallable({db,auth});
  const requestId="2a3b4c5d-1234-4abc-8def-1234567890ab";
  const payload={category:"Suggestion",message:"Please update community information",requestId};
  const a=await submit(request(payload));
  const b=await submit(request(payload));
  assert.deepEqual(a,b);
  assert.equal([...data.keys()].filter(key=>key.startsWith("feedback_tickets/")).length,1);
  assert.equal(data.get(`enterpriseMemberFeedbackLimitsV2/${uid}`).count,1);
  await assert.rejects(submit(request({...payload,message:"Please change a different thing"})),
    error=>error.code==="already-exists");
});
