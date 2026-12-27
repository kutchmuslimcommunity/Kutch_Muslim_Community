'use strict';

/**
 * Offline Kotlin -> Firebase Functions contract check.
 * Static presence check ONLY. It cannot prove runtime, IAM, App Check or API compatibility.
 * Use --report-only to print without failing. Default exit code is nonzero on missing names.
 */
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const srcRoot = path.join(root, 'app', 'src', 'main', 'java');
const coreRoot = path.join(root, 'core');
const functionsRoot = path.join(root, 'functions');

function filesUnder(dir, predicate) {
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap(entry => {
    const target = path.join(dir, entry.name);
    if (entry.isDirectory()) return filesUnder(target, predicate);
    return entry.isFile() && predicate(target) ? [target] : [];
  });
}

function exportedNames() {
  const entry = fs.readFileSync(path.join(functionsRoot, 'index.js'), 'utf8');
  const result = new Set();
  const modules = [path.join(functionsRoot, 'index.js')];
  for (const [, relativeName] of entry.matchAll(/Object\.assign\s*\(\s*exports\s*,\s*require\s*\(\s*['"](\.\/[^'"]+)['"]\s*\)\s*\)/g)) {
    const filename = path.join(functionsRoot, relativeName + '.js');
    if (!fs.existsSync(filename)) throw Error(`Missing export module: ${filename}`);
    modules.push(filename);
  }
  for (const filename of modules) {
    const content = fs.readFileSync(filename, 'utf8');
    for (const [, name] of content.matchAll(/\bexports\.([A-Za-z][A-Za-z0-9_]*)\s*=/g)) result.add(name);
  }
  return result;
}

function callerNames() {
  const matches = new Map();
  for (const filename of [ ...filesUnder(srcRoot, f => f.endsWith('.kt')),
    ...filesUnder(coreRoot, f => f.endsWith('.kt')) ]) {
    const content = fs.readFileSync(filename, 'utf8');
    for (const [, name] of content.matchAll(/\bgetHttpsCallable\s*\(\s*"([A-Za-z][A-Za-z0-9_]*)"\s*\)/g)) {
      if (!matches.has(name)) matches.set(name, []);
      matches.get(name).push(path.relative(root, filename).replaceAll('\\', '/'));
    }
  }
  return matches;
}

const exported = exportedNames();
const callers = callerNames();
const missing = [...callers].filter(([name]) => !exported.has(name)).map(([name, files]) => ({name, callers: files}));
const found = [...callers].filter(([name]) => exported.has(name)).map(([name]) => name);
const report = {
  title: 'Native app -> checked-in Firebase callable export coverage',
  limitation: 'Static declaration only: does not test deployment, authorization, request/response schema, or dynamic call names.',
  checkedCount: callers.size,
  found: found.sort(),
  missing: missing.sort((a,b) => a.name.localeCompare(b.name)),
  warning: 'Call sites using a computed/dynamic name must be reviewed manually.'
};
if (process.argv.includes('--json')) {
  console.log(JSON.stringify(report, null, 2));
} else {
  console.log(`Kotlin callable declarations: ${callers.size}; local exports: ${found.length}; missing: ${missing.length}`);
  for (const item of missing) console.log(`MISSING ${item.name} (${item.callers.join(', ')})`);
  console.log(report.limitation);
}
if (missing.length && !process.argv.includes('--report-only')) process.exitCode = 1;
