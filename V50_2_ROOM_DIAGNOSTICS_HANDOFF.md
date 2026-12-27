# V50.2 Room diagnostics
Based on V50.1 and V501-20261206-103620.zip.
The report contains Room-path read/write IllegalStateException failures despite successful career and matrimonial responses. Exact exception message was deliberately omitted by prior diagnostics; a specific repair is not yet justified.
This version categorizes known failures using fixed labels only and reports construction/DAO/query/upsert/purge/decode stages. No raw messages, private fields, account IDs, SQL arguments or stack traces are logged.
Benchmark now distinguishes career cache events from job vacancy events; it skips the offline radio test unless nonempty cache evidence exists. Optional -Unoptimized -BuildAndInstall enables a plain debug comparison (not a release performance measurement).
No database migration, destructive fallback, authentication changes, cache policy changes, backend changes, UI changes or Family Tree changes.
Run optimized: powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_offline_v50.ps1 -BuildAndInstall -TestOffline -Runs 2
Optional comparison: powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_offline_v50.ps1 -BuildAndInstall -Unoptimized -Runs 1
After plain debug comparison, reinstall optimized using the first command. Reports are V502-* ZIPs.
Android compilation and physical-device tests remain pending.
