# Windows PowerShell 5.1+. Dedicated signed-in test phone, unlocked and online.
# Runs existing bounded, read-only benchmarks in separate processes and builds only in the first stage.
[CmdletBinding()]
param([ValidateRange(1,3)][int]$Runs=2,[ValidateRange(1,10)][int]$StartupRuns=3,
      [string]$Serial,[switch]$BuildAndInstall,[switch]$TestOffline,[switch]$TestTrim,[switch]$TestBatterySaver)
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$adbExe=(Get-Command adb.exe -CommandType Application -ErrorAction Stop).Source
$psExe=(Get-Command powershell.exe -CommandType Application -ErrorAction Stop).Source
$devices=@(& $adbExe devices | ForEach-Object {if($_ -match '^([^\s]+)\s+device\s*$'){$Matches[1]}})
if(-not $Serial){if($devices.Count -ne 1){throw 'Connect exactly one authorized device or use -Serial.'};$Serial=$devices[0]}
if($devices -notcontains $Serial){throw 'Selected device is not online.'}
if($TestOffline -and ($Serial -match ':|_adb|emulator-')){throw 'Offline radio tests require a physical USB-connected device; omit -TestOffline for wireless ADB.'}
function Read-Setting([string]$Key){
    $result=@(& $adbExe -s $Serial shell settings get global $Key)
    if($LASTEXITCODE -ne 0){throw 'Unable to verify device setting.'}
    return ($result -join "`n").Trim()
}
function Get-ReportFiles([string]$Folder,[string]$Prefix){
    if(Test-Path -LiteralPath $Folder){Get-ChildItem -LiteralPath $Folder -File -Filter "$Prefix-*.zip"}
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Read-ReportSummary([string]$ZipPath){
    $archive=[IO.Compression.ZipFile]::OpenRead($ZipPath)
    try{
        $entry=$archive.GetEntry('SUMMARY.txt')
        if(-not $entry){throw 'Child report does not contain SUMMARY.txt.'}
        $reader=[IO.StreamReader]::new($entry.Open())
        try{return $reader.ReadToEnd()}finally{$reader.Dispose()}
    }finally{$archive.Dispose()}
}
$runId=(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[Guid]::NewGuid().ToString('N').Substring(0,8)
$report=Join-Path $PSScriptRoot "integration-results\V59-$runId"
New-Item -ItemType Directory -Path $report -Force|Out-Null
$stages=@(
    @{Name='StartupNavigation'; Script='benchmark_navigation_v541.ps1'; Folder='navigation-results'; Prefix='V541'; Extra=@('-StartupRuns',"$StartupRuns")},
    @{Name='PhotoCache'; Script='benchmark_photos_v511.ps1'; Folder='photo-results'; Prefix='V511'; Extra=@('-ScrollSwipes','0')},
    @{Name='DirectoryNetworkOffline'; Script='benchmark_network_v531.ps1'; Folder='offline-results'; Prefix='V531'; Extra=@()},
    @{Name='ListScrollSearch'; Script='benchmark_search_v551.ps1'; Folder='scroll-results'; Prefix='V551'; Extra=@('-RepeatScroll','-ScrollSwipes','4')},
    @{Name='BackgroundRecovery'; Script='benchmark_background_v56.ps1'; Folder='background-results'; Prefix='V56'; Extra=@()},
    @{Name='MemoryCpu'; Script='benchmark_memory_v57.ps1'; Folder='memory-results'; Prefix='V57'; Extra=@()},
    @{Name='AdaptivePrefetch'; Script='benchmark_adaptive_v58.ps1'; Folder='adaptive-results'; Prefix='V58'; Extra=@()}
)
$rows=@();$failure=$null
try{
    Write-Host 'Dedicated physical test phone only. Keep signed in, unlocked, online, with no active Safety tracking, pending saves or unsaved work.'
    # Read original settings before any child can alter them. The children perform their own finally restoration.
    $airBefore=Read-Setting 'airplane_mode_on';$wifiBefore=Read-Setting 'wifi_on';$saverBefore=Read-Setting 'low_power'
    if($TestOffline -and ($airBefore -ne '0' -or $wifiBefore -notin @('0','1'))){throw 'Start with airplane mode off and readable Wi-Fi setting.'}
    if($TestBatterySaver -and $saverBefore -ne '0'){throw 'Start with Battery Saver off and readable low_power setting.'}
    foreach($stage in $stages){
        $stagePath=Join-Path $PSScriptRoot $stage.Script
        $folder=Join-Path $PSScriptRoot $stage.Folder
        if(-not(Test-Path -LiteralPath $stagePath)){throw ('Missing benchmark: '+$stage.Script)}
        $before=@(Get-ReportFiles $folder $stage.Prefix | ForEach-Object {$_.FullName})
        $arguments=@('-NoProfile','-ExecutionPolicy','Bypass','-File',$stagePath,'-Serial',$Serial,'-Runs',"$Runs")+@($stage.Extra)
        if($stage.Name -eq 'StartupNavigation' -and $BuildAndInstall){$arguments+=@('-BuildAndInstall')}
        if($TestOffline -and $stage.Name -in @('DirectoryNetworkOffline','BackgroundRecovery')){$arguments+=@('-TestOffline')}
        if($TestTrim -and $stage.Name -eq 'MemoryCpu'){$arguments+=@('-TestTrim')}
        if($TestBatterySaver -and $stage.Name -eq 'AdaptivePrefetch'){$arguments+=@('-TestBatterySaver')}
        Write-Host "=== V59 $($stage.Name) ==="
        $timer=[Diagnostics.Stopwatch]::StartNew()
        & $psExe @arguments | Out-Host
        $exitCode=$LASTEXITCODE
        $timer.Stop()
        $fresh=@(Get-ReportFiles $folder $stage.Prefix | Where-Object {$before -notcontains $_.FullName})
        $status='COMPLETED_REVIEW_REQUIRED';$archiveName='';$summary='';$settingsOk=$true
        if($fresh.Count -eq 1){
            $archiveName=$fresh[0].Name
            Copy-Item -LiteralPath $fresh[0].FullName -Destination (Join-Path $report $archiveName)
            try{$summary=Read-ReportSummary $fresh[0].FullName}catch{$status='REPORT_INVALID'}
        }else{$status='REPORT_MISSING_OR_AMBIGUOUS'}
        if($exitCode -ne 0){$status='CHILD_FAILED'}
        if($summary -match '(?m)^Failure:[ \t]*(?!None\s*$)\S'){$status='CHILD_REPORTED_FAILURE'}
        if($TestOffline -and $stage.Name -in @('DirectoryNetworkOffline','BackgroundRecovery')){
            try{$settingsOk=((Read-Setting 'airplane_mode_on') -eq $airBefore -and (Read-Setting 'wifi_on') -eq $wifiBefore)}catch{$settingsOk=$false}
        }
        if($TestBatterySaver -and $stage.Name -eq 'AdaptivePrefetch'){
            try{$settingsOk=((Read-Setting 'low_power') -eq $saverBefore)}catch{$settingsOk=$false}
        }
        if(-not $settingsOk){$status='SETTINGS_RESTORATION_UNCONFIRMED'}
        $rows+=[pscustomobject]@{Stage=$stage.Name;Status=$status;ExitCode=$exitCode;Seconds=[math]::Round($timer.Elapsed.TotalSeconds,1);Archive=$archiveName;SettingsRestored=$settingsOk}
        if($status -ne 'COMPLETED_REVIEW_REQUIRED'){throw ("Stopped at $($stage.Name): $status. Check the saved report and device settings before rerunning.")}
    }
}catch{$failure=$_.Exception.Message;Write-Warning $failure}
finally{
    foreach($stage in $stages){if($stage.Name -notin @($rows|ForEach-Object {$_.Stage})){$rows+=[pscustomobject]@{Stage=$stage.Name;Status='NOT_RUN';ExitCode='';Seconds='';Archive='';SettingsRestored=''}}}
    $rows|Export-Csv -LiteralPath (Join-Path $report 'stage-results.csv') -NoTypeInformation -Encoding UTF8
    @('V59 integrated read-only benchmark; no aggregate pass implied by a successful script exit.',"Build requested: $BuildAndInstall","Offline test requested: $TestOffline","Memory pressure requested: $TestTrim","Battery Saver requested: $TestBatterySaver", "Failure: $(if($failure){$failure}else{'None'})",'Each child ZIP contains its original metrics and limitations. COMPLETED_REVIEW_REQUIRED means execution completed, not that every individual check passed. No live deliberate overlap instrumentation repeated; prior V53.1 evidence must be evaluated separately. No production deployment, writes, data clearing, permissions changes, thermal spoofing or energy claim. Check original device settings manually if the host or USB disconnects.',($rows|Format-Table -AutoSize|Out-String))|Set-Content -LiteralPath (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
