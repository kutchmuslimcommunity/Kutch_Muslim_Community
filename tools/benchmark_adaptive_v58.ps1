# Windows PowerShell 5.1+. USB or wireless ADB, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,3)][int]$Runs=2,[string]$Serial,[switch]$BuildAndInstall,[switch]$TestBatterySaver,[switch]$Unoptimized)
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
if ($TestBatterySaver -and ($Serial -match '^emulator-' -or (Adb @('shell','getprop','ro.kernel.qemu')).Trim() -eq '1' -or (Adb @('shell','getprop','ro.boot.qemu')).Trim() -eq '1')) { throw 'Battery Saver test requires a physical phone; USB or wireless ADB accepted.' }
if ($Unoptimized -and -not $BuildAndInstall) { throw '-Unoptimized requires -BuildAndInstall.' }
$variant = if ($Unoptimized) { 'plain-debug' } else { 'optimized-or-installed' }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss' 
$report = Join-Path $root "tools\adaptive-results\V58-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$saverChanged=$false
$saverBefore=$null
$restored="Not changed"
$profileStatus="Not requested (installed build)"
$failure = $null
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V58_' + [Guid]::NewGuid().ToString('N')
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
    $remote = '/data/local/tmp/kmc_v58_' + [Guid]::NewGuid().ToString('N') + '.xml'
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
function Read-Saver {
    $value = (Adb @('shell','settings','get','global','low_power')).Trim()
    if ($value -in @('0','1')) { return $value }
    return 'unknown'
}
function Observe([string]$Phase,[int]$Run,[string]$Marker) {
    $logs=Marked $tag $Marker
    $events=@([regex]::Matches($logs,'feature=jobs stage=([a-z_]+) elapsed_ms=(\d+)'))
    $counts=@{}
    foreach($e in $events){$stage=$e.Groups[1].Value;$counts[$stage]=1+[int]$counts[$stage]}
    $policies=@($events | Where-Object {$_.Groups[1].Value -like 'prefetch_policy_*'})
    $lastPolicy=if($policies.Count -gt 0){$policies[-1].Groups[1].Value -replace '^prefetch_policy_',''}else{'unobserved'}
    $starts=[int]$counts['prefetch_started'];$defer=[int]$counts['prefetch_deferred_battery_saver']
    $status=if($Phase -like 'SAVER*'){
        if($lastPolicy -eq 'battery_saver' -and $defer -gt 0 -and $starts -eq 0){'BATTERY_SAVER_DEFERRED'}
        elseif($lastPolicy -eq 'battery_saver' -and $starts -eq 0){'POLICY_OBSERVED_NO_WORK_OPPORTUNITY'}
        elseif($lastPolicy -eq 'battery_saver'){'MIXED_TRANSITION_WINDOW'}else{'SAVER_POLICY_UNCONFIRMED'}
    }elseif($Phase -like 'RESTORED*'){
        if($lastPolicy -eq 'allow' -and $starts -gt 0){'OPTIONAL_WORK_RECOVERED'}
        elseif($lastPolicy -eq 'allow'){'ALLOW_OBSERVED_NO_WORK_OPPORTUNITY'}
        elseif($lastPolicy -in @('metered','thermal','unknown')){'OTHER_CONSTRAINT_OBSERVED'}else{'RESTORE_POLICY_UNCONFIRMED'}
    }elseif($lastPolicy -eq 'allow' -and $starts -gt 0){'OPTIONAL_WORK_OBSERVED'}
    elseif($lastPolicy -in @('metered','thermal','unknown','battery_saver')){'CONSTRAINT_OBSERVED'}else{'BASELINE_INCONCLUSIVE'}
    $saverNow=Read-Saver
    $photos=$null
    try {
        $tree=UiTree
        $photos=@($tree.SelectNodes('//node') | Where-Object { $_.GetAttribute('package') -eq $package -and $_.GetAttribute('content-desc') -match $features[0].Photo }).Count
    }catch{Write-Warning 'Photo accessibility observation unavailable.'}
    $mem=Adb @('shell','dumpsys','meminfo',$package)
    $pss=[regex]::Match($mem,'TOTAL PSS:\s*(\d+)').Groups[1].Value
    Write-Host ("{0} {1}: {2}; saver_setting={3}; policy={4}; optional_starts={5}; saver_deferrals={6}" -f $Phase,$Run,$status,$saverNow,$lastPolicy,$starts,$defer)
    [pscustomobject]@{Phase=$Phase;Run=$Run;Status=$status;SaverSetting=$saverNow;Policy=$lastPolicy;PrefetchStarts=$starts;SaverDeferrals=$defer;ThermalDeferrals=[int]$counts['prefetch_deferred_thermal'];MeteredDeferrals=[int]$counts['prefetch_deferred_metered'];UnknownDeferrals=[int]$counts['prefetch_deferred_unknown'];AuthorizationAttempts=[int]$counts['authorization_attempt'];AuthorizationSuccess=[int]$counts['authorization_transport_success'];SignedAttempts=[int]$counts['signed_attempt'];InlineAttempts=[int]$counts['inline_attempt'];MemoryHits=[int]$counts['memory_hit'];DiskHits=[int]$counts['disk_hit'];PhotoAccessibilityCount=$photos;PssKiB=$pss;Events=(($events | ForEach-Object {$_.Value}) -join ' | ')}
}
try {
    Write-Host 'Dedicated physical test device only. Keep unlocked, online, signed in, without active Safety tracking or unsaved/pending saves.'
    if($TestBatterySaver){
        $saverBefore=Read-Saver
        if($saverBefore -ne '0'){throw 'Start with Battery Saver OFF and a readable low_power setting; no power setting changed.'}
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
    for($i=1;$i -le $Runs;$i++){
        $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 20; $rows+=Observe 'BASELINE' $i $mark
        if($i -lt $Runs){Go-Home}
    }
    if($TestBatterySaver){
        # No charger spoofing, thermal override, radio changes, or battery-stat resets.
        $mark=Mark $tag; $saverChanged=$true
        try{Adb @('shell','cmd','power','set-mode','1')|Out-Null}catch{Write-Warning 'Battery Saver command unsupported or blocked; test may be inconclusive.'}
        Start-Sleep -Seconds 12; $rows+=Observe 'SAVER_TRANSITION' 1 $mark
        for($i=1;$i -le $Runs;$i++){
            Go-Home; $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 20; $rows+=Observe 'SAVER_REVISIT' $i $mark
        }
        $mark=Mark $tag
        Adb @('shell','cmd','power','set-mode','0')|Out-Null
        Start-Sleep -Seconds 12; $rows+=Observe 'RESTORED_TRANSITION' 1 $mark
        Go-Home; $mark=Mark $tag; Open-Jobs; Start-Sleep -Seconds 20; $rows+=Observe 'RESTORED_REVISIT' 1 $mark
    }
    Go-Home
}catch{$failure=$_.Exception.Message;Write-Warning $failure}
finally{
    if($saverChanged){
        try{
            Adb @('shell','cmd','power','set-mode',$saverBefore)|Out-Null
            Start-Sleep -Seconds 3
            $restored=if((Read-Saver) -eq $saverBefore){'Original Battery Saver setting restored'}else{'Check Battery Saver manually'}
        }catch{$restored='Restore command failed; check Battery Saver manually'}
        Write-Host $restored
    }
    if($rows.Count -gt 0){$rows | Export-Csv -Path (Join-Path $report 'results.csv') -NoTypeInformation -Encoding UTF8}else{'No samples'|Set-Content (Join-Path $report 'results.csv') -Encoding UTF8}
    @('V58 Jobs optional photo prewarming adaptive policy benchmark',"Build variant: $variant","Profile: $profileStatus","Battery Saver restoration: $restored","Failure: $failure",'Saver pass requires actual app policy, a deferred eligible prewarm, and no prewarm starts in the observation window; a mixed transition is not a pass. Device may refuse Saver while charging. No thermal override, metered-network changes, charger spoofing, battery-stat reset, or energy measurement.','Visible photos and mandatory authorization are separate and may still start network work. Photo accessibility count may undercount merged nodes; it is not rendered-pixel verification. Transport counters are combined visible and optional work. No personal data, UI tree or raw logcat retained.','PSS is a whole-process snapshot. No conclusion about battery savings, device temperature or total app power use is supported.',($rows|Format-Table Phase,Run,Status,SaverSetting,Policy,PrefetchStarts,SaverDeferrals,AuthorizationSuccess,PhotoAccessibilityCount,PssKiB -AutoSize|Out-String))|Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
