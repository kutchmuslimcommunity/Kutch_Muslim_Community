# Windows PowerShell 5.1+. Dedicated, signed-in, unlocked test device only.
# Builds the actual release for artifact checks, but installs ONLY a test APK using existing debug signing.
[CmdletBinding()]
param(
    [ValidateRange(1,30)][int]$Runs = 10,
    [string]$Serial,
    [switch]$SkipReleaseBuild
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) { throw 'adb not found on PATH.' }
$devices = @(& adb devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) {
    if ($devices.Count -ne 1) { throw 'Connect exactly one authorized device, or supply -Serial.' }
    $Serial = $devices[0]
}
if ($devices -notcontains $Serial) { throw 'Selected device not online/authorized.' }
function Invoke-Adb([string[]]$Arguments) {
    $output = @(& adb -s $Serial @Arguments 2>&1)
    if ($LASTEXITCODE -ne 0) { throw ('adb failed: ' + ($Arguments -join ' ') + "`n" + ($output -join "`n")) }
    return ($output -join "`n")
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Check-Apk([string]$Path) {
    if (-not (Test-Path $Path)) { throw "APK missing: $Path" }
    $zip = [IO.Compression.ZipFile]::OpenRead($Path)
    try {
        $profile = $zip.GetEntry('assets/dexopt/baseline.prof')
        $metadata = $zip.GetEntry('assets/dexopt/baseline.profm')
        if ($null -eq $profile -or $profile.Length -le 0 -or $null -eq $metadata -or $metadata.Length -le 0) {
            throw "Packaged profile or metadata missing in $Path. No install performed by this check."
        }
        if ($profile.Length -gt 1572864) { throw 'Baseline profile exceeds 1.5 MiB.' }
        return "APK=$Path; bytes=$((Get-Item $Path).Length); profileBytes=$($profile.Length); metadataBytes=$($metadata.Length)"
    } finally { $zip.Dispose() }
}
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$report = Join-Path $root "tools\startup-results\V492-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$before = Invoke-Adb @('shell','pm','path',$package)
if ($before -notmatch 'package:') { throw 'Install and sign in to the existing debug KMC test app first.' }
Write-Host 'Use a test device without pending saves, active Safety tracking, or unsaved work. Keep it unlocked and connected.'
Push-Location $root
try {
    if (-not $SkipReleaseBuild) {
        & .\gradlew.bat :app:assembleRelease
        if ($LASTEXITCODE -ne 0) { throw 'Release build failed. No APK installed.' }
        $release = @(Get-ChildItem 'app\build\outputs\apk\release' -Filter '*.apk' -File)
        if ($release.Count -ne 1) { throw 'Expected exactly one release APK. Inspect the output directory.' }
        Check-Apk $release[0].FullName | Tee-Object -FilePath (Join-Path $report 'release-artifact.txt')
        if (-not (Test-Path 'app\build\outputs\mapping\release\mapping.txt')) { throw 'R8 release mapping missing.' }
    } else { 'Release build not tested.' | Set-Content (Join-Path $report 'release-artifact.txt') }
    & .\gradlew.bat :app:assembleDebug -PkmcStartupBenchmark=true
    if ($LASTEXITCODE -ne 0) { throw 'Optimized debug test build failed. No APK installed.' }
    $apk = Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
    Check-Apk $apk | Tee-Object -FilePath (Join-Path $report 'test-artifact.txt')
    if (-not (Test-Path 'app\build\outputs\mapping\debug\mapping.txt')) { throw 'R8 debug mapping missing.' }
    # Preserve app data and debug certificate. If installation fails, do not uninstall.
    Invoke-Adb @('install','-r',$apk) | Tee-Object -FilePath (Join-Path $report 'install.txt')
    # Install the packaged profile, not full speed compilation of every method.
    $installProfile = Invoke-Adb @('shell','am','broadcast','-a','androidx.profileinstaller.action.INSTALL_PROFILE','-n',"$package/androidx.profileinstaller.ProfileInstallReceiver")
    $installProfile | Set-Content (Join-Path $report 'profile-install.txt') -Encoding UTF8
    if ($installProfile -notmatch 'result=(1|2)(\D|$)') { throw "Profile installation not confirmed: $installProfile" }
    Invoke-Adb @('shell','am','force-stop',$package) | Out-Null
    $compile = Invoke-Adb @('shell','cmd','package','compile','-m','speed-profile','-f',$package)
    $compile | Set-Content (Join-Path $report 'compile.txt') -Encoding UTF8
    if ($compile -notmatch 'Success') { throw "Profile compilation not confirmed: $compile" }
    try { Invoke-Adb @('shell','dumpsys','package','dexopt') | Select-String -Pattern ([regex]::Escape($package)) -Context 0,5 | Out-String | Set-Content (Join-Path $report 'dexopt.txt') } catch { Write-Warning $_ }
    $testStart = Get-Date
    try {
        & (Join-Path $PSScriptRoot 'benchmark_startup_v491.ps1') -Runs $Runs -Serial $Serial
    } finally {
        $benchmarkZip = Get-ChildItem (Join-Path $root 'tools\startup-results') -Filter '*.zip' -File | Where-Object { $_.LastWriteTime -ge $testStart -and $_.Name -notlike 'V492-*' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
        if ($benchmarkZip) { Copy-Item $benchmarkZip.FullName (Join-Path $report 'device-benchmark.zip') -Force }
    }
} finally {
    Pop-Location
    'V49.2 test APK: optimized, non-debuggable, debug signed, existing debug App Check provider. Not production release. Profile compilation is speed-profile, not full speed. No data clear or Firebase deployment. Release verification here is artifact-only; full regression and actual Play Integrity release testing pending.' | Set-Content (Join-Path $report 'README.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload V49.2 report: $report.zip"
}
