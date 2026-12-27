#!/usr/bin/env python3
"""A status ledger for every feature screen; release mode fails until coverage is complete.

Running the source checker does NOT prove the claims in the ledger were device tested.
This deliberately remains a manual engineering accountability and acceptance gate.
"""
import json
import sys
from pathlib import Path
root = Path(__file__).resolve().parents[1]
manifest = json.loads((root / 'tools/ui_bilingual_coverage.json').read_text())
rows = manifest['screens']
required = [row for row in rows if row['scope'] == 'required']
unmet = [row for row in required if row['uiSeparated'] is not True or
         row['bilingualView'] is not True or
         row['bilingualEntry'] not in (True, 'not-applicable')]
print(f"Tracked: {len(rows)}; required: {len(required)}; unfinished: {len(unmet)}")
for row in required:
    complete = row not in unmet
    print(f"{'SOURCE OK' if complete else 'PENDING':9} {row['id']:15} {row['remaining']}")
if '--release' in sys.argv and unmet:
    print('RELEASE BLOCKED: incomplete bilingual UI/data separation coverage')
    raise SystemExit(1)
