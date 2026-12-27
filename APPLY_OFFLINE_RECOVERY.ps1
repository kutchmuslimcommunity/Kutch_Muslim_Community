param([Parameter(Mandatory=$true)][string]$ProjectRoot, [string]$Serial)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $ProjectRoot).Path
$patch = $PSScriptRoot
if (!(Test-Path -LiteralPath (Join-Path $root 'gradlew.bat'))) { throw 'Existing KMC project not found.' }
$manifest = Get-Content -LiteralPath (Join-Path $patch 'OFFLINE_RECOVERY_MANIFEST.json') -Raw | ConvertFrom-Json
$items = @($manifest.files)
$conflicts = @()
foreach ($item in $items) {
    $source = Join-Path $patch $item.path
    $dest = Join-Path $root $item.path
    if (!(Test-Path -LiteralPath $source -PathType Leaf)) { throw "Incomplete patch: $($item.path)" }
    if ((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -ne $item.updated) { throw "Patch file failed integrity check: $($item.path)" }
    if (Test-Path -LiteralPath $dest -PathType Leaf) {
        $actual = (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash
        if ($actual -ne $item.original -and $actual -ne $item.updated) { $conflicts += $item.path }
    } elseif ($null -ne $item.original) { $conflicts += $item.path }
}
if ($conflicts.Count -gt 0) { throw ('Local source differs from the uploaded baseline. No files changed. Conflicts: ' + ($conflicts -join '; ')) }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$backup = Join-Path $env:USERPROFILE "Documents\KMC-Offline-Recovery-Backups\$stamp"
New-Item -ItemType Directory -Path $backup -Force | Out-Null
$applied = @()
try {
    foreach ($item in $items) {
        $source = Join-Path $patch $item.path
        $dest = Join-Path $root $item.path
        if (Test-Path -LiteralPath $dest -PathType Leaf) {
            if ((Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash -eq $item.updated) { continue }
            $saved = Join-Path $backup $item.path
            New-Item -ItemType Directory -Path (Split-Path -Parent $saved) -Force | Out-Null
            Copy-Item -LiteralPath $dest -Destination $saved -Force
        }
        $applied += $item
        New-Item -ItemType Directory -Path (Split-Path -Parent $dest) -Force | Out-Null
        Copy-Item -LiteralPath $source -Destination $dest -Force
        if ((Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash -ne $item.updated) { throw "Update verification failed: $($item.path)" }
    }
    Push-Location -LiteralPath $root
    try {
        & '.\gradlew.bat' ':app:assembleDebug' ':app:testDebugUnitTest' '--console=plain'
        if ($LASTEXITCODE -ne 0) { throw 'Android build or unit tests failed.' }
    } finally { Pop-Location }
} catch {
    foreach ($item in $applied) {
        $saved = Join-Path $backup $item.path
        $dest = Join-Path $root $item.path
        if (Test-Path -LiteralPath $saved) { Copy-Item -LiteralPath $saved -Destination $dest -Force }
        elseif ($null -eq $item.original -and (Test-Path -LiteralPath $dest)) { Remove-Item -LiteralPath $dest -Force }
    }
    Write-Host "Source changes rolled back. Backup: $backup" -ForegroundColor Yellow
    throw
}
Write-Host "Build and unit tests passed. Source backup: $backup" -ForegroundColor Green
$apk = Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path -LiteralPath $apk)) { throw 'Build passed but expected APK not found. No installation performed.' }
$adbExe = (Get-Command adb.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
if ($Serial) { & $adbExe -s $Serial install -r $apk } else { & $adbExe install -r $apk }
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed. Do not uninstall or clear application data. Source update remains applied.' }
Write-Host 'Installed update. No app data cleared; no Firebase deployment performed.' -ForegroundColor Green
