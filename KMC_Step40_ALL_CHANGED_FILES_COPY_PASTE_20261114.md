# KMC Step 40 — Complete changed source files (copy/paste replacements)

Based on Step 39 native project. All listed paths are **relative to the project root**. No production Firebase deployment was made.

## `functions/institutions.js`

```javascript
"use strict";

const {createHash} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore, FieldValue, FieldPath} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {parseInstitutionInput, parseDirectoryRequest, parseReviewRequest,
  institutionProjection, institutionReviewer, institutionStagingAllowed,
  parseInstitutionQueueRequest, institutionQueueReviewer, institutionQueueProjection,
  parseInstitutionHistoryRequest, institutionHistoryProjection,
  parseInstitutionContactRequest, verifiedInstitutionContact} = require("./institution_policy");

const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
const SUBMISSIONS = "enterpriseInstitutionSubmissionsV2";
const AUDIT = "enterpriseInstitutionReviewAuditV2";
const REVIEWERS = "enterpriseInstitutionReviewerScopesV2";
const BUDGET = "enterpriseInstitutionRequestLimitsV2";

function gate() {
  if (!institutionStagingAllowed(process.env))
    throw new HttpsError("failed-precondition", "Institutions service is disabled outside approved staging.");
}
async function member(request, db, auth) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in required.");
  const [user, snapshot] = await Promise.all([auth.getUser(uid), db.collection("users").doc(uid).get()]);
  if (!activePrivacyOwner(uid, snapshot.data(), user))
    throw new HttpsError("permission-denied", "An activated account is required.");
  return {uid, user};
}
function typedValues(values, creating) {
  const out = {};
  for (const [key, value] of Object.entries(values)) {
    if (["latitude", "longitude", "capacity", "totalStudents"].includes(key)) {
      if (value === "") { if (!creating) out[key] = ""; }
      else out[key] = Number(value);
    } else out[key] = value;
  }
  return out;
}

function hashedId(uid, requestId) {
  return createHash("sha256").update(`${uid}:${requestId}`, "utf8").digest("hex");
}

/** Only approved institution records are projected; no owner UID or unconsented phone. */
function createListInstitutionsCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseDirectoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution directory request.");
    await member(request, db, auth);
    let query = db.collection(args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    const privateContactCandidates = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      const row = institutionProjection(item, doc.id, args.category);
      if (row) {
        // The projection represents a historical consent flag, not current
        // phone ownership. Never return its phone until Auth is checked now.
        delete row.contactNo;
        if (item.publicContactConsent === true &&
            typeof item.ownerUid === "string" && item.ownerUid.length > 0 &&
            item.ownerUid.length <= 128 && /^[6-9]\d{9}$/.test(item.contactNo || "")) {
          privateContactCandidates.push({record: row, item});
        }
        records.push(row);
      }
      if (records.length >= args.limit) break;
    }
    // Batch lookup limits Auth round trips to one per page. Fail closed on
    // a changed/disabled/missing owner or on any identity service error.
    if (privateContactCandidates.length) {
      try {
        const owners = [...new Set(privateContactCandidates.map(x => x.item.ownerUid))];
        const identities = await auth.getUsers(owners.map(uid => ({uid})));
        const byUid = new Map(identities.users.map(user => [user.uid, user]));
        for (const {record, item} of privateContactCandidates) {
          const user = byUid.get(item.ownerUid);
          if (user && user.disabled !== true &&
              verifiedInstitutionContact(item.ownerUid, user, item)) {
            record.contactNo = item.contactNo;
          }
        }
      } catch {
        // Directory remains usable, but no private phone can escape.
        // Do not log contact details, UID or an identity-provider payload.
      }
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Submit *requests*, never client-owned public institution records. */
function createSubmitInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const input = parseInstitutionInput(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid institution details.");
    const {uid} = await member(request, db, auth);
    const id = hashedId(uid, input.requestId);
    const ref = db.collection(SUBMISSIONS).doc(id);
    const budgetRef = db.collection(BUDGET).doc(uid);
    await db.runTransaction(async tx => {
      const pending = [tx.get(ref), tx.get(budgetRef)];
      const targetRef = input.institutionId ? db.collection(input.category).doc(input.institutionId) : null;
      if (targetRef) pending.push(tx.get(targetRef));
      const [previous, budget, target] = await Promise.all(pending);
      if (previous.exists) {
        if (previous.data().uid !== uid || previous.data().requestId !== input.requestId)
          throw new HttpsError("already-exists", "Conflicting submission.");
        return;
      }
      if (targetRef) {
        if (!target.exists || !institutionProjection(target.data(), target.id, input.category) ||
            (target.data().revision || 0) !== input.baseRevision)
          throw new HttpsError("failed-precondition", "Institution changed. Refresh before editing.");
      }
      const now = Date.now();
      const saved = budget.data() || {};
      const sameDay = Number.isSafeInteger(saved.startMs) && now >= saved.startMs && now - saved.startMs < 86400000;
      const count = sameDay ? saved.count : 0;
      if (!Number.isSafeInteger(count) || count < 0 || count >= 5)
        throw new HttpsError("resource-exhausted", "Too many submissions. Try again tomorrow.");
      const time = FieldValue.serverTimestamp();
      tx.create(ref, {uid, category: input.category, requestId: input.requestId,
        institutionId: input.institutionId || null, baseRevision: input.baseRevision ?? null,
        values: input.values, bilingualFields: input.bilingualFields,
        status: "Pending", revision: 1, createdAt: time, updatedAt: time});
      tx.set(budgetRef, {startMs: sameDay ? saved.startMs : now, count: count + 1});
    });
    return {id, status: "Pending"};
  });
}

async function verifiedReviewer(request, db, auth, item) {
  const {uid, user} = await member(request, db, auth);
  const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
  if (!institutionReviewer(uid, user, scope, item))
    throw new HttpsError("permission-denied", "Institution review permission required.");
  return {uid, user, scope};
}

/** Authenticated, scoped and bounded reviewer queue. No direct Firestore access. */
function createListPendingInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionQueueRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution queue request.");
    const {uid, user} = await member(request, db, auth);
    const scope = (await db.collection(REVIEWERS).doc(uid).get()).data();
    if (!institutionQueueReviewer(uid, user, scope))
      throw new HttpsError("permission-denied", "Institution review permission required.");

    // Indexed scope filters avoid scanning unrelated districts/institutions.
    // The authorization check below is still mandatory for every result.
    let query = db.collection(SUBMISSIONS)
      .where("status", "==", "Pending")
      .where("category", "==", args.category);
    if (scope.level === "taluka" || scope.level === "village")
      query = query.where("values.taluka", "==", scope.taluka);
    if (scope.level === "village")
      query = query.where("values.cityVillage", "==", scope.cityVillage);
    query = query.orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.status !== "Pending" || item.category !== args.category || item.uid === uid ||
          !institutionReviewer(uid, user, scope, item)) continue;
      const safe = institutionQueueProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Indexed, private member history. The caller can never select another UID. */
function createListMyInstitutionChangesCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionHistoryRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid history request.");
    const {uid} = await member(request, db, auth);
    let query = db.collection(SUBMISSIONS).where("uid", "==", uid)
      .where("category", "==", args.category).orderBy(FieldPath.documentId());
    if (args.cursor) query = query.startAfter(args.cursor);
    const snapshot = await query.limit(40).get();
    const records = [];
    let scanned = 0;
    for (const doc of snapshot.docs) {
      scanned++;
      const item = doc.data();
      if (item.uid !== uid || item.category !== args.category) continue;
      const safe = institutionHistoryProjection(item, doc.id);
      if (safe) records.push(safe);
      if (records.length >= args.limit) break;
    }
    const more = scanned < snapshot.docs.length || snapshot.size === 40;
    return {records, cursor: more && scanned > 0 ? snapshot.docs[scanned - 1].id : null};
  });
}

/** Private owner-read of existing, already approved institution contact visibility. */
function createGetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data);
    if (!args) throw new HttpsError("invalid-argument", "Invalid institution request.");
    const {uid, user} = await member(request, db, auth);
    const doc = await db.collection(args.category).doc(args.id).get();
    const item = doc.data();
    if (!doc.exists || item?.ownerUid !== uid ||
        !institutionProjection(item, doc.id, args.category))
      throw new HttpsError("permission-denied", "Institution ownership required.");
    return {publicConsent: item.publicContactConsent === true,
      verifiedContact: verifiedInstitutionContact(uid, user, item),
      hasContact: /^[6-9]\d{9}$/.test(item.contactNo || ""),
      consentRevision: Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0};
  });
}

/** Consent is independently revocable. Opt-in requires the phone actually verified in Firebase Auth. */
function createSetMyInstitutionContactConsentCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const args = parseInstitutionContactRequest(request.data, true);
    if (!args) throw new HttpsError("invalid-argument", "Invalid consent request.");
    const {uid} = await member(request, db, auth);
    const ref = db.collection(args.category).doc(args.id);
    return db.runTransaction(async tx => {
      const doc = await tx.get(ref);
      const item = doc.data();
      const user = await auth.getUser(uid);
      const profile = await tx.get(db.collection("users").doc(uid));
      if (!doc.exists || item?.ownerUid !== uid ||
          !institutionProjection(item, doc.id, args.category) ||
          !activePrivacyOwner(uid, profile.data(), user))
        throw new HttpsError("permission-denied", "Institution ownership required.");
      const revision = Number.isSafeInteger(item.contactConsentRevision) ? item.contactConsentRevision : 0;
      if (revision !== args.consentRevision)
        throw new HttpsError("failed-precondition", "Consent changed. Refresh before saving.");
      if (args.publicConsent && !verifiedInstitutionContact(uid, user, item))
        throw new HttpsError("permission-denied", "Verify this exact phone number before publishing it.");
      tx.update(ref, {publicContactConsent: args.publicConsent,
        contactConsentRevision: revision + 1, updatedAt: FieldValue.serverTimestamp()});
      return {publicConsent: args.publicConsent, consentRevision: revision + 1};
    });
  });
}

/** Scoped and audited approval; reviewer cannot approve their own submission. */
function createReviewInstitutionChangeCallable({db = getFirestore(), auth = getAuth()} = {}) {
  return onCall(OPTIONS, async request => {
    gate();
    const action = parseReviewRequest(request.data);
    if (!action) throw new HttpsError("invalid-argument", "Invalid review decision.");
    const ref = db.collection(SUBMISSIONS).doc(action.id);
    const existing = await ref.get();
    if (!existing.exists || existing.data().status !== "Pending")
      throw new HttpsError("not-found", "Pending submission not found.");
    const {uid} = await verifiedReviewer(request, db, auth, existing.data());
    await db.runTransaction(async tx => {
      const scopeRef = db.collection(REVIEWERS).doc(uid);
      const profileRef = db.collection("users").doc(uid);
      const targetRef = existing.data().institutionId ?
        db.collection(existing.data().category).doc(existing.data().institutionId) :
        db.collection(existing.data().category).doc(`community_${action.id}`);
      const [submission, scope, profile, target] = await Promise.all([
        tx.get(ref), tx.get(scopeRef), tx.get(profileRef), tx.get(targetRef)]);
      const item = submission.data();
      const authUser = await auth.getUser(uid);
      if (!item || item.status !== "Pending" || item.revision !== action.revision ||
          !activePrivacyOwner(uid, profile.data(), authUser) ||
          !institutionReviewer(uid, authUser, scope.data(), item))
        throw new HttpsError("failed-precondition", "Submission or reviewer eligibility changed.");
      if (action.action === "approve") {
        // Re-validate the stored proposal under today's allowlist before it
        // can enter a public collection. Admin SDK bypasses Firestore rules.
        const verified = parseInstitutionInput({category: item.category,
          requestId: item.requestId, values: item.values,
          bilingualFields: item.bilingualFields,
          ...(typeof item.institutionId === "string" ?
            {institutionId: item.institutionId, baseRevision: item.baseRevision} : {})});
        if (!verified) throw new HttpsError("failed-precondition", "Stored submission failed validation.");
        if (item.institutionId) {
          if (!target.exists || !institutionProjection(target.data(), target.id, item.category) ||
              (target.data().revision || 0) !== item.baseRevision)
            throw new HttpsError("failed-precondition", "Institution was changed after submission.");
          const mergedMeta = {...(target.data().bilingualFields || {})};
          for (const field of Object.keys(item.values)) if (target.data()[field] !== item.values[field])
            delete mergedMeta[field];
          Object.assign(mergedMeta, item.bilingualFields || {});
          const changes = {...item.values};
          // The public projection masks unconsented contacts; a blank in that
          // masked editor must never erase the private original phone number.
          if (changes.contactNo === "") delete changes.contactNo;
          // A reviewer may approve a proposed phone change, but that approval
          // is NOT the owner's consent to publish the new phone. Invalidate
          // any previous public consent and its optimistic-lock revision.
          const phoneChanged = Object.hasOwn(changes, "contactNo") &&
            changes.contactNo !== target.data().contactNo;
          const consentRevision = Number.isSafeInteger(target.data().contactConsentRevision) &&
            target.data().contactConsentRevision >= 0 ? target.data().contactConsentRevision : 0;
          tx.update(targetRef, {...typedValues(changes, false), bilingualFields: mergedMeta,
            ...(phoneChanged ? {publicContactConsent: false,
              contactConsentRevision: consentRevision + 1} : {}),
            revision: item.baseRevision + 1, updatedAt: FieldValue.serverTimestamp()});
        } else {
          if (target.exists) throw new HttpsError("already-exists", "Institution already exists.");
          tx.create(targetRef, {...typedValues(item.values, true), bilingualFields: item.bilingualFields || {},
            status: "Approved", ownerUid: item.uid, revision: 1,
            publicContactConsent: false, // Require separate verification before displaying phone
            approvedByUid: uid, createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()});
        }
      }
      tx.update(ref, {status: action.action === "approve" ? "Approved" : "Rejected",
        reviewedByUid: uid, reviewedAt: FieldValue.serverTimestamp(),
        rejectReason: action.reason || null, revision: item.revision + 1});
      tx.create(db.collection(AUDIT).doc(), {submissionId: action.id, reviewerUid: uid,
        authorUid: item.uid, action: action.action, category: item.category,
        institutionId: targetRef.id, reviewedAt: FieldValue.serverTimestamp()});
    });
    return {id: action.id, status: action.action === "approve" ? "Approved" : "Rejected"};
  });
}

module.exports = {createListInstitutionsCallable, createSubmitInstitutionChangeCallable,
  createListPendingInstitutionChangesCallable, createReviewInstitutionChangeCallable,
  createListMyInstitutionChangesCallable, createGetMyInstitutionContactConsentCallable,
  createSetMyInstitutionContactConsentCallable};
```

