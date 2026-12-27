"use strict";
/** Canonical counting source for each member: approved census registry OR old users. */
function memberForStatistics(source, data) {
  if (!data || typeof data !== "object") return null;
  if (source === "census") {
    if (data.status !== "approved") return null;
    // A third party can register someone for statistics, but cannot consent
    // on their behalf to discovery as donor, matrimonial or job candidate.
    if (data.activationStatus !== "active") return {
      ...data,
      contactForBloodDonation: "No",
      interestedInMarriage: "No",
      lookingForJob: "No"
    };
    return data;
  }
  if (source === "users") {
    // After a census member activates, users/{uid} is an access/profile view;
    // the census registry remains its single statistics counting source.
    return data.censusMemberId ? null : data;
  }
  throw Error("Unrecognized statistics source");
}
function statsIndexId(source, id) {
  if (source === "users") return id;
  if (source === "census" && /^[0-9]{8}$/.test(id)) return `census@${id}`;
  throw Error("Invalid statistics source identity");
}
module.exports = { memberForStatistics, statsIndexId };
