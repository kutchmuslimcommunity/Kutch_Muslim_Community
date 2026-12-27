"use strict";

const { censusDiscovery } = require("./census_directory_policy");

const CANDIDATE_UID = /^(?:census|legacy)_[a-f0-9]{24}$/;
const AUTH_UID = /^[A-Za-z0-9_-]{8,128}$/;

// Only a photo covered by the updated ordinary registration declaration.
// Older registration images were explicitly private and must not be silently exposed.
function registrationPhotoPath(candidateUid, projection, member) {
  if (!require("./member_lifecycle_policy").isUsableMemberAccount(member) || projection?.source !== "census" || projection.uid !== candidateUid ||
      projection.sourceMemberId !== member.memberId ||
      censusDiscovery(member, "career")?.uid !== candidateUid ||
      member.jobsRegistrationPhotoAuthorized !== true ||
      !["Male", "Female"].includes(member.gender) ||
      typeof member.sourceSubmissionId !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(member.sourceSubmissionId)) return null;
  const prefix = `census-intake-private/${member.sourceSubmissionId}/`;
  return typeof member.photoPath === "string" && member.photoPath.startsWith(prefix) &&
    /^[a-f0-9]{16}\.jpg$/.test(member.photoPath.slice(prefix.length)) ? member.photoPath : null;
}

function mainPhotoAuthorized(owner, ownerUid, career) {
  if (owner.jobPhotoConsent === "No") return false;
  return owner.jobPhotoConsent === "Yes" || owner.jobsOwnerPhotoAuthorized === true ||
    (careerSharingAllowed(owner, ownerUid, career) && career.jobsMainPhotoConsent === "Yes") || owner.gender === "Male";
}

function parsePhotoRequest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
      Object.keys(raw).length !== 1 || !Array.isArray(raw.uids) ||
      raw.uids.length < 1 || raw.uids.length > 15 ||
      new Set(raw.uids).size !== raw.uids.length ||
      !raw.uids.every(uid => typeof uid === "string" && CANDIDATE_UID.test(uid))) {
    return null;
  }
  return raw.uids;
}

/**
 * An aggregate-safe failure reason, not a user-facing rejection explanation.
 * A previously private upload is never assumed to be authorized.
 * Registration photos require the versioned registration declaration.
 */
function careerPhotoEligibility({ candidateUid, projection, member, owner, ownerUid, career, cvRequest = false }) {
  if (!CANDIDATE_UID.test(candidateUid || "") || !AUTH_UID.test(ownerUid || "") ||
      !projection || !owner || projection.type !== "career" ||
      projection.uid !== candidateUid) return "INVALID_LINK";

  if (owner.accountActivated !== true || owner.phoneOwnershipVerified !== true ||
      owner.accountStatus !== "active" || !require("./census_directory_policy").yes(owner.lookingForJob) || owner.disabled === true ||
      owner.suspended === true || owner.deleted === true ||
      owner.isDeleted === true || owner.directoryOptOut === true) {
    return "OWNER_NOT_ELIGIBLE";
  }

  if (!["Male", "Female"].includes(owner.gender)) return "INVALID_GENDER";

  if (candidateUid.startsWith("census_")) {
    if (!member || projection.source !== "census" ||
        member.uid !== ownerUid || owner.censusMemberId !== member.memberId ||
        owner.memberId !== member.memberId || owner.mobile !== member.mobile ||
        owner.gender !== member.gender ||
        censusDiscovery(member, "career")?.uid !== candidateUid) {
      return "CENSUS_LINK_MISMATCH";
    }
  } else if (projection.source !== "legacy" || projection.sourceUid !== ownerUid ||
             require("./legacy_directory_bridge")
               .legacyDiscovery(owner, ownerUid, "career")?.uid !== candidateUid) {
    return "LEGACY_LINK_MISMATCH";
  }

  if (career?.jobsMediaConsent === "No" && require("./specialized_write_policy").ownedSpecializedDocument(career, ownerUid, owner.memberId, "career")) return "PHOTO_SHARING_OFF";

  const shared = careerSharingAllowed(owner, ownerUid, career);
  if (cvRequest) return shared ? null : "PHOTO_SHARING_OFF";
  // A dedicated Career image or a new informed owner save authorizes a photo.
  // Older private Main Profile photos keep their original visibility.
  const dedicated = shared && require("./specialized_write_policy").validPath("careerPhoto", ownerUid, career?.careerPhotoPath);
  if (!dedicated && !mainPhotoAuthorized(owner, ownerUid, career) &&
      !(owner.jobPhotoConsent !== "No" && registrationPhotoPath(candidateUid, projection, member))) {
    return "PHOTO_SHARING_OFF";
  }

  return null;
}

function careerSharingAllowed(owner, uid, career) {
  return !!owner && owner.uid === uid && require("./member_lifecycle_policy").isUsableMemberAccount(owner) &&
    owner.accountStatus === "active" && owner.accountActivated === true && owner.phoneOwnershipVerified === true && require("./census_directory_policy").yes(owner.lookingForJob) && owner.directoryOptOut !== true &&
    (require("./community_statistics_policy").ageAt(owner.dob) ?? -1) >= 18 &&
    career?.status === "published" && career.jobsMediaConsent === "Yes" &&
    require("./specialized_write_policy").ownedSpecializedDocument(career, uid, owner.memberId, "career");
}

function eligibleCareerPhoto(input) {
  return careerPhotoEligibility(input) === null;
}

module.exports = {
  CANDIDATE_UID, parsePhotoRequest, careerPhotoEligibility, eligibleCareerPhoto, careerSharingAllowed, registrationPhotoPath, mainPhotoAuthorized
};
