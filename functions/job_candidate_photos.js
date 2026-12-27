"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { getStorage } = require("firebase-admin/storage");
const logger = require("firebase-functions/logger");
const { createHash } = require("node:crypto");
const { activePrivacyOwner } = require("./member_privacy_policy");
const { discoveryEnabled } = require("./census_directory");
const {
  parsePhotoRequest, careerPhotoEligibility, careerSharingAllowed, registrationPhotoPath, mainPhotoAuthorized
} = require("./job_candidate_photo_policy");

const {primaryPhotoPath} = require("./profile_photo_revision");

const DIRECTORY = "enterpriseCensusDiscoveryV3";
const REGISTRY = "enterpriseCensusMembersV2";
const PHOTO_TTL_MS = 120_000;
const MAX_IMAGE_BYTES = 6 * 1024 * 1024;
const OWNER_UID = /^[A-Za-z0-9_-]{8,128}$/;

function photoDiagnosticCounters() {
  return {
    missingDirectory: 0,
    missingOwner: 0,
    missingAuthAccount: 0,
    invalidLink: 0,
    ownerNotEligible: 0,
    censusLinkMismatch: 0,
    legacyLinkMismatch: 0,
    photoSharingOff: 0,
    invalidGender: 0,
    noProfilePhoto: 0,
    noAuthorizedPath: 0,
    objectNotFound: 0,
    invalidObjectMetadata: 0,
    storageReadError: 0,
    signedUrlFailed: 0,
    backendError: 0,
    directoryReadError: 0,
    registryReadError: 0,
    ownerReadError: 0,
    ownerAuthError: 0,
    storageBucketError: 0,
    eligiblePhotos: 0,
    inlinePhotos: 0,
    inlineReadFailed: 0
  };
}

function incrementEligibilityReason(reasons, code) {
  const key = {
    INVALID_LINK: "invalidLink",
    OWNER_NOT_ELIGIBLE: "ownerNotEligible",
    CENSUS_LINK_MISMATCH: "censusLinkMismatch",
    LEGACY_LINK_MISMATCH: "legacyLinkMismatch",
    PHOTO_SHARING_OFF: "photoSharingOff",
    INVALID_GENDER: "invalidGender"
  }[code];
  if (key) reasons[key]++;
  else reasons.backendError++;
}

