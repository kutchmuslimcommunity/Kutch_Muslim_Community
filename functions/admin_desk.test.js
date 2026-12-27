"use strict";

const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const policy = require("./admin_desk_policy");

const MASTER = "founder-uid-001";
const ADMIN = "admin-uid-002";
const SUB = "subadmin-uid-003";
const OTHER = "admin-uid-004";
const MOBILE = "9876543210";
const founder = {uid: MASTER, memberId: policy.FOUNDER, status: "active",
  role: "master", level: "community", samaj: "", taluka: "", cityVillage: "",
  protectedFounder: true};
const admin = {uid: ADMIN, memberId: "12345678", status: "active", role: "admin",
  level: "taluka", samaj: "Samaj A", taluka: "Bhuj", cityVillage: ""};
const sub = {uid: SUB, memberId: "12345679", status: "active", role: "subadmin",
  level: "village", samaj: "Samaj A", taluka: "Bhuj", cityVillage: "Madhapar"};
const outside = {uid: OTHER, memberId: "12345680", status: "active", role: "admin",
  level: "taluka", samaj: "Samaj A", taluka: "Mandvi", cityVillage: ""};
const authUser = assignment => ({uid: assignment.uid, disabled: false,
  phoneNumber: `+91${MOBILE}`, email: `${assignment.memberId}@kutchmuslim.com`,
  customClaims: {communityAdminDeskV2: true}});
const profile = assignment => ({uid: assignment.uid, memberId: assignment.memberId,
  mobile: MOBILE, accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true});

function mockBackend() {
  class HttpsError extends Error {
    constructor(code, message) {super(message); this.code = code;}
  }
  const original = Module._load;
  Module._load = function(id, parent, isMain) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject auth");}};
    if (id === "firebase-admin/firestore") return {
      getFirestore: () => {throw Error("Inject db");},
      FieldPath: {documentId: () => "__name__"}
    };
    return original.call(this, id, parent, isMain);
  };
  try {delete require.cache[require.resolve("./admin_desk")]; return require("./admin_desk");}
  finally {Module._load = original;}
}
const callableApi = mockBackend();

function fixture() {
  const data = new Map();
  const accounts = new Map();
  for (const assignment of [founder, admin, sub, outside]) {
    data.set(`enterpriseAdminAuthorityV2/${assignment.uid}`, {...assignment});
    data.set(`users/${assignment.uid}`, profile(assignment));
    accounts.set(assignment.uid, authUser(assignment));
  }
  const snap = path => ({exists: data.has(path), data: () => data.get(path)});
  const query = (collection, after = "", limit = 40, filters = []) => ({
    where: (field, operator, value) => {
      assert.equal(operator, "==");
      return query(collection, after, limit, [...filters, [field, value]]);
    },
    orderBy: () => query(collection, after, limit, filters),
    startAfter: value => query(collection, value, limit, filters),
    limit: value => query(collection, after, value, filters),
    get: async () => {
      const docs = [...data].filter(([path, row]) => path.startsWith(`${collection}/`) &&
        path.slice(collection.length + 1) > after && filters.every(([field, expected]) => row[field] === expected))
        .sort(([a], [b]) => a.localeCompare(b)).slice(0, limit)
        .map(([path, row]) => ({id: path.split("/").at(-1), data: () => row}));
      return {docs, size: docs.length};
    }
  });
  const db = {collection: name => ({
    doc: id => ({get: async () => snap(`${name}/${id}`)}),
    where: (field, op, value) => query(name).where(field, op, value)
  })};
  const auth = {getUser: async uid => {
    if (!accounts.has(uid)) throw Error("User not found");
    return accounts.get(uid);
  }};
  const list = callableApi.createAdminDeskListCallable({db, auth});
  const request = (uid = MASTER, args = {limit:20}) => list({auth: uid ? {uid} : null, data: args});
  return {data, accounts, request};
}

const saved = Object.fromEntries(["GCLOUD_PROJECT", "KMC_ENABLE_ADMIN_DESK_V2",
  "KMC_ADMIN_STAGING_PROJECT_ID"].map(name => [name, process.env[name]]));
process.env.GCLOUD_PROJECT = "kmc-admin-test-staging";
process.env.KMC_ENABLE_ADMIN_DESK_V2 = "true";
process.env.KMC_ADMIN_STAGING_PROJECT_ID = "kmc-admin-test-staging";
process.on("exit", () => {for (const [name, value] of Object.entries(saved)) {
  if (value === undefined) delete process.env[name]; else process.env[name] = value;
}});

