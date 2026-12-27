#!/usr/bin/env python3
"""Run pure Kotlin checks without Android or Firebase, and guard UI Gujarati numeral literals."""
from pathlib import Path
import re, subprocess, tempfile
root = Path(__file__).resolve().parents[1]
a = root / 'app/src/main/java/com/kutchmuslim/enterprise/features'
common = root / 'core/common/src/main/java/com/kutchmuslim/enterprise/core/common/bilingual/BilingualText.kt'
files = [common, a/'registration/RegistrationCatalog.kt', a/'registration/RegistrationDisplayCatalog.kt', a/'profile/specialized/common/model/SpecializedFieldModels.kt', a/'profile/common/model/ProfileDocumentValues.kt', a/'profile/specialized/matrimonial/MatrimonialProfileLogic.kt', a/'matrimonial/MatrimonialModels.kt', root/'tools/kotlin/V345DisplayChecks.kt']
with tempfile.TemporaryDirectory() as tmp:
    jar = Path(tmp)/'checks.jar'
    subprocess.run(['kotlinc', *map(str,files), '-include-runtime', '-d', str(jar)],check=True)
    subprocess.run(['java','-jar',str(jar)],check=True)
for f in [*a.rglob('*.kt'), *(root/'core').rglob('*.kt'), *(root/'core').rglob('*.xml')]:
    for i,line in enumerate(f.read_text().splitlines(),1):
        if re.search('[૦-૯]',line):
            assert "'૦'..'૯'" in line and f.name in {'CandidateMatching.kt','MatrimonialValidationV34.kt'}, (f,i,line)
print('App and core source: no Gujarati numeral display literals or generators')
