
"use strict";

const { onCall, HttpsError } =
  require("firebase-functions/v2/https");

const { onDocumentWritten } =
  require("firebase-functions/v2/firestore");

const {
  getFirestore,
  FieldPath
} = require("firebase-admin/firestore");

const { getAuth } =
  require("firebase-admin/auth");

const logger = require("firebase-functions/logger");
const { normalizedIndianMobile } = require("./legacy_candidate_phone_policy");

const { activePrivacyOwner } =
  require("./member_privacy_policy");

const {
  censusDiscovery,
  parseDirectoryRequest,
  directoryOutput
} = require("./census_directory_policy");

const {
  legacyDiscovery
} = require("./legacy_directory_bridge");

const REGISTRY = "enterpriseCensusMembersV2";
const DISCOVERY = "enterpriseCensusDiscoveryV3";
const REGION = "asia-south1";

const TYPES = [
  "blood",
  "career",
  "matrimonial"
];

function discoveryEnabled(
  env = process.env
) {
  const project =
    env.GCLOUD_PROJECT ||
    env.GOOGLE_CLOUD_PROJECT;

  return !!project &&
    project ===
      env.KMC_CENSUS_STAGING_PROJECT_ID &&
    env.KMC_ENABLE_CENSUS_DISCOVERY_V3 ===
      "true";
}

async function syncCensusDiscoveries(
  memberId,
  db = getFirestore(),
  previousId = null
) {
  if (!/^[0-9]{8}$/.test(memberId)) {
    return;
  }

  const snap = await db.collection(
    REGISTRY
  ).doc(memberId).get();

  const member = snap.data() || null;

  const currentId = /^[a-f0-9]{24}$/.test(
    member?.discoveryId || ""
  )
    ? member.discoveryId
    : null;

  const batch = db.batch();

  for (const type of TYPES) {
    if (
      /^[a-f0-9]{24}$/.test(
        previousId || ""
      ) &&
      previousId !== currentId
    ) {
      batch.delete(
        db.collection(DISCOVERY)
          .doc(`${type}_${previousId}`)
      );
    }

    if (currentId) {
      const ref = db.collection(DISCOVERY)
        .doc(`${type}_${currentId}`);

      const projection = censusDiscovery(
        member,
        type
      );

      if (projection) {
        batch.set(ref, projection);
      } else {
        batch.delete(ref);
      }
    }
  }

  await batch.commit();
}

const onCensusDiscoverySourceWritten =
  onDocumentWritten(
    {
      document: `${REGISTRY}/{memberId}`,
      region: REGION,
      retry: false
    },
    async event => {
      if (!discoveryEnabled()) return;

      await syncCensusDiscoveries(
        event.params.memberId,
        getFirestore(),
        event.data?.before?.data()
          ?.discoveryId || null
      );
    }
  );

async function authenticatedViewer(
  request,
  db,
  auth
) {
  const uid = request.auth?.uid;

  if (!uid) {
    throw new HttpsError(
      "unauthenticated",
      "Sign in to view the directory."
    );
  }

  const [
    authUser,
    snap
  ] = await Promise.all([
    auth.getUser(uid),
    db.collection("users").doc(uid).get()
  ]);

  if (
    !activePrivacyOwner(
      uid,
      snap.data(),
      authUser
    )
  ) {
    throw new HttpsError(
      "permission-denied",
      "Verified member access is required."
    );
  }

  return uid;
}

function safeLegacyOutput(record) {
  if (
    !record ||
    record.source !== "legacy"
  ) return null;

  const {
    sourceUid,
    sourceMemberId,
    ...safe
  } = record;

  return safe;
}

