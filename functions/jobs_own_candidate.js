"use strict";
const {censusDiscovery,directoryOutput,yes}=require("./census_directory_policy");
const {careerJobsOverlay}=require("./career_jobs_overlay");
const {isUsableMemberAccount}=require("./member_lifecycle_policy");
function ownCandidate({uid,owner,registry,career,legacy,now=new Date()}) {
  if (!owner || owner.uid!==uid || !/^[0-9]{8}$/.test(owner.memberId||"") ||
      !isUsableMemberAccount(owner) || owner.accountStatus!=="active" || owner.accountActivated!==true || owner.phoneOwnershipVerified!==true || owner.directoryOptOut===true || !yes(owner.lookingForJob)) return null;
  let row;
  if (registry) {
    if (registry.uid!==uid || registry.memberId!==owner.memberId || owner.censusMemberId!==owner.memberId || registry.mobile!==owner.mobile) return null;
    row=directoryOutput(censusDiscovery(registry,"career",now));
  } else {
    const raw=legacy(owner,uid,"career",now);
    if(raw) {const {sourceUid,sourceMemberId,...safe}=raw; row=safe;}
  }
  return row ? {...careerJobsOverlay(row,owner.memberId,uid,owner,career,now),isOwnProfile:true} : null;
}
function includeOwnCandidate(rows, own) {
  return own ? [own,...rows.filter(row=>row.uid!==own.uid)] : rows;
}
module.exports={ownCandidate,includeOwnCandidate};
