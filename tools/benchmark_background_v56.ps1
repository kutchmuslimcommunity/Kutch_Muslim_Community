# Windows PowerShell 5.1+. USB-connected, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,3)][int]$Runs=2,[string]$Serial,[switch]$BuildAndInstall,[switch]$TestOffline,[switch]$Unoptimized)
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
if ($TestOffline -and ($Serial -match ':|_adb|emulator-')) { throw 'Offline test requires USB physical phone.' }
if ($Unoptimized -and -not $BuildAndInstall) { throw '-Unoptimized requires -BuildAndInstall.' }
$variant = if ($Unoptimized) { 'plain-debug' } else { 'optimized-or-installed' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss' 
$report = Join-Path $root "tools\background-results\V56-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$radioChanged=$false
$restored="Not changed"
$profileStatus="Not requested (installed build)"
$failure = $null
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V56_' + [Guid]::NewGuid().ToString('N')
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

function Open-Jobs {
    $f=$features[0]
    if(-not (Open-Feature $f.Pattern)){throw 'Jobs Home tile unresolved.'}
    if(-not (Select-PhotoTab $f)){throw 'Jobs candidate tab unresolved.'}
}
function Observe([string]$Phase,[int]$Run,[string]$Marker) {
    $logs=Marked $tag $Marker
    $events=@([regex]::Matches($logs,'feature=jobs stage=([a-z_]+) elapsed_ms=(\d+)'))
    $counts=@{}
    foreach($e in $events){$stage=$e.Groups[1].Value;$counts[$stage]=1+[int]$counts[$stage]}
    $attempts=[int]$counts['authorization_attempt'];$signed=[int]$counts['signed_attempt'];$inline=[int]$counts['inline_attempt']
    $skipped=[int]$counts['authorization_skipped_offline'];$otherSkipped=[int]$counts['bitmap_transport_skipped_offline']+[int]$counts['inline_skipped_offline']
    $offline=[int]$counts['work_offline'];$ready=[int]$counts['work_ready'];$paused=[int]$counts['work_paused']
    $status=if($Phase -eq 'OFFLINE'){
        if($attempts+$signed+$inline -gt 0){'TRANSPORT_OBSERVED'}elseif($offline -gt 0 -and ($skipped+$otherSkipped) -gt 0){'OFFLINE_WORK_DEFERRED'}else{'NO_WORK_OPPORTUNITY_CONFIRMED'}
    }elseif($Phase -eq 'BACKGROUND'){
        if($paused -gt 0 -and $attempts -eq 0){'PAUSE_OBSERVED_NO_NEW_BATCH'}else{'PAUSE_OR_BATCH_RESULT_INCONCLUSIVE'}
    }elseif($Phase -eq 'RECONNECTED'){
        if($ready -gt 0 -and $attempts -gt 0 -and [int]$counts['authorization_transport_success'] -gt 0){'LIVE_AUTH_RECOVERED'}else{'RECOVERY_UNCONFIRMED'}
    }else{'OBSERVED'}
    $mem=Adb @('shell','dumpsys','meminfo',$package)
    $pss=[regex]::Match($mem,'TOTAL PSS:\s*(\d+)').Groups[1].Value
    Write-Host ("{0} {1}: {2}; auth={3}; offline_skips={4}; ready={5}; offline={6}; paused={7}" -f $Phase,$Run,$status,$attempts,$skipped,$ready,$offline,$paused)
    [pscustomobject]@{Phase=$Phase;Run=$Run;Status=$status;AuthorizationAttempts=$attempts;AuthorizationSuccess=[int]$counts['authorization_transport_success'];AuthorizationFailures=[int]$counts['authorization_transport_failure'];AuthorizationJoins=[int]$counts['authorization_join'];OfflineAuthorizationSkips=$skipped;OtherOfflineSkips=$otherSkipped;SignedAttempts=$signed;InlineAttempts=$inline;WorkReady=$ready;WorkOffline=$offline;WorkPaused=$paused;MemoryHits=[int]$counts['memory_hit'];DiskHits=[int]$counts['disk_hit'];PssKiB=$pss;Events=(($events | ForEach-Object {$_.Value}) -join ' | ')}
}
try {
    Write-Host 'Dedicated USB test device only. Keep unlocked, online, signed in, without active Safety tracking or unsaved/pending saves.'
    if($TestOffline){
        $airBefore=(Adb @('shell','settings','get','global','airplane_mode_on')).Trim()
        $wifiBefore=(Adb @('shell','settings','get','global','wifi_on')).Trim()
        if($airBefore -ne '0' -or $wifiBefore -notin @('0','1')){throw 'Start online, airplane mode OFF and stable Wi-Fi.'}
    }
    if($BuildAndInstall){
        Push-Location $root
        try {
            $property=if($Unoptimized){'-PkmcStartupBenchmark=false'}else{'-PkmcStartupBenchmark=true'}
            & .\gradlew.bat :app:assembleDebug $property
            if($LASTEXITCODE -ne 0){throw 'Build failed; no installation attempted.'}
            Adb @('install','-r',(Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk')) | Write-Host
            if(-not $Unoptimized){
                try {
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
    $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 20; $rows+=Observe 'PRIME' 1 $mark
    # Stay on the same route when going to the Android launcher. No process restart offline.
    $mark=Mark $tag; Adb @('shell','input','keyevent','3')|Out-Null; Start-Sleep -Seconds 12
    $rows+=Observe 'BACKGROUND' 1 $mark
    $mark=Mark $tag; Adb @('shell','am','start','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-n',"$package/.MainActivity")|Out-Null
    Start-Sleep -Seconds 10; $rows+=Observe 'RESUMED' 1 $mark
    $tree=UiTree
    $homeNode=Find-Node $tree '^(Kutch Muslim Community|કચ્છ મુસ્લિમ સમુદાય)$' $false
    if(-not $homeNode){Go-Home}
    if($TestOffline){
        # Age out the existing 90-second warm session naturally, without deleting cached data.
        # An empty directory still yields an inconclusive result rather than a false pass.
        Start-Sleep -Seconds 95
        $radioChanged=$true
        Adb @('shell','cmd','connectivity','airplane-mode','enable')|Out-Null
        Adb @('shell','svc','wifi','disable')|Out-Null
        Start-Sleep -Seconds 5
        if((Adb @('shell','settings','get','global','airplane_mode_on')).Trim() -ne '1' -or (Adb @('shell','settings','get','global','wifi_on')).Trim() -ne '0'){throw 'Offline radio state unconfirmed.'}
        for($i=1;$i -le $Runs;$i++){
            $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 12; $rows+=Observe 'OFFLINE' $i $mark
            if($i -lt $Runs){Go-Home}
        }
        # Restore connectivity while the candidate route remains visible.
        $mark=Mark $tag
        Adb @('shell','cmd','connectivity','airplane-mode','disable')|Out-Null
        Adb @('shell','svc','wifi',$(if($wifiBefore -eq '1'){'enable'}else{'disable'}))|Out-Null
        Start-Sleep -Seconds 25; $rows+=Observe 'RECONNECTED' 1 $mark
        Go-Home
        $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 15; $rows+=Observe 'ONLINE_REVISIT' 1 $mark; Go-Home
    }
}catch{$failure=$_.Exception.Message;Write-Warning $failure}
finally{
    if($radioChanged){
        try{
            Adb @('shell','cmd','connectivity','airplane-mode','disable')|Out-Null
            Adb @('shell','svc','wifi',$(if($wifiBefore -eq '1'){'enable'}else{'disable'}))|Out-Null
            Start-Sleep -Seconds 3
            $airNow=(Adb @('shell','settings','get','global','airplane_mode_on')).Trim();$wifiNow=(Adb @('shell','settings','get','global','wifi_on')).Trim()
            $restored=if($airNow -eq $airBefore -and $wifiNow -eq $wifiBefore){'Airplane and Wi-Fi restored'}else{'Check radio settings manually'}
        }catch{$restored='Restore failed; check airplane mode and Wi-Fi manually'}
        Write-Host $restored
    }
    if($rows.Count -gt 0){$rows | Export-Csv -Path (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8}else{'No samples'|Set-Content (Join-Path $report 'results.csv') -Encoding UTF8}
    @('V56 Jobs photo background work benchmark',"Build variant: $variant","Profile: $profileStatus","Radio restoration: $restored","Failure: $failure",'Offline success requires an observed offline work state, actual deferral evidence, and zero recorded starts. Absence of attempts alone is inconclusive. Recovery requires a ready event, a new batch and transport success; zero rows can make this inconclusive.','Background pause confirms no new Jobs batch in this observation window, not all app background activity, CPU or battery. In-flight Firebase tasks may finish.','PSS is whole-process memory snapshot. No personal data, UI trees or raw logcat retained. Existing leases and mandatory authentication remain unchanged; no cold offline startup tested.',($rows|Format-Table Phase,Run,Status,AuthorizationAttempts,OfflineAuthorizationSkips,AuthorizationSuccess,WorkReady,WorkOffline,WorkPaused,PssKiB -AutoSize|Out-String))|Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
