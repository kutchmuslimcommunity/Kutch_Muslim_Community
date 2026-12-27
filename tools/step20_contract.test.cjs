'use strict';
const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname,'..');
const file = name => fs.readFileSync(path.join(root,name),'utf8');
const index = JSON.parse(file('security/staging/firestore.indexes.json')).indexes;

test('new paginated public collections have explicit staging indexes', () => {
  assert.ok(index.some(x => x.collectionGroup === 'enterprisePublicListingsV2' &&
    x.fields.map(y => y.fieldPath).join(',') === 'category,__name__'));
  assert.ok(index.some(x => x.collectionGroup === 'enterpriseCommunitySubmissionsV2' &&
    x.fields.map(y => y.fieldPath).join(',') === 'uid,kind,__name__'));
});
test('catalog, Jobs, Help, Publish no longer query denied Firestore collections', () => {
  const files = [
    'core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt',
    'app/src/main/java/com/kutchmuslim/enterprise/features/jobs/KmcJobsScreen.kt',
    'app/src/main/java/com/kutchmuslim/enterprise/features/help/KmcHelpScreen.kt',
    'app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublishScreen.kt'
  ];
  for (const f of files) {
    const source = file(f);
    assert.doesNotMatch(source,/\.collection\("(?:users|job_postings|ambulances|legal_services|ambulance_bookings|registration_catalogs|catalogs)"\)/,f);
  }
});
test('census catalogs remain accessible via an App-Check protected callable', () => {
  const source=file('functions/registration_catalog_directory.js');
  assert.match(source,/enforceAppCheck: true/);
  assert.match(source,/stagingAllowed\(process\.env\)/);
  assert.match(file('functions/registration_catalog_directory_policy.js'),/approved !== true/);
});
test('private publications cannot directly create approved Firestore documents', () => {
  const source=file('functions/community_publication.js');
  assert.match(source,/status: "Pending"/);
  assert.match(source,/activePrivacyOwner/);
  assert.match(source,/enterpriseCommunitySubmissionLimitsV2/);
  assert.doesNotMatch(file('app/src/main/java/com/kutchmuslim/enterprise/features/publish/KmcPublishScreen.kt'),/\.runTransaction\s*\{/);
});
test('all newly added server callables enforce App Check and staging gates', () => {
  for (const f of ['functions/public_listings.js','functions/community_publication.js','functions/registration_catalog_directory.js']) {
    const source=file(f);
    assert.match(source,/enforceAppCheck: true/,f);
    assert.match(source,/stagingAllowed\(process\.env\)/,f);
  }
});
test('production project refuses accidentally enabled staging services', () => {
  for (const name of ['public_listing_policy','community_publication_policy','registration_catalog_directory_policy']) {
    const {stagingAllowed} = require(`../functions/${name}`);
    assert.equal(stagingAllowed({GCLOUD_PROJECT:'kutchmuslimcommunity-12f45',
      KMC_ENABLE_PUBLIC_LISTINGS_V2:'true',KMC_LISTINGS_STAGING_PROJECT_ID:'kutchmuslimcommunity-12f45',
      KMC_ENABLE_PUBLICATIONS_V2:'true',KMC_PUBLICATIONS_STAGING_PROJECT_ID:'kutchmuslimcommunity-12f45',
      KMC_ENABLE_CATALOGS_V2:'true',KMC_CATALOG_STAGING_PROJECT_ID:'kutchmuslimcommunity-12f45'}),false);
  }
});
