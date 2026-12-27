
"use strict";

const {
  createHash,
  randomBytes
} = require("node:crypto");

const {
  onCall,
  HttpsError
} = require("firebase-functions/v2/https");

const {
  getAuth
} = require("firebase-admin/auth");

const {
  getFirestore,
  FieldValue,
  Timestamp
} = require("firebase-admin/firestore");

const {
  getStorage
} = require("firebase-admin/storage");

const {
  validateCensusIntake,
  censusApprovalDecision,
  stagingConfigAllows,
  productionV4ConfigAllows,
  dependentGenderMismatch,
  expectedDependentGender
} = require("./census_registration_policy");

const {
  censusDiscovery
} = require("./census_directory_policy");
const { isLivingPerson } = require("./member_lifecycle_policy");
const { buildFieldWiseMemberRecord, buildFieldWiseDependentRecords } =
  require("./census_registration_field_storage");

const INTAKE = "enterpriseCensusSubmissionsV2";
const REGISTRY = "enterpriseCensusMembersV2";
const FIELD_REGISTRY = "enterpriseCensusMembersV4";
const CLAIMS = "enterpriseMemberIdClaimsV2";
const LIMITS = "enterpriseCensusSubmissionLimitsV2";
const REGION = "asia-south1";

function stagingEnabled() {
  return stagingConfigAllows(process.env);
}

function safeError(error) {
  if (error instanceof HttpsError) return error;

  return new HttpsError(
    "invalid-argument",
    "Registration details could not be accepted."
  );
}

