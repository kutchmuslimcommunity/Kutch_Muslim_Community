#!/usr/bin/env python3
"""Source isolation/contract guard only. NOT an Android compile or Firebase Emulator test."""
from pathlib import Path
import re
ROOT=Path(__file__).resolve().parents[1]
feature=ROOT/'app/src/main/java/com/kutchmuslim/enterprise/features/religious'
controller=(feature/'KmcReligiousScreen.kt').read_text()
ui=(feature/'ReligiousUi.kt').read_text()
repo=(feature/'ReligiousData.kt').read_text()
policy=(ROOT/'functions/institution_policy.js').read_text()
backend=(ROOT/'functions/institutions.js').read_text()
index=(ROOT/'functions/index.js').read_text()
rules=(ROOT/'security/staging/firestore.rules').read_text()
checks={
 'UI presentation has no Firebase client calls': not re.search(r'FirebaseFunctions|FirebaseFirestore|\.collection\s*\(',ui),
 'UI has bilingual editable inputs': 'BilingualEntryUi' in ui and 'onCounterpartChange' in ui,
 'Controller uses moderated server submission': 'submitInstitutionChangeV2' in controller,
 'Controller avoids direct institution writes': 'FirebaseFirestore' not in controller and '.update(data)' not in controller,
 'Directory reader uses a callable': 'listCommunityInstitutionsV2' in repo and 'FirebaseFirestore' not in repo,
 'Directory paging and cache': 'cursor: String' in repo and 'CACHE_MS' in repo,
 'Backend validates bilingual metadata': 'validateBilingualMap' in policy,
 'Backend enables App Check': 'enforceAppCheck: true' in backend,
 'Backend reviewer requires own claim': 'communityInstitutionReviewer' in policy,
 'Backend production project is excluded': 'kutchmuslimcommunity-12f45' in policy,
 'Backend uses Firestore transactions': 'db.runTransaction' in backend,
 'Backend exports all new callables': all(name in index for name in ['listCommunityInstitutionsV2','submitInstitutionChangeV2','reviewInstitutionChangeV2']),
 'Rules deny client writes to legacy institutions': all('match /'+name+'/{id} { allow read, write: if false; }' in rules for name in ['masjids','madresas']),
 'Rules close new private submissions': 'match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }' in rules,
 'Prayers retain separate Azan/Jamat fields': 'institutionPrayers' in ui and 'Azan' in ui and 'Jamat' in ui,
}
for name, ok in checks.items(): print(('PASS' if ok else 'FAIL')+'  '+name)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
if not all(checks.values()): raise SystemExit(1)
