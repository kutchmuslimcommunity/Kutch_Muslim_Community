"use strict";

const { randomUUID } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldPath, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { activeRequester } = require("./member_directory_policy");
const {
  pollStagingAllowed, validPollId, validStoredPoll, eligibleAudience,
  pollState, publicPoll, selectedIndex, voteShard, aggregateVotes,
  validPollCreation, authorizedPollPublisher, budgetDecision
} = require("./polls_policy");

const OPTIONS = { region: "asia-south1", memory: "256MiB", maxInstances: 10,
  timeoutSeconds: 30, enforceAppCheck: true };
const POLLS = "enterpriseCommunityPollsV2";
const RATE = "enterprisePollRequestLimitsV2";
const PUBLISHERS = "enterprisePollPublisherScopesV2";
const AUDIT = "enterprisePollPublishingAuditV2";
const PAGE_LIMIT = 25;

function enabled() {
  if (!pollStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Polls are not enabled in this environment.");
  }
}
function parseData(data, allowed) {
  if (!data || typeof data !== "object" || Array.isArray(data) ||
      Object.keys(data).some(key => !allowed.includes(key)) ||
      JSON.stringify(data).length > 20000) {
    throw new HttpsError("invalid-argument", "Invalid poll request.");
  }
  return data;
}
function requirePollId(data) {
  if (!validPollId(data.pollId)) {
    throw new HttpsError("invalid-argument", "Invalid poll reference.");
  }
  return data.pollId;
}
async function memberSession(request, db, auth) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in to use polls.");
  const [member, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid)
  ]);
  if (!activeRequester(uid, member.data(), user)) {
    throw new HttpsError("permission-denied", "An activated member account is required.");
  }
  return { uid, member: member.data(), user };
}
async function consumeBudget(db, uid) {
  const ref = db.collection(RATE).doc(uid);
  await db.runTransaction(async tx => {
    const previous = await tx.get(ref);
    const next = budgetDecision(previous.data(), Date.now());
    if (!next) throw new HttpsError("resource-exhausted", "Poll request limit reached.");
    tx.set(ref, { ...next, expiresAt: Timestamp.fromMillis(next.windowStartMs + 15 * 60 * 1000) });
  });
}

// Client response: { polls: [...], cursor: lastScannedDocumentId|null }.
// Fetch bound (max 50); preserve cursor of last scanned doc, not last eligible one.
function createListPollsCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    enabled();
    const data = parseData(request.data || {}, ["limit", "cursor"]);
    const limit = data.limit == null ? 20 : data.limit;
    const cursor = data.cursor == null ? "" : data.cursor;
    if (!Number.isSafeInteger(limit) || limit < 1 || limit > PAGE_LIMIT ||
        typeof cursor !== "string" || (cursor !== "" && !validPollId(cursor))) {
      throw new HttpsError("invalid-argument", "Invalid poll pagination.");
    }
    const session = await memberSession(request, db, auth);
    await consumeBudget(db, session.uid);
    let query = db.collection(POLLS).where("published", "==", true)
      .orderBy(FieldPath.documentId());
    if (cursor) query = query.startAfter(cursor);
    const scanLimit = Math.min(50, limit * 2);
    const snapshot = await query.limit(scanLimit).get();
    const now = Date.now();
    const candidates = snapshot.docs.filter(doc => eligibleAudience(doc.data(), session.member));
    const votes = await Promise.all(candidates.map(doc =>
      doc.ref.collection("votes").doc(session.uid).get()
    ));
    const voted = new Map(candidates.map((doc, i) => [doc.id, votes[i].exists]));
    const polls = [];
    let last = null;
    for (const doc of snapshot.docs) {
      last = doc.id;
      const poll = doc.data();
      const state = pollState(poll, session.member, voted.get(doc.id) === true, now);
      const projection = publicPoll(doc.id, poll, state);
      if (projection) polls.push(projection);
      if (polls.length === limit) break;
    }
    const reachedEnd = snapshot.empty ||
      last === snapshot.docs[snapshot.docs.length - 1].id;
    const more = !reachedEnd || snapshot.size === scanLimit;
    return { polls, cursor: more ? last : null };
  });
}

// A result does not expose which Firebase UID selected which option.
// For anonymous polls, even the private voting record omits optionIndex.
function createGetPollResultsCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    enabled();
    const data = parseData(request.data, ["pollId"]);
    const pollId = requirePollId(data);
    const session = await memberSession(request, db, auth);
    await consumeBudget(db, session.uid);
    const ref = db.collection(POLLS).doc(pollId);
    const snap = await ref.get();
    const poll = snap.data();
    const state = pollState(poll, session.member, false, Date.now());
    if (!state) throw new HttpsError("not-found", "Poll unavailable.");
    if (!state.resultsVisible) {
      throw new HttpsError("permission-denied", "Results are not yet available.");
    }
    const shards = await ref.collection("voteShards").limit(33).get();
    const result = aggregateVotes(shards.docs.map(s => s.data()), poll.options);
    if (!result) throw new HttpsError("internal", "Poll results are temporarily unavailable.");
    return { pollId, ...result };
  });
}