function createCensusSubmissionCallable({
  db = getFirestore(),
  storage = getStorage(),
  requireCompleteFields = false
} = {}) {
  return onCall(
    {
      region: REGION,
      enforceAppCheck: true,
      maxInstances: 5,
      timeoutSeconds: 30,
      memory: "256MiB"
    },
    async request => {
      if (!stagingEnabled() &&
          !(requireCompleteFields && productionV4ConfigAllows(process.env))) {
        throw new HttpsError(
          "failed-precondition",
          "Census intake is not enabled."
        );
      }

      let form;

      // The V3 endpoint is intentionally strict. Older V2 clients retain
      // compatibility, but cannot claim to have preserved separate fields.
      if (requireCompleteFields && (
        !request.data ||
        !["motherGivenName", "motherSurname", "dependentGivenNamesById",
          "dependentSurnamesById", "dependentBilingualGivenNamesById",
          "dependentBilingualSurnamesById"].every(key =>
          Object.prototype.hasOwnProperty.call(request.data, key))
      )) {
        throw new HttpsError("invalid-argument", "Updated registration fields are required.");
      }

      try {
        form = validateCensusIntake(
          request.data
        );
      } catch (error) {
        throw safeError(error);
      }

      if (requireCompleteFields) {
        const member = form.member;
        const incomplete = ["motherGivenName", "motherSurname"].some(key =>
          member[key] && !member.bilingualFields[key]
        ) || member.dependentsPendingMemberIds.some(id =>
          !member.dependentBilingualGivenNamesById[id] ||
          (member.dependentSurnamesById[id] &&
            !member.dependentBilingualSurnamesById[id])
        );
        if (incomplete) {
          throw new HttpsError("invalid-argument", "Complete bilingual name fields are required.");
        }
      }

      const ip = request.rawRequest?.ip;

      if (
        typeof ip !== "string" ||
        !ip ||
        ip.length > 120
      ) {
        throw new HttpsError(
          "resource-exhausted",
          "Submission limit unavailable."
        );
      }

      const limiter = createHash("sha256")
        .update(
          `${process.env.KMC_CENSUS_RATE_SALT}:${ip}`
        )
        .digest("hex");

      const limitRef = db.collection(LIMITS)
        .doc(limiter);

      const submissionRef =
        db.collection(INTAKE).doc();

      const memberId = form.member.memberId;

      const registryRef =
        db.collection(REGISTRY).doc(memberId);

      const claimRef =
        db.collection(CLAIMS).doc(memberId);
      const fieldwiseRef = requireCompleteFields
        ? db.collection(FIELD_REGISTRY).doc(memberId) : null;
      const discoveryId =
        randomBytes(12).toString("hex");

      const photoPath = form.photo
        ? `census-intake-private/${submissionRef.id}/${randomBytes(8).toString("hex")}.jpg`
        : null;
      const member = {
        ...form.member,
        discoveryId,
        status: "approved",
        accountStatus: "censusOnly",
        accountActivated: false,
        phoneOwnershipVerified: false,
        activationStatus: "unclaimed",
        verifiedIdentity: false,
        registrationSchemaVersion: requireCompleteFields ? 3 : 2,
        photoPath
      };

      const fieldwiseMember = fieldwiseRef
        ? buildFieldWiseMemberRecord(member, {
          sourceSubmissionId: submissionRef.id, photoPath, discoveryId
        }) : null;
      const fieldwiseDependents = fieldwiseRef
        ? buildFieldWiseDependentRecords(member, submissionRef.id) : [];

      const now = Timestamp.now();
      const windowMs = 60 * 60 * 1000;

      const legacyQuery = db.collection("users")
        .where("memberId", "==", memberId)
        .limit(2);

      // A required photo cannot be silently lost after registration is committed.
      // Stage the private image first, then atomically create every Firestore
      // record referencing it. If Firestore rejects the transaction, delete it.
      let stagedPhoto = null;
      if (form.photo) {
        stagedPhoto = storage.bucket().file(photoPath);
        try {
          await stagedPhoto.save(form.photo, {
            resumable: false,
            contentType: "image/jpeg",
            metadata: {cacheControl: "private, no-store"}
          });
        } catch (_) {
          throw new HttpsError("unavailable", "Private photo storage unavailable; registration was not created.");
        }
      }

      try {
        await db.runTransaction(async tx => {
        // All registry, member, and rate-limit reads must precede writes.
        const [
          previous,
          registry,
          claim,
          fieldwiseRegistry,
          legacy,
          dependentRecords,
          legacyDependentRecords
        ] = await Promise.all([
          tx.get(limitRef),
          tx.get(registryRef),
          tx.get(claimRef),
          fieldwiseRef ? tx.get(fieldwiseRef) : Promise.resolve({exists:false}),
          tx.get(legacyQuery),
          Promise.all(form.member.dependentsPendingMemberIds.map(id =>
            tx.get(db.collection(REGISTRY).doc(id))
          )),
          Promise.all(form.member.dependentsPendingMemberIds.map(id =>
            tx.get(db.collection("users").where("memberId", "==", id).limit(2))
          ))
        ]);

        // Legacy users may predate the census registry; a known deceased
        // person must not slip through when there is no census projection.
        if (legacyDependentRecords.some(query => query.docs?.length > 1 ||
            query.docs?.some(doc => !isLivingPerson(doc.data())))) {
          throw new HttpsError("failed-precondition",
            "Deceased or ambiguous legacy members cannot be added as dependents.");
        }

        // A registered deceased person cannot be entered as a dependent,
        // regardless of what a potentially stale Android form claims.
        if (dependentRecords.some(doc => doc.exists && !isLivingPerson(doc.data()))) {
          throw new HttpsError(
            "failed-precondition",
            "Deceased members cannot be added as dependents."
          );
        }

        // Reconcile a linked member profile as well; life status may have
        // changed since a census projection was written.
        const ownerUids = [...new Set(dependentRecords.map(doc => doc.data()?.uid)
          .filter(uid => typeof uid === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(uid)))];
        const owners = await Promise.all(ownerUids.map(uid =>
          tx.get(db.collection("users").doc(uid))
        ));
        if (owners.some(doc => doc.exists && !isLivingPerson(doc.data()))) {
          throw new HttpsError(
            "failed-precondition",
            "Deceased members cannot be added as dependents."
          );
        }

        // The ID's actual registry gender wins over the user's form choice.
        // Unknown genders are not invented or treated as verified.
        const ownerByUid = new Map(ownerUids.map((uid, i) =>
          [uid, owners[i]?.exists ? owners[i].data() : null]));
        for (let i = 0; i < dependentRecords.length; i++) {
          const doc = dependentRecords[i];
          if (!doc.exists && !legacyDependentRecords[i]?.docs?.length) continue;
          const id = form.member.dependentsPendingMemberIds[i];
          const relation = form.member.dependentRelationsById[id];
          if (!relation) continue; // Older clients may omit optional relationships.
          const record = doc.exists ? doc.data() : null;
          const gender = record?.gender || ownerByUid.get(record?.uid)?.gender ||
            legacyDependentRecords[i]?.docs?.[0]?.data()?.gender;
          // A registered person with missing gender cannot be verified.
          if (expectedDependentGender(relation) && !["Male", "Female"].includes(gender)) {
            throw new HttpsError(
              "failed-precondition",
              "Dependent Member ID gender is not verified for this relationship."
            );
          }
          if (dependentGenderMismatch(relation, gender)) {
            throw new HttpsError(
              "failed-precondition",
              "Dependent Member ID gender is incompatible with the selected relationship."
            );
          }
        }

        const start = previous.exists
          ? previous.get("windowStart")
              ?.toMillis?.()
          : null;

        const withinWindow =
          typeof start === "number" &&
          now.toMillis() - start < windowMs;

        const count = withinWindow
          ? previous.get("count") || 0
          : 0;

        if (count >= 3) {
          throw new HttpsError(
            "resource-exhausted",
            "Too many submissions. Try later."
          );
        }

        if (
          registry.exists ||
          claim.exists ||
          fieldwiseRegistry.exists ||
          !legacy.empty
        ) {
          throw new HttpsError(
            "already-exists",
            "Member ID is already registered; contact support to correct it."
          );
        }

        tx.set(limitRef, {
          count: count + 1,
          windowStart: withinWindow
            ? previous.get("windowStart")
            : now,
          expiresAt: Timestamp.fromMillis(
            now.toMillis() + 2 * windowMs
          )
        });

        tx.create(registryRef, {
          ...member,
          sourceSubmissionId:
            submissionRef.id,
          createdAt:
            FieldValue.serverTimestamp(),
          approvedAt:
            FieldValue.serverTimestamp()
        });

        if (fieldwiseRef) {
          tx.create(fieldwiseRef, {
            ...fieldwiseMember,
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()
          });
          for (const dependent of fieldwiseDependents) {
            tx.create(fieldwiseRef.collection("dependents").doc(dependent.memberId), {
              ...dependent,
              createdAt: FieldValue.serverTimestamp()
            });
          }
        }

        tx.create(claimRef, {
          memberId,
          kind: "census",
          uid: null,
          status: "unclaimed",
          sourceSubmissionId:
            submissionRef.id,
          createdAt:
            FieldValue.serverTimestamp()
        });

        tx.create(submissionRef, {
          status: "approved",
          member: form.member,
          memberId,
          discoveryId,
          source: requireCompleteFields ? "enterpriseAndroidCensusV3" : "enterpriseAndroidCensusV2",
          registrationSchemaVersion: requireCompleteFields ? 4 : 2,
          fieldWiseMemberPath: fieldwiseRef ? `${FIELD_REGISTRY}/${memberId}` : null,
          fieldWiseDependentCount: fieldwiseDependents.length,
          submittedByUid:
            request.auth?.uid || null,
          photoPath,
          photoStatus: photoPath ? "storedPrivate" : "notProvided",
          createdAt:
            FieldValue.serverTimestamp(),
          approvedAt:
            FieldValue.serverTimestamp(),
          updatedAt:
            FieldValue.serverTimestamp()
        });

        // Auto-create only Yes-selected directories.
        for (
          const type of [
            "blood",
            "career",
            "matrimonial"
          ]
        ) {
          const projection =
            censusDiscovery(member, type);

          if (projection) {
            tx.create(
              db.collection(
                "enterpriseCensusDiscoveryV3"
              ).doc(projection.id),
              projection
            );
          }
        }
        });
      } catch (error) {
        // An interrupted transaction response may conceal a successful commit.
        // Never delete an already-referenced photo if the committed intake is
        // independently confirmed. This is a read, not a retrying write.
        try {
          const committed = await submissionRef.get();
          if (committed.exists && committed.get("memberId") === memberId &&
              committed.get("status") === "approved" &&
              committed.get("photoPath") === photoPath) {
            return {submitted: true, status: "approved", schemaVersion: 3,
              storageSchemaVersion: requireCompleteFields ? 4 : 2,
              fieldWiseSaved: !!fieldwiseRef,
              dependentRecordsSaved: fieldwiseDependents.length,
              photoUploaded: !form.photo || !!photoPath};
          }
        } catch (_) {
          // Reconciliation unavailable; preserve original write failure.
        }
        if (stagedPhoto) {
          await stagedPhoto.delete({ignoreNotFound: true}).catch(() => {});
        }
        throw error;
      }

      return {
        submitted: true,
        status: "approved",
        schemaVersion: 3,
        storageSchemaVersion: requireCompleteFields ? 4 : 2,
        fieldWiseSaved: !!fieldwiseRef,
        dependentRecordsSaved: fieldwiseDependents.length,
        photoUploaded: !form.photo || !!photoPath
      };
    }
  );
}

