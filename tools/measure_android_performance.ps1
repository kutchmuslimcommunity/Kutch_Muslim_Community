# Run from the project root on Windows after installing a debug or release build.
# Usage: powershell -ExecutionPolicy Bypass -File .\tools\measure_android_performance.ps1 -Runs 5
param(
    [ValidateRange(1, 20)][int]$Runs = 5,
    [string]$Package = "com.kutchmuslim.enterprise",
    [string]$Activity = ".MainActivity"
)
$ErrorActionPreference = "Stop"
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw "adb not found: open Android Studio Terminal with platform-tools on PATH"
}
$devices = @(adb devices | Select-String 'device$')
if ($devices.Count -ne 1) { throw "Connect exactly one unlocked Android device" }
$destination = Join-Path $PSScriptRoot ("kmc-perf-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $destination | Out-Null
$results = @()
for ($i = 1; $i -le $Runs; $i++) {
    & adb shell am force-stop $Package | Out-Null
    Start-Sleep -Seconds 2
    $output = (& adb shell am start -W -n "$Package/$Activity" 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0) { throw "Launch failed: $output" }
    $match = [regex]::Match($output, '(?m)^TotalTime:\s*(\d+)')
    $value = if ($match.Success) { [int]$match.Groups[1].Value } else { $null }
    $results += [pscustomobject]@{ Run = $i; TotalTimeMs = $value; Timestamp = (Get-Date).ToString('o') }
}
$results | Export-Csv -Path (Join-Path $destination 'cold-starts.csv') -NoTypeInformation
(& adb shell dumpsys gfxinfo $Package framestats) | Out-File (Join-Path $destination 'frame-stats.txt') -Encoding utf8
(& adb shell dumpsys meminfo $Package) | Out-File (Join-Path $destination 'memory.txt') -Encoding utf8
$valid = @($results | Where-Object { $null -ne $_.TotalTimeMs } | Select-Object -ExpandProperty TotalTimeMs)
$results | Format-Table -AutoSize
if ($valid.Count) {
    $sorted = @($valid | Sort-Object)
    Write-Host "Median cold-start time: $($sorted[[int][math]::Floor(($sorted.Count-1)/2)]) ms"
}
Write-Host "Saved device measurements: $destination"
Write-Host "Repeat with warmed app/data, airplane mode, and on the budget Redmi device."
