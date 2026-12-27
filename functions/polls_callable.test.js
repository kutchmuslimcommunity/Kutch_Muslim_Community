"use strict";

// Dependency-free, in-process integration tests. These exercise actual
// callable handlers and in-memory Firestore stubs; they DO NOT replace the
// Firebase Emulator, App Check, SMS or cloud deployment tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

class HttpsError extends Error {
  constructor(code, message) {
    super(message);
    this.code = code;
  }
}

function loadCallables() {
  const oldLoad = Module._load;
  Module._load = function(id, parent, isMain) {
    if (id === "firebase-functions/v2/https") {
      return { HttpsError, onCall: (_options, fn) => fn };
    }
    if (id === "firebase-admin/auth") {
      return { getAuth: () => { throw Error("Unexpected default Firebase Auth"); } };
    }
    if (id === "firebase-admin/firestore") {
      return {
        getFirestore: () => { throw Error("Unexpected default Firestore"); },
        FieldPath: { documentId: () => "__name__" },
        FieldValue: {
          increment: amount => ({ __increment: amount }),
          serverTimestamp: () => "SERVER_TIMESTAMP"
        },
        Timestamp: { fromMillis: millis => ({ millis }) }
      };
    }
    return oldLoad.call(this, id, parent, isMain);
  };
  try {
    const location = require.resolve("./polls");
    delete require.cache[location];
    return require("./polls");
  } finally {
    Module._load = oldLoad;
  }
}

const uid = "verifieduser123";
const member = {
  memberId: "12345678", mobile: "9876543210", accountStatus: "active",
  accountActivated: true, phoneOwnershipVerified: true,
  taluka: "Bhuj", samaj: "Saiyad", cityVillage: "Madhapar"
};
const auth = { getUser: async requested => ({
  uid: requested, phoneNumber: "+919876543210", disabled: false
}) };

function fakeDb() {
  const docs = new Map();
  const pollCollection = "enterpriseCommunityPollsV2";
  const pollId = "poll_test_1";
  docs.set(`users/${uid}`, { ...member });
  docs.set(`${pollCollection}/${pollId}`, {
    published: true, status: "active", question: "Community improvement?",
    options: ["Water", "Roads"], audienceType: "taluka",
    audienceValue: "Bhuj", startAtMs: Date.now() - 10000,
    endAtMs: Date.now() + 600000, anonymous: true,
    showResultsBeforeClose: false
  });

  function ref(path) {
    return {
      path,
      id: path.split("/").at(-1),
      get: async () => snapshot(path),
      collection: name => collection(`${path}/${name}`)
    };
  }
  function snapshot(path) {
    const data = docs.get(path);
    return {
      id: path.split("/").at(-1),
      ref: ref(path),
      exists: data !== undefined,
      data: () => data && structuredClone(data)
    };
  }
  function collection(path) {
    const state = { field: null, value: null, cursor: "", limit: Infinity };
    const query = {
      where: (field, operator, value) => {
        assert.equal(operator, "==");
        state.field = field;
        state.value = value;
        return query;
      },
      orderBy: field => {
        assert.equal(field, "__name__");
        return query;
      },
      startAfter: id => { state.cursor = id; return query; },
      limit: n => { state.limit = n; return query; },
      get: async () => {
        const rows = [...docs.keys()]
          .filter(key => key.startsWith(path + "/") &&
            key.slice(path.length + 1).indexOf("/") === -1)
          .map(key => snapshot(key))
          .filter(row => state.field == null || row.data()[state.field] === state.value)
          .filter(row => row.id > state.cursor)
          .sort((a, b) => a.id.localeCompare(b.id))
          .slice(0, state.limit);
        return { docs: rows, size: rows.length, empty: rows.length === 0 };
      },
      doc: id => ref(`${path}/${id}`)
    };
    return query;
  }
  function merge(current, partial) {
    const out = { ...current };
    for (const [key, value] of Object.entries(partial)) {
      out[key] = value && typeof value === "object" && "__increment" in value
        ? (out[key] || 0) + value.__increment : value;
    }
    return out;
  }
  return {
    docs, pollId,
    collection,
    runTransaction: async callback => {
      const operations = [];
      const tx = {
        get: r => r.get(),
        set: (r, value, opts) => operations.push(() => {
          docs.set(r.path, opts?.merge ? merge(docs.get(r.path), value) : value);
        }),
        create: (r, value) => operations.push(() => {
          if (docs.has(r.path)) throw Error(`Unexpected duplicate: ${r.path}`);
          docs.set(r.path, value);
        }),
        update: (r, value) => operations.push(() => {
          if (!docs.has(r.path)) throw Error(`Missing document: ${r.path}`);
          docs.set(r.path, merge(docs.get(r.path), value));
        })
      };
      const result = await callback(tx);
      operations.forEach(fn => fn());
      return result;
    }
  };
}