// Transaction guarantees a Firebase UID can write only one private vote doc
// per poll. Each vote also increments one bounded counter shard atomically.
function createVotePollCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    enabled();
    const data = parseData(request.data, ["pollId", "option"]);
    const pollId = requirePollId(data);
    if (typeof data.option !== "string" || data.option.length > 160) {
      throw new HttpsError("invalid-argument", "Select an available option.");
    }
    const session = await memberSession(request, db, auth);
    await consumeBudget(db, session.uid);
    const pollRef = db.collection(POLLS).doc(pollId);
    const voteRef = pollRef.collection("votes").doc(session.uid);
    const memberRef = db.collection("users").doc(session.uid);
    const shard = voteShard(session.uid);
    const shardRef = pollRef.collection("voteShards").doc(String(shard).padStart(2,"0"));
    await db.runTransaction(async tx => {
      // All reads BEFORE writes: important for Firestore transaction API.
      const [pollSnap, voteSnap, memberSnap] = await Promise.all([
        tx.get(pollRef), tx.get(voteRef), tx.get(memberRef)
      ]);
      if (!activeRequester(session.uid, memberSnap.data(), session.user)) {
        throw new HttpsError("permission-denied", "Member account is not active.");
      }
      const poll = pollSnap.data();
      const optionIndex = selectedIndex(poll, data.option);
      if (optionIndex < 0) throw new HttpsError("invalid-argument", "Invalid poll option.");
      if (!eligibleAudience(poll, memberSnap.data())) {
        throw new HttpsError("not-found", "Poll unavailable.");
      }
      if (voteSnap.exists) throw new HttpsError("already-exists", "You have already voted.");
      const state = pollState(poll, memberSnap.data(), false, Date.now());
      if (!state?.canVote) throw new HttpsError("failed-precondition", "Poll is not open for voting.");
      tx.create(voteRef, {
        memberUid: session.uid, votedAt: FieldValue.serverTimestamp(),
        ...(poll.anonymous ? {} : { optionIndex })
      });
      tx.set(shardRef, {
        totalVotes: FieldValue.increment(1), [`o${optionIndex}`]: FieldValue.increment(1)
      }, { merge: true });
    });
    return { voted: true, pollId };
  });
}

// For a future authorized Admin Desk. A dedicated private publisher-scope
// document must be issued by a trusted backend operator; clients cannot grant it.
function createPublishPollCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    enabled();
    const input = validPollCreation(request.data, Date.now());
    if (!input) throw new HttpsError("invalid-argument", "Invalid poll settings.");
    const session = await memberSession(request, db, auth);
    const pollId = randomUUID();
    const pollRef = db.collection(POLLS).doc(pollId);
    const scopeRef = db.collection(PUBLISHERS).doc(session.uid);
    const userRef = db.collection("users").doc(session.uid);
    // Transactional authority recheck prevents a concurrent role revocation
    // from being bypassed by a pending creation request.
    await db.runTransaction(async tx => {
      const [publisherSnap, memberSnap] = await Promise.all([
        tx.get(scopeRef), tx.get(userRef)
      ]);
      if (!activeRequester(session.uid, memberSnap.data(), session.user) ||
          !authorizedPollPublisher(publisherSnap.data(), input)) {
        throw new HttpsError("permission-denied", "Poll publishing authorization required.");
      }
      tx.create(pollRef, { ...input, createdByUid: session.uid,
        createdAt: FieldValue.serverTimestamp() });
      tx.create(db.collection(AUDIT).doc(), { pollId, action: "create",
        actorUid: session.uid, createdAt: FieldValue.serverTimestamp() });
    });
    return { pollId, status: "active" };
  });
}
function createClosePollCallable({ db = getFirestore(), auth = getAuth() } = {}) {
  return onCall(OPTIONS, async request => {
    enabled();
    const data = parseData(request.data, ["pollId"]);
    const id = requirePollId(data);
    const pollRef = db.collection(POLLS).doc(id);
    const member = await memberSession(request, db, auth);
    const scopeRef = db.collection(PUBLISHERS).doc(member.uid);
    await db.runTransaction(async tx => {
      const [pollSnap, publisherSnap, memberSnap] = await Promise.all([
        tx.get(pollRef), tx.get(scopeRef), tx.get(db.collection("users").doc(member.uid))
      ]);
      const poll = pollSnap.data();
      if (!activeRequester(member.uid, memberSnap.data(), member.user) ||
          !validStoredPoll(poll) || !authorizedPollPublisher(publisherSnap.data(), poll)) {
        throw new HttpsError("permission-denied", "Poll management authorization required.");
      }
      if (poll.status === "closed") return;
      tx.update(pollRef, { status: "closed", closedByUid: member.uid,
        closedAt: FieldValue.serverTimestamp() });
      tx.create(db.collection(AUDIT).doc(), { pollId: id, action: "close",
        actorUid: member.uid, createdAt: FieldValue.serverTimestamp() });
    });
    return { pollId: id, status: "closed" };
  });
}

module.exports = {
  createListPollsCallable, createGetPollResultsCallable,
  createVotePollCallable, createPublishPollCallable, createClosePollCallable
};
