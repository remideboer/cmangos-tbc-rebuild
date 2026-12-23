# Proves that the evaluation can fail. No game needed: pwsh evaluate-check.ps1
$ErrorActionPreference = 'Stop'
$file = Join-Path ([IO.Path]::GetTempPath()) 'client-e2e-check.lua'
function Verdict([string[]] $lines, [int] $below = 20) {
    $body = ($lines | ForEach-Object { "`t`t`"$_`", -- [1]" }) -join "`r`n"
    [IO.File]::WriteAllText($file, "ClientE2EResult = {`r`n`t[`"run`"] = `"r1`",`r`n`t[`"lines`"] = {`r`n$body`r`n`t},`r`n}")
    & (Join-Path $PSScriptRoot 'evaluate.ps1') -Record $file -RunId 'r1' -UsableBelow $below -Packets 'CMSG_CAST_SPELL'
}
function Expect([string] $want, $got, [string] $name) {
    if ($got.Verdict -ne $want) { $got.Checks | Format-Table | Out-String | Write-Host; throw "$name : expected $want, got $($got.Verdict)" }
}
$good = '0.00|ready|Execute', '1.00|state|health=100;rage=0;lit=0', '9.00|state|health=60;rage=40;lit=0', '10.00|error|You can''t do that yet',
    '40.00|state|health=19;rage=80;lit=1', '41.00|hit|health=19;rage=80;damage=320;after=0', '42.00|state|health=15;rage=20;lit=1',
    '43.00|hit|health=15;rage=20;damage=140;after=0', '44.00|done|hits=2'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'FAIL' (Verdict $good 70) 'wrong expectation'
Expect 'FAIL' (Verdict ($good -replace 'health=60;rage=40;lit=0', 'health=60;rage=40;lit=1')) 'button lit too early'
Expect 'FAIL' (Verdict ($good -replace 'damage=140;after=0', 'damage=140;after=20')) 'rage kept'
Expect 'FAIL' (Verdict ($good -replace 'damage=140', 'damage=320')) 'damage does not scale'
Expect 'FAIL' (Verdict ($good -replace 'hit\|health=19', 'hit|health=60')) 'hit above the limit'
Expect 'INCONCLUSIVE' (Verdict ($good | Where-Object { $_ -notlike '*error*' })) 'nothing refused'
Expect 'FAIL' (Verdict ($good | Where-Object { $_ -notlike '*hit|*' })) 'no damage'
# Only the refusal of the rule counts, not any other red text.
$other = 'Out of range.', 'You are too far away!', 'This system is currently disabled.', 'Not enough rage', 'Your target is dead'
foreach ($message in $other) {
    Expect 'INCONCLUSIVE' (Verdict ($good -replace 'You can''t do that yet', $message)) "refusal by '$message'"
}
$combatLog = '10.00|combat|SPELL_CAST_FAILED You can''t do that yet'
Expect 'PASS' (Verdict ($good -replace '^10\.00\|error.*', $combatLog)) 'refusal in the combat log'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^10\.00\|error.*', '10.00|combat|SPELL_CAST_FAILED Out of range')) 'other failure in the combat log'
# A setup problem says nothing about Execute: never FAIL, and the reason is named.
function ExpectSetup([string] $reason, $got, [string] $name) {
    Expect 'INCONCLUSIVE' $got $name
    if ($got.Setup -notmatch $reason) { throw "$name : reason '$($got.Setup)' does not match '$reason'" }
}
$far = '0.00|ready|Execute', '12.00|state|health=100;rage=0;lit=0', '12.10|error|You are too far away!', '14.00|error|Out of range.', '300.00|done|hits=0'
ExpectSetup 'no damage' (Verdict $far) 'target out of range'
ExpectSetup 'no target' (Verdict ('0.00|ready|Execute', '45.00|done|hits=0')) 'no target at all'
ExpectSetup 'no dummy' (Verdict ('0.00|ready|Execute', '45.00|setup|no dummy in melee range', '45.00|done|hits=0')) 'reason from the observer'
ExpectSetup 'started at 4%' (Verdict (@('0.00|ready|Execute', '1.00|state|health=4;rage=0;lit=0') + $good[2..8])) 'damaged dummy'
$reset = $good[0..4] + '41.50|state|health=100;rage=0;lit=0' + $good[5..8]
ExpectSetup 'full health' (Verdict $reset) 'dummy full again during the fight'
ExpectSetup 'full health' (Verdict ($reset -replace 'damage=140;after=0', 'damage=140;after=20')) 'reset wins from a failed check'
ExpectSetup 'wrong place' (& (Join-Path $PSScriptRoot 'evaluate.ps1') -Record $file -RunId 'r1' -Setup 'wrong place') 'reason from the runner'
Expect 'PASS' (Verdict ($good + '50.00|state|health=100;rage=0;lit=0')) 'full again after the fight is normal'
if ((Verdict $good).Setup) { throw 'good record has a setup problem' }
Remove-Item -LiteralPath $file
'ok'
