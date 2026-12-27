#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
b=app/src/main/java/com/kutchmuslim/enterprise/features
jar=$(mktemp --suffix=.jar)
trap 'rm -f "$jar"' EXIT
kotlinc "$b/directory/DirectoryModels.kt" "$b/profile/specialized/common/model/SpecializedFieldModels.kt" "$b/profile/specialized/career/CareerCatalog.kt" "$b/profile/specialized/career/CareerExpandedCatalog.kt" "$b/profile/specialized/career/CareerProfileLogic.kt" "$b/jobs/CandidateMatching.kt" "$b/emergency/Blood/BloodModels.kt" "$b/emergency/Blood/BloodVisibleWindow.kt" tools/v55_candidate_reference.kt tools/v55_list_smoke.kt -include-runtime -d "$jar"
java -Xmx768m -jar "$jar"
