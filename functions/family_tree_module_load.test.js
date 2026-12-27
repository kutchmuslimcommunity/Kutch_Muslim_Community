"use strict";

const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const Module = require("node:module");
const vm = require("node:vm");
const test = require("node:test");

/**
 * Load the production module without needing the Firebase SDK installed.
 * This catches top-level ReferenceErrors that `node --check` and pure graph
 * unit tests cannot detect, before Firebase CLI's source-analysis phase.
 */
function loadFamilyTreeModule() {
  const file = path.join(__dirname, "family_tree.js");
  const source = fs.readFileSync(file, "utf8");
  const realRequire = Module.createRequire(file);
  const fakeRequire = name => {
    if (name === "firebase-functions/v2/https") {
      return {
        onCall: (options, handler) => ({options, handler}),
        HttpsError: class HttpsError extends Error {}
      };
    }
    if (name === "firebase-admin/auth") {
      return {getAuth: () => ({})};
    }
    if (name === "firebase-admin/firestore") {
      return {getFirestore: () => ({})};
    }
    return realRequire(name);
  };
  const mockModule = {exports: {}};
  const wrapper = vm.runInThisContext(
    `(function (require, module, exports, __filename, __dirname) {\n${source}\n})`,
    {filename: file}
  );
  wrapper(fakeRequire, mockModule, mockModule.exports, file, __dirname);
  return mockModule.exports;
}

test("Family Tree callable loads without undefined top-level exports", () => {
  const mod = loadFamilyTreeModule();
  assert.equal(typeof mod.createMyFamilyTreeCallable, "function");
  assert.equal(typeof mod.ownerIdentityMatches, "function");
  assert.equal(typeof mod.findRelative, "function");

  const callable = mod.createMyFamilyTreeCallable({db: {}, auth: {}});
  assert.equal(callable.options.region, "asia-south1");
  assert.equal(callable.options.enforceAppCheck, true);
  assert.equal(typeof callable.handler, "function");
});
