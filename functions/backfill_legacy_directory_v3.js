
"use strict";

/**
 * Bounded, resumable old-member indexing.
 *
 * Dry run:
 *   node backfill_legacy_directory_v3.js --limit=50
 *
 * Apply:
 *   node backfill_legacy_directory_v3.js --apply --limit=50
 *
 * Continue:
 *   node backfill_legacy_directory_v3.js --apply --limit=50 --after=CURSOR
 *
 * Never modifies users documents.
 * Requires local Application Default Credentials.
 */

const {
  initializeApp,
  applicationDefault
} = require("firebase-admin/app");

const {
  getFirestore,
  FieldPath
} = require("firebase-admin/firestore");

const {
  legacyDiscovery,
  syncLegacyDirectory
} = require("./legacy_directory_bridge");

const PROJECT_ID =
  "kutchmuslimcommunity-12f45";

const argv = process.argv.slice(2);
const apply = argv.includes("--apply");

const options = Object.fromEntries(
  argv
    .filter(
      x =>
        x.startsWith("--") &&
        x.includes("=")
    )
    .map(x => {
      const i = x.indexOf("=");

      return [
        x.slice(2, i),
        x.slice(i + 1)
      ];
    })
);

const limit = Number(
  options.limit || 50
);

const after = options.after || "";

if (
  !Number.isInteger(limit) ||
  limit < 1 ||
  limit > 100 ||
  (
    after &&
    !/^[A-Za-z0-9_-]{1,128}$/.test(after)
  )
) {
  throw Error(
    "Use --limit=1..100 and optional --after=DocumentId"
  );
}

async function main() {
  initializeApp({
    credential: applicationDefault(),
    projectId: PROJECT_ID
  });

  const db = getFirestore();

  let query = db.collection("users")
    .orderBy(FieldPath.documentId())
    .limit(limit);

  if (after) {
    query = query.startAfter(after);
  }

  const page = await query.get();

  const counts = {
    blood: 0,
    career: 0,
    matrimonial: 0
  };

  for (const doc of page.docs) {
    const user = doc.data();

    if (
      user?.memberId &&
      /^[0-9]{8}$/.test(
        user.memberId
      )
    ) {
      const census = await db.collection(
        "enterpriseCensusMembersV2"
      ).doc(user.memberId).get();

      if (!census.exists) {
        for (
          const type of
          Object.keys(counts)
        ) {
          if (
            legacyDiscovery(
              user,
              doc.id,
              type
            )
          ) {
            counts[type]++;
          }
        }
      }
    }

    if (apply) {
      await syncLegacyDirectory(
        doc.id,
        user,
        db
      );
    }
  }

  console.log(
    JSON.stringify(
      {
        projectId: PROJECT_ID,
        mode:
          apply
            ? "APPLIED"
            : "DRY_RUN",
        usersExamined: page.size,
        potentialListings: counts,
        nextCursor:
          page.size
            ? page.docs[
                page.size - 1
              ].id
            : null,
        moreMayExist:
          page.size === limit
      },
      null,
      2
    )
  );

  if (!apply) {
    console.log(
      "No Firestore documents were changed."
    );
  }
}

main().catch(error => {
  console.error(
    error.message || error
  );

  process.exitCode = 1;
});
