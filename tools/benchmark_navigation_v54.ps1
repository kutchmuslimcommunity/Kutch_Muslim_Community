# Windows PowerShell 5.1+. Dedicated, unlocked USB device; existing signed-in account.
# Only navigates approved read-only pages. Does not clear data or change radios.
[CmdletBinding()]
param([ValidateRange(1,5)][int]$Runs = 2, [string]$Serial, [switch]$BuildAndInstall, [switch]$Unoptimized)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
$tag = 'KMCNavPerf'
$adbExe = (Get-Command adb.exe -CommandType Application -ErrorAction Stop).Source
$devices = @(& $adbExe devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) { if ($devices.Count -ne 1) { throw 'Connect exactly one device or supply -Serial.' }; $Serial = $devices[0] }
if ($devices -notcontains $Serial) { throw 'Selected device not online.' }
function Adb([string[]]$Arguments) {
    $output = @(& $adbExe -s $Serial @Arguments 2>&1)
    if ($LASTEXITCODE -ne 0) { throw ('adb failed: ' + ($Arguments -join ' ')) }
    return ($output -join "`n")
}
if ($Unoptimized -and -not $BuildAndInstall) { throw '-Unoptimized requires -BuildAndInstall.' }
$variant = if ($Unoptimized) { 'plain-debug' } else { 'optimized-or-installed' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$report = Join-Path $root "tools\navigation-results\V54-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$failure = $null
$profileStatus = 'Not requested (installed build)'
$startupMs = $null
# Save only aggregate markers and numeric UI measurements, not hierarchy or screenshots.
function Mark([string]$LogTag) {
    $marker = 'V54_' + [Guid]::NewGuid().ToString('N')
    Adb @('shell','log','-p','i','-t',$LogTag,$marker) | Out-Null
    return $marker
}
function Marked([string]$LogTag,[string]$Marker) {
    $text = Adb @('logcat','-d','-v','brief','-s',"${LogTag}:I",'*:S')
    $idx = $text.LastIndexOf($Marker,[StringComparison]::Ordinal)
    if ($idx -lt 0) { return '' }
    return $text.Substring($idx + $Marker.Length)
}
function UiTree {
    $remote = '/data/local/tmp/kmc_v54_' + [Guid]::NewGuid().ToString('N') + '.xml'
    try {
        Adb @('shell','uiautomator','dump',$remote) | Out-Null
        $raw = Adb @('shell','cat',$remote)
        return [xml]$raw
    } finally { try { Adb @('shell','rm','-f',$remote) | Out-Null } catch {} }
}
function Node-Bounds($Node) {
    $m = [regex]::Match($Node.GetAttribute('bounds'),'\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
    if (-not $m.Success) { return $null }
    $left = [int]$m.Groups[1].Value; $top = [int]$m.Groups[2].Value
    $right = [int]$m.Groups[3].Value; $bottom = [int]$m.Groups[4].Value
    if ($right -le $left -or $bottom -le $top) { return $null }
    return @{ Left=$left; Top=$top; Right=$right; Bottom=$bottom; Area=($right-$left)*($bottom-$top) }
}
function Find-Node([xml]$Tree,[string]$Pattern,[bool]$Clickable) {
    foreach ($n in $Tree.SelectNodes('//node')) {
        if ($n.GetAttribute('package') -ne $package -or $n.GetAttribute('enabled') -ne 'true') { continue }
        $labels = @($n.GetAttribute('text'), $n.GetAttribute('content-desc'))
        # Compose can merge a title, repeated title, and subtitle into a single accessibility description.
        $matched = $false
        foreach ($label in $labels) {
            $normalized = ($label -replace '\s+', ' ').Trim()
            if ($normalized -match $Pattern) { $matched = $true; break }
            foreach ($part in ($label -split '[,\r\n]+')) {
                if (($part -replace '\s+', ' ').Trim() -match $Pattern) { $matched = $true; break }
            }
            if ($matched) { break }
        }
        if (-not $matched -or -not (Node-Bounds $n)) { continue }
        if (-not $Clickable) { return $n }
        # A text child may be separate from its clickable Compose Surface.
        $candidate = $n
        for ($depth=0; $depth -lt 5 -and $candidate -is [System.Xml.XmlElement]; $depth++) {
            if ($candidate.Name -ne 'node' -or $candidate.GetAttribute('package') -ne $package) { break }
            if ($candidate.GetAttribute('scrollable') -eq 'true') { break }
            if ($candidate.GetAttribute('clickable') -eq 'true' -and $candidate.GetAttribute('enabled') -eq 'true' -and (Node-Bounds $candidate)) { return $candidate }
            $candidate = $candidate.ParentNode
        }
    }
    return $null
}
function Tap-Node($Node) {
    $m = [regex]::Match($Node.GetAttribute('bounds'),'\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
    $x = [int](([int]$m.Groups[1].Value + [int]$m.Groups[3].Value)/2)
    $y = [int](([int]$m.Groups[2].Value + [int]$m.Groups[4].Value)/2)
    Adb @('shell','input','tap',"$x","$y") | Out-Null
}
function Go-Home {
    $tree = UiTree
    # Top-bar button only. Never press Add, Edit, Refresh, login or publication controls.
    $n = Find-Node $tree '^(Home|હોમ|મુખ્ય પૃષ્ઠ)$' $false
    if (-not $n) { throw 'Home button not found on directory screen. Stopping navigation.' }
    Tap-Node $n
    Start-Sleep -Milliseconds 750
}
function Open-Feature([string]$Pattern) {
    # Verify the actual Home title before each search or scroll. Never tap on another screen.
    for ($i=0; $i -lt 25; $i++) {
        try { $tree = UiTree } catch {
            if ($i -eq 24) { throw }
            Start-Sleep -Milliseconds 800
            continue
        }
        $homeTitle = Find-Node $tree '^(Kutch Muslim Community|કચ્છ મુસ્લિમ સમુદાય)$' $false
        if (-not $homeTitle) {
            Start-Sleep -Milliseconds 800
            continue
        }
        $n = Find-Node $tree $Pattern $true
        if ($n) { Tap-Node $n; return $true }
        $region = $null
        foreach ($scroller in $tree.SelectNodes('//node[@scrollable="true"]')) {
            if ($scroller.GetAttribute('package') -ne $package) { continue }
            $candidate = Node-Bounds $scroller
            if ($candidate -and (-not $region -or $candidate.Area -gt $region.Area)) { $region = $candidate }
        }
        if (-not $region) {
            # Do not guess tap coordinates or swipe over non-Home screens.
            $rootNode = $tree.SelectSingleNode('//node[@package="com.kutchmuslim.enterprise"]')
            if ($rootNode) { $region = Node-Bounds $rootNode }
        }
        if (-not $region) { Start-Sleep -Milliseconds 500; continue }
        $x = [int]($region.Left + ($region.Right-$region.Left)*0.45)
        $a = [int]($region.Top + ($region.Bottom-$region.Top)*0.80)
        $b = [int]($region.Top + ($region.Bottom-$region.Top)*0.25)
        # Go toward top first (previous visits may retain scroll), then toward feature grid.
        if ($i -lt 6) { Adb @('shell','input','swipe',"$x","$b","$x","$a",'400') | Out-Null }
        else { Adb @('shell','input','swipe',"$x","$a","$x","$b",'400') | Out-Null }
        Start-Sleep -Milliseconds 550
    }
    Write-Warning 'Home tile not resolved from accessibility tree; no blind tap was attempted.'
    return $false
}

$features = @(
    @{Name='Jobs'; Route='jobs'; Pattern='^(Job|Jobs|નોકરી)$'},
    @{Name='Matrimony'; Route='matrimonial'; Pattern='^(Matrimony|લગ્નસંબંધ)$'},
    @{Name='Emergency'; Route='emergency'; Pattern='^(Emergency|કટોકટી)(\..*)?$'},
    @{Name='Institutions'; Route='institutions'; Pattern='^(Masjid / Madresa / Trust|મસ્જિદ / મદ્રેસા / ટ્રસ્ટ)$'}
)
function Wait-Route([string]$Marker,[string]$Route) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    $p = [regex]::Escape($Route)
    do {
        $logs = Marked $tag $Marker
        $request = [regex]::Match($logs,"route=$p stage=request home_index=(-?\d+) home_offset=(-?\d+)")
        $commit = [regex]::Match($logs,"route=$p stage=commit elapsed_ms=(\d+) home_index=(-?\d+) home_offset=(-?\d+)")
        if ($request.Success -and $commit.Success -and $commit.Index -gt $request.Index) {
            return @{Ms=[long]$commit.Groups[1].Value; BeforeIndex=[int]$request.Groups[1].Value; BeforeOffset=[int]$request.Groups[2].Value; Index=[int]$commit.Groups[2].Value; Offset=[int]$commit.Groups[3].Value}
        }
        Start-Sleep -Milliseconds 300
    } until ($timer.Elapsed.TotalSeconds -ge 15)
    return $null
}
function Confirm-Home {
    for ($i=0; $i -lt 8; $i++) {
        try { $tree = UiTree; if (Find-Node $tree '^(Kutch Muslim Community|કચ્છ મુસ્લિમ સમુદાય)$' $false) { return $true } } catch {}
        Start-Sleep -Milliseconds 500
    }
    return $false
}
try {
    Write-Host 'Dedicated USB test device only. Keep signed in, online and unlocked; no active Safety tracking, pending saves or unsaved work.'
    if ($BuildAndInstall) {
        Push-Location $root
        try {
            $property = if ($Unoptimized) { '-PkmcStartupBenchmark=false' } else { '-PkmcStartupBenchmark=true' }
            & .\gradlew.bat :app:assembleDebug $property
            if ($LASTEXITCODE -ne 0) { throw 'Build failed; no installation attempted.' }
            Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk')) | Write-Host
            $profileStatus = 'Plain debug'
            if (-not $Unoptimized) {
                $profileStatus = 'Unconfirmed; benchmark continues'
                try {
                    $profile = Adb @('shell','am','broadcast','-a','androidx.profileinstaller.action.INSTALL_PROFILE','-n',"$package/androidx.profileinstaller.ProfileInstallReceiver")
                    if ($profile -match 'result=(1|2)(\D|$)') {
                        $profileStatus = 'Install confirmed; compilation unconfirmed'
                        Adb @('shell','am','force-stop',$package) | Out-Null
                        $compile = Adb @('shell','cmd','package','compile','-m','speed-profile','-f',$package)
                        if ($compile -match 'Success') { $profileStatus = 'Install and speed-profile compile confirmed' }
                    }
                } catch { Write-Warning 'Optional profile step not confirmed; proceeding.' }
                Write-Host "Profile: $profileStatus"
            }
        } finally { Pop-Location }
    }
    Adb @('shell','am','force-stop',$package) | Out-Null
    $startupMarker = Mark 'KMCStartup'
    Adb @('shell','am','start','-W','-n',"$package/.MainActivity") | Out-Null
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        Start-Sleep -Milliseconds 500
        $startup = [regex]::Match((Marked 'KMCStartup' $startupMarker),'activity_to_home_draw_ms=(\d+)')
    } until ($startup.Success -or $timer.Elapsed.TotalSeconds -ge 30)
    if (-not $startup.Success) { throw 'Authorized Home draw not confirmed; check online session.' }
    $startupMs = [long]$startup.Groups[1].Value
    if (-not (Confirm-Home)) { throw 'Home title not confirmed.' }
    for ($run=1; $run -le $Runs; $run++) {
        foreach ($f in $features) {
            $marker = Mark $tag
            if (-not (Open-Feature $f.Pattern)) { throw ('Could not locate Home tile: ' + $f.Name) }
            $entry = Wait-Route $marker $f.Route
            if (-not $entry) { throw ('Target entry marker not confirmed: ' + $f.Name) }
            Start-Sleep -Seconds 2
            $returnMarker = Mark $tag
            $mode = if (($run % 2) -eq 1) {'Home button'} else {'Android Back'}
            if ($mode -eq 'Home button') { Go-Home } else { Adb @('shell','input','keyevent','4') | Out-Null }
            $return = Wait-Route $returnMarker 'home'
            $homeVisible = Confirm-Home
            $position = 'NOT_CONFIRMED'
            if ($return -and $entry.BeforeIndex -ge 0 -and $return.Index -ge 0) {
                $position = if ($entry.BeforeIndex -eq $return.Index -and $entry.BeforeOffset -eq $return.Offset) {'EXACT_AT_SAMPLE'} elseif ($entry.BeforeIndex -eq $return.Index) {'SAME_INDEX_AT_SAMPLE'} else {'DIFFERENT_AT_SAMPLE'}
            }
            $row = [pscustomobject]@{Run=$run; Feature=$f.Name; ReturnMode=$mode; EntryCommitMs=$entry.Ms; HomeCommitMs=$(if ($return) {$return.Ms} else {$null}); BeforeIndex=$entry.BeforeIndex; BeforeOffsetPx=$entry.BeforeOffset; ReturnIndex=$(if ($return) {$return.Index} else {$null}); ReturnOffsetPx=$(if ($return) {$return.Offset} else {$null}); ScrollStatus=$position; HomeTitleConfirmed=$homeVisible}
            $rows += $row
            Write-Host ("{0} {1}: entry={2}ms home={3}ms {4}" -f $run,$f.Name,$row.EntryCommitMs,$row.HomeCommitMs,$position)
            if (-not $return -or -not $homeVisible) { throw 'Home return not confirmed; stopped to avoid navigating wrong screen.' }
        }
    }
} catch { $failure = $_.Exception.Message; Write-Warning $failure }
finally {
    if ($rows.Count -gt 0) { $rows | Export-Csv (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8 }
    else { 'No completed navigation observations.' | Set-Content (Join-Path $report 'results.csv') -Encoding UTF8 }
    $summary = @(
        "V54 Navigation benchmark", "Variant: $variant", "Profile: $profileStatus", "Authorized startup Home draw: $startupMs ms",
        "Completed navigation observations: $($rows.Count)",
        "Exact Home position samples: $(@($rows | Where-Object ScrollStatus -eq 'EXACT_AT_SAMPLE').Count)",
        "Same index samples: $(@($rows | Where-Object ScrollStatus -eq 'SAME_INDEX_AT_SAMPLE').Count)",
        "Failure: $(if ($failure) {$failure} else {'None'})",
        'Entry/Home commit metrics are application request to entry effect/next frame callback, not presented pixels or loaded data.',
        'Home positions are sampled list coordinates, not a visual screenshot comparison; variable item heights may affect them.',
        'Profile confirmation is optional and reported separately; no radio changes or data clearing.'
    )
    $summary | Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    $zip = "$report.zip"
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath $zip -Force
    Write-Host "Upload report: $zip"
}
if ($failure) { throw $failure }
