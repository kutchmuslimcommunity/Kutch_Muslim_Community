# Windows PowerShell 5.1+. USB-connected, dedicated test phone, signed in and unlocked.
# Read-only UI navigation. Never clears app data, signs out, or edits member records.
[CmdletBinding()]
param([ValidateRange(1,5)][int]$Runs = 2, [string]$Serial, [switch]$BuildAndInstall, [switch]$Unoptimized, [ValidateRange(1,12)][int]$ScrollSwipes = 4, [switch]$RepeatScroll)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$package = 'com.kutchmuslim.enterprise'
$tag = 'KMCListPerf'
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
$report = Join-Path $root "tools\scroll-results\V551-$variant-$stamp"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$rows = @()
$searchRows = @()
$profileStatus = 'Not requested (installed build)'
$failure = $null
# Only aggregate cache logs are written; never retain UI hierarchy, screenshots or member information.
function Mark([string]$LogTag) {
    $marker = 'V551_' + [Guid]::NewGuid().ToString('N')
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
    $remote = '/data/local/tmp/kmc_v551_' + [Guid]::NewGuid().ToString('N') + '.xml'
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
    @{Name='Emergency'; Key='blood'; Pattern='^(Emergency|કટોકટી)(\..*)?$'; Tab='^(Blood Donors|રક્તદાતાઓ)$'; Photo='^(Donor photo|રક્તદાતાનો ફોટો)$'},
    @{Name='Institutions'; Key='institutions'; Pattern='^(Masjid / Madresa / Trust|મસ્જિદ / મદ્રેસા / ટ્રસ્ટ)$'; Tab=''}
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
    if (-not $Feature.Tab) { return $true }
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
function Last-Position([string]$Feature,[string]$Marker) {
    $events = [regex]::Matches((Marked $tag $Marker), "feature=$Feature settled index=(\d+) offset=(\d+) items=(\d+)")
    if ($events.Count -eq 0) { return $null }
    $m = $events[$events.Count-1]
    return @{Index=[int]$m.Groups[1].Value; Offset=[int]$m.Groups[2].Value; Items=[int]$m.Groups[3].Value}
}
function Scroll-Visit($Feature,[int]$Run) {
    $marker = Mark $tag
    if (-not (Open-Feature $Feature.Pattern)) { throw ('Could not locate Home tile: ' + $Feature.Name) }
    if (-not (Select-PhotoTab $Feature)) { throw ('Could not locate directory tab: ' + $Feature.Name) }
    Start-Sleep -Seconds 4
    $tree = UiTree
    $region = $null
    foreach ($node in $tree.SelectNodes('//node[@scrollable="true"]')) {
        if ($node.GetAttribute('package') -ne $package) { continue }
        $b = Node-Bounds $node
        if ($b -and ($b.Bottom-$b.Top) -ge 300 -and ($b.Right-$b.Left) -ge 200 -and (-not $region -or $b.Area -gt $region.Area)) { $region = $b }
    }
    if (-not $region) { return [pscustomobject]@{Run=$Run;Feature=$Feature.Key;Status='NO_SCROLL_REGION';Swipes=0;Moved=0;Same=0;Unknown=0;Frames=$null;JankyFrames=$null;JankPercent=$null;MaxLazyItems=$null} }
    $x=[int]($region.Left+($region.Right-$region.Left)*0.5)
    $top=[int]($region.Top+($region.Bottom-$region.Top)*0.25)
    $bottom=[int]($region.Top+($region.Bottom-$region.Top)*0.75)
    $last=Last-Position $Feature.Key $marker
    $maxItems=if ($last) {$last.Items} else {0}
    $moved=0; $same=0; $unknown=0
    Adb @('shell','dumpsys','gfxinfo',$package,'reset') | Out-Null
    for ($n=0;$n -lt $ScrollSwipes;$n++) {
        $gesture=Mark $tag
        if (($n%2) -eq 0) {Adb @('shell','input','swipe',"$x","$bottom","$x","$top",'350') | Out-Null}
        else {Adb @('shell','input','swipe',"$x","$top","$x","$bottom",'350') | Out-Null}
        Start-Sleep -Milliseconds 1200
        $next=Last-Position $Feature.Key $gesture
        if (-not $next -or -not $last) {$unknown++}
        elseif ($next.Items -ne $last.Items) {$unknown++}
        elseif ($next.Index -ne $last.Index -or $next.Offset -ne $last.Offset) {$moved++}
        else {$same++}
        if ($next) {$last=$next; $maxItems=[Math]::Max($maxItems,$next.Items)} else {$last=$null}
    }
    $gfx=Adb @('shell','dumpsys','gfxinfo',$package)
    $frames=[regex]::Match($gfx,'Total frames rendered:\s*(\d+)').Groups[1].Value
    $jank=[regex]::Match($gfx,'Janky frames:\s*(\d+)\s*\(([^)]+)\)')
    $status=if($moved -gt 0){'POSITION_CHANGE_OBSERVED'}elseif($unknown -gt 0){'MOVEMENT_UNCONFIRMED'}else{'NO_POSITION_CHANGE'}
    Write-Host ("{0} {1}: {2}; moved={3}; same={4}; unknown={5}; frames={6}" -f $Run,$Feature.Key,$status,$moved,$same,$unknown,$frames)
    return [pscustomobject]@{Run=$Run;Feature=$Feature.Key;Status=$status;Swipes=$ScrollSwipes;Moved=$moved;Same=$same;Unknown=$unknown;Frames=$frames;JankyFrames=$jank.Groups[1].Value;JankPercent=$jank.Groups[2].Value;MaxLazyItems=$maxItems}
}
function Find-Tagged([xml]$Tree,[string]$Id) {
    $nodes=@($Tree.SelectNodes('//node') | Where-Object {
        $_.GetAttribute('package') -eq $package -and $_.GetAttribute('enabled') -eq 'true' -and
        $_.GetAttribute('resource-id') -eq $Id -and (Node-Bounds $_)
    })
    if($nodes.Count -eq 1){return $nodes[0]}
    return $null
}
function Resolve-Tagged([string]$Id,[string]$ListId,[int]$Attempts=6) {
    for($i=0;$i -lt $Attempts;$i++){
        $tree=UiTree
        $node=Find-Tagged $tree $Id
        if($node){return $node}
        if($i -eq $Attempts-1 -or -not $ListId){Start-Sleep -Milliseconds 350;continue}
        $list=Find-Tagged $tree $ListId
        if(-not $list){Start-Sleep -Milliseconds 400;continue}
        $b=Node-Bounds $list
        if(-not $b -or ($b.Bottom-$b.Top) -lt 200){continue}
        $x=[int](($b.Left+$b.Right)/2);$top=[int]($b.Top+($b.Bottom-$b.Top)*.25);$bottom=[int]($b.Top+($b.Bottom-$b.Top)*.75)
        Adb @('shell','input','swipe',"$x","$bottom","$x","$top",'350') | Out-Null
        Start-Sleep -Milliseconds 400
    }
    return $null
}
function Last-SearchState([string]$Feature,[string]$Marker) {
    $m=[regex]::Matches((Marked $tag $Marker),"feature=$Feature search_state query=(empty|probe_en|other) rows=(\d+) matches=(\d+) lang=(en|gu) age=(none|first|other) other_filters=(true|false)")
    if($m.Count -eq 0){return $null}
    $g=$m[$m.Count-1].Groups
    return @{Query=$g[1].Value;Rows=[int]$g[2].Value;Matches=[int]$g[3].Value;Lang=$g[4].Value;Age=$g[5].Value;Other=$g[6].Value}
}
function Await-SearchState([string]$Feature,[string]$Marker,[string]$Query,[string]$Age='') {
    for($i=0;$i -lt 16;$i++){
        $state=Last-SearchState $Feature $Marker
        if($state -and $state.Query -eq $Query -and (-not $Age -or $state.Age -eq $Age)){return $state}
        Start-Sleep -Milliseconds 250
    }
    return $null
}
function Search-Visit($Feature) {
    $out=[ordered]@{Feature=$Feature.Key;Status='NOT_CONFIRMED';Language='';Samples=0;MaxRows=$null;P50Us=$null;BaselineMatches=$null;ProbeMatches=$null;RestoredMatches=$null;Restored=$false;CountCheck='NOT_CONFIRMED';AgeCheck='NOT_RUN';AgeRestored=$false;AgeMatches=$null}
    if (-not (Open-Feature $Feature.Pattern)) {throw 'Search screen not found.'}
    if (-not (Select-PhotoTab $Feature)) {throw 'Search tab not found.'}
    Start-Sleep -Seconds 3
    $prefix=if($Feature.Key -eq 'matrimonial'){'kmc_mat'}else{'kmc_inst'}
    $listId="${prefix}_list"; $queryId="${prefix}_query"
    $toggle=Resolve-Tagged "${prefix}_filters" $listId
    if(-not $toggle){$out.Status='FILTER_TAG_UNRESOLVED';return [pscustomobject]$out}
    $opening=Mark $tag
    Tap-Node $toggle
    $field=Resolve-Tagged $queryId $listId
    if(-not $field -or $field.GetAttribute('class') -ne 'android.widget.EditText'){$out.Status='EDITABLE_QUERY_TAG_UNRESOLVED';return [pscustomobject]$out}
    $baseline=Await-SearchState $Feature.Key $opening 'empty' 'none'
    if(-not $baseline -or $baseline.Other -ne 'false'){$out.Status='CLEAN_INITIAL_FILTERS_UNCONFIRMED';return [pscustomobject]$out}
    $out.Language=$baseline.Lang;$out.BaselineMatches=$baseline.Matches
    Tap-Node $field
    Start-Sleep -Milliseconds 400
    $focused=Find-Tagged (UiTree) $queryId
    if(-not $focused -or $focused.GetAttribute('focused') -ne 'true'){$out.Status='QUERY_FOCUS_UNCONFIRMED';return [pscustomobject]$out}
    $probe='KMCV551Probe'
    $marker=Mark $tag
    Adb @('shell','input','text',$probe) | Out-Null
    $entered=Await-SearchState $Feature.Key $marker 'probe_en' 'none'
    if(-not $entered){$out.Status='EXACT_PROBE_STATE_UNCONFIRMED';return [pscustomobject]$out}
    $out.ProbeMatches=$entered.Matches
    $events=[regex]::Matches((Marked $tag $marker),"feature=$($Feature.Key) filter rows=(\d+) matches=(\d+) elapsed_us=(\d+)")
    $samples=@($events | ForEach-Object {[long]$_.Groups[3].Value} | Sort-Object)
    $out.Samples=$samples.Count
    if($samples.Count -gt 0){$out.MaxRows=($events | ForEach-Object {[int]$_.Groups[1].Value} | Measure-Object -Maximum).Maximum;$out.P50Us=$samples[[int]([Math]::Ceiling($samples.Count/2.0)-1)]}
    # Erase only the exact verified probe, from the same tagged field. No global Reset.
    $field=Find-Tagged (UiTree) $queryId
    if(-not $field -or $field.GetAttribute('focused') -ne 'true'){$out.Status='QUERY_CLEAR_FOCUS_UNCONFIRMED';return [pscustomobject]$out}
    $clearMark=Mark $tag
    Adb @('shell','input','keyevent','123') | Out-Null
    for($i=0;$i -lt $probe.Length;$i++){Adb @('shell','input','keyevent','67') | Out-Null}
    $restored=Await-SearchState $Feature.Key $clearMark 'empty' 'none'
    if(-not $restored){$out.Status='QUERY_CLEAR_UNCONFIRMED';return [pscustomobject]$out}
    $out.Restored=$true;$out.RestoredMatches=$restored.Matches
    if($baseline.Rows -ne $entered.Rows -or $baseline.Rows -ne $restored.Rows){$out.CountCheck='DATASET_COUNT_CHANGED'}
    elseif($entered.Matches -eq 0 -and $restored.Matches -eq $baseline.Matches){$out.CountCheck='EXPECTED_COUNTS_OBSERVED'}
    else{$out.CountCheck='UNEXPECTED_COUNTS'}
    $out.Status=if($samples.Count -eq 0){'FILTER_TIMING_UNCONFIRMED'}elseif($out.MaxRows -eq 0){'EMPTY_DATASET_ONLY'}else{'FILTER_MEASURED'}
    # Close keyboard only if Android reports it visible, never blindly press Back.
    $ime=Adb @('shell','dumpsys','input_method')
    if($ime -match '(?m)\bmInputShown=true\b|\bmIsInputViewShown=true\b'){Adb @('shell','input','keyevent','4') | Out-Null;Start-Sleep -Milliseconds 400}
    if($Feature.Key -eq 'matrimonial'){
        $age=Resolve-Tagged 'kmc_mat_age' $listId
        if(-not $age){$out.AgeCheck='AGE_TAG_UNRESOLVED';return [pscustomobject]$out}
        Tap-Node $age;Start-Sleep -Milliseconds 400
        $option=Resolve-Tagged 'kmc_mat_age_option_1' '' 4
        if(-not $option){$out.AgeCheck='AGE_OPTION_UNRESOLVED';return [pscustomobject]$out}
        $ageMark=Mark $tag;Tap-Node $option
        $selected=Await-SearchState $Feature.Key $ageMark 'empty' 'first'
        if(-not $selected){$out.AgeCheck='AGE_SELECTION_UNCONFIRMED';return [pscustomobject]$out}
        $out.AgeMatches=$selected.Matches
        $age=Resolve-Tagged 'kmc_mat_age' $listId
        if(-not $age){$out.AgeCheck='AGE_RESTORE_TAG_UNRESOLVED';return [pscustomobject]$out}
        Tap-Node $age;Start-Sleep -Milliseconds 400
        $all=Resolve-Tagged 'kmc_mat_age_option_0' '' 4
        if(-not $all){$out.AgeCheck='AGE_RESTORE_OPTION_UNRESOLVED';return [pscustomobject]$out}
        $ageClear=Mark $tag;Tap-Node $all
        $ageRestored=Await-SearchState $Feature.Key $ageClear 'empty' 'none'
        if(-not $ageRestored){$out.AgeCheck='AGE_RESTORE_UNCONFIRMED';return [pscustomobject]$out}
        $out.AgeRestored=$true
        $out.AgeCheck=if($selected.Rows -ne $restored.Rows -or $ageRestored.Rows -ne $restored.Rows){'DATASET_COUNT_CHANGED'}elseif($selected.Matches -le $restored.Matches -and $ageRestored.Matches -eq $restored.Matches){'EXPECTED_COUNTS_OBSERVED'}else{'UNEXPECTED_COUNTS'}
    }
    return [pscustomobject]$out
}
try {
    Write-Host 'Dedicated USB test device, online, unlocked and signed in. No active Safety tracking, unsaved forms or pending saves.'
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
                        Adb @('shell','am','force-stop',$package) | Out-Null
                        $compile=Adb @('shell','cmd','package','compile','-m','speed-profile','-f',$package)
                        $profileStatus=if($compile -match 'Success'){'Install and speed-profile compile confirmed'}else{'Install confirmed; compilation unconfirmed'}
                    }
                } catch {$profileStatus='Profile unavailable';Write-Warning $profileStatus}
            }
        } finally {Pop-Location}
    }
    Start-VerifiedHome
    if($RepeatScroll){for($i=1;$i -le $Runs;$i++){foreach($f in $features){$rows+=Scroll-Visit $f $i;Go-Home}}}
    for($run=1;$run -le $Runs;$run++){
        foreach($f in ($features | Where-Object {$_.Key -in @('matrimonial','institutions')})){
            $result=Search-Visit $f
            $result | Add-Member -NotePropertyName Run -NotePropertyValue $run
            $searchRows+=$result
            Write-Host ("Run {0} {1}: {2}; counts={3}; age={4}" -f $run,$f.Key,$result.Status,$result.CountCheck,$result.AgeCheck)
            # Clear transient UI by normal process restart; never clear data or change account.
            Start-VerifiedHome
        }
    }
} catch {$failure=$_.Exception.Message;Write-Warning $failure}
finally {
    if($rows.Count -gt 0){$rows | Export-Csv -Path (Join-Path $report 'scroll-results.csv') -NoTypeInformation -Encoding UTF8}
    if($searchRows.Count -gt 0){$searchRows | Export-Csv -Path (Join-Path $report 'search-results.csv') -NoTypeInformation -Encoding UTF8}
    @('V55.1 search and list verification',"Build variant: $variant","Profile: $profileStatus","Failure: $failure",'Scroll movement requires settled index or offset changes with unchanged lazy item count; headers can scroll, and this is not proof of large directory row movement. Unknown is not a pass. MaxLazyItems includes headers and footers. gfxinfo is reset per gesture session but includes idle/background rendering.','Search timings measure local filter calculation, not keystroke-to-pixel latency; samples can include concurrent loaded-data changes. An empty dataset is not proof of search scalability. Only aggregate values saved. ASCII probe on the active UI language; Gujarati text input is not attempted through ADB. Count agreement is not record identity proof. Age filter selects and restores the first fixed band. No new records created, no app data cleared, no network settings changed.',($rows | Format-Table -AutoSize | Out-String),($searchRows | Format-Table -AutoSize | Out-String)) | Set-Content (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
