"use strict";
const { createHash } = require("node:crypto");
const { HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
// Stable JSON, independent of object key order. Arrays retain their order.
function canonical(value, depth=0) {
  if(depth>32)throw new HttpsError("invalid-argument","Queued save is too deeply nested.");
  if (Array.isArray(value)) return "[" + value.map(v=>canonical(v,depth+1)).join(",") + "]";
  if (value !== null && typeof value === "object") return "{" + Object.keys(value).sort().map(k => JSON.stringify(k)+":"+canonical(value[k],depth+1)).join(",") + "}";
  return JSON.stringify(value);
}
const hash = value => createHash("sha256").update(value).digest("hex");
function extract(raw, uid, operation) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) throw new HttpsError("invalid-argument", "Invalid save request.");
  const { requestToken, queuedOwnerUid, ...payload } = raw;
  if (Object.hasOwn(raw,"queuedOwnerUid") && queuedOwnerUid !== uid)
    throw new HttpsError("permission-denied", "Queued save account mismatch.");
  if (!Object.hasOwn(raw,"requestToken")) return {payload, receipt:null};
  if (queuedOwnerUid !== uid || typeof requestToken !== "string" || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(requestToken))
    throw new HttpsError("invalid-argument", "Invalid queued save token.");
  return {payload,receipt:{id:hash(canonical([uid,operation,requestToken])),digest:hash(canonical(payload)),token:requestToken,operation}};
}
async function prior(tx, db, receipt, uid, memberId) {
  if (!receipt) return null;
  const old=(await tx.get(db.collection("enterpriseProfileSaveReceiptsV1").doc(receipt.id))).data();
  if (!old) return null;
  if (old.uid!==uid || old.memberId!==memberId || old.operation!==receipt.operation || old.digest!==receipt.digest || old.result?.saved!==true || old.result?.requestToken!==receipt.token)
    throw new HttpsError("failed-precondition", "Queued save token conflict.");
  return old.result;
}
function commit(tx, db, receipt, uid, memberId, result) {
  if (!receipt) return result;
  const response={...result,requestToken:receipt.token};
  tx.create(db.collection("enterpriseProfileSaveReceiptsV1").doc(receipt.id),{uid,memberId,operation:receipt.operation,digest:receipt.digest,result:response,createdAt:FieldValue.serverTimestamp()});
  return response;
}
module.exports={extract,prior,commit};
