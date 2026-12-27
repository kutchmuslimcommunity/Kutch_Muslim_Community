# V50.3 — non-destructive Room repair

Base: V50.2 ROOM DIAGNOSTICS complete project archive, with the user's migration-version diagnostic patch incorporated.

Device schema evidence: version 3; existing cached_public_updates, cached_directory_pages, flash_directory_pages and flash_directory_rows, including the five reported indexes and the CASCADE foreign key.

Changes:
- Declare schema version 4 and the two observed FLASH entities. Keep existing two entities and DAOs unchanged.
- Keep 1→2 migration; add 2→4 and 3→4 migrations using CREATE TABLE/INDEX IF NOT EXISTS. Room performs its own validation and identity update.
- Legacy FLASH rows remain stored but are not read by current loaders; do not copy or expose them without a separate cache authorization review.
- Retain version-specific diagnostic and label report V503.

Verification: SQLite in-memory fixtures matching exported v1/v2 schemas and device v3 DDL passed SQL schema, existing synthetic row preservation, and foreign-key checks for 1→2→4, 2→4 and 3→4. This is not an Android Room migration test. KSP must generate schema 4.json on build; no identity hash has been fabricated. Android compilation, actual database opening, and real-device offline behavior are unverified.

Run from existing project:
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_offline_v50.ps1 -BuildAndInstall -TestOffline -Runs 2

Use an unlocked dedicated USB test device, with no pending saves, unsaved forms or active Safety tracking. Benchmark may temporarily change radios and restore them. Do not uninstall, clear data, or revert to older APK after DB upgrade (older schema cannot open v4). Back up current project before extracting. Firebase unchanged. Existing endpoint NOT_FOUND and empty server responses are separate issues.
