"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = file => fs.readFileSync(path.join(root, file), "utf8");

test("Jobs preview signature matches UI after contact-request removal", () => {
  const preview = source("app/src/debug/java/com/kutchmuslim/enterprise/ui/previews/KmcFeatureUiPreviews.kt");
  assert.doesNotMatch(preview, /sendingUid\s*=|contactNotice\s*=|onRequestContact\s*=/);
});

test("career listing refetches live phone rather than trusting a fresh redacted page", () => {
  const loader = source("app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt");
  assert.match(loader, /needsLivePhone/);
  assert.match(loader, /!needsLivePhone/);
  assert.doesNotMatch(loader.split("private val publicFields")[1].split("private val peopleExcluded")[0], /"phone"/);
});

test("photo URL is requested through an authenticated batched callable", () => {
  const client = source("app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobCandidatePhotoRepository.kt");
  assert.match(client, /getJobCandidatePhotosV2/);
  assert.match(client, /chunked\(LIMIT\)/);
  assert.match(client, /FirebaseAuth/);
  assert.match(source("functions/index.js"), /exports\.getJobCandidatePhotosV2/);
  assert.match(source("functions/job_candidate_photos.js"), /enforceAppCheck: true/);
});

test("photo backend uses owner-bound or explicitly authorized registration paths", () => {
  const backend = source("functions/job_candidate_photos.js");
  // V32.28 moved the owner-only legacy and immutable revision paths into a shared resolver.
  assert.match(backend, /primaryPhotoPath\(ownerUid, owner\)/);
  const paths = source("functions/profile_photo_revision.js");
  assert.match(paths, /member_profile_photos\/\$\{uid\}\//);
  assert.match(paths, /stored\.startsWith\(prefix\)/);
  assert.match(paths, /TOKEN\.test\(stored\.slice/);
  assert.match(paths, /return prefix\+"profile\.jpg"/);
  assert.doesNotMatch(backend.replace(/^\s*\/\/.*$/gm, ""), /census-intake-private/);
  assert.doesNotMatch(paths, /census-intake-private/);
  const policy = source("functions/job_candidate_photo_policy.js");
  assert.match(policy, /jobsRegistrationPhotoAuthorized !== true/);
  assert.match(policy, /jobsOwnerPhotoAuthorized === true/);
  assert.match(backend, /validStoredObject/);
});

test("phone is shown with dial button only for valid directory numbers", () => {
  const ui = source("app/src/main/java/com/kutchmuslim/enterprise/features/jobs/CorporateCandidateCard.kt");
  assert.match(ui, /person\.publicDetails\["phone"\]/);
  assert.match(ui, /ACTION_DIAL/);
  assert.match(ui, /enabled = canCall/);
  assert.match(ui, /CandidatePhotoImage/);
});
