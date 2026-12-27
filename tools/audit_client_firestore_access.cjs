'use strict';

/**
 * Source-level audit for Firestore access forbidden by security/staging/firestore.rules.
 * Findings are release blockers for the deny-by-default STAGING ruleset, not a
 * substitute for real Rules Emulator tests. Intentional private owner-doc reads
 * may be allowed, while collection queries of users/{uid} are never permitted.
 */
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const sourceDirs = [path.join(root, 'app', 'src', 'main', 'java'), path.join(root, 'core')];

function filesUnder(directory) {
  if (!fs.existsSync(directory)) return [];
  return fs.readdirSync(directory, {withFileTypes: true}).flatMap(item => {
    const target = path.join(directory, item.name);
    return item.isDirectory() ? filesUnder(target) : item.isFile() && target.endsWith('.kt') ? [target] : [];
  });
}

const explicitlyAllowed = new Set(['users', 'news']);

function classify(collection, followingSource, precedingSource = "") {
  // Nested owner-only subcollections are covered by the parent match /users/{uid}.
  // Their reads may be allowed; writes are still denied and require review.
  if (collection === "specializedProfiles" && /collection\s*\(\s*"users"\s*\)\s*\.document\s*\([^)]+\)\s*\.\s*$/.test(precedingSource)) {
    return {severity: "REVIEW", reason: "Nested specialized profile: owner-only GET allowed, all client mutations denied"};
  }
  if (!explicitlyAllowed.has(collection)) {
    return {severity: 'BLOCKER', reason: `No direct client access granted to ${collection} by complete staging rules`};
  }
  if (collection === 'users' && /^\s*\.where[A-Z]/.test(followingSource)) {
    return {severity: 'BLOCKER', reason: 'Collection query of private users is denied (only own document GET is allowed)'};
  }
  if (collection === 'users') {
    return {severity: 'REVIEW', reason: 'Verify document path is authenticated UID and write fields are allowlisted'};
  }
  if (collection === 'news') {
    return {severity: 'REVIEW', reason: 'Only Approved news reads are allowed; all client writes are denied'};
  }
  return {severity: 'BLOCKER', reason: 'Feedback tickets are server-only; use authenticated V2 callables'};
}

function scanCode(source, file) {
  const found = [];
  for (const m of source.matchAll(/\bcollection\s*\(\s*"([a-zA-Z_][a-zA-Z_0-9]*)"\s*\)/g)) {
    const collection = m[1];
    const following = source.slice(m.index + m[0].length, m.index + m[0].length + 170);
    const preceding = source.slice(Math.max(0, m.index - 180), m.index);
    const line = source.slice(0, m.index).split('\n').length;
    found.push({file, line, collection, ...classify(collection, following, preceding)});
  }
  return found;
}

function runAudit() {
  const findings = sourceDirs.flatMap(d => filesUnder(d).flatMap(file =>
    scanCode(fs.readFileSync(file, 'utf8'), path.relative(root, file).split(path.sep).join('/'))));
  return {
    title: 'KMC native client Firestore access versus complete staging Rules',
    scope: 'Static detection of literal Kotlin collection() calls only; dynamic collection names, callables and security semantics require human/Emulator review.',
    blockers: findings.filter(f => f.severity === 'BLOCKER'),
    review: findings.filter(f => f.severity === 'REVIEW'),
    status: findings.some(f => f.severity === 'BLOCKER') ? 'NOT_READY' : 'REVIEW_REQUIRED'
  };
}

if (require.main === module) {
  const report = runAudit();
  if (process.argv.includes('--json')) console.log(JSON.stringify(report, null, 2));
  else {
    console.log(`Client Firestore staging rules audit: ${report.blockers.length} BLOCKER calls, ${report.review.length} review calls`);
    for (const f of report.blockers) console.log(`BLOCKER ${f.file}:${f.line} [${f.collection}] ${f.reason}`);
    console.log(report.scope);
  }
  if (process.argv.includes('--strict') && report.blockers.length) process.exitCode = 1;
}

module.exports = {classify, scanCode, runAudit};
