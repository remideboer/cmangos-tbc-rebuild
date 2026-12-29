# Runs a test for two clients: tests\<Test>-a.ps1 and tests\<Test>-b.ps1, each with a login, character, steps and judgement of its own.
# Each part is an ordinary run of run-client-test.ps1 with a client folder of its own. See README.md, "Two clients".
param(
    [Parameter(Mandatory)] [string] $Test,
    [string] $Client = '', # default: the lab client beside tbc-server
    [string] $Second = '', # the folder of the first part; default: beside that of the player, with -2 behind the name, and -3 for the other part
    [string] $Out = '', # default: logs\client-e2e
    [switch] $RemoveSecond # only removes the two client folders
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'two-clients.ps1')
# Windows PowerShell does not know $PSScriptRoot yet in the defaults of a script with a mandatory parameter.
if (!$Client) { $Client = Join-Path $PSScriptRoot '..\..\..\WoW-2.4.3-client' }
if (!$Out) { $Out = Join-Path $PSScriptRoot '..\..\logs\client-e2e' }
$Client = (Resolve-Path -LiteralPath $Client).Path.TrimEnd('\')
if (!$Second) { $Second = "$Client-2" }
$Third = if ($Second -match '-2$') { $Second -replace '-2$', '-3' } else { "$Second-3" }
. (Join-Path $PSScriptRoot 'others.ps1')
foreach ($folder in $Second, $Third) { if (@(ClientsIn @(Get-Process wowme, Wow -ErrorAction SilentlyContinue | Select-Object Id, Path) $folder).Count) { throw "A client of an earlier run is still open in $folder. Close it first." } }
if ($RemoveSecond) { foreach ($folder in $Second, $Third) { if (Test-Path -LiteralPath $folder) { RemoveSecondClient $folder } }; return }
$parts = foreach ($role in 'a', 'b') { & (Join-Path $PSScriptRoot "tests\$Test-$role.ps1") }
if ($parts[0].Account -eq $parts[1].Account) { throw 'One login cannot be in the world twice.' }

[void] (New-Item -ItemType Directory -Force -Path $Out); $Out = (Resolve-Path -LiteralPath $Out).Path
$batch = Get-Date -Format 'yyyyMMdd-HHmmss'
$meet = Join-Path $Out "$batch-$Test-meeting"; [void] (New-Item -ItemType Directory -Path $meet)
function Start-Part([string] $role, [string] $folder) {
    $arguments = '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$(Join-Path $PSScriptRoot 'run-client-test.ps1')`"", '-Test', "$Test-$role",
        '-Client', "`"$Client`"", '-Own', "`"$folder`"", '-Out', "`"$Out`"", '-Meet', "`"$meet`"", '-Role', $role
    Start-Process powershell.exe -ArgumentList $arguments -PassThru -WindowStyle Hidden -RedirectStandardOutput (Join-Path $meet "$role-out.txt") -RedirectStandardError (Join-Path $meet "$role-err.txt")
}
# The second one starts when the first is in the world: two login screens at once would take the focus from each other.
$a = Start-Part 'a' $Second; $end = (Get-Date).AddSeconds(240)
while (!(Told $meet 'a' 'world') -and !$a.HasExited -and (Get-Date) -lt $end) { Start-Sleep -Milliseconds 500 }
$running = @($a)
if ((Told $meet 'a' 'world') -and !$a.HasExited) { $running += Start-Part 'b' $Third } else { Tell $meet 'b' 'end' 'the first one did not get into the world' }
$running | ForEach-Object { $_.WaitForExit() }
$results = foreach ($role in 'a', 'b') {
    $file = Get-ChildItem -LiteralPath $Out -Directory -Filter "*-$Test-$role-1*" | Where-Object Name -ge $batch | Sort-Object Name | Select-Object -Last 1 | ForEach-Object { Join-Path $_.FullName 'result.json' }
    if ($file -and (Test-Path -LiteralPath $file)) { ,(Get-Content -LiteralPath $file -Raw | ConvertFrom-Json) } else { ,$null }
}
"Test $Test : $(PairVerdict $results[0] $results[1])"
foreach ($r in $results) { if ($r) { "  $($r.Run) $($r.Verdict) $($r.Setup) $($r.Problem)"; $r.Checks | ForEach-Object { "    $($_.Result) | $($_.Check) | $($_.Seen)" } } }
foreach ($role in 'a', 'b') { $e = Join-Path $meet "$role-err.txt"; if ((Test-Path $e) -and (Get-Item $e).Length) { "  part ${role}: $((Get-Content $e -TotalCount 4) -join ' ')" } }
