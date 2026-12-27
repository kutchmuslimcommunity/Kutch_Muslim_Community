#!/usr/bin/env python3
"""Fast, offline guard against backend logic leaking into isolated Compose UI files.

Run: python tools/verify_ui_separation.py
This is NOT an Android compile or instrumentation test.
"""
from __future__ import annotations

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
FEATURES = ROOT / "app/src/main/java/com/kutchmuslim/enterprise/features"
CONTRACTS = {
    "jobs": ("KmcJobsScreen.kt", "JobsUi.kt", "JobsModels.kt", "JobsPageUi"),
    "polls": ("KmcPollsScreen.kt", "PollsUi.kt", "PollModels.kt", "PollsPageUi"),
    "content": ("KmcUpdatesScreen.kt", "UpdatesUi.kt", "UpdatesModels.kt", "UpdatesPageUi"),
    "members": ("KmcLeadershipScreen.kt", "LeadershipUi.kt", "LeadershipModels.kt", "LeadershipPageUi"),
    "help": ("KmcHelpScreen.kt", "HelpUi.kt", "HelpModels.kt", "HelpPageUi"),
    "feedback": ("KmcFeedbackScreen.kt", "FeedbackUi.kt", "FeedbackModels.kt", "FeedbackPageUi"),
}
FORBIDDEN_IN_UI = (
    r"\bcom\.google\.firebase\b",
    r"\bFirebase(?:Firestore|Auth|Functions|Storage)\b",
    r"\.getHttpsCallable\s*\(",
    r"\.collection\s*\(",
    r"\bandroid\.content\.Intent\b",
    r"\bandroid\.net\.Uri\b",
    r"\bandroid\.content\.ClipboardManager\b",
    r"\bMemberLoginRepository\b",
    r"\bgetSharedPreferences\s*\(",
    r"\bjava\.net\.\b",
)
errors: list[str] = []

for feature, (screen, ui, models, symbol) in CONTRACTS.items():
    directory = FEATURES / feature
    paths = [directory / filename for filename in (screen, ui, models)]
    for path in paths:
        if not path.is_file():
            errors.append(f"Missing {path.relative_to(ROOT)}")
    if any(not p.is_file() for p in paths):
        continue
    controller_text, ui_text, model_text = [p.read_text(encoding="utf-8") for p in paths]
    if symbol not in controller_text or symbol not in ui_text:
        errors.append(f"{feature}: {symbol} must be called by Screen and defined in UI file")
    if "@Composable" not in ui_text:
        errors.append(f"{feature}: presentation file must contain a Composable")
    if "MemberScreen(" in controller_text:
        errors.append(f"{feature}: screen must not render MemberScreen directly")
    for forbidden in FORBIDDEN_IN_UI:
        if re.search(forbidden, ui_text):
            errors.append(f"{feature}: forbidden backend/platform call in {ui}: {forbidden}")
    if re.search(r"\bcom\.google\.firebase\b|\bandroidx\.compose\b", model_text):
        errors.append(f"{feature}: UI models must remain independent of Firebase and Compose")

# Step 27: screen/renderer boundaries for newly isolated workflows. They
# intentionally reuse the existing domain models and repositories, so their
# model files do not need to be relocated or duplicated.
ADDITIONAL_CONTRACTS = {
    # Step 28: authentication behaviour belongs to the login screen and the
    # presentation components must remain platform and repository agnostic.
    "auth": [("KmcLoginScreen.kt", "LoginUi.kt", "LoginUi"),
             ("KmcLoginScreen.kt", "LoginSupportUi.kt", "LoginSupportUi"),
             # Step 29: Recovery rendering can be changed without touching
             # PhoneAuth callbacks, session lifetime, or password policy.
             ("KmcPasswordRecoveryScreen.kt", "RecoveryUi.kt", "RecoveryUi")],
    "family": [("KmcFamilyTreeScreen.kt", "FamilyTreeUi.kt", "FamilyTreeUi")],
    "religious": [("KmcReligiousScreen.kt", "ReligiousUi.kt", "ReligiousDirectoryUi"),
                  ("KmcReligiousScreen.kt", "ReligiousUi.kt", "InstitutionEditorUi")],
    "publish": [("KmcPublishScreen.kt", "PublishUi.kt", "PublishUi"),
                ("KmcPublicationReviewScreen.kt", "PublicationReviewUi.kt", "PublicationReviewUi")],
}
additional_checked = 0
for feature, pairs in ADDITIONAL_CONTRACTS.items():
    for screen_name, ui_name, symbol in pairs:
        directory = FEATURES / feature
        screen_path, ui_path = directory / screen_name, directory / ui_name
        if not screen_path.is_file() or not ui_path.is_file():
            errors.append(f"Missing {screen_path} or {ui_path}")
            continue
        screen_text = screen_path.read_text(encoding="utf-8")
        ui_text = ui_path.read_text(encoding="utf-8")
        if symbol not in screen_text or symbol not in ui_text:
            errors.append(f"{feature}: presentation component {symbol} not connected")
        if "@Composable" not in ui_text or "MemberScreen(" in screen_text:
            errors.append(f"{feature}: UI must be in a dedicated Composable presentation file")
        for forbidden in FORBIDDEN_IN_UI:
            if re.search(forbidden, ui_text):
                errors.append(f"{feature}: forbidden backend/platform API in {ui_name}: {forbidden}")
        additional_checked += 1

# New screens should follow these contracts; older screens are tracked in
# STEP24_UI_READINESS_AUDIT.md and are migrated one by one.
if errors:
    print("UI boundaries FAILED:")
    for issue in errors:
        print(" -", issue)
    sys.exit(1)
print(f"UI boundaries PASS: {len(CONTRACTS)} existing groups + {additional_checked} new presentation boundaries")
print("This static check does not certify visual quality or runtime functionality.")