function createListCensusDiscoveriesCallable({
  db = getFirestore(),
  auth = getAuth()
} = {}) {
  return onCall(
    {
      region: REGION,
      enforceAppCheck: true,
      maxInstances: 10,
      timeoutSeconds: 30,
      memory: "256MiB"
    },
    async request => {
      if (!discoveryEnabled()) {
        throw new HttpsError(
          "failed-precondition",
          "Census directory is not enabled."
        );
      }

      const parsed =
        parseDirectoryRequest(request.data);

      if (!parsed) {
        throw new HttpsError(
          "invalid-argument",
          "Invalid directory request."
        );
      }

      const viewerUid = await authenticatedViewer(
        request,
        db,
        auth
      );

      const prefix = `${parsed.type}_`;

      let query = db.collection(DISCOVERY)
        .orderBy(FieldPath.documentId())
        .startAt(prefix)
        .endAt(prefix + "\uf8ff");

      if (parsed.cursor) {
        query = query.startAfter(
          parsed.cursor
        );
      }

      const scanLimit = Math.max(
        25,
        parsed.limit * 3
      );

      const page = await query
        .limit(scanLimit)
        .get();

      // Always validate against the current
      // source, including opt-outs and deletions.
      const censusIds = new Set();
      const legacyUids = new Set();

      for (const doc of page.docs) {
        const value = doc.data();

        if (
          value.source === "legacy" &&
          typeof value.sourceUid === "string"
        ) {
          legacyUids.add(
            value.sourceUid
          );
        } else if (
          /^[0-9]{8}$/.test(
            value.sourceMemberId || ""
          )
        ) {
          censusIds.add(
            value.sourceMemberId
          );
        }
      }

      const sourceRefs = [
        ...[...censusIds].map(id =>
          db.collection(REGISTRY).doc(id)
        ),
        ...[...legacyUids].map(uid =>
          db.collection("users").doc(uid)
        )
      ];

      const docs = sourceRefs.length
        ? await db.getAll(...sourceRefs)
        : [];

      const sourceMap = new Map(
        docs.map(doc => [
          doc.ref.path,
          doc.data()
        ])
      );

      // Suppress older duplicates whenever the
      // canonical census record also exists.
      const legacyMemberIds = new Set();

      for (const uid of legacyUids) {
        const user = sourceMap.get(
          `users/${uid}`
        );

        if (
          /^[0-9]{8}$/.test(
            user?.memberId || ""
          )
        ) {
          legacyMemberIds.add(
            user.memberId
          );
        }
      }

      const unqueried = [
        ...legacyMemberIds
      ].filter(
        id => !censusIds.has(id)
      );

      if (unqueried.length) {
        const extra = await db.getAll(
          ...unqueried.map(id =>
            db.collection(REGISTRY).doc(id)
          )
        );

        for (const doc of extra) {
          sourceMap.set(
            doc.ref.path,
            doc.data()
          );
        }
      }

      // For blood only, check the current linked owner in a single batched read.
      if (parsed.type === "blood") {
        const refs = [...new Set([...censusIds].map(id => sourceMap.get(`${REGISTRY}/${id}`)?.uid)
          .filter(uid => typeof uid === "string" && /^[A-Za-z0-9_-]{8,128}$/.test(uid)))].filter(uid => !sourceMap.has(`users/${uid}`)).map(uid => db.collection("users").doc(uid));
        if (refs.length) for (const doc of await db.getAll(...refs)) sourceMap.set(doc.ref.path, doc.data());
      }
      const results = [];
      const careerOwners = new Map();
      const matrimonialOwners = new Map();
      let scanned = 0;

      for (const doc of page.docs) {
        scanned++;

        const projected = doc.data();
        let record = null;

        if (
          projected.source === "legacy"
        ) {
          const uid =
            projected.sourceUid;

          const user = sourceMap.get(
            `users/${uid}`
          );

          const registry = sourceMap.get(
            `${REGISTRY}/${user?.memberId}`
          );

          if (user && !registry) {
            record = safeLegacyOutput(
              legacyDiscovery(
                user,
                uid,
                parsed.type
              )
            );
          }
        } else {
          const member = sourceMap.get(
            `${REGISTRY}/${
              projected.sourceMemberId
            }`
          );

          record = directoryOutput(
            censusDiscovery(
              member,
              parsed.type
            )
          );
        }

        if (
          !record ||
          record.id !== doc.id
        ) continue;

        if (
          parsed.bloodGroup &&
          record.bloodGroup !==
            parsed.bloodGroup
        ) continue;

        if (
          parsed.taluka &&
          record.taluka !==
            parsed.taluka
        ) continue;

        if (parsed.type === "blood") {
          if (parsed.cityVillage && record.cityVillage !== parsed.cityVillage) continue;
          const policy = require("./blood_directory_policy");
          const source = projected.source === "legacy" ? sourceMap.get(`users/${projected.sourceUid}`) : sourceMap.get(`${REGISTRY}/${projected.sourceMemberId}`);
          if (!policy.bloodOptIn(source)) continue;
          const uid = projected.source === "legacy" ? projected.sourceUid : source?.uid;
          const owner = uid ? sourceMap.get(`users/${uid}`) : null;
          if (uid != null) {
            if (!policy.linkedOwner(owner,uid,projected.source === "legacy" ? null : source,projected.source)) continue;
          } else if (!policy.unclaimed(source)) continue;
          record = parsed.bloodFacetsOnly ? {
            bloodGroup: record.bloodGroup, taluka: record.taluka, cityVillage: record.cityVillage
          } : policy.directoryRow(record,source,owner);
        }
        if (parsed.type === "career") {
          const source = projected.source === "legacy"
            ? sourceMap.get(`users/${projected.sourceUid}`)
            : sourceMap.get(`${REGISTRY}/${projected.sourceMemberId}`);
          const ownerUid = projected.source === "legacy" ? projected.sourceUid : source?.uid;
          if (/^[A-Za-z0-9_-]{8,128}$/.test(ownerUid || "") && /^[0-9]{8}$/.test(source?.memberId || "")) {
            careerOwners.set(record.id, { uid: ownerUid, memberId: source.memberId });
          }
        }
        if (parsed.type === "matrimonial") {
          const source = projected.source === "legacy" ? sourceMap.get(`users/${projected.sourceUid}`) : sourceMap.get(`${REGISTRY}/${projected.sourceMemberId}`);
          const policy = require("./matrimonial_directory_overlay");
          if (!policy.matrimonialBaseEligible(source)) continue;
          const ownerUid = projected.source === "legacy" ? projected.sourceUid : source?.uid;
          if (/^[A-Za-z0-9_-]{8,128}$/.test(ownerUid || "") && /^[0-9]{8}$/.test(source?.memberId || "")) {
            matrimonialOwners.set(record.id, {uid:ownerUid, memberId:source.memberId});
          }
          if (ownerUid == null) {
            if (source?.accountStatus !== "censusOnly" || source?.accountActivated !== false || source?.activationStatus !== "unclaimed") continue;
            record = {...policy.privateSafeMatrimonialBase(record), phone: source.matrimonialPhoneConsent === "No" ? "" : normalizedIndianMobile(record.phone)};
          } else if (!matrimonialOwners.has(record.id)) continue;
        }
        results.push(record);

        if (
          !parsed.bloodFacetsOnly && results.length >= parsed.limit
        ) break;
      }

      // Keep one census/legacy row per candidate. Batch only the returned page;
      // no collection scans or per-candidate authentication API requests.
      if (parsed.type === "career" && careerOwners.size) {
        const { careerJobsOverlay } = require("./career_jobs_overlay");
        const owners = [...new Set([...careerOwners.values()].map(x => x.uid))];
        const refs = owners.flatMap(uid => {
          const ref = db.collection("users").doc(uid);
          return [ref, ref.collection("specializedProfiles").doc("career")];
        });
        const fresh = new Map((await db.getAll(...refs)).map(d => [d.ref.path, d.data()]));
        for (let i = 0; i < results.length; i++) {
          const link = careerOwners.get(results[i].id);
          if (!link) continue;
          const path = `users/${link.uid}`;
          const owner = fresh.get(path);
          // If the linked owner has opted out or been deactivated, do not serve
          // a stale canonical candidate row while census updates propagate.
          if (owner?.uid === link.uid && owner.memberId === link.memberId &&
              (owner.directoryOptOut === true || !require("./census_directory_policy").yes(owner.lookingForJob) ||
               !require("./member_lifecycle_policy").isUsableMemberAccount(owner))) {
            results[i] = null;
            continue;
          }
          results[i] = careerJobsOverlay(results[i], link.memberId, link.uid, owner,
            fresh.get(`${path}/specializedProfiles/career`));
          if (link.uid === viewerUid) results[i].isOwnProfile = true;
        }
        for (let i = results.length - 1; i >= 0; i--) if (results[i] === null) results.splice(i, 1);
      }

      if (parsed.type === "matrimonial" && matrimonialOwners.size) {
        const {matrimonialDirectoryOverlay} = require("./matrimonial_directory_overlay");
        const owners = [...new Set([...matrimonialOwners.values()].map(x => x.uid))];
        const refs = owners.flatMap(uid => {
          const ref = db.collection("users").doc(uid);
          return [ref, ref.collection("specializedProfiles").doc("matrimonial")];
        });
        const fresh = new Map((await db.getAll(...refs)).map(d => [d.ref.path, d.data()]));
        for (let i = 0; i < results.length; i++) {
          const link = matrimonialOwners.get(results[i].id);
          if (!link) continue;
          const path = `users/${link.uid}`;
          const owner = fresh.get(path);
          const base = results[i];
          const canonical = base.source === "census" ? sourceMap.get(`${REGISTRY}/${link.memberId}`) : null;
          if (!require("./matrimonial_direct_policy").linkedOwner(owner,link.uid,link.memberId,canonical,base.source)) { results[i] = null; continue; }
          results[i] = matrimonialDirectoryOverlay(base, link.memberId, link.uid, owner, fresh.get(`${path}/specializedProfiles/matrimonial`));
          if (results[i] && link.uid === viewerUid) results[i].isOwnProfile = true;
        }
        for (let i = results.length - 1; i >= 0; i--) if (results[i] === null) results.splice(i, 1);
      }

      if (parsed.type === "matrimonial") logger.info("KMC_MATRIMONIAL_CONTACT_ELIGIBILITY", {returned:results.length, withPhone:results.filter(row => !!row.phone).length});
      // No identifiers or numbers are emitted. A zero-phone page can mean
      // census data is absent, or legacy ownership has not been verified.
      if (parsed.type === "career" && results.length > 0 &&
          results.every(row => !row.phone)) {
        const legacy = results.filter(row => row.source === "legacy");
        const withInvalidLegacyPhone = legacy.filter(row => {
          const user = sourceMap.get(`users/${
            page.docs.map(doc => doc.data()).find(p => p.uid === row.uid)?.sourceUid
          }`);
          return !normalizedIndianMobile(user?.mobile) &&
            !normalizedIndianMobile(user?.phone);
        }).length;
        logger.warn("KMC_CAREER_PHONE_VISIBILITY", {
          returned: results.length,
          census: results.length - legacy.length,
          legacy: legacy.length,
          legacyWithNoValidMobile: withInvalidLegacyPhone,
          legacyWithNoPublishedPhone: legacy.length - withInvalidLegacyPhone
        });
      }

      const cursor =
        scanned &&
        (
          scanned < page.size ||
          page.size === scanLimit
        )
          ? page.docs[scanned - 1].id
          : null;

      if (parsed.bloodFacetsOnly) {
        // Return only distinct availability tuples, never donor identity/contact data.
        const unique = new Map(results.map(row => [JSON.stringify(row), row]));
        return {facets: [...unique.values()], cursor};
      }

      // Resolve the viewer's own listing independently of pagination. Only the
      // authenticated viewer receives the ownership marker; never expose Member ID.
      let members = results;
      if (parsed.type === "matrimonial" && !parsed.cursor) {
        const ref = db.collection("users").doc(viewerUid);
        const owner = (await ref.get()).data();
        if (/^[0-9]{8}$/.test(owner?.memberId || "")) {
          const [registry,special] = await db.getAll(db.collection(REGISTRY).doc(owner.memberId),ref.collection("specializedProfiles").doc("matrimonial"));
          const own = require("./matrimonial_direct_policy").ownMatrimonial(viewerUid,owner,registry.data(),special.data(),legacyDiscovery);
          if (own) members = [own,...results.filter(row=>row.uid!==own.uid)];
        }
      }
      if (parsed.type === "career" && !parsed.cursor) {
        const {ownCandidate,includeOwnCandidate} = require("./jobs_own_candidate");
        const ref = db.collection("users").doc(viewerUid);
        const owner = (await ref.get()).data();
        if (/^[0-9]{8}$/.test(owner?.memberId || "")) {
          const [registry,career] = await db.getAll(db.collection(REGISTRY).doc(owner.memberId),ref.collection("specializedProfiles").doc("career"));
          const own = ownCandidate({uid:viewerUid,owner,registry:registry.data(),career:career.data(),legacy:legacyDiscovery});
          members = includeOwnCandidate(results,own);
        }
      }
      return {
        records:
          parsed.type === "blood"
            ? results
            : [],
        members:
          parsed.type === "blood"
            ? []
            : members,
        cursor
      };
    }
  );
}

module.exports = {
  createListCensusDiscoveriesCallable,
  onCensusDiscoverySourceWritten,
  syncCensusDiscoveries,
  discoveryEnabled
};
