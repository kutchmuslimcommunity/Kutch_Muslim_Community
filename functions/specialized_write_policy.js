"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

const { ageFromDob } = require("./specialized_projection");

const MEDIA_TYPES = new Set(["career", "matrimonial"]);
const SAFE_UID = /^[A-Za-z0-9_-]{8,128}$/;
const SAFE_FILE = /^[A-Za-z0-9_-]{1,80}$/;
const MAX_PHOTOS = 6;

function isPlain(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value) &&
    Object.getPrototypeOf(value) === Object.prototype;
}
function sameKeys(value, keys) {
  return isPlain(value) && Object.keys(value).length === keys.length &&
    Object.keys(value).every(key => keys.includes(key));
}
function revisionValid(value) {
  return value === null || (Number.isSafeInteger(value) && value >= 0);
}
function uidValid(uid) { return typeof uid === "string" && SAFE_UID.test(uid); }

function validPath(type, uid, path) {
  if (!uidValid(uid) || typeof path !== "string") return false;
  const prefix = type === "career"
    ? `specialized_profiles/${uid}/career/resume_`
    : type === "careerPhoto" ? `specialized_photos/${uid}/photo_career_` : type === "matrimonial" ? `specialized_photos/${uid}/photo_` : null;
  const suffix = type === "career" ? ".pdf" : ".jpg";
  if (type === "matrimonial" && path.startsWith(`specialized_photos/${uid}/photo_career_`)) return false;
  if (!prefix || !path.startsWith(prefix) || !path.endsWith(suffix)) return false;
  const name = path.slice(prefix.length, -suffix.length);
  return SAFE_FILE.test(name);
}

function validateMediaRequest(raw, uid) {
  if (!uidValid(uid) || !isPlain(raw) || !MEDIA_TYPES.has(raw.type) ||
      !revisionValid(raw.expectedRevision)) return null;
  if (raw.type === "career") {
    if (sameKeys(raw, ["type", "expectedRevision", "careerPhotoPath"])) {
      if (!validPath("careerPhoto", uid, raw.careerPhotoPath)) return null;
      return {type:"career", expectedRevision:raw.expectedRevision, careerPhotoPath:raw.careerPhotoPath, verifyPaths:[raw.careerPhotoPath]};
    }
    if (!sameKeys(raw, ["type", "expectedRevision", "cvUrl"]) ||
        (raw.cvUrl !== "" && !validPath("career", uid, raw.cvUrl))) return null;
    return { type: "career", expectedRevision: raw.expectedRevision,
      cvUrl: raw.cvUrl, verifyPaths: raw.cvUrl ? [raw.cvUrl] : [] };
  }
  const direct = sameKeys(raw, ["type", "expectedRevision", "photoUrls", "directPhotoDisclosureVersion"]) && raw.directPhotoDisclosureVersion === 1;
  if ((!direct && !sameKeys(raw, ["type", "expectedRevision", "photoUrls"])) ||
      !Array.isArray(raw.photoUrls) || raw.photoUrls.length > MAX_PHOTOS ||
      new Set(raw.photoUrls).size !== raw.photoUrls.length ||
      !raw.photoUrls.every(path => validPath("matrimonial", uid, path))) return null;
  return { type: "matrimonial", expectedRevision: raw.expectedRevision,
    photoUrls: raw.photoUrls, verifyPaths: raw.photoUrls, ...(direct ? {directPhotoDisclosureVersion:1} : {}) };
}

function validateVisibilityRequest(raw) {
  if (!sameKeys(raw, ["publish", "expectedRevision"]) ||
      typeof raw.publish !== "boolean" || !revisionValid(raw.expectedRevision)) return null;
  return { publish: raw.publish, expectedRevision: raw.expectedRevision };
}

function ownedSpecializedDocument(special, uid, memberId, type) {
  return !!special && uidValid(uid) && /^[0-9]{8}$/.test(memberId || "") &&
    special.ownerUid === uid && special.memberId === memberId && special.type === type;
}

