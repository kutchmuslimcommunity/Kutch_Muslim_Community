param(
    [Parameter(Mandatory = $true)]
    [string] $ProjectRoot
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Require-Success([string] $step) {
    if ($LASTEXITCODE -ne 0) { throw "$step failed (exit $LASTEXITCODE)." }
}

$ProjectRoot = [System.IO.Path]::GetFullPath($ProjectRoot)
$PatchRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$Gradle = Join-Path $ProjectRoot 'gradlew.bat'
if (!(Test-Path -LiteralPath $Gradle -PathType Leaf)) {
    throw "Existing project not found: $ProjectRoot (gradlew.bat missing)."
}

$relativeFiles = @(
    'app\src\main\java\com\kutchmuslim\enterprise\features\family\FamilyChartLayout.kt',
    'app\src\main\java\com\kutchmuslim\enterprise\features\family\FamilyTreeUi.kt',
    'app\src\main\java\com\kutchmuslim\enterprise\features\family\FamilyTreeDiagram.kt',
    'app\src\main\java\com\kutchmuslim\enterprise\features\family\FamilyChartConnections.kt',
    'app\src\test\java\com\kutchmuslim\enterprise\features\family\FamilyChartConnectionsTest.kt'
)

# Preflight: never copy a partial patch.
foreach ($rel in $relativeFiles) {
    $source = Join-Path (Join-Path $PatchRoot 'Kutch_Muslim_Community') $rel
    if (!(Test-Path -LiteralPath $source -PathType Leaf)) {
        throw "Missing expected patch file: $rel"
    }
}

$backup = Join-Path $env:USERPROFILE ('Documents\KMC_FamilyTree_Backup_' + (Get-Date -Format 'yyyyMMdd_HHmmss'))
Write-Host "`n===== BACK UP AND APPLY FAMILY TREE PATCH =====" -ForegroundColor Cyan
Write-Host "Backup path: $backup"

foreach ($rel in $relativeFiles) {
    $source = Join-Path (Join-Path $PatchRoot 'Kutch_Muslim_Community') $rel
    $target = Join-Path $ProjectRoot $rel
    if (Test-Path -LiteralPath $target -PathType Leaf) {
        $saved = Join-Path $backup $rel
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $saved) | Out-Null
        Copy-Item -LiteralPath $target -Destination $saved -Force
    }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target) | Out-Null
    Copy-Item -LiteralPath $source -Destination $target -Force
    $expected = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
    $actual = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
    if ($expected -ne $actual) { throw "Hash check failed: $rel" }
    Write-Host "PATCHED AND VERIFIED: $rel" -ForegroundColor Green
}

Push-Location $ProjectRoot
try {
    Write-Host "`n===== RUN FAMILY TREE UNIT TESTS =====" -ForegroundColor Cyan
    & $Gradle ':app:testDebugUnitTest' '--tests' 'com.kutchmuslim.enterprise.features.family.FamilyGraphTest' '--tests' 'com.kutchmuslim.enterprise.features.family.FamilyChartConnectionsTest'
    Require-Success 'Family Tree tests'

    Write-Host "`n===== BUILD DEBUG APK =====" -ForegroundColor Cyan
    & $Gradle ':app:assembleDebug'
    Require-Success 'Android APK build'

    Write-Host "`n===== CHECK PHYSICAL ANDROID DEVICE =====" -ForegroundColor Cyan
    $devlines = @(& adb devices)
    Require-Success 'adb devices'
    $connected = @($devlines | Where-Object { $_ -match '^([^\s]+)\s+device\s*$' } | ForEach-Object { ($_.Trim() -split '\s+')[0] })
    if ($connected.Count -ne 1) { throw "Connect exactly one authorized physical device; found $($connected.Count)." }
    $serial = $connected[0]
    $emulated = @(& adb -s $serial shell getprop ro.kernel.qemu)
    Require-Success 'physical-device check'
    if (($emulated -join '').Trim() -eq '1') { throw 'Connected device is an emulator, not a physical phone.' }

    Write-Host "`n===== INSTALL APK WITHOUT CLEARING APP DATA =====" -ForegroundColor Cyan
    $apk = Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
    if (!(Test-Path -LiteralPath $apk -PathType Leaf)) { throw "APK missing: $apk" }
    & adb -s $serial install -r -t $apk
    Require-Success 'ADB APK install'

    $installed = @(& adb -s $serial shell dumpsys package com.kutchmuslim.enterprise | Select-String 'lastUpdateTime=')
    Write-Host "`n===== COMPLETE =====" -ForegroundColor Green
    Write-Host "Family Tree patch copied, Kotlin tests passed, APK built and installed on $serial."
    if ($installed.Count -gt 0) { $installed | ForEach-Object { Write-Host $_.Line.Trim() } }
    Write-Host "Now open Family Tree and visually verify top-couple lines and name/surname-only labels."
    Write-Host "No Firebase deployment or Firestore writes were performed."
} finally {
    Pop-Location
}
