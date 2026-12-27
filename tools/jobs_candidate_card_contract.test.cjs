'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '..');
const read = relative => fs.readFileSync(path.join(root, relative), 'utf8');
const card = read('app/src/main/java/com/kutchmuslim/enterprise/features/jobs/CorporateCandidateCard.kt');
const page = read('app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobsUi.kt');

test('jobs candidate tab uses the new corporate card', () => {
  assert.match(page, /CorporateCandidateCard\(\s*person\s*=\s*person/);
});
test('candidate card shows required public listing fields with bilingual labels', () => {
  for (const field of ['person.name', 'person.surname', 'person.age', 'person.gender',
    'person.location', 'person.education', '"occupation"', '"phone"',
    '"Contact Number"', '"View Profile"']) {
    assert.ok(card.includes(field), `missing ${field}`);
  }
  assert.match(card, /પ્રોફાઇલ જુઓ/);
  assert.match(card, /સંપર્ક નંબર/);
});
test('phone action uses ACTION_DIAL and validated permission-projected phone', () => {
  assert.match(card, /person\.publicDetails\["phone"\]/);
  assert.match(card, /verifiedDirectoryMobile\(person\.publicDetails\["phone"\]\)/);
  const normalizer = read('app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobsPhone.kt');
  assert.match(normalizer, /matches\(Regex\("\[6-9\]\[0-9\]\{9\}"\)\)/);
  assert.match(card, /Intent\.ACTION_DIAL/);
  assert.doesNotMatch(card, /ACTION_CALL|CALL_PHONE/);
});
test('profile details use the selected directory row; media uses the verified callable', () => {
  const detail = read('app/src/main/java/com/kutchmuslim/enterprise/features/jobs/JobCandidateProfilePage.kt');
  assert.match(card, /onClick = onViewProfile/);
  assert.match(page, /JobCandidateProfilePage\(selectedCandidate/);
  assert.match(detail, /"employmentType"/);
  assert.match(detail, /"industry"/);
  assert.match(detail, /JobCandidatePhotoRepository\.load/);
  assert.doesNotMatch(card, /Firebase|\.getReference\(|http\(|https\(|getDownloadUrl/);
  assert.doesNotMatch(detail, /FirebaseFirestore|FirebaseStorage|\.getReference\(|getDownloadUrl/);
});
