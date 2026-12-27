#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
b=app/src/main/java/com/kutchmuslim/enterprise/features
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
{ echo 'package com.kutchmuslim.enterprise.features.shared'; sed -n '/^internal data class PublicRecord(/,/^}/p' "$b/shared/PagedData.kt"; } > "$scratch/PublicRecord.kt"
kotlinc core/common/src/main/java/com/kutchmuslim/enterprise/core/common/bilingual/BilingualText.kt "$b/registration/RegistrationCatalog.kt" "$b/registration/RegistrationDisplayCatalog.kt" "$b/matrimonial/MatrimonialModels.kt" "$b/religious/InstitutionLogic.kt" "$b/shared/LocalizedPublicFields.kt" "$scratch/PublicRecord.kt" tools/v551_search_smoke.kt -include-runtime -d "$scratch/search.jar"
java -Xmx768m -jar "$scratch/search.jar"
