# Specialized Profile UI — Simple Profile-Matched Design (10 Nov 2026)

Only two existing Kotlin files are modified:
- app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileContent.kt
- app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileFields.kt

Changes:
- Removed additional category introduction/banner and private-draft badge.
- Removed redundant "Get started", separate registration summary, repeated review prompts and lengthy privacy notice sections.
- Uses the existing Profile Section, ReadLine, EditField and SelectField components.
- Keeps all specialized schema fields, dropdown option IDs, applicability rules and existing Firebase save logic unchanged.
- Dropdown popups explicitly use a white background, dark readable text, a visible dropdown arrow and a blue selected item highlight, even when the system's Material theme is dark.
- Retains legacy matrimonial values inline rather than adding another separate section.

No changes to login, registration, navigation, backend paths or security logic.

Build not run in this environment. Please verify on Windows:
  .\gradlew.bat :app:assembleDebug

When applying to your working project, use only the two changed files to avoid overwriting unrelated edits.
