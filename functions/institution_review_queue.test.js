"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {parseInstitutionQueueRequest, institutionQueueReviewer,
  institutionQueueProjection} = require("./institution_policy");

const REVIEWER = "reviewer-uid-300";
const OWNER = "member-uid-301";
const OTHER = "member-uid-302";
class HttpsError extends Error {
  constructor(code, message) {super(message); this.code = code;}
}
const original = Module._load;
Module._load = function(id, parent, isMain) {
  if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
  if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject auth");}};
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => {throw Error("Inject db");},
    FieldValue: {serverTimestamp: () => "NOW"},
    FieldPath: {documentId: () => "__name__"}
  };
  return original.call(this, id, parent, isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")]; api = require("./institutions");}
finally {Module._load = original;}
const scope = {status: "active", canReview: true, level: "taluka", taluka: "Bhuj"};
const identity = uid => ({uid, disabled: false, phoneNumber: "+919876543210",
  email: `${uid === REVIEWER ? "12345679" : "12345678"}@kutchmuslim.com`,
  customClaims: uid === REVIEWER ? {communityInstitutionReviewer: true} : {}});
const profile = uid => ({uid, memberId: uid === REVIEWER ? "12345679" : "12345678",
  mobile: "9876543210", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true});
const saved = Object.fromEntries(["GCLOUD_PROJECT", "KMC_ENABLE_INSTITUTIONS_V2",
  "KMC_INSTITUTIONS_STAGING_PROJECT_ID"].map(k => [k, process.env[k]]));
process.env.GCLOUD_PROJECT = "kmc-isolated-step37";
process.env.KMC_ENABLE_INSTITUTIONS_V2 = "true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID = "kmc-isolated-step37";
process.on("exit", () => {for (const [key, value] of Object.entries(saved)) {
  if (value === undefined) delete process.env[key]; else process.env[key] = value;
}});

function item(uid = OWNER, village = "Madhapar", category = "masjids") {
  return {uid, category, status: "Pending", revision: 1,
    values: {name: "Noor Masjid", taluka: "Bhuj", cityVillage: village,
      contactNo: "9876543210", email: "private@example.com", fajrJamat: "05:45 AM"},
    bilingualFields: {}, institutionId: null};
}
function fixture() {
  const data = new Map([
    [`users/${REVIEWER}`, profile(REVIEWER)],
    [`users/${OWNER}`, profile(OWNER)],
    [`enterpriseInstitutionReviewerScopesV2/${REVIEWER}`, {...scope}]
  ]);
  const snap = path => ({exists: data.has(path), data: () => data.get(path)});
  const query = (collection, after = "", limit = 40, predicates = []) => ({
    get: async () => {
      const docs = [...data].filter(([path, row]) => path.startsWith(`${collection}/`) &&
        path.slice(collection.length + 1) > after && predicates.every(([field, expected]) =>
          field.split(".").reduce((value, key) => value?.[key], row) === expected))
        .sort(([a], [b]) => a.localeCompare(b)).slice(0, limit)
        .map(([path, value]) => ({id: path.split("/").at(-1), data: () => value}));
      return {docs, size: docs.length};
    },
    where: (field, op, value) => {
      assert.equal(op, "==");
      return query(collection, after, limit, [...predicates, [field, value]]);
    },
    orderBy: () => query(collection, after, limit, predicates),
    startAfter: cursor => query(collection, cursor, limit, predicates),
    limit: size => query(collection, after, size, predicates)
  });
  const db = {collection: name => ({
    doc: id => ({get: async () => snap(`${name}/${id}`)}),
    where: (field, op, value) => query(name).where(field, op, value),
    orderBy: () => query(name)
  })};
  const auth = {getUser: async uid => identity(uid)};
  const callable = api.createListPendingInstitutionChangesCallable({db, auth});
  const list = (uid = REVIEWER, category = "masjids", cursor = "", limit = 20) =>
    callable({auth: {uid}, data: {category, cursor, limit}});
  return {list, data};
}

test("queue rejects arbitrary collection, invalid cursor and excessive page size", () => {
  assert.equal(parseInstitutionQueueRequest({category: "users", limit: 20}), null);
  assert.equal(parseInstitutionQueueRequest({category: "masjids", limit: 21}), null);
  assert.equal(parseInstitutionQueueRequest({category: "masjids", limit: 2, cursor: "../../"}), null);
  assert.equal(parseInstitutionQueueRequest({category: "masjids", limit: 2, uid: OWNER}), null);
  assert.equal(parseInstitutionQueueRequest({category: "masjids", limit: 2}).cursor, "");
});
test("queue reviewer requires active scope, correct claim and scope attributes", () => {
  assert.equal(institutionQueueReviewer(REVIEWER, identity(REVIEWER), scope), true);
  assert.equal(institutionQueueReviewer(REVIEWER, identity(OWNER), scope), false);
  assert.equal(institutionQueueReviewer(REVIEWER, {...identity(REVIEWER), disabled: true}, scope), false);
  assert.equal(institutionQueueReviewer(REVIEWER, identity(REVIEWER), {...scope, canReview: false}), false);
  assert.equal(institutionQueueReviewer(REVIEWER, identity(REVIEWER), {...scope, level: "village", cityVillage: ""}), false);
});
test("safe queue projection excludes private contact, email and author UID", () => {
  const projected = institutionQueueProjection(item(), "doc-1");
  assert.equal(projected.name, "Noor Masjid");
  assert.equal(projected.contactNo, undefined);
  assert.equal(projected.email, undefined);
  assert.equal(projected.uid, undefined);
  assert.equal(projected.contactProvided, true);
  assert.equal(projected.revision, 1);
});
test("unauthenticated and non-reviewer identities cannot enumerate queue", async () => {
  const {list} = fixture();
  await assert.rejects(list(OWNER), error => error.code === "permission-denied");
  await assert.rejects(list(""), error => error.code === "unauthenticated");
});
test("queue returns only pending items within active reviewer scope; no self-review", async () => {
  const {list, data} = fixture();
  data.set("enterpriseInstitutionSubmissionsV2/doc-01", item(OWNER));
  data.set("enterpriseInstitutionSubmissionsV2/doc-02", item(OWNER, "Mandvi"));
  data.get("enterpriseInstitutionSubmissionsV2/doc-02").values.taluka = "Mandvi";
  data.set("enterpriseInstitutionSubmissionsV2/doc-03", item(REVIEWER));
  data.set("enterpriseInstitutionSubmissionsV2/doc-04", {...item(OWNER), status: "Approved"});
  data.set("enterpriseInstitutionSubmissionsV2/doc-05", item(OTHER, "Madhapar", "madresas"));
  const result = await list();
  assert.deepEqual(result.records.map(row => row.id), ["doc-01"]);
  assert.equal(result.cursor, null);
});
test("village reviewer only sees own village and revocation immediately denies queue", async () => {
  const {list, data} = fixture();
  const key = `enterpriseInstitutionReviewerScopesV2/${REVIEWER}`;
  data.set(key, {...scope, level: "village", cityVillage: "Madhapar"});
  data.set("enterpriseInstitutionSubmissionsV2/doc-01", item(OWNER, "Madhapar"));
  data.set("enterpriseInstitutionSubmissionsV2/doc-02", item(OWNER, "Bhuj"));
  assert.deepEqual((await list()).records.map(r => r.id), ["doc-01"]);
  data.set(key, {...scope, status: "revoked"});
  await assert.rejects(list(), error => error.code === "permission-denied");
});
test("indexed scoped queue paginates matching submissions by cursor", async () => {
  const {list, data} = fixture();
  for (let i = 0; i < 41; i++) {
    const docId = `doc-${String(i).padStart(2, "0")}`;
    data.set(`enterpriseInstitutionSubmissionsV2/${docId}`, item(OWNER));
  }
  data.set("enterpriseInstitutionSubmissionsV2/doc-41", {...item(OWNER), status: "Rejected"});
  const first = await list();
  assert.equal(first.records.length, 20);
  assert.equal(first.cursor, "doc-19");
  const second = await list(REVIEWER, "masjids", first.cursor);
  assert.equal(second.records.length, 20);
  assert.equal(second.cursor, "doc-39");
  const third = await list(REVIEWER, "masjids", second.cursor);
  assert.deepEqual(third.records.map(r => r.id), ["doc-40"]);
  assert.equal(third.cursor, null);
});
test("production project cannot enumerate reviewer queue", async () => {
  const {list} = fixture();
  const previous = process.env.GCLOUD_PROJECT;
  try {
    process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
    await assert.rejects(list(), error => error.code === "failed-precondition");
  } finally {process.env.GCLOUD_PROJECT = previous;}
});
