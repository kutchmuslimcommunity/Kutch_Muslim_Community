# Windows PowerShell 5.1+. USB-connected, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,5)][int]$Runs = 2, [string]$Serial, [switch]$BuildAndInstall, [switch]$TestOffline, [switch]$Unoptimized)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
$tag = 'KMCOfflinePerf'
$adbExe = (Get-Command adb.exe -CommandType Application -ErrorAction Stop).Source
$devices = @(& $adbExe devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) { if ($devices.Count -ne 1) { throw 'Connect exactly one device or supply -Serial.' }; $Serial = $devices[0] }
if ($devices -notcontains $Serial) { throw 'Selected device not online.' }
function Adb([string[]]$Arguments) {
    $output = @(& $adbExe -s $Serial @Arguments 2>&1)
    if ($LASTEXITCODE -ne 0) { throw ('adb failed: ' + ($Arguments -join ' ')) }
    return ($output -join "`n")
}
if ($TestOffline -and ($Serial -match ':|_adb|emulator-')) { throw 'Offline test requires a USB-connected physical test phone, not wireless ADB.' }
if ($Unoptimized -and -not $BuildAndInstall) { throw '-Unoptimized requires -BuildAndInstall.' }
$variant = if ($Unoptimized) { 'plain-debug' } else { 'optimized-or-installed' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss' 
$report = Join-Path $root "tools\offline-results\V531-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$radioChanged = $false
$restored = 'Not changed'
$wifiBefore = $null
$airBefore = $null
$failure = $null
$overlapStatus = "NOT_RUN"
$overlapDetails = @()
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V531_' + [Guid]::NewGuid().ToString('N')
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
    $remote = '/data/local/tmp/kmc_v50_' + [Guid]::NewGuid().ToString('N') + '.xml'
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
    @{Name='Jobs'; Pattern='^(Job|Jobs|નોકરી)$'; Endpoints=@('listCommunityPublicListingsV2/job','listCommunityCensusDiscoveriesV3/career')},
    @{Name='Matrimony'; Pattern='^(Matrimony|લગ્નસંબંધ)$'; Endpoints=@('listCommunityCensusDiscoveriesV3/matrimonial')},
    @{Name='Emergency'; Pattern='^(Emergency|કટોકટી)(\..*)?$'; Endpoints=@('listCommunityCensusDiscoveriesV3/blood','listCommunityPublicListingsV2/ambulance')},
    @{Name='Institutions'; Pattern='^(Masjid / Madresa / Trust|મસ્જિદ / મદ્રેસા / ટ્રસ્ટ)$'; Endpoints=@('institutions/masjids','institutions/madresas','institutions/trusts','getCommunityInstitutionTotalsV1/other')}
)
function Visit($Feature,[string]$Phase,[int]$Run) {
    $marker = Mark $tag
    $photoMarker = Mark "KMCPhotoPerf"
    if (-not (Open-Feature $Feature.Pattern)) { throw ('Could not locate Home tile: ' + $Feature.Name) }
    if ($Phase -eq 'PRIME') { Start-Sleep -Seconds 20 } else { Start-Sleep -Seconds 5 }
    $logs = Marked $tag $marker
    $photoLogs = Marked "KMCPhotoPerf" $photoMarker
    foreach ($endpoint in $Feature.Endpoints) {
        $ep = [regex]::Escape($endpoint)
        $reads = @([regex]::Matches($logs,"cache_read=$ep source=(\w+) elapsed_ms=(\d+) rows=(\d+)") | ForEach-Object { $_.Value })
        $readEvents = @([regex]::Matches($logs,"cache_read=$ep source=(\w+) elapsed_ms=(\d+) rows=(\d+)"))
        $decodedHits = @($readEvents | Where-Object { $_.Groups[1].Value -eq 'decoded' }).Count
        $positiveDecoded = @($readEvents | Where-Object { $_.Groups[1].Value -eq 'decoded' -and [int]$_.Groups[3].Value -gt 0 }).Count
        $persistentReads = @($readEvents | Where-Object { $_.Groups[1].Value -in @('room','disk') }).Count
        $readTimes = @($readEvents | Where-Object { $_.Groups[1].Value -ne 'miss' } | ForEach-Object { [long]$_.Groups[2].Value } | Sort-Object)
        $readP50 = if ($readTimes.Count -gt 0) { $readTimes[([int][Math]::Ceiling($readTimes.Count / 2.0) - 1)] } else { $null }
        $emits = @([regex]::Matches($logs,"cache_emit=$ep connected=(\w+) rows=(\d+)") | ForEach-Object { $_ })
        $deliveries = @([regex]::Matches($logs,"cache_delivery=$ep source=(\w+) connected=(\w+) rows=(\d+) elapsed_ms=(\d+) callback_ms=(\d+)") | ForEach-Object { $_ })
        $diagnostics = @([regex]::Matches($logs,"cache_diag=$ep stage=\w+ outcome=\w+ rows=-?\d+") | ForEach-Object { $_.Value })
        $network = @([regex]::Matches($logs,"network_flight=$ep event=(\w+) elapsed_ms=(\d+)"))
        $starts = @($network | Where-Object { $_.Groups[1].Value -eq 'start' }).Count
        $joins = @($network | Where-Object { $_.Groups[1].Value -eq 'join' }).Count
        $completed = @($network | Where-Object { $_.Groups[1].Value -eq 'success' }).Count
        $failures = @($network | Where-Object { $_.Groups[1].Value -eq 'failure' }).Count
        $durations = @($network | Where-Object { $_.Groups[1].Value -eq 'success' } | ForEach-Object { [long]$_.Groups[2].Value } | Sort-Object)
        $networkP50 = if ($durations.Count -gt 0) { $durations[([int][Math]::Ceiling($durations.Count / 2.0) - 1)] } else { $null }
        $localOffline = @($deliveries | Where-Object { $_.Groups[1].Value -eq 'sanitized_cache' -and $_.Groups[2].Value -eq 'false' })
        $offlinePositive = @($localOffline | Where-Object { [int]$_.Groups[3].Value -gt 0 })
        $onlinePositive = @($deliveries | Where-Object { $_.Groups[1].Value -eq 'sanitized_cache' -and $_.Groups[2].Value -eq 'true' -and [int]$_.Groups[3].Value -gt 0 })
        $liveMemory = @($deliveries | Where-Object { $_.Groups[1].Value -eq 'live_memory' -and $_.Groups[2].Value -eq 'true' -and [int]$_.Groups[3].Value -gt 0 })
        $populated = @($diagnostics | Where-Object { $_ -match 'stage=save outcome=success rows=[1-9]\d*$' }).Count -gt 0
        $status = if ($Phase -eq 'OFFLINE') {
            if ($offlinePositive.Count -gt 0) { 'CACHE_ROWS_EMITTED' } elseif ($localOffline.Count -gt 0) { 'EMPTY_CACHE_EMITTED' } else { 'NOT_CONFIRMED' }
        } else {
            if ($onlinePositive.Count -gt 0) { 'CACHE_ROWS_OBSERVED' } elseif ($liveMemory.Count -gt 0) { 'LIVE_MEMORY_OBSERVED' } elseif ($populated) { 'CACHE_POPULATED' } else { 'NO_NONEMPTY_CACHE_CONFIRMED' }
        }
        if ($endpoint -eq 'getCommunityInstitutionTotalsV1/other') { $status = 'AGGREGATE_ONLY' }
        # Job batch metrics counted once per visit, under career rather than job vacancies.
        $photoEvents = @()
        if ($endpoint -eq 'listCommunityCensusDiscoveriesV3/career') {
            $photoEvents = @([regex]::Matches($photoLogs,'feature=jobs stage=(authorization_attempt|authorization_join|authorization_transport_success|authorization_transport_failure) elapsed_ms=(\d+)'))
        }
        $photoStarts = @($photoEvents | Where-Object { $_.Groups[1].Value -eq 'authorization_attempt' }).Count
        $photoJoins = @($photoEvents | Where-Object { $_.Groups[1].Value -eq 'authorization_join' }).Count
        $row = [pscustomobject]@{PhotoBatchStarts=$photoStarts; PhotoBatchJoins=$photoJoins; PhotoBatchEvents=(($photoEvents | ForEach-Object {$_.Value}) -join ' | '); Phase=$Phase; Run=$Run; Feature=$Feature.Name; Endpoint=$endpoint; Status=$status; DecodedHits=$decodedHits; NonemptyDecodedHits=$positiveDecoded; PersistentReads=$persistentReads; ReadP50Ms=$readP50; Reads=($reads -join ' | '); Emits=(($emits | ForEach-Object { $_.Value }) -join ' | '); Deliveries=(($deliveries | ForEach-Object { $_.Value }) -join ' | '); Diagnostics=($diagnostics -join ' | '); NetworkStarts=$starts; NetworkJoins=$joins; NetworkSuccesses=$completed; NetworkFailures=$failures; NetworkP50Ms=$networkP50; NetworkEvents=(($network | ForEach-Object { $_.Value }) -join ' | ')}
        Write-Host ("{0} {1} {2}: {3}; decoded={4}; nonempty_decoded={5}; readP50={6} ms; starts={7}; joins={8}; networkP50={9} ms" -f $Phase,$Run,$endpoint,$status,$decodedHits,$positiveDecoded,$readP50,$starts,$joins,$networkP50)
        $row
    }
}
try {
    Write-Host 'Dedicated USB test device only. Do not interact. No active Safety tracking, unsaved work or pending saves.'
    if ($TestOffline) {
        $airBefore = (Adb @('shell','settings','get','global','airplane_mode_on')).Trim()
        $wifiBefore = (Adb @('shell','settings','get','global','wifi_on')).Trim()
        if ($airBefore -ne '0' -or $wifiBefore -notin @('0','1')) { throw 'Start online with airplane mode OFF and stable Wi-Fi state.' }
    }
    if ($BuildAndInstall) {
        Push-Location $root
        try {
            # Deliberate overlap in a test APK, never a production trigger. Plain debug avoids
            # optimized target/test name mapping. Same application ID/signature preserves data.
            & .\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest '-PkmcStartupBenchmark=false'
            if ($LASTEXITCODE -ne 0) { throw 'Overlap test build failed; no installation attempted.' }
            Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk')) | Write-Host
            $testApk = Join-Path $root 'app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk'
            if (!(Test-Path $testApk)) { throw 'Instrumentation APK not found.' }
            Adb @('install','-r',$testApk) | Write-Host
            $overlapMark = Mark $tag
            $testMark = Mark 'KMCV531Test'
            $testClass = 'com.kutchmuslim.enterprise.features.shared.V531NetworkDeviceTest'
            $instrument = Adb @('shell','am','instrument','-w','-e','class',$testClass,"${package}.test/androidx.test.runner.AndroidJUnitRunner")
            $testLogs = Marked 'KMCV531Test' $testMark
            $overlapLogs = Marked $tag $overlapMark
            $events = @([regex]::Matches($overlapLogs,'network_flight=getCommunityInstitutionTotalsV1/other event=(\w+) elapsed_ms=(\d+)'))
            $physical = @($events | Where-Object { $_.Groups[1].Value -eq 'start' }).Count
            $shared = @($events | Where-Object { $_.Groups[1].Value -eq 'join' }).Count
            $success = @($events | Where-Object { $_.Groups[1].Value -eq 'success' }).Count
            $failed = @($events | Where-Object { $_.Groups[1].Value -in @('failure','cancelled') }).Count
            $synthetic = $testLogs -match 'synthetic_overlap starts=1 joins=2 fresh_after_completion=1'
            $live = $testLogs -match 'live_totals_complete consumers=3'
            $junit = $instrument -match 'OK \(2 tests\)'
            $overlapStatus = if ($junit -and $synthetic -and $live -and $physical -eq 1 -and $shared -eq 2 -and $success -eq 1 -and $failed -eq 0) { 'CONFIRMED_LIVE_OVERLAP' } else { 'NOT_CONFIRMED' }
            $overlapDetails = @("Status: $overlapStatus", "JUnit two tests passed: $junit", "Synthetic overlap passed: $synthetic", "Live consumers completed: $live", "Physical starts: $physical", "Joined consumers: $shared", "Successes: $success", "Failures/cancellations: $failed") + @($events | ForEach-Object { $_.Value })
            $overlapDetails | Set-Content (Join-Path $report 'overlap.txt') -Encoding UTF8
            Write-Host ($overlapDetails -join "`n")
            if ($overlapStatus -ne 'CONFIRMED_LIVE_OVERLAP') { Write-Warning 'Live overlap not confirmed. Continuing ordinary benchmark; do not treat overlap as passed.' }
            # Only the test package is removed. Never uninstall the actual app or clear its data.
            Adb @('uninstall',"${package}.test") | Out-Null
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
    # Verify Home ONLINE once; never force-stop/restart while offline because fresh verification remains mandatory.
    Adb @('shell','am','force-stop',$package) | Out-Null
    $startMark = Mark 'KMCStartup'
    Adb @('shell','am','start','-W','-n',"$package/.MainActivity") | Out-Null
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do { Start-Sleep -Milliseconds 500; $startup = Marked 'KMCStartup' $startMark } until ($startup -match 'activity_to_home_draw_ms=\d+' -or $timer.Elapsed.TotalSeconds -ge 30)
    if ($startup -notmatch 'activity_to_home_draw_ms=\d+') { throw 'Authorized Home was not confirmed. Check online session before rerunning.' }
    foreach ($f in $features) { $rows += Visit $f 'PRIME' 1; Go-Home }
    for ($i=1; $i -le $Runs; $i++) { foreach ($f in $features) { $rows += Visit $f 'ONLINE_REVISIT' $i; Go-Home } }
    $primed = @($rows | Where-Object {
        $_.Status -in @('CACHE_ROWS_OBSERVED','CACHE_POPULATED') -or
        $_.Diagnostics -match 'stage=save outcome=success rows=[1-9]\d*'
    }).Count -gt 0
    if ($TestOffline -and -not $primed) {
        Write-Warning 'No nonempty cache population or delivery confirmed. Offline radio test skipped; inspect database diagnostics.'
    }
    if ($TestOffline -and $primed) {
        $radioChanged = $true
        Adb @('shell','cmd','connectivity','airplane-mode','enable') | Out-Null
        Adb @('shell','svc','wifi','disable') | Out-Null
        Start-Sleep -Seconds 5
        if ((Adb @('shell','settings','get','global','airplane_mode_on')).Trim() -ne '1' -or (Adb @('shell','settings','get','global','wifi_on')).Trim() -ne '0') { throw 'Offline radio state not confirmed.' }
        for ($i=1; $i -le $Runs; $i++) { foreach ($f in $features) { $rows += Visit $f 'OFFLINE' $i; Go-Home } }
        Adb @('shell','cmd','connectivity','airplane-mode','disable') | Out-Null
        Adb @('shell','svc','wifi',$(if ($wifiBefore -eq '1') {'enable'} else {'disable'})) | Out-Null
        Start-Sleep -Seconds 8
        foreach ($f in $features) { $rows += Visit $f 'RECONNECTED' 1; Go-Home }
    }
} catch { $failure = $_.Exception.Message; Write-Warning $failure }
finally {
    if ($radioChanged) {
        try {
            Adb @('shell','cmd','connectivity','airplane-mode','disable') | Out-Null
            Adb @('shell','svc','wifi',$(if ($wifiBefore -eq '1') {'enable'} else {'disable'})) | Out-Null
            Start-Sleep -Seconds 3
            $airNow = (Adb @('shell','settings','get','global','airplane_mode_on')).Trim()
            $wifiNow = (Adb @('shell','settings','get','global','wifi_on')).Trim()
            $restored = if ($airNow -eq $airBefore -and $wifiNow -eq $wifiBefore) { 'Airplane and Wi-Fi restored' } else { 'Check radio settings manually' }
        } catch { $restored = 'Restore failed: check airplane mode and Wi-Fi manually' }
        Write-Host $restored
    }
    if (-not (Test-Path (Join-Path $report 'overlap.txt'))) {
        @("Status: $overlapStatus", 'Use -BuildAndInstall to run the deliberate overlap tests; check Failure in SUMMARY.txt.') | Set-Content (Join-Path $report 'overlap.txt') -Encoding UTF8
    }
    $rows | Export-Csv -Path (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8
    @('V53.1 network, overlap and repository benchmark',"Build variant: $variant","Radio restoration: $restored", "Failure: $failure", "Deliberate overlap status: $overlapStatus", 'CACHE_ROWS_EMITTED = nonempty sanitized cache delivered to callback while activeNetwork is absent; not pixel-level UI verification.', 'LIVE_MEMORY_OBSERVED is online-only memory, not persistent offline cache. CACHE_POPULATED confirms a nonempty save, not a subsequent read.', 'Delivery elapsed_ms is request-to-callback start; callback_ms is synchronous callback duration, not first draw.', 'EMPTY_CACHE_EMITTED = valid empty cache, not nonempty data coverage.', 'NOT_CONFIRMED = no matching offline emission, not necessarily a defect. Existing policy may prevent access.', 'Cold offline startup, private media, expiry, authorization revocation, and all-feature regression are NOT certified.', 'DecodedHits = identical local snapshot reused after persistent storage read and existing expiry check. NonemptyDecodedHits excludes empty snapshots. PersistentReads = parsed Room or disk snapshots; a decoded hit still reads the authoritative store. ReadP50Ms uses nearest rank across successful reads in the visit; blanks mean no observed read.', 'NetworkStarts = physical callable invocations in the observed window; NetworkJoins = concurrent consumers sharing an unfinished read. Start and completion may fall in different visit windows. Zero joins is inconclusive, not failure. Totals are aggregate only; cache status is not applicable to totals. Directory network metrics exclude photos and authentication. PhotoBatchStarts/Joins count Jobs batch transport only, once per visit. Inline, Matrimonial and Blood photo transport excluded. Deliberate overlap is in overlap.txt, uses plain debug and a real read-only institution totals call after mandatory session verification.','UI hierarchies and private record contents not retained. Cache timings exclude UIAutomator overhead.', ($rows | Format-Table Phase,Run,Endpoint,Status,NetworkStarts,NetworkJoins,NetworkSuccesses,NetworkFailures,NetworkP50Ms -AutoSize | Out-String)) | Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if ($failure) { throw $failure }
