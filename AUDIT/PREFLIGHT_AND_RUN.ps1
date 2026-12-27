# Windows PowerShell 5.1 - syntax preflight for the zero-prompt audit.
param(
    [string]$ProjectRoot = 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community',
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$target = Join-Path $PSScriptRoot 'RUN_AUTO_AUDIT.ps1'
if (-not (Test-Path -LiteralPath $target)) { throw 'Missing RUN_AUTO_AUDIT.ps1' }
$tokens = $null
$errors = $null
[void][System.Management.Automation.Language.Parser]::ParseFile($target,[ref]$tokens,[ref]$errors)
if ($errors -and $errors.Count -gt 0) {
    foreach ($e in $errors) {
        Write-Host ('SYNTAX ERROR Line ' + $e.Extent.StartLineNumber + ': ' + $e.Message)
    }
    exit 10
}
Write-Host 'PowerShell parse preflight: PASS'
if ($SkipBuild) {
    & $target -ProjectRoot $ProjectRoot -SkipBuild
} else {
    & $target -ProjectRoot $ProjectRoot
}
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
