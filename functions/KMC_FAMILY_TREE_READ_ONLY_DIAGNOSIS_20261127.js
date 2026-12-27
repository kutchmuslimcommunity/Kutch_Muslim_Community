
"use strict";
/*
 * KMC Family Tree — read-only, targeted Firebase diagnosis.
 * No set/update/delete/create/batch/transaction operations are used.
 * Use from project's functions directory with Firebase Admin installed.
 * Run: node .\KMC_FAMILY_TREE_READ_ONLY_DIAGNOSIS_20261127.js <YOUR_8_DIGIT_MEMBER_ID>
 * Requires Google Application Default Credentials with Firestore read access.
 */
const { initializeApp, applicationDefault } =
  require("firebase-admin/app");

const { getFirestore } =
  require("firebase-admin/firestore");
const crypto = require("node:crypto");
const PROJECT = "kutchmuslimcommunity-12f45";
const SOURCE = ["enterpriseCensusMembersV2", "enterpriseCensusMembersV4", "users"];
const ownerId = process.argv[2];
if (!/^[0-9]{8}$/.test(ownerId || "")) {
  console.error("Usage: node KMC_FAMILY_TREE_READ_ONLY_DIAGNOSIS_20261127.js <YOUR_REAL_8_DIGIT_MEMBER_ID>");
  process.exit(2);
}
const sessionSalt = crypto.randomBytes(16);
const isId = v => typeof v === "string" && /^[0-9]{8}$/.test(v);
const safeId = v => isId(v) ? `****${v.slice(-4)}#${crypto.createHmac("sha256", sessionSalt).update(v).digest("hex").slice(0, 5)}` : "(missing/invalid)";
const rel = v => typeof v === "string" ? v.trim().toLowerCase() : "";
const yes = v => v ? "YES" : "NO";
const has = (obj, key) => Object.prototype.hasOwnProperty.call(obj || {}, key);
const unique = xs => [...new Set(xs.filter(isId))];
const sourceId = d => isId(d?.memberId) ? d.memberId : null;
const check = x => x === true;

const app = initializeApp({
  credential: applicationDefault(),
  projectId: PROJECT
});

const db = getFirestore(app);

