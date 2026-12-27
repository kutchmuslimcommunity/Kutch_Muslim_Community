# KMC Family Tree two-color verified-relationship update
# Windows PowerShell 5.1, ASCII script. NO Firebase writes or deployments.
param(
    [Parameter(Mandatory=$true)][string]$ProjectRoot,
    [switch]$SkipPhysicalAudit
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version 2
$root = (Resolve-Path -LiteralPath $ProjectRoot).Path
if (-not (Test-Path -LiteralPath (Join-Path $root 'gradlew.bat') -PathType Leaf)) {
    throw 'Expected EXISTING KMC Android project with gradlew.bat was not found.'
}
$manifestFile = Join-Path $PSScriptRoot 'MANIFEST_SHA256.txt'
$entries = New-Object 'System.Collections.Generic.List[object]'
$conflicts = New-Object 'System.Collections.Generic.List[string]'
foreach ($line in @(Get-Content -LiteralPath $manifestFile -Encoding ASCII)) {
    if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) { continue }
    $parts = $line.Split('|')
    if ($parts.Length -ne 3) { throw ('Malformed source manifest: ' + $line) }
    $rel = [string]$parts[0].Replace('/', [IO.Path]::DirectorySeparatorChar)
    $old = [string]$parts[1].Trim()
    $new = [string]$parts[2].Trim()
    $source = Join-Path -Path $PSScriptRoot -ChildPath $rel
    $target = Join-Path -Path $root -ChildPath $rel
    if (-not (Test-Path -LiteralPath $source -PathType Leaf)) { throw ('Patch incomplete: '+$rel) }
    if ((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -ne $new) { throw ('Patch hash mismatch: '+$rel) }
    if (-not (Test-Path -LiteralPath $target -PathType Leaf)) { $conflicts.Add($rel); continue }
    $actual = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
    if ($actual -ne $old -and $actual -ne $new) { $conflicts.Add($rel) }
    $entries.Add([pscustomobject]@{Relative=$rel;Old=$old;New=$new;Source=$source;Target=$target})
}
if ($conflicts.Count -gt 0) {
    Write-Host 'PRECHECK CONFLICT. Zero source files were changed.' -ForegroundColor Yellow
    foreach($bad in $conflicts) { Write-Host ('CONFLICT: ' + $bad) }
    throw 'Your local source is newer or different. The patch stops to avoid overwriting user changes.'
}
if ($entries.Count -ne 7) { throw ('Incomplete source manifest. Expected 7 entries; found '+$entries.Count) }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$backup = Join-Path $env:USERPROFILE ('Documents\KMC-FamilyTree-TwoColor-Backups\'+$stamp)
New-Item -ItemType Directory -Path $backup -Force | Out-Null
$changes = New-Object 'System.Collections.Generic.List[object]'
Write-Host ('BACKUP: '+$backup) -ForegroundColor Cyan
try {
    foreach ($item in $entries) {
        if ((Get-FileHash -LiteralPath $item.Target -Algorithm SHA256).Hash -eq $item.New) { continue }
        $saved = Join-Path -Path $backup -ChildPath $item.Relative
        New-Item -ItemType Directory -Path (Split-Path -Parent $saved) -Force | Out-Null
        Copy-Item -LiteralPath $item.Target -Destination $saved -Force
        $changes.Add($item)
        Copy-Item -LiteralPath $item.Source -Destination $item.Target -Force
        if ((Get-FileHash -LiteralPath $item.Target -Algorithm SHA256).Hash -ne $item.New) {
            throw ('Post-copy verification failed: '+$item.Relative)
        }
        Write-Host ('UPDATED: '+$item.Relative) -ForegroundColor Green
    }
    Write-Host 'Running full app unit tests and debug build...' -ForegroundColor Cyan
    Push-Location -LiteralPath $root
    try {
        $oldError = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            & '.\gradlew.bat' ':app:testDebugUnitTest' ':app:assembleDebug' '--console=plain'
            $gradleExit = $LASTEXITCODE
        } finally { $ErrorActionPreference = $oldError }
        if ($gradleExit -ne 0) { throw ('Gradle tests/build failed, exit code '+$gradleExit) }
    } finally { Pop-Location }
} catch {
    $failure = $_
    foreach ($item in $changes) {
        $saved = Join-Path -Path $backup -ChildPath $item.Relative
        if (Test-Path -LiteralPath $saved -PathType Leaf) {
            Copy-Item -LiteralPath $saved -Destination $item.Target -Force
        }
    }
    Write-Host 'ERROR - source files restored from backup. No Firebase changes performed.' -ForegroundColor Red
    throw $failure
}
Write-Host 'SOURCE AND ANDROID TESTS: PASS. Firebase unchanged.' -ForegroundColor Green
if ($SkipPhysicalAudit) { Write-Host 'Device audit explicitly skipped.'; exit 0 }
$runner = Join-Path $PSScriptRoot 'AUDIT\PREFLIGHT_AND_RUN.ps1'
if (-not (Test-Path -LiteralPath $runner)) { throw 'Audit runner missing. Android source patch still passed.' }
Write-Host 'Starting zero-prompt device audit. Do not disconnect an already authorized device.' -ForegroundColor Cyan
& powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -File $runner -ProjectRoot $root -SkipBuild
if ($LASTEXITCODE -ne 0) {
    Write-Host 'Source update passed, but physical device audit encountered an error. See report ZIP.' -ForegroundColor Yellow
    exit $LASTEXITCODE
}
Write-Host ('AUDIT REPORTS: '+(Join-Path $root 'tools\family-tree-audit')) -ForegroundColor Green
