<#
KMC Step 15 verification on the user's Windows development machine.
No Firebase deployments, account writes, production mutations or signing-key operations.
Requires Node 22, JDK 21, Android SDK 37 for Android tests; Firebase CLI/deps
and Java for emulator tests. Run in a PowerShell terminal from any folder:
  powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
Use -SkipAndroid or -SkipEmulators if those tools are not available.
All result logs appear in verification\windows\.
#>
param(
    [switch]$SkipAndroid,
    [switch]$SkipEmulators
)

$ErrorActionPreference = 'Continue'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root
$logs = Join-Path $root 'verification\windows'
New-Item -ItemType Directory -Force -Path $logs | Out-Null
$results = [System.Collections.Generic.List[object]]::new()

function Run-Check {
    param([string]$Name, [string]$Command, [string[]]$Arguments)
    $file = Join-Path $logs "$Name.log"
    Write-Host "`n>>> $Name" -ForegroundColor Cyan
    try {
        & $Command @Arguments 2>&1 | Out-File -FilePath $file -Encoding utf8
        $status = if ($LASTEXITCODE -eq 0) { 'PASS' } else { 'FAIL' }
        $code = $LASTEXITCODE
    } catch {
        $_ | Out-File -FilePath $file -Append -Encoding utf8
        $status = 'BLOCKED'
        $code = 127
    }
    $results.Add([pscustomobject]@{ name=$Name; status=$status; exitCode=$code; log=$file })
    Write-Host "$status : $Name (exit $code)" -ForegroundColor $(if ($status -eq 'PASS') { 'Green' } else { 'Yellow' })
    if (Test-Path $file) { Get-Content $file -Tail 6 | ForEach-Object { Write-Host $_ } }
}

Run-Check 'step18-toolchain-config' 'node.exe' @('--test','tools/toolchain_consistency.test.cjs')
Run-Check 'step20-directory-publication-contract' 'node.exe' @('--test','tools/step20_contract.test.cjs')
Run-Check 'backend-tests' 'npm.cmd' @('--prefix','functions','test')
Run-Check 'backend-syntax' 'npm.cmd' @('--prefix','functions','run','check')
Run-Check 'step37-institution-review-ui' 'node.exe' @('--test','tools/step37_institution_review_contract.test.cjs')
Run-Check 'step38-institution-history-ui' 'node.exe' @('--test','tools/step38_institution_history_contract.test.cjs')
Run-Check 'pass29-ui-architecture-boundaries' 'node.exe' @('--test','tools/pass29_final_boundaries_contract.test.cjs')
Run-Check 'staging-offline-security' 'npm.cmd' @('--prefix','security/staging/tests','run','test:offline')
Run-Check 'step22-revocation-and-ci-checks' 'node.exe' @('--test','tools/step22_verification.test.cjs')
# Checks that Kotlin callable names exist in local backend exports. Runtime compatibility remains unverified.
Run-Check 'step19-profile-firestore-audit-tests' 'node.exe' @('--test','tools/client_firestore_access.test.cjs')
# Step 20 removes nine known blocked collection queries. A PASS is source-only;
# continue actual Rules Emulator and callable integration tests.
Run-Check 'step19-client-firestore-audit' 'node.exe' @('tools/audit_client_firestore_access.cjs','--strict')
Run-Check 'native-callable-contract' 'node.exe' @('tools/check_callable_contract.cjs')

if (-not $SkipEmulators) {
    # No live project is used. The firebase CLI executes with project demo-kmc-step9.
    Run-Check 'staging-emulator-dependencies' 'npm.cmd' @('--prefix','security/staging/tests','install','--no-audit','--no-fund')
    Run-Check 'staging-firestore-storage-emulators' 'npm.cmd' @('--prefix','security/staging/tests','run','test:emulator')
}
if (-not $SkipAndroid) {
    $gradle = Join-Path $root 'gradlew.bat'
    Run-Check 'android-debug-build' $gradle @(':app:assembleDebug','--no-daemon')
    Run-Check 'android-unit-tests' $gradle @(':app:testDebugUnitTest','--no-daemon')
    Run-Check 'android-release-aab-build' $gradle @(':app:bundleRelease','--no-daemon')
}

$summary = [pscustomobject]@{
    project = 'Kutch Muslim Community 2.0'
    purpose = 'Step 15 pre-release verification; no deployments or live data modifications'
    testedAt = (Get-Date -Format 'o')
    limitations = @('This script does not establish device compatibility, real SMS OTP, signing-key correctness, production deployment, or Play acceptance.')
    results = $results.ToArray()
}
$summary | ConvertTo-Json -Depth 6 | Set-Content -Path (Join-Path $logs 'STEP15_RESULTS.json') -Encoding UTF8
$failures = @($results | Where-Object { $_.status -ne 'PASS' })
Write-Host "`nVerification summary saved to $logs\STEP15_RESULTS.json"
if ($failures.Count -gt 0) {
    Write-Host "$($failures.Count) check(s) failed or blocked. Project is NOT release-ready." -ForegroundColor Yellow
    exit 1
}
Write-Host 'Automated checks passed. Real-device, staging OTP, signing and Play checks still remain.' -ForegroundColor Green
exit 0
