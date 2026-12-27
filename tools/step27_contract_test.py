#!/usr/bin/env python3
"""Step 27 source-level UI/logic regressions; no Android compiler or Firebase needed."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
FEATURES = ROOT / 'app/src/main/java/com/kutchmuslim/enterprise/features'

class Step27Contracts(unittest.TestCase):
    def text(self, feature, filename):
        return (FEATURES / feature / filename).read_text(encoding='utf-8')

    def test_publish_keeps_existing_submission_endpoints(self):
        screen = self.text('publish', 'KmcPublishScreen.kt')
        for callable_name in ['submitCommunityPublicationV2', 'attachCommunityPublicationPhotoV2',
                              'lookupCommunityMemberV2', 'deleteCommunityPublicationV2']:
            self.assertIn(f'"{callable_name}"', screen)
        self.assertIn('PublishUi(', screen)

    def test_publish_review_keeps_backend_authorization(self):
        screen = self.text('publish', 'KmcPublicationReviewScreen.kt')
        self.assertIn('"reviewCommunityPublicationV2"', screen)
        self.assertIn('PublicationReviewDecisionUi(', screen)
        ui = self.text('publish', 'PublicationReviewUi.kt')
        self.assertIn('identityConfirmed', ui)
        self.assertIn('"INCOMPLETE"', ui)
        self.assertIn('"DUPLICATE"', ui)

    def test_family_still_loads_private_consent_based_callable(self):
        repo = self.text('family', 'FamilyRepository.kt')
        screen = self.text('family', 'KmcFamilyTreeScreen.kt')
        self.assertIn('getMyFamilyTreeV2', repo)
        self.assertIn('FamilyTreeUi(', screen)
        self.assertIn('onSelectRelative = ::selectRelative', screen)

    def test_religious_editor_still_keeps_prayer_update_and_validation(self):
        ui = self.text('religious', 'ReligiousUi.kt')
        screen = self.text('religious', 'KmcReligiousScreen.kt')
        self.assertIn('institutionPrayers.flatMap', screen)
        # Since Step 36+, writes go through a server-authorized submission
        # rather than directly updating Firestore from the Android screen.
        self.assertIn('getHttpsCallable("submitInstitutionChangeV2")', screen)
        self.assertIn('MigrationRules.validPhone', screen)
        self.assertIn('coordinates(PublicRecord(', screen)
        self.assertNotIn('FirebaseFirestore.getInstance()', screen)
        self.assertIn('onValueChange(field, "")', ui)  # explicit prayer-time clear
        # Trust became a reviewed/approved institution category in Pass 1.
        self.assertIn('"trusts" -> institutionTrustFields', screen)
        self.assertIn('InstitutionField("trustType"', ui)

    def test_existing_home_card_order_untouched(self):
        file = self.text('home', 'HomeFeatureCatalog.kt')
        names = ['Job', 'Matrimony', 'Emergency', 'Assistance', 'Family Tree',
                 'Publish', 'Masjid / Madresa / Trust', 'Members', 'Loan', 'Donations']
        indices = [file.find('"'+name+'"') for name in names]
        self.assertTrue(all(i >= 0 for i in indices), indices)
        self.assertEqual(indices, sorted(indices))

    def test_ui_files_do_not_own_network_logic(self):
        paths = ['family/FamilyTreeUi.kt', 'religious/ReligiousUi.kt',
                 'publish/PublishUi.kt', 'publish/PublicationReviewUi.kt']
        for path in paths:
            data = (FEATURES / path).read_text(encoding='utf-8')
            with self.subTest(path=path):
                self.assertNotRegex(data, r'\bimport com\.google\.firebase|\.getHttpsCallable\s*\(|FirebaseFirestore\.getInstance')
                self.assertNotRegex(data, r'\bandroid\.content\.Intent|\bandroid\.net\.Uri')

if __name__ == '__main__':
    unittest.main(verbosity=2)
