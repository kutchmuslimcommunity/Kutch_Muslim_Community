"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");

// Pure policy. Callables still authenticate and recheck Firestore inside transactions.
const { createHash } = require("node:crypto");
const {validateBilingualMap} = require("./bilingual_entry_policy");
const POLL_ID = /^[A-Za-z0-9_-]{1,96}$/;
const AUDIENCES = new Set(["everyone", "taluka", "cityVillage", "samaj"]);
const SHARD_COUNT = 32;

function pollStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_POLLS_V2 === "true" && id === env.KMC_POLLS_STAGING_PROJECT_ID;
}
function canonical(value) {
  return typeof value === "string" ? value.normalize("NFKC").trim() : "";
}
function validPollId(id) { return typeof id === "string" && POLL_ID.test(id); }
function validOptions(options) {
  if (!Array.isArray(options) || options.length < 2 || options.length > 6) return false;
  const normalized = options.map(canonical);
  return normalized.every(x => x.length > 0 && x.length <= 160 && !/[\u0000-\u001f]/.test(x)) &&
    new Set(normalized.map(x => x.toLocaleLowerCase("en"))).size === normalized.length;
}
function validStoredPoll(poll) {
  if (!poll || poll.published !== true || !["active", "closed"].includes(poll.status) ||
      typeof poll.question !== "string" || !poll.question.trim() || poll.question.length > 2000 ||
      !validOptions(poll.options) || !AUDIENCES.has(poll.audienceType) ||
      !Number.isSafeInteger(poll.startAtMs) || !Number.isSafeInteger(poll.endAtMs) ||
      poll.endAtMs <= poll.startAtMs ||
      typeof poll.anonymous !== "boolean" || typeof poll.showResultsBeforeClose !== "boolean") return false;
  return poll.audienceType === "everyone" ? poll.audienceValue === "" :
    typeof poll.audienceValue === "string" && canonical(poll.audienceValue).length > 0 &&
    canonical(poll.audienceValue).length <= 80;
}
function eligibleAudience(poll, member) {
  if (!validStoredPoll(poll) || !isUsableMemberAccount(member)) return false;
  if (poll.audienceType === "everyone") return true;
  const key = poll.audienceType === "cityVillage" ? "cityVillage" : poll.audienceType;
  return canonical(member[key]) !== "" && canonical(member[key]) === canonical(poll.audienceValue);
}
function pollState(poll, member, hasVoted, now) {
  if (!eligibleAudience(poll, member) || !Number.isFinite(now)) return null;
  const expired = now >= poll.endAtMs;
  const started = now >= poll.startAtMs;
  const closed = poll.status === "closed" || expired;
  return {
    canVote: started && !closed && !hasVoted,
    hasVoted: hasVoted === true,
    resultsVisible: closed || poll.showResultsBeforeClose === true,
    status: closed ? "Closed" : started ? "Active" : "Scheduled"
  };
}
function publicPoll(id, poll, state) {
  if (!validPollId(id) || !state) return null;
  const fields = validateBilingualMap(poll.bilingualFields,
    {question: poll.question}, {question: 2000}) || {};
  const translations = validatedOptions(poll.optionTranslations, poll.options) || {};
  return { id, question: poll.question, options: poll.options,
    ...(Object.keys(fields).length ? {bilingualFields: fields} : {}),
    ...(Object.keys(translations).length ? {optionTranslations: translations} : {}),
    status: state.status, startAtMs: poll.startAtMs, endAtMs: poll.endAtMs,
    anonymous: poll.anonymous, canVote: state.canVote,
    hasVoted: state.hasVoted, resultsVisible: state.resultsVisible };
}
function validatedOptions(value, options) {
  if (value === undefined) return {};
  if (!value || typeof value !== "object" || Array.isArray(value) ||
      Object.keys(value).some(option => !options.includes(option))) return null;
  const canonical = Object.fromEntries(options.map(option => [option, option]));
  const lengths = Object.fromEntries(options.map(option => [option, 160]));
  return validateBilingualMap(value, canonical, lengths);
}
function selectedIndex(poll, option) {
  return typeof option === "string" && option.length <= 160 && validOptions(poll?.options)
    ? poll.options.indexOf(option) : -1;
}
function voteShard(uid) {
  if (typeof uid !== "string" || !uid) return null;
  return createHash("sha256").update(uid).digest().readUInt32BE(0) % SHARD_COUNT;
}
function aggregateVotes(shardDocuments, options) {
  if (!validOptions(options) || !Array.isArray(shardDocuments) || shardDocuments.length > SHARD_COUNT)
    return null;
  const counts = Object.fromEntries(options.map(option => [option, 0]));
  let total = 0;
  for (const doc of shardDocuments) {
    const data = doc || {};
    if (!Number.isSafeInteger(data.totalVotes) || data.totalVotes < 0) return null;
    total += data.totalVotes;
    if (!Number.isSafeInteger(total)) return null;
    for (let i = 0; i < options.length; i++) {
      const n = data[`o${i}`] ?? 0;
      if (!Number.isSafeInteger(n) || n < 0) return null;
      counts[options[i]] += n;
    }
  }
  if (Object.values(counts).reduce((a,b) => a+b,0) !== total) return null;
  return { voteCounts: counts, totalVotes: total };
}
function validPollCreation(input, now) {
  if (!input || typeof input !== "object" || Array.isArray(input) ||
      Object.keys(input).some(k => !["question","options","audienceType","audienceValue","startAtMs","endAtMs","anonymous","showResultsBeforeClose","bilingualFields","optionTranslations"].includes(k))) return null;
  const question = canonical(input.question);
  const options = Array.isArray(input.options) ? input.options.map(canonical) : null;
  if (!question || question.length > 2000 || !validOptions(options) ||
      !AUDIENCES.has(input.audienceType) ||
      !Number.isSafeInteger(input.startAtMs) || !Number.isSafeInteger(input.endAtMs) ||
      input.startAtMs < now - 5 * 60 * 1000 || input.endAtMs <= input.startAtMs ||
      input.endAtMs > now + 366 * 24 * 60 * 60 * 1000 ||
      typeof input.anonymous !== "boolean" || typeof input.showResultsBeforeClose !== "boolean") return null;
  const audienceValue = input.audienceType === "everyone" ? "" : canonical(input.audienceValue);
  if (input.audienceType === "everyone" && input.audienceValue !== "" && input.audienceValue != null) return null;
  if (input.audienceType !== "everyone" && (!audienceValue || audienceValue.length > 80)) return null;
  const bilingualFields = validateBilingualMap(input.bilingualFields, {question}, {question: 2000});
  const optionTranslations = validatedOptions(input.optionTranslations, options);
  if (!bilingualFields || !optionTranslations) return null;
  return { question, options,
    ...(Object.keys(bilingualFields).length ? {bilingualFields} : {}),
    ...(Object.keys(optionTranslations).length ? {optionTranslations} : {}),
    audienceType: input.audienceType, audienceValue,
    startAtMs: input.startAtMs, endAtMs: input.endAtMs,
    anonymous: input.anonymous, showResultsBeforeClose: input.showResultsBeforeClose,
    published: true, status: "active" };
}
function authorizedPollPublisher(scope, input) {
  if (!scope || scope.status !== "active" || scope.canManagePolls !== true ||
      !Array.isArray(scope.allowedAudienceTypes) ||
      !scope.allowedAudienceTypes.includes(input.audienceType)) return false;
  if (input.audienceType === "everyone") return scope.districtWide === true;
  if (scope.districtWide === true) return true;
  if (input.audienceType === "taluka") return canonical(scope.taluka) === input.audienceValue;
  if (input.audienceType === "samaj") return canonical(scope.samaj) === input.audienceValue;
  if (input.audienceType === "cityVillage") return canonical(scope.cityVillage) === input.audienceValue;
  return false;
}
function budgetDecision(previous, now) {
  if (!Number.isSafeInteger(now) || now <= 0) return null;
  const elapsed = now - (previous?.windowStartMs || 0);
  const same = elapsed >= 0 && elapsed < 15 * 60 * 1000 &&
    Number.isSafeInteger(previous?.count) && previous.count >= 0;
  const count = same ? previous.count : 0;
  if (count >= 60) return null;
  return { count: count + 1, windowStartMs: same ? previous.windowStartMs : now };
}
module.exports = { pollStagingAllowed, validPollId, validOptions, validStoredPoll,
  eligibleAudience, pollState, publicPoll, selectedIndex, voteShard, aggregateVotes,
  validPollCreation, authorizedPollPublisher, budgetDecision, SHARD_COUNT };