/**
 * Legacy reviewer workflow retained only for
 * submissions already awaiting review.
 */
function createCensusApprovalCallable({
  db = getFirestore(),
  auth = getAuth()
} = {}) {
  return onCall(
    {
      region: REGION,
      enforceAppCheck: true,
      maxInstances: 3
    },
    async request => {
      if (!stagingEnabled() &&
          !(requireCompleteFields && productionV4ConfigAllows(process.env))) {
        throw new HttpsError(
          "failed-precondition",
          "Census review is not enabled."
        );
      }

      const reviewerUid = request.auth?.uid;

      if (!reviewerUid) {
        throw new HttpsError(
          "unauthenticated",
          "Reviewer authentication required."
        );
      }

      const reviewer = await auth.getUser(
        reviewerUid
      );

      if (
        reviewer.disabled ||
        reviewer.customClaims?.censusReviewer !== true
      ) {
        throw new HttpsError(
          "permission-denied",
          "Reviewer access required."
        );
      }

      const submissionId =
        request.data?.submissionId;

      if (
        typeof submissionId !== "string" ||
        !/^[A-Za-z0-9_-]{16,80}$/
          .test(submissionId)
      ) {
        throw new HttpsError(
          "invalid-argument",
          "Invalid submission reference."
        );
      }

      const submissionRef =
        db.collection(INTAKE)
          .doc(submissionId);

      return db.runTransaction(async tx => {
        const submission =
          await tx.get(submissionRef);

        if (!submission.exists) {
          throw new HttpsError(
            "not-found",
            "Submission unavailable."
          );
        }

        const input = submission.data();

        if (
          input.status === "approved"
        ) {
          return {
            approved: true,
            alreadyApproved: true
          };
        }

        if (
          !input.member ||
          typeof input.member.memberId !==
            "string"
        ) {
          throw new HttpsError(
            "failed-precondition",
            "Submission cannot be approved."
          );
        }

        const memberId =
          input.member.memberId;

        const registryRef =
          db.collection(REGISTRY).doc(memberId);

        const claimRef =
          db.collection(CLAIMS).doc(memberId);

        const registry =
          await tx.get(registryRef);

        const claim =
          await tx.get(claimRef);

        const legacy = await tx.get(
          db.collection("users")
            .where(
              "memberId",
              "==",
              memberId
            )
            .limit(2)
        );

        const decision = censusApprovalDecision({
          submission: input,
          claim: claim.exists
            ? claim.data()
            : null,
          canonical: registry.exists
            ? registry.data()
            : null,
          existingLegacyIds:
            legacy.docs.map(x => x.id)
        });

        if (decision !== "ALLOW") {
          throw new HttpsError(
            "failed-precondition",
            "Submission requires identity reconciliation."
          );
        }

        tx.create(registryRef, {
          ...input.member,
          status: "approved",
          activationStatus: "unclaimed",
          accountStatus: "censusOnly",
          accountActivated: false,
          phoneOwnershipVerified: false,
          photoPath: input.photoPath || null,
          sourceSubmissionId: submissionId,
          createdAt:
            FieldValue.serverTimestamp(),
          reviewedAt:
            FieldValue.serverTimestamp(),
          reviewedBy: reviewerUid
        });

        if (fieldwiseRef) {
          tx.create(fieldwiseRef, {
            ...fieldwiseMember,
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()
          });
          for (const dependent of fieldwiseDependents) {
            tx.create(fieldwiseRef.collection("dependents").doc(dependent.memberId), {
              ...dependent,
              createdAt: FieldValue.serverTimestamp()
            });
          }
        }

        tx.create(claimRef, {
          memberId,
          kind: "census",
          uid: null,
          status: "unclaimed",
          createdAt:
            FieldValue.serverTimestamp(),
          sourceSubmissionId: submissionId
        });

        tx.update(submissionRef, {
          status: "approved",
          reviewedAt:
            FieldValue.serverTimestamp(),
          reviewedBy: reviewerUid,
          updatedAt:
            FieldValue.serverTimestamp()
        });

        tx.create(
          db.collection(
            "enterpriseCensusReviewAuditV2"
          ).doc(),
          {
            action: "approve",
            submissionId,
            memberId,
            reviewerUid,
            createdAt:
              FieldValue.serverTimestamp()
          }
        );

        return {
          approved: true,
          alreadyApproved: false
        };
      });
    }
  );
}

module.exports = {
  createCensusSubmissionCallable,
  createCensusApprovalCallable,
  stagingEnabled
};
