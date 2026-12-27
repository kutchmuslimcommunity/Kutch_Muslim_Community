"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const MEMBER_ID=/^[0-9]{8}$/;
const APPOINTMENT_ID=/^[A-Za-z0-9_-]{16,80}$/;
const ROLES=new Set(["President","Vice President","Treasurer","Secretary","Joint Secretary"]);
const TEXT=/^[^\u0000-\u001f\u007f]{2,80}$/;

function validProposal(raw) {
  if (!raw || typeof raw!=="object" || Array.isArray(raw) ||
      Object.keys(raw).sort().join(",")!==["appointmentId","cityVillage","memberId","role","samaj","taluka"].sort().join(",")) return null;
  if (!APPOINTMENT_ID.test(raw.appointmentId) || !MEMBER_ID.test(raw.memberId) ||
      raw.memberId==="10527658" || !ROLES.has(raw.role)) return null;
  for (const key of ["samaj","taluka","cityVillage"]) {
    if (typeof raw[key]!=="string" || !TEXT.test(raw[key]) || raw[key]!==raw[key].trim()) return null;
  }
  return {appointmentId:raw.appointmentId,memberId:raw.memberId,role:raw.role,
    samaj:raw.samaj,taluka:raw.taluka,cityVillage:raw.cityVillage};
}
function validAppointmentId(value) {return typeof value==="string" && APPOINTMENT_ID.test(value);}
function authorizedReviewer(uid, authUser, reviewer, action, appointment) {
  if (!uid || !authUser || authUser.uid!==uid || authUser.disabled ||
      !reviewer || reviewer.status!=="active") return false;
  const expectedClaim=action==="propose" ? "leadershipReviewer" : "leadershipApprover";
  const expectedPermission=action==="propose" ? "canPropose" : "canApprove";
  if (authUser.customClaims?.[expectedClaim]!==true || reviewer[expectedPermission]!==true) return false;
  if (!appointment || typeof appointment.taluka!=="string" || typeof appointment.samaj!=="string") return false;
  if (reviewer.level==="district") return true;
  if (reviewer.taluka!==appointment.taluka) return false;
  if (reviewer.samaj && reviewer.samaj!==appointment.samaj) return false;
  return reviewer.level==="taluka" ||
    (reviewer.level==="village" && reviewer.cityVillage===appointment.cityVillage);
}
function eligibleAppointmentTarget(memberId, registry, claim, profile) {
  return MEMBER_ID.test(memberId) && memberId!=="10527658" &&
    isUsableMemberAccount(registry) && isUsableMemberAccount(profile) &&
    registry?.memberId===memberId && registry.status==="approved" &&
    registry.activationStatus==="active" && claim?.status==="active" &&
    claim.uid===registry.uid && typeof registry.uid==="string" &&
    profile?.uid===registry.uid && profile.memberId===memberId &&
    profile.censusMemberId===memberId && profile.accountStatus==="active" &&
    profile.accountActivated===true && profile.phoneOwnershipVerified===true &&
    profile.disabled!==true && profile.suspended!==true &&
    profile.leadershipPublicListingConsent==="Yes" &&
    typeof profile.name==="string" && profile.name.trim().length>0;
}
function publicationRecord(appointment, profile, reviewerUid) {
  if (!eligibleAppointmentTarget(appointment.memberId, {
    memberId:appointment.memberId,status:"approved",activationStatus:"active",uid:profile.uid
  },{status:"active",uid:profile.uid},profile)) return null;
  const record={memberUid:profile.uid,memberId:appointment.memberId,
    name:[profile.name,profile.surname].filter(x=>typeof x==="string"&&x.trim()).join(" ").trim().slice(0,100),
    role:appointment.role,samaj:appointment.samaj,taluka:appointment.taluka,
    cityVillage:appointment.cityVillage,status:"active",approved:true,
    publicListingConsent:true,verifiedByUid:reviewerUid,
    publicPhoneConsent:profile.leadershipPublicPhoneConsent==="Yes"};
  if (record.publicPhoneConsent && /^[6-9]\d{9}$/.test(profile.mobile||"")) record.phone=profile.mobile;
  return record;
}
function leadershipStagingAllowed(env) {
  const project=env.GCLOUD_PROJECT||env.GOOGLE_CLOUD_PROJECT;
  return !!project && project!=="kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_LEADERSHIP_PUBLICATION_V2==="true" && env.KMC_LEADERSHIP_STAGING_PROJECT_ID===project;
}
module.exports={validProposal,validAppointmentId,authorizedReviewer,eligibleAppointmentTarget,
  publicationRecord,leadershipStagingAllowed};
