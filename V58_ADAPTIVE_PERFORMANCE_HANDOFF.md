# V58 — Battery & Adaptive Performance

Apply the update-only archive to the root of the existing V57 project. Back up the project first. No Firebase deployment, uninstall, data clearing, or database changes. The full archive is based on the supplied V57 complete archive; local-only changes are not incorporated.

V58 gates optional Jobs first-screen photo prewarming on power saver, thermal status (moderate or higher), metered networking, lifecycle and network connectivity. Visible photo loading and mandatory photo authorization retain existing checks and are not gated by the new adaptive policy. Existing V56 offline/background controls remain. No additional polling service is introduced. Unknown policy signals conservatively defer optional work.

Run from the existing project root with a dedicated physical USB device unlocked, online and signed in, Battery Saver initially OFF, no pending saves or active Safety tracking:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_adaptive_v58.ps1 -BuildAndInstall -TestBatterySaver -Runs 2
```

Upload `tools\adaptive-results\V58-*.zip`. The script attempts to restore Battery Saver after testing; verify the setting manually if restoration fails. The device may refuse Battery Saver while charging. Actual power usage, thermal and metered transition tests, Android build, and PowerShell execution are not verified in the packaging environment.

Verification: pure Kotlin policy smoke (144 combinations) passed; selected Node source contract suite (43 tests, including six new V58 checks) passed. Two earlier V56 source-contract assertions were adapted to the new observer/effect implementation; no test removed. ZIP comparison against V57 verifies the exact changed files; unchanged source bytes retained.
