# Windows PowerShell 5.1+. USB-connected, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,5)][int]$Runs = 2, [string]$Serial, [switch]$BuildAndInstall, [switch]$Unoptimized, [ValidateRange(0,12)][int]$ScrollSwipes = 4)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
$tag = 'KMCPhotoPerf'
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
$report = Join-Path $root "tools\photo-results\V511-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$scrollRows = @()
$failure = $null
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V51_' + [Guid]::NewGuid().ToString('N')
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
    $remote = '/data/local/tmp/kmc_v51_' + [Guid]::NewGuid().ToString('N') + '.xml'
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
    @{Name='Jobs'; Key='jobs'; Pattern='^(Job|Jobs|નોકરી)$'; Tab='^(Looking for Candidates|ઉમેદવારોની શોધમાં)$'; Photo='^(Candidate photo|ઉમેદવારનો ફોટો)$'},
    @{Name='Matrimony'; Key='matrimonial'; Pattern='^(Matrimony|લગ્નસંબંધ)$'; Tab='^(Looking for Groom|વરની શોધમાં)$'; Photo='^(Profile photo|પ્રોફાઇલ ફોટો)$'},
    @{Name='Emergency'; Key='blood'; Pattern='^(Emergency|કટોકટી)(\..*)?$'; Tab='^(Blood Donors|રક્તદાતાઓ)$'; Photo='^(Donor photo|રક્તદાતાનો ફોટો)$'}
)
function Start-VerifiedHome {
    Adb @('shell','am','force-stop',$package) | Out-Null
    $startMark = Mark 'KMCStartup'
    Adb @('shell','am','start','-W','-n',"$package/.MainActivity") | Out-Null
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do { Start-Sleep -Milliseconds 500; $startup = Marked 'KMCStartup' $startMark } until ($startup -match 'activity_to_home_draw_ms=\d+' -or $timer.Elapsed.TotalSeconds -ge 30)
    if ($startup -notmatch 'activity_to_home_draw_ms=\d+') { throw 'Authorized Home was not confirmed. Check online session.' }
}
function Select-PhotoTab($Feature) {
    for ($i=0; $i -lt 8; $i++) {
        $tree = UiTree
        $selected = Find-Node $tree $Feature.Tab $false
        if ($selected -and $selected.GetAttribute('selected') -eq 'true') { return $true }
        $n = Find-Node $tree $Feature.Tab $true
        if ($n) { if ($n.GetAttribute('selected') -ne 'true') { Tap-Node $n }; return $true }
        Start-Sleep -Milliseconds 500
    }
    return $false
}
function Visit($Feature,[string]$Phase,[int]$Run) {
    $marker = Mark $tag
    if (-not (Open-Feature $Feature.Pattern)) { throw ('Could not locate Home tile: ' + $Feature.Name) }
    $tab = Select-PhotoTab $Feature
    if (-not $tab) { Write-Warning ('Photo tab not resolved: ' + $Feature.Name) }
    # Allow both callable authorization and transport to complete; no timing claim based on sleep.
    Start-Sleep -Seconds 18
    $photoNodeCount = $null
    try {
        $tree = UiTree
        $photoNodeCount = @($tree.SelectNodes('//node') | Where-Object {
            $_.GetAttribute('package') -eq $package -and $_.GetAttribute('content-desc') -match $Feature.Photo
        }).Count
    } catch { Write-Warning 'Photo accessibility count unavailable.' }
    $logs = Marked $tag $marker
    $events = @([regex]::Matches($logs,'feature=(jobs|matrimonial|blood|owner|legacy) stage=([a-z_]+) elapsed_ms=(\d+)') | Where-Object { $_.Groups[1].Value -eq $Feature.Key })
    $counts = @{}
    foreach ($event in $events) { $stage=$event.Groups[2].Value; $counts[$stage]=1+[int]$counts[$stage] }
    $summaries = @([regex]::Matches($logs,'feature=(blood|matrimonial) auth_summary requested=(\d+) returned=(\d+) accepted=(\d+) server_returned=(-?\d+) missing=(-?\d+) not_shared=(-?\d+) failed=(-?\d+) elapsed_ms=(\d+)') | Where-Object { $_.Groups[1].Value -eq $Feature.Key })
    $lookups = @([regex]::Matches($logs,'feature=(jobs|matrimonial|blood|owner|legacy) metric=memory_lookup_us value=(\d+)') | Where-Object { $_.Groups[1].Value -eq $Feature.Key } | ForEach-Object { [long]$_.Groups[2].Value } | Sort-Object)
    $lookupP50 = if ($lookups.Count -gt 0) { $lookups[[int]([Math]::Ceiling($lookups.Count / 2.0)-1)] } else { $null }
    $authErrors = @($events | Where-Object { $_.Groups[2].Value -match '^authorization_(denied|unauthenticated|not_found|unavailable|error|timeout_or_empty|bad_response)$' })
    $hit = [int]$counts['memory_hit'] + [int]$counts['disk_hit']
    $status = if (-not $tab) {'TAB_NOT_CONFIRMED'} elseif ($hit -gt 0) {'CACHE_HIT_OBSERVED'} elseif ([int]$counts['signed_success'] + [int]$counts['inline_decode'] -gt 0) {'PHOTO_DECODE_OBSERVED'} elseif ($authErrors.Count -gt 0) {'AUTHORIZATION_ISSUE_OBSERVED'} elseif ($summaries.Count -gt 0 -and @($summaries | Where-Object { [int]$_.Groups[4].Value -gt 0 }).Count -eq 0) {'NO_ACCEPTED_REFERENCE_OBSERVED'} else {'NO_PHOTO_EVENT_CONFIRMED'}
    $mem = Adb @('shell','dumpsys','meminfo',$package)
    $pss = [regex]::Match($mem,'TOTAL PSS:\s*(\d+)').Groups[1].Value
    $gfx = Adb @('shell','dumpsys','gfxinfo',$package)
    $jank = [regex]::Match($gfx,'Janky frames:\s*(\d+)\s*\(([^)]+)\)').Groups[2].Value
    $row = [pscustomobject]@{ Phase=$Phase; Run=$Run; Feature=$Feature.Key; Status=$status; VisiblePhotoNodes=$photoNodeCount; MemoryHits=[int]$counts['memory_hit']; DiskHits=[int]$counts['disk_hit']; AuthorizationAttempts=[int]$counts['authorization_attempt']; SignedAttempts=[int]$counts['signed_attempt']; SignedSuccess=[int]$counts['signed_success']; InlineAttempts=[int]$counts['inline_attempt']; InlineDecodes=[int]$counts['inline_decode']; MemoryLookupSamples=$lookups.Count; MemoryLookupP50Us=$lookupP50; AuthorizationSummaries=(($summaries | ForEach-Object {$_.Value}) -join ' | '); AuthorizationIssues=(($authErrors | ForEach-Object {$_.Groups[2].Value}) -join ' | '); TotalPssKB=$pss; CumulativeJankPercent=$jank; Events=(($events | ForEach-Object {$_.Value}) -join ' | ') }
    Write-Host ("{0} {1} {2}: {3}; memory={4} disk={5} signed={6} inline={7}" -f $Phase,$Run,$Feature.Key,$status,$row.MemoryHits,$row.DiskHits,$row.SignedAttempts,$row.InlineAttempts)
    $row
}
# Separate, bounded scroll test. Use actual accessibility bounds, never guess coordinates.
# A gesture does not prove movement (small lists may not scroll).
function Scroll-Visit($Feature) {
    if (-not (Open-Feature $Feature.Pattern)) { throw ('Could not locate Home tile: ' + $Feature.Name) }
    if (-not (Select-PhotoTab $Feature)) { return [pscustomobject]@{Feature=$Feature.Key; Status='TAB_NOT_CONFIRMED'; Swipes=0; Frames=$null; JankyFrames=$null; JankPercent=$null} }
    Start-Sleep -Seconds 3
    $tree = UiTree
    $region = $null
    foreach ($node in $tree.SelectNodes('//node[@scrollable="true"]')) {
        if ($node.GetAttribute('package') -ne $package) { continue }
        $b = Node-Bounds $node
        if ($b -and ($b.Bottom-$b.Top) -ge 300 -and ($b.Right-$b.Left) -ge 200 -and (-not $region -or $b.Area -gt $region.Area)) { $region = $b }
    }
    if (-not $region) { return [pscustomobject]@{Feature=$Feature.Key; Status='NO_LARGE_SCROLL_REGION'; Swipes=0; Frames=$null; JankyFrames=$null; JankPercent=$null} }
    $x = [int]($region.Left + ($region.Right-$region.Left)*0.5)
    $top = [int]($region.Top + ($region.Bottom-$region.Top)*0.25)
    $bottom = [int]($region.Top + ($region.Bottom-$region.Top)*0.75)
    Adb @('shell','dumpsys','gfxinfo',$package,'reset') | Out-Null
    for ($n=0; $n -lt $ScrollSwipes; $n++) {
        if (($n % 2) -eq 0) { Adb @('shell','input','swipe',"$x","$bottom","$x","$top",'350') | Out-Null }
        else { Adb @('shell','input','swipe',"$x","$top","$x","$bottom",'350') | Out-Null }
        Start-Sleep -Milliseconds 400
    }
    $gfx = Adb @('shell','dumpsys','gfxinfo',$package)
    $frames = [regex]::Match($gfx,'Total frames rendered:\s*(\d+)').Groups[1].Value
    $jank = [regex]::Match($gfx,'Janky frames:\s*(\d+)\s*\(([^)]+)\)')
    [pscustomobject]@{Feature=$Feature.Key; Status='GESTURES_ATTEMPTED'; Swipes=$ScrollSwipes; Frames=$frames; JankyFrames=$jank.Groups[1].Value; JankPercent=$jank.Groups[2].Value}
}
try {
    Write-Host 'Dedicated USB test device, online, unlocked and signed in. No active Safety tracking, unsaved forms or pending saves.'
    if ($BuildAndInstall) {
        Push-Location $root
        try {
            $benchmarkProperty = if ($Unoptimized) { '-PkmcStartupBenchmark=false' } else { '-PkmcStartupBenchmark=true' }
            & .\gradlew.bat :app:assembleDebug $benchmarkProperty
            if ($LASTEXITCODE -ne 0) { throw 'Build failed; no installation attempted.' }
            Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk')) | Write-Host
            if (-not $Unoptimized) {
                $profile = Adb @('shell','am','broadcast','-a','androidx.profileinstaller.action.INSTALL_PROFILE','-n',"$package/androidx.profileinstaller.ProfileInstallReceiver")
                if ($profile -notmatch 'result=(1|2)(\D|$)') { throw 'Profile install not confirmed.' }
                Adb @('shell','am','force-stop',$package) | Out-Null
                $compile = Adb @('shell','cmd','package','compile','-m','speed-profile','-f',$package)
                if ($compile -notmatch 'Success') { throw 'Profile compilation not confirmed.' }
            }
        } finally { Pop-Location }
    }
    Start-VerifiedHome
    foreach ($f in $features) { $rows += Visit $f 'PRIME' 1; Go-Home }
    for ($i=1; $i -le $Runs; $i++) { foreach ($f in $features) { $rows += Visit $f 'REVISIT' $i; Go-Home } }
    Start-VerifiedHome
    foreach ($f in $features) { $rows += Visit $f 'PROCESS_RESTART' 1; Go-Home }
    if ($ScrollSwipes -gt 0) { foreach ($f in $features) { $scrollRows += Scroll-Visit $f; Go-Home } }
} catch { $failure = $_.Exception.Message; Write-Warning $failure }
finally {
    $rows | Export-Csv -Path (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8
    if ($scrollRows.Count -gt 0) { $scrollRows | Export-Csv -Path (Join-Path $report 'scroll-results.csv') -NoTypeInformation -Encoding UTF8 }
    @('V51.1 photo work benchmark',"Build variant: $variant", "Failure: $failure", 'Counts reflect aggregate events during each visit, including prefetch. They are not unique photos or proof of pixels displayed. VisiblePhotoNodes counts exact existing image accessibility labels only; merged Compose semantics may hide labels.', 'Authorization requests are separate from image transport. A valid authorization is still required for disk reuse. Inline authorization can include bytes.', 'Disk hit elapsed_ms excludes queue wait; signed success includes transport and decode. Memory lookup microseconds measure successful lookup inside synchronized section only, not display latency. Lookup samples can include prefetch and repeated lookups.', 'Authorization summaries count requested member references, not photos. -1 means server counter absent. No accepted reference alone is not proof of a sharing denial.', 'Scroll results separately reset gfxinfo before gestures; gesture movement is not verified. Small lists may not scroll.', 'No cache cleared. PRIME may use existing cache. Process restart is online. No network settings modified.', 'PSS is whole-process snapshot; gfxinfo jank is cumulative since process start, not a scrolling benchmark.', 'No photo event or unresolved tab is inconclusive, not a pass. Private/owner media and authorization regressions require separate tests.', ($rows | Format-Table Phase,Run,Feature,Status,VisiblePhotoNodes,MemoryHits,DiskHits,MemoryLookupP50Us,AuthorizationAttempts,SignedAttempts,InlineAttempts -AutoSize | Out-String)) | Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if ($failure) { throw $failure }
