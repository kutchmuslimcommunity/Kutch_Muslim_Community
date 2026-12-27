<#
Safe, opt-in GPS simulation for KMC Safety testing on an Android emulator ONLY.
Before running: connect to a separate Firebase STAGING project, log in with
activated TEST members, approve a tracking invitation, and manually start a
15-minute PRECISE location-sharing session from the Safety screen. For geofence
checks, save a 200m safe place at the first test point. Choose a speed alert
threshold of 60km/h if testing warnings. This script cannot start sharing.
Usage: powershell -ExecutionPolicy Bypass -File .\tools\run_safety_emulator_route.ps1 -ExplicitStagingConsent
#>
param([switch]$ExplicitStagingConsent)
$ErrorActionPreference = 'Stop'
if (-not $ExplicitStagingConsent) { throw 'Requires -ExplicitStagingConsent and an already active TEST sharing session.' }
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) { throw 'adb missing: install Android SDK platform-tools.' }
$devices = (& adb devices) -join "`n"
if ($devices -notmatch 'emulator-[0-9]+\s+device') { throw 'No online Android emulator is connected.' }
# 'adb -e' restricts the command to an emulator, never a physical phone.
function Fix([double]$latitude, [double]$longitude) {
    $lat = $latitude.ToString('F6',[System.Globalization.CultureInfo]::InvariantCulture)
    $lon = $longitude.ToString('F6',[System.Globalization.CultureInfo]::InvariantCulture)
    & adb -e emu geo fix $lon $lat | Out-Null
    if ($LASTEXITCODE -ne 0) {throw 'Emulator GPS command failed.'}
    Write-Host "Fake test GPS: $lat,$lon" -ForegroundColor Cyan
}
Write-Host 'Test only. Keeping the emulator within a named geofence for ~3 minutes.'
# Repeats simulate stationary GPS updates; service still samples on its schedule.
1..7 | ForEach-Object {Fix 23.250000 69.650000; Start-Sleep -Seconds 30}
Write-Host 'Next: simulated trip and geofence departure (~60 km/h+).'
for ($i=1;$i -le 4;$i++) {Fix 23.250000 (69.650000 + 0.006 * $i); Start-Sleep -Seconds 30}
Write-Host 'Check owner-only timeline, estimated speed, visit duration, and local alerts.'
Write-Host 'STOP SHARING explicitly from the app. Then revoke consent and verify watcher access is denied.'
