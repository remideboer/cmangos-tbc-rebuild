# Proves that every evaluation can fail, and that a setup problem is never a failure. No game needed: evaluate-check.ps1
$ErrorActionPreference = 'Stop'
$file = Join-Path ([IO.Path]::GetTempPath()) "client-e2e-check-$PID.lua"
$cases = 0
$test = '2.1'
function Verdict([string[]] $lines, [int] $below = 20) {
    $body = ($lines | ForEach-Object { "`t`t`"$_`", -- [1]" }) -join "`r`n"
    [IO.File]::WriteAllText($file, "ClientE2EResult = {`r`n`t[`"run`"] = `"r1`",`r`n`t[`"lines`"] = {`r`n$body`r`n`t},`r`n}")
    & (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $test -Record $file -RunId 'r1' -UsableBelow $below -Packets 'CMSG_CAST_SPELL'
}
function Expect([string] $want, $got, [string] $name) {
    $script:cases++
    if ($got.Verdict -ne $want) { "$($got.Setup)", ($got.Checks | Format-Table | Out-String) | Write-Host; throw "$test $name : expected $want, got $($got.Verdict)" }
}
# A failure must come from the check that the case is about.
function ExpectFail([string] $check, $got, [string] $name) {
    Expect 'FAIL' $got $name
    if (!@($got.Checks | Where-Object { $_.Result -eq 'fail' -and $_.Check -match $check }).Count) {
        $got.Checks | Format-Table | Out-String | Write-Host; throw "$test $name : no failed check like '$check'"
    }
}
# A setup problem says nothing about the ability: never FAIL, and the reason is named.
function ExpectSetup([string] $reason, $got, [string] $name) {
    Expect 'INCONCLUSIVE' $got $name
    if ($got.Setup -notmatch $reason) { throw "$test $name : reason '$($got.Setup)' does not match '$reason'" }
}
function Without([string[]] $lines, [string] $like) { @($lines | Where-Object { $_ -notlike $like }) }

# --- 2.1 Execute
$good = '0.00|ready|Execute', '1.00|state|health=100;rage=0;lit=0', '9.00|state|health=60;rage=40;lit=0', '10.00|error|You can''t do that yet',
    '40.00|state|health=19;rage=80;lit=1', '41.00|hit|health=19;rage=80;damage=320;after=0;crit=0', '42.00|state|health=15;rage=20;lit=1',
    '43.00|hit|health=15;rage=20;damage=140;after=0;crit=0', '44.00|done|hits=2'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Button lit below' (Verdict $good 70) 'wrong expectation'
ExpectFail 'Button dark' (Verdict ($good -replace 'health=60;rage=40;lit=0', 'health=60;rage=40;lit=1')) 'button lit too early'
ExpectFail 'Rage is 0' (Verdict ($good -replace 'damage=140;after=0', 'damage=140;after=20')) 'rage kept'
ExpectFail 'More rage' (Verdict ($good -replace 'damage=140', 'damage=320')) 'damage does not scale'
ExpectFail 'refused above' (Verdict ($good -replace 'hit\|health=19', 'hit|health=60')) 'hit above the limit'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*error*')) 'nothing refused'
ExpectFail 'does damage' (Verdict (Without $good '*hit|*')) 'no damage'
# A critical hit counts for half: 200 critical at low rage is an ordinary 100, and 320 critical at high rage only 160.
Expect 'PASS' (Verdict ($good -replace 'damage=140;after=0;crit=0', 'damage=330;after=0;crit=1')) 'critical hit at low rage'
ExpectFail 'More rage' (Verdict ($good -replace 'damage=320;after=0;crit=0', 'damage=270;after=0;crit=1')) 'only the critical hit was bigger'
Expect 'PASS' (Verdict ($good -replace ';crit=0', '')) 'record from before the critical flag'
# Only the refusal of the rule counts, not any other red text.
$other = 'Out of range.', 'You are too far away!', 'This system is currently disabled.', 'Not enough rage', 'Your target is dead'
foreach ($message in $other) {
    Expect 'INCONCLUSIVE' (Verdict ($good -replace 'You can''t do that yet', $message)) "refusal by '$message'"
}
$combatLog = '10.00|combat|SPELL_CAST_FAILED You can''t do that yet'
Expect 'PASS' (Verdict ($good -replace '^10\.00\|error.*', $combatLog)) 'refusal in the combat log'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^10\.00\|error.*', '10.00|combat|SPELL_CAST_FAILED Out of range')) 'other failure in the combat log'
$far = '0.00|ready|Execute', '12.00|state|health=100;rage=0;lit=0', '12.10|error|You are too far away!', '14.00|error|Out of range.', '300.00|done|hits=0'
ExpectSetup 'no damage' (Verdict $far) 'target out of range'
ExpectSetup 'no target' (Verdict ('0.00|ready|Execute', '45.00|done|hits=0')) 'no target at all'
ExpectSetup 'no dummy' (Verdict ('0.00|ready|Execute', '45.00|setup|no dummy in melee range', '45.00|done|hits=0')) 'reason from the observer'
ExpectSetup 'started at 4%' (Verdict (@('0.00|ready|Execute', '1.00|state|health=4;rage=0;lit=0') + $good[2..8])) 'damaged dummy'
$reset = $good[0..4] + '41.50|state|health=100;rage=0;lit=0' + $good[5..8]
ExpectSetup 'full health' (Verdict $reset) 'dummy full again during the fight'
ExpectSetup 'full health' (Verdict ($reset -replace 'damage=140;after=0', 'damage=140;after=20')) 'reset wins from a failed check'
# Rank 7 at full rage kills a dummy that has 20% left, and a dummy that should have died is whole at once.
$lethal = $good[0..4] + '41.00|state|health=100;rage=0;lit=0' + '41.20|hit|health=19;rage=100;damage=2710;after=0;crit=0' +
    '80.00|state|health=18;rage=20;lit=1' + '81.00|hit|health=18;rage=20;damage=1030;after=0;crit=0' + '81.00|done|hits=2'
Expect 'PASS' (Verdict $lethal) 'whole again after a lethal Execute'
ExpectSetup 'full health' (Verdict ($lethal -replace 'damage=2710', 'damage=1200')) 'whole again after a blow that was not lethal'
ExpectSetup 'full health' (Verdict ($lethal -replace '41.00.state', '48.00|state')) 'whole again long after the lethal blow'
ExpectFail 'More rage' (Verdict ($lethal -replace 'damage=1030', 'damage=2710')) 'rank 7 does not scale'
ExpectSetup 'wrong place' (& (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $test -Record $file -RunId 'r1' -Setup 'wrong place') 'reason from the runner'
Expect 'PASS' (Verdict ($good + '50.00|state|health=100;rage=0;lit=0')) 'full again after the fight is normal'
if ((Verdict $good).Setup) { throw 'good record has a setup problem' }

# --- 2.4 Charge. The map of Dustwallow Marsh is 5250 by 3500 yards, so 0.004 of the height is 14 yards.
$test = '2.4'
$good = '0.00|ready|Execute', '0.05|position|x=500000;y=500000', '0.05|melee|near=0', '1.00|target|health=100', '1.00|met|select', '1.00|step|charge',
    '3.00|cast|succeeded;spell=Charge', '3.10|position|x=500000;y=499200', '3.20|position|x=500000;y=498400', '3.30|position|x=500000;y=497600',
    '3.40|position|x=500000;y=496800', '3.50|position|x=500000;y=496000', '3.50|melee|near=1',
    '3.60|log|SWING_DAMAGE;spell=Attack;by=Execute;to=Theramore Combat Dummy;amount=700;crit=0', '3.60|enemy|health=93;dead=0', '3.60|met|charge', '3.60|step|lethal',
    '60.00|log|SWING_DAMAGE;spell=Attack;by=Execute;to=Theramore Combat Dummy;amount=700;crit=0', '60.00|enemy|health=5;dead=0',
    '63.80|log|SWING_DAMAGE;spell=Attack;by=Execute;to=Theramore Combat Dummy;amount=700;crit=0', '63.90|enemy|health=1;dead=0', '64.00|enemy|health=100;dead=0',
    '64.00|met|lethal', '64.00|step|hurt', '66.00|log|SWING_DAMAGE;spell=Attack;by=Execute;to=Theramore Combat Dummy;amount=700;crit=0',
    '66.05|enemy|health=93;dead=0', '66.05|met|hurt', '66.05|step|quiet', '76.20|enemy|health=100;dead=0', '76.20|met|quiet', '76.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Charge is cast' (Verdict ($good[0..5] + '16.00|timeout|charge', '16.00|done|hits=0')) 'charge did nothing'
ExpectFail 'moves' (Verdict (Without $good '*|position|*y=49*')) 'the character did not move'
ExpectFail 'runs' (Verdict (Without $good '3.[1234]0|position|*')) 'one jump instead of a run'
ExpectFail 'melee range' (Verdict (Without $good '*near=1')) 'stopped too far away'
ExpectFail 'swing' (Verdict ($good -replace '^3\.60\|log.*', '3.60|log|SWING_DAMAGE;spell=Attack;by=Guard;to=Execute;amount=1;crit=0')) 'no swing after the charge'
ExpectFail 'lethal' (Verdict ($good -replace '^64\.00\|enemy.*', '74.50|enemy|health=100;dead=0' -replace '^64\.00', '74.50' -replace '^66', '76' -replace '^76\.20', '86.30')) 'full only ten seconds after the lethal blow'
ExpectFail 'never dies' (Verdict ($good -replace 'health=1;dead=0', 'health=0;dead=1')) 'the dummy died'
ExpectFail '10 seconds' (Verdict ($good -replace '^76\.20\|enemy.*', '91.00|timeout|quiet' -replace '^76\.20\|met.*', '91.00|done|hits=0')) 'not full after a quiet time'
ExpectFail '10 seconds' (Verdict ($good -replace '^76\.20\|enemy', '69.00|enemy')) 'full too soon'
$back = 'log|{0};spell=Attack;by=Theramore Combat Dummy;to=Execute{1}'
ExpectFail 'never hits back' (Verdict ($good + ('70.00|' + ($back -f 'SWING_DAMAGE', ';amount=1;crit=0')))) 'the dummy hits back'
ExpectFail 'never hits back' (Verdict ($good + ('70.00|' + ($back -f 'SWING_MISSED', '')))) 'the dummy hits back and misses'
Expect 'PASS' (Verdict ($good + '70.00|log|SWING_MISSED;spell=Attack;by=Defias Bandit;to=Execute')) 'another enemy is not the dummy'
# Run 20261223-205354: a guard had hit the dummy, so it reset just after the Charge and that ended the attack.
ExpectSetup 'already in a fight' (Verdict (@($good[0], '0.50|enemy|health=99;dead=0') + $good[1..($good.Count - 1)])) 'dummy of a guard'
ExpectSetup 'no whole dummy' (Verdict ('0.00|ready|Execute', '45.00|timeout|select', '45.00|setup|no whole dummy at charge distance', '45.00|done|hits=0')) 'no dummy to charge'
ExpectSetup 'no map position' (Verdict ($good -replace 'position\|x=\d+;y=\d+', 'position|x=0;y=0')) 'client gives no position'

# --- 2.5 A Healthstone costs a Soul Shard
$test = '2.5-healthstone'
$good = '0.00|ready|Lifetap', '0.05|items|used=10;made=0', '0.10|met|bags', '15.16|cast|succeeded;spell=Create Healthstone', '15.16|items|used=10;made=1',
    '15.20|met|stone', '15.26|items|used=9;made=1', '16.20|met|after', '16.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'costs one shard' (Verdict (Without $good '*used=9*')) 'stone without a shard'
ExpectFail 'costs one shard' (Verdict ($good -replace 'used=9', 'used=8')) 'two shards'
ExpectFail 'gives a stone' (Verdict ($good[0..2] + '30.10|timeout|stone', '30.10|done|hits=0')) 'no stone was made'
ExpectSetup 'already has a Healthstone' (Verdict ('0.00|ready|Lifetap', '0.05|items|used=9;made=1', '3.00|setup|already has a Healthstone', '3.00|done|hits=0')) 'stone of an earlier run'

# --- 2.5 Soulshatter
$test = '2.5-threat'
$good = '0.00|ready|Lifetap', '0.05|items|used=9;made=1', '0.10|met|bags',
    '15.00|target|health=100', '19.00|log|SPELL_DAMAGE;spell=Shadow Bolt;by=Lifetap;to=Theramore Combat Dummy;amount=1201;crit=0', '24.00|met|still',
    '25.00|chat|Threat on Theramore Combat Dummy:', '25.00|chat|1. You 1201 (100%) - has aggro', '25.00|met|before', '27.00|cast|succeeded;spell=Soulshatter',
    '27.10|items|used=8;made=1', '27.10|met|shatter', '29.00|chat|Threat on Theramore Combat Dummy:', '29.00|chat|1. You 601 (100%) - has aggro', '29.00|met|after', '29.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Soulshatter costs' (Verdict (Without $good '*used=8*')) 'Soulshatter without a shard'
ExpectFail 'Soulshatter costs' (Verdict ($good[0..8] + '37.00|timeout|shatter', '37.00|done|hits=0')) 'Soulshatter does nothing'
ExpectFail 'halves' (Verdict ($good -replace 'You 601', 'You 1201')) 'threat unchanged'
ExpectFail '100%' (Verdict ($good -replace 'You 601 \(100%\)', 'You 601 (50%)')) 'percentage of the only attacker changed'
# The character also swings its staff, so there is always some damage in between. That is counted.
$bolt = $good[0..11] + '28.00|log|SPELL_DAMAGE;spell=Shadow Bolt;by=Lifetap;to=Theramore Combat Dummy;amount=900;crit=0' + $good[12..15]
ExpectFail 'halves' (Verdict $bolt) 'damage after Soulshatter does not explain the number'
Expect 'PASS' (Verdict ($bolt -replace 'You 601', 'You 1501')) 'damage after Soulshatter is added'
# Run 20261223-200815: 575, a hit of 1, halved, a hit of 1, 289.
$staff = 'log|SWING_DAMAGE;spell=Attack;by=Lifetap;to=Theramore Combat Dummy;amount=1;crit=0'
$real = ($good[0..8] + "26.00|$staff" + $good[9..11] + "28.00|$staff" + $good[12..15]) -replace 'You 1201', 'You 575'
Expect 'PASS' (Verdict ($real -replace 'You 601', 'You 289')) 'as seen in the client'
ExpectFail 'halves' (Verdict ($real -replace 'You 601', 'You 297')) 'not quite half'
# Some enemies stay at 1 health and go on fighting. Hits then do nothing, so there is no threat to halve.
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'You (1201|601)', 'You 0')) 'no threat to halve'
Expect 'PASS' (Verdict ($good[0..11] + '28.00|log|SPELL_DAMAGE;spell=Shadow Bolt;by=Lifetap;to=Theramore Combat Dummy;amount=0;crit=0' + $good[12..15])) 'a hit without damage between the readings'
ExpectSetup 'no dummy' (Verdict ('0.00|ready|Lifetap', '30.00|setup|no dummy in range', '30.00|done|hits=0')) 'the enemy is not there'

# --- 2.6 Holy Shock and Righteous Defense, alone
$test = '2.6-alone'
$good = '0.00|ready|Holyshock', '0.05|forms|count=3;names=Devotion Aura/Retribution Aura/Concentration Aura', '0.05|own|health=9000', '3.00|target|health=100', '3.00|met|select', '3.00|step|taunt-enemy', '4.00|error|Invalid target', '4.00|met|taunt-enemy',
    '4.00|step|damage', '6.00|log|SPELL_DAMAGE;spell=Holy Shock;by=Holyshock;to=Servant of Allistarj;amount=800;crit=0', '6.00|met|damage', '12.00|own|health=8900', '22.00|met|hurt',
    '24.00|met|myself', '24.00|step|heal', '25.00|log|SPELL_HEAL;spell=Holy Shock;by=Holyshock;to=Holyshock;amount=950;crit=0', '25.05|own|health=9000', '25.05|met|heal', '25.05|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'only once' (Verdict ($good -replace 'count=3;names=Devotion Aura/Retribution', 'count=3;names=Devotion Aura/Devotion')) 'one aura twice on the bar'
ExpectFail 'At most 10' (Verdict ($good -replace 'count=3', 'count=11')) 'more auras than buttons'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|forms|*')) 'auras not recorded'
ExpectFail 'Invalid target' (Verdict ($good -replace 'Invalid target', 'Target is in combat' -replace '4.00\|met\|taunt-enemy', '14.00|timeout|taunt-enemy')) 'wrong refusal'
ExpectFail 'does damage' (Verdict ((Without $good '*SPELL_DAMAGE*') -replace '6.00\|met', '30.00|timeout')) 'no damage'
ExpectFail 'heals' (Verdict ((Without $good '*SPELL_HEAL*') -replace '25.05\|met', '50.00|timeout')) 'no heal'
ExpectFail 'health bar' (Verdict (Without $good '25.05|own*')) 'heal without more health'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '*|error|*') -replace '4.00\|met\|taunt-enemy', '14.00|timeout|taunt-enemy')) 'no answer at all'
# An enemy at 1 health is no setup problem: only the damage cannot be measured, and that is no failure.
$one = @($good[0..3]) + '3.00|enemy|health=1;dead=0' + $good[4..18]
$got = Verdict ($one -replace 'amount=800', 'amount=0')
Expect 'INCONCLUSIVE' $got 'enemy at 1 health, no damage'
if ($got.Setup -or @($got.Checks | Where-Object Result -ne 'pass').Count -ne 1) { throw 'only the damage may be open at 1 health' }
if (!@($got.Checks | Where-Object Seen -match 'at 1 health').Count) { throw 'the reason must be in the result' }
Expect 'INCONCLUSIVE' (Verdict ((Without $one '*SPELL_DAMAGE*') -replace '6.00\|met', '30.00|timeout')) 'enemy at 1 health, no damage line'
Expect 'PASS' (Verdict $one) 'enemy at 1 health, but the hit shows an amount'
$full = @($good[0..3]) + '3.00|enemy|health=100;dead=0' + $good[4..18]
ExpectFail 'does damage' (Verdict ($full -replace 'amount=800', 'amount=0')) 'no damage on a healthy enemy'
ExpectSetup 'enemy' (Verdict ('0.00|ready|Holyshock', '30.00|setup|no enemy in range', '30.00|done|hits=0')) 'the enemy is not there'

