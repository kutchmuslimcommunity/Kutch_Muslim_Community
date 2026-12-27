'use strict';
// The Firestore and Storage suites share one project and must run serially
// because both seed and reset emulator data in test.before().
const PROJECT_ID = 'demo-kmc-step9';
module.exports = {
  PROJECT_ID,
  BUCKET: `gs://${PROJECT_ID}.appspot.com`,
  FIRESTORE_HOST: '127.0.0.1',
  FIRESTORE_PORT: 8080,
  STORAGE_PORT: 9199
};
