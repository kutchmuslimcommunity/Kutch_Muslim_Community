'use strict';

const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const assert = require('node:assert/strict');

const root = path.resolve(__dirname, '..');
const dir = path.join(root, 'app/src/main/java/com/kutchmuslim/enterprise/features/registration');
const file = name => fs.readFileSync(path.join(dir, name), 'utf8');
const screen = file('KmcRegistrationScreen.kt');
const visual = file('RegistrationUi.kt');
const shared = file('RegistrationUiState.kt');
const previews = file('RegistrationUiPreview.kt');
const form = file('RegistrationFormAndValidation.kt');

test('Registration screen still exposes original navigation contract', () => {
  assert.match(screen, /fun KmcRegistrationScreen\(\s*onBack: \(\) -> Unit,\s*onRegistered: \(\) -> Unit,\s*onLanguageChange: \(String\) -> Unit/);
});

test('Registration screen still retains census submission and private member lookup', () => {
  assert.match(screen, /RegistrationRepository\(\)/);
  assert.match(screen, /repository\.register\(data\)/);
  assert.match(screen, /repository\.lookupMember\(memberId\)/);
  assert.match(screen, /RegistrationData\(/);
});

test('UI is pure presentation with no Firebase repository, credentials or direct network calls', () => {
  for (const snippet of ['RegistrationRepository', 'FirebaseAuth', 'FirebaseFirestore', 'FirebaseFunctions', 'httpsCallable', 'repository.register', 'repository.lookupMember']) {
    assert.ok(!visual.includes(snippet), `UI must not contain ${snippet}`);
  }
  assert.match(visual, /internal fun RegistrationUi\(/);
  assert.match(screen, /RegistrationUi\(/);
});

test('Form preserves original registration fields and conditional family fields', () => {
  for (const field of ['memberId', 'name', 'surname', 'dob', 'mobile', 'fatherId', 'motherId', 'husbandId', 'dependentIds', 'photoJpeg']) {
    assert.match(form, new RegExp(`\\b${field}\\b`));
  }
  assert.match(visual, /fetchRelative\(/);
  assert.match(visual, /fetchDependent\(/);
});

test('All five original registration step headings remain in visual file', () => {
  for (const key of ['kmc_reg_identity', 'kmc_reg_family', 'kmc_reg_location', 'kmc_reg_career', 'kmc_reg_review']) {
    assert.ok(visual.includes(key), key);
  }
});

test('Dependent conditional validation and catalog synchronization remain in coordinator', () => {
  for (const snippet of ['eligibleForDependents(form, age)', 'firstError(', 'listSharedOptions()', 'RegistrationCatalog.normalized', 'otherValues = newlyEntered']) {
    assert.ok(screen.includes(snippet), snippet);
  }
});

test('UI sends data-changing events through passed actions', () => {
  for (const snippet of ['actions.onSubmit', 'actions.onFetchRelative', 'actions.onFetchDependent', 'actions.onCapturePhoto', 'actions.onChoosePhoto']) {
    assert.ok(visual.includes(snippet), snippet);
  }
  assert.match(screen, /onSubmit = ::submit/);
});

test('Presentation state is shared explicitly and keeps navigation step saveable', () => {
  assert.match(shared, /val step = rememberSaveable \{ mutableIntStateOf\(0\) \}/);
  assert.match(shared, /val accepted: MutableState<Boolean>/);
  assert.match(shared, /val success: MutableState<RegistrationOutcome\?>/);
  assert.match(screen, /val state = rememberRegistrationScreenState\(\)/);
});

test('Photograph editor and success dialog are still present in presentation', () => {
  for (const snippet of ['RegPhotoEditor(', 'RegDobWheel(', 'ModalBottomSheet(', 'LR.string.kmc_reg_success', 'LR.string.kmc_reg_success_photo_warning']) {
    assert.ok(visual.includes(snippet), snippet);
  }
});

test('English and Gujarati Studio previews do not construct Firebase clients', () => {
  assert.match(previews, /RegistrationEnglishPreview/);
  assert.match(previews, /RegistrationGujaratiPreview/);
  assert.match(previews, /LocalKmcLanguage provides language/);
  assert.ok(!previews.includes('RegistrationRepository'));
});

