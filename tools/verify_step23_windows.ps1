# KMC Step 23: run the real Android build using a locally downloaded Gradle ZIP.
# This script temporarily adjusts the wrapper URL and ALWAYS restores it.
# It does not access or deploy to Firebase production.
param(
    [string]$GradleZip = 'C:\Gradle\gradle-9.6.0-bin.zip',
    [switch]$OfflineDependencies
)

$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$propertiesFile = Join-Path $projectRoot 'gradle\wrapper\gradle-wrapper.properties'
$wrapper = Join-Path $projectRoot 'gradlew.bat'
$outputDir = Join-Path $projectRoot 'verification\windows\step23'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null

if (-not (Test-Path -LiteralPath $wrapper -PathType Leaf)) {
    throw 'gradlew.bat is missing from the project.'
}
if (-not (Test-Path -LiteralPath $GradleZip -PathType Leaf)) {
    throw "Missing Gradle ZIP: $GradleZip. Download the exact Gradle 9.6.0 binary distribution first."
}
$original = [System.IO.File]::ReadAllText($propertiesFile)
$expectedMatch = [regex]::Match($original, '(?m)^distributionSha256Sum=([0-9a-fA-F]{64})\s*$')
if (-not $expectedMatch.Success) {
    throw 'Wrapper checksum is missing. Refusing to use an unchecked Gradle distribution.'
}
$actualHash = (Get-FileHash -LiteralPath $GradleZip -Algorithm SHA256).Hash
if ($actualHash -ine $expectedMatch.Groups[1].Value) {
    throw 'Gradle ZIP SHA-256 does not match the project wrapper checksum.'
}

if (-not $env:ANDROID_HOME -and $env:LOCALAPPDATA) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}
if (-not $env:ANDROID_HOME -or -not (Test-Path (Join-Path $env:ANDROID_HOME 'platforms\android-37\android.jar'))) {
    throw 'Android SDK API 37 is missing. Install Android 37 in Android Studio SDK Manager.'
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

$normalizedPath = (Resolve-Path -LiteralPath $GradleZip).Path.Replace('\', '/')
$temporaryUrl = "file:///$normalizedPath"
$temporary = [regex]::Replace($original, '(?m)^distributionUrl=.*$', "distributionUrl=$temporaryUrl")
if ($temporary -eq $original) {
    throw 'Could not prepare the temporary local Gradle wrapper URL.'
}

$buildArgs = @(':app:assembleDebug', ':app:testDebugUnitTest', ':app:bundleRelease', '--no-daemon', '--stacktrace', '--console=plain')
if ($OfflineDependencies) { $buildArgs += '--offline' }
$stdoutLog = Join-Path $outputDir 'android_build.log'
$exitCode = 1

Write-Host "Using verified Gradle distribution: $GradleZip"
Write-Host "Build output: $stdoutLog"
Write-Host 'Original gradle-wrapper.properties will be restored after the build.'
try {
    [System.IO.File]::WriteAllText($propertiesFile, $temporary)
    Push-Location $projectRoot
    try {
        # Do not let warnings written to stderr interrupt cleanup in Windows PowerShell 5.1.
        $ErrorActionPreference = 'Continue'
        & $wrapper @buildArgs *>&1 | Out-File -LiteralPath $stdoutLog -Encoding UTF8
        $exitCode = $LASTEXITCODE
        if ($null -eq $exitCode) { $exitCode = 1 }
    } finally {
        Pop-Location
        $ErrorActionPreference = 'Stop'
    }
} finally {
    [System.IO.File]::WriteAllText($propertiesFile, $original)
}

if ($exitCode -ne 0) {
    Write-Warning "Android build failed with exit code $exitCode. Review $stdoutLog"
} else {
    Write-Host 'Android Gradle tasks completed. Physical-device and Firebase tests are still required.'
}
exit $exitCode
