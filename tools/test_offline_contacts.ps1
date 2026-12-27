# KMC unattended physical-device offline contact and blood portrait test (Windows PowerShell 5.1+).
# Read-only UI actions; no APK install, source change, sign-in, or Firebase write.
# Use a signed-in, unlocked dedicated USB test phone, no active Safety tracking/saves.
[CmdletBinding()]
param([string]$Serial)
$ErrorActionPreference = 'Stop'
$pkg = 'com.kutchmuslim.enterprise'
$root = 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community'
$report = Join-Path $root ('tools\offline-contact-results\' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + $PID)
New-Item -ItemType Directory -Path $report -Force | Out-Null
$summary = Join-Path $report 'RESULTS.txt'
$remote = '/data/local/tmp/kmc-auto-' + $PID
$local = Join-Path $report '_current.xml'
$networkChanged = $false
$failed = $false
$stage = 'Preflight'
$homeLabels = @('Community Population','સમુદાયની વસ્તી')
$dirLabels = @('Masjid / Madresa / Trust','મસ્જિદ / મદ્રેસા / ટ્રસ્ટ')
$detailLabels = @('Masjid Details','મસ્જિદની વિગતો')
$detailKeys = @('Taluka','તાલુકો','City / Village','શહેર / ગામ','Waqf number','વકફ નંબર','Address','સરનામું','Area','વિસ્તાર')
function Log([string]$message) {
    $message | Add-Content -LiteralPath $summary -Encoding UTF8
    Write-Host $message
}
function Set-Result([string]$key,[string]$value) {
    $results[$key] = $value
    Log "$key : $value"
}
function Invoke-KmcAdb([string[]]$a) {
    $ErrorActionPreference = 'Continue'
    $out = @(& $script:AdbExe -s $Serial @a 2>&1)
    $code = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($code -ne 0) { throw ('ADB failed: ' + ($a -join ' ') + ': ' + ($out -join ' ')) }
    return ($out -join "`n")
}
function Norm([string]$s) { return (($s -replace '\s+',' ').Trim()) }
function Bounds($node) {
    $m = [regex]::Match($node.GetAttribute('bounds'),'\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
    if (!$m.Success) { return $null }
    $x1=[int]$m.Groups[1].Value; $y1=[int]$m.Groups[2].Value; $x2=[int]$m.Groups[3].Value; $y2=[int]$m.Groups[4].Value
    if ($x2 -le $x1 -or $y2 -le $y1) { return $null }
    return [pscustomobject]@{ X=[int](($x1+$x2)/2); Y=[int](($y1+$y2)/2); Left=$x1; Top=$y1; Right=$x2; Bottom=$y2 }
}
function Nodes($ui) { $ui.SelectNodes("//node[@package='$pkg']") }
function Get-Ui {
    for ($i=0;$i -lt 3;$i++) {
        try {
            Invoke-KmcAdb @('shell','rm','-f',"$remote.xml") | Out-Null
            Invoke-KmcAdb @('shell','uiautomator','dump',"$remote.xml") | Out-Null
            Invoke-KmcAdb @('pull',"$remote.xml",$local) | Out-Null
            [xml]$ui = Get-Content -LiteralPath $local -Raw -Encoding UTF8
            if (@(Nodes $ui).Count -eq 0) { throw 'KMC is not the visible window (locked phone, system dialog or different app).' }
            return ,$ui
        } catch {
            if ($i -eq 2) { throw }
            Start-Sleep -Milliseconds 750
        }
    }
}
function Evidence([string]$name,$ui) {
    $ui.Save((Join-Path $report "$name.xml"))
    Invoke-KmcAdb @('shell','screencap','-p',"$remote.png") | Out-Null
    Invoke-KmcAdb @('pull',"$remote.png",(Join-Path $report "$name.png")) | Out-Null
}
function Texts($node) {
    foreach ($n in $node.SelectNodes('descendant-or-self::node')) {
        foreach ($k in @('text','content-desc')) {
            $t = $n.GetAttribute($k)
            if (![string]::IsNullOrWhiteSpace($t)) { $t.Trim() }
        }
    }
}
function Find-Label($ui,[string[]]$labels) {
    foreach ($n in (Nodes $ui)) {
        if (($labels -contains (Norm ($n.GetAttribute('text')))) -or ($labels -contains (Norm ($n.GetAttribute('content-desc'))))) { return $n }
    }
    return $null
}
function Tap($node) {
    $b = Bounds $node
    if ($null -eq $b) { throw 'No safe visible tap bounds.' }
    Invoke-KmcAdb @('shell','input','tap',[string]$b.X,[string]$b.Y) | Out-Null
    Start-Sleep -Milliseconds 650
}
function Swipe([bool]$down) {
    # Swipe only inside the app; sizes are from the real display, not a fixed phone layout.
    $x=[int]($script:width*0.46); $y1=[int]($script:height*0.78); $y2=[int]($script:height*0.32)
    if ($down) { $tmp=$y1; $y1=$y2; $y2=$tmp }
    Invoke-KmcAdb @('shell','input','swipe',[string]$x,[string]$y1,[string]$x,[string]$y2,'450') | Out-Null
    Start-Sleep -Milliseconds 450
}
function Start-Kmc {
    Invoke-KmcAdb @('shell','am','force-stop',$pkg) | Out-Null
    Start-Sleep -Milliseconds 800
    Invoke-KmcAdb @('shell','am','start','-W','-n',"$pkg/.MainActivity") | Out-Null
    Start-Sleep -Seconds 2
}
function Pair-Value($ui,[string[]]$labels,[bool]$numeric) {
    # Require the actual labelled row, never a substring such as "4" anywhere on screen.
    foreach ($label in $labels) {
        foreach ($n in (Nodes $ui)) {
            $t = Norm ($n.GetAttribute('text'))
            if ($t.StartsWith($label+' ',[StringComparison]::OrdinalIgnoreCase)) {
                $v=$t.Substring($label.Length).Trim()
                if ($v -and (!$numeric -or $v -match '^\d+$')) { return $v }
            }
            if ($t -ne $label) { continue }
            $b=Bounds $n
            if (!$b) { continue }
            $candidates=@(foreach ($o in (Nodes $ui)) {
                $v=Norm ($o.GetAttribute('text')); $p=Bounds $o
                if (!$p -or !$v -or ($numeric -and $v -notmatch '^\d+$')) { continue }
                if ($p.Left -ge ($b.Right-5) -and $p.Y -ge ($b.Top-3) -and $p.Y -le ($b.Bottom+3)) {
                    [pscustomobject]@{Value=$v; Delta=[Math]::Abs($p.Y-$b.Y); Left=$p.Left}
                }
            })
            if ($candidates.Count -gt 0) { return ($candidates | Sort-Object Delta,Left | Select-Object -First 1).Value }
        }
    }
    return $null
}
function Find-Population([string]$evidenceName) {
    for ($i=0;$i -lt 18;$i++) {
        $ui=Get-Ui
        $v=Pair-Value $ui $homeLabels $true
        if ($v -and [long]$v -gt 0) { Evidence $evidenceName $ui; return $v }
        if ($i -eq 0 -or $i -eq 5 -or $i -eq 10) { Start-Sleep -Seconds 3 }
        if ($i -lt 3) { Swipe $true } elseif ($i -lt 12) { Swipe $false } else { Swipe $true }
    }
    Evidence ($evidenceName+'_missing') (Get-Ui)
    return $null
}
function Read-OwnerProfile {
    $menu=$null
    for ($i=0;$i -lt 8;$i++) {
        $ui=Get-Ui
        $menu=Find-Label $ui @('⋮')
        if ($menu) { break }
        Start-Sleep -Seconds 1
    }
    if (!$menu) { return $null }
    Tap $menu
    $ui=Get-Ui
    $profile=Find-Label $ui @('👤 Profile','👤 પ્રોફાઇલ','Profile','પ્રોફાઇલ')
    if (!$profile) { return $null }
    Tap $profile
    for ($i=0;$i -lt 12;$i++) {
        $ui=Get-Ui
        if (Find-Label $ui @('My Profile','મારી પ્રોફાઇલ')) {
            foreach ($n in (Nodes $ui)) {
                $t=Norm ($n.GetAttribute('text'))
                if ($t -match '^(Member ID|સભ્ય ID):\s*([0-9]{8})$') { return $Matches[2] }
            }
        }
        Start-Sleep -Seconds 1
    }
    return $null
}
function Open-Directory {
    # The approved Home feature card has the exact bilingual content description.
    for ($i=0;$i -lt 16;$i++) {
        $ui=Get-Ui
        $n=Find-Label $ui $dirLabels
        if ($n) {
            $target=$n
            while ($target -and $target.Name -eq 'node' -and $target.GetAttribute('clickable') -ne 'true') { $target=$target.ParentNode }
            if ($target -and $target.Name -eq 'node' -and $target.GetAttribute('enabled') -eq 'true') {
                Tap $target
                for ($j=0;$j -lt 8;$j++) {
                    $dir=Get-Ui
                    if ((Find-Label $dir $dirLabels) -and (Find-Label $dir @('Institution Statistics','સંસ્થાઓના આંકડા','Masjid','મસ્જિદ'))) { return $true }
                    Start-Sleep -Seconds 1
                }
                return $false
            }
        }
        Swipe $false
    }
    return $false
}
function Row-Candidates($ui) {
    # InstitutionListRow: clickable Surface, actual name, city/taluka, distance.
    foreach ($n in $ui.SelectNodes("//node[@package='$pkg' and @clickable='true' and @enabled='true']")) {
        $b=Bounds $n; if (!$b) { continue }
        $ts=@(Texts $n | Select-Object -Unique)
        if ($ts.Count -eq 0) { continue }
        $all=$ts -join "`n"
        if ($all -notmatch '(?i)\bTaluka\b|તાલુકો|\d\s*(?:km|કિમી)\b') { continue }
        if ($all -match 'Institution Statistics|સંસ્થાઓના આંકડા|Search & Filters|શોધ અને ફિલ્ટર|Total Masjid|કુલ મસ્જિદ|Masjid Details|મસ્જિદની વિગતો') { continue }
        $parts=@($all -split '[\r\n]+' | ForEach-Object { Norm $_ } | Where-Object { $_ })
        $name=$parts[0]
        if ($parts.Count -eq 1 -and $name -match ',') { $name=($name -split ',',2)[0].Trim() }
        if (!$name -or $name -match '^\d|^—$|^Taluka$|^તાલુકો$|^Filters$') { continue }
        if ($name -match '(?i)\bTaluka\b|તાલુકો') { continue }
        [pscustomobject]@{Node=$n; Name=$name; Top=$b.Top}
    }
}
function Find-Tag($ui,[string]$tag) {
    foreach ($n in (Nodes $ui)) {
        $id=$n.GetAttribute('resource-id')
        if ($id -eq $tag -or $id.EndsWith('/'+$tag)) { return $n }
    }
    return $null
}
function Try-SearchRecord([string]$name) {
    # Only send a safe Latin token to Android's input command. For Gujarati or
    # unavailable tags, the caller uses a bounded list scan instead.
    $word=[regex]::Match($name,'[A-Za-z0-9]{4,}')
    if (!$word.Success) { return $false }
    for ($i=0;$i -lt 4;$i++) {
        $ui=Get-Ui
        $filter=Find-Tag $ui 'kmc_inst_filters'
        if ($filter) {
            Tap $filter
            for ($j=0;$j -lt 4;$j++) {
                $ui=Get-Ui
                $query=Find-Tag $ui 'kmc_inst_query'
                if ($query) {
                    Tap $query
                    Invoke-KmcAdb @('shell','input','text',$word.Value) | Out-Null
                    Invoke-KmcAdb @('shell','input','keyevent','KEYCODE_BACK') | Out-Null
                    Start-Sleep -Seconds 2
                    return $true
                }
                Swipe $false
            }
            return $false
        }
        Swipe $false
    }
    return $false
}
function Find-Record([string]$name,[string]$evidenceName) {
    # Online selects a real rendered record. Offline matches that exact name.
    for ($i=0;$i -lt 24;$i++) {
        $ui=Get-Ui
        $rows=@(Row-Candidates $ui | Sort-Object Top)
        if ($name) { $rows=@($rows | Where-Object { (Norm $_.Name) -eq (Norm $name) }) }
        if ($rows.Count -gt 0) { Evidence $evidenceName $ui; return $rows[0] }
        if ($i -lt 3) { Start-Sleep -Seconds 3 } elseif ($i -eq 3 -and $name) { if (Try-SearchRecord $name) { Log 'Using existing directory search to find the reference record.' } } else { Swipe $false }
    }
    Evidence ($evidenceName+'_not_found') (Get-Ui)
    return $null
}
function Read-Details([string]$name,[string]$evidenceName) {
    for ($i=0;$i -lt 12;$i++) {
        $ui=Get-Ui
        $isDetail=Find-Label $ui $detailLabels
        $recordName=Find-Label $ui @($name)
        if ($isDetail -and $recordName) {
            $pairs=[ordered]@{}
            foreach ($key in $detailKeys) {
                $value=Pair-Value $ui @($key) $false
                if ($value -and $value -ne '—' -and $value -ne '-') { $pairs[$key]=$value }
            }
            if ($pairs.Count -gt 0) { Evidence $evidenceName $ui; return ,$pairs }
        }
        Start-Sleep -Seconds 1
    }
    Evidence ($evidenceName+'_missing') (Get-Ui)
    return $null
}
function Offline-Confirmed {
    $a=(Invoke-KmcAdb @('shell','settings','get','global','airplane_mode_on')).Trim()
    $w=(Invoke-KmcAdb @('shell','settings','get','global','wifi_on')).Trim()
    $c=Invoke-KmcAdb @('shell','dumpsys','connectivity')
    return ($a -eq '1' -and $w -eq '0' -and $c -match '(?im)^\s*Active default network:\s*(none|null)\s*$')
}
function Assert-Offline {
    if (!(Offline-Confirmed)) { throw 'Offline state not confirmed; results cannot be certified.' }
}
function Wait-Online {
    for ($i=0;$i -lt 20;$i++) {
        if ((Invoke-KmcAdb @('shell','dumpsys','connectivity')) -match '(?im)^\s*Active default network:\s*\d+\s*$') { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

function Open-Labels([string[]]$labels) {
    for ($i=0;$i -lt 6;$i++) {
        $ui=Get-Ui
        $n=Find-Label $ui $labels
        if ($n) {
            $target=$n
            while ($target -and $target.Name -eq 'node' -and $target.GetAttribute('clickable') -ne 'true') { $target=$target.ParentNode }
            if ($target -and $target.Name -eq 'node' -and $target.GetAttribute('enabled') -eq 'true') { Tap $target; return $true }
        }
        if ($i -gt 1) { Swipe $false } else { Start-Sleep -Seconds 1 }
    }
    return $false
}
function Open-MenuEntry([string[]]$labels) {
    if (!(Open-Labels @('⋮'))) { return $false }
    return (Open-Labels $labels)
}
function Tagged-Values($ui,[string]$tag) {
    foreach ($n in (Nodes $ui)) {
        $id=$n.GetAttribute('resource-id')
        if ($id -eq $tag -or $id.EndsWith('/'+$tag)) {
            $v=Norm ($n.GetAttribute('text'))
            if ($v -and $v -notin @('—','-')) { $v }
        }
    }
}

function Matches-Tag($node,[string]$tag) {
    $id=$node.GetAttribute('resource-id')
    return ($id -eq $tag -or $id.EndsWith('/'+$tag))
}
function Photo-Records($ui,$case) {
    $names=@(Tagged-Values $ui $case.tag)
    $images=@(Nodes $ui | Where-Object { (Matches-Tag $_ $case.photo) -and $null -ne (Bounds $_) })
    if ($case.id -eq 'owner') {
        if ($names.Count -eq 1 -and $images.Count -gt 0) { return $names[0] }
        return
    }
    foreach ($image in $images) {
        $p=$image.ParentNode
        while ($p -and $p.Name -eq 'node') {
            $matches=@(foreach ($node in $p.SelectNodes('descendant-or-self::node')) {
                if (Matches-Tag $node $case.tag) {
                    $v=Norm ($node.GetAttribute('text')); if ($v) { $v }
                }
            })
            if ($matches.Count -eq 1) { $matches[0]; break }
            if ($matches.Count -gt 1) { break }
            $p=$p.ParentNode
        }
    }
}
function Contact-Records($ui,$case) {
    foreach ($node in (Nodes $ui)) {
        if (!(Matches-Tag $node $case.contact) -or $null -eq (Bounds $node)) { continue }
        $number=Norm ($node.GetAttribute('text'))
        if ($number -notmatch '^[6-9][0-9]{9}$') { continue }
        $p=$node.ParentNode
        while ($p -and $p.Name -eq 'node') {
            $names=@(foreach ($n in $p.SelectNodes('descendant-or-self::node')) {
                if (Matches-Tag $n $case.tag) { $v=Norm ($n.GetAttribute('text')); if ($v) { $v } }
            })
            if ($names.Count -eq 1) { $names[0]+'|'+$number; break }
            if ($names.Count -gt 1) { break }
            $p=$p.ParentNode
        }
    }
}
function Read-Portrait($case,[string]$phase,[string[]]$expected=@()) {
    Start-Kmc
    if ($phase -eq 'offline') { Assert-Offline }
    if ($case.menu) { $ok=Open-MenuEntry $case.entry } else { $ok=Open-Labels $case.entry }
    if (!$ok) { Evidence ($phase+'_'+$case.id+'_navigation') (Get-Ui); return @() }
    if ($case.tab -and !(Open-Labels $case.tab)) { Evidence ($phase+'_'+$case.id+'_tab') (Get-Ui); return @() }
    $last=$null
    # Wait for actual decoded image UI nodes, not placeholders or merely nonempty photo URLs.
    for ($i=0;$i -lt 12;$i++) {
        $last=Get-Ui
        if ($case.id -eq 'brides') {
            $records=@(Tagged-Values $last $case.tag)
            $empty=@(Tagged-Values $last 'kmc_offline_matrimonial_empty')
            if ($records.Count -eq 0 -and $empty.Count -gt 0) {
                Evidence ($phase+'_brides_empty') $last
                if ($phase -eq 'offline') { Assert-Offline }
                return 'CONFIRMED_EMPTY_LOADED_PAGE'
            }
        } else {
            $matches=@(if ($case.contact) { Contact-Records $last $case | Select-Object -Unique } else { Photo-Records $last $case | Select-Object -Unique })
            if ($expected.Count -gt 0) { $matches=@($matches | Where-Object { $expected -ccontains $_ }) }
            if ($matches.Count -gt 0) {
                Evidence ($phase+'_'+$case.id+'_rendered') $last
                if ($phase -eq 'offline') { Assert-Offline }
                return $matches
            }
        }
        if ($i -lt 8) { Start-Sleep -Seconds 2 } else { Swipe $false }
    }
    if ($last) { Evidence ($phase+'_'+$case.id+'_no_verified_photo_or_empty') $last }
    if ($phase -eq 'offline') { Assert-Offline }
    return @()
}
$cases=@(
    @{id='candidate_contact';entry=@('Job','નોકરી');tab=@('Looking for Candidates','ઉમેદવારોની શોધમાં');tag='kmc_offline_candidate';contact='kmc_contact_rendered_career'},
    @{id='groom_contact';entry=@('Matrimony','લગ્નસંબંધ');tab=@('Looking for Groom','વરની શોધમાં');tag='kmc_offline_matrimonial';contact='kmc_contact_rendered_matrimonial'},
    @{id='blood_contact';entry=@('Emergency','કટોકટી');tag='kmc_offline_blood';contact='kmc_contact_rendered_blood'},
    @{id='blood_photo';entry=@('Emergency','કટોકટી');tag='kmc_offline_blood';photo='kmc_photo_rendered_blood'}
)
$results=[ordered]@{}
foreach ($case in $cases) { $results[$case.id]='NOT RUN' }
$baseline=@{}
try {
    $adbCommand = Get-Command -Name adb.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1
    $script:AdbExe = $adbCommand.Source
    if (![System.IO.File]::Exists($script:AdbExe)) { throw 'adb.exe is not on PATH.' }
    Log ('ADB executable: '+$script:AdbExe)
    $devices=@(& $script:AdbExe devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
    if ($LASTEXITCODE -ne 0) { throw 'adb devices failed.' }
    if (!$Serial) {
        $physical=@(foreach ($d in $devices) { if ($d -notmatch '^emulator-|:|\._adb' -and ((& $script:AdbExe -s $d shell getprop ro.kernel.qemu) -join '').Trim() -ne '1') { $d } })
        if ($physical.Count -ne 1) { throw 'Connect exactly one authorized physical USB device.' }
        $Serial=$physical[0]
    }
    if ($devices -notcontains $Serial) { throw 'Device not authorized.' }
    if ((Invoke-KmcAdb @('shell','getprop','ro.kernel.qemu')).Trim() -eq '1') { throw 'Physical phone required.' }
    Log ('Model: '+ (Invoke-KmcAdb @('shell','getprop','ro.product.model')).Trim())
    Log ('Android: '+ (Invoke-KmcAdb @('shell','getprop','ro.build.version.release')).Trim())
    if ((Invoke-KmcAdb @('shell','pm','path',$pkg)) -notmatch 'package:') { throw 'KMC is not installed.' }
    $size=Invoke-KmcAdb @('shell','wm','size')
    $m=[regex]::Matches($size,'(\d+)x(\d+)')
    if ($m.Count -eq 0) { throw 'Unable to determine screen dimensions.' }
    $script:width=[int]$m[$m.Count-1].Groups[1].Value; $script:height=[int]$m[$m.Count-1].Groups[2].Value
    if ($width -gt $height) { throw 'Use portrait orientation.' }
    $airplane=(Invoke-KmcAdb @('shell','settings','get','global','airplane_mode_on')).Trim()
    $wifi=(Invoke-KmcAdb @('shell','settings','get','global','wifi_on')).Trim()
    if ($airplane -ne '0' -or $wifi -notin @('0','1') -or !(Wait-Online)) { throw 'Start with the signed-in test device online.' }

    foreach ($case in $cases) {
        $stage=$case.id
        Log ('Online reference: '+$stage)
        try { $baseline[$stage]=@(Read-Portrait $case 'online') }
        catch { $baseline[$stage]=@(); Log ('Online evidence blocker: '+$_.Exception.Message) }
    }
    try {
        $bloodPid=(Invoke-KmcAdb @('shell','pidof',$pkg)).Trim().Split(' ')[0]
        if ($bloodPid -notmatch '^\d+$') { throw 'Blood process not found.' }
        $diagnostics=Invoke-KmcAdb @('logcat','-d','--pid='+$bloodPid,'-t','4000','-v','brief','KMCBloodPhoto:I','KMCPhotoPerf:I','*:S')
        $safe=@($diagnostics -split "`n" | Where-Object { $_ -match 'BLOOD_PHOTO_(?:RESPONSE|RESULT) requested=|BLOOD_PHOTO_(?:CALL_[A-Z_]+|VERSION_MISSING|TIMEOUT|DECODE_OR_TRANSPORT_FAILED)\s*$|feature=blood auth_summary requested=' })
        $safe | Set-Content -LiteralPath (Join-Path $report 'BLOOD_PHOTO_DIAGNOSTICS.txt') -Encoding UTF8
        Log ('Blood photo diagnostic lines: '+$safe.Count)
    } catch { Log 'Blood photo diagnostics unavailable; no authorization conclusion.' }
    Start-Sleep -Seconds 3
    Log 'Disabling network; each offline check force-stops and relaunches the app.' 
    $networkChanged=$true
    Invoke-KmcAdb @('shell','cmd','connectivity','airplane-mode','enable') | Out-Null
    Invoke-KmcAdb @('shell','svc','wifi','disable') | Out-Null
    for ($i=0;$i -lt 20;$i++) { if (Offline-Confirmed) { break }; Start-Sleep -Seconds 1 }
    Assert-Offline
    foreach ($case in $cases) {
        $stage=$case.id
        $expected=@($baseline[$stage])
        try {
            $actual=@(Read-Portrait $case 'offline' $expected)
            Assert-Offline
            if ($expected.Count -eq 0) { Set-Result $stage 'NOT VERIFIED (no online rendered reference captured)'; $failed=$true }
            elseif (@($actual | Where-Object { $expected -ccontains $_ }).Count -gt 0) {
                if ($stage -eq 'brides') { Set-Result $stage 'PASS (same explicit empty loaded page, no wrong-gender reference)' }
                elseif ($case.contact) { Set-Result $stage 'PASS (same visible record name and exact 10-digit mobile after offline force-stop)' }
                else { Set-Result $stage 'PASS (same record with actual bitmap Image node online and after offline force-stop; screenshots retained)' }
            } else { Set-Result $stage 'FAIL (online reference not matched offline)'; $failed=$true }
        } catch { Set-Result $stage 'NOT VERIFIED (navigation/evidence blocker)'; Log $_.Exception.Message; $failed=$true }
        Assert-Offline
    }
} catch {
    $failed=$true
    Log ('BLOCKER at '+$stage+': '+$_.Exception.Message)
    Log ('Script line: '+$_.InvocationInfo.ScriptLineNumber)
    if ($Serial -and $script:AdbExe) { try { Evidence 'error_screen' (Get-Ui) } catch { Log 'Could not capture app UI for this error.' } }
} finally {
    if ($networkChanged) {
        Log 'Restoring original connectivity...'
        try {
            Invoke-KmcAdb @('shell','cmd','connectivity','airplane-mode','disable') | Out-Null
            if ($wifi -eq '1') { Invoke-KmcAdb @('shell','svc','wifi','enable') | Out-Null } else { Invoke-KmcAdb @('shell','svc','wifi','disable') | Out-Null }
            if (!(Wait-Online)) { throw 'No active default network after restore.' }
            if ((Invoke-KmcAdb @('shell','settings','get','global','airplane_mode_on')).Trim() -ne $airplane -or (Invoke-KmcAdb @('shell','settings','get','global','wifi_on')).Trim() -ne $wifi) { throw 'Original settings not restored.' }
            Log 'Connectivity restored.'
            Start-Kmc
        } catch { $failed=$true; Log ('RESTORE BLOCKER: '+$_.Exception.Message); Log 'If needed, manually restore airplane mode off and original Wi-Fi setting.' }
    }
    if ($Serial -and $script:AdbExe) { try { Invoke-KmcAdb @('shell','rm','-f',"$remote.xml","$remote.png") | Out-Null } catch {} }
    if (Test-Path -LiteralPath $local) { Remove-Item -LiteralPath $local -Force }
    Log '===== FINAL RESULTS ====='
    foreach ($key in $results.Keys) { Log ("$key : "+$results[$key]) }
    if (@($results.Values | Where-Object { $_ -notlike 'PASS*' }).Count -gt 0) { $failed=$true }
    if ($failed) { Log 'OVERALL: NOT PASSED' } else { Log 'OVERALL: PASS (sampled contact pairs and blood photo only; not full app)' }
    Log 'Screenshots and UI XML can contain personal information. Review before sharing.'
    try { Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force; Write-Host "REPORT: $report.zip" } catch { Write-Host "Report folder: $report" }
}
if ($failed) { exit 1 }
exit 0
