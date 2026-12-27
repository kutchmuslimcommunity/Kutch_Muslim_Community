"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = name => fs.readFileSync(path.join(root, "app/src/main/java/com/kutchmuslim/enterprise/features", name), "utf8");
const screen = source("jobs/KmcJobsScreen.kt");
const ui = source("jobs/JobsUi.kt");
const loader = source("shared/OfflineDirectoryLoader.kt");
const repository = source("directory/SpecializedDirectoryRepository.kt");

test("a second candidate page cannot begin while a cache/live request is unsettled", () => {
  assert.match(screen, /if \(candidatesLoading && !reset\) return/);
  assert.match(screen, /onSettled = \{[\s\S]*?candidatesLoading = false/);
  assert.match(loader, /finally \{\s*if \(current\(uid\)\) onSettled\(\)/);
  assert.match(repository, /onSettled = onSettled/);
});
test("each emission replaces the current page using the same preceding snapshot", () => {
  assert.match(screen, /val preceding = if \(reset\) emptyList\(\) else candidates/);
  assert.match(screen, /mergeCandidatePage\(preceding, page.members\)/);
  assert.match(screen, /serial != generation \|\| FirebaseAuth/);
});
test("permission denial clears all currently displayed candidate rows and photo links", () => {
  assert.match(loader, /permissionDenied\(failure\)[\s\S]*?onAccessRevoked\(\)/);
  assert.match(repository, /onAccessRevoked = onAccessRevoked/);
  const block = screen.split("onAccessRevoked = {")[1].split(") { page, error")[0];
  for (const expected of ["candidates = emptyList()", "candidatesMore = false", "candidatePhotoUrls = emptyMap()", "photoRefreshRevision++"]) assert.ok(block.includes(expected));
});
test("candidate filtering has separate editable draft, applied state and visible pagination", () => {
  assert.match(ui, /CandidateFilterFields\(candidateDraft, gu\)/);
  assert.match(ui, /candidateFilters = CandidateFilters.fromValues\(candidateDraft.values\(\)\)/);
  assert.match(ui, /PreparedCandidateFilters\(candidateFilters\)/);
  assert.match(ui, /preparedFilters.accepts\(it\)/);
  assert.match(ui, /Matches in loaded candidates/);
  assert.match(ui, /if \(candidatesMore && !candidatesLoading && candidatesError == null\)/);
  assert.match(ui, /if \(jobsMore && !jobsLoading && jobsError == null\)/);
});