test("staging gate rejects production and mismatched staging IDs", () => {
  assert.equal(policy.adminStagingAllowed({GCLOUD_PROJECT: "kutchmuslimcommunity-12f45",
    KMC_ADMIN_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45", KMC_ENABLE_ADMIN_DESK_V2: "true"}), false);
  assert.equal(policy.adminStagingAllowed({GCLOUD_PROJECT: "stage-a",
    KMC_ADMIN_STAGING_PROJECT_ID: "stage-b", KMC_ENABLE_ADMIN_DESK_V2: "true"}), false);
});
test("authenticated authority requires activated account, token claim and server record", () => {
  assert.equal(policy.authorizedAdmin(ADMIN, authUser(admin), profile(admin), admin), true);
  assert.equal(policy.authorizedAdmin(ADMIN, {...authUser(admin), customClaims:{}}, profile(admin), admin), false);
  assert.equal(policy.authorizedAdmin(ADMIN, {...authUser(admin), disabled:true}, profile(admin), admin), false);
  assert.equal(policy.authorizedAdmin(ADMIN, authUser(admin), {...profile(admin), phoneOwnershipVerified:false}, admin), false);
  assert.equal(policy.authorizedAdmin(ADMIN, authUser(admin), profile(admin), {...admin, status:"revoked"}), false);
  assert.equal(policy.authorizedAdmin(ADMIN, authUser(admin), profile(admin), {...admin, uid:"other-uid-100"}), false);
});
test("founder authority cannot be reinterpreted as any lesser role or scope", () => {
  assert.equal(policy.authorizedAdmin(MASTER, authUser(founder), profile(founder), founder), true);
  for (const change of [{role:"admin"},{level:"taluka"},{protectedFounder:false}]) {
    assert.equal(policy.authorizedAdmin(MASTER, authUser(founder), profile(founder), {...founder,...change}), false);
  }
  assert.equal(policy.authorizedAdmin(ADMIN, authUser(admin), profile(admin), {...admin, protectedFounder:true}), false);
});
test("scope validation rejects truncated hierarchy and invalid strings", () => {
  assert.equal(policy.validScope(admin), true);
  assert.equal(policy.validScope({...admin, samaj:""}), false);
  assert.equal(policy.validScope({...admin, cityVillage:"Madhapar"}), false);
  assert.equal(policy.validScope({...sub, cityVillage:"\n"}), false);
});
test("an admin sees only sub-admins within their authority boundary", () => {
  assert.equal(policy.canViewAssignment(admin, sub), true);
  assert.equal(policy.canViewAssignment(admin, outside), false);
  assert.equal(policy.canViewAssignment(admin, founder), false);
  assert.equal(policy.canViewAssignment(sub, admin), false);
  assert.equal(policy.canViewAssignment(sub, sub), true);
  assert.equal(policy.canViewAssignment(founder, outside), true);
});
test("rejects overly broad, injection-shaped or unbounded list requests", () => {
  for (const value of [{limit:21},{limit:0},{limit:1.5},{cursor:"../users"},{role:"master"},
    {uid:MASTER}, null, []]) assert.equal(policy.parseAdminList(value), null);
  assert.equal(policy.parseAdminList({limit:20}).limit, 20);
});
test("safe projection never exposes UID, email, phone, custom claims or internal flags", () => {
  const projected = policy.safeAssignment({...sub, email:"private@example.com",mobile:MOBILE,
    token:"secret", notes:"private"});
  assert.deepEqual(Object.keys(projected).sort(),
    ["id","memberId","role","level","samaj","taluka","cityVillage","protectedFounder"].sort());
  assert.equal(JSON.stringify(projected).includes(SUB), false);
});
test("callable denies anonymous, non-admin and disabled administrators", async () => {
  const {request, accounts} = fixture();
  await assert.rejects(request(""), error => error.code === "unauthenticated");
  await assert.rejects(request("unauthorized-uid"), error => error.code === "permission-denied");
  accounts.set(ADMIN, {...authUser(admin), disabled:true});
  await assert.rejects(request(ADMIN), error => error.code === "permission-denied");
});
test("server-scoped callable never leaks adjacent taluka administrators", async () => {
  const {request} = fixture();
  const answer = await request(ADMIN);
  assert.deepEqual(answer.records.map(row => row.memberId), [admin.memberId, sub.memberId]);
  assert.equal(answer.scope.memberId, admin.memberId);
  assert.ok(!JSON.stringify(answer).includes(OTHER));
});
test("sub-admin sees only own assignment and no pagination", async () => {
  const {request} = fixture();
  const result = await request(SUB);
  assert.deepEqual(result.records.map(row => row.memberId), [sub.memberId]);
  assert.equal(result.cursor, null);
  assert.deepEqual((await request(SUB, {cursor: ADMIN, limit:20})).records, []);
});
test("stale or disabled targets do not appear in server response", async () => {
  const {request, accounts} = fixture();
  accounts.set(SUB, {...authUser(sub), disabled:true});
  assert.deepEqual((await request(ADMIN)).records.map(row => row.memberId), [admin.memberId]);
});
test("source list pagination has no unchecked client-supplied role/scope", async () => {
  const {request, data, accounts} = fixture();
  for (let i = 10; i < 34; i++) {
    const record = {...sub, uid: `sub-uid-${String(i).padStart(4,"0")}`,
      memberId: String(12346000 + i)};
    data.set(`enterpriseAdminAuthorityV2/${record.uid}`, record);
    data.set(`users/${record.uid}`, profile(record));
    accounts.set(record.uid, authUser(record));
  }
  const first = await request(MASTER, {limit:20});
  assert.equal(first.records.length, 20);
  assert.ok(first.cursor);
  const second = await request(MASTER, {limit:20, cursor:first.cursor});
  assert.ok(second.records.length > 0);
  assert.equal(new Set([...first.records,...second.records].map(x => x.memberId)).size,
    first.records.length + second.records.length);
  await assert.rejects(request(MASTER, {limit:20, role:"master"}), error => error.code === "invalid-argument");
});
test("callable disables all data access on real Firebase project", async () => {
  const {request} = fixture();
  const original = process.env.GCLOUD_PROJECT;
  try {
    process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
    await assert.rejects(request(MASTER), error => error.code === "failed-precondition");
  } finally {process.env.GCLOUD_PROJECT = original;}
});
