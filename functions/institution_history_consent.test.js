"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {parseInstitutionHistoryRequest, institutionHistoryProjection,
  parseInstitutionContactRequest, verifiedInstitutionContact,
  institutionProjection} = require("./institution_policy");

const OWNER = "member-uid-100";
const OTHER = "member-uid-200";
class HttpsError extends Error {
  constructor(code, message) {super(message); this.code = code;}
}
const original = Module._load;
Module._load = function(id, parent, isMain) {
  if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
  if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Test inject auth");}};
  if (id === "firebase-admin/firestore") return {getFirestore: () => {throw Error("Test inject DB");},
    FieldValue: {serverTimestamp: () => "NOW"}, FieldPath: {documentId: () => "__name__"}};
  return original.call(this, id, parent, isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")]; api = require("./institutions");}
finally {Module._load = original;}
const saved = Object.fromEntries(["GCLOUD_PROJECT", "KMC_ENABLE_INSTITUTIONS_V2",
  "KMC_INSTITUTIONS_STAGING_PROJECT_ID"].map(key => [key, process.env[key]]));
process.env.GCLOUD_PROJECT = "kmc-isolated-step38";
process.env.KMC_ENABLE_INSTITUTIONS_V2 = "true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID = "kmc-isolated-step38";
process.on("exit", () => {for (const [key, value] of Object.entries(saved)) {
  if (value === undefined) delete process.env[key]; else process.env[key] = value;
}});
function profile(uid) {
  return {uid, memberId: uid === OWNER ? "12345678" : "12345679",
    mobile: "9876543210", accountStatus: "active", accountActivated: true,
    phoneOwnershipVerified: true};
}
function identity(uid) {
  return {uid, disabled: false, email: `${uid === OWNER ? "12345678" : "12345679"}@kutchmuslim.com`,
    phoneNumber: "+919876543210", customClaims: {}};
}
function submission(uid, status = "Pending") {
  return {uid, category: "masjids", status, revision: 1,
    values: {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
      contactNo: "9876543210", email: "private@example.com"},
    bilingualFields: {}, rejectReason: status === "Rejected" ? "INVALID" : null};
}
function institution(uid = OWNER) {
  return {name: "Noor Masjid", taluka: "Bhuj", cityVillage: "Madhapar",
    status: "Approved", revision: 1, ownerUid: uid, contactNo: "9876543210",
    email: "private@example.com", publicContactConsent: false};
}
function fixture() {
  const rows = new Map([
    [`users/${OWNER}`, profile(OWNER)], [`users/${OTHER}`, profile(OTHER)],
    ["enterpriseInstitutionSubmissionsV2/one", submission(OWNER)],
    ["enterpriseInstitutionSubmissionsV2/two", submission(OTHER)],
    ["enterpriseInstitutionSubmissionsV2/three", submission(OWNER, "Rejected")],
    ["masjids/community-one", institution()]
  ]);
  const doc = path => ({id: path.split("/").at(-1), path, get: async () => snapshot(path)});
  const snapshot = path => ({id: path.split("/").at(-1), exists: rows.has(path), data: () => rows.get(path)});
  const query = (collection, after = "", limit = 40, predicates = []) => ({
    where: (field, op, value) => {
      assert.equal(op, "=="); return query(collection, after, limit, [...predicates, [field, value]]);
    },
    orderBy: () => query(collection, after, limit, predicates),
    startAfter: cursor => query(collection, cursor, limit, predicates),
    limit: n => query(collection, after, n, predicates),
    get: async () => {
      const docs = [...rows].filter(([path, item]) => path.startsWith(`${collection}/`) &&
        path.slice(collection.length + 1) > after &&
        predicates.every(([field, expected]) => field.split(".").reduce((v, key) => v?.[key], item) === expected))
        .sort(([a], [b]) => a.localeCompare(b)).slice(0, limit)
        .map(([path, item]) => ({id: path.split("/").at(-1), data: () => item}));
      return {docs, size: docs.length};
    }
  });
  const db = {
    collection: name => ({doc: id => doc(`${name}/${id}`), where: (field, op, v) => query(name).where(field, op, v)}),
    runTransaction: async fn => fn({get: async ref => snapshot(ref.path),
      update: (ref, patch) => rows.set(ref.path, {...rows.get(ref.path), ...patch})})
  };
  const auth = {getUser: async uid => identity(uid)};
  const history = api.createListMyInstitutionChangesCallable({db, auth});
  const get = api.createGetMyInstitutionContactConsentCallable({db, auth});
  const set = api.createSetMyInstitutionContactConsentCallable({db, auth});
  const request = (uid, data) => ({auth: uid ? {uid} : null, data});
  return {rows, request, history, get, set};
}

test("owner history validates category, cursor, limit and disallows client-selected UID", () => {
  assert.equal(parseInstitutionHistoryRequest({category: "users", limit: 20}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 21}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 10, uid: OTHER}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 10, cursor: "../"}), null);
  assert.equal(parseInstitutionHistoryRequest({category: "masjids", limit: 20}).limit, 20);
});
test("history projection omits phone, email, reviewer and owner UIDs", () => {
  const item = {...submission(OWNER, "Rejected"), reviewedByUid: OTHER};
  const row = institutionHistoryProjection(item, "one");
  assert.equal(row.status, "Rejected");
  assert.equal(row.rejectReason, "INVALID");
  for (const secret of ["contactNo", "email", "uid", "reviewedByUid", "values"])
    assert.equal(row[secret], undefined);
});
test("history is owner-scoped, includes own rejection reason only", async () => {
  const {history, request} = fixture();
  const result = await history(request(OWNER, {category: "masjids", limit: 20}));
  assert.deepEqual(result.records.map(r => r.id), ["one", "three"]);
  assert.equal(result.records[1].rejectReason, "INVALID");
  assert.equal(result.cursor, null);
});
test("history rejects other-account identity and unauthenticated calls", async () => {
  const {history, request} = fixture();
  await assert.rejects(history(request(null, {category: "masjids", limit: 20})),
    e => e.code === "unauthenticated");
  const result = await history(request(OTHER, {category: "masjids", limit: 20}));
  assert.deepEqual(result.records.map(r => r.id), ["two"]);
});
test("history paginates without disclosing another owner's rows", async () => {
  const {history, request, rows} = fixture();
  for (let i = 0; i < 27; i++) rows.set(`enterpriseInstitutionSubmissionsV2/z-${i.toString().padStart(2,"0")}`,
    submission(OWNER));
  const first = await history(request(OWNER, {category: "masjids", limit: 20}));
  assert.equal(first.records.length, 20);
  assert.equal(first.cursor, "z-17");
  const second = await history(request(OWNER, {category: "masjids", limit: 20, cursor: first.cursor}));
  assert.equal(second.records.length, 9);
  assert.equal(second.cursor, null);
});
test("contact request requires strict fields and consent revision", () => {
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one", uid: OTHER}), null);
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one"}).id, "community-one");
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: -1}, true), null);
  assert.equal(parseInstitutionContactRequest({category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}, true).publicConsent, true);
});
test("public institution projection never exposes email and hides unconsented phone", () => {
  const row = institutionProjection(institution(), "community-one", "masjids");
  assert.equal(row.email, undefined);
  assert.equal(row.contactNo, undefined);
});
test("verified phone must exactly match the authenticated owner's phone", () => {
  assert.equal(verifiedInstitutionContact(OWNER, identity(OWNER), institution()), true);
  assert.equal(verifiedInstitutionContact(OWNER, identity(OWNER), {...institution(), contactNo: "9999999999"}), false);
  assert.equal(verifiedInstitutionContact(OWNER, identity(OTHER), institution()), false);
});
test("only owner can read consent state, never actual contact number", async () => {
  const {get, request} = fixture();
  const state = await get(request(OWNER, {category: "masjids", id: "community-one"}));
  assert.deepEqual(state, {publicConsent: false, verifiedContact: true, hasContact: true, consentRevision: 0});
  await assert.rejects(get(request(OTHER, {category: "masjids", id: "community-one"})),
    e => e.code === "permission-denied");
});
test("owner can publish verified phone, then revoke consent", async () => {
  const {set, request, rows} = fixture();
  const published = await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}));
  assert.equal(published.consentRevision, 1);
  assert.equal(institutionProjection(rows.get("masjids/community-one"), "community-one", "masjids").contactNo, "9876543210");
  await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 1}));
  assert.equal(institutionProjection(rows.get("masjids/community-one"), "community-one", "masjids").contactNo, undefined);
});
test("unverified institution phone cannot be published, even by its owner", async () => {
  const {set, request, rows} = fixture();
  rows.set("masjids/community-one", {...institution(), contactNo: "9999999999"});
  await assert.rejects(set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0})), e => e.code === "permission-denied");
});
test("non-owner cannot change consent, even for revocation", async () => {
  const {set, request} = fixture();
  await assert.rejects(set(request(OTHER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 0})), e => e.code === "permission-denied");
});
test("stale revision cannot overwrite newer consent", async () => {
  const {set, request} = fixture();
  await set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: true, consentRevision: 0}));
  await assert.rejects(set(request(OWNER, {category: "masjids", id: "community-one",
    publicConsent: false, consentRevision: 0})), e => e.code === "failed-precondition");
});
test("staging-only services refuse production project", async () => {
  const {history, request} = fixture();
  const prior = process.env.GCLOUD_PROJECT;
  try {
    process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
    await assert.rejects(history(request(OWNER, {category: "masjids", limit: 20})),
      e => e.code === "failed-precondition");
  } finally {process.env.GCLOUD_PROJECT = prior;}
});

