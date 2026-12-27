"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = pathWithin => fs.readFileSync(path.join(root,pathWithin),"utf8");
const app = "app/src/main/java/com/kutchmuslim/enterprise/features/admin/";

test("role-management app layers are separated and remain staged",()=>{
  const ui=read(app+"AdminRoleUi.kt");
  const screen=read(app+"KmcAdminRoleScreen.kt");
  const repository=read(app+"AdminRoleRepository.kt");
  const desk=read(app+"KmcAdminDeskScreen.kt");
  assert.match(ui,/MemberScreen\("Admin Role Management", "એડમિન ભૂમિકા સંચાલન"/);
  assert.match(ui,/AdminRoleEnglishPreview/);
  assert.match(ui,/AdminRoleGujaratiPreview/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
  assert.doesNotMatch(repository,/@Composable|Modifier|AlertDialog/);
  assert.match(repository,/proposeAdminRoleChangeV2/);
  assert.match(repository,/listPendingAdminRoleChangesV2/);
  assert.match(repository,/decideAdminRoleChangeV2/);
  assert.match(screen,/AdminRoleRepository\.propose/);
  assert.match(screen,/AdminRoleRepository\.decide/);
  assert.match(desk,/KmcAdminRoleScreen/);
  assert.match(read(app+"AdminDeskUi.kt"),/onManage/);
});

test("independent backend approvals, founder protection and staging enforce fail-closed",()=>{
  const api=read("functions/admin_roles.js");
  const policy=read("functions/admin_roles_policy.js");
  assert.match(api,/adminStagingAllowed\(process\.env\)/);
  assert.match(api,/enforceAppCheck: true/);
  assert.match(api,/tx\.create\(auditRef,/);
  assert.match(api,/activePrivacyOwner/);
  assert.match(api,/p\.proposerUid === actor\.uid/);
  assert.match(api,/p\.targetUid === actor\.uid/);
  assert.match(api,/authorizedAdmin\(p\.proposerUid/);
  assert.match(api,/MAX_DAILY_PROPOSALS/);
  assert.match(api,/status:"provisioning"/);
  assert.match(api,/status:"revoked"/);
  assert.match(api,/setCustomUserClaims/);
  assert.match(policy,/targetMemberId === FOUNDER/);
  assert.match(policy,/actor\.role === "admin" && role === "subadmin"/);
});

test("private authority/proposal/audit/rate collections deny client access",()=>{
  const rules=read("security/staging/firestore.rules");
  for(const collection of ["enterpriseAdminAuthorityV2","enterpriseAdminProposalsV2",
    "enterpriseAdminAuditV2","enterpriseAdminRequestLimitsV2"])
    assert.match(rules,new RegExp(`match /${collection}/\\{(?:uid|id)\\} \\{ allow read, write: if false; \\}`));
  const indexes=JSON.parse(read("security/staging/firestore.indexes.json"));
  assert.ok(indexes.indexes.some(x=>x.collectionGroup==="enterpriseAdminProposalsV2"));
});

test("role change callables are exported, tested and documented as pending verification",()=>{
  const exports=read("functions/index.js");
  for(const name of ["proposeAdminRoleChangeV2","listPendingAdminRoleChangesV2","decideAdminRoleChangeV2"])
    assert.match(exports,new RegExp(`exports\\.${name}`));
  assert.match(read("functions/package.json"),/admin_roles\.test\.js/);
  const entry=JSON.parse(read("tools/ui_bilingual_coverage.json")).screens.find(x=>x.id==="admin");
  assert.equal(entry.uiSeparated,"partial");
  assert.match(entry.remaining,/Emulator integration/);
});
