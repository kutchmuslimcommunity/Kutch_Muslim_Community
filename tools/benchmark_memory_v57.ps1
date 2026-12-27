# Windows PowerShell 5.1+. USB-connected, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,3)][int]$Runs=2,[string]$Serial,[switch]$BuildAndInstall,[switch]$TestTrim,[switch]$Unoptimized)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
$tag = 'KMCMemoryPerf'
$adbExe = (Get-Command adb.exe -CommandType Application -ErrorAction Stop).Source
$devices = @(& $adbExe devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if (-not $Serial) { if ($devices.Count -ne 1) { throw 'Connect exactly one device or supply -Serial.' }; $Serial = $devices[0] }
if ($devices -notcontains $Serial) { throw 'Selected device not online.' }
function Adb([string[]]$Arguments) {
    $output = @(& $adbExe -s $Serial @Arguments 2>&1)
    if ($LASTEXITCODE -ne 0) { throw ('adb failed: ' + ($Arguments -join ' ')) }
    return ($output -join "`n")
}
if ($Serial -match ':|_adb|emulator-') { throw 'Connect a dedicated USB physical phone.' }
if ($Unoptimized -and -not $BuildAndInstall) { throw '-Unoptimized requires -BuildAndInstall.' }
$variant = if ($Unoptimized) { 'plain-debug' } else { 'optimized-or-installed' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss' 
$report = Join-Path $root "tools\memory-results\V57-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$profileStatus="Not requested (installed build)"
$failure = $null
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V57_' + [Guid]::NewGuid().ToString('N')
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


# /proc access varies by OS. Do not substitute zero for a missing sample.
function Read-ProcessTicks {
    try {
        $procIdText = (Adb @('shell','pidof',$package)).Trim()
        if ($procIdText -notmatch '^\d+$') { return $null }
        $stat = Adb @('shell','cat',"/proc/$procIdText/stat")
        $end = $stat.LastIndexOf(')')
        if ($end -lt 0) { return $null }
        $fields = $stat.Substring($end+1).Trim() -split '\s+'
        if ($fields.Count -lt 20) { return $null }
        return [pscustomobject]@{ProcId=$procIdText; Start=$fields[19]; Ticks=([long]$fields[11]+[long]$fields[12])}
    } catch { return $null }
}
$clockTicks=$null
try {
    $hz=(Adb @('shell','getconf','CLK_TCK')).Trim()
    if ($hz -match '^\d+$' -and [int]$hz -gt 0) { $clockTicks=[int]$hz }
}catch{}
function Observe([string]$Phase,[int]$Run,[string]$Marker,[string]$TrimRequest='Not requested') {
    $mem=Adb @('shell','dumpsys','meminfo',$package)
    $pss=[regex]::Match($mem,'TOTAL PSS:\s*(\d+)').Groups[1].Value
    $rss=[regex]::Match($mem,'TOTAL RSS:\s*(\d+)').Groups[1].Value
    $cpuBefore=Read-ProcessTicks
    $watch=[Diagnostics.Stopwatch]::StartNew()
    Start-Sleep -Seconds 5
    $cpuAfter=Read-ProcessTicks; $watch.Stop()
    $tickDelta=$null; $cpuPct=$null
    if($cpuBefore -and $cpuAfter -and $cpuBefore.ProcId -eq $cpuAfter.ProcId -and $cpuBefore.Start -eq $cpuAfter.Start -and $cpuAfter.Ticks -ge $cpuBefore.Ticks){
        $tickDelta=$cpuAfter.Ticks-$cpuBefore.Ticks
        if($clockTicks){$cpuPct=[math]::Round(100*$tickDelta/$clockTicks/$watch.Elapsed.TotalSeconds,2)}
    }
    $logs=Marked $tag $Marker
    $pressures=@([regex]::Matches($logs,'pressure level=\d+ registered=\d+ cpu_ms=\d+ gc_count=-?\d+ gc_ms=-?\d+'))
    $events=@([regex]::Matches($logs,'cache=[a-z_]+ unit=(DECODED_ROWS|BITMAP_KIB) before=(\d+) after=(\d+) elapsed_us=(\d+)'))
    $evictedRows=0; $evictedKiB=0
    foreach($event in $events){
        $diff=[int]$event.Groups[2].Value-[int]$event.Groups[3].Value
        if($event.Groups[1].Value -eq 'DECODED_ROWS'){$evictedRows+=$diff}else{$evictedKiB+=$diff}
    }
    $lastGc=$null; $lastGcMs=$null; $lastProcessCpu=$null
    if($pressures.Count -gt 0){
        $m=[regex]::Match($pressures[-1].Value,'cpu_ms=(\d+) gc_count=(-?\d+) gc_ms=(-?\d+)')
        $lastProcessCpu=[long]$m.Groups[1].Value
        if([long]$m.Groups[2].Value -ge 0){$lastGc=[long]$m.Groups[2].Value}
        if([long]$m.Groups[3].Value -ge 0){$lastGcMs=[long]$m.Groups[3].Value}
    }
    $status=if($evictedRows+$evictedKiB -gt 0){'EVICTION_OBSERVED'}elseif($pressures.Count -gt 0){'CALLBACK_OBSERVED_NO_EVICTION'}else{'NO_PRESSURE_CALLBACK_OBSERVED'}
    Write-Host ("{0} {1}: PSS={2} KiB CPU ticks={3}; pressure={4}; released pages={5}; bitmap cache KiB={6}" -f $Phase,$Run,$pss,$tickDelta,$pressures.Count,$evictedRows,$evictedKiB)
    [pscustomobject]@{Phase=$Phase;Run=$Run;Status=$status;PssKiB=$pss;RssKiB=$rss;CpuTickDelta=$tickDelta;ClockTicksPerSecond=$clockTicks;CpuWindowSeconds=[math]::Round($watch.Elapsed.TotalSeconds,3);CpuPercentOneCore=$cpuPct;PressureCallbacks=$pressures.Count;TrimEvents=$events.Count;EvictedDecodedEntries=$evictedRows;EvictedBitmapKiB=$evictedKiB;TrimFailures=([regex]::Matches($logs,'cache=[a-z_]+ trim_failed')).Count;CumulativeCpuMsAtPressure=$lastProcessCpu;CumulativeGcCountAtPressure=$lastGc;CumulativeGcMsAtPressure=$lastGcMs;TrimRequest=$TrimRequest;Events=((@($pressures|ForEach-Object {$_.Value})+@($events|ForEach-Object {$_.Value})) -join ' | ')}
}
function Open-Directory($Feature){
    if(-not (Open-Feature $Feature.Pattern)){throw ('Home tile unresolved: '+$Feature.Name)}
    if(-not (Select-PhotoTab $Feature)){throw ('Directory tab unresolved: '+$Feature.Name)}
}
try {
    Write-Host 'Dedicated USB test phone only. Online, unlocked, signed in. No active Safety tracking or pending saves.'
    if($BuildAndInstall){
        Push-Location $root
        try{
            $property=if($Unoptimized){'-PkmcStartupBenchmark=false'}else{'-PkmcStartupBenchmark=true'}
            & .\gradlew.bat :app:assembleDebug $property
            if($LASTEXITCODE -ne 0){throw 'Build failed; no installation attempted.'}
            Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'))|Write-Host
            if(-not $Unoptimized){
                try{
                    $profile=Adb @('shell','am','broadcast','--include-stopped-packages','-a','androidx.profileinstaller.action.INSTALL_PROFILE','-n',"$package/androidx.profileinstaller.ProfileInstallReceiver")
                    $profileStatus='Install unconfirmed'
                    if($profile -match 'result=(1|2)(\D|$)'){
                        Adb @('shell','am','force-stop',$package)|Out-Null
                        $compile=Adb @('shell','cmd','package','compile','-m','speed-profile','-f',$package)
                        $profileStatus=if($compile -match 'Success'){'Install and speed-profile compile confirmed'}else{'Install confirmed; compilation unconfirmed'}
                    }
                }catch{$profileStatus='Profile unavailable';Write-Warning $profileStatus}
            }
        }finally{Pop-Location}
    }
    Start-VerifiedHome
    $mark=Mark $tag; $rows+=Observe 'HOME' 1 $mark
    for($i=1;$i -le $Runs;$i++){
        foreach($feature in $features){
            $mark=Mark $tag; Open-Directory $feature; Start-Sleep -Seconds 12
            $rows+=Observe ("VISIT_"+$feature.Key.ToUpperInvariant()) $i $mark
            Go-Home
        }
        # Also exercise institution decoded snapshots; no record creation or edits.
        $mark=Mark $tag
        if(-not (Open-Feature '^(Masjid / Madresa / Trust|મસ્જિદ / મદ્રેસા / ટ્રસ્ટ)$')){throw 'Institutions tile unresolved.'}
        Start-Sleep -Seconds 12; $rows+=Observe 'VISIT_INSTITUTIONS' $i $mark; Go-Home
    }
    # A real lifecycle transition; allow natural UI_HIDDEN callback first.
    $mark=Mark $tag; Adb @('shell','input','keyevent','3')|Out-Null; Start-Sleep -Seconds 5
    $rows+=Observe 'BACKGROUND_NATURAL' 1 $mark
    if($TestTrim){
        # Explicit test only. Newer Android may reject legacy memory pressure levels.
        foreach($level in @('BACKGROUND','COMPLETE')){
            $mark=Mark $tag; $request='Accepted or no error; callback required for confirmation'
            try {
                $reply=Adb @('shell','am','send-trim-memory',$package,$level)
                if($reply -match '(?i)error|exception|failed|not found|unable|unknown'){$request='Unavailable or rejected'}
            }catch{$request='Unavailable or rejected'}
            Start-Sleep -Seconds 3
            $rows+=Observe ("INJECTED_"+$level) 1 $mark $request
        }
    }
    $mark=Mark $tag; Adb @('shell','am','start','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',"$package/.MainActivity")|Out-Null
    Start-Sleep -Seconds 6; $rows+=Observe 'RESUMED' 1 $mark
    $tree=UiTree
    $homeNode=Find-Node $tree '^(Kutch Muslim Community|કચ્છ મુસ્લિમ સમુદાય)$' $false
    if(-not $homeNode){Go-Home}
    foreach($feature in $features){
        $mark=Mark $tag; Open-Directory $feature; Start-Sleep -Seconds 12
        $rows+=Observe ("RECOVERY_"+$feature.Key.ToUpperInvariant()) 1 $mark; Go-Home
    }
}catch{$failure=$_.Exception.Message;Write-Warning $failure}
finally{
    if($rows.Count -gt 0){$rows|Export-Csv -Path (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8}else{'No samples'|Set-Content (Join-Path $report 'results.csv') -Encoding UTF8}
    @('V57 process memory and optional cache pressure benchmark',"Build variant: $variant","Profile: $profileStatus","Failure: $failure",'PSS and RSS are whole-process snapshots; cache entries/KiB removed are not equal to PSS savings. DECODED_ROWS means decoded page entries, not member counts. Bitmap values use existing cache accounting.','CPU uses same-process /proc ticks over idle observation windows; unavailable values are blank. Percent is one-core equivalent and can exceed 100. GC counters are cumulative at pressure callbacks only; not forced or extrapolated.','Injected memory-pressure delivery varies by OS. Unsupported or no callback is inconclusive. Natural background may not emit a callback. No app data, radio settings, permissions, or Firebase modified by the benchmark. No raw logcat, UI trees or personal data retained.','Recovery visits prove navigation only; compare cache/authorization behavior with earlier benchmarks and visually verify records where required.',($rows|Format-Table Phase,Run,Status,PssKiB,CpuTickDelta,CpuPercentOneCore,PressureCallbacks,EvictedDecodedEntries,EvictedBitmapKiB -AutoSize|Out-String))|Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
