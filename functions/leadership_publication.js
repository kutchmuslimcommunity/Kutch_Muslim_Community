"use strict";

const {onCall,HttpsError}=require("firebase-functions/v2/https");
const {getAuth}=require("firebase-admin/auth");
const {getFirestore,FieldValue}=require("firebase-admin/firestore");
const {activePrivacyOwner}=require("./member_privacy_policy");
const {
  validProposal,validAppointmentId,authorizedReviewer,eligibleAppointmentTarget,
  publicationRecord,leadershipStagingAllowed
}=require("./leadership_publication_policy");

const OPTIONS={region:"asia-south1",memory:"256MiB",maxInstances:5,
  timeoutSeconds:30,enforceAppCheck:true};
const APPOINTMENTS="enterpriseLeadershipAppointmentsV2";
const PROJECTIONS="enterprisePublicLeadershipV2";
const REVIEWERS="enterpriseLeadershipReviewerScopesV2";
const AUDIT="enterpriseLeadershipPublicationAuditV2";
const REGISTRY="enterpriseCensusMembersV2";
const CLAIMS="enterpriseMemberIdClaimsV2";
function enabled() {
  if (!leadershipStagingAllowed(process.env))
    throw new HttpsError("failed-precondition","Leadership publication not enabled.");
}
async function verifiedReviewer(request,db,auth,action,appointment) {
  const uid=request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated","Authorized reviewer sign-in required.");
  const [user,scopeSnap,profileSnap]=await Promise.all([
    auth.getUser(uid),db.collection(REVIEWERS).doc(uid).get(),
    db.collection("users").doc(uid).get()
  ]);
  if (!activePrivacyOwner(uid,profileSnap.data(),user) ||
      !authorizedReviewer(uid,user,scopeSnap.data(),action,appointment))
    throw new HttpsError("permission-denied","Insufficient appointment review authority.");
  return uid;
}

// A reviewer proposes a verified appointment; a DIFFERENT reviewer approves.
// Neither role may be supplied by the phone/member client.
function createProposeLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const input=validProposal(request.data);
    if (!input) throw new HttpsError("invalid-argument","Invalid leadership appointment.");
    const proposerUid=await verifiedReviewer(request,db,auth,"propose",input);
    const ref=db.collection(APPOINTMENTS).doc(input.appointmentId);
    await ref.create({...input,status:"pendingApproval",proposedByUid:proposerUid,
      proposedAt:FieldValue.serverTimestamp()});
    return {appointmentId:input.appointmentId,status:"pendingApproval"};
  });
}

function createApproveLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const appointmentId=request.data?.appointmentId;
    if (!validAppointmentId(appointmentId) || Object.keys(request.data||{}).length!==1)
      throw new HttpsError("invalid-argument","Invalid appointment reference.");
    const appointmentRef=db.collection(APPOINTMENTS).doc(appointmentId);
    const before=await appointmentRef.get();
    if (!before.exists) throw new HttpsError("not-found","Appointment unavailable.");
    const approverUid=await verifiedReviewer(request,db,auth,"approve",before.data());
    if (approverUid===before.data().proposedByUid)
      throw new HttpsError("permission-denied","A separate reviewer must approve.");
    await db.runTransaction(async tx=>{
      const appointmentSnap=await tx.get(appointmentRef);
      const appointment=appointmentSnap.data();
      if (!appointment || appointment.status!=="pendingApproval" ||
          appointment.proposedByUid===approverUid || !validProposal({
            appointmentId,...Object.fromEntries(["memberId","role","samaj","taluka","cityVillage"].map(k=>[k,appointment[k]]))
          })) throw new HttpsError("failed-precondition","Appointment requires re-review.");
      // Recheck reviewer's scope at commit time as appointments may change.
      const reviewerScope=await tx.get(db.collection(REVIEWERS).doc(approverUid));
      const reviewerProfile=await tx.get(db.collection("users").doc(approverUid));
      const reviewerUser=await auth.getUser(approverUid);
      if (!activePrivacyOwner(approverUid,reviewerProfile.data(),reviewerUser) ||
          !authorizedReviewer(approverUid,reviewerUser,reviewerScope.data(),"approve",appointment))
        throw new HttpsError("permission-denied","Reviewer authority was revoked.");
      const registry=await tx.get(db.collection(REGISTRY).doc(appointment.memberId));
      const claim=await tx.get(db.collection(CLAIMS).doc(appointment.memberId));
      const uid=registry.data()?.uid;
      if (typeof uid!=="string" || !/^[A-Za-z0-9_-]{8,128}$/.test(uid))
        throw new HttpsError("failed-precondition","Activated member identity unavailable.");
      const member=await tx.get(db.collection("users").doc(uid));
      if (!eligibleAppointmentTarget(appointment.memberId,registry.data(),claim.data(),member.data()))
        throw new HttpsError("failed-precondition","Member has not consented or is no longer eligible.");
      const projection=publicationRecord(appointment,member.data(),approverUid);
      if (!projection) throw new HttpsError("failed-precondition","Publication is not permitted.");
      tx.create(db.collection(PROJECTIONS).doc(appointmentId),{
        ...projection,appointmentId,approvedAt:FieldValue.serverTimestamp()
      });
      tx.update(appointmentRef,{status:"approved",approvedByUid:approverUid,
        approvedAt:FieldValue.serverTimestamp()});
      tx.create(db.collection(AUDIT).doc(),{action:"approve",appointmentId,
        actorUid:approverUid,memberId:appointment.memberId,at:FieldValue.serverTimestamp()});
    });
    return {appointmentId,status:"approved"};
  });
}

function createRevokeLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(OPTIONS,async request=>{
    enabled();
    const appointmentId=request.data?.appointmentId;
    if (!validAppointmentId(appointmentId) || Object.keys(request.data||{}).length!==1)
      throw new HttpsError("invalid-argument","Invalid appointment reference.");
    const appointmentRef=db.collection(APPOINTMENTS).doc(appointmentId);
    const snap=await appointmentRef.get();
    if (!snap.exists) throw new HttpsError("not-found","Appointment unavailable.");
    const actorUid=await verifiedReviewer(request,db,auth,"approve",snap.data());
    await db.runTransaction(async tx=>{
      const appointmentSnap=await tx.get(appointmentRef);
      const current=appointmentSnap.data();
      const scopeSnap=await tx.get(db.collection(REVIEWERS).doc(actorUid));
      const reviewerProfile=await tx.get(db.collection("users").doc(actorUid));
      const authUser=await auth.getUser(actorUid);
      if (!current || !activePrivacyOwner(actorUid,reviewerProfile.data(),authUser) ||
          !authorizedReviewer(actorUid,authUser,scopeSnap.data(),"approve",current))
        throw new HttpsError("permission-denied","Reviewer authority changed.");
      if (current.status==="revoked") return;
      if (current.status!=="approved") throw new HttpsError("failed-precondition","Not a published appointment.");
      const projectionRef=db.collection(PROJECTIONS).doc(appointmentId);
      const currentProjection=await tx.get(projectionRef);
      tx.update(appointmentRef,{status:"revoked",revokedByUid:actorUid,
        revokedAt:FieldValue.serverTimestamp()});
      if (currentProjection.exists) tx.update(projectionRef,{status:"revoked",approved:false,
        revokedAt:FieldValue.serverTimestamp()});
      tx.create(db.collection(AUDIT).doc(),{action:"revoke",appointmentId,
        actorUid,memberId:current.memberId,at:FieldValue.serverTimestamp()});
    });
    return {appointmentId,status:"revoked"};
  });
}

module.exports={createProposeLeadershipCallable,createApproveLeadershipCallable,
  createRevokeLeadershipCallable};