# --- 2.6 with a companion
$test = '2.6-companion'
$good = '0.00|ready|Holyshock', '0.05|forms|count=3;names=Devotion Aura/Retribution Aura/Concentration Aura', '2.00|chat|Companion summoned.', '2.00|met|summon', '4.00|met|companion', '4.00|step|taunt-idle', '5.00|error|Target is in combat', '5.00|met|taunt-idle',
    '5.00|step|engage', '9.00|aggro|on=Execute', '9.00|met|engage', '9.00|step|taunt', '11.00|cast|succeeded;spell=Righteous Defense', '11.20|aggro|on=Holyshock', '11.20|met|taunt',
    '13.00|step|heal', '14.00|log|SPELL_HEAL;spell=Holy Shock;by=Holyshock;to=Execute;amount=900;crit=0', '14.00|met|heal', '16.00|chat|Companion dismissed.', '16.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'only once' (Verdict ($good -replace 'count=3;names=Devotion Aura/Retribution', 'count=3;names=Devotion Aura/Devotion')) 'one aura twice on the bar'
ExpectFail 'At most 10' (Verdict ($good -replace 'count=3', 'count=11')) 'more auras than buttons'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|forms|*')) 'auras not recorded'
ExpectFail 'turns' (Verdict ($good -replace '11.20\|aggro\|on=Holyshock', '11.20|aggro|on=Mornbrew' -replace '11.20\|met', '20.00|timeout')) 'the enemy went elsewhere'
ExpectFail 'turns' (Verdict ((Without $good '11.20|aggro*') -replace '11.20\|met', '20.00|timeout')) 'the enemy stayed on the companion'
ExpectFail 'in combat' (Verdict ($good -replace 'Target is in combat', 'Invalid target' -replace '5.00\|met', '14.00|timeout')) 'wrong refusal'
ExpectFail 'heals' (Verdict ((Without $good '*SPELL_HEAL*') -replace '14.00\|met', '30.00|timeout')) 'no heal on the companion'
ExpectSetup 'gone' (Verdict ((Without $good '11.00|cast*') -replace '11.20\|aggro\|on=Holyshock', '10.00|aggro|on=nil' -replace '11.20\|met', '20.00|timeout')) 'the enemy left the fight before the taunt'
ExpectSetup 'companion' (Verdict ('0.00|ready|Holyshock', '20.00|setup|companion was not summoned', '20.00|done|hits=0')) 'no companion'

