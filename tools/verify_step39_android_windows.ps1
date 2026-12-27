<#
Step 39 Android compilation gate for Windows PowerShell 5.1+.
No Firebase deploy, live data writes, account changes or signing-key operations.

From project root:
  powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1

If services.gradle.org is blocked, use a locally downloaded, verified Gradle ZIP:
  powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline

The wrapper configuration is restored byte-for-byte even when a task fails.
All logs and JSON results are written to verification\windows-step39\.
#>
param(
    [string]$LocalGradleZip = '',
    [switch]$Offline,
    [switch]$SkipRelease
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$logDir = Join-Path $root 'verification\windows-step39'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$wrapper = Join-Path $root 'gradlew.bat'
$wrapperProperties = Join-Path $root 'gradle\wrapper\gradle-wrapper.properties'
$originalBytes = $null
$results = New-Object 'System.Collections.Generic.List[object]'
$preflight = New-Object 'System.Collections.Generic.List[string]'

function Add-PreflightIssue([string]$reason) {
    $preflight.Add($reason)
    Write-Warning $reason
}

function Run-AndroidTask([string]$task, [string]$logName) {
    $logPath = Join-Path $logDir "$logName.log"
    $arguments = @($task, '--no-daemon')
    if ($Offline) { $arguments += '--offline' }
    Write-Host "Running $task" -ForegroundColor Cyan
    $exitCode = 127
    try {
        $ErrorActionPreference = 'Continue'
        & $wrapper @arguments 2>&1 | Out-File -FilePath $logPath -Encoding UTF8
        $exitCode = $LASTEXITCODE
    } catch {
        $_ | Out-File -FilePath $logPath -Append -Encoding UTF8
    } finally {
        $ErrorActionPreference = 'Stop'
    }
    $status = if ($exitCode -eq 0) { 'PASS' } else { 'FAIL' }
    $results.Add([pscustomobject]@{
        task = $task
        status = $status
        exitCode = $exitCode
        log = $logPath
    })
    Write-Host "$status : $task (exit $exitCode)" -ForegroundColor $(if ($status -eq 'PASS') { 'Green' } else { 'Yellow' })
    if (Test-Path $logPath) {
        Get-Content $logPath -Tail 10 | ForEach-Object { Write-Host $_ }
    }
}

try {
    Set-Location $root
    if (-not (Test-Path $wrapper) -or -not (Test-Path $wrapperProperties)) {
        Add-PreflightIssue 'Gradle wrapper or its properties are missing.'
    }
    $java = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        Join-Path $env:JAVA_HOME 'bin\java.exe'
    } else { (Get-Command java.exe -ErrorAction SilentlyContinue).Source }
    if (-not $java) {
        Add-PreflightIssue 'JDK 21 not found. Configure JAVA_HOME first.'
    } else {
        # java -version prints to stderr; capture it without PowerShell 5.1
        # converting a healthy native stderr line into a terminating error.
        $processInfo = New-Object System.Diagnostics.ProcessStartInfo
        $processInfo.FileName = $java
        $processInfo.Arguments = '-version'
        $processInfo.UseShellExecute = $false
        $processInfo.RedirectStandardError = $true
        $processInfo.RedirectStandardOutput = $true
        $process = [System.Diagnostics.Process]::Start($processInfo)
        $version = $process.StandardError.ReadToEnd() + $process.StandardOutput.ReadToEnd()
        $process.WaitForExit()
        if ($process.ExitCode -ne 0 -or
            ($version -notmatch 'version "21\.' -and $version -notmatch 'openjdk 21\.')) {
            Add-PreflightIssue "Expected JDK 21, found: $($version.Trim().Split([Environment]::NewLine)[0])"
        }
    }
    $sdkFromProperties = $false
    $localProperties = Join-Path $root 'local.properties'
    if (Test-Path $localProperties) {
        $sdkFromProperties = [bool](Select-String -Path $localProperties -Pattern '^sdk\.dir\s*=\s*\S+' -Quiet)
    }
    if (-not $sdkFromProperties -and
        -not ($env:ANDROID_SDK_ROOT -and (Test-Path $env:ANDROID_SDK_ROOT)) -and
        -not ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME))) {
        Add-PreflightIssue 'Android SDK path not found. Configure ANDROID_HOME / ANDROID_SDK_ROOT or local.properties.'
    }

    if ($LocalGradleZip) {
        $zip = (Resolve-Path $LocalGradleZip -ErrorAction Stop).Path
        $wrapperText = [System.IO.File]::ReadAllText($wrapperProperties)
        $expectedLine = [regex]::Match($wrapperText, '(?m)^distributionSha256Sum\s*=\s*([0-9a-fA-F]{64})\s*$')
        if (-not $expectedLine.Success) { throw 'Gradle wrapper has no valid SHA256 checksum.' }
        $actual = (Get-FileHash -Path $zip -Algorithm SHA256).Hash
        if ($actual -ine $expectedLine.Groups[1].Value) {
            throw "Local Gradle ZIP checksum mismatch; refusing to run. Expected $($expectedLine.Groups[1].Value), got $actual"
        }
        $originalBytes = [System.IO.File]::ReadAllBytes($wrapperProperties)
        $zipUri = ([System.Uri]::new($zip)).AbsoluteUri
        $replacement = [regex]::Replace($wrapperText,
            '(?m)^distributionUrl\s*=.*$', "distributionUrl=$zipUri")
        [System.IO.File]::WriteAllText($wrapperProperties, $replacement,
            [System.Text.UTF8Encoding]::new($false))
        Write-Host 'Using verified local Gradle ZIP; original wrapper configuration will be restored.'
    }

    if ($preflight.Count -eq 0) {
        Run-AndroidTask ':app:assembleDebug' 'assemble-debug'
        Run-AndroidTask ':app:testDebugUnitTest' 'unit-tests'
        if (-not $SkipRelease) {
            Run-AndroidTask ':app:bundleRelease' 'bundle-release'
        }
    }
} catch {
    Add-PreflightIssue $_.Exception.Message
} finally {
    if ($null -ne $originalBytes) {
        [System.IO.File]::WriteAllBytes($wrapperProperties, $originalBytes)
        Write-Host 'Restored original Gradle wrapper properties.'
    }
    $allPassed = $preflight.Count -eq 0 -and $results.Count -gt 0 -and
        @($results | Where-Object { $_.status -ne 'PASS' }).Count -eq 0
    $summary = [pscustomobject]@{
        project = 'Kutch Muslim Community 2.0'
        purpose = 'Step 39 Android compilation, unit and unsigned release-bundle checks'
        testedAt = (Get-Date -Format 'o')
        status = if (-not $allPassed) { 'BLOCKED_OR_FAILED' } elseif ($SkipRelease) { 'DEBUG_GATE_PASS_ONLY' } else { 'ANDROID_BUILD_GATE_PASS' }
        preflightIssues = @($preflight.ToArray())
        results = @($results.ToArray())
        limits = 'A built release bundle is not evidence of signing, Firebase staging integration, phone OTP, device QA or Play approval.'
    }
    $summary | ConvertTo-Json -Depth 6 | Set-Content -Path (Join-Path $logDir 'STEP39_ANDROID_RESULTS.json') -Encoding UTF8
    Write-Host "Results: $logDir\STEP39_ANDROID_RESULTS.json"
}
if (-not $allPassed) { exit 1 }
exit 0