test("Trust history remains owner-only and never includes confidential contacts", async () => {
  const {history,request,rows} = fixture();
  rows.set("enterpriseInstitutionSubmissionsV2/trust-one",{
    ...submission(OWNER,"Approved"),category:"trusts",institutionId:"trust-one"});
  rows.set("enterpriseInstitutionSubmissionsV2/trust-other",{
    ...submission(OTHER,"Rejected"),category:"trusts",institutionId:"trust-other"});
  const myRows=await history(request(OWNER,{category:"trusts",limit:20}));
  assert.deepEqual(myRows.records.map(r=>r.id),["trust-one"]);
  for(const secret of ["uid","ownerUid","contactNo","email","values"])
    assert.equal(myRows.records[0][secret],undefined);
  const otherRows=await history(request(OTHER,{category:"trusts",limit:20}));
  assert.deepEqual(otherRows.records.map(r=>r.id),["trust-other"]);
  assert.equal(otherRows.records[0].rejectReason,"INVALID");
});
test("Only Trust owner may read private public-phone consent", async () => {
  const {get,request,rows}=fixture();
  rows.set("trusts/trust-one",{...institution(OWNER),registrationNo:"TR-2026-87"});
  const result=await get(request(OWNER,{category:"trusts",id:"trust-one"}));
  assert.equal(result.publicConsent,false);
  await assert.rejects(get(request(OTHER,{category:"trusts",id:"trust-one"})),e=>e.code==="permission-denied");
});
