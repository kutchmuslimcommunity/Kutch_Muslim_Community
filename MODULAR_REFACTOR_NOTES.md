# Kutch Muslim Community — modular source update (10 Nov 2026)

Based on the user-provided 10 Nov 2026 project archive.

## Changes
- Registration: extracted form state/validation, input controls, date picker, photo editor, dropdowns, and review components into six Kotlin files.
- Profile: extracted models/eligibility, fields, date picker, rapid preferences, and photo editor into five Kotlin files.
- Original entry screen names, package names, navigation interfaces and existing backend paths are preserved.
- Extracted top-level helpers use Kotlin `internal` visibility to share them within their packages.

## Important
This is a first-stage structural refactor, not a full ViewModel/repository migration. Registration and Profile entry screens still contain sizable step/tab bodies and feature orchestration. Further splitting needs dedicated state and callback extraction.

Android compilation and device tests were not available in this environment. Verify with `.\gradlew.bat :app:assembleDebug` on Windows before deployment.

Gradle caches, intermediate builds, IDE metadata and installed dependencies are excluded. Project source, Gradle wrapper and backend sources are included.