/** Server-authoritative final publication check. Owner drafts may be incomplete,
 * but a public listing cannot contain contradictory children or height data. */
function validMatrimonialPublicationDetails(profile, special, ownerSave = false) {
  if (![undefined, "", "Private", "After Approval"].includes(special.contactVisibility)) return false;
  const status = String(profile.maritalStatus || "");
  const relevant = profile.gender === "Male"
    ? ["Married", "Divorced", "Widower", "Widowed"].includes(status)
    : ["Divorced", "Widowed", "Widow"].includes(status);
  const has = special.hasChildren ?? "";
  if (!["", "Yes", "No"].includes(has)) return false;
  const children = special.childrenDetails ?? [];
  if (!Array.isArray(children) || children.length > 20) return false;
  if (has === "Yes") {
    if ((!ownerSave && !relevant) || children.length === 0 || !children.every(row =>
      row && typeof row === "object" && !Array.isArray(row) &&
      ["Male", "Female", "Other"].includes(row.gender) &&
      /^\d{1,2}$/.test(String(row.age ?? "")) && Number(row.age) <= 60)) return false;
  } else if (children.length !== 0) return false;
  if (special.childrenCount !== undefined && special.childrenCount !== "" &&
      String(special.childrenCount) !== String(children.length)) return false;
  const whole = (value, lo, hi) => value === undefined || value === "" ||
    (typeof value === "string" && /^\d+$/.test(value) && Number(value) >= lo && Number(value) <= hi);
  if (!whole(special.heightCm, 90, 250) || !whole(special.heightFeet, 3, 8) ||
      !whole(special.heightInches, 0, 11) || !whole(special.weightKg, 25, 250)) return false;
  if (special.heightUnit && !["cm", "ft"].includes(special.heightUnit)) return false;
  if (special.heightUnit === "cm" && (special.heightFeet || special.heightInches)) return false;
  if (special.heightUnit === "ft" && (special.heightCm ||
      (special.heightInches && !special.heightFeet))) return false;
  return true;
}

function canPublishMatrimonial(profile, special, now = new Date()) {
  if (!isUsableMemberAccount(profile) || !special || !["Male", "Female"].includes(profile.gender) ||
      profile.isAlive === false || profile.suspended === true || profile.disabled === true ||
      profile.interestedInMarriage !== "Yes" ||
      (profile.gender === "Female" && profile.maritalStatus === "Married") ||
      !["Yes", "No"].includes(special.photoConsent) ||
      !validMatrimonialPublicationDetails(profile, special)) return false;
  const age = ageFromDob(profile.dob, now);
  if (age === null || age < 18) return false;
  const min = special.partnerAgeMin ? Number(special.partnerAgeMin) : null;
  const max = special.partnerAgeMax ? Number(special.partnerAgeMax) : null;
  if ((min !== null && (!Number.isInteger(min) || min < 18 || min > 85)) ||
      (max !== null && (!Number.isInteger(max) || max < 18 || max > 85)) ||
      (min !== null && max !== null && min > max)) return false;
  // A directory listing must contain something substantive beyond the shared
  // member identity. Never treat private photos/CV alone as a public profile.
  return ["about", "familyIntroduction", "expectations", "partnerEducation", "partnerLocation"]
    .some(key => typeof special[key] === "string" && special[key].trim().length >= 3);
}

function validStoredObject(metadata, type) {
  const contentType = type === "career" ? "application/pdf" : "image/jpeg";
  const maximum = type === "career" ? 5 * 1024 * 1024 : 6 * 1024 * 1024;
  const size = Number(metadata?.size);
  return metadata?.contentType === contentType && Number.isSafeInteger(size) &&
    size > 0 && size <= maximum;
}

function stagingSpecializedWritesAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_WRITES_V2 === "true" &&
    env.KMC_SPECIALIZED_STAGING_PROJECT_ID === project;
}

module.exports = { validateMediaRequest, validateVisibilityRequest, validPath,
  ownedSpecializedDocument, canPublishMatrimonial, validMatrimonialPublicationDetails,
  validStoredObject, stagingSpecializedWritesAllowed };
