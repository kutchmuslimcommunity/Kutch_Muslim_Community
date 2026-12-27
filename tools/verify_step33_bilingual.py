#!/usr/bin/env python3
"""Source-level contracts; not an Android or Firebase integration test."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
features = root / 'app/src/main/java/com/kutchmuslim/enterprise/features'
fn = root / 'functions'
checks = {
    'publish UI separated': (
        (features/'publish/PublicationBilingualInputUi.kt').exists()
        and 'Firebase' not in (features/'publish/PublicationBilingualInputUi.kt').read_text()
    ),
    'publish UI visual-only': 'import com.google.firebase' not in (features/'publish/PublishUi.kt').read_text(),
    'controller owns converter': 'BilingualConversionRepository' in (features/'publish/KmcPublishScreen.kt').read_text(),
    'publication submission keeps bilingual data': 'bilingualFields: data.bilingualFields' in (fn/'community_publication.js').read_text(),
    'bilingual publication allowlist': 'validatePublicationBilingual' in (fn/'community_publication_policy.js').read_text(),
    'moderation keeps bilingual data': 'publicPublicationBilingual' in (fn/'publication_review_policy.js').read_text(),
    'public directory enforces bilingual field validation': 'publicPublicationBilingual' in (fn/'public_listing_policy.js').read_text(),
    'jobs language-aware': 'BilingualText.fromDocument' in (features/'jobs/KmcJobsScreen.kt').read_text(),
    'family graph language-aware': 'displayName(gu:Boolean)' in (features/'family/FamilyGraph.kt').read_text(),
    'family projection consent-gated': 'familyVisibility(profile, isSelf)' in (fn/'family_tree_policy.js').read_text(),
    'financial and identity fields excluded': '"contact"' not in (features/'publish/PublicationBilingualFields.kt').read_text(),
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ': ' + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f'RESULT: {len(checks)} source-level checks passed; Android runtime remains unverified')