# --- 2.11 Snap Kick
$test = '2.11'
$good = '0.00|ready|Knocked', '2.00|target|health=100', '8.00|met|pull', '10.00|step|cast', '10.10|cast|start;spell=Holy Light', '10.10|bar|Holy Light', '12.60|cast|succeeded;spell=Holy Light',
    '12.60|cast|stop;spell=Holy Light', '12.65|log|SPELL_HEAL;spell=Holy Light;by=Knocked;to=Knocked;amount=45;crit=0', '13.00|bar|hidden', '14.00|cast|start;spell=Holy Light', '14.00|bar|Holy Light',
    '15.00|log|SPELL_AURA_APPLIED;spell=Snap Kick;by=Defias Bandit;to=Knocked', '15.00|kick|casting=1', '15.05|cast|interrupted;spell=Holy Light', '15.05|error|Interrupted', '15.10|bar|Interrupted', '15.10|met|cast',
    '15.10|step|watch', '18.60|met|watch', '18.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
# As seen on 2026-12-23: the bar goes away without a text, the word stands in red on the screen. The server sends the same
# packets in the same order as CMaNGOS, so the bar is written down and not judged.
$got = Verdict ($good -replace 'bar\|Interrupted', 'bar|hidden')
Expect 'PASS' $got 'the word is not on the bar'
if (!@($got.Checks | Where-Object { $_.Check -match 'on the screen' -and $_.Seen -match 'cast bar: hidden' }).Count) { throw 'cast bar not written down' }
if (@($got.Checks | Where-Object Check -match 'bar').Count) { throw 'the cast bar is judged' }
ExpectFail 'stops the cast' (Verdict (Without $good '*interrupted;*')) 'the cast went on'
ExpectFail 'on the screen' (Verdict (Without $good '*|error|*')) 'no text on the screen'
$landed = $good[0..18] + '16.60|log|SPELL_HEAL;spell=Holy Light;by=Knocked;to=Knocked;amount=45;crit=0' + $good[19..20]
ExpectFail 'does not land' (Verdict $landed) 'the heal landed after the kick'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*SPELL_HEAL*')) 'heals were never seen, so their absence proves nothing'
Expect 'INCONCLUSIVE' (Verdict ($good[0..9] + '14.50|kick|casting=0', '100.00|timeout|cast', '100.00|done|hits=0')) 'no kick during a cast'
ExpectSetup 'died' (Verdict ($good[0..9] + '40.00|setup|the character died', '40.00|done|hits=0')) 'the character died'

