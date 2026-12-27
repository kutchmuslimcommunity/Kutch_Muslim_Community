#!/usr/bin/env python3
"""Compile and execute the pure Kotlin bilingual view-model checks.

Runs with a tiny test-only PublicRecord stub, never included in the Android app.
Requirements: JDK and kotlinc available in PATH. Does not compile Android.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'app/src/main/java/com/kutchmuslim/enterprise/features'
with tempfile.TemporaryDirectory(prefix='kmc_step34_') as tmp:
    stub = Path(tmp) / 'PublicRecordStub.kt'
    stub.write_text('''package com.kutchmuslim.enterprise.features.shared
internal data class PublicRecord(val id: String, val fields: Map<String, Any?>) {
    fun text(key: String) = fields[key]?.toString().orEmpty()
}
''')
    jar = Path(tmp) / 'checks.jar'
    files = [
        ROOT / 'core/common/src/main/java/com/kutchmuslim/enterprise/core/common/bilingual/BilingualText.kt',
        SOURCE / 'shared/LocalizedPublicFields.kt',
        SOURCE / 'home/HomeModels.kt',
        ROOT / 'tools/kotlin/Step34BilingualDisplayChecks.kt',
        stub,
    ]
    try:
        subprocess.run(['kotlinc', *(str(f) for f in files), '-include-runtime', '-d', str(jar)], check=True)
        subprocess.run(['java', '-jar', str(jar)], check=True)
    except FileNotFoundError as ex:
        sys.exit(f'Missing developer tool: {ex.filename}')
