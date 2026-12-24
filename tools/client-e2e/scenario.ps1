# The row of a test in scenarios.csv, or an error when the check before a round (ClientScenarioTest) does not let it in.
param([Parameter(Mandatory)] [string] $Test)
$ErrorActionPreference = 'Stop'
$row = @(Import-Csv -LiteralPath (Join-Path $PSScriptRoot 'scenarios.csv') -Delimiter ';' | Where-Object test -eq $Test)
if ($row.Count -ne 1) { throw "$Test has no row in scenarios.csv, so nothing checked if its character finds what it needs." }
if ($row[0].round -eq 'no') { throw "$Test may not run: $($row[0].remark)." }
$row[0]
