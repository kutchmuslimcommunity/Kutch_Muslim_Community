"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {ageFromDob} = require("./specialized_projection");
const {validMatrimonialPublicationDetails} = require("./specialized_write_policy");

// Validate provided fields, not completeness. Missing optional choices stay private.
function validOwnerSaveDetails(member, values) {
  if (!values || typeof values !== "object" || Array.isArray(values)) return false;
  const children = values.childrenDetails ?? [];
  const normalized = {...values, childrenCount: String(children.length)};
  // An optional children list can be absent. Any supplied row must be valid.
  if (normalized.hasChildren === "Yes" && Array.isArray(children) && !children.length) {
    normalized.hasChildren = "";
  }
  return require("./matrimonial_listing_fields").validNewListingFields(values) &&
    validMatrimonialPublicationDetails(member, normalized, true) &&
    require("./matrimonial_listing_fields").validFaithFields(values, member.gender) &&
    [undefined, "", "Yes", "No"].includes(values.photoConsent) &&
    [undefined, "", "Private", "After Approval"].includes(values.contactVisibility);
}
function ownerSaveEligible(member, values, now = new Date()) {
  const age = ageFromDob(member?.dob, now);
  return isUsableMemberAccount(member) && member.directoryOptOut !== true &&
    member.directoryPermissionConfirmed !== false && age !== null && age >= 18 &&
    member.interestedInMarriage === "Yes" && ["Male", "Female"].includes(member.gender) &&
    !(member.gender === "Female" && member.maritalStatus === "Married") && validOwnerSaveDetails(member, values);
}
function ownerSavePublication(member, previous, values, now = new Date()) {
  const effective = {...previous, ...values};
  // V35 ordinary informed save authorizes direct listing media/contact.
  // Legacy clients preserve their former approval-only semantics.
  return {directSharingVersion: ["V35", "V36"].includes(values.directSharingVersion) ? values.directSharingVersion : "", status: ownerSaveEligible(member, effective, now) ? "published" : "hidden",
    publicationMode: "ownerSaveV34", listingRequest: "", reviewRequestStatus: "notRequired",
    requiresReverification: false, moderationStatus: "selfReported",
    photoConsent: ["V35", "V36"].includes(values.directSharingVersion) || effective.photoConsent === "Yes" ? "Yes" : "No",
    contactVisibility: effective.contactVisibility === "After Approval" ? "After Approval" : "Private"};
}
module.exports = {validOwnerSaveDetails, ownerSaveEligible, ownerSavePublication};
