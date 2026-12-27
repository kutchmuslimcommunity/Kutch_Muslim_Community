# Windows PowerShell 5.1+. Read-only release audit. Only one dedicated signed-in test device if running fresh integration.
[CmdletBinding()]
param([ValidateRange(1,3)][int]$Runs=2,[ValidateRange(1,10)][int]$StartupRuns=3,
      [string]$Serial,[switch]$BuildAndInstall,[switch]$BuildRelease,[switch]$TestOffline,[switch]$TestTrim,[switch]$TestBatterySaver,[string]$ReuseIntegrationReport)
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$pythonExe=(Get-Command python.exe -CommandType Application -ErrorAction Stop).Source
$psExe=(Get-Command powershell.exe -CommandType Application -ErrorAction Stop).Source
$runId=(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[Guid]::NewGuid().ToString('N').Substring(0,8)
$report=Join-Path $PSScriptRoot "final-results\V60-$runId"
New-Item -ItemType Directory -Path $report -Force | Out-Null
$integrationStatus='NOT_RUN';$releaseStatus='NOT_RUN';$hostStatus='NOT_RUN';$failure=$null
try {
    if($ReuseIntegrationReport){
        if($BuildAndInstall -or $TestOffline -or $TestTrim -or $TestBatterySaver){throw 'Reuse mode cannot be combined with device test flags.'}
        $evidence=(Resolve-Path -LiteralPath $ReuseIntegrationReport).Path
        $integrationStatus='PRIOR_EVIDENCE_ONLY'
    }else{
        $folder=Join-Path $PSScriptRoot 'integration-results'
        $before=@(if(Test-Path $folder){Get-ChildItem $folder -Filter 'V59-*.zip' -File | ForEach-Object {$_.FullName}})
        $argsForChild=@('-NoProfile','-ExecutionPolicy','Bypass','-File',(Join-Path $PSScriptRoot 'benchmark_integration_v59.ps1'),'-Runs',"$Runs",'-StartupRuns',"$StartupRuns")
        if($Serial){$argsForChild+=@('-Serial',$Serial)}
        foreach($flag in @('BuildAndInstall','TestOffline','TestTrim','TestBatterySaver')){if($PSBoundParameters[$flag]){$argsForChild+=('-'+$flag)}}
        & $psExe @argsForChild | Out-Host
        $childExit=$LASTEXITCODE
        $fresh=@(if(Test-Path $folder){Get-ChildItem $folder -Filter 'V59-*.zip' -File | Where-Object {$before -notcontains $_.FullName}})
        if($fresh.Count -eq 1){$evidence=$fresh[0].FullName}else{$evidence=$null}
        $integrationStatus=if($childExit -eq 0 -and $evidence){'COMPLETED_REVIEW_REQUIRED'}else{'FAILED_OR_MISSING_REPORT'}
    }
    if($evidence){Copy-Item -LiteralPath $evidence -Destination (Join-Path $report ([IO.Path]::GetFileName($evidence)))}
    $argsForHost=@((Join-Path $PSScriptRoot 'audit_release_v60.py'),'--out',$report)
    if($evidence){$argsForHost+=@('--integration-report',$evidence)}
    & $pythonExe @argsForHost | Out-Host
    $hostExit=$LASTEXITCODE
    $hostStatus=if($hostExit -eq 0){'CHECKS_PASSED_REVIEW_REQUIRED'}else{'UNRESOLVED_CHECKS_OR_TOOL_FAILURE'}
    if($BuildRelease){
        Push-Location $root
        try {
            & .\gradlew.bat :app:assembleRelease | Out-Host
            $releaseExit=$LASTEXITCODE
            $releaseStatus=if($releaseExit -eq 0){'BUILD_SUCCEEDED_NOT_INSTALLED'}else{'BUILD_FAILED'}
        }finally{Pop-Location}
    }
}catch{$failure=$_.Exception.Message;Write-Warning $failure}
finally{
    @('V60 final audit and evidence collection; this is NOT production certification.',"Integration: $integrationStatus","Host audit: $hostStatus","Release build: $releaseStatus","Failure: $(if($failure){$failure}else{'None'})",'No production deployment, no data clearing or release APK installation. Reuse mode is historical device evidence only. Source checks and prior benchmark completion are not functional/security certification. Review all unresolved checks.')|Set-Content -LiteralPath (Join-Path $report 'SUMMARY.txt') -Encoding UTF8
    Compress-Archive -Path (Join-Path $report '*') -DestinationPath "$report.zip" -Force
    Write-Host "Upload report: $report.zip"
}
if($failure){throw $failure}
if($integrationStatus -eq 'FAILED_OR_MISSING_REPORT' -or $releaseStatus -eq 'BUILD_FAILED' -or $hostStatus -eq 'UNRESOLVED_CHECKS_OR_TOOL_FAILURE'){Write-Warning 'Audit completed with unresolved checks. Do not treat it as certified.';exit 2}
