#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
P=app/src/main/java/com/kutchmuslim/enterprise/features/profile
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
kotlinc "$P/common/logic/ProfileDateLogic.kt" "$P/common/model/ProfileDocumentValues.kt" "$P/main/logic/ProfileEligibilityLogic.kt" "$P/main/model/Dependent.kt" "$P/main/model/DependentDocumentMapper.kt" "$P/main/validation/MemberProfileIdentity.kt" "$P/main/validation/MainProfileSaveValidation.kt" "$P/specialized/common/model/"*.kt "$P/specialized/common/logic/"*.kt "$P/specialized/common/validation/"*.kt "$P/specialized/"*/*ProfileLogic.kt "$P/specialized/career/CareerExperienceLogic.kt" "$P/specialized/career/CareerRecordsValidation.kt" "$P/specialized/matrimonial/MatrimonialChildrenLogic.kt" "$P/specialized/matrimonial/MatrimonialRecordsValidation.kt" tools/profile-verification/ProfileArchitectureChecks.kt -include-runtime -d "$out/check.jar"
java -jar "$out/check.jar"
