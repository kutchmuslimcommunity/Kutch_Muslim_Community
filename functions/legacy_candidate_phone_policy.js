"use strict";

const MOBILE = /^[6-9][0-9]{9}$/;
const yes = value => value === true || ["yes", "true", "હા"].includes(
  String(value ?? "").trim().toLowerCase()
);

/** Accept valid Indian mobile numbers in legacy +91/91/spaced formats only. */
function normalizedIndianMobile(value) {
  if (typeof value !== "string" &&
      !(typeof value === "number" && Number.isSafeInteger(value))) return "";
  const compact = String(value).trim().replace(/[\s()-]/g, "");
  const candidate = compact.startsWith("+91") ? compact.slice(3) :
    compact.startsWith("91") && compact.length === 12
      ? compact.slice(2) : compact;
  return MOBILE.test(candidate) ? candidate : "";
}

/** No additional career contact approval after an authenticated job-seeking opt-in. */
function publishedLegacyPhone(profile, type) {
  if (!profile || typeof profile !== "object") return "";
  if (!["career", "blood", "matrimonial"].includes(type) ||
      (type === "career" && !yes(profile.lookingForJob))) return "";
  const mobile = normalizedIndianMobile(profile.mobile) ||
    normalizedIndianMobile(profile.phone);
  if (!mobile) return "";
  if (profile.directoryOptOut === true || profile.directoryPermissionConfirmed === false) {
    return "";
  }
  if (type === "blood") {
    if (!yes(profile.contactForBloodDonation) || profile.bloodDonorListingConsent === "No" || profile.bloodDonorPhoneConsent === "No") return "";
    if (profile.directoryPermissionConfirmed === true || (profile.accountActivated === true && profile.phoneOwnershipVerified === true)) return mobile;
  }
  const alreadyListed = profile.directoryPermissionConfirmed === true;
  const verifiedJobOptIn = type === "career" && yes(profile.lookingForJob) &&
    profile.accountActivated === true && profile.phoneOwnershipVerified === true;
  const categoryConsent =
    (type === "blood" && yes(profile.bloodDonorPhoneConsent)) ||
    (type === "career" && yes(profile.careerPhoneConsent)) ||
    (type === "matrimonial" && yes(profile.matrimonialPhoneConsent));
  return alreadyListed || verifiedJobOptIn || categoryConsent ? mobile : "";
}

module.exports = { normalizedIndianMobile, publishedLegacyPhone };
