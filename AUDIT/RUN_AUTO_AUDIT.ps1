# KMC Family Tree - No-Prompt Physical Device Audit (Windows PowerShell 5.1)
# Read-only app interaction. The only project mutation is normal Gradle build output.
# APK is updated in place with 'adb install -r -t'; no app data is cleared.
# Connectivity is restored in finally, even if an exception is raised.
param(
    [string]$ProjectRoot = 'C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community',
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version 2
$packageName = 'com.kutchmuslim.enterprise'
$reportsRoot = Join-Path $ProjectRoot 'tools\family-tree-audit'
$runId = 'FamilyTreeAuto_' + (Get-Date -Format 'yyyyMMdd-HHmmss')
$reportDir = Join-Path $reportsRoot $runId
New-Item -ItemType Directory -Path $reportDir -Force | Out-Null
$results = New-Object 'System.Collections.Generic.List[object]'
$serial = ''
$adbExe = ''
$screenWidth = 720
$screenHeight = 1600
$wifiBefore = ''
$airplaneBefore = ''
$networkChanged = $false
$treeEntered = $false
$lastState = $null
$script:logFile = Join-Path $reportDir 'RUN_LOG.txt'

function Note([string]$Message) {
    $line = ('[' + (Get-Date -Format 'HH:mm:ss') + '] ' + $Message)
    Write-Host $line
    Add-Content -LiteralPath $script:logFile -Value $line -Encoding UTF8
}
function Result([string]$Name, [string]$Status, [string]$Evidence) {
    $results.Add([pscustomobject]@{Check=$Name;Status=$Status;Evidence=$Evidence})
    Note ($Status + ': ' + $Name + ' - ' + $Evidence)
}
function Quote-Arg([string]$Text) {
    return '"' + $Text.Replace('"','\"') + '"'
}
function Run-Process([string]$Executable, [string]$Arguments, [int]$TimeoutMs = 120000) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $Executable
    $psi.Arguments = $Arguments
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $proc = New-Object System.Diagnostics.Process
    $proc.StartInfo = $psi
    if (-not $proc.Start()) { throw ('Cannot start executable: ' + $Executable) }
    # Concurrent reads prevent subprocess deadlocks for large Gradle/logcat outputs.
    $stdoutTask = $proc.StandardOutput.ReadToEndAsync()
    $stderrTask = $proc.StandardError.ReadToEndAsync()
    if (-not $proc.WaitForExit($TimeoutMs)) {
        try { $proc.Kill() } catch { }
        throw ('Timeout running: ' + $Executable + ' ' + $Arguments)
    }
    $proc.WaitForExit()
    return [pscustomobject]@{Code=$proc.ExitCode;Out=$stdoutTask.Result;Err=$stderrTask.Result}
}
function Adb([string]$Arguments, [int]$TimeoutMs = 90000) {
    if ([string]::IsNullOrWhiteSpace($adbExe)) { throw 'adb.exe not detected' }
    $scoped = if ($serial) { '-s ' + (Quote-Arg $serial) + ' ' + $Arguments } else { $Arguments }
    return Run-Process $adbExe $scoped $TimeoutMs
}
function Adb-OK([string]$Arguments, [int]$TimeoutMs = 90000) {
    $r = Adb $Arguments $TimeoutMs
    if ($r.Code -ne 0) { throw ('ADB failed (' + $r.Code + '): ' + $Arguments + ' | ' + $r.Err + ' ' + $r.Out) }
    return $r
}
function Gradle([string]$Arguments, [string]$LogName) {
    $wrapper = Join-Path $ProjectRoot 'gradlew.bat'
    if (-not (Test-Path -LiteralPath $wrapper)) { throw ('Missing Gradle wrapper: ' + $wrapper) }
    # cmd.exe launches a .bat file correctly, while Run-Process captures both streams.
    $cmdargs = '/d /s /c ""' + $wrapper + '" ' + $Arguments + '"'
    $r = Run-Process 'cmd.exe' $cmdargs 600000
    ($r.Out + "`r`n" + $r.Err) | Set-Content -LiteralPath (Join-Path $reportDir $LogName) -Encoding UTF8
    return $r.Code
}
function Midpoint([string]$Bounds) {
    if ($Bounds -match '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') {
        return @([int](([int]$Matches[1]+[int]$Matches[3])/2),[int](([int]$Matches[2]+[int]$Matches[4])/2))
    }
    return $null
}
function Tap([int]$X, [int]$Y) {
    [void](Adb-OK ('shell input tap ' + $X + ' ' + $Y))
    Start-Sleep -Milliseconds 550
}
function Swipe([int]$X1,[int]$Y1,[int]$X2,[int]$Y2,[int]$Ms=420) {
    [void](Adb-OK ('shell input swipe ' + $X1 + ' ' + $Y1 + ' ' + $X2 + ' ' + $Y2 + ' ' + $Ms))
    Start-Sleep -Milliseconds 600
}
function Capture([string]$Tag) {
    $shot = Join-Path $reportDir ($Tag + '.png')
    $xmlPath = Join-Path $reportDir ($Tag + '.xml')
    $remoteShot = '/sdcard/kmc_ft_auto.png'
    $remoteXml = '/sdcard/kmc_ft_auto.xml'
    [void](Adb-OK ('shell screencap -p ' + $remoteShot))
    [void](Adb-OK ('pull ' + $remoteShot + ' ' + (Quote-Arg $shot)))
    $doc = $null
    try {
        $dump = Adb ('shell uiautomator dump ' + $remoteXml) 45000
        if ($dump.Code -eq 0) {
            $pull = Adb ('pull ' + $remoteXml + ' ' + (Quote-Arg $xmlPath))
            if ($pull.Code -eq 0 -and (Test-Path $xmlPath)) {
                $raw = Get-Content -LiteralPath $xmlPath -Raw -Encoding UTF8
                $doc = New-Object System.Xml.XmlDocument
                $doc.LoadXml($raw)
            }
        }
    } catch { Note ('UI XML unavailable for ' + $Tag + ': ' + $_.Exception.Message) }
    return [pscustomobject]@{Tag=$Tag;Image=$shot;Xml=$doc}
}
function HasText($State,[string]$Regex) {
    if ($null -eq $State -or $null -eq $State.Xml) { return $false }
    foreach ($n in @($State.Xml.SelectNodes('//node'))) {
        if ($n.GetAttribute('text') -match $Regex -or $n.GetAttribute('content-desc') -match $Regex) { return $true }
    }
    return $false
}
function GetTextNode($State,[string]$Regex) {
    if ($null -eq $State -or $null -eq $State.Xml) { return $null }
    foreach ($n in @($State.Xml.SelectNodes('//node'))) {
        if ($n.GetAttribute('text') -match $Regex -or $n.GetAttribute('content-desc') -match $Regex) { return $n }
    }
    return $null
}
function TapLabel($State,[string]$Regex) {
    $node = GetTextNode $State $Regex
    if ($null -eq $node) { return $false }
    $mid = Midpoint ($node.GetAttribute('bounds'))
    if ($null -eq $mid) { return $false }
    Tap $mid[0] $mid[1]
    return $true
}
function IsTree($State) {
    return (HasText $State '^Family Tree$') -and (HasText $State '^Zoom In$') -and (HasText $State '^Auto Arrange$')
}
function IsHome($State) {
    return HasText $State '^(Kutch Muslim Community|Community Statistics|Latest Updates)$'
}
function EnsureTree([string]$Prefix) {
    $s = Capture ($Prefix + '_initial')
    if (IsTree $s) { return $s }
    # Home feature tiles are below the fold; scroll with UI checks between swipes.
    for ($i=0;$i -lt 7;$i++) {
        $s = Capture ($Prefix + '_scroll_' + $i)
        if (IsTree $s) { return $s }
        if (TapLabel $s '^Family Tree$') {
            Start-Sleep -Seconds 2
            $s = Capture ($Prefix + '_entered')
            if (IsTree $s) { return $s }
        }
        Swipe ([int]($screenWidth*0.48)) ([int]($screenHeight*0.82)) ([int]($screenWidth*0.48)) ([int]($screenHeight*0.32)) 380
    }
    return $s
}
function MenuAction([string]$Action,[string]$Prefix) {
    $s = Capture ($Prefix + '_before_menu')
    if (-not (IsTree $s)) { return $false }
    if (-not (TapLabel $s '^Family Tree menu$')) { return $false }
    $menu = Capture ($Prefix + '_menu')
    if (-not (TapLabel $menu ('^' + [regex]::Escape($Action) + '$'))) {
        [void](Adb 'shell input keyevent KEYCODE_BACK')
        return $false
    }
    return $true
}
function ImageDiff($PathA,$PathB) {
    # Canvas-only sampled pixel difference; do not confuse this with full semantic proof.
    try {
        Add-Type -AssemblyName System.Drawing -ErrorAction SilentlyContinue
        $a = [System.Drawing.Bitmap]::new($PathA)
        $b = [System.Drawing.Bitmap]::new($PathB)
        if ($a.Width -ne $b.Width -or $a.Height -ne $b.Height) { return -1.0 }
        $changed=0;$checked=0
        $xstart=[int]($a.Width*0.07);$xend=[int]($a.Width*0.94)
        $ystart=[int]($a.Height*0.18);$yend=[int]($a.Height*0.89)
        for ($y=$ystart;$y -lt $yend;$y+=5) {
            for ($x=$xstart;$x -lt $xend;$x+=5) {
                $ca=$a.GetPixel($x,$y);$cb=$b.GetPixel($x,$y)
                $distance=[math]::Abs([int]$ca.R-[int]$cb.R)+[math]::Abs([int]$ca.G-[int]$cb.G)+[math]::Abs([int]$ca.B-[int]$cb.B)
                if ($distance -gt 80) { $changed++ }
                $checked++
            }
        }
        $a.Dispose();$b.Dispose()
        if ($checked -eq 0) { return -1.0 }
        return [math]::Round((100.0*$changed/$checked),3)
    } catch { Note ('Pixel comparison error: ' + $_.Exception.Message);return -1.0 }
}
function TryStep([string]$Name,[scriptblock]$Action) {
    try { & $Action } catch { Result $Name 'FAIL' $_.Exception.Message }
}
function SnapshotDeviceInfo() {
    foreach ($item in @(
        @('DEVICE_MODEL.txt','shell getprop ro.product.model'),
        @('ANDROID_API.txt','shell getprop ro.build.version.sdk'),
        @('INSTALLED_APP.txt',('shell dumpsys package ' + $packageName)),
        @('SCREEN_SIZE.txt','shell wm size'))) {
        try { $r=Adb $item[1]; $r.Out | Set-Content -LiteralPath (Join-Path $reportDir $item[0]) -Encoding UTF8 } catch { }
    }
}
function CheckFamilySources() {
    $folder = Join-Path $ProjectRoot 'app\src\main\java\com\kutchmuslim\enterprise\features\family'
    $names=@('FamilyTreeUi.kt','FamilyChartLayout.kt','FamilyChartConnections.kt','FamilyTreeDiagram.kt')
    $hashLines = @()
    foreach($n in $names) {
        $path=Join-Path $folder $n
        if (Test-Path $path) { $hashLines += ($n + ' SHA256=' + (Get-FileHash $path -Algorithm SHA256).Hash) }
        else { $hashLines += ($n + ' MISSING') }
    }
    $hashLines | Set-Content -LiteralPath (Join-Path $reportDir 'SOURCE_HASHES.txt') -Encoding UTF8
    $ui=Join-Path $folder 'FamilyTreeUi.kt'
    if (-not (Test-Path $ui)) { Result 'Source fingerprints' 'FAIL' 'FamilyTreeUi.kt absent';return }
    Result 'Source fingerprints' 'PASS' 'Recorded SHA256 hashes; colors/flow still require on-device visual verification'
}
function Finish() {
    $results | Export-Csv -LiteralPath (Join-Path $reportDir 'CHECKS.csv') -NoTypeInformation -Encoding UTF8
    $countPass=@($results | Where-Object Status -eq 'PASS').Count
    $countFail=@($results | Where-Object Status -eq 'FAIL').Count
    $countSkip=@($results | Where-Object Status -eq 'SKIP').Count
    $countObserve=@($results | Where-Object Status -eq 'OBSERVED').Count
    @(
        'KMC FAMILY TREE - AUTOMATED, NO-PROMPT DEVICE AUDIT',
        'PASS: '+$countPass,
        'FAIL: '+$countFail,
        'SKIP: '+$countSkip,
        'OBSERVED (not proven correct): '+$countObserve,
        'No prompts, no screenshot checkpoints counted as successful function tests.',
        'Drawn graph/member identities require a verified fixture for exhaustive correctness.',
        'Screenshots and UI XML may contain real names and personal information.',
        'Physical device was never accessed by ChatGPT directly; audit is executed locally.'
    ) | Set-Content -LiteralPath (Join-Path $reportDir 'SUMMARY.txt') -Encoding UTF8
    $outZip=Join-Path $reportsRoot ($runId+'.zip')
    try {
        Compress-Archive -Path (Join-Path $reportDir '*') -DestinationPath $outZip -Force
        Note ('REPORT ZIP: '+$outZip)
    } catch { Note ('ZIP ERROR: '+$_.Exception.Message) }
}