## `functions/institutions_callable.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {constructor(code, message) {super(message); this.code=code;}}
const UID = "member-uid-100";
const REVIEW = "reviewer-uid-200";
const profile = id => ({uid:id,memberId:id===UID ? "12345678":"12345679",
  mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
const auth = {getUser:async id=>({uid:id,disabled:false,
  email:`${id===UID ? "12345678":"12345679"}@kutchmuslim.com`,phoneNumber:"+919876543210",
  customClaims:id===REVIEW ? {communityInstitutionReviewer:true}:{}})};
const original=Module._load;
Module._load=function(id,parent,isMain) {
  if(id==="firebase-functions/v2/https")return {onCall:(_,cb)=>cb,HttpsError};
  if(id==="firebase-admin/auth")return {getAuth:()=>auth};
  if(id==="firebase-admin/firestore")return {getFirestore:()=>{throw Error("Inject test DB");},
    FieldValue:{serverTimestamp:()=>"SERVER_TIME"},FieldPath:{documentId:()=>"__name__"}};
  return original.call(this,id,parent,isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")];api=require("./institutions");}
finally {Module._load=original;}

function fixture() {
  const data=new Map();let seq=0;
  const identities=new Map([
    [UID, {uid:UID,disabled:false,phoneNumber:"+919876543210"}],
    [REVIEW, {uid:REVIEW,disabled:false,phoneNumber:"+919876543210"}]
  ]);
  let authLookupCount=0;
  let authUnavailable=false;
  const directoryAuth={
    getUser:auth.getUser,
    getUsers:async identifiers=>{
      authLookupCount++;
      if(authUnavailable)throw Error("Auth unavailable");
      return {users:identifiers.map(x=>identities.get(x.uid)).filter(Boolean),notFound:[]};
    }
  };
  data.set(`users/${UID}`,profile(UID));data.set(`users/${REVIEW}`,profile(REVIEW));
  data.set(`enterpriseInstitutionReviewerScopesV2/${REVIEW}`,
    {status:"active",canReview:true,level:"district"});
  const snap=path=>({id:path.split("/").at(-1),exists:data.has(path),data:()=>data.get(path)});
  const doc=path=>({id:path.split("/").at(-1),path,get:async()=>snap(path)});
  function query(collection,cursor="",size=40) {
    return {get:async()=>{
      const docs=[...data].filter(([p])=>p.startsWith(`${collection}/`) &&
        !p.slice(collection.length+1).includes("/") &&p.slice(collection.length+1)>cursor)
        .sort(([a],[b])=>a.localeCompare(b)).slice(0,size)
        .map(([p,d])=>({id:p.split("/").at(-1),data:()=>d}));
      return {docs,size:docs.length};
    },startAfter:id=>query(collection,id,size),limit:n=>query(collection,cursor,n)};
  }
  const db={collection:name=>({doc:id=>doc(`${name}/${id||`generated-${++seq}`}`),
      orderBy:()=>query(name)}),
    runTransaction:async cb=>cb({get:async ref=>snap(ref.path),
      create:(ref,item)=>{assert.equal(data.has(ref.path),false);data.set(ref.path,item);},
      update:(ref,changes)=>{assert.ok(data.has(ref.path));data.set(ref.path,{...data.get(ref.path),...changes});},
      set:(ref,item)=>data.set(ref.path,item)})};
  return {db,data,identities,directoryAuth,
    lookups:()=>authLookupCount,failAuth:()=>{authUnavailable=true;}};
}
const example=()=>({category:"masjids",requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841bc",
  values:{name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",fajrJamat:"05:45 AM",
    contactNo:"9876543210"}});
const req=(data,uid=UID)=>({auth:{uid},data});
const saved={GCLOUD_PROJECT:process.env.GCLOUD_PROJECT,KMC_ENABLE_INSTITUTIONS_V2:process.env.KMC_ENABLE_INSTITUTIONS_V2,
  KMC_INSTITUTIONS_STAGING_PROJECT_ID:process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID};
process.env.GCLOUD_PROJECT="kmc-stage-isolated";
process.env.KMC_ENABLE_INSTITUTIONS_V2="true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID="kmc-stage-isolated";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) {if(v===undefined)delete process.env[k];else process.env[k]=v;}});

test("new institution request is pending, not direct public write",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const result=await submit(req(example()));
  assert.equal(result.status,"Pending");
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${result.id}`).uid,UID);
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
  const repeat=await submit(req(example()));
  assert.equal(repeat.id,result.id);
  assert.equal([...data.keys()].filter(k=>k.startsWith("enterpriseInstitutionSubmissionsV2/")).length,1);
});

test("non-reviewer cannot approve even with an existing submission",async()=>{
  const {db}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},UID)),
    e=>e.code==="permission-denied");
});

test("scoped reviewer approves, publishes and redacts phone",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const list=api.createListInstitutionsCallable({db,auth});
  const item=await submit(req(example()));
  const before=await list(req({category:"masjids",limit:30}));
  assert.equal(before.records.length,0);
  const decided=await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  assert.equal(decided.status,"Approved");
  assert.equal(data.get(`masjids/community_${item.id}`).status,"Approved");
  const after=await list(req({category:"masjids",limit:30}));
  assert.equal(after.records.length,1);
  assert.equal(after.records[0].name,"Noor Masjid");
  assert.equal(after.records[0].contactNo,undefined);
  assert.equal(after.records[0].ownerUid,undefined);
});

test("repeated review is rejected and leaves only one public record",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},REVIEW)),
    e=>e.code==="not-found");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,1);
});

test("reviewer rejects pending submission without publishing",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"reject",reason:"UNVERIFIED"},REVIEW));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Rejected");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
});

test("approved edit preserves prayer values and masked contact when not changed",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    fajrAzan:"05:10 AM",contactNo:"9876543210",publicContactConsent:false});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    fajrJamat:"05:50 AM",contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.fajrJamat,"05:50 AM");
  assert.equal(saved.fajrAzan,"05:10 AM");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.revision,3);
});

test("stale edit is rejected before submission",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:5});
  const input=example();input.institutionId="masjid-one";input.baseRevision=4;
  await assert.rejects(api.createSubmitInstitutionChangeCallable({db,auth})(req(input)),
    e=>e.code==="failed-precondition");
});


test("approved phone replacement withdraws old public consent and invalidates stale consent revision",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:4});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:"9999999999"};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9999999999");
  assert.equal(saved.publicContactConsent,false);
  assert.equal(saved.contactConsentRevision,5);
  assert.equal(saved.revision,3);
  const {institutionProjection}=require("./institution_policy");
  assert.equal(institutionProjection(saved,"masjid-one","masjids").contactNo,undefined);
});

test("approved masked or unchanged phone retains existing consent state",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:8});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid Updated",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.publicContactConsent,true);
  assert.equal(saved.contactConsentRevision,8);
  assert.equal(saved.name,"Noor Masjid Updated");
});

// Step 40: existing public opt-in cannot outlive phone ownership.
function consentedMasjid(owner=UID, phone="9876543210") {
  return {name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    status:"Approved",revision:2,ownerUid:owner,contactNo:phone,
    email:"private@example.com",publicContactConsent:true};
}
test("directory shows opted-in contact only when Auth still verifies exact owner phone",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const result=await list(req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,"9876543210");
  assert.equal(result.records[0].ownerUid,undefined);
  assert.equal(result.records[0].email,undefined);
  assert.equal(lookups(),1);
});
test("directory immediately redacts phone if owner changes verified Auth number",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/one",consentedMasjid());
  identities.set(UID,{uid:UID,disabled:false,phoneNumber:"+919999999999"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,1);
  assert.equal(result.records[0].contactNo,undefined);
});
test("disabled, missing and mismatched owner records do not disclose phone",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/disabled",consentedMasjid());
  data.set("masjids/missing",consentedMasjid("missing-uid"));
  data.set("masjids/without-owner",{...consentedMasjid(),ownerUid:""});
  identities.set(UID,{uid:UID,disabled:true,phoneNumber:"+919876543210"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,3);
  assert.ok(result.records.every(x=>x.contactNo===undefined));
});
test("Auth lookup failure fails closed without breaking public directory",async()=>{
  const {db,data,directoryAuth,failAuth}=fixture();
  data.set("masjids/one",consentedMasjid());failAuth();
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].name,"Noor Masjid");
  assert.equal(result.records[0].contactNo,undefined);
});
test("not consented means no Auth batch call and no contact",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",{...consentedMasjid(),publicContactConsent:false});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,undefined);
  assert.equal(lookups(),0);
});
test("consented directory pagination batches unique UIDs with one Auth request per page",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  for(let i=0;i<22;i++)data.set(`masjids/${String(i).padStart(3,"0")}`,consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const first=await list(req({category:"masjids",limit:20}));
  assert.equal(first.records.length,20);
  assert.ok(first.records.every(x=>x.contactNo==="9876543210"));
  const next=await list(req({category:"masjids",limit:20,cursor:first.cursor}));
  assert.equal(next.records.length,2);
  assert.equal(next.cursor,null);
  assert.equal(lookups(),2);
});
test("anonymous callers cannot use directory to request verified contacts",async()=>{
  const {db,data,directoryAuth}=fixture();
  data.set("masjids/one",consentedMasjid());
  await assert.rejects(api.createListInstitutionsCallable({db,auth:directoryAuth})(
    {auth:null,data:{category:"masjids",limit:20}}),e=>e.code==="unauthenticated");
});
```

## `app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionHistoryUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.features.shared.*

/** Presentation only: the server restricts the history query to the signed-in UID. */
@Composable
internal fun InstitutionHistoryUi(
    gu: Boolean,
    tab: Int,
    records: List<PublicRecord>,
    loading: Boolean,
    more: Boolean,
    error: String?,
    notice: String,
    onTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onContact: (PublicRecord) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("My institution submissions", "મારી સંસ્થાની અરજીઓ", onBack, onHome) {
        Tabs(listOf(bilingual(gu, "Masjid", "મસ્જિદ"),
            bilingual(gu, "Madresa", "મદ્રેસા")), tab, onTab)
        if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(12.dp), color = KmcMuted)
        PublicList(records, loading, more, error, onRefresh, onMore) { record ->
            val status = record.text("status")
            Panel {
                Heading(record.localizedText("name", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Taluka", "તાલુકો"), record.text("taluka"))
                Detail(bilingual(gu, "Village", "ગામ"),
                    record.localizedText("cityVillage", if (gu) "gu" else "en"))
                Detail(bilingual(gu, "Status", "સ્થિતિ"), when (status) {
                    "Pending" -> bilingual(gu, "Pending review", "સમીક્ષા બાકી")
                    "Approved" -> bilingual(gu, "Approved", "મંજૂર")
                    "Rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
                    else -> bilingual(gu, "Unavailable", "ઉપલબ્ધ નથી")
                })
                if (status == "Rejected") {
                    val reason = when (record.text("rejectReason")) {
                        "DUPLICATE" -> bilingual(gu, "Duplicate", "પુનરાવર્તિત નોંધ")
                        "INVALID" -> bilingual(gu, "Invalid details", "ખોટી વિગતો")
                        "UNVERIFIED" -> bilingual(gu, "Unverified", "અચકાસાયેલ")
                        "INAPPROPRIATE" -> bilingual(gu, "Inappropriate", "અયોગ્ય")
                        else -> ""
                    }
                    Detail(bilingual(gu, "Reason", "કારણ"), reason)
                }
                if (status == "Approved" && record.text("institutionId").isNotBlank()) {
                    OutlinedButton(onClick = { onContact(record) }) {
                        Text(bilingual(gu, "Manage public phone visibility", "જાહેર ફોનની ગોપનીયતા"))
                    }
                }
            }
        }
    }
}

@Composable
internal fun InstitutionContactConsentUi(
    gu: Boolean,
    contact: InstitutionHistoryRepository.ContactConsent?,
    loading: Boolean,
    busy: Boolean,
    error: String,
    onPublish: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(bilingual(gu, "Institution phone privacy", "સંસ્થાના ફોનની ગોપનીયતા")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (contact != null) {
                    Text(bilingual(gu,
                        if (contact.publicConsent && !contact.verifiedContact)
                            "Public visibility is suspended: your verified account phone no longer matches. Choose Hide phone number to withdraw the old consent."
                        else if (contact.publicConsent) "Institution phone is currently public."
                        else "Institution phone is currently hidden.",
                        if (contact.publicConsent && !contact.verifiedContact)
                            "જાહેર દેખાવ અટકાવ્યો છે: તમારા ચકાસાયેલા ખાતાનો ફોન હવે મેળ ખાતો નથી. અગાઉની સંમતિ પાછી ખેંચવા ફોન નંબર છુપાવો પસંદ કરો."
                        else if (contact.publicConsent) "સંસ્થાનો ફોન હાલમાં જાહેર છે."
                        else "સંસ્થાનો ફોન હાલમાં ખાનગી છે."))
                    if (!contact.verifiedContact) Text(bilingual(gu,
                        "Public display can only be enabled when the institution number matches your OTP-verified account number. Other numbers require a separate verification process.",
                        "સંસ્થાનો નંબર તમારા OTP દ્વારા ચકાસાયેલા ખાતાના નંબર સાથે મેળ ખાતો હોય તો જ જાહેર કરી શકાય. અન્ય નંબર માટે અલગ ચકાસણી જરૂરી છે."), color = KmcMuted)
                    if (!contact.hasContact) Text(bilingual(gu,
                        "No valid institution phone is recorded.", "સંસ્થાનો માન્ય ફોન નંબર નોંધાયેલ નથી."))
                    if (contact.publicConsent) ActionButton(
                        bilingual(gu, "Hide phone number", "ફોન નંબર છુપાવો"),
                        { onPublish(false) }, enabled = !busy)
                    else ActionButton(
                        bilingual(gu, "Publish verified phone", "ચકાસાયેલ ફોન જાહેર કરો"),
                        { onPublish(true) }, enabled = !busy && contact.verifiedContact)
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose, enabled = !busy) {
                Text(bilingual(gu, "Close", "બંધ કરો"))
            }
        }
    )
}

@Preview(showBackground = true, name = "History English")
@Composable private fun InstitutionHistoryEnglishPreview() {
    InstitutionHistoryUi(false, 0, listOf(PublicRecord("sample", mapOf(
        "name" to "Noor Masjid", "status" to "Pending", "taluka" to "Bhuj"))),
        false, false, null, "", {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "History Gujarati")
@Composable private fun InstitutionHistoryGujaratiPreview() {
    InstitutionHistoryUi(true, 0, listOf(PublicRecord("sample", mapOf(
        "name" to "નૂર મસ્જિદ", "status" to "Rejected", "rejectReason" to "UNVERIFIED"))),
        false, false, null, "", {}, {}, {}, {}, {}, {})
}
```

