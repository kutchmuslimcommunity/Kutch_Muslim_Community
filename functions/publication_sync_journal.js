"use strict";
const {publicOwnerSubmission} = require("./community_publication_policy");
const WIDTH = 15;
const MAX = 999999999999999;
const root = (uid, kind) => `enterprisePublicationSyncV1/${uid}/kinds/${kind}`;
const counter = (db, uid, kind) => db.collection(`enterprisePublicationSyncV1/${uid}/kinds`).doc(kind);
const events = (db, uid, kind) => db.collection(`${root(uid,kind)}/events`);
const sequence = snap => {
  const n = snap.exists ? snap.data().sequence : 0;
  if (!Number.isSafeInteger(n) || n < 0 || n > MAX) throw Error("Publication journal counter corrupt");
  return n;
};
const key = n => String(n).padStart(WIDTH,"0");
const validSequence = n => Number.isSafeInteger(n) && n >= 0 && n <= MAX;
async function reserve(tx, db, uid, kind) {
  const ref = counter(db,uid,kind);
  const next = sequence(await tx.get(ref)) + 1;
  if (!validSequence(next)) throw Error("Publication journal exhausted");
  return {ref, next, collection:events(db,uid,kind)};
}
function append(tx, reservation, id, record) {
  const {ref,next,collection} = reservation;
  const projection = record === null ? null : publicOwnerSubmission(record,id);
  if (record !== null && !projection) throw Error("Invalid publication journal projection");
  tx.set(ref,{sequence:next});
  // Only store a pointer, never duplicate private historic text or photos.
  tx.create(collection.doc(key(next)),{sequence:next,id});
}
async function head(db,uid,kind) { return sequence(await counter(db,uid,kind).get()); }
async function delta(db,uid,kind,after,limit,fieldPath) {
  const snap = await events(db,uid,kind).orderBy(fieldPath.documentId()).startAfter(key(after)).limit(limit+1).get();
  const page = snap.docs.slice(0,limit).map(doc => doc.data());
  let cursor = after;
  for (const event of page) {
    if (event.sequence !== ++cursor || typeof event.id !== "string") throw Error("Publication journal discontinuity");
  }
  const changed = new Map();
  await Promise.all([...new Set(page.map(e=>e.id))].map(async id => {
    const current = (await db.collection("enterpriseCommunitySubmissionsV2").doc(id).get()).data();
    changed.set(id,current?.uid === uid && current.kind === kind ? publicOwnerSubmission(current,id) : null);
  }));
  return {changes:page.map(event=>({...event,record:changed.get(event.id)})),cursor,more:snap.size > limit};
}
module.exports={reserve,append,head,delta,validSequence};
