#!/usr/bin/env python3
"""Offline UI/presentation contract checks. This is NOT an Android compile test."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/kutchmuslim/enterprise/features"
checks = []
def check(label, passed):
    checks.append((label, passed))
    print(("PASS" if passed else "FAIL") + ": " + label)
def read(path): return (SRC / path).read_text(encoding="utf8")

separated = {
    "home/NearbyMasjid.kt": ("home/NearbyMasjidUi.kt", "NearbyMasjidUi("),
    "content/KmcUpdatesScreen.kt": ("content/UpdatesUi.kt", "UpdatesPageUi("),
    "members/KmcLeadershipScreen.kt": ("members/LeadershipUi.kt", "LeadershipPageUi("),
    "help/KmcHelpScreen.kt": ("help/HelpUi.kt", "HelpPageUi("),
    "religious/KmcReligiousScreen.kt": ("religious/ReligiousUi.kt", "ReligiousDirectoryUi("),
    "publish/KmcPublicationReviewScreen.kt": ("publish/PublicationReviewUi.kt", "PublicationReviewUi("),
}
for controller, (ui, call) in separated.items():
    check(controller + " calls separate UI", call in read(controller) and call in read(ui))
    ui_src = read(ui)
    check(ui + " has no Firebase/Location services", not re.search(
        r"import com\.google\.firebase|FirebaseFirestore|FirebaseFunctions|LocationManager|requestLocationUpdates|\.getHttpsCallable\(", ui_src))
for file in ["home/HomeComponents.kt", "home/KmcHomeScreen.kt", "home/NearbyMasjid.kt"]:
    check(file + " bilingual announcements or place", "displayText(" in read(file) or "localizedFirst(" in read(file))
for file in ["content/KmcUpdatesScreen.kt", "members/KmcLeadershipScreen.kt", "help/HelpRepository.kt", "religious/ReligiousUi.kt", "publish/PublicationReviewUi.kt"]:
    check(file + " reads bilingual public data", "localizedText(" in read(file) or "localizedFirst(" in read(file))
check("search matches both languages", "matchesAnyLanguage(" in read("religious/KmcReligiousScreen.kt") and "matchesAnyLanguage(" in read("members/KmcLeadershipScreen.kt"))
check("common adapter validates originals", "BilingualText.fromDocument" in read("shared/LocalizedPublicFields.kt"))
check("Home keeps older news", "if (title.originalText.isBlank()) return text" in read("home/HomeModels.kt"))
failed = [label for label, ok in checks if not ok]
print(f"TOTAL: {len(checks) - len(failed)}/{len(checks)} checks passed")
if failed: raise SystemExit(1)
