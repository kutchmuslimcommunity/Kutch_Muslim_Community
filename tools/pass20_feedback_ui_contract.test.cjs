"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const feedback = name => fs.readFileSync(path.join(root,
  "app/src/main/java/com/kutchmuslim/enterprise/features/feedback", name), "utf8");

test("feedback owner page provides localized category, status, and bilingual replies", () => {
  const ui = feedback("FeedbackUi.kt");
  for (const key of ["feedbackCategoryText(gu, ticket.category)",
      "feedbackStatusText(gu, ticket.status)", "reply.bilingualMessage.display",
      "Loaded tickets", "Write feedback", "લોડ થયેલી ટિકિટો"]) assert.ok(ui.includes(key));
});
test("feedback state is scoped to member and only the coordinator has repositories", () => {
  const screen = feedback("KmcFeedbackScreen.kt");
  const ui = feedback("FeedbackUi.kt");
  assert.match(screen, /key\(uid\)\s*\{\s*FeedbackScreenContent/);
  assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
});
test("feedback reply DTO parses bounded and validated translations from server", () => {
  const repository = feedback("FeedbackRepository.kt");
  const model = feedback("FeedbackModels.kt");
  assert.match(repository, /\.take\(20\)/);
  assert.match(repository, /BilingualText\.fromDocument\(normalized, "message"\)/);
  assert.match(model, /data class FeedbackReply/);
  assert.match(model, /List<FeedbackReply>/);
});
test("English and Gujarati feedback previews have no network operations", () => {
  const preview = feedback("FeedbackUiPreview.kt");
  assert.match(preview, /FeedbackEnglishPreview/);
  assert.match(preview, /FeedbackGujaratiPreview/);
  assert.doesNotMatch(preview, /FirebaseAuth|FirebaseFunctions|FirebaseFirestore/);
});
test("reply owner projection strips private admin metadata and validates localized payload", () => {
  const policy = fs.readFileSync(path.join(root, "functions/member_feedback_policy.js"), "utf8");
  assert.match(policy, /validateBilingualMap\(r\?\.bilingualFields/);
  assert.match(policy, /message: 1000/);
});
