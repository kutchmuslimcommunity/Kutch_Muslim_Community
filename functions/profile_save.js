"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { validateSaveRequest, activePrivacyOwner, stagingProfileSaveAllowed,
  careerPublicationEligible } = require("./profile_save_policy");

const { productionMainProfileAllowed, productionOwner, productionPatch } = require("./main_profile_production_policy");
const dependents = require("./main_profile_dependent_policy");
const spouse = require("./main_profile_spouse_correction");
const parent = require("./main_profile_parent_correction");
const familyEdit = require("./main_profile_family_self_service");
const receipts = require("./profile_request_receipt");
const photos = require("./profile_photo_revision");
const catalogs = require("./main_profile_custom_catalog");

const OPTIONS = {
  region: "asia-south1", memory: "256MiB", timeoutSeconds: 45,
  maxInstances: 10, enforceAppCheck: true
};

function createSaveMyProfileCallable({ db = getFirestore(), auth = getAuth(), storage } = {}) {
  return onCall(OPTIONS, async request => {
    const production = productionMainProfileAllowed(process.env);
    if (!production && !stagingProfileSaveAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Profile editing is not enabled.");
    }
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in again.");
    // Reject unbounded payloads before starting a transaction.
    if (!request.data || JSON.stringify(request.data).length > 180000) {
      throw new HttpsError("invalid-argument", "Profile update is too large.");
    }
    // Durable requests are bound to the account that created the encrypted outbox.
    // Older direct callers omit this field and retain their existing validation.
    const {payload:data, receipt} = receipts.extract(request.data, uid, "profile");
    const authUser = await auth.getUser(uid);
    const userRef = db.collection("users").doc(uid);
    let result;
    await db.runTransaction(async tx => {
      const snapshot = await tx.get(userRef);
      const previous = snapshot.data();
      if (!activePrivacyOwner(uid, previous, authUser)) {
        throw new HttpsError("permission-denied", "Verified account is required.");
      }
      // Authenticate the current owner first. A committed token is checked before revision validation.
      const replay = await receipts.prior(tx, db, receipt, uid, previous.memberId);
      if (replay) { result = replay; return; }
      const complete = response => receipts.commit(tx, db, receipt, uid, previous.memberId, response);
      const savedAt = previous.updatedAt?.toMillis?.() ?? null;
      if (savedAt !== data.revision) {
        throw new HttpsError("aborted", "Profile was changed elsewhere. Reload and retry.");
      }
      if (Object.hasOwn(data.main || {}, "profilePhotoJpeg")) {
        const photo=photos.parsePhoto(data,receipt,uid);
        if(!production||!photo) throw new HttpsError("invalid-argument","Invalid photo request.");
        const id=previous.memberId;
        const [claim,v2,v4]=(await Promise.all([
          tx.get(db.collection("enterpriseMemberIdClaimsV2").doc(id)),
          tx.get(db.collection("enterpriseCensusMembersV2").doc(id)),
          tx.get(db.collection("enterpriseCensusMembersV4").doc(id))])).map(s=>s.data());
        if(!productionOwner(uid,previous,authUser,claim,v2,v4)) throw new HttpsError("permission-denied","Verified census ownership is required.");
        await photos.ensurePhoto(storage || require("firebase-admin/storage").getStorage(),photo,HttpsError);
        tx.update(userRef,{profilePhotoPath:photo.path,profilePhotoUrl:"",bloodDirectoryPhotoPath:data.main.bloodPhotoDisclosureVersion===1 && require("./blood_directory_policy").bloodOptIn(previous) ? photo.path : null,matrimonialOwnerPhotoAuthorized:data.main.matrimonialPhotoDisclosureVersion === 1 && require("./census_directory_policy").yes(previous.interestedInMarriage),jobsOwnerPhotoAuthorized:data.main.jobsPhotoDisclosureVersion === 1,...(data.main.jobsPhotoDisclosureVersion === 1 ? {jobPhotoConsent:"Yes"} : {}),updatedAt:FieldValue.serverTimestamp()});
        tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(),{uid,memberId:id,changedFields:["profilePhotoPath"],changedAt:FieldValue.serverTimestamp()});
        result=complete({saved:true,specializedTypes:[]});return;
      }
      if (Object.hasOwn(data.main || {}, "familyReferenceEdit")) {
        if (!production || !dependents.enabled(process.env) || !familyEdit.validRequest(data))
          throw new HttpsError("invalid-argument", "Invalid family details or saving is disabled.");
        const e=data.main.familyReferenceEdit, id=previous.memberId;
        const claims=db.collection("enterpriseMemberIdClaimsV2"), v2c=db.collection("enterpriseCensusMembersV2"), v4c=db.collection("enterpriseCensusMembersV4"), users=db.collection("users");
        const v2Ref=v2c.doc(id), v4Ref=v4c.doc(id), deps=v4Ref.collection("dependents");
        const [claim,v2,v4]=(await Promise.all([claims.doc(id),v2Ref,v4Ref].map(ref=>tx.get(ref)))).map(s=>s.data());
        if (!productionOwner(uid,previous,authUser,claim,v2,v4)) throw new HttpsError("permission-denied", "Verified census ownership is required.");
        const ctx=familyEdit.context(previous,v2,v4,e);
        if(!ctx) throw new HttpsError("failed-precondition", "Check family relationship and duplicate IDs.");
        const [a,b,c,u,oldDep,newDep]=await Promise.all([
          e.memberId?tx.get(v2c.doc(e.memberId)):null,e.memberId?tx.get(v4c.doc(e.memberId)):null,
          e.memberId?tx.get(claims.doc(e.memberId)):null,e.memberId?tx.get(users.where("memberId","==",e.memberId).limit(2)):null,
          ctx.depId?tx.get(deps.doc(ctx.depId)):null,ctx.depId&&e.memberId&&e.memberId!==ctx.depId?tx.get(deps.doc(e.memberId)):null]);
        if((u?.docs.length||0)>1)throw new HttpsError("failed-precondition", "Check family relationship and duplicate IDs.");
        const patch=familyEdit.plan({profile:previous,v2,v4,e,records:[a?.data(),b?.data(),...(u?.docs||[]).map(d=>d.data())].filter(Boolean),claim:c?.data(),oldDoc:oldDep?.data(),newDoc:newDep?.data()});
        if(!patch)throw new HttpsError("failed-precondition", "Check family details, relationship and saved records.");
        const d=patch.dependent;
        if(d?.positions.length){
          const rows=await Promise.all(d.positions.map(r=>tx.get(deps.doc(r.id))));
          if(rows.some((snap,i)=>{const row=snap.data();return !row||row.parentMemberId!==id||row.memberId!==d.positions[i].id||row.registrationSchemaVersion!==4||row.position!==d.positions[i].position+1;}))
            throw new HttpsError("failed-precondition", "Check family details, relationship and saved records.");
        }
        const stamp=FieldValue.serverTimestamp();
        tx.update(userRef,{...patch.user,updatedAt:stamp});tx.update(v2Ref,{...patch.registry,updatedAt:stamp});tx.update(v4Ref,{...patch.fieldwise,updatedAt:stamp});
        if(d){
          if(d.remove){tx.delete(deps.doc(d.old));for(const row of d.positions)tx.update(deps.doc(row.id),{position:row.position,updatedAt:stamp});}
          else if(d.old===d.next)tx.update(deps.doc(d.next),{...d.data,updatedAt:stamp});
          else{tx.create(deps.doc(d.next),{...d.data,updatedAt:stamp});tx.delete(deps.doc(d.old));}
        }
        tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(),{uid,memberId:id,changedFields:[patch.key],familyReferenceEdit:true,changedAt:stamp});
        result=complete({saved:true,specializedTypes:[]});return;
      }
      if (Object.hasOwn(data.main || {}, "spouseCorrection")) {
        if (!production || !dependents.enabled(process.env) || !spouse.validRequest(data))
          throw new HttpsError("failed-precondition", "Spouse correction is not enabled or invalid.");
        const id = previous.memberId, correction = data.main.spouseCorrection;
        const claimRef = db.collection("enterpriseMemberIdClaimsV2").doc(id);
        const v2Collection = db.collection("enterpriseCensusMembersV2"), v4Collection = db.collection("enterpriseCensusMembersV4");
        const v2Ref = v2Collection.doc(id), v4Ref = v4Collection.doc(id);
        const [claim,v2,v4] = (await Promise.all([claimRef,v2Ref,v4Ref].map(ref=>tx.get(ref)))).map(s=>s.data());
        if (!productionOwner(uid,previous,authUser,claim,v2,v4)) throw new HttpsError("permission-denied", "Verified census ownership is required.");
        const ctx = spouse.context(previous,v2,v4);
        if (!ctx) throw new HttpsError("failed-precondition", "Existing spouse records need reconciliation.");
        const target = correction.memberId, deps = v4Ref.collection("dependents");
        const [a,b,u,targetClaim,oldA,oldB,oldU,oldDep,newDep] = await Promise.all([
          tx.get(v2Collection.doc(target)), tx.get(v4Collection.doc(target)), tx.get(db.collection("users").where("memberId","==",target).limit(2)),
          tx.get(db.collection("enterpriseMemberIdClaimsV2").doc(target)),
          ctx.old && ctx.old!==target ? tx.get(v2Collection.doc(ctx.old)) : null,
          ctx.old && ctx.old!==target ? tx.get(v4Collection.doc(ctx.old)) : null,
          ctx.old && ctx.old!==target ? tx.get(db.collection("users").where("memberId","==",ctx.old).limit(2)) : null,
          ctx.depId ? tx.get(deps.doc(ctx.depId)) : null, ctx.depId ? tx.get(deps.doc(target)) : null
        ]);
        if ((oldU?.docs.length || 0)>1) throw new HttpsError("failed-precondition", "Existing spouse identity is ambiguous.");
        const patch = spouse.plan({profile:previous,v2,v4,target2:a.data(),target4:b.data(),targetClaim:targetClaim.data(),targetUsers:u.docs.map(d=>d.data()),
          oldTargets:[oldA?.data(),oldB?.data(),...(oldU?.docs||[]).map(d=>d.data())],oldDoc:oldDep?.data(),newDoc:newDep?.data(),correction});
        if (!patch) throw new HttpsError("failed-precondition", "Spouse correction requires record reconciliation or review.");
        const stamp = FieldValue.serverTimestamp();
        tx.update(userRef,{...patch.user,updatedAt:stamp});
        tx.update(v2Ref,{...patch.registry,updatedAt:stamp});
        tx.update(v4Ref,{...patch.fieldwise,updatedAt:stamp});
        if (patch.dependent) {
          const d=patch.dependent;
          if(d.old===d.next) tx.update(deps.doc(d.next),{...d.data,updatedAt:stamp});
          else { tx.create(deps.doc(d.next),{...d.data,updatedAt:stamp}); tx.delete(deps.doc(d.old)); }
        }
        tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(),{uid,memberId:id,changedFields:[ctx.key],spouseCorrection:true,changedAt:stamp});
        result=complete({saved:true,specializedTypes:[]});
        return;
      }
      if (Object.hasOwn(data.main || {}, "parentCorrection")) {
        if (!production || !dependents.enabled(process.env) || !parent.validRequest(data))
          throw new HttpsError("failed-precondition", "Parent correction is not enabled or invalid.");
        const correction=data.main.parentCorrection, id=previous.memberId;
        const claims=db.collection("enterpriseMemberIdClaimsV2"), v2c=db.collection("enterpriseCensusMembersV2"), v4c=db.collection("enterpriseCensusMembersV4"), users=db.collection("users");
        const v2Ref=v2c.doc(id), v4Ref=v4c.doc(id);
        const [claim,v2,v4]=(await Promise.all([claims.doc(id),v2Ref,v4Ref].map(ref=>tx.get(ref)))).map(s=>s.data());
        if (!productionOwner(uid,previous,authUser,claim,v2,v4)) throw new HttpsError("permission-denied", "Verified census ownership is required.");
        const ctx=parent.context(previous,v2,v4,correction.role);
        if(!ctx) throw new HttpsError("failed-precondition", "Existing parent records need reconciliation.");
        const next=correction.memberId, old=ctx.old;
        const [a,b,c,u,oa,ob,oc,ou]=await Promise.all([
          tx.get(v2c.doc(next)),tx.get(v4c.doc(next)),tx.get(claims.doc(next)),tx.get(users.where("memberId","==",next).limit(2)),
          old&&old!==next?tx.get(v2c.doc(old)):null,old&&old!==next?tx.get(v4c.doc(old)):null,
          old&&old!==next?tx.get(claims.doc(old)):null,old&&old!==next?tx.get(users.where("memberId","==",old).limit(2)):null]);
        const patch=parent.plan({profile:previous,v2,v4,target2:a.data(),target4:b.data(),targetClaim:c.data(),targetUsers:u.docs.map(d=>d.data()),oldRecords:[oa?.data(),ob?.data(),oc?.data(),...(ou?.docs||[]).map(d=>d.data())],correction});
        if(!patch) throw new HttpsError("failed-precondition", "Parent correction requires record reconciliation or review.");
        const stamp=FieldValue.serverTimestamp();
        tx.update(userRef,{...patch.user,updatedAt:stamp});tx.update(v2Ref,{...patch.registry,updatedAt:stamp});tx.update(v4Ref,{...patch.fieldwise,updatedAt:stamp});
        tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(),{uid,memberId:id,changedFields:[patch.key],parentCorrection:true,changedAt:stamp});
        result=complete({saved:true,specializedTypes:[]});return;
      }
      let ordinaryData=data, catalogEdits={};
      if(Object.hasOwn(data.main||{},"catalogSelectionEdit")){
        if(!production)throw new HttpsError("failed-precondition","Catalog editing is not enabled.");
        const {catalogSelectionEdit,...main}=data.main;
        catalogEdits=catalogs.parse(catalogSelectionEdit,main,previous);
        if(!catalogEdits)throw new HttpsError("invalid-argument","Invalid catalog selection.");
        ordinaryData={...data,main};
      }
      const rawCareer = Array.isArray(ordinaryData.specialized) && ordinaryData.specialized.find(item => item?.type === "career");
      if (rawCareer && production && !require("./career_profile_v33_policy").careerProductionAllowed(process.env)) throw new HttpsError("failed-precondition", "CAREER_PROFILE_DISABLED");
      if (rawCareer && rawCareer.values && typeof rawCareer.values === "object") {
        const reason = require("./career_profile_v33_policy").validateCareer(rawCareer.values);
        if (reason) throw new HttpsError("invalid-argument", reason);
      }
      const rawMarriage = Array.isArray(ordinaryData.specialized) && ordinaryData.specialized.find(item => item?.type === "matrimonial" && item.values?.listingRequest === "Owner Save");
      if (rawMarriage && production && process.env.KMC_ENABLE_MATRIMONIAL_PROFILE_PRODUCTION !== "true") throw new HttpsError("failed-precondition", "MATRIMONIAL_PROFILE_DISABLED");
      if (rawMarriage) {
        const w = rawMarriage.values.weightKg;
        if (w !== undefined && w !== "" && (typeof w !== "string" || !/^\d+$/.test(w) || +w < 25 || +w > 250))
          throw new HttpsError("invalid-argument", "MATRIMONIAL_WEIGHT_RANGE");
        if (!require("./matrimonial_listing_fields").validFaithFields(rawMarriage.values, previous.gender))
          throw new HttpsError("invalid-argument", "MATRIMONIAL_FAITH_OPTION");
      }
      if (rawMarriage && ["publicAbout", "publicExpectations"].some(key => {
        const v = rawMarriage.values[key], bilingual = rawMarriage.values.bilingualFields?.[key];
        const safe = require("./matrimonial_listing_fields").safeListingText;
        return (v !== undefined && !safe(v)) || (bilingual && !["originalText","nameEn","nameGu"].every(k => safe(bilingual[k])));
      })) throw new HttpsError("invalid-argument", "MATRIMONIAL_PUBLIC_TEXT_PRIVATE");
      // An informed Career save (new UI sends jobsMediaConsent=Yes) is the
      // owner's job opt-in, not a separate approval. Never reactivate a directory-wide opt-out.
      const careerOwnerSave = rawCareer?.values?.jobsMediaConsent === "Yes" && rawCareer?.values?.jobsMainPhotoConsent === "Yes";
      const careerOptIn = careerOwnerSave && previous.lookingForJob !== "Yes" && ordinaryData.main &&
        typeof ordinaryData.main === "object" && !Array.isArray(ordinaryData.main) && ordinaryData.main.lookingForJob !== "No";
      if (careerOwnerSave && (previous.directoryOptOut === true || !require("./member_preferences_policy").permittedQuickPreference({field:"lookingForJob",value:"Yes"},previous)))
        throw new HttpsError("failed-precondition","CAREER_JOB_OPT_IN_NOT_ELIGIBLE");
      if (careerOptIn) ordinaryData = {...ordinaryData,main:{...ordinaryData.main,lookingForJob:"Yes"}};
      const parsed = validateSaveRequest(ordinaryData, previous, new Date(), catalogEdits.disabilityType?.mode==="custom");
      if (!parsed) {
        const rawMatrimonial = Array.isArray(ordinaryData.specialized) && ordinaryData.specialized.find(item => item?.type === "matrimonial" && item.values?.listingRequest === "Owner Save");
        if (rawMatrimonial && !require("./profile_save_policy").validateSpecialized([rawMatrimonial], previous, ordinaryData.main || {}))
          throw new HttpsError("invalid-argument", "MATRIMONIAL_INVALID_DETAILS");
        throw new HttpsError("invalid-argument", "Unsupported or invalid profile change.");
      }
      let censusUpdates = null, dependentUpdate = null, catalogUserPatch = {}, careerProjection = null, matrimonialRegistrationPath = null, matrimonialProjection = null;
      const dependentChanged = Object.hasOwn(parsed.main, "dependentDetails");
      if (production) {
        // All canonical records are read inside the same transaction. No
        // creation or repair of missing claims, identities or census records.
        const id = previous.memberId;
        const claimRef = db.collection("enterpriseMemberIdClaimsV2").doc(id);
        const v2Ref = db.collection("enterpriseCensusMembersV2").doc(id);
        const v4Ref = db.collection("enterpriseCensusMembersV4").doc(id);
        const claim = (await tx.get(claimRef)).data();
        const v2 = (await tx.get(v2Ref)).data();
        const v4 = (await tx.get(v4Ref)).data();
        if (!productionOwner(uid, previous, authUser, claim, v2, v4)) {
          throw new HttpsError("permission-denied", "Verified census ownership is required.");
        }
        if (rawMarriage?.values?.directSharingVersion === "V36" && parsed.main.interestedInMarriage !== "No") {
          const matrimonial = require("./census_directory_policy").censusDiscovery(v2,"matrimonial");
          if (matrimonial && require("./matrimonial_directory_overlay").matrimonialBaseEligible(v2)) {
            matrimonialProjection = matrimonial;
            matrimonialRegistrationPath = require("./matrimonial_direct_policy").registrationPhoto(v2,matrimonial.uid,true);
          }
        }
        const ordinary = {...parsed.main};
        if (dependentChanged) {
          if (!dependents.enabled(process.env)) throw new HttpsError("failed-precondition", "Dependent editing is not enabled.");
          for (const key of ["dependentDetails","dependentsPendingMemberIds","dependentsVerifiedMemberIds"]) delete ordinary[key];
        }
        // Only this authenticated Career save can use the special preference path.
        if (careerOptIn) delete ordinary.lookingForJob;
        const patch = productionPatch({...parsed,main:ordinary}, previous, v2, v4, process.env, catalogEdits);
        if (!patch) throw new HttpsError("failed-precondition", "This change needs a separate verified workflow.");
        censusUpdates = {v2Ref, v4Ref, ...patch};
        if (careerOwnerSave) {
          const preferences = require("./member_preferences_policy");
          if (!preferences.censusPreferenceSyncAllowed(process.env) || ![v2,v4].every(record => record.directoryOptOut !== true && preferences.permittedQuickPreference({field:"lookingForJob",value:"Yes"},record)))
            throw new HttpsError("failed-precondition","CAREER_JOB_OPT_IN_NOT_ELIGIBLE");
          const projection = require("./census_directory_policy").censusDiscovery({...v2,lookingForJob:"Yes"},"career");
          if (!projection) throw new HttpsError("failed-precondition","CAREER_DIRECTORY_NOT_ELIGIBLE");
          if (v2.lookingForJob !== "Yes" || v4.lookingForJob !== "Yes")
            censusUpdates.registry.lookingForJob = censusUpdates.fieldwise.lookingForJob = "Yes";
          careerProjection = projection;
        }
        if (!careerProjection && rawCareer?.values?.jobsMediaConsent === "Yes" && previous.lookingForJob === "Yes" &&
            require("./member_preferences_policy").censusPreferenceSyncAllowed(process.env)) {
          careerProjection = require("./census_directory_policy").censusDiscovery(v2,"career");
        }
        if(Object.keys(catalogEdits).length){
          const metadata=catalogs.patches(catalogEdits,FieldValue.delete());
          Object.assign(censusUpdates.registry,metadata.registry);
          Object.assign(censusUpdates.fieldwise,metadata.fieldwise);
          catalogUserPatch=metadata.user;
        }
        if (dependentChanged) {
          const before = dependents.oldIds(previous,v2,v4), rows = parsed.main.dependentDetails;
          if (!before || rows.length > 20) throw new HttpsError("failed-precondition", "Existing dependent records need reconciliation.");
          const depCollection = v4Ref.collection("dependents");
          const allIds = [...new Set([...before,...rows.map(row=>row.memberId)])];
          const snapshots = await Promise.all(allIds.map(id=>tx.get(depCollection.doc(id))));
          const previousDocs = new Map(allIds.map((id,i)=>[id,snapshots[i].data()]));
          const targets = new Map(await Promise.all(rows.map(async row => {
            const id = row.memberId;
            const [a,b,legacy] = await Promise.all([
              tx.get(db.collection("enterpriseCensusMembersV2").doc(id)),
              tx.get(db.collection("enterpriseCensusMembersV4").doc(id)),
              tx.get(db.collection("users").where("memberId","==",id).limit(2))
            ]);
            if (legacy.docs.length > 1) throw new HttpsError("failed-precondition", "Dependent identity is ambiguous.");
            const records = [a.data(),b.data(),...legacy.docs.map(doc=>doc.data())].filter(Boolean);
            const uids = [...new Set(records.map(record=>record.uid).filter(uid=>typeof uid === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(uid)))];
            const linked = await Promise.all(uids.map(uid=>tx.get(db.collection("users").doc(uid))));
            records.push(...linked.map(doc=>doc.data()).filter(Boolean));
            return [id,records];
          })));
          const plan = dependents.planDependentUpdate({rows,profile:previous,v2,v4,previousDocs,targets,nextOwner:{...previous,...ordinary}});
          if (!plan) throw new HttpsError("failed-precondition", "Check dependent details or reconcile existing records.");
          dependentUpdate = {plan,depCollection};
          Object.assign(censusUpdates.registry,plan.registry);
          Object.assign(censusUpdates.fieldwise,plan.fieldwise);
          parsed.main = {...ordinary,...plan.user,...(careerOptIn ? {lookingForJob:"Yes"} : {})};
        }
      }
      const previousSpecial = [];
      // Firestore transactions require all reads before any writes.
      for (const item of parsed.specialized) {
        const ref = userRef.collection("specializedProfiles").doc(item.type);
        const doc = await tx.get(ref);
        const old = doc.data() || {};
        if ((old.updatedAt?.toMillis?.() ?? null) !== item.revision) {
          throw new HttpsError("aborted", "Specialized profile changed. Reload and retry.");
        }
        if ((old.ownerUid && old.ownerUid !== uid) ||
            (old.memberId && old.memberId !== previous.memberId) ||
            (old.type && old.type !== item.type)) {
          throw new HttpsError("permission-denied", "Specialized profile ownership mismatch.");
        }
        if (item.type === "career") {
          const sharedCatalog = require("./career_shared_catalog_policy");
          if (!sharedCatalog.validPreferredChange(item.values.preferredLocation, old.preferredLocation))
            throw new HttpsError("invalid-argument", "CAREER_INVALID_PREFERRED_LOCATION");
          for (const [key, group] of [["highestQualification", "qualifications"], ["employerIndustry", "industries"]]) {
            const value = item.values[key];
            if (!sharedCatalog.isCustomId(value) || value === old[key]) continue;
            const catalog = await tx.get(db.collection("enterpriseCareerCatalogV1").doc(group));
            const entry = catalog.data()?.entries?.find(x => x.id === value);
            if (!entry) throw new HttpsError("invalid-argument", "CAREER_CATALOG_OPTION_MISSING");
          }
        }
        if (item.type === "matrimonial" && item.values.listingRequest === "Owner Save" &&
            !require("./matrimonial_owner_save_policy").validOwnerSaveDetails({...previous, ...parsed.main}, {...old, ...item.values})) {
          throw new HttpsError("invalid-argument", "MATRIMONIAL_INVALID_DETAILS");
        }
        previousSpecial.push({ ref, old, item });
      }
      const bilingualProfilePatch = Object.fromEntries(
        Object.entries(parsed.bilingualFields).map(([key, value]) => [`bilingualFields.${key}`, value])
      );
      // Explicit validated dotted keys preserve untranslated or untouched fields.
      if (Object.keys(parsed.main).length || Object.keys(bilingualProfilePatch).length || Object.keys(catalogUserPatch).length || !parsed.specialized.some(item => item.type === "matrimonial")) tx.update(userRef, {
        ...parsed.main, ...bilingualProfilePatch, ...catalogUserPatch,
        updatedAt: FieldValue.serverTimestamp()
      });
      if (censusUpdates && Object.keys(censusUpdates.registry).length) {
        tx.update(censusUpdates.v2Ref, {...censusUpdates.registry, updatedAt: FieldValue.serverTimestamp()});
        tx.update(censusUpdates.v4Ref, {...censusUpdates.fieldwise, updatedAt: FieldValue.serverTimestamp()});
      }
      if (matrimonialProjection) tx.set(db.collection("enterpriseCensusDiscoveryV3").doc(matrimonialProjection.id),matrimonialProjection);
      if (careerProjection) tx.set(db.collection("enterpriseCensusDiscoveryV3").doc(careerProjection.id),careerProjection);
      if (dependentUpdate) {
        const {plan,depCollection} = dependentUpdate;
        for (const row of plan.writes) {
          const ref = depCollection.doc(row.id);
          const value = {...row.patch, updatedAt:FieldValue.serverTimestamp()};
          if (row.create) tx.create(ref, value); else tx.update(ref,value);
        }
        // Only explicitly removed, previously matched unverified records.
        for (const id of plan.deletes) tx.delete(depCollection.doc(id));
      }
      for (const { ref, old, item } of previousSpecial) {
        const requestedReview = item.values.listingRequest === "Request Review";
        const type = item.type;
        const value = {
          ...item.values,
          ownerUid: uid, memberId: previous.memberId, type,
          selfReported: true,
          reviewRequestStatus: requestedReview ? "requested" : "private",
          requiresReverification: requestedReview || ["verified", "approved"].includes(old.moderationStatus),
          updatedAt: FieldValue.serverTimestamp()
        };
        if (["verified", "approved"].includes(old.moderationStatus)) {
          value.moderationStatus = "pending";
        }
        if (type === "career") {
          value.status = careerPublicationEligible({...previous, ...parsed.main}, item.values)
            ? "published" : "hidden";
          // Listing is self-reported, not a verified qualification.
          value.listingRequest = "";
          value.reviewRequestStatus = "notRequired";
          value.requiresReverification = false;
          value.moderationStatus = "selfReported";
        } else if (type === "matrimonial") {
          // V34 owner Save replaces the redundant review step. Legacy clients
          // retain their earlier draft contract until the informed owner saves in V34.
          if (item.values.listingRequest === "Owner Save") {
            Object.assign(value, require("./matrimonial_owner_save_policy").ownerSavePublication(
              {...previous, ...parsed.main}, old, item.values));
            if (["V35", "V36"].includes(item.values.directSharingVersion)) {
              value.directMainPhotoPath = photos.primaryPhotoPath(uid,previous);
              value.directRegistrationPhotoPath = item.values.directSharingVersion === "V36" ? (matrimonialRegistrationPath || "") : "";
              value.directPhotoPaths = [...new Set((Array.isArray(old.photoUrls) ? old.photoUrls : []).filter(path=>require("./specialized_write_policy").validPath("matrimonial",uid,path)))].slice(0,6);
            } else { value.directMainPhotoPath = ""; value.directRegistrationPhotoPath = ""; value.directPhotoPaths = []; }
          } else value.status = "draft";
          if (Array.isArray(item.values.childrenDetails)) {
            value.childrenCount = String(item.values.childrenDetails.length);
          }
        } else {
          // Self-entered social, political or professional positions are NOT
          // proof of an authorized appointment or professional verification.
          value.status = "private";
        }
        // merge:true retains other bilingualFields keys and existing attachments.
        tx.set(ref, value, { merge: true });
      }
      tx.create(db.collection("enterpriseMemberProfileAuditV2").doc(), {
        uid, memberId: previous.memberId,
        changedFields: Object.keys(parsed.main).filter(k => !k.startsWith("dependents")),
        bilingualFieldsChanged: Object.keys(parsed.bilingualFields),
        specializedBilingualTypes: parsed.specialized.filter(x => x.values.bilingualFields)
          .map(x => x.type),
        dependentChanged,
        specializedTypes: parsed.specialized.map(x => x.type),
        changedAt: FieldValue.serverTimestamp()
      });
      result = complete({ saved: true, specializedTypes: parsed.specialized.map(x => x.type) });
    });
    return result;
  });
}

module.exports = { createSaveMyProfileCallable };
