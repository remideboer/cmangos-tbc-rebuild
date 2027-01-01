# Starts auth in its own window, outside the job of the Claude app; see detached.ps1. It builds nothing.
param([int] $Seconds = 60)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'detached.ps1')
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (Get-NetTCPConnection -State Listen -LocalPort 3724 -ErrorAction SilentlyContinue) { throw 'An auth is running already.' }
$java = (Get-Command java.exe).Source
$tee = 'C:\Program Files\Git\usr\bin\tee.exe'
$auth = "title TBC Auth& `"$java`" -jar tbc-auth\target\tbc-auth-0.1.0-SNAPSHOT.jar conf\local-realmd.conf 2>&1 | `"$tee`" -a logs\auth.log"
[void] (StartDetached "cmd.exe /k $auth" $root)
$end = (Get-Date).AddSeconds($Seconds)
do {
    Start-Sleep 1
    $up = Get-NetTCPConnection -State Listen -LocalPort 3724 -ErrorAction SilentlyContinue | Select-Object -First 1
} until ($up -or (Get-Date) -gt $end)
if (!$up) { throw "Auth was not ready within $Seconds seconds." }
"Auth $($up.OwningProcess) runs."
