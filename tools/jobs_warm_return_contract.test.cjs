'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '..', 'app/src/main/java/com/kutchmuslim/enterprise/features/jobs');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
const screen = read('KmcJobsScreen.kt');
const bitmap = read('CandidatePhotoBitmap.kt');
const detail = read('JobCandidateProfilePage.kt');
test('warm return reuses candidate rows, links, requests and pagination for one viewer within bounded age', () => {
  for (const pattern of [/remember\(uid\) \{ JobsCandidateSessions.obtain\(uid\) \}/, /var candidates by session::candidates/, /var candidateCursor by session::candidateCursor/, /var requestedPhotoUids by session::requestedPhotoUids/, /var candidatePhotoUrls by session::candidatePhotoUrls/, /REUSE_MS = 90_000L/, /age in 0\.\.REUSE_MS/, /existing\.uid == uid|existing\?\.uid == uid/, /existing\.candidates\.size <= MAX_WARM_ROWS/, /session\.startedAt == 0L && !candidatesLoading/]) assert.match(screen, pattern);
});
test('explicit refresh and permission denial invalidate photo cache; owner editor marks snapshot stale', () => {
  assert.match(screen, /if \(reset\) \{[\s\S]*?JobsPhotoMemory\.resetAuthorization\(uid\)[\s\S]*?candidatePhotoUrls = emptyMap\(\)/);
  assert.match(screen, /onAccessRevoked = \{[\s\S]*?JobsPhotoMemory\.clear\(\)/);
  assert.match(screen, /onCandidates = \{[\s\S]*?session\.startedAt = 0L[\s\S]*?onCandidates\(\)/);
  assert.match(screen, /addAuthStateListener[\s\S]*?active = null[\s\S]*?JobsPhotoMemory\.clear\(\)/);
  assert.match(screen, /JobsCandidateSessions\.isCurrent\(session\)/);
});
test('both signed downloads and authenticated fallback populate bounded RAM cache', () => {
  assert.match(bitmap, /LruCache<String, Entry>\(8 \* 1024\)/);
  assert.match(bitmap, /initialValue = if \(reference\.fresh\(\)\) JobsPhotoMemory\.cached/);
  assert.match(bitmap, /if \(viewer\.isBlank\(\) \|\| signedUrl\.isBlank\(\) \|\| !reference\.fresh\(\)\) return@produceState/);
  assert.match(bitmap, /store\(viewer, candidateUid, signedUrl, token, result\)/);
  assert.match(bitmap, /JobsPhotoMemory\.store\(viewer, candidateUid, signedUrl, token, decoded\)/);
  assert.match(bitmap, /token != epoch/);
  assert.match(bitmap, /SystemClock\.elapsedRealtime\(\) - entry\.updated !in 0\.\.freshness\(reference\)/);
  assert.match(bitmap, /FirebaseAuth\.getInstance\(\)\.currentUser\?\.uid != viewer/);
  assert.doesNotMatch(bitmap, /FileOutputStream|SharedPreferences|\.cacheDir/);
});
test('career detail freshly authorizes photos with cancellation and uses supplied reference only during refresh', () => {
  assert.match(detail, /LaunchedEffect\(person\.uid\) \{\s*val response = suspendCancellableCoroutine<JobCandidatePhotoRepository\.Result>/);
  assert.match(detail, /JobCandidatePhotoRepository\.load\(listOf\(person\.uid\), mayContinue = \{ continuation\.isActive \}\)/);
  assert.match(detail, /if \(continuation\.isActive\) continuation\.resume\(result\)/);
  assert.match(detail, /refreshedPhoto = response\.urls\[person\.uid\]\.orEmpty\(\)/);
  assert.match(detail, /CandidatePhotoImage\(person\.uid, refreshedPhoto \?: details\["photoUrl"\]\.orEmpty\(\)/);
  assert.doesNotMatch(detail, /refreshedPhoto\?\.ifBlank|refreshedPhoto\.orEmpty\(\)\.ifBlank/);
});

test('photo failure preserves a healthy warm session and retries unresolved candidates at most twice per visit', () => {
  assert.match(screen, /existing\.candidatesError == null\) \{/);
  assert.doesNotMatch(screen, /existing\.photoError == null/);
  assert.match(screen, /photoAttempts\[it\] \?: 0\) >= 2/);
  assert.match(screen, /requestedPhotoUids = requestedPhotoUids - unresolved\.toSet\(\)/);
  assert.match(screen, /photoRequestInFlight = true/);
  assert.match(screen, /photoWorkRevision\+\+/);
  assert.match(screen, /photoAccessDenied = true/);
});
test('jobs and matrimonial caches are independent and old matrimonial signature remains compatible', () => {
  assert.match(bitmap, /object CandidatePhotoMemory : AuthorizedDirectoryPhotoMemory\("legacy_bitmaps"\)/);
  assert.match(bitmap, /object JobsPhotoMemory : AuthorizedDirectoryPhotoMemory\("jobs_bitmaps"\)/);
  assert.match(bitmap, /suspend fun obtain\(candidateUid: String, signedUrl: String\)/);
  assert.doesNotMatch(screen, /CandidatePhotoMemory\.clear/);
  assert.match(bitmap, /if \(!JobsPhotoMemory\.isCurrent\(viewer, token\) \|\| !reference\.fresh\(\)\) return false/);
});
test('first four authorized photos prewarm without blocking list rendering; shared locks deduplicate downloads', () => {
  assert.match(screen, /firstPhotoRefs[\s\S]*?\.take\(4\)/);
  assert.match(screen, /launch \{\s*if \(prefetchPolicy == JobsPrefetchPolicy\.Decision\.ALLOW && photoWorkState == JobsPhotoWorkState\.READY\) \{\s*DirectoryPhotoWork\.event\("jobs", "prefetch_started"\)\s*prewarmJobPhoto\(uid, candidateUid, reference, token\)/);
  assert.match(bitmap, /Array\(32\) \{ Mutex\(\) \}/);
  assert.match(bitmap, /\.withLock \{/);
  assert.match(bitmap, /withTimeoutOrNull\(34_000L\)/);
  assert.match(screen, /JOBS_FIRST_ROWS elapsedMs=/);
});

const disk = read('JobPhotoReference.kt');
const repo = read('JobCandidatePhotoRepository.kt');
test('immutable version separates cached bytes from signed URL and requires an active authorization lease', () => {
  assert.match(bitmap,/version:\$version/);
  assert.match(bitmap,/JobPhotoDisk.read\(viewer, candidateUid, reference, token\)/);
  assert.match(bitmap,/image\?\.version != reference\.version/);
  assert.match(disk,/reference.version != null && reference.fresh\(\) && JobsPhotoMemory.isCurrent/);
  assert.match(repo,/photoVersions/);
  assert.match(disk,/LEASE_MS = 110_000L/);
});
test('persistent private cache and refresh/withdrawal paths', () => {
  assert.match(disk,/MAX_FILE = 256L \* 1024/); assert.doesNotMatch(disk,/MAX_AGE|total > MAX_BYTES/);
  assert.match(disk,/applicationContext.noBackupFilesDir/);
  assert.match(disk,/hash\(viewer\)/);
  assert.match(screen,/JobsPhotoMemory.purgeDisk\(\)/);
  assert.match(screen,/error != null \|\| it !in needed/);
  assert.match(screen,/now - issued >= 75_000L/);
});
