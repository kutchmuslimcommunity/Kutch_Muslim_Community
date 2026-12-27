#!/usr/bin/env python3
"""Source/resource audit; does not emulate a live Android UI or Firebase."""
from pathlib import Path
from xml.etree import ElementTree as ET
root = Path(__file__).resolve().parents[1]
base = root / "core/localization/src/main/res"
keys = {}
for loc in ("values", "values-gu"):
    entries = {}
    for file in (base / loc).glob("strings*.xml"):
        for node in ET.parse(file).getroot():
            if node.tag == "string":
                name = node.attrib.get("name")
                if name:
                    assert name not in entries, f"Duplicate resource {name} in {loc}"
                    entries[name] = "".join(node.itertext())
    keys[loc] = entries
assert keys["values"], "English strings missing"
missing = keys["values"].keys() - keys["values-gu"].keys()
assert not missing, f"Missing Gujarati translations: {sorted(missing)}"
for loc in keys:
    corrupt = [k for k,v in keys[loc].items() if "àª" in v or "à«" in v]
    assert not corrupt, f"Text encoding corruption in {loc}: {corrupt}"
for relative, token in (
    ("app/src/main/java/com/kutchmuslim/enterprise/MainActivity.kt", "LocalKmcLanguage provides languageTag"),
    ("app/src/main/java/com/kutchmuslim/enterprise/features/registration/RegistrationUi.kt", "onLanguageChange(code)"),
    ("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcCensusActivationDialog.kt", "error?.let { Text(it.text"),
    ("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcFirstLoginOtpDialog.kt", "Text(error!!.text"),
):
    assert token in (root/relative).read_text(encoding="utf-8"), f"Missing language wiring: {relative}"
print(f"PASS localization source audit: {len(keys['values'])} English and {len(keys['values-gu'])} Gujarati resources, no missing keys or mojibake")
