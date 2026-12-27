"use strict";

const { createHash } = require("node:crypto");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { getFirestore } = require("firebase-admin/firestore");
const { yes, years } = require("./census_directory_policy");
const { isLivingPerson } = require("./member_lifecycle_policy");

const PROJECT = "kutchmuslimcommunity-12f45";
const DIRECTORY = "enterpriseCensusDiscoveryV3";
const TYPES = ["blood", "career", "matrimonial"];
const MOBILE = /^[6-9][0-9]{9}$/;
const MEMBER_ID = /^[0-9]{8}$/;
const BLOOD = /^(?:A|B|AB|O)[+-]$/;
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const text = (value, max = 100) => typeof value === "string" ? value.trim().slice(0, max) : "";

const { normalizedIndianMobile, publishedLegacyPhone } = require("./legacy_candidate_phone_policy");

function legacyKey(uid) {
  return UID.test(uid) ? createHash("sha256").update(uid).digest("hex").slice(0, 24) : null;
}

function ageOf(profile, now = new Date()) {
  const raw = text(profile?.dob, 15);
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(raw);
  return years(match ? `${match[3]}/${match[2]}/${match[1]}` : raw, now);
}

function legacyDiscovery(profile, sourceUid, type, now = new Date()) {
  if (!TYPES.includes(type) || !profile || typeof profile !== "object") return null;
  const hash = legacyKey(sourceUid);
  const memberId = text(profile.memberId, 8);
  const age = ageOf(profile, now);
  if (!hash || !MEMBER_ID.test(memberId) || !text(profile.name, 80) || age === null || age < 18 ||
      profile.censusMemberId || profile.deleted === true || profile.isDeleted === true ||
      profile.disabled === true || profile.suspended === true || !isLivingPerson(profile) ||
      profile.directoryPermissionConfirmed === false || profile.directoryOptOut === true ||
      profile.status === "pendingReview" ||
      ["deleted", "suspended", "blocked", "deceased", "dead"].includes(
        text(profile.accountStatus || profile.status).toLowerCase())) return null;

  if (type === "blood" && (profile.bloodDonorListingConsent === "No" || !yes(profile.contactForBloodDonation) || age > 65 ||
      !BLOOD.test(profile.bloodGroup || ""))) return null;
  if (type === "career" && !yes(profile.lookingForJob)) return null;
  if (type === "matrimonial" && !yes(profile.interestedInMarriage)) return null;

  const phone = publishedLegacyPhone(profile, type);
  const base = {
    id: `${type}_${hash}`, uid: `legacy_${hash}`, source: "legacy", sourceUid,
    sourceMemberId: memberId, type, name: text(profile.name, 80),
    surname: text(profile.surname, 80), age, gender: text(profile.gender, 20),
    samaj: text(profile.samaj), taluka: text(profile.taluka),
    cityVillage: text(profile.cityVillage),
    phone,
    verified: false
  };
  if (type === "blood") {
    return { ...base, category: "blood", status: "Approved", bloodGroup: profile.bloodGroup };
  }
  if (type === "career") {
    return {
      ...base, jobTitle: text(profile.occupation, 120) || "Job Seeker",
      education: text(profile.education), occupation: text(profile.occupation, 120)
    };
  }
  return {
    ...base, maritalStatus: text(profile.maritalStatus, 50),
    education: text(profile.education), occupation: text(profile.occupation, 120),
    photosConsented: false
  };
}

async function syncLegacyDirectory(uid, profile, db = getFirestore()) {
  const hash = legacyKey(uid);
  if (!hash) return;
  const memberId = text(profile?.memberId, 8);
  const registry = MEMBER_ID.test(memberId)
    ? await db.collection("enterpriseCensusMembersV2").doc(memberId).get() : null;
  const shouldSkip = !!registry?.exists; // Canonical census registry takes precedence.
  const batch = db.batch();
  for (const type of TYPES) {
    const ref = db.collection(DIRECTORY).doc(`${type}_${hash}`);
    const entry = shouldSkip ? null : legacyDiscovery(profile, uid, type);
    if (entry) batch.set(ref, entry);
    else batch.delete(ref);
  }
  await batch.commit();
}

const onCommunityLegacyDirectoryWritten = onDocumentWritten(
  { document: "users/{uid}", region: "asia-south1", retry: false },
  async event => {
    const project = process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT;
    if (project !== PROJECT || process.env.KMC_ENABLE_CENSUS_DISCOVERY_V3 !== "true") return;
    const db = getFirestore();
    const current = await db.collection("users").doc(event.params.uid).get();
    await syncLegacyDirectory(event.params.uid, current.data() || null, db);
  }
);

module.exports = { legacyDiscovery, normalizedIndianMobile, syncLegacyDirectory, onCommunityLegacyDirectoryWritten };