# --- Lua errors of the client are reported beside the verdict.
$got = Verdict ($good + '3.00|lua|Interface/FrameXML/UIParent.lua:1571: attempt to index a nil value')
if (@($got.LuaErrors) -notmatch '1571') { throw 'Lua error not reported' }

# --- The definitions themselves: the observer knows every condition and the runner every key.
$observer = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'ClientE2E\ClientE2E.lua') -Raw
foreach ($path in Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests') -Filter '*.ps1') {
    $test = $path.BaseName
    $definition = & $path.FullName
    $plan = & (Join-Path $PSScriptRoot 'write-plan.ps1') -Test $test -RunId 'r1'
    if ($plan -notmatch 'run = "r1"' -or $plan -notmatch 'steps = \{') { throw "$test : unusable plan" }
    if (!$definition.NotProven.Count) { throw "$test : say what it does not prove" }
    foreach ($step in $definition.Steps) {
        if ($observer -notmatch "(?m)^    $($step.Observe.cond) = function") { throw "$test : unknown condition $($step.Observe.cond)" }
        foreach ($key in $step.Keys) {
            if ($key -notmatch '^(\d|F\d+|[WS]:\d+)$') { throw "$test : unknown key $key" }
            if ($key -match '^F([2-9]|\d\d)$' -and !$definition.Helpers.ContainsKey($key)) { throw "$test : no helper on $key" }
        }
    }
}
Remove-Item -LiteralPath $file
"ok, $cases cases"
