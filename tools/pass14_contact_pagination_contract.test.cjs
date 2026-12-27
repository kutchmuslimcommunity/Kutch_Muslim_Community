"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..");
const text = filename => fs.readFileSync(path.join(root, filename),"utf8");
const server=text("functions/specialized_contact.js");
const repo=text("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactRepository.kt");
const ui=text("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactUi.kt");
const controller=text("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactRequestsController.kt");
const indexes=JSON.parse(text("security/staging/firestore.indexes.json"));
test("history is bounded and uses scoped, immutable-creation document cursor",()=>{
  assert.match(server,/CONTACT_PAGE_SIZE = 20/);
  assert.match(server,/\.limit\(CONTACT_PAGE_SIZE \+ 1\)/);
  assert.match(server,/value\?\.\[key\] !== uid \|\| value\?\.type !== type/);
  assert.match(server,/\.startAfter\(marker\)/);
  assert.match(server,/orderBy\("createdAt", "desc"\)\.orderBy\("__name__", "desc"\)/);
  assert.match(server,/approvedContactNumber\(/);
  assert.match(server,/!value\.createdAt/);
});
test("both directions have Firestore pagination indexes",()=>{
  for(const field of ["ownerUid","requesterUid"]) {
    assert.ok(indexes.indexes.some(idx=>idx.collectionGroup==="enterprise_contact_requests" &&
      idx.queryScope==="COLLECTION" &&
      idx.fields.map(f=>`${f.fieldPath}:${f.order}`).join(",")===
        `${field}:ASCENDING,type:ASCENDING,createdAt:DESCENDING,__name__:DESCENDING`));
  }
});
test("UI shows load-more, merges results without duplicate and ignores stale replies",()=>{
  assert.match(repo,/data class ContactRequestsPage/);
  assert.match(repo,/params\["cursor"\] = cursor/);
  assert.match(ui,/Load older requests/);
  assert.match(controller,/results = results \+ page\.requests\.filter \{ seen\.add\(it\.id\) \}/);
  assert.match(controller,/serial == loadSerial/);
  assert.match(ui,/જૂની વિનંતીઓ લોડ કરો/);
});
test("pagination tests run as part of backend test script",()=>{
  const pack=JSON.parse(text("functions/package.json"));
  assert.match(pack.scripts.test,/specialized_contact_pagination\.test\.js/);
});
