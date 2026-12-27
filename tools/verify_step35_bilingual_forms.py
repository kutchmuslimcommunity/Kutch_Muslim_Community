#!/usr/bin/env python3
"""Scope-specific source contracts. Does not replace Android/Firebase integration tests."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
app = ROOT / "app/src/main/java/com/kutchmuslim/enterprise/features"
checks = []
def check(name, condition):
    checks.append((name, condition))
    print(("PASS" if condition else "FAIL") + " " + name)
def text(relative):
    return (app / relative).read_text(encoding="utf-8")

for ui in ["bilingual/BilingualEntryUi.kt", "feedback/FeedbackUi.kt", "help/HelpUi.kt", "polls/PollsUi.kt"]:
    content = text(ui)
    check(f"visual-only {ui}", bool(re.search(r"@Composable", content)) and
          not re.search(r"com\.google\.firebase|FirebaseFirestore|FirebaseFunctions|\.getHttpsCallable\(", content))

feedback = text("feedback/KmcFeedbackScreen.kt")
check("Feedback controller owns translation", "BilingualConversionRepository" in feedback and
      "messageTranslation" in feedback and "LaunchedEffect(message)" in feedback)
check("Feedback repository sends validated metadata", "bilingualFields" in text("feedback/FeedbackRepository.kt"))
check("Feedback history displays the selected language", "bilingualMessage.display" in text("feedback/FeedbackUi.kt"))
help_controller = text("help/KmcHelpScreen.kt")
check("Ambulance coordinator owns form state and conversion", "bookingDraft" in help_controller and
      "BilingualConversionRepository" in help_controller and "resetBooking()" in help_controller)
help_ui = text("help/HelpUi.kt")
check("Ambulance UI does not own Firebase or original input state", "BilingualEntryUi(" in help_ui and
      "var draft by remember" not in help_ui and "onBookingValueChange" in help_ui)
check("Ambulance keeps mobile and date canonical", 'onValueChange("mobile"' in help_ui and
      'onValueChange("requiredDateTime"' in help_ui)
check("Poll options remain unmodified vote identifiers", "onVote(poll.id, option)" in text("polls/PollsUi.kt") and
      "optionBilingual[option]" in text("polls/PollsUi.kt"))
check("Poll repository maps bilingual metadata outside UI", "BilingualText.fromDocument" in text("polls/PollsRepository.kt"))
for f in ["feedback/FeedbackRepository.kt", "help/HelpRepository.kt", "polls/PollsRepository.kt"]:
    check(f"transport only {f}", "@Composable" not in text(f))

failed = [name for name, success in checks if not success]
print(f"RESULT {len(checks) - len(failed)}/{len(checks)}")
if failed: raise SystemExit(1)