// Returns only aggregate counts. Never log UIDs, phone numbers, file names or URLs.
function createGetJobCandidatePhotosCallable({
  db = getFirestore(),
  auth = getAuth(),
  storage = getStorage(),
  enabled = discoveryEnabled
} = {}) {
  return onCall({
    region: "asia-south1",
    enforceAppCheck: true,
    timeoutSeconds: 30,
    memory: "256MiB",
    maxInstances: 10
  }, async request => {
    if (!enabled()) {
      throw new HttpsError("failed-precondition", "Job photos are not enabled.");
    }

    const cvRequest = request.data?.kind === "cv" && Object.keys(request.data).length === 2;
    const imageRequest = request.data?.kind === "image" && Object.keys(request.data).length === 2;
    const requested = parsePhotoRequest(cvRequest || imageRequest ? {uids: request.data.uids} : request.data);
    if (!requested || ((cvRequest || imageRequest) && requested.length !== 1)) {
      throw new HttpsError("invalid-argument", "Invalid candidate photo request.");
    }

    const viewerUid = request.auth?.uid;
    if (!viewerUid) throw new HttpsError("unauthenticated", "Sign in required.");

    const [viewer, viewerAuth] = await Promise.all([
      db.collection("users").doc(viewerUid).get(),
      auth.getUser(viewerUid)
    ]);
    if (!activePrivacyOwner(viewerUid, viewer.data(), viewerAuth)) {
      throw new HttpsError("permission-denied", "Verified membership is required.");
    }

    const reasons = photoDiagnosticCounters();
    const fallbackUids = [];
    const photoVersions = {};
    const links = await Promise.all(requested.map(async candidateUid => {
      let phase = "directoryReadError";
      try {
        const projectionId = `career_${candidateUid.split("_")[1]}`;
        const projectionSnap = await db.collection(DIRECTORY).doc(projectionId).get();
        let projection = projectionSnap.data();
        // Own row may be included independently of the materialized directory.
        // Reconstruct only the authenticated viewer's canonical listing, never another member's.
        if (!projection) {
          const own = viewer.data();
          if (/^[0-9]{8}$/.test(own?.memberId || "")) {
            const registry = (await db.collection(REGISTRY).doc(own.memberId).get()).data();
            const candidate = registry ? (registry.uid === viewerUid && own.censusMemberId === registry.memberId ? require("./census_directory_policy").censusDiscovery(registry, "career") : null) : require("./legacy_directory_bridge").legacyDiscovery(own, viewerUid, "career");
            if (candidate?.uid === candidateUid) projection = candidate;
          }
        }
        if (!projection || projection.uid !== candidateUid || projection.type !== "career") {
          reasons.missingDirectory++;
          return null;
        }

        let member = null;
        let ownerUid;
        if (candidateUid.startsWith("census_")) {
          if (!/^[0-9]{8}$/.test(projection.sourceMemberId || "")) {
            reasons.missingOwner++;
            return null;
          }
          phase = "registryReadError";
          const record = await db.collection(REGISTRY).doc(projection.sourceMemberId).get();
          member = record.data();
          ownerUid = member?.uid;
        } else {
          ownerUid = projection.sourceUid;
        }

        const registrationPath = registrationPhotoPath(candidateUid, projection, member);
        // Unclaimed census rows can use an explicitly authorized registration photo.
        // A broken or deleted owner link must never fall back to unclaimed status.
        const unclaimed = !cvRequest && ownerUid == null && member?.accountActivated === false &&
          member?.accountStatus === "censusOnly" && member?.activationStatus === "unclaimed";
        if (!OWNER_UID.test(ownerUid || "") && !(unclaimed && registrationPath)) {
          reasons.missingOwner++;
          return null;
        }
        let owner, career;
        if (!unclaimed) {

          // A deleted Auth account is not a generic backend error or a reason to
          // expose an image through an alternate public Storage path.
          phase = "ownerReadError";
          const ownerSnap = await db.collection("users").doc(ownerUid).get();
          let ownerAuth;
          try {
            phase = "ownerAuthError";
            ownerAuth = await auth.getUser(ownerUid);
          } catch (error) {
            if (error?.code === "auth/user-not-found") {
              reasons.missingAuthAccount++;
              return null;
            }
            throw error;
          }

          owner = ownerSnap.data();
          if (!activePrivacyOwner(ownerUid, owner, ownerAuth)) {
            reasons.ownerNotEligible++;
            return null;
          }
          career = (await db.collection("users").doc(ownerUid).collection("specializedProfiles").doc("career").get()).data();
          const eligibility = careerPhotoEligibility({ candidateUid, projection, member, owner, ownerUid, career, cvRequest });
          if (eligibility) {
            incrementEligibilityReason(reasons, eligibility);
            return null;
          }

        }
        // Prefer the authorized dedicated Career image, then current owner image,
        // then the registration image covered by its original declaration.
        phase = "storageBucketError";
        if (cvRequest && (!careerSharingAllowed(owner, ownerUid, career) ||
            !require("./specialized_write_policy").validPath("career", ownerUid, career.cvUrl))) return null;
        const dedicated = careerSharingAllowed(owner, ownerUid, career) && require("./specialized_write_policy").validPath("careerPhoto", ownerUid, career?.careerPhotoPath);
        const paths = cvRequest ? [career.cvUrl] : [
          dedicated ? career.careerPhotoPath : null,
          owner && mainPhotoAuthorized(owner, ownerUid, career) ? primaryPhotoPath(ownerUid, owner) : null,
          owner?.jobPhotoConsent !== "No" ? registrationPath : null
        ].filter(Boolean);
        if (!paths.length) reasons.noAuthorizedPath++;
        let file, generation, photoVersion;
        for (const path of new Set(paths)) {
          try {
            const candidate = storage.bucket().file(path);
            const [metadata] = await candidate.getMetadata();
            if (!require("./specialized_write_policy").validStoredObject(metadata, cvRequest ? "career" : "careerPhoto")) { reasons.invalidObjectMetadata++; continue; }
            // Generation identifies immutable object bytes, not the temporary signed URL.
            // Only issue a reusable version when Storage supplies a valid generation.
            const rawGeneration = String(metadata.generation ?? "");
            if (!cvRequest && /^[0-9]{1,30}$/.test(rawGeneration)) {
              generation = rawGeneration;
              photoVersion = createHash("sha256").update(path + "\0" + generation).digest("hex");
              file = storage.bucket().file(path, {generation});
            } else file = candidate;
            break;
          } catch (error) { if (String(error?.code) === "404") reasons.objectNotFound++; else reasons.storageReadError++; }
        }
        if (!file) { reasons.noProfilePhoto++; return null; }
        if (imageRequest) {
          try {
            const [bytes] = await file.download({validation: "crc32c"});
            if (!Buffer.isBuffer(bytes) || bytes.length < 4 || bytes.length > MAX_IMAGE_BYTES ||
                bytes[0] !== 255 || bytes[1] !== 216 || bytes.at(-2) !== 255 || bytes.at(-1) !== 217) {
              reasons.inlineReadFailed++;
              return null;
            }
            reasons.inlinePhotos++;
            if (photoVersion) photoVersions[candidateUid] = photoVersion;
            return [candidateUid, bytes.toString("base64")];
          } catch (_) { reasons.inlineReadFailed++; return null; }
        }
        let url;
        try {
          [url] = await file.getSignedUrl({
            version: "v4", action: "read", expires: Date.now() + PHOTO_TTL_MS,
            ...(generation ? {queryParams: {generation}} : {})
          });
        } catch (_) {
          reasons.signedUrlFailed++;
          if (!cvRequest) { fallbackUids.push(candidateUid); if (photoVersion) photoVersions[candidateUid] = photoVersion; }
          return null;
        }
        if (typeof url !== "string" || !url.startsWith("https://storage.googleapis.com/")) {
          reasons.signedUrlFailed++;
          if (!cvRequest) { fallbackUids.push(candidateUid); if (photoVersion) photoVersions[candidateUid] = photoVersion; }
          return null;
        }

        reasons.eligiblePhotos++;
        if (photoVersion) photoVersions[candidateUid] = photoVersion;
        return [candidateUid, url];
      } catch (_) {
        reasons.backendError++;
        reasons[phase]++;
        return null;
      }
    }));

    // Aggregate troubleshooting only, including when some images succeeded.
    logger.info("KMC_JOB_PHOTO_ELIGIBILITY", reasons);
    return {
      [cvRequest ? "cvs" : imageRequest ? "images" : "photos"]: Object.fromEntries(links.filter(Boolean)),
      ...(cvRequest || imageRequest ? {} : {fallbackUids}),
      ...(cvRequest ? {} : {photoVersions}),
      // Operational errors only; never expose individual privacy/eligibility reasons.
      ...(reasons.inlineReadFailed || reasons.storageReadError || reasons.backendError ? {errorCode: "STORAGE_OR_BACKEND"} : {}),
      expiresInSeconds: PHOTO_TTL_MS / 1000
    };
  });
}

module.exports = {
  photoDiagnosticCounters,
  incrementEligibilityReason,
  createGetJobCandidatePhotosCallable
};