async function docAt(collection, mid) {
  const s = await db.collection(collection).doc(mid).get();
  return s.exists ? s.data() : null;
}
async function fromUsers(mid) {
  const s = await db.collection("users").where("memberId", "==", mid).limit(3).get();
  return {list: s.docs.map(d => d.data()), truncated: s.size === 3};
}
async function v4DependentRows(mid) {
  const s = await db.collection("enterpriseCensusMembersV4")
    .doc(mid).collection("dependents").limit(41).get();
  return {rows:s.docs.map(d => d.data()), truncated:s.size===41};
}
function relevantDependentIds(p, kind) {
  if (!p) return [];
  const identifiers = unique([
    ...(Array.isArray(p.dependentsPendingMemberIds) ? p.dependentsPendingMemberIds : []),
    ...(Array.isArray(p.dependentMemberIds) ? p.dependentMemberIds : [])
  ]);
  return identifiers.filter(mid => rel(p.dependentRelationsById?.[mid]) === kind);
}
function summary(src, p, rows) {
  if (!p) return {source:src,exists:false};
  const wifeIds = relevantDependentIds(p,"wife");
  const husbandIds = relevantDependentIds(p,"husband");
  const wifeRows = rows?.rows?.filter(r=>rel(r.relationship)==="wife" && isId(r.memberId)).map(r=>r.memberId)||[];
  const husbandRows = rows?.rows?.filter(r=>rel(r.relationship)==="husband" && isId(r.memberId)).map(r=>r.memberId)||[];
  const pending = Array.isArray(p.dependentsPendingMemberIds) ? p.dependentsPendingMemberIds : [];
  return {
    source:src,exists:true,
    documentMemberId:safeId(sourceId(p)),
    memberIdValid:isId(sourceId(p)),
    wifeAadhaar:safeId(p.wifeAadhaar),
    wifeAadhaarType:typeof p.wifeAadhaar,
    husbandAadhaar:safeId(p.husbandAadhaar),
    husbandAadhaarType:typeof p.husbandAadhaar,
    wifeNamePresent:yes(typeof p.wifeName==="string"&&p.wifeName.trim().length),
    husbandNamePresent:yes(typeof p.husbandName==="string"&&p.husbandName.trim().length),
    dependentIdArrayPresent:yes(has(p,"dependentsPendingMemberIds")),
    pendingDependentCount:pending.length,
    wifeIdReferences:wifeIds.map(safeId),husbandIdReferences:husbandIds.map(safeId),
    v4WifeSubcollectionIds:wifeRows.map(safeId),
    v4HusbandSubcollectionIds:husbandRows.map(safeId),
    v4SubcollectionLimitReached:yes(check(rows?.truncated))
  };
}
async function indexedCandidates(mid) {
  const rows = [];
  for (const col of SOURCE) {
    for (const fld of ["husbandAadhaar","wifeAadhaar","dependentsPendingMemberIds","dependentMemberIds"]) {
      const query = db.collection(col).where(fld,
        ["dependentMemberIds","dependentsPendingMemberIds"].includes(fld)?"array-contains":"==", mid).limit(21);
      try {
        const qs=await query.get();
        for(const d of qs.docs){
          const x=d.data();
          if (!isId(x.memberId)||x.memberId===mid) continue;
          rows.push({collection:col,field:fld,memberId:x.memberId,record:x});
        }
        if(qs.size>=21) console.log(`REVERSE QUERY LIMIT: ${col}.${fld} returned 21 records; results may be incomplete.`);
      } catch(e) {
        console.log(`REVERSE QUERY ERROR ${col}.${fld}: ${e.code||e.message||"unknown"}`);
      }
    }
  }
  return rows;
}
async function main(){
  console.log("KMC Family Tree — READ-ONLY inspection. Project:",PROJECT);
  console.log("Identifiers are masked and salted per run. No names, phones, dates of birth, or user UIDs are printed.\n");
  const [v2,v4,users,deps]=await Promise.all([
    docAt(SOURCE[0],ownerId),docAt(SOURCE[1],ownerId),fromUsers(ownerId),v4DependentRows(ownerId)
  ]);
  const data=[summary("OWNER / V2",v2),summary("OWNER / V4",v4,deps),
    ...users.list.map((u,i)=>summary(`OWNER / users match ${i+1}`,u))];
  for(const d of data) console.log(JSON.stringify(d,null,2));
  if(users.truncated) console.log("WARNING: >2 users documents match this Member ID; investigate data uniqueness.");

  const ids=new Set([v2?.wifeAadhaar,v4?.wifeAadhaar,
    ...relevantDependentIds(v2,"wife"),...relevantDependentIds(v4,"wife"),
    ...deps.rows.filter(r=>rel(r.relationship)==="wife").map(r=>r.memberId)]
    .filter(isId));
  const indexed=await indexedCandidates(ownerId);
  for(const item of indexed){
    // Direct husband Member-ID reference (or a specifically typed Husband dependent)
    // is relationship evidence. The array-only search is a lead, NOT proof.
    ids.add(item.memberId);
  }
  const rawCandidates=[...ids].filter(x=>x!==ownerId).slice(0,30);
  console.log("\nCANDIDATES / ID traces (not a statement that every candidate is a spouse):");
  for (const candidate of rawCandidates) {
    const [a,b,d]=await Promise.all([docAt(SOURCE[0],candidate),docAt(SOURCE[1],candidate),v4DependentRows(candidate)]);
    const rev = indexed.filter(x=>x.memberId===candidate);
    const wifeReferences = [v2?.wifeAadhaar,v4?.wifeAadhaar,
      ...relevantDependentIds(v2,"wife"),...relevantDependentIds(v4,"wife"),
      ...deps.rows.filter(r=>rel(r.relationship)==="wife").map(r=>r.memberId)]
        .some(x=>x===candidate);
    console.log(JSON.stringify({
      candidate:safeId(candidate),
      directlyReferencedAsWifeByOwner:yes(wifeReferences),
      reverseReferences:rev.map(x=>`${x.collection}.${x.field}`).sort(),
      v2Exists:yes(!!a),v4Exists:yes(!!b),
      v2HusbandPointsToOwner:yes(a?.husbandAadhaar===ownerId),
      v4HusbandPointsToOwner:yes(b?.husbandAadhaar===ownerId),
      v2DependentHusbandPointsToOwner:yes(relevantDependentIds(a,"husband").includes(ownerId)),
      v4DependentHusbandPointsToOwner:yes(relevantDependentIds(b,"husband").includes(ownerId) ||
        d.rows.some(r=>r.memberId===ownerId&&rel(r.relationship)==="husband")),
      v2WifeNamePresent:yes(typeof a?.wifeName==="string"&&a.wifeName.trim().length),
      v4WifeNamePresent:yes(typeof b?.wifeName==="string"&&b.wifeName.trim().length)
    },null,2));
  }
  console.log("\nSOURCE CHECKS:");
  if(v2&&v4){
    for(const field of ["wifeAadhaar","husbandAadhaar"]){
      if(v2[field]!==v4[field])console.log(`- V2 and V4 differ at ${field} (V2 ${safeId(v2[field])}; V4 ${safeId(v4[field])}).`);
    }
    if(relevantDependentIds(v4,"wife").some(x=>!relevantDependentIds(v2,"wife").includes(x)))
      console.log("- V4 has Wife dependent ID absent from V2's dependent mappings.");
  }
  if(deps.rows.some(r=>rel(r.relationship)==="wife" && isId(r.memberId)) &&
     !(v2 && relevantDependentIds(v2,"wife").length))
    console.log("- V4 dependents subcollection has a Wife ID missing from the V2 projection. V28.1 preferentially reads V2.");
  if(v2?.wifeName && !isId(v2?.wifeAadhaar) && !relevantDependentIds(v2,"wife").length)
    console.log("- Owner V2 contains a wife name but no usable Wife Member-ID relationship. A name-only placeholder is possible if no reciprocal ID link is loaded.");
  if(new Set([v2?.wifeAadhaar,v4?.wifeAadhaar,...relevantDependentIds(v2,"wife"),...relevantDependentIds(v4,"wife"),
    ...deps.rows.filter(r=>rel(r.relationship)==="wife").map(r=>r.memberId)].filter(isId)).size>1)
    console.log("- More than one distinct wife Member-ID reference appears in the owner's stored records; do not merge automatically.");
  console.log("\nEND: Firestore reads only. Do not change or delete any member documents based solely on this report.");
}
main().catch(e=>{
  console.error("Diagnosis could not read Firestore:",e.code||e.message);
  console.error("Check Google Application Default Credentials and firestore read permission for project",PROJECT);
  process.exitCode=1;
});