try {
    Note 'Starting no-prompt Family Tree audit, no manual actions required.'
    if (-not (Test-Path -LiteralPath $ProjectRoot -PathType Container)) { throw 'Project root not found' }
    $cmd=Get-Command 'adb.exe' -ErrorAction SilentlyContinue
    if ($cmd) { $adbExe=$cmd.Source }
    if (-not $adbExe) {
        $candidate=Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
        if (Test-Path -LiteralPath $candidate) { $adbExe=$candidate }
    }
    if (-not $adbExe) { throw 'Android adb.exe not found on PATH or standard Android SDK location' }
    $devices=Adb 'devices -l'
    $actual=@()
    foreach($line in ($devices.Out -split "`r?`n")) {
        if ($line -match '^([^\s]+)\s+device(\s|$)' -and $Matches[1] -notmatch '^emulator-') { $actual+= $Matches[1] }
    }
    if ($actual.Count -ne 1) { throw ('Expected exactly one authorized physical USB device. Found: '+$actual.Count) }
    $serial=$actual[0]
    Result 'Physical device' 'PASS' 'One authorized non-emulator device present (serial withheld)'
    $wm=(Adb-OK 'shell wm size').Out
    if ($wm -match '(\d+)x(\d+)') { $screenWidth=[int]$Matches[1];$screenHeight=[int]$Matches[2] }
    SnapshotDeviceInfo
    CheckFamilySources

    if (-not $SkipBuild) {
        $testExit=Gradle ':app:testDebugUnitTest --tests "com.kutchmuslim.enterprise.features.family.FamilyGraphTest" --tests "com.kutchmuslim.enterprise.features.family.FamilyChartConnectionsTest"' '01_Family_Kotlin_Tests.log'
        if ($testExit -ne 0) { throw ('Family Kotlin tests failed. Exit '+$testExit) }
        Result 'Family Kotlin unit tests' 'PASS' 'Gradle family tests completed with exit 0'
        $buildExit=Gradle ':app:assembleDebug' '02_Android_Build.log'
        if ($buildExit -ne 0) { throw ('APK build failed. Exit '+$buildExit) }
        Result 'APK build' 'PASS' 'Fresh build completed with exit 0'
        $apk=Join-Path $ProjectRoot 'app\build\outputs\apk\debug\app-debug.apk'
        if (-not (Test-Path -LiteralPath $apk)) { throw 'Fresh APK missing from expected output path' }
        (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash | Set-Content (Join-Path $reportDir 'APK_SHA256.txt')
        $install=Adb ('install -r -t ' + (Quote-Arg $apk)) 180000
        ($install.Out + "`n" + $install.Err) | Set-Content (Join-Path $reportDir '03_Install.log')
        if ($install.Code -ne 0 -or $install.Out -notmatch 'Success') { throw ('APK installation was not successful. '+$install.Out+' '+$install.Err) }
        Result 'Physical installation' 'PASS' 'Installed freshly built APK without wiping app data'
        SnapshotDeviceInfo
    } else {
        Result 'APK build and installation' 'SKIP' 'Explicit SkipBuild option; installed version not attested'
    }

    $start=Adb ('shell am force-stop ' + $packageName)
    $start=Adb-OK ('shell am start -n ' + $packageName + '/.MainActivity')
    ($start.Out + "`n" + $start.Err) | Set-Content (Join-Path $reportDir '04_App_Launch.log')
    Start-Sleep -Seconds 2
    $s=EnsureTree '00_Navigation'
    if (-not (IsTree $s)) { throw 'Family Tree did not become visible after automatic home navigation' }
    $treeEntered=$true
    Result 'Family Tree automatic navigation' 'PASS' 'Family Tree title and main toolbar verified in UI hierarchy'
    $baseline=Capture '01_Tree_Baseline'
    Result 'Family Tree screen evidence' 'OBSERVED' 'Tree screenshot and XML captured; connector geometry still needs identity reference'
    
    # Record video only while the actual Family Tree screen is showing.
    TryStep 'Flow animation recording' {
        if (-not (IsTree (Capture '02_Before_Animation'))) { throw 'Family Tree not visible: video not recorded' }
        $video=Adb 'shell screenrecord --time-limit 8 /sdcard/kmc_ft_auto_flow.mp4' 50000
        if ($video.Code -ne 0) { throw ('screenrecord error: '+$video.Err) }
        $pull=Adb ('pull /sdcard/kmc_ft_auto_flow.mp4 ' + (Quote-Arg (Join-Path $reportDir '02_Family_Tree_Flow.mp4'))) 90000
        if ($pull.Code -ne 0) { throw ('video pull failed: '+$pull.Err) }
        Result 'Flow animation recording' 'OBSERVED' '8-second Family Tree video captured; moving markers require video frame analysis'
    }
    TryStep 'Zoom In' {
        $before=Capture '03_Zoom_In_Before'
        if (-not (TapLabel $before '^Zoom In$')) { Result 'Zoom In' 'SKIP' 'Zoom In action unavailable';return }
        $after=Capture '03_Zoom_In_After'
        $change=ImageDiff $before.Image $after.Image
        if ((IsTree $after) -and $change -ge 0.7) { Result 'Zoom In' 'PASS' ('Tree remained visible, canvas pixel change='+$change+'%') }
        elseif (IsTree $after) { Result 'Zoom In' 'OBSERVED' ('Action tapped; pixel change='+$change+'%; no conclusive visual-scale evidence') }
        else { Result 'Zoom In' 'FAIL' 'Family Tree disappeared after action' }
    }
    TryStep 'Zoom Out' {
        $before=Capture '04_Zoom_Out_Before'
        if (-not (TapLabel $before '^Zoom Out$')) { Result 'Zoom Out' 'SKIP' 'Zoom Out action unavailable';return }
        $after=Capture '04_Zoom_Out_After'
        $change=ImageDiff $before.Image $after.Image
        if ((IsTree $after) -and $change -ge 0.7) { Result 'Zoom Out' 'PASS' ('Tree remained visible, canvas pixel change='+$change+'%') }
        elseif (IsTree $after) { Result 'Zoom Out' 'OBSERVED' ('Action tapped; pixel change='+$change+'%; no conclusive scale evidence') }
        else { Result 'Zoom Out' 'FAIL' 'Family Tree disappeared after action' }
    }
    TryStep 'Fit to Screen' {
        if (-not (MenuAction 'Fit to Screen' '05_Fit')) { Result 'Fit to Screen' 'SKIP' 'Menu command unavailable';return }
        $after=Capture '05_Fit_Result'
        if (IsTree $after) { Result 'Fit to Screen' 'OBSERVED' 'Action invoked, Tree present; exact framing not automatically proven' }
        else { Result 'Fit to Screen' 'FAIL' 'Tree not visible after Fit' }
    }
    TryStep 'Auto Arrange' {
        $before=Capture '06_Arrange_Before'
        if (-not (TapLabel $before '^Auto Arrange$')) { Result 'Auto Arrange' 'SKIP' 'Action unavailable';return }
        $after=Capture '06_Arrange_After'
        if (IsTree $after) { Result 'Auto Arrange' 'OBSERVED' 'Action invoked; exact layout/edge correctness needs graph fixture' }
        else { Result 'Auto Arrange' 'FAIL' 'Tree not visible after arrange' }
    }
    TryStep 'Canvas pan' {
        $before=Capture '07_Pan_Before'
        Swipe ([int]($screenWidth*.50)) ([int]($screenHeight*.46)) ([int]($screenWidth*.72)) ([int]($screenHeight*.60)) 550
        $after=Capture '07_Pan_After'
        $change=ImageDiff $before.Image $after.Image
        if ((IsTree $after) -and $change -ge 0.7) { Result 'Canvas pan' 'PASS' ('Canvas changed '+$change+'% after gesture') }
        elseif (IsTree $after) { Result 'Canvas pan' 'OBSERVED' 'Gesture performed, movement not conclusively measurable' }
        else { Result 'Canvas pan' 'FAIL' 'Tree lost after gesture' }
    }
    TryStep 'Pinch zoom' {
        Result 'Pinch zoom' 'SKIP' 'Standard ADB input provides only one pointer; requires instrumented multitouch or device automation driver'
    }
    TryStep 'Drag portrait' {
        Result 'Drag portrait' 'SKIP' 'Portrait hit targets are drawn on Canvas and absent from UI XML; blind swipes would give false results'
    }
    TryStep 'Search by name' {
        if (-not (MenuAction 'Search' '08_Search_Name')) { Result 'Search by name' 'SKIP' 'Search menu command unavailable';return }
        $dialog=Capture '08_Search_Dialog'
        if (-not (HasText $dialog '^Find Family Member$')) { Result 'Search by name' 'FAIL' 'Search dialog was not displayed';return }
        # Select an existing, displayed suggestion. Never invent a private person or ID.
        $candidate=$null
        foreach($node in @($dialog.Xml.SelectNodes('//node'))) {
            $t=$node.GetAttribute('text')
            $b=Midpoint $node.GetAttribute('bounds')
            if ($null -eq $b) { continue }
            if ($t -and ($t -notmatch '^(Find Family Member|Name or Member ID|Close)$') -and
                $b[1] -gt [int]($screenHeight*.31) -and $b[1] -lt [int]($screenHeight*.85) -and
                $node.GetAttribute('class') -match 'TextView') { $candidate=$node;break }
        }
        if ($null -eq $candidate) {
            Result 'Search by name' 'OBSERVED' 'Search dialog opened; no accessible member suggestion was available'
            [void](Adb 'shell input keyevent KEYCODE_BACK')
            return
        }
        $xy=Midpoint $candidate.GetAttribute('bounds')
        Tap $xy[0] $xy[1]
        $after=Capture '08_Search_Selected'
        if (IsTree $after) { Result 'Search by name' 'PASS' 'Existing suggestion selected and returned to graph' }
        else { Result 'Search by name' 'OBSERVED' 'Suggestion selected; resulting graph not confirmed' }
    }
    TryStep 'Profile' {
        $s=Capture '09_Profile_Before'
        if (-not (IsTree $s)) { Result 'Profile' 'SKIP' 'Tree not visible';return }
        if (-not (TapLabel $s '^Profile$')) { Result 'Profile' 'SKIP' 'Profile action unavailable';return }
        $dialog=Capture '09_Profile_After'
        if (HasText $dialog '(Explore Family|Member ID|Family Profile|View Profile|Profile Details)') {
            Result 'Profile' 'PASS' 'Profile detail UI detected after selection'
        } else {
            Result 'Profile' 'OBSERVED' 'Profile button tapped, detail UI not conclusively detected'
        }
        if (HasText $dialog '^Explore Family$') {
            [void](TapLabel $dialog '^Explore Family$')
            $after=Capture '10_Explore_After'
            if (IsTree $after) { Result 'Explore Family' 'PASS' 'Explore Family action returned to graph' }
            else { Result 'Explore Family' 'OBSERVED' 'Explore Family action invoked, graph not confirmed' }
        } else { Result 'Explore Family' 'SKIP' 'Explore Family unavailable for selected member or profile not opened' }
        [void](Adb 'shell input keyevent KEYCODE_BACK')
    }
    TryStep 'Search by valid Member ID' {
        # The live app hides Member IDs in the family graph. Never guess one.
        Result 'Search by valid Member ID' 'SKIP' 'No verified, authorized 8-digit fixture ID is exposed to the audit runner'
    }
    TryStep 'My Family' {
        $s=Capture '11_My_Family_Before'
        if (-not (IsTree $s)) { $s=EnsureTree '11_Reenter' }
        if (-not (MenuAction 'My Family' '11_My_Family')) { Result 'My Family' 'SKIP' 'Menu action unavailable';return }
        $after=Capture '11_My_Family_After'
        if (IsTree $after) { Result 'My Family' 'OBSERVED' 'My Family invoked and graph present; root identity not auto-verifiable' }
        else { Result 'My Family' 'FAIL' 'Graph unavailable after My Family' }
    }
    TryStep 'Refresh' {
        if (-not (MenuAction 'Refresh' '12_Refresh')) { Result 'Refresh' 'SKIP' 'Refresh command unavailable';return }
        Start-Sleep -Seconds 2
        $after=Capture '12_Refresh_After'
        if (IsTree $after) { Result 'Refresh' 'OBSERVED' 'Graph remains visible after refresh; server freshness not proven' }
        else { Result 'Refresh' 'FAIL' 'Family Tree unavailable after refresh' }
    }
    TryStep 'Gujarati display' {
        Result 'Gujarati display' 'SKIP' 'Audit does not silently change the account language setting; current display screenshots captured'
    }
    TryStep 'Home and Back navigation' {
        $before=Capture '13_Home_Before'
        if (-not (TapLabel $before '^Home$')) { Result 'Home and Back navigation' 'SKIP' 'Home button unavailable';return }
        $homeScreen=Capture '13_Home_After'
        if (-not (IsHome $homeScreen)) { Result 'Home and Back navigation' 'FAIL' 'Home screen not detected';return }
        $back=EnsureTree '13_Return_To_Tree'
        if (IsTree $back) { Result 'Home and Back navigation' 'PASS' 'Home navigated and Family Tree reopened automatically' }
        else { Result 'Home and Back navigation' 'OBSERVED' 'Home navigated; return to Tree not confirmed' }
    }
    TryStep 'Offline signed-in cached tree' {
        $start=EnsureTree '14_Before_Offline'
        if (-not (IsTree $start)) { Result 'Offline signed-in cached tree' 'SKIP' 'No graph before offline mode';return }
        $wifiBefore=(Adb-OK 'shell settings get global wifi_on').Out.Trim()
        $airplaneBefore=(Adb-OK 'shell settings get global airplane_mode_on').Out.Trim()
        if ($airplaneBefore -eq '1') { Result 'Offline signed-in cached tree' 'SKIP' 'Device was already in airplane mode';return }
        $networkChanged=$true
        [void](Adb-OK 'shell cmd connectivity airplane-mode enable')
        [void](Adb-OK 'shell svc wifi disable')
        Start-Sleep -Seconds 5
        $air=(Adb-OK 'shell settings get global airplane_mode_on').Out.Trim()
        $wifi=(Adb-OK 'shell settings get global wifi_on').Out.Trim()
        if ($air -ne '1' -or $wifi -ne '0') { throw 'Could not confirm airplane enabled and Wi-Fi disabled' }
        [void](Adb-OK ('shell am force-stop ' + $packageName))
        [void](Adb-OK ('shell am start -n ' + $packageName + '/.MainActivity'))
        Start-Sleep -Seconds 2
        $offline=EnsureTree '14_Offline_Reopen'
        $noSavedGraph = HasText $offline '(No saved Family Tree|Family Tree is unavailable|Family Tree access was denied|Verification required|Connect to use this feature)'
        if ((IsTree $offline) -and -not $noSavedGraph) {
            Result 'Offline signed-in cached tree' 'OBSERVED' 'Family Tree reopened offline without a visible cache/error banner; graph content and member identities require screenshot review'
        } elseif ($noSavedGraph) {
            Result 'Offline signed-in cached tree' 'FAIL' 'Offline reopening shows an authorization, missing snapshot, or unavailable-data warning'
        } else { Result 'Offline signed-in cached tree' 'FAIL' 'Family Tree navigation unavailable in offline mode' }
        $offline=Capture '14_Offline_Tree'
        if ((IsTree $offline) -and -not $noSavedGraph -and (MenuAction 'Refresh' '15_Offline_Refresh')) {
            $refresh=Capture '15_Offline_Refresh_After'
            if (IsTree $refresh) { Result 'Offline refresh' 'OBSERVED' 'Graph remains visible after offline refresh' }
            else { Result 'Offline refresh' 'FAIL' 'Tree UI disappeared after offline refresh' }
        } else { Result 'Offline refresh' 'SKIP' 'Tree or Refresh menu unavailable' }
    }
    
    # Restore before checking online recovery, independently of final cleanup.
    if ($networkChanged) {
        [void](Adb 'shell cmd connectivity airplane-mode disable')
        if ($wifiBefore -eq '1') { [void](Adb 'shell svc wifi enable') }
        else { [void](Adb 'shell svc wifi disable') }
        $networkChanged=$false
        Start-Sleep -Seconds 9
        $s=Capture '16_Online_Restored_Before_Refresh'
        if ((IsTree $s) -and (MenuAction 'Refresh' '16_Online_Restored')) {
            Start-Sleep -Seconds 3
            $after=Capture '16_Online_Restored_After_Refresh'
            if (-not (IsTree $after)) { Result 'Online restoration' 'FAIL' 'Tree unavailable after reconnect' }
            elseif (HasText $after 'Showing a recent Family Tree while connection is unavailable') {
                Result 'Online restoration' 'OBSERVED' 'Stale/offline message persists; online refresh not proven'
            } else { Result 'Online restoration' 'OBSERVED' 'Graph visible after reconnect; server refresh not independently verified' }
        } else { Result 'Online restoration' 'SKIP' 'Could not navigate to refresh after reconnect' }
    }

    $pidresult=Adb ('shell pidof ' + $packageName)
    if ($pidresult.Code -eq 0 -and $pidresult.Out.Trim()) { Result 'App process alive' 'PASS' 'Application process running at end of audit' }
    else { Result 'App process alive' 'FAIL' 'Process absent at audit end' }
    Note 'Audit device interactions completed.'
} catch {
    Result 'Audit blocking failure' 'FAIL' $_.Exception.Message
} finally {
    if ($networkChanged -and $adbExe -and $serial) {
        try {
            if ($airplaneBefore -eq '1') { [void](Adb 'shell cmd connectivity airplane-mode enable') }
            else { [void](Adb 'shell cmd connectivity airplane-mode disable') }
            if ($wifiBefore -eq '1') { [void](Adb 'shell svc wifi enable') }
            else { [void](Adb 'shell svc wifi disable') }
            Note 'Original Wi-Fi/airplane settings restored in finally.'
        } catch { Result 'Connectivity restoration' 'FAIL' $_.Exception.Message }
    }
    if ($adbExe -and $serial) {
        try {
            $log=Adb 'logcat -d -t 900 -v time' 90000
            if ($log.Code -eq 0) {
                $filtered=($log.Out -split "`r?`n") | Where-Object { $_ -match 'FATAL EXCEPTION|AndroidRuntime|FamilyTree|com\.kutchmuslim\.enterprise' }
                $filtered | Select-Object -Last 250 | Set-Content -LiteralPath (Join-Path $reportDir '17_Filtered_Logcat.txt') -Encoding UTF8
                if (@($filtered | Where-Object { $_ -match 'FATAL EXCEPTION' }).Count -gt 0) {
                    Result 'Crash log scan' 'FAIL' 'Fatal exception found in logcat sample'
                } else {
                    Result 'Crash log scan' 'OBSERVED' 'No fatal exception in sampled log; not a full stability test'
                }
            }
        } catch { Note ('Logcat collection failed: '+$_.Exception.Message) }
        try { [void](Adb 'shell rm -f /sdcard/kmc_ft_auto.png /sdcard/kmc_ft_auto.xml /sdcard/kmc_ft_auto_flow.mp4') } catch { }
    }
    Finish
}
