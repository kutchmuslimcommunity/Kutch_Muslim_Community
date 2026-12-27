# KMC Family Tree Two-Color Graph Fix - Dec 10 2026

This update applies to your existing Kotlin project and only 7 Family Tree UI/graph/test files. NO FIRESTORE CHANGES.

Single command after downloading the ZIP to Downloads:

$z="$env:USERPROFILE\Downloads\KMC_FamilyTree_PinkBlack_Verified_Connections_20261210.zip"; $p=Join-Path $env:TEMP ("KMC_FT_2Color_"+[guid]::NewGuid()); Expand-Archive -LiteralPath $z -DestinationPath $p -Force; powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "$p\APPLY_TEST_AND_AUDIT.ps1" -ProjectRoot "C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community"

Action order: verify manifest / project source hashes; back up only touched source; copy changes; run Gradle JVM unit tests + assembleDebug; roll back on compile/test failure; auto audit on connected authorized device with installed APK, no manual prompts. No Firebase deployment; no app data clear. The audit restores network settings.

Audit outputs: <project>\tools\family-tree-audit\FamilyTreeAuto_YYYYMMDD-HHMMSS.zip
Backups: Documents\KMC-FamilyTree-TwoColor-Backups\YYYYMMDD-HHMMSS

If a conflict is detected, no source is overwritten; use the exact local latest source for a reconciled patch instead.

Security: device reports can contain family names, member IDs and screenshots. Review before sharing.