function withStage(callback) {
  const keys = ["GCLOUD_PROJECT", "GOOGLE_CLOUD_PROJECT",
    "KMC_POLLS_STAGING_PROJECT_ID", "KMC_ENABLE_POLLS_V2"];
  const original = Object.fromEntries(keys.map(key => [key, process.env[key]]));
  process.env.GCLOUD_PROJECT = "kmc-step17-staging";
  delete process.env.GOOGLE_CLOUD_PROJECT;
  process.env.KMC_POLLS_STAGING_PROJECT_ID = "kmc-step17-staging";
  process.env.KMC_ENABLE_POLLS_V2 = "true";
  return Promise.resolve().then(callback).finally(() => {
    for (const key of keys) {
      if (original[key] === undefined) delete process.env[key];
      else process.env[key] = original[key];
    }
  });
}

const handlers = loadCallables();
function request(data, authenticated = true) {
  return { data, auth: authenticated ? { uid } : null };
}

test("actual callables: list → vote → block repeat → closed results", async () =>
  withStage(async () => {
    const db = fakeDb();
    const list = handlers.createListPollsCallable({ db, auth });
    const vote = handlers.createVotePollCallable({ db, auth });
    const results = handlers.createGetPollResultsCallable({ db, auth });
    const original = await list(request({ limit: 20 }));
    assert.equal(original.polls.length, 1);
    assert.equal(original.polls[0].canVote, true);
    assert.equal(original.polls[0].hasVoted, false);
    assert.equal(original.polls[0].question, "Community improvement?");
    assert.equal(original.cursor, null);

    await assert.rejects(results(request({ pollId: db.pollId })),
      error => error.code === "permission-denied");
    const success = await vote(request({ pollId: db.pollId, option: "Roads" }));
    assert.deepEqual(success, { voted: true, pollId: db.pollId });
    await assert.rejects(vote(request({ pollId: db.pollId, option: "Roads" })),
      error => error.code === "already-exists");
    const updated = await list(request({ limit: 20 }));
    assert.equal(updated.polls[0].hasVoted, true);
    assert.equal(updated.polls[0].canVote, false);

    const ballot = db.docs.get(`enterpriseCommunityPollsV2/${db.pollId}/votes/${uid}`);
    assert.equal(ballot.memberUid, uid);
    assert.equal(Object.hasOwn(ballot, "optionIndex"), false);

    db.docs.get(`enterpriseCommunityPollsV2/${db.pollId}`).status = "closed";
    const tally = await results(request({ pollId: db.pollId }));
    assert.deepEqual(tally.voteCounts, { Water: 0, Roads: 1 });
    assert.equal(tally.totalVotes, 1);
  })
);

test("actual callable: rejects unauthenticated requests and unexpected input", async () =>
  withStage(async () => {
    const db = fakeDb();
    const list = handlers.createListPollsCallable({ db, auth });
    const vote = handlers.createVotePollCallable({ db, auth });
    await assert.rejects(list(request({}, false)),
      error => error.code === "unauthenticated");
    await assert.rejects(vote(request({ pollId: db.pollId, option: "Water", isAdmin: true })),
      error => error.code === "invalid-argument");
  })
);

test("actual callable: rejects voters from unrelated Taluka", async () =>
  withStage(async () => {
    const db = fakeDb();
    db.docs.get(`users/${uid}`).taluka = "Mandvi";
    const list = handlers.createListPollsCallable({ db, auth });
    const vote = handlers.createVotePollCallable({ db, auth });
    assert.deepEqual((await list(request({ limit: 20 }))).polls, []);
    await assert.rejects(vote(request({ pollId: db.pollId, option: "Water" })),
      error => error.code === "not-found");
  })
);

test("actual callable: production project remains hard-disabled", async () => {
  const db = fakeDb();
  const old = process.env.GCLOUD_PROJECT;
  const stage = process.env.KMC_POLLS_STAGING_PROJECT_ID;
  const enabled = process.env.KMC_ENABLE_POLLS_V2;
  process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
  process.env.KMC_POLLS_STAGING_PROJECT_ID = "kutchmuslimcommunity-12f45";
  process.env.KMC_ENABLE_POLLS_V2 = "true";
  try {
    await assert.rejects(handlers.createListPollsCallable({ db, auth })(request({})),
      error => error.code === "failed-precondition");
  } finally {
    if (old === undefined) delete process.env.GCLOUD_PROJECT;
    else process.env.GCLOUD_PROJECT = old;
    if (stage === undefined) delete process.env.KMC_POLLS_STAGING_PROJECT_ID;
    else process.env.KMC_POLLS_STAGING_PROJECT_ID = stage;
    if (enabled === undefined) delete process.env.KMC_ENABLE_POLLS_V2;
    else process.env.KMC_ENABLE_POLLS_V2 = enabled;
  }
});
