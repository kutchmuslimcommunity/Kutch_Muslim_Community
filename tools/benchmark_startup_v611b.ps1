# Windows PowerShell 5.1+; run on a dedicated, unlocked test device already signed in.
# No data clearing, sign-out, permission changes, network changes, or Firebase deployment.
[CmdletBinding()]
param(
    [ValidateRange(1,30)][int]$Runs = 5,
    [ValidateRange(10,120)][int]$HomeTimeoutSeconds = 25,
    [string]$Serial,
    [switch]$BuildAndInstall,
    [switch]$OfflineCachedOnly
)
$ErrorActionPreference = 'Stop'
$package = 'com.kutchmuslim.enterprise'
$component = "$package/.MainActivity"
$root = Split-Path -Parent $PSScriptRoot
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) { throw 'adb not found on PATH.' }
$deviceLines = @(& adb devices)
if ($LASTEXITCODE -ne 0) { throw 'adb devices failed.' }
$connected = @($deviceLines | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) {
    if ($connected.Count -ne 1) { throw 'Connect exactly one device or supply -Serial from adb devices.' }
    $Serial = $connected[0]
}
if ($connected -notcontains $Serial) { throw 'Selected device is not authorized/online.' }
function Invoke-Adb([string[]]$Arguments) {
    $output = @(& adb -s $Serial @Arguments 2>&1)
    if ($LASTEXITCODE -ne 0) { throw ("adb failed: " + ($Arguments -join ' ') + "`n" + ($output -join "`n")) }
    return ($output -join "`n")
}
function Assert-Offline {
    $airplane = (Invoke-Adb @('shell','settings','get','global','airplane_mode_on')).Trim()
    $wifi = (Invoke-Adb @('shell','settings','get','global','wifi_on')).Trim()
    $connection = Invoke-Adb @('shell','dumpsys','connectivity')
    if ($airplane -ne '1' -or $wifi -ne '0' -or $connection -notmatch '(?im)^\s*Active default network:\s*(none|null)\s*$') {
        throw 'Offline state not confirmed. Enable airplane mode, disable Wi-Fi, disconnect Ethernet/VPN and retry.'
    }
}
if ($OfflineCachedOnly -and $BuildAndInstall) { throw 'First install and prime the lease online; use offline mode without BuildAndInstall.' }
function Read-Number([string]$Text,[string]$Pattern) {
    $m = [regex]::Match($Text,$Pattern)
    if ($m.Success) { return [int]$m.Groups[1].Value }
    return $null
}
function Get-ProcessId {
    $output = @(& adb -s $Serial shell pidof $package 2>$null)
    if ($LASTEXITCODE -ne 0) { return '' }
    return ($output -join ' ').Trim()
}
function Read-MarkedLogs([string]$Marker) {
    $all = Invoke-Adb @('logcat','-d','-v','brief','-s','KMCStartup:I','*:S')
    $index = $all.LastIndexOf($Marker,[StringComparison]::Ordinal)
    if ($index -lt 0) { return $null }
    $tail = $all.Substring($index + $Marker.Length)
    return $tail.Trim()
}
function Percentile([object[]]$Values,[double]$Fraction) {
    $sorted = @($Values | Where-Object { $null -ne $_ } | Sort-Object)
    if ($sorted.Count -eq 0) { return $null }
    $index = [Math]::Max(0,[int][Math]::Ceiling($sorted.Count * $Fraction)-1)
    return $sorted[$index]
}
if ($BuildAndInstall) {
    Push-Location $root
    try {
        & .\gradlew.bat :app:assembleDebug
        if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed; installed app unchanged.' }
        Write-Host (Invoke-Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk')))
    } finally { Pop-Location }
}
$installed = Invoke-Adb @('shell','pm','path',$package)
if ($installed -notmatch 'package:') { throw 'KMC not installed.' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$destination = Join-Path $root "tools\startup-v611b-results\$stamp"
New-Item -ItemType Directory -Path $destination -Force | Out-Null
$deviceInfo = @(
    "Model: $(Invoke-Adb @('shell','getprop','ro.product.model'))"
    "Android: $(Invoke-Adb @('shell','getprop','ro.build.version.release'))"
    "SDK: $(Invoke-Adb @('shell','getprop','ro.build.version.sdk'))"
    "Runs per requested type: $Runs"
    "Home timeout seconds: $HomeTimeoutSeconds"
    "Mode: $(if ($OfflineCachedOnly) {'CONFIRMED_OFFLINE_CACHED_ONLY'} else {'ONLINE_VERIFIED'})"
    'Startup instrumentation: cached total draw and verified Home draw are separate.' 
)
$deviceInfo | Set-Content (Join-Path $destination 'device.txt') -Encoding UTF8
Write-Host 'Keep the device unlocked, signed in, and on a stable network. Do not interact during measurements.'
Write-Host 'Use only a test device without active Safety tracking, pending saves, or unsaved forms.'
$results = @()
try {
    $types = if ($OfflineCachedOnly) { @('COLD') } else { @('COLD','WARM','HOT') }
    foreach ($requested in $types) {
        for ($i=1; $i -le $Runs; $i++) {
            if ($OfflineCachedOnly) { Assert-Offline }
            if ($requested -eq 'COLD') {
                Invoke-Adb @('shell','am','force-stop',$package) | Out-Null
                Start-Sleep -Milliseconds 1000
            } elseif ($requested -eq 'HOT') {
                Invoke-Adb @('shell','input','keyevent','KEYCODE_HOME') | Out-Null
                Start-Sleep -Milliseconds 800
            }
            $before = Get-ProcessId
            $marker = "KMC_BENCH_${requested}_${i}_$([Guid]::NewGuid().ToString('N'))"
            Invoke-Adb @('shell','log','-p','i','-t','KMCStartup',$marker) | Out-Null
            $argsForLaunch = @('shell','am','start','-W')
            if ($requested -eq 'WARM') { $argsForLaunch += @('-f','0x10008000') }
            $argsForLaunch += @('-n',$component)
            $launch = Invoke-Adb $argsForLaunch
            $actualMatch = [regex]::Match($launch,'(?m)^LaunchState:\s*(\w+)')
            $actual = if ($actualMatch.Success) { $actualMatch.Groups[1].Value } else { 'UNKNOWN' }
            $timer = [Diagnostics.Stopwatch]::StartNew()
            $logs = ''
            $homeMs = $null
            $cachedMs = $null
            do {
                $marked = Read-MarkedLogs $marker
                if ($null -ne $marked) { $logs = $marked }
                $homeMs = Read-Number $logs 'activity_to_home_draw_ms=(\d+)'
                $cachedMs = Read-Number $logs 'activity_to_cached_home_draw_ms=(\d+)'
                $resumed = $logs -match 'activity_resumed=true'
                if ($OfflineCachedOnly -and $null -ne $cachedMs) { break }
                if (($actual -eq 'HOT' -and $resumed) -or ($null -ne $homeMs)) { break }
                Start-Sleep -Milliseconds 400
            } while ($timer.Elapsed.TotalSeconds -lt $HomeTimeoutSeconds)
            if ($OfflineCachedOnly) { Assert-Offline }
            $after = Get-ProcessId
            $verification = if ($logs -match 'verified=true') {'VERIFIED'} elseif ($logs -match 'verified=false') {'FAILED'} else {'NOT_OBSERVED'}
            $status = if ($launch -notmatch '(?m)^Status:\s*ok\s*$') {'LAUNCH_FAILED'} elseif ($OfflineCachedOnly) {
                if ($actual -eq 'COLD' -and $null -ne $cachedMs -and $null -eq $homeMs -and $verification -eq 'NOT_OBSERVED') {'CACHED_HOME_DRAWN_OFFLINE'} else {'OFFLINE_HOME_NOT_CONFIRMED'}
            } elseif ($actual -eq 'HOT') {
                if ($resumed -and $before -and $before -eq $after) {'RESUMED_SAME_PROCESS'} else {'RESUME_NOT_CONFIRMED'}
            } elseif ($null -ne $homeMs -and $verification -eq 'VERIFIED') {'VERIFIED_HOME_DRAWN'} else {'HOME_NOT_CONFIRMED'}
            $row = [pscustomobject]@{
                Requested=$requested; Actual=$actual; Run=$i; Status=$status;
                TotalTimeMs=(Read-Number $launch '(?m)^TotalTime:\s*(\d+)');
                WaitTimeMs=(Read-Number $launch '(?m)^WaitTime:\s*(\d+)');
                AppInitMs=(Read-Number $logs 'application_init_ms=(\d+)');
                SessionRestoreMs=(Read-Number $logs 'session_restore_ms=(\d+)');
                TokenPreflightMs=(Read-Number $logs 'credential_preflight_ms=(\d+)');
                MemberCallableMs=(Read-Number $logs 'member_callable_ms=(\d+)');
                NavigationWaitMs=(Read-Number $logs 'navigation_restore_wait_ms=(\d+)');
                ActivityToHomeDrawMs=$homeMs; CachedHomeDrawMs=$cachedMs; Verification=$verification;
                SameProcess=($before -ne '' -and $before -eq $after)
            }
            $results += $row
            @($launch,'','--- KMCStartup markers ---',$logs) | Set-Content (Join-Path $destination "${requested}-${i}.txt") -Encoding UTF8
            $results | Export-Csv (Join-Path $destination 'startup-runs.csv') -NoTypeInformation -Encoding UTF8
            Write-Host "$requested/$actual $i/$Runs : $status ; launch=$($row.TotalTimeMs) ms ; HomeDraw=$homeMs ms ; CachedHomeDraw=$cachedMs ms ; verify=$($row.SessionRestoreMs) ms"
            if ($status -notin @('VERIFIED_HOME_DRAWN','RESUMED_SAME_PROCESS','CACHED_HOME_DRAWN_OFFLINE')) {
                throw 'Startup was not confirmed. Saved partial results; check login/network/device and share the report before retrying.'
            }
            Start-Sleep -Milliseconds 1200
        }
    }
} finally {
    try { Invoke-Adb @('shell','dumpsys','meminfo',$package) | Set-Content (Join-Path $destination 'memory.txt') -Encoding UTF8 } catch { Write-Warning $_ }
    try { Invoke-Adb @('shell','dumpsys','gfxinfo',$package,'framestats') | Set-Content (Join-Path $destination 'frame-stats.txt') -Encoding UTF8 } catch { Write-Warning $_ }
    $summary = @()
    foreach ($group in ($results | Group-Object Actual)) {
        $valid = @($group.Group | Where-Object { $_.Status -in @('VERIFIED_HOME_DRAWN','RESUMED_SAME_PROCESS','CACHED_HOME_DRAWN_OFFLINE') })
        $launchTimes = @($valid | ForEach-Object { $_.TotalTimeMs })
        $homeTimes = @($valid | ForEach-Object { $_.ActivityToHomeDrawMs })
        $cachedTimes = @($valid | ForEach-Object { $_.CachedHomeDrawMs })
        $verifyTimes = @($valid | ForEach-Object { $_.SessionRestoreMs })
        $summary += [pscustomobject]@{
            ActualLaunchState=$group.Name; Samples=$group.Count; Confirmed=$valid.Count;
            LaunchP50Ms=(Percentile $launchTimes 0.5); LaunchP95Ms=(Percentile $launchTimes 0.95);
            HomeDrawP50Ms=(Percentile $homeTimes 0.5); HomeDrawP95Ms=(Percentile $homeTimes 0.95);
            CachedHomeDrawP50Ms=(Percentile $cachedTimes 0.5); CachedHomeDrawP95Ms=(Percentile $cachedTimes 0.95);
            VerifyP50Ms=(Percentile $verifyTimes 0.5)
        }
    }
    $summaryText = ($summary | Format-Table -AutoSize | Out-String -Width 240)
    $report = @($deviceInfo,'','--- Results by Android-reported launch state ---',$summaryText,
        'Reference V49: single cold TotalTime=2381 ms; app init=257 ms; session restore=1118 ms.',
        'Launch TotalTime is not Home draw. Home draw is Activity.onCreate to first authorized draw, not all data loaded.',
        'Hot resume confirms Activity resume and same process; it is not a new authorization or a Home draw measurement.',
        'Warm task recreation is grouped by actual Android LaunchState, not assumed warm.',
        'P50/P95 use nearest rank; small samples are preliminary. Network conditions affect verification.',
        'Cached draw is only the saved total on restricted Home, not fresh authorization. Offline mode checks connectivity before and after each cold run.',
        'No account or network settings changed. Feature access, lease expiry, and revocation require separate tests.')
    $report | Set-Content (Join-Path $destination 'SUMMARY.txt') -Encoding UTF8
    Write-Host ($report -join "`n")
    Write-Host "Report: $destination\SUMMARY.txt"
    try {
        Compress-Archive -Path (Join-Path $destination '*') -DestinationPath "$destination.zip" -Force
        Write-Host "Upload this ZIP: $destination.zip"
    } catch { Write-Warning "Could not compress report; files remain at $destination" }
}
