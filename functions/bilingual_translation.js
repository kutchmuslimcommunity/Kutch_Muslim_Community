"use strict";

const {createHash} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getFirestore} = require("firebase-admin/firestore");
const {translationRequest, translationStagingEnabled, detectLanguage} = require("./bilingual_translation_policy");
const REGION = "asia-south1";
const LIMITS = "enterpriseBilingualTranslationLimitsV2";

function requireEnabled() {
  if (!translationStagingEnabled(process.env)) {
    throw new HttpsError("failed-precondition", "Bilingual conversion is not enabled.");
  }
}

/** Cloud Functions ADC token: metadata endpoint, never an embedded API key. */
async function metadataAccessToken(fetchImpl = fetch) {
  const response = await fetchImpl(
    "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token",
    {headers: {"Metadata-Flavor": "Google"}, signal: AbortSignal.timeout(3000)}
  );
  if (!response.ok) throw Error("Credentials unavailable");
  const payload = await response.json();
  if (typeof payload.access_token !== "string" || !payload.access_token) throw Error("Credentials unavailable");
  return payload.access_token;
}

/** Uses Google Cloud Translation within the configured staging project. */
async function suggestTranslation(input, projectId, fetchImpl = fetch, tokenProvider = metadataAccessToken) {
  const token = await tokenProvider(fetchImpl);
  const endpoint = `https://translation.googleapis.com/v3/projects/${encodeURIComponent(projectId)}/locations/global:translateText`;
  const response = await fetchImpl(endpoint, {
    method: "POST",
    headers: {Authorization: `Bearer ${token}`, "Content-Type": "application/json"},
    body: JSON.stringify({contents: [input.text], mimeType: "text/plain",
      sourceLanguageCode: input.sourceLanguage, targetLanguageCode: input.targetLanguage}),
    signal: AbortSignal.timeout(8000)
  });
  if (!response.ok) throw Error("Translation unavailable");
  const payload = await response.json();
  const text = payload.translations?.[0]?.translatedText;
  if (typeof text !== "string" || text.length > 1200 ||
    detectLanguage(text) !== input.targetLanguage) throw Error("Translation unavailable");
  return text.trim();
}

/**
 * Anonymous census entry needs App Check plus a strict per-network budget.
 * No raw address or input text is retained in server-side rate limit records.
 * Disabled in production pending privacy/billing review and full emulator tests.
 */
function createBilingualSuggestionCallable({db = getFirestore(), translator = suggestTranslation} = {}) {
  return onCall({region: REGION, enforceAppCheck: true, maxInstances: 5,
    timeoutSeconds: 20, memory: "256MiB"}, async request => {
    requireEnabled();
    const input = translationRequest(request.data);
    if (!input) throw new HttpsError("invalid-argument", "Invalid text for conversion.");
    const ip = request.rawRequest?.ip;
    if (typeof ip !== "string" || !ip || ip.length > 120) {
      throw new HttpsError("resource-exhausted", "Conversion limit unavailable.");
    }
    const key = createHash("sha256")
      .update(`${process.env.KMC_TRANSLATION_RATE_SALT}:${ip}`).digest("hex");
    const limitRef = db.collection(LIMITS).doc(key);
    const now = Date.now();
    await db.runTransaction(async tx => {
      const snap = await tx.get(limitRef);
      const last = snap.data() || {};
      const start = typeof last.windowStartMs === "number" ? last.windowStartMs : now;
      const expired = now - start > 60 * 60 * 1000 || start > now;
      const count = expired ? 0 : (Number(last.count) || 0);
      const chars = expired ? 0 : (Number(last.characters) || 0);
      if (count >= 35 || chars + input.text.length > 2500) {
        throw new HttpsError("resource-exhausted", "Conversion limit reached.");
      }
      tx.set(limitRef, {windowStartMs: expired ? now : start,
        count: count + 1, characters: chars + input.text.length,
        expiresAtMs: (expired ? now : start) + 2 * 60 * 60 * 1000});
    });
    try {
      const project = process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT;
      const suggestion = await translator(input, project);
      if (typeof suggestion !== "string" || !suggestion.trim() ||
        detectLanguage(suggestion) !== input.targetLanguage) {
        throw Error("Conversion unavailable");
      }
      return {suggestion: suggestion.trim(), targetLanguage: input.targetLanguage,
        type: input.kind === "description" ? "translation" : "suggestedSpelling"};
    } catch (_) {
      // No personal text in logs or response; never fabricate a translated value.
      throw new HttpsError("unavailable", "Conversion is temporarily unavailable.");
    }
  });
}

module.exports = {createBilingualSuggestionCallable, suggestTranslation, metadataAccessToken};
