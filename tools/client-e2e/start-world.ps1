# Starts the world in its own window, and calls it started only with the path library. Without tbcnav.dll enemies walk in
# a straight line and stop at the first obstacle; the world does not say so. Run it from any folder. It builds nothing.
# It starts outside the job of the Claude app; see detached.ps1.
param([int] $Seconds = 150)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'detached.ps1')
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (Get-NetTCPConnection -State Listen -LocalPort 8085, 18765 -ErrorAction SilentlyContinue) { throw 'A world is running already.' }
$java = (Get-Command java.exe).Source
$log = Join-Path $root 'logs\world.log'
$tee = 'C:\Program Files\Git\usr\bin\tee.exe'
$world = "title TBC World& `"$java`" -Djava.library.path=native\tbc-nav -Xms512m -Xmx4g -XX:HeapBaseMinAddress=32g -jar tbc-world\target\tbc-world-0.1.0-SNAPSHOT.jar conf\local-mangosd.conf 2>&1 | `"$tee`" -a logs\world.log"
$old = if (Test-Path $log) { (Get-Content $log).Count } else { 0 }
[void] (StartDetached "cmd.exe /k $world" $root)
$end = (Get-Date).AddSeconds($Seconds)
do {
    Start-Sleep 3
    $new = @(Get-Content $log -ErrorAction SilentlyContinue | Select-Object -Skip $old)
    $up = $new -match 'characters ready' -and (Get-NetTCPConnection -State Listen -LocalPort 18765 -ErrorAction SilentlyContinue)
} until ($up -or (Get-Date) -gt $end)
$new -match 'Build:|characters ready| ERROR |Exception' | Select-Object -First 20
if (!$up) { throw "The world was not ready within $Seconds seconds." }
$id = (Get-NetTCPConnection -State Listen -LocalPort 8085).OwningProcess | Select-Object -First 1
if (!((Get-Process -Id $id).Modules | Where-Object ModuleName -eq 'tbcnav.dll')) { throw "World $id runs without tbcnav.dll: enemies do not walk around obstacles." }
. (Join-Path $PSScriptRoot 'navigation.ps1')
$unread = @(UnreadBuildings $new)
if ($unread.Count) { throw "World $id could not read: $($unread -join '; '). Enemies see and walk through it." }
"World $id runs with tbcnav.dll."
