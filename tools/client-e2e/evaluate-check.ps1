# Proves that every evaluation can fail, and that a setup problem is never a failure. No game needed: evaluate-check.ps1
$ErrorActionPreference = 'Stop'
$file = Join-Path ([IO.Path]::GetTempPath()) "client-e2e-check-$PID.lua"
$cases = 0
$test = '2.1'
function Verdict([string[]] $lines, [int] $below = 20, [string] $packets = 'CMSG_CAST_SPELL') {
    # A real record is in the order of time; a case may add a line at the end.
    $place = 0
    $lines = @($lines | ForEach-Object { [pscustomobject]@{ At = [double]::Parse($_.Split('|')[0], [cultureinfo]::InvariantCulture); Place = $place++; Text = $_ } } | Sort-Object At, Place | ForEach-Object Text)
    $body = ($lines | ForEach-Object { "`t`t`"$_`", -- [1]" }) -join "`r`n"
    [IO.File]::WriteAllText($file, "ClientE2EResult = {`r`n`t[`"run`"] = `"r1`",`r`n`t[`"lines`"] = {`r`n$body`r`n`t},`r`n}")
    & (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $test -Record $file -RunId 'r1' -UsableBelow $below -Packets $packets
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
ExpectFail 'refused above' (Verdict ($good -replace 'state\|health=19;rage=80;lit=1', 'state|health=60;rage=80;lit=0' -replace 'hit\|health=19', 'hit|health=60')) 'hit above the limit'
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
# Run 20261224-134114: an ordinary swing killed the dummy, and Execute at 20% was filed under the health of a second earlier.
$swing = $good[0..5] + '41.30|swing|health=3;damage=640' + '41.50|state|health=100;rage=0;lit=0' + $good[6..8]
Expect 'PASS' (Verdict $swing) 'whole again after a lethal swing'
ExpectSetup 'full health' (Verdict ($swing -replace 'health=3;damage=640', 'health=15;damage=640')) 'whole again after a swing that was not lethal'
$stale = '39.60|state|health=20;rage=80;lit=1', '40.50|hit|health=26;rage=80;damage=320;after=0;crit=0'
Expect 'PASS' (Verdict ((Without $good '41.00|hit*') + $stale)) 'Execute at the limit, filed under an older health'
ExpectFail 'refused above' (Verdict ((Without (Without $good '41.00|hit*') '40.00|state*') + ($stale -replace 'health=20;rage=80;lit=1', 'health=10;rage=0;lit=0'))) 'the low health came from the hit itself'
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
$good = '0.00|ready|Holyshock', '0.05|forms|count=3;names=Devotion Aura/Retribution Aura/Concentration Aura', '0.05|own|health=9000', '3.00|target|health=100', '3.00|met|select',
    '4.00|step|damage', '6.00|log|SPELL_DAMAGE;spell=Holy Shock;by=Holyshock;to=Plaguehound Runt;amount=800;crit=0', '6.00|met|damage', '12.00|own|health=8900', '22.00|met|hurt',
    '24.00|met|myself', '24.00|step|heal', '25.00|log|SPELL_HEAL;spell=Holy Shock;by=Holyshock;to=Holyshock;amount=950;crit=0', '25.05|own|health=9000', '25.05|met|heal', '25.05|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'only once' (Verdict ($good -replace 'count=3;names=Devotion Aura/Retribution', 'count=3;names=Devotion Aura/Devotion')) 'one aura twice on the bar'
ExpectFail 'At most 10' (Verdict ($good -replace 'count=3', 'count=11')) 'more auras than buttons'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|forms|*')) 'auras not recorded'
ExpectFail 'does damage' (Verdict ((Without $good '*SPELL_DAMAGE*') -replace '6.00\|met', '30.00|timeout')) 'no damage'
ExpectFail 'heals' (Verdict ((Without $good '*SPELL_HEAL*') -replace '25.05\|met', '50.00|timeout')) 'no heal'
ExpectFail 'health bar' (Verdict (Without $good '25.05|own*')) 'heal without more health'
# An enemy at 1 health is no setup problem: only the damage cannot be measured, and that is no failure.
$one = @($good[0..3]) + '3.00|enemy|health=1;dead=0' + $good[4..($good.Count - 1)]
$got = Verdict ($one -replace 'amount=800', 'amount=0')
Expect 'INCONCLUSIVE' $got 'enemy at 1 health, no damage'
if ($got.Setup -or @($got.Checks | Where-Object Result -ne 'pass').Count -ne 1) { throw 'only the damage may be open at 1 health' }
if (!@($got.Checks | Where-Object Seen -match 'at 1 health').Count) { throw 'the reason must be in the result' }
Expect 'INCONCLUSIVE' (Verdict ((Without $one '*SPELL_DAMAGE*') -replace '6.00\|met', '30.00|timeout')) 'enemy at 1 health, no damage line'
Expect 'PASS' (Verdict $one) 'enemy at 1 health, but the hit shows an amount'
$full = @($good[0..3]) + '3.00|enemy|health=100;dead=0' + $good[4..($good.Count - 1)]
ExpectFail 'does damage' (Verdict ($full -replace 'amount=800', 'amount=0')) 'no damage on a healthy enemy'
ExpectSetup 'enemy' (Verdict ('0.00|ready|Holyshock', '30.00|setup|no enemy in range', '30.00|done|hits=0')) 'the enemy is not there'

# --- 2.6 with a companion
$test = '2.6-companion'
$good = '0.00|ready|Holyshock', '0.05|forms|count=3;names=Devotion Aura/Retribution Aura/Concentration Aura', '2.00|chat|Companion summoned.', '2.00|met|summon', '4.00|met|companion', '4.00|step|taunt-idle', '5.00|error|Target is in combat', '5.00|met|taunt-idle',
    '5.00|step|engage', '9.00|aggro|on=Execute', '9.00|met|engage', '9.00|step|taunt', '11.00|cast|succeeded;spell=Righteous Defense', '11.20|aggro|on=Holyshock', '11.20|met|taunt',
    '13.00|step|heal', '14.00|log|SPELL_HEAL;spell=Holy Shock;by=Holyshock;to=Execute;amount=950;crit=0', '14.00|met|heal', '16.00|chat|Companion dismissed.',
    '30.00|log|SPELL_HEAL;spell=Holy Shock;by=Holyshock;to=Holyshock;amount=1420;crit=1', '30.00|met|own heal',
    '33.00|log|SPELL_HEAL;spell=Holy Light;by=Holyshock;to=Holyshock;amount=2300;crit=0', '33.00|met|holy light', '33.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'only once' (Verdict ($good -replace 'count=3;names=Devotion Aura/Retribution', 'count=3;names=Devotion Aura/Devotion')) 'one aura twice on the bar'
ExpectFail 'At most 10' (Verdict ($good -replace 'count=3', 'count=11')) 'more auras than buttons'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|forms|*')) 'auras not recorded'
ExpectFail 'turns' (Verdict ($good -replace '11.20\|aggro\|on=Holyshock', '11.20|aggro|on=Mornbrew' -replace '11.20\|met', '20.00|timeout')) 'the enemy went elsewhere'
ExpectFail 'turns' (Verdict ((Without $good '11.20|aggro*') -replace '11.20\|met', '20.00|timeout')) 'the enemy stayed on the companion'
ExpectFail 'in combat' (Verdict ($good -replace 'Target is in combat', 'Invalid target' -replace '5.00\|met', '14.00|timeout')) 'wrong refusal'
ExpectFail 'heals the companion' (Verdict ((Without $good '*to=Execute;amount*') -replace '14.00\|met', '34.00|timeout')) 'no heal on the companion'
# Run 20261223-212845: a whole companion got a heal of 0.
ExpectFail 'heals the companion' (Verdict ($good -replace 'amount=950', 'amount=0')) 'only the health that was missing'
ExpectFail 'heals the companion' (Verdict ($good -replace 'amount=950', 'amount=300')) 'a part of the heal'
ExpectFail 'on yourself' (Verdict ($good -replace 'amount=1420;crit=1', 'amount=0;crit=0')) 'nothing on a whole paladin'
Expect 'INCONCLUSIVE' (Verdict (Without $good '30.00|*heal*')) 'the heal on the paladin was not reached'
ExpectFail 'Holy Light' (Verdict ($good -replace 'amount=2300', 'amount=0')) 'Holy Light shows 0 on a whole paladin'
ExpectFail 'real critical' (Verdict ($good -replace 'amount=2300;crit=0', 'amount=2300;crit=1')) 'called critical without being one'
ExpectFail 'real critical' (Verdict ($good -replace 'amount=1420;crit=1', 'amount=1420;crit=0')) 'a critical heal that is not called so'
Expect 'INCONCLUSIVE' (Verdict (Without $good '33.00|*ight*')) 'Holy Light was not reached'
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
# As in run 20261227-203808: a kick 0.2 seconds after a heal that was finished stops nothing.
Expect 'PASS' (Verdict ($good + '16.00|cast|start;spell=Holy Light' + '18.50|cast|succeeded;spell=Holy Light' + '18.50|cast|stop;spell=Holy Light' + '18.55|log|SPELL_HEAL;spell=Holy Light;by=Knocked;to=Knocked;amount=45;crit=0' + '18.70|kick|casting=1')) 'the second kick came after the cast'
Expect 'INCONCLUSIVE' (Verdict ($good[0..8] + '12.80|kick|casting=1' + '100.00|timeout|cast' + '100.00|done|hits=0')) 'the only kick came after the cast'
Expect 'INCONCLUSIVE' (Verdict ($good[0..9] + '14.50|kick|casting=0', '100.00|timeout|cast', '100.00|done|hits=0')) 'no kick during a cast'
ExpectSetup 'died' (Verdict ($good[0..9] + '40.00|setup|the character died', '40.00|done|hits=0')) 'the character died'

# --- 6.3 Overpower
$test = '6.3'
$miss = 'log|SWING_MISSED;spell=Attack;by=Overpower;to=Theramore Combat Dummy;how='
$good = '0.00|ready|Overpower', '1.00|button|usable=0;power=1;lit=0', '2.00|met|select', '3.00|log|SWING_DAMAGE;spell=Attack;by=Overpower;to=Theramore Combat Dummy;amount=20;crit=0',
    '9.00|button|usable=0;power=0;lit=0', "40.00|${miss}DODGE", '40.10|button|usable=1;power=0;lit=1', '40.10|met|dodge', '44.10|button|usable=0;power=0;lit=0', '46.10|met|expire',
    "80.00|${miss}DODGE", '80.10|button|usable=1;power=0;lit=1', '80.10|step|use', '81.00|log|SPELL_DAMAGE;spell=Overpower;by=Overpower;to=Theramore Combat Dummy;amount=40;crit=0',
    '81.10|button|usable=0;power=0;lit=0', '81.10|met|use', '83.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'dark before' (Verdict ($good -replace '^9.00.*', '9.00|button|usable=1;power=0;lit=1')) 'lit without a dodge'
ExpectFail 'dark before' (Verdict ($good -replace "how=DODGE", 'how=MISS')) 'lit after a plain miss'
Expect 'INCONCLUSIVE' (Verdict (Without $good '9.00*')) 'never enough rage before the dodge'
ExpectFail 'lights up' (Verdict ($good[0..5] + '40.10|met|dodge' + '46.10|met|expire' + '84.00|timeout|use' + '84.00|done|hits=0')) 'a dodge does nothing'
$poor = $good[0..3] + '9.00|button|usable=0;power=0;lit=0' + '39.00|button|usable=0;power=1;lit=0' + "40.00|${miss}DODGE" + '40.10|button|usable=0;power=1;lit=0' + '47.00|done|hits=0'
Expect 'INCONCLUSIVE' (Verdict $poor) 'a dodge without rage'
ExpectFail 'by itself' (Verdict ($good -replace '^44.10', '41.50')) 'out too soon'
ExpectFail 'by itself' (Verdict (Without $good '44.10*')) 'stays lit'
ExpectFail 'by itself' (Verdict ($good -replace '^44.10', '50.00')) 'out too late'
Expect 'PASS' (Verdict ($good[0..7] + "43.00|${miss}DODGE" + '47.00|button|usable=0;power=0;lit=0' + $good[9..16])) 'a new dodge starts the time again'
ExpectFail 'Overpower hits' (Verdict ((Without $good '*SPELL_DAMAGE*') -replace '81.10\|met', '84.10|timeout')) 'the button does nothing'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'SPELL_DAMAGE;spell=Overpower;by=Overpower;to=Theramore Combat Dummy;amount=40;crit=0', 'SPELL_MISSED;spell=Overpower;by=Overpower;to=Theramore Combat Dummy;how=MISS')) 'Overpower missed'
ExpectFail 'after use' (Verdict ($good -replace '^81.10\|button.*', '84.10|button|usable=0;power=0;lit=0')) 'lit until the time is up'
ExpectFail 'after use' (Verdict (Without $good '81.10|button*')) 'stays lit after use'
ExpectSetup 'no dodge' (Verdict ($good[0..4] + '243.00|setup|no dodge within 240 s (last target Theramore Combat Dummy at 97%)', '243.00|done|hits=0')) 'the dummy never dodged'

# --- 6.4 Revenge
$test = '6.4'
$hit = 'log|SWING_DAMAGE;spell=Attack;by=Defias Bandit;to=Revenge;amount=9;crit=0'
$good = '0.00|ready|Revenge', '1.00|button|usable=0;power=1;lit=0', '2.90|stance|form=2;active=Defensive Stance', "4.00|$hit", '6.00|button|usable=0;power=0;lit=0',
    '10.00|log|SWING_MISSED;spell=Attack;by=Defias Bandit;to=Revenge;how=PARRY', '10.10|button|usable=1;power=0;lit=1', '10.10|met|avoid', '14.10|button|usable=0;power=0;lit=0', '14.10|met|expire',
    "20.00|$hit;blocked=4", '20.05|button|usable=1;power=0;lit=1', '20.10|step|use', '21.00|log|SPELL_DAMAGE;spell=Revenge;by=Revenge;to=Defias Bandit;amount=52;crit=0', '24.05|button|usable=0;power=0;lit=0',
    '21.10|met|use', '22.60|step|finish', '40.00|met|finish', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record, a parry and a partial block'
Expect 'PASS' (Verdict ($good -replace 'how=PARRY', 'how=DODGE')) 'a dodge'
ExpectFail 'dark before' (Verdict ($good -replace 'how=PARRY', 'how=MISS')) 'a miss is no defence'
ExpectFail 'lights up' (Verdict ($good[0..5] + '10.10|met|avoid' + '40.00|done|hits=0')) 'a parry does nothing'
ExpectFail 'by itself' (Verdict (Without $good '14.10*')) 'stays lit'
ExpectFail 'Revenge hits' (Verdict ((Without $good '*spell=Revenge*') -replace '21.10\|met', '24.10|timeout')) 'the button does nothing'
ExpectFail 'until its 4 seconds' (Verdict (Without $good '24.05*')) 'stays lit for good'
ExpectFail 'until its 4 seconds' (Verdict ($good -replace '^24.05', '21.05')) 'using it puts it out, unlike CMaNGOS'
Expect 'PASS' (Verdict (@($good -replace '^24.05', '27.10') + '23.00|log|SWING_MISSED;spell=Attack;by=Defias Bandit;to=Revenge;how=DODGE')) 'a dodge after use starts the time again'
ExpectSetup 'Thuros' (Verdict ($good + '15.00|log|SWING_DAMAGE;spell=Attack;by=Thuros Lightfingers;to=Revenge;amount=20;crit=0')) 'another enemy joins'
ExpectSetup 'died' (Verdict ($good[0..9] + '18.00|setup|the character died', '18.00|done|hits=0')) 'the character died'
$revenge = $good

# --- 6.18 Hammer of Justice
$test = '6.18'
$bear = 'log|SWING_DAMAGE;spell=Attack;by=Young Forest Bear;to=Hammer;amount=12;crit=0'
$good = '0.00|ready|Hammer', '0.05|near|ten=0', '0.05|marks|names=', '0.05|position|x=500000;y=500000', '19.00|near|ten=1', "20.00|$bear", '20.00|met|fight', "22.50|$bear",
    '23.00|cast|succeeded;spell=Hammer of Justice', '23.10|marks|names=Hammer of Justice', '23.10|met|stun', '23.80|position|x=500000;y=500800', '24.80|position|x=500000;y=502700',
    '25.00|near|ten=0', '25.60|position|x=500000;y=503900', '26.10|marks|names=', '26.10|met|away', '27.00|near|ten=1', "28.00|$bear", '28.00|met|fights on', '50.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No blow' (Verdict ($good + "24.50|$bear")) 'it strikes during the stun'
ExpectFail 'does not follow' (Verdict (Without $good '25.00|near*')) 'it follows during the stun'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '25.00|near*') '*|position|x=500000;y=50[23]*')) 'the paladin did not get away'
ExpectFail '3 seconds' (Verdict ($good -replace '^26.10\|marks', '24.00|marks')) 'too short'
ExpectFail '3 seconds' (Verdict ((Without $good '26.10|marks*') -replace '26.10\|met', '31.10|timeout')) 'the stun never ends'
ExpectFail 'fights on' (Verdict ((Without $good '28.00|log*') -replace '28.00\|met', '41.10|timeout')) 'it forgets the fight'
ExpectFail 'shows on the bear' (Verdict ((Without $good '*names=Hammer*') -replace '23.10\|met', '31.10|timeout')) 'cast, but no stun'
ExpectSetup 'missed' (Verdict ((Without $good '*names=Hammer*') + '23.05|log|SPELL_MISSED;spell=Hammer of Justice;by=Hammer;to=Young Forest Bear;how=RESIST')) 'the hammer missed'
ExpectSetup 'not cast' (Verdict ($good[0..7] + '23.00|error|You must be in front of your target.', '31.10|timeout|stun', '31.10|done|hits=0')) 'the hammer was refused'
ExpectSetup 'Prowler' (Verdict ($good + '24.00|log|SWING_MISSED;spell=Attack;by=Prowler;to=Hammer;how=DODGE')) 'another enemy joins'
ExpectSetup 'strike back' (Verdict ($good[0..4] + '60.00|setup|the bear did not strike back (last target Young Forest Bear at 100%)', '60.00|done|hits=0')) 'the bear was not reached'

# --- 6.19 Entangling Roots
$test = '6.19'
$bear = $bear -replace 'Hammer', 'Rooter'
$good = '0.00|ready|Rooter', '0.05|near|ten=0', '0.05|marks|names=', '8.00|cast|succeeded;spell=Entangling Roots', '8.10|marks|names=Entangling Roots', '8.10|met|root', '20.10|marks|names=', '20.10|met|free',
    '23.00|near|ten=1', "24.00|$bear", '24.00|met|comes', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '^20.10', '14.20')) 'its own damage broke the root after 6 s'
ExpectFail 'does not reach' (Verdict ($good + '12.00|near|ten=1')) 'the rooted bear walks'
ExpectFail 'does not reach' (Verdict ($good + "13.00|$bear")) 'the rooted bear strikes'
ExpectFail 'within 12' (Verdict ((Without $good '20.10|marks*') -replace '20.10\|met', '24.10|timeout')) 'the root never ends'
ExpectFail 'Afterwards' (Verdict ((Without $good '24.00|log*') -replace '24.00\|met', '35.10|timeout')) 'the bear never comes'
# Run 20261224-005049: the bear stood still and came 41 s later, long after the test.
ExpectFail 'Afterwards' (Verdict ((Without $good '24.00|*') + '35.10|timeout|comes' + '35.10|done|hits=0' + "61.00|$bear")) 'the bear comes much too late'
ExpectFail 'shows on the bear' (Verdict ((Without $good '*names=Ent*') -replace '8.10\|met', '28.00|timeout')) 'cast, but no root'
ExpectSetup 'broke' (Verdict ($good -replace '^20.10', '11.20')) 'broke at the first damage'
ExpectSetup 'already within' (Verdict ($good + '7.00|near|ten=1' | Sort-Object { [double] ($_ -split '\|')[0] })) 'the bear was already there'
ExpectSetup 'missed' (Verdict ((Without $good '*names=Ent*') + '8.05|log|SPELL_MISSED;spell=Entangling Roots;by=Rooter;to=Young Forest Bear;how=RESIST')) 'resisted'
ExpectSetup 'no bear' (Verdict ('0.00|ready|Rooter', '50.00|setup|no bear (last target nil at 0%)', '50.00|done|hits=0')) 'no bear'

# --- 6.25 Kick
$test = '6.25'
$wizard = 'log|SWING_DAMAGE;spell=Attack;by=Defias Rogue Wizard;to=Kicker;amount=12;crit=0'
$good = '0.00|ready|Kicker', '0.05|enemycast|spell=none;bar=0', '0.05|enemy|health=100;dead=0', '20.00|enemycast|spell=Frostbolt;bar=1', '23.00|enemycast|spell=none;bar=0',
    '23.40|log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Kicker;amount=48;crit=0', "24.00|$wizard", '25.00|enemycast|spell=Frostbolt;bar=1', '25.00|met|cast',
    '26.00|log|SPELL_DAMAGE;spell=Kick;by=Kicker;to=Defias Rogue Wizard;amount=15;crit=0', '26.05|enemycast|spell=none;bar=0', '26.10|met|kick', "27.00|$wizard", '31.50|enemycast|spell=Frostbolt;bar=1',
    '32.60|met|watch', '50.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Server received' (& (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $test -Record $file -RunId 'r1' -Packets 'SMSG_SPELL_GO') 'a player spell that never left the client'
Expect 'PASS' (Verdict (Without $good '31.50*')) 'no other cast afterwards, for example without mana'
ExpectFail 'shows a cast bar' (Verdict ($good -replace 'bar=1', 'bar=0')) 'a cast without a bar'
ExpectFail 'does not strike' (Verdict ($good + "21.50|$wizard")) 'it strikes during a cast'
ExpectFail 'Kick stops' (Verdict ($good -replace '^26.05', '28.00')) 'the cast goes on'
ExpectFail 'No Frostbolt' (Verdict ($good -replace '^31.50', '28.50')) 'the next cast comes too soon'
ExpectFail 'No Frostbolt' (Verdict ($good + '28.20|log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Kicker;amount=48;crit=0')) 'the kicked Frostbolt still hits'
Expect 'PASS' (Verdict ($good + '26.40|log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Kicker;amount=48;crit=0')) 'a bolt of the cast before'
ExpectFail 'strikes meanwhile' (Verdict (Without $good '27.00*')) 'it only stands there'
ExpectSetup 'missed' (Verdict ($good -replace 'SPELL_DAMAGE;spell=Kick;by=Kicker;to=Defias Rogue Wizard;amount=15;crit=0', 'SPELL_MISSED;spell=Kick;by=Kicker;to=Defias Rogue Wizard;how=DODGE')) 'Kick missed'
ExpectSetup 'outside a cast' (Verdict ($good -replace '^25.00\|enemycast.*', '24.90|enemycast|spell=none;bar=0')) 'Kick between two casts'
ExpectSetup 'very end' (Verdict ($good -replace '^25.00\|enemycast', '23.05|enemycast')) 'Kick just before the end'
ExpectSetup 'cast no Frostbolt' (Verdict ($good[0..2] + '60.00|timeout|cast', '60.00|done|hits=0')) 'the wizard cast nothing'

# --- 6.26 Kicked
$test = '6.26'
$good = '0.00|ready|Kicked', '0.05|cooldown1|tenths=0', '0.05|cooldown2|tenths=0', '0.05|school|waiting=;idle=Fireball/Fire Blast/Scorch', '9.00|cast|start;spell=Fireball', '9.00|cooldown1|tenths=15', '9.00|cooldown2|tenths=15',
    '9.80|kick|casting=1', '9.80|cast|interrupted;spell=Fireball', '9.80|error|Interrupted', '9.85|cooldown1|tenths=50', '9.85|school|waiting=Fireball/Fire Blast/Scorch;idle=', '9.90|met|kicked', '10.50|cooldown2|tenths=0',
    '11.50|error|Spell is not ready yet.', '11.50|met|refused', '11.50|step|frost', '11.90|cast|start;spell=Frostbolt', '11.90|cooldown2|tenths=15', '11.90|met|frost', '14.90|cooldown1|tenths=0',
    '15.20|cast|start;spell=Fireball', '15.20|met|fire again', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stops Fireball' (Verdict (Without $good '*interrupted;*')) 'the cast goes on'
ExpectFail 'on the screen' (Verdict (Without $good '*|Interrupted')) 'no text'
ExpectFail 'waits 5' (Verdict (Without $good '9.85|cooldown1*')) 'no cooldown on the button'
ExpectFail 'waits 5' (Verdict ($good -replace 'tenths=50', 'tenths=100')) 'a wrong cooldown'
ExpectFail 'Every fire spell' (Verdict ($good -replace 'waiting=Fireball/Fire Blast/Scorch;idle=', 'waiting=Fireball;idle=Fire Blast/Scorch')) 'only the spell itself waits'
ExpectFail 'Frostbolt does not' (Verdict ($good -replace '^10.50\|cooldown2.*', '10.50|cooldown2|tenths=50')) 'Frostbolt waits too'
ExpectFail 'refused' (Verdict ($good + '11.45|cast|start;spell=Fireball')) 'Fireball works during the lockout'
ExpectFail 'Frostbolt works' (Verdict ((Without $good '11.90*') + '12.50|error|Spell is not ready yet.' + '15.50|timeout|frost')) 'Frostbolt is refused'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '11.90*') + '15.50|timeout|frost')) 'Frostbolt not started, without a reason'
ExpectFail 'works again' (Verdict ((Without $good '15.20|cast*') -replace '15.20\|met', '24.00|timeout')) 'Fireball stays locked'
ExpectSetup 'no Pummel' (Verdict ($good[0..6] + '79.00|setup|no Pummel during a cast within 70 s', '79.00|done|hits=0')) 'no Pummel during a cast'
ExpectSetup 'Renegade' (Verdict ($good + '12.00|log|SPELL_DAMAGE;spell=Fireball;by=Defias Renegade Mage;to=Kicked;amount=30;crit=0')) 'another enemy joins'

# --- 6.28 Chilled. The map of Elwynn Forest is 3471 yards wide, so 7 yards per second are 202 millionths in 0.1 s.
$test = '6.28'
function Run([double] $slowness = 0.5, [double] $after = 1, [double] $before = 1) {
    $x = 400000.0
    for ($i = 0; $i -le 100; $i++) {
        $t = 10 + $i / 10
        $x += 201.7 * $(if ($t -gt 15 -and $t -le 17) { $slowness } elseif ($t -gt 17) { $after } else { $before })
        '{0}|position|x={1:0};y=300000' -f $t.ToString('0.00', [cultureinfo]::InvariantCulture), $x
    }
}
$facts = '0.00|ready|Chilled', '0.05|debuffs|names=', '0.05|buffs|names=Devotion Aura', '15.00|debuffs|names=Frostbolt', '15.00|met|frost', '17.00|debuffs|names=', '17.00|met|thaw', '19.50|met|full speed', '21.00|done|hits=0'
$good = $facts + (Run)
Expect 'PASS' (Verdict $good) 'good record'
$evaluate = Join-Path $PSScriptRoot 'evaluate.ps1'
Expect 'PASS' (& $evaluate -Test $test -Record $file -RunId 'r1' -Packets 'SMSG_SPELL_GO') 'the player casts nothing'
Expect 'PASS' (Verdict ($facts + (Run | Where-Object { $_ -notmatch '^1[1-7]\.[3-5]' }))) 'short stops between two keys'
ExpectFail 'Slower' (Verdict ($facts + (Run 1))) 'no slow'
ExpectFail 'Full speed' (Verdict ($facts + (Run 0.5 0.5))) 'the slow remains'
Expect 'PASS' (Verdict ($facts + (Run 0.6 1 0.68))) 'calmly until the fight'
ExpectFail 'Slower' (Verdict ($facts + (Run 1 1 0.68))) 'no slow, after a calm pace'
Expect 'INCONCLUSIVE' (Verdict ($facts + (Run 0 0))) 'stopped by a tree'
ExpectFail 'not among the buffs' (Verdict ($good + '15.00|buffs|names=Devotion Aura/Frostbolt')) 'shown as a buff'
ExpectFail 'lasts 2' (Verdict ($good -replace '^17.00\|debuffs', '18.90|debuffs')) 'the icon stays too long'
ExpectFail 'lasts 2' (Verdict ((Without $good '17.00|debuffs*') -replace '17.00\|met', '27.00|timeout')) 'the icon never goes'
ExpectSetup 'did not run' (Verdict $facts) 'the paladin stood still'
ExpectSetup 'no Frostbolt' (Verdict ($facts[0..2] + '55.00|setup|no Frostbolt hit the paladin', '55.00|done|hits=0')) 'no Frostbolt'

# --- 6.29 Sunder Armor
$test = '6.29'
$good = '0.00|ready|Sundered', '0.05|debuffs|names=', '0.05|armor|now=60;stacks=0', '1.00|buffs|names=Devotion Aura/Seal of Righteousness', '1.00|armor|now=330;stacks=0', '1.00|met|aura',
    '12.00|debuffs|names=Sunder Armor', '12.00|armor|now=330;stacks=1', '12.05|armor|now=240;stacks=1', '12.10|met|sunder', '22.00|armor|now=240;stacks=2', '22.05|armor|now=150;stacks=2',
    '32.00|armor|now=60;stacks=3', '40.00|met|kill', '62.00|debuffs|names=', '62.00|armor|now=60;stacks=0', '62.05|armor|now=330;stacks=0', '62.05|met|whole', '63.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'takes 90' (Verdict ($good -replace 'now=240', 'now=330')) 'armor unchanged'
ExpectFail 'takes 90' (Verdict ($good -replace 'now=150;', 'now=240;')) 'the second application adds nothing'
ExpectFail 'old armor' (Verdict ($good -replace '62.05\|armor\|now=330', '62.05|armor|now=240')) 'armor stays lower'
ExpectFail 'old armor' (Verdict ($good -replace '62.05\|armor\|now=330', '62.05|armor|now=420')) 'more armor than before'
ExpectFail 'ends by itself' (Verdict ((Without $good '62.0*') + '75.00|timeout|whole')) 'the debuff stays'
ExpectFail 'not among the buffs' (Verdict ($good + '12.00|buffs|names=Devotion Aura/Sunder Armor')) 'shown as a buff'
Expect 'INCONCLUSIVE' (Verdict ($good[0..13] -replace 'now=330;stacks=0', 'now=60;stacks=0' -replace 'now=(240|150|60);', 'now=0;')) 'too little armor to see 90'
ExpectSetup 'Galgosh' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Boss Galgosh;to=Sundered;amount=40;crit=0')) 'another enemy joins'
ExpectSetup 'died' (Verdict ($good[0..12] + '38.00|setup|the character died', '38.00|done|hits=0')) 'the character died'

# Run 20261224-004249: the log had the aura, the button of Battle Stance stayed highlighted. That measures nothing.
$test = '6.4'
$good = $revenge
ExpectSetup 'did not show Defensive' (Verdict ($good -replace '2;active=Defensive Stance', '1;active=Battle Stance')) 'the client stayed in Battle Stance'
ExpectSetup 'did not show Defensive' (Verdict ($good + '12.00|stance|form=1;active=Battle Stance')) 'another stance during the test'
ExpectSetup 'no Defensive Stance' (Verdict ('0.00|ready|Revenge', '0.05|stance|form=1;active=Battle Stance', '20.00|setup|no Defensive Stance', '20.00|done|hits=0')) 'the stance never came'

# --- 6.39 A stance stays
$test = '6.39'
$good = '0.00|ready|Bulwark', '0.05|stance|form=1;active=Battle Stance', '13.00|stance|form=2;active=Defensive Stance', '13.05|met|stance', '78.10|met|minute', '78.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stays for a minute' (Verdict ($good + '43.00|stance|form=0;active=')) 'gone after 30 seconds'
ExpectFail 'stays for a minute' (Verdict ($good + '43.00|stance|form=1;active=Battle Stance')) 'back to Battle Stance'
ExpectFail 'one stance' (Verdict ($good -replace 'form=2;active=', 'form=2;active=Battle Stance/')) 'two buttons highlighted'
ExpectFail 'Defensive Stance shows' (Verdict ($good[0..1] + '33.00|timeout|stance', '33.00|done|hits=0')) 'the key does nothing'
Expect 'INCONCLUSIVE' (Verdict ($good[0..3] + '40.00|done|hits=0')) 'ended early'

$test = '6.39-relog'
$good = '0.00|previous|character=Bulwark;active=Defensive Stance;killed=nil', '0.00|ready|Bulwark', '0.05|stance|form=2;active=Defensive Stance', '8.00|met|login', '8.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'back after' (Verdict ($good -replace '0.05\|stance\|form=2;active=Defensive', '0.05|stance|form=1;active=Battle')) 'another stance after login'
ExpectFail 'back after' (Verdict ($good -replace '0.05\|stance\|form=2;active=Defensive Stance', '0.05|stance|form=0;active=')) 'no stance after login'
ExpectSetup 'run 6.39 first' (Verdict (Without $good '*previous*')) 'nothing known about the logout'
ExpectSetup 'run 6.39 first' (Verdict ($good -replace 'character=Bulwark', 'character=Mender')) 'another character was last'
ExpectSetup 'run 6.39 first' (Verdict ($good -replace 'Bulwark;active=Defensive', 'Bulwark;active=Battle')) 'it logged out in Battle Stance'

# --- 6.36 Threat of Sunder Armor
$test = '6.36'
$sunder = 'cast|succeeded;spell=Sunder Armor'
$good = '0.00|ready|Bulwark', '13.00|stance|form=1;active=Battle Stance', '20.00|chat|Threat on Theramore Combat Dummy:', '20.00|chat|1. You 40 (100%) - has aggro', "22.00|$sunder", '26.00|chat|1. You 280 (100%) - has aggro',
    '30.00|stance|form=2;active=Defensive Stance', '40.00|chat|1. You 340 (100%) - has aggro', "42.00|$sunder", '46.00|chat|1. You 730 (100%) - has aggro', '46.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Battle Stance' (Verdict ($good -replace 'You 280', 'You 233')) '241 instead of 300 in Battle Stance'
ExpectFail 'Defensive Stance' (Verdict ($good -replace 'You 730', 'You 653')) '241 instead of 300 in Defensive Stance'
ExpectFail 'Battle Stance' (Verdict ($good -replace 'You 280', 'You 340')) 'no difference between the stances'
ExpectFail 'Defensive Stance' (Verdict ($good -replace 'You 730', 'You 640')) '300 in Defensive Stance'
ExpectFail 'Battle Stance' (Verdict ($good -replace 'You 280', 'You 40')) 'Sunder Armor raises nothing'
$swing = 'log|SWING_DAMAGE;spell=Attack;by=Bulwark;to=Theramore Combat Dummy;amount=50;crit=0'
Expect 'PASS' (Verdict (($good + "44.00|$swing") -replace 'You 730', 'You 795')) 'a swing in between is counted'
ExpectFail 'Defensive Stance' (Verdict ($good + "44.00|$swing")) 'a swing that raised nothing'
Expect 'PASS' (Verdict (($good + "43.90|$sunder") -replace 'You 730', 'You 1120')) 'two applications in one measurement'
Expect 'PASS' (Verdict ($good -replace '\|1\. You', '|2. You' -replace '100%\) - has aggro', '40%)')) 'a practicing guard has more threat'
ExpectSetup 'dummy started over' (Verdict ($good -replace 'You 730', 'You 200')) 'the dummy lost its threat list in between'
ExpectSetup 'did not land' (Verdict ($good + '42.00|log|SPELL_MISSED;spell=Sunder Armor;by=Bulwark;to=Theramore Combat Dummy;how=DODGE')) 'the dummy dodged'
ExpectSetup 'did not land' (Verdict (Without $good "42.00|$sunder")) 'not used in Defensive Stance'
ExpectSetup 'no rage' (Verdict ($good[0..1] + '60.00|setup|no rage', '60.00|done|hits=0')) 'no rage'

# --- 6.44 and 6.45 Shadow Word: Death turns on the priest
$test = '6.44'
$death = 'log|SPELL_DAMAGE;spell=Shadow Word: Death;by=Backlash;to=Theramore Combat Dummy;amount={0};crit=0'
$good = '0.00|ready|Backlash', '0.05|own|health=4000', '0.05|buffs|names=Inner Fire', ('14.00|' + $death -f 610), '15.05|own|health=3390', '17.00|met|paid', '19.00|buffs|names=Inner Fire/Power Word: Shield', '19.00|met|shield',
    ('27.00|' + $death -f 640), '27.10|met|death again', '29.60|met|spared', '29.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '18.00|own|health=3420' + '28.50|own|health=3450')) 'the priest recovers a little'
ExpectFail 'as much' (Verdict (Without $good '15.05*')) 'nothing comes back'
ExpectFail 'as much' (Verdict ($good -replace 'health=3390', 'health=3695')) 'only half comes back'
ExpectFail 'not at once' (Verdict ($good -replace '15.05\|own', '14.15|own')) 'at once'
ExpectFail 'takes it' (Verdict ($good + '28.05|own|health=2750')) 'the shield lets it through'
ExpectFail 'takes it' (Verdict ($good + '28.05|own|health=3300')) 'the shield takes only a part'
ExpectSetup 'did not land' (Verdict ($good[0..2] + '45.00|setup|Shadow Word: Death did not land', '45.00|done|hits=0')) 'resisted or out of range'
ExpectSetup 'no shield at' (Verdict ($good + '25.00|buffs|names=Inner Fire')) 'the shield ended before the second one'
ExpectSetup 'too early' (Verdict ($good -replace 'names=Inner Fire''?$', 'names=Power Word: Shield')) 'a shield at the first one'
Expect 'INCONCLUSIVE' (Verdict ($good[0..5] + '32.00|setup|no shield', '32.00|done|hits=0')) 'no shield'

# --- 6.37 Righteous Fury
$test = '6.37'
$shock = 'log|SPELL_DAMAGE;spell=Holy Shock;by=Zealous;to=Theramore Combat Dummy;amount={0};crit=0'
$good = '0.00|ready|Zealous', '0.05|buffs|names=', ('14.00|' + $shock -f 950), '20.00|chat|1. You 950 (100%) - has aggro', '23.00|buffs|names=Righteous Fury', '23.00|met|fury',
    ('31.00|' + $shock -f 1000), '35.00|chat|1. You 2550 (100%) - has aggro', '35.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'With Righteous Fury' (Verdict ($good -replace 'You 2550', 'You 1950')) 'Righteous Fury does nothing'
ExpectFail 'Without' (Verdict ($good -replace 'You 950', 'You 1520' -replace 'You 2550', 'You 3120')) 'it always counts for 1.6'
$swing = 'log|SWING_DAMAGE;spell=Attack;by=Zealous;to=Theramore Combat Dummy;amount=100;crit=0'
Expect 'PASS' (Verdict (($good + "32.00|$swing") -replace 'You 2550', 'You 2650')) 'a swing counts once'
ExpectFail 'With Righteous Fury' (Verdict (($good + "32.00|$swing") -replace 'You 2550', 'You 2710')) 'a swing counts for 1.6'
$health = '14.05|enemy|health=90;dead=0', '29.00|enemy|health=100;dead=0', '31.05|enemy|health=90;dead=0'
ExpectSetup 'dummy started over' (Verdict (($good + $health) -replace 'You 2550', 'You 1600')) 'ten quiet seconds: whole again, no threat'
Expect 'PASS' (Verdict ($good + $health[0] + '31.05|enemy|health=80;dead=0')) 'the dummy stays in the fight'
# Run 20261224-102033: whole again nine seconds after the last answer.
Expect 'PASS' (Verdict ($good + $health[0] + '35.05|enemy|health=100;dead=0')) 'the dummy starts over when all is measured'
ExpectSetup 'before the test' (Verdict ($good -replace '0.05\|buffs\|names=', '0.05|buffs|names=Righteous Fury')) 'Righteous Fury of an earlier run'
ExpectSetup 'no second Holy Shock' (Verdict (Without $good '31.00*')) 'the second Holy Shock missed'
ExpectFail 'icon' (Verdict (($good[0..3]) + '30.00|timeout|fury', '30.00|done|hits=0')) 'no icon'

# --- 6.33 Threat of an own heal
$test = '6.33'
$heal = 'log|SPELL_HEAL;spell=Flash Heal;by=Mender;to=Mender;amount=1180;crit=0'
$good = '0.00|ready|Mender', '0.05|own|health=4000', '20.00|own|health=3700', '21.00|buffs|names=Power Word: Shield', '21.00|met|shield', '23.00|chat|1. You 192 (100%) - has aggro',
    "25.00|$heal", '25.05|own|health=4000', '25.10|met|heal', '27.00|chat|1. You 342 (100%) - has aggro', "29.00|$heal", '29.10|met|heal again', '31.00|chat|1. You 342 (100%) - has aggro', '31.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'half' (Verdict ($good -replace 'You 342', 'You 782')) 'the full heal counts'
ExpectFail 'half' (Verdict ($good -replace 'You 342', 'You 492')) 'all of the health that was gained counts'
ExpectFail 'half' (Verdict ($good -replace 'You 342', 'You 192')) 'no threat at all'
ExpectFail 'at full health' (Verdict ($good -replace '31.00\|chat\|1. You 342', '31.00|chat|1. You 932')) 'a heal at full health raises threat'
$swing = 'log|SWING_DAMAGE;spell=Attack;by=Mender;to=Venture Co. Logger;amount=20;crit=0'
Expect 'PASS' (Verdict (($good + "26.00|$swing") -replace 'You 342', 'You 362')) 'a swing of the staff in between is counted'
ExpectSetup 'hit during' (Verdict ($good + '28.00|own|health=3960' + '29.02|own|health=4000')) 'the shield did not hold'
ExpectSetup 'too little' (Verdict ($good -replace 'health=3700', 'health=3960')) 'hardly hurt'
ExpectSetup 'attacked too' (Verdict ($good + '22.00|log|SWING_DAMAGE;spell=Attack;by=Venture Co. Operator;to=Mender;amount=20;crit=0')) 'two enemies share the threat'
ExpectSetup 'no reading' (Verdict (Without $good '27.00*')) 'no answer to .threat'

# --- 6.22 The golem is immune
$test = '6.22'
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Harvest Golem;to=Golemite;amount=18;crit=0'
$good = '0.00|ready|Golemite', '0.05|marks|names=', "4.00|$blow", '4.00|met|fight', '13.00|cast|succeeded;spell=Hammer of Justice', '13.05|log|SPELL_MISSED;spell=Hammer of Justice;by=Golemite;to=Harvest Golem;how=IMMUNE',
    '13.10|met|immune', "14.00|$blow", "16.00|$blow", '17.20|met|after', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'shows as immune' (Verdict (($good -replace '13.05\|.*', '13.05|marks|names=Hammer of Justice') -replace '13.10\|met', '23.00|timeout')) 'the golem is stunned'
ExpectFail 'shows as immune' (Verdict ((Without $good '13.05*') -replace '13.10\|met', '23.00|timeout')) 'the client says nothing'
ExpectFail 'strikes on' (Verdict (Without (Without $good '14.00*') '16.00*')) 'no blow for four seconds'
ExpectSetup 'RESIST' (Verdict (($good -replace 'how=IMMUNE', 'how=RESIST') -replace '13.10\|met', '23.00|timeout')) 'resisted'
ExpectSetup 'not cast' (Verdict (($good[0..3]) + '14.00|error|Out of range.', '23.00|timeout|immune', '23.00|done|hits=0')) 'out of range'
ExpectSetup 'Foe Reaper' (Verdict ($good + '15.00|log|SWING_DAMAGE;spell=Attack;by=Foe Reaper 4000;to=Golemite;amount=90;crit=0')) 'the elite came'

# --- 6.16 Silence
$test = '6.16'
$good = '0.00|ready|Hush', '0.05|near|ten=0', '0.05|marks|names=', '0.05|enemycast|spell=none;bar=0', '15.00|met|pull', '16.00|enemycast|spell=Frostbolt;bar=1', '17.00|met|casts', '17.60|marks|names=Silence', '17.60|enemycast|spell=none;bar=0',
    '17.60|met|silence', '20.50|near|ten=1', '22.60|marks|names=', '22.60|met|speaks', '24.00|met|after', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stops the cast' (Verdict ($good -replace '17.60\|enemycast', '19.00|enemycast')) 'it finishes the cast'
ExpectFail 'casts nothing' (Verdict ($good + '20.00|enemycast|spell=Frostbolt;bar=1' + '20.60|enemycast|spell=none;bar=0')) 'it casts during the silence'
ExpectFail 'walks up' (Verdict (Without $good '20.50*')) 'it stays where it is'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '0.05\|near\|ten=0', '0.05|near|ten=1')) 'it already stood near'
ExpectFail 'lasts 5' (Verdict ($good -replace '22.60\|marks', '20.60|marks')) 'too short'
ExpectFail 'lasts 5' (Verdict ((Without $good '22.60|marks*') -replace '22.60\|met', '27.70|timeout')) 'it never ends'
ExpectSetup 'RESIST' (Verdict ($good[0..6] + '17.60|log|SPELL_MISSED;spell=Silence;by=Hush;to=Defias Rogue Wizard;how=RESIST', '22.00|timeout|silence', '22.00|done|hits=0')) 'resisted'
ExpectFail 'shows on' (Verdict ($good[0..6] + '17.60|cast|succeeded;spell=Silence', '22.00|timeout|silence', '22.00|done|hits=0')) 'no icon'

# --- 6.20 Polymorph
$test = '6.20'
$bear = 'log|SWING_DAMAGE;spell=Attack;by=Young Forest Bear;to=Sheepish;amount=15;crit=0'
$bolt = 'log|SPELL_DAMAGE;spell=Fireball;by=Sheepish;to=Young Forest Bear;amount=20;crit=0'
$good = '0.00|ready|Sheepish', '0.05|marks|names=', "15.00|$bolt", '15.10|met|pull', "18.00|$bear", '18.00|met|struck', "20.50|$bear", '21.00|marks|names=Polymorph', '21.00|met|sheep', '27.10|met|graze',
    "29.50|$bolt", '29.60|marks|names=', '29.60|met|broken', "31.00|$bear", '31.00|met|fights on', '60.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No blow' (Verdict ($good + "24.00|$bear")) 'the sheep bites'
ExpectFail 'Damage ends' (Verdict ((Without $good '29.60|marks*') -replace '29.60\|met', '41.00|timeout')) 'damage does not end it'
ExpectFail 'without damage' (Verdict ($good -replace '29.60\|marks', '24.00|marks')) 'it ends by itself after 3 seconds'
ExpectFail 'fights on' (Verdict ((Without $good '31.00*') + '45.00|timeout|fights on')) 'the bear stays away'
Expect 'PASS' (Verdict (@($good[0..8]) + '23.45|log|SWING_DAMAGE;spell=Attack;by=Sheepish;to=Young Forest Bear;amount=2;crit=0' + @($good[9..15] -replace '29.60\|marks', '23.50|marks'))) 'a blow of the mage ends it too'
ExpectSetup 'RESIST' (Verdict ($good[0..6] + '21.00|log|SPELL_MISSED;spell=Polymorph;by=Sheepish;to=Young Forest Bear;how=RESIST', '38.00|timeout|sheep', '38.00|done|hits=0')) 'resisted'
ExpectSetup 'not finished' (Verdict ($good[0..6] + '19.00|cast|interrupted;spell=Polymorph', '38.00|timeout|sheep', '38.00|done|hits=0')) 'the bear interrupted every cast'
ExpectFail 'shows on' (Verdict ($good[0..6] + '21.00|cast|succeeded;spell=Polymorph', '38.00|timeout|sheep', '38.00|done|hits=0')) 'no icon'

# --- 6.2 Shiv and Crippling Poison
$test = '6.2'
$good = '0.00|ready|Shiv', '0.05|marks|names=', '0.05|bound|lines=12;soulbound=1', '16.00|met|poison', '20.00|met|select', '23.00|met|quiet', '24.00|cast|succeeded;spell=Shiv', '24.05|marks|names=Crippling Poison', '24.10|met|shiv', '25.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Shiv applies' (Verdict ($good[0..6] + '32.00|timeout|shiv', '32.00|done|hits=0')) 'no poison'
$stab = 'log|SWING_DAMAGE;spell=Attack;by=Shiv;to=Theramore Combat Dummy;amount=60;crit=0'
Expect 'INCONCLUSIVE' (Verdict ($good + "24.02|$stab")) 'a swing can have done it'
Expect 'PASS' (Verdict ($good + "21.00|$stab")) 'a swing long before'
# Run 20261224-210820: the log has the poison of Shiv before the swing, all within 0,06 s. The poison of a swing comes after that swing.
$procs = 'cast|succeeded;spell=Crippling Poison'
Expect 'PASS' (Verdict ($good + "24.00|$procs" + "24.07|$stab" + "24.09|$procs")) 'the poison came before the swing'
Expect 'INCONCLUSIVE' (Verdict ($good + "24.02|$stab" + "24.03|$procs")) 'the poison came after the swing'
Expect 'INCONCLUSIVE' (Verdict ($good + "20.40|$procs" + "24.02|$stab")) 'only the poison that was put on the weapon'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '24.05\|marks', '22.00|marks')) 'poisoned before Shiv'
ExpectSetup 'RESIST' (Verdict ($good[0..6] + '24.05|log|SPELL_MISSED;spell=Crippling Poison;by=Shiv;to=Theramore Combat Dummy;how=RESIST', '32.00|timeout|shiv', '32.00|done|hits=0')) 'the poison was resisted'
ExpectSetup 'not used' (Verdict ($good[0..5] + '24.00|error|Not enough energy', '32.00|timeout|shiv', '32.00|done|hits=0')) 'no energy'
ExpectSetup 'no poison on' (Verdict ('0.00|ready|Shiv', '40.00|setup|no poison on the off hand', '40.00|done|hits=0')) 'the poison could not be applied'
ExpectFail '6.76 The weapon' (Verdict ($good -replace 'soulbound=1', 'soulbound=0')) 'D-24: a worn weapon that is not bound'
ExpectFail '6.76 The client does not ask' (Verdict ($good + '14.00|asked|BIND_ENCHANT')) 'D-24: the poison asks whether to bind it'
Expect 'PASS' (Verdict ($good + '14.00|asked|REPLACE_ENCHANT')) 'the poison of an earlier run may be replaced'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'lines=12;soulbound=1', 'lines=0;soulbound=0')) 'no tooltip'

# --- 6.5 Victory Rush
$test = '6.5'
$good = '0.00|ready|Victory', '0.05|button|usable=0;power=0;lit=0', '0.05|combat|on=1', '0.05|own|health=300', '14.00|death|Garrick Padfoot', '14.10|button|usable=1;power=0;lit=1', '14.10|met|kill', '15.00|met|next',
    '15.60|log|SPELL_DAMAGE;spell=Victory Rush;by=Victory;to=Defias Thug;amount=27;crit=0', '15.65|button|usable=0;power=0;lit=0', '15.70|met|use',
    '16.50|log|SWING_DAMAGE;spell=Attack;by=Defias Thug;to=Victory;amount=4;crit=0', '16.55|own|health=296', '18.50|log|SWING_DAMAGE;spell=Attack;by=Defias Thug;to=Victory;amount=3;crit=0', '18.55|own|health=293',
    '19.00|death|Defias Thug', '19.60|combat|on=0', '21.00|own|health=305', '19.10|button|usable=1;power=0;lit=1', '19.20|met|kill again', '39.10|button|usable=0;power=0;lit=0', '43.00|met|expire', '43.00|done|hits=0'
# Run 20261224-102910: the counterblow killed Garrick a second after the login, before the first key.
Expect 'PASS' (Verdict (@($good -replace '^14.[01]0\|', '0.98|') -replace '^15.00\|', '9.00|')) 'dead before the first key'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'dark before' (Verdict ($good -replace '0.05\|button\|usable=0;power=0;lit=0', '0.05|button|usable=1;power=0;lit=1')) 'lit before the kill'
ExpectFail 'lights up' (Verdict ($good[0..4] + '14.10|met|kill', '25.00|timeout|use', '25.00|done|hits=0')) 'a kill does nothing'
ExpectFail 'Victory Rush hits' (Verdict ($good[0..7] + '25.00|timeout|use', '25.00|done|hits=0')) 'the button does nothing'
ExpectFail 'after use' (Verdict (Without $good '15.65*')) 'still lit after use'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '15.65*') -replace '19.00\|death', '15.60|death')) 'Victory Rush was the killing blow'
ExpectFail 'by itself' (Verdict (Without $good '39.10*')) 'stays lit'
# Run 20261224-164650: a dodge does not use it up, so the script presses it again.
$dodge = '15.40|log|SPELL_MISSED;spell=Victory Rush;by=Victory;to=Defias Thug;how=DODGE'
Expect 'PASS' (Verdict ($good + $dodge)) 'dodged once, and then it hits'
ExpectSetup 'missed .DODGE' (Verdict ($good[0..7] + $dodge + '30.00|timeout|use' + '30.00|done|hits=0')) 'dodged every time'
ExpectFail 'by itself' (Verdict ($good -replace '39.10\|button', '23.10|button')) 'out after 4 seconds'
ExpectSetup 'before Victory Rush' (Verdict ($good[0..6] + '15.00|death|Defias Thug', '25.00|timeout|next', '25.00|done|hits=0')) 'the second enemy died too early'
ExpectSetup 'attacked too' (Verdict ($good + '16.00|log|SWING_DAMAGE;spell=Attack;by=Kobold Vermin;to=Victory;amount=3;crit=0')) 'somebody else joins'
# Row 6.50, in the same fight.
ExpectFail 'Stays in the fight' (Verdict ($good + '14.30|combat|on=0')) 'out of combat with an enemy that strikes'
ExpectFail 'No health back' (Verdict ($good + '17.00|own|health=308')) 'health comes back while the second one strikes'
ExpectFail 'Out of the fight' (Verdict (Without $good '19.60*')) 'combat goes on without enemies'
ExpectFail 'Health comes back' (Verdict (Without $good '21.00*')) 'no recovery after the second kill'
Expect 'INCONCLUSIVE' (Verdict (Without $good '1[68].50*')) 'the second enemy did not strike'
# Run 20261224-154925: the second enemy was of level 1, too low for experience at level 8, so its death lit nothing.
$gray = (Without (Without $good '19.10|button*') '39.10*') + '0.05|xp|now=0;max=400;level=8' + '14.05|xp|now=20;max=400;level=8'
ExpectSetup 'no experience' (Verdict $gray) 'the second kill was worth nothing'
ExpectFail 'by itself' (Verdict ($gray + '19.05|xp|now=30;max=400;level=8')) 'a kill that was worth something does not light it'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '1[68].55*') '21.00*')) 'no health was missing'

# --- 6.7 An enemy runs away, and 6.14 the same enemy runs again after its respawn
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Razormane Water Seeker;to=Runaway;amount=12;crit=0'
$run = '0.00|ready|Runaway', '0.05|near|ten=1', '3.00|enemy|health=100;dead=0', "20.00|$blow", '30.00|enemy|health=14;dead=0', '30.00|met|low', '31.50|near|ten=0', '31.50|met|runs', '39.00|near|ten=1', "42.00|$blow", '42.00|met|returns', '60.00|done|hits=0'
foreach ($test in '6.7', '6.14') {
    $good = @('0.00|previous|character=Runaway;active=nil;killed=Razormane Water Seeker') + $run
    Expect 'PASS' (Verdict $good) 'good record'
    ExpectFail 'runs away' (Verdict ($good[0..6] + "33.00|$blow", '45.00|timeout|runs', '45.00|done|hits=0')) 'it fights on'
    ExpectFail 'No blow' (Verdict ($good + "36.00|$blow")) 'it strikes while it runs'
    ExpectFail 'comes back' (Verdict ((Without $good '42.00*') + '61.50|timeout|returns')) 'it stays away'
    # Run 20261224-132055: it struck on at 5% until the character was dead, and the way to the graveyard counted as its flight.
    $killed = $good[0..6] + "31.00|$blow", "33.00|$blow", "35.00|$blow", "49.40|$blow", '49.40|death|Runaway', '49.41|near|ten=0'
    ExpectFail 'runs away' (Verdict $killed) 'the character died, not the enemy ran'
    Expect 'INCONCLUSIVE' (Verdict ($good[0..6] + "31.00|$blow", '31.50|death|Runaway', '31.51|near|ten=0')) 'the character died too soon to tell'
    ExpectSetup 'died' (Verdict ($good[0..6] + '30.50|enemy|health=0;dead=1', '45.00|timeout|runs', '45.00|done|hits=0')) 'the last blow killed it'
}
ExpectSetup 'run 6.7 first' (Verdict $run) 'no first fight known'
ExpectSetup 'run 6.7 first' (Verdict ($good -replace 'killed=Razormane Water Seeker', 'killed=nil')) 'it lived on after the first fight'
$test = '6.7'
Expect 'PASS' (Verdict $run) 'the first fight needs no earlier one'
$test = '6.7-logger'
$logger = $run -replace 'Runaway', 'Mender' -replace 'Razormane Water Seeker', 'Venture Co. Logger'
Expect 'PASS' (Verdict ($logger + '30.00|emote|by=Venture Co. Logger;text=%s attempts to run away in fear!')) 'the other enemy'
# Run 20261224-151557: it said that it ran and struck nobody for 10 seconds, but it stayed within 10 yards.
$swing = $blow -replace 'Runaway', 'Mender' -replace 'Razormane Water Seeker', 'Venture Co. Logger'
$near = $logger[0..2] + "56.70|$swing" + '57.10|emote|by=Venture Co. Logger;text=%s attempts to run away in fear!' + '59.60|met|low' + "67.10|$swing" + '67.10|met|returns' + '67.10|done|hits=0'
Expect 'INCONCLUSIVE' (Verdict $near) 'it stops fighting and stays near'
ExpectFail 'runs away' (Verdict ($near + "58.70|$swing" + "60.70|$swing" + "62.70|$swing")) 'it only says so'

# --- 6.29 at level 40: enough armor for five applications
$test = '6.29'
$good = '0.00|ready|Sundered', '0.05|debuffs|names=', '0.05|armor|now=600;stacks=0', '1.00|buffs|names=Devotion Aura/Seal of Righteousness', '1.00|met|aura',
    '12.00|debuffs|names=Sunder Armor', '12.00|armor|now=510;stacks=1', '22.00|armor|now=420;stacks=2', '32.00|armor|now=330;stacks=3', '42.00|armor|now=240;stacks=4', '52.00|armor|now=150;stacks=5',
    '80.00|met|kill', '92.00|debuffs|names=', '92.00|armor|now=600;stacks=0', '92.05|met|whole', '93.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'five applications'
ExpectFail 'takes 90' (Verdict ($good + '13.50|armor|now=600;stacks=1')) 'the seal gives the armor back'
ExpectSetup 'no Seal' (Verdict ($good -replace '/Seal of Righteousness', '')) 'without the seal it proves too little'
# Run 20261224-005341 had 341, 251, 161 and then 0: the third application took 270 more, or an armor aura was lost.
ExpectFail 'takes 90' (Verdict ($good -replace 'now=330;stacks=3', 'now=240;stacks=3')) 'the third application takes too much'
ExpectFail 'takes 90' (Verdict ($good -replace 'now=330;stacks=3', 'now=0;stacks=3')) 'no armor at the third application'
Expect 'INCONCLUSIVE' (Verdict ($good[0..7] + '80.00|met|kill', '92.00|debuffs|names=', '92.00|armor|now=600;stacks=0', '93.60|done|hits=0')) 'the third application was not measured'
# Run 20261224-100750: twelve seconds without the aura counted as the armor before, longer than the time with it.
$late = $good -replace '^1.00\|', '9.00|' -replace '0.05\|armor\|now=600', '0.05|armor|now=100'
$late = $late[0..2] + '9.00|armor|now=600;stacks=0' + $late[3..($late.Count - 1)]
Expect 'PASS' (Verdict $late) 'the aura came late'
ExpectFail 'takes 90' (Verdict ($late -replace 'now=420', 'now=510')) 'the aura came late and the second application adds nothing'
$again = $good + '92.80|debuffs|names=Sunder Armor' + '92.80|armor|now=510;stacks=1'
Expect 'PASS' (Verdict $again) 'the armor was back, then the Digger applied it again'
ExpectFail 'old armor' (Verdict ($again -replace '92.00\|armor\|now=600', '92.00|armor|now=510')) 'the armor was not back before the next application'

# --- 6.46 An enemy that calls others
$test = '6.46'
$before = '0.00|ready|Bodyguard', '0.05|combat|on=0', '0.05|who|name=none', '3.00|met|alone', '7.00|met|walk', '8.00|combat|on=1', '8.50|log|SWING_DAMAGE;spell=Attack;by=Defias Dockworker;to=Bodyguard;amount=9;crit=0',
    '9.00|death|Defias Dockworker', '10.00|death|Defias Dockworker', '11.00|death|Defias Dockworker', '11.00|met|workers', '12.00|combat|on=0', '13.50|met|rest'
$n = $before.Count
$good = $before + '16.00|who|name=Defias Dockmaster', '16.00|met|select', '19.00|combat|on=1',
    '19.10|log|SWING_MISSED;spell=Attack;by=Bodyguard;to=Defias Dockmaster;how=MISS', '19.10|met|pull', '22.50|foe|n=1;guid=0xF130001AD2000001', '22.90|foe|n=2;guid=0xF130001AD2000002',
    '23.60|foe|n=3;guid=0xF130001AD2000003', '23.60|met|come', '27.70|met|stay', '27.70|done|hits=0'
$ends = '39.10|timeout|come', '39.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Three' (Verdict ($good[0..($n + 4)] + $ends)) 'nobody comes'
ExpectFail 'Three' (Verdict ($good[0..($n + 6)] + $ends)) 'only two come'
ExpectFail 'No more' (Verdict ($good + '25.00|foe|n=4;guid=0xF130001AD2000004')) 'a fourth one'
ExpectFail 'after the pull' (Verdict ($good -replace '^22.50\|', '19.60|')) 'one was there at once'
ExpectFail 'after the pull' (Verdict ($good -replace '^22.50\|', '33.00|' -replace '^22.90\|', '33.10|' -replace '^23.60\|', '33.20|' -replace '^27.70\|', '37.00|')) 'they come much too late'
ExpectSetup 'earlier fight' (Verdict ($good + '12.00|who|name=Defias Bodyguard')) 'bodyguards of the last run'
ExpectSetup 'still in the fight' (Verdict (Without (Without $good '12.00|combat*') '19.00|combat*')) 'the Dockworkers go on when the Dockmaster comes'
ExpectSetup 'attacked before' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Defias Dockworker;to=Bodyguard;amount=9;crit=0')) 'a fourth Dockworker'
ExpectSetup 'did not come' (Verdict ($before[0..4] + '50.00|setup|the three Dockworkers did not come', '50.00|done|hits=0')) 'killed less than five minutes ago'
ExpectSetup 'died' (Verdict ($good[0..($n + 4)] + '20.10|death|Defias Dockmaster' + $ends)) 'the Dockmaster died before his call'
ExpectSetup 'did not fight' (Verdict (Without $good '*|log|*')) 'the fight began with somebody else'
ExpectSetup 'no Dockmaster' (Verdict ($before + '54.00|setup|no Dockmaster', '54.00|done|hits=0')) 'he is not there'
Expect 'INCONCLUSIVE' (Verdict ($good[0..($n + 5)] + '24.00|setup|the character died', '24.00|done|hits=0')) 'dead before all had struck'

# --- 7.1 Shadowfang Keep: the scene at the entrance
$test = '7.1'
$one = 'I have changed my mind loyal servants, you do not need to bring the prisoner all the way to my study, I will deal with him here and now.'
$two = 'Vincent!  You and your pathetic ilk will find no more success in routing my sons and I than those beggardly remnants of the Kirin Tor.'
$three = 'If you will not serve my Master with your sword and knowledge of his enemies...'
$four = 'Your moldering remains will serve ME as a testament to what happens when one is foolish enough to trespass in my domain!'
$start = '0.00|ready|Shadowfang', '0.05|inside|on=0;zone=Silverpine Forest', '0.05|who|name=none', '18.00|inside|on=1;zone=Shadowfang Keep', '18.00|met|enter', '24.00|met|closer', '25.00|who|name=Deathstalker Vincent', '25.00|met|vincent'
$comes = '29.30|who|name=Arugal', '29.30|met|appears'
$speech = "32.40|said|by=Arugal;text=$one", "37.90|said|by=Arugal;text=$two", "42.40|said|by=Arugal;text=$three", "47.90|said|by=Arugal;text=$four"
$goes = '47.90|met|speech', '50.80|who|name=none', '50.80|met|leaves', '51.90|met|after', '51.90|done|hits=0'
$good = $start + $comes + $speech + $goes
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'leaves' (Verdict ($good -replace '^50.80\|', '52.40|')) 'his spell does not take him away, only the end of the scene does'
ExpectFail 'four lines' (Verdict (Without $good '*If you will not*')) 'one line is missing'
ExpectFail 'four lines' (Verdict ($good + "40.00|said|by=Arugal;text=$two")) 'one line twice'
ExpectFail 'four lines' (Verdict ($start + $comes + $speech[0] + "37.90|said|by=Arugal;text=$three" + "42.40|said|by=Arugal;text=$two" + $speech[3] + $goes)) 'wrong order'
ExpectFail 'time between' (Verdict ($good -replace '^37.90\|', '33.00|')) 'the second line comes at once'
ExpectFail 'before he speaks' (Verdict ($good -replace '^29.30\|', '33.40|')) 'he appears after his first line'
ExpectFail 'leaves' (Verdict ($start + $comes + $speech + $goes[0] + '62.90|timeout|leaves' + '62.90|done|hits=0')) 'he stays'
ExpectFail 'leaves' (Verdict ($good -replace '^50.80\|', '48.30|')) 'he is gone at once'
ExpectFail 'before he speaks' (Verdict ($start + '55.00|timeout|appears' + '55.00|done|hits=0')) 'no scene at all'
ExpectSetup 'no line' (Verdict ($start + $comes + '69.30|timeout|speech' + '69.30|done|hits=0')) 'he is there, but nothing was heard: perhaps too far'
ExpectSetup 'portal' (Verdict ($start[0..2] + '40.00|setup|the portal did not work', '40.00|done|hits=0')) 'did not get in'
ExpectSetup 'not close' (Verdict ($start[0..5] + '39.00|setup|not close enough to the scene', '39.00|done|hits=0')) 'the walk went wrong'
if (@((Verdict $good).Checks | Where-Object Check -match 'received the cast').Count) { throw '7.1 casts nothing' }

$test = '7.1-again'
$good = '0.00|previous|character=Shadowfang;active=nil;killed=nil;said=4;minutes=2', '0.00|ready|Shadowfang', '0.05|inside|on=1;zone=Shadowfang Keep', '0.05|who|name=none', '13.00|who|name=Deathstalker Vincent', '13.00|met|vincent', '43.10|met|quiet', '43.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'says nothing' (Verdict ($good + "14.40|said|by=Arugal;text=$one")) 'the speech again'
ExpectFail 'does not appear' (Verdict ($good + '14.00|who|name=Arugal')) 'he appears again'
Expect 'PASS' (Verdict ($good + '20.00|said|by=Landen Stilwell;text=Hello')) 'somebody else speaks'
ExpectSetup 'run 7.1 first' (Verdict ($good -replace 'said=4', 'said=2')) 'the first visit was cut short'
ExpectSetup 'run 7.1 first' (Verdict (Without $good '*previous*')) 'no first visit'
ExpectSetup 'run 7.1 first' (Verdict ($good -replace 'said=4', 'said=nil')) 'another test came between'
ExpectSetup 'half an hour' (Verdict ($good -replace 'minutes=2', 'minutes=31')) 'the dungeon starts over after half an hour'
ExpectSetup 'not in the dungeon' (Verdict ($good -replace 'on=1;zone=Shadowfang Keep', 'on=0;zone=Silverpine Forest')) 'outside'
ExpectSetup 'not in sight' (Verdict ($good[0..3] + '20.00|setup|Vincent is not in sight', '20.00|done|hits=0')) 'too far to notice a scene'
Expect 'INCONCLUSIVE' (Verdict ($good[0..5] + '20.00|done|hits=0')) 'the wait was cut short'

# --- 7.10 Archmage Arugal from a distance
$test = '7.10'
function Bolts([double[]] $starts, [double] $cast = 3) {
    foreach ($at in $starts) { [string]::Format([cultureinfo]::InvariantCulture, '{0:0.00}|caster|start;spell=Void Bolt;id=7588', $at); [string]::Format([cultureinfo]::InvariantCulture, '{0:0.00}|log|SPELL_DAMAGE;spell=Void Bolt;by=Archmage Arugal;to=Shadowport;amount=240;crit=0', $at + $cast) }
}
$begin = '0.00|ready|Shadowport', '0.05|melee|near=0', '0.05|combat|on=0', '14.00|target|health=100', '14.00|melee|near=1', '14.00|met|select', '16.00|combat|on=1', '16.00|met|pull'
$bolts = @(Bolts 16.1, 20.0, 23.9, 27.0, 31.0, 35.2)
$away = '40.05|melee|near=0', '40.05|met|port'
$end = '48.10|met|after', '48.10|done|hits=0'
$stairs = $away + @(Bolts 40.6, 44.5) + $end
$good = $begin + $bolts + $stairs
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($begin + $bolts + $away + '42.25|melee|near=1' + @(Bolts 42.8, 46.5) + $end)) 'by the upper ledge back to his first place'
ExpectFail 'too soon' (Verdict ($good + '40.60|melee|near=1')) 'he is back at once'
ExpectFail 'too soon' (Verdict (@($good -replace '^48.10', '70.00') + '60.00|melee|near=1')) 'he leaves the stairs after 20 seconds'
Expect 'PASS' (Verdict ($begin + @(Bolts 16.1, 20.0, 23.9, 27.0, 31.0, 35.2, 39.0, 43.0, 47.0) + '52.05|melee|near=0' + '52.05|met|port' + @(Bolts 52.6, 56.5) + '60.10|met|after' + '60.10|done|hits=0')) 'the first roll was his own place'
ExpectFail 'not before' (Verdict ($begin + @(Bolts 16.1, 20.0, 23.9, 27.0, 31.0) + '35.55|melee|near=0' + @(Bolts 36.1, 40.0) + '43.60|done|hits=0')) 'after 19 seconds'
Expect 'INCONCLUSIVE' (Verdict (Without $good '40.05|melee*')) 'no jump seen'
ExpectFail 'every 3 to 5' (Verdict ($begin + @(Bolts 16.1, 20.0, 29.0, 33.0, 36.2) + $stairs)) 'nine seconds without a bolt'
ExpectFail 'takes 3 seconds' (Verdict ($begin + @(Bolts 16.1, 20.0, 23.9, 27.0, 31.0, 35.2 1.5) + $stairs)) 'cast in half the time'
$cut = $begin + $bolts + '38.60|caster|start;spell=Void Bolt;id=7588' + $away + @(Bolts 43) + $end
Expect 'PASS' (Verdict $cut) 'a running bolt is cut off'
ExpectFail 'stops the running' (Verdict ($cut + '41.60|log|SPELL_DAMAGE;spell=Void Bolt;by=Archmage Arugal;to=Shadowport;amount=240;crit=0')) 'the running bolt goes on'
ExpectFail 'goes on from' (Verdict ($begin + $bolts + $away + $end)) 'no bolt from the new place'
ExpectSetup 'chance' (Verdict ($begin + $bolts + '106.00|setup|no teleport within 90 seconds: that can be chance' + '106.00|done|hits=0')) 'no teleport is no failure'
ExpectSetup 'no Arugal' (Verdict ($begin[0..2] + '44.00|setup|no Arugal in sight' + '44.00|done|hits=0')) 'he is not there'
ExpectSetup 'died' (Verdict ($begin + $bolts + '38.00|setup|the character died' + '38.00|done|hits=0')) 'the priest died'
ExpectSetup 'attacked too' (Verdict ($good + '30.00|log|SWING_DAMAGE;spell=Attack;by=Son of Arugal;to=Shadowport;amount=20;crit=0')) 'somebody from the hall below'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*start;spell=Void*')) 'the client logs no start of a cast'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|melee|*')) 'the range is unknown'

# --- 2.5b The cooldown of a Healthstone
$test = '2.5-cooldown'
$good = '0.00|ready|Lifetap', '0.05|stone|seconds=-1', '0.05|stonelist|seconds=0', '0.05|own|health=6000', '15.00|stone|seconds=0', '15.00|met|stone', '17.00|own|health=5400', '19.00|own|health=4800', '19.00|met|hurt',
    '21.00|own|health=6000', '21.05|stone|seconds=-1', '21.05|stonelist|seconds=120', '21.05|met|eaten', '27.00|stone|seconds=120', '27.00|met|another', '28.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'cooldown of 2 minutes' (Verdict ($good -replace 'seconds=120', 'seconds=0')) 'the next stone has no cooldown'
$got = Verdict ($good -replace '27.00.stone.seconds=120', '27.00|stone|seconds=0')
ExpectFail 'cooldown of 2 minutes' $got 'D-21: only the client itself knows of it'
if (@($got.Checks | Where-Object { $_.Seen -match '0 s on the icon, the client keeps 120 s' }).Count -ne 1) { throw '2.5-cooldown does not tell where the cooldown got lost' }
ExpectFail 'cooldown of 2 minutes' (Verdict ($good -replace 'seconds=120', 'seconds=30')) 'half a minute'
ExpectFail 'heals' (Verdict ($good -replace '^21.00.own.health=6000', '21.00|own|health=4810')) 'the stone does nothing'
ExpectSetup 'earlier run' (Verdict ($good -replace '^15.00.stone.seconds=0', '15.00|stone|seconds=120')) 'a cooldown was going already'
ExpectSetup 'not used: You' (Verdict ($good[0..8] + '20.00|error|You cannot do that yet' + '31.00|timeout|eaten' + '31.00|done|hits=0')) 'the stone was refused'
ExpectSetup 'no second' (Verdict ($good[0..12] + '46.00|setup|no second Healthstone' + '46.00|done|hits=0')) 'no shards left'

# --- 2.7b, 2.8a and 2.8b Spells that make others ready
$test = '2.7-preparation'
$good = '0.00|ready|Shiv', '0.05|cooldown4|tenths=0', '0.05|cooldown5|tenths=0', '0.05|cooldown6|tenths=0', '0.10|met|free', '14.00|cooldown5|tenths=3000', '16.00|cooldown6|tenths=3000', '16.00|met|used',
    '18.00|cast|succeeded;spell=Preparation', '18.05|cooldown4|tenths=6000', '18.05|cooldown5|tenths=10', '18.05|cooldown6|tenths=10', '18.05|met|reset', '19.00|cooldown5|tenths=0', '19.00|cooldown6|tenths=0', '19.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Button 6 is ready' (Verdict (Without $good '1[89]*cooldown6*')) 'Evasion still waits'
ExpectFail 'Button 5 is ready' (Verdict (Without $good '1[89]*cooldown5*')) 'Sprint still waits'
ExpectFail 'itself has' (Verdict (Without $good '18*cooldown4*')) 'Preparation has no cooldown'
ExpectSetup 'earlier run' (Verdict ('0.00|ready|Shiv', '0.05|cooldown4|tenths=6000', '8.00|setup|a cooldown of an earlier run is still going', '8.00|done|hits=0')) 'second run too soon'
ExpectSetup 'not cast' (Verdict ($good[0..7] + '26.00|setup|Preparation was not cast' + '26.00|done|hits=0')) 'refused'
Expect 'INCONCLUSIVE' (Verdict (Without $good '14.00|cooldown5*')) 'the clock of Sprint was not seen'
# Run 20261224-154210: the next key came a quarter of a second after the last cooldown.
Expect 'PASS' (Verdict ($good -replace '^16.00\|cooldown6', '17.75|cooldown6')) 'Evasion just before Preparation'
$test = '2.8-coldsnap'
$good = $good -replace 'Shiv', 'Coldsnap' -replace 'Preparation', 'Cold Snap' -replace 'cooldown4', 'cooldownX' -replace 'cooldown5', 'cooldown2' -replace 'cooldown6', 'cooldown4' -replace 'cooldownX', 'cooldown5'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Button 4 is ready' (Verdict (Without $good '1[89]*cooldown4*')) 'Icy Veins still waits'
$test = '2.8-readiness'
$good = (Without $good '*cooldown2*') -replace 'Coldsnap', 'Readiness' -replace 'Cold Snap', 'Readiness' -replace 'cooldown5', 'cooldown6'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Button 4 is ready' (Verdict (Without $good '1[89]*cooldown4*')) 'Rapid Fire still waits'

# --- 4.1 to 4.3 Experience
$test = '4.1'
$good = '0.00|ready|Rare', '0.05|xp|now=0;max=2100;level=4', '14.00|met|summon', '16.00|target|health=100', '16.00|enemy|health=100;dead=0', '16.00|met|select',
    '18.00|log|RANGE_DAMAGE;spell=Auto Shot;by=Rare;to=Blackmoss the Fetid;amount=9;crit=0', '18.05|enemy|health=97;dead=0', '18.05|met|first blow', '19.60|ally|SWING_DAMAGE;spell=Attack;by=Helper;to=Blackmoss the Fetid', '19.60|met|assist', '22.00|enemy|health=0;dead=1', '22.00|death|Blackmoss the Fetid', '22.10|xp|now=6;max=2100;level=4', '22.10|met|kill', '24.60|met|after', '24.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives 6' (Verdict ($good -replace 'now=6', 'now=3')) 'as much as an ordinary enemy'
ExpectFail 'gives 6' (Verdict (Without $good '*now=6*')) 'nothing'
ExpectSetup 'struck first' (Verdict ($good + '17.00|enemy|health=60;dead=0')) 'the companion was first'
ExpectSetup 'did not hurt' (Verdict (Without $good '*|log|RANGE_DAMAGE*')) 'only the companion struck'
ExpectSetup 'nothing died' (Verdict (Without $good '*|death|*')) 'it did not die'
ExpectSetup 'character died' (Verdict ($good[0..8] + '20.00|setup|the character died' + '20.00|done|hits=0')) 'the character died'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'now=6;max=2100;level=4', 'now=2;max=2800;level=5')) 'a new level'
# 6.149, D-31: the companion stood behind the hill.
$still = $good[0..8] + '30.10|timeout|assist' + '30.10|done|hits=0'
ExpectFail '6.149' (Verdict $still) 'the companion stands still'
ExpectFail '6.149' (Verdict ($still -replace 'RANGE_DAMAGE(.*)amount=9;crit=0', 'RANGE_MISSED$1amount=0;crit=0' -replace '18.05\|enemy\|health=97', '18.05|enemy|health=100')) 'also after a shot that missed'
ExpectFail '6.149' (Verdict (($good -replace '^19.60', '25.00') -replace '^(22|24).(\d\d)\|', '27.$2|')) 'it comes too late'
Expect 'PASS' (Verdict ($good -replace 'RANGE_DAMAGE(.*)amount=9;crit=0', 'RANGE_MISSED$1amount=0;crit=0')) 'the shot missed'
ExpectSetup 'the character died' (Verdict ($good[0..8] + '20.00|setup|the character died' + '20.00|done|hits=0')) 'the character died first'
$test = '4.2'
$good = @($good | Where-Object { $_ -notmatch 'Helper|assist' }) -replace 'Rare', 'Elite' -replace 'Blackmoss the Fetid', 'Old Icebeard' -replace 'RANGE_DAMAGE;spell=Auto Shot', 'SPELL_DAMAGE;spell=Fireball' -replace 'now=6', 'now=9'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '24.00|death|Riverpaw Runt' + '24.10|xp|now=12;max=2100;level=4')) 'a gnoll dies later'
ExpectFail 'gives 9' (Verdict ($good -replace 'now=9', 'now=3')) 'as much as an ordinary enemy'
ExpectSetup 'Runt died first' (Verdict ($good + '21.00|death|Riverpaw Runt' + '21.10|xp|now=3;max=2100;level=4')) 'a gnoll dies first'
ExpectSetup 'at the same time' (Verdict ($good + '22.50|death|Riverpaw Runt')) 'two at once'
$test = '4.3'
$good = $good -replace 'Elite', 'Ordinary' -replace 'Old Icebeard', 'Riverpaw Runt' -replace 'now=9', 'now=3'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives 3' (Verdict ($good -replace 'now=3', 'now=9')) 'as much as an elite'

# --- 6.7b The Logger runs away
$test = '6.7-logger'
$good = '0.00|ready|Mender', '1.00|enemy|health=100;dead=0', '14.00|target|health=100', '14.00|met|select', '18.00|near|ten=1', '18.00|log|SWING_DAMAGE;spell=Attack;by=Venture Co. Logger;to=Mender;amount=32;crit=0', '18.00|met|fight',
    '60.00|enemy|health=14;dead=0', '60.00|met|low', '62.00|near|ten=0', '62.00|met|runs', '72.00|log|SPELL_DAMAGE;spell=Throw;by=Venture Co. Logger;to=Mender;amount=20;crit=0', '72.00|met|returns', '90.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record, it comes back with a throw'
ExpectFail 'runs away' (Verdict ($good[0..8] + '72.00|timeout|runs' + '72.00|done|hits=0')) 'it stays'
ExpectFail 'No blow' (Verdict ($good + '64.00|log|SWING_DAMAGE;spell=Attack;by=Venture Co. Logger;to=Mender;amount=32;crit=0')) 'it strikes while it runs'
ExpectFail 'comes back' (Verdict ($good[0..10] + '92.00|timeout|returns' + '92.00|done|hits=0')) 'it stays away'
ExpectSetup 'died before' (Verdict ($good[0..8] + '61.00|enemy|health=0;dead=1' + '72.00|timeout|runs' + '72.00|done|hits=0')) 'it died too soon'

# --- 6.12 In combat
$test = '6.12'
$swing = 'log|SWING_DAMAGE;spell=Attack;by=Venture Co. Logger;to=Brawler;amount=32;crit=0'
$good = '0.00|ready|Brawler', '0.05|combat|on=0', '0.05|icon|on=0', '14.00|target|health=100', '14.00|met|select', '18.00|combat|on=1', '18.00|icon|on=1', "18.20|$swing", '18.20|met|fight',
    '20.00|error|You can''t logout now', '20.00|met|refused', '36.00|enemy|health=0;dead=1', '36.20|combat|on=0', '36.20|icon|on=0', '36.20|met|kill', '43.20|met|calm', '43.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'swords appear' (Verdict (Without $good '*icon|on=1')) 'no swords'
ExpectFail 'swords appear' (Verdict ($good -replace '^18.00.icon', '20.00|icon')) 'the swords come late'
$asked = '{"packets":[{"who":"Brawler","dir":"C2S","opcode":75,"name":"CMSG_LOGOUT_REQUEST","len":0}]}'
ExpectFail 'logout is refused' (Verdict ($good[0..8] + '25.20|timeout|refused' + '25.20|done|hits=0') -packets $asked) 'the logout is allowed'
Expect 'INCONCLUSIVE' (Verdict ($good[0..8] + '25.20|timeout|refused' + '25.20|done|hits=0')) 'the server never got the question'
Expect 'PASS' (Verdict ($good -replace 'error.You can.t logout', 'chat|You can''t logout')) 'the words come in the chat'
ExpectFail 'go away' (Verdict (Without $good '36.20|icon*')) 'the swords stay'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*dead=1')) 'nothing tells when it died'
ExpectFail 'go away' (Verdict ($good -replace '^36.20.icon', '43.00|icon')) 'the swords go late'
ExpectSetup 'attacked too' (Verdict ($good + '19.00|log|SWING_DAMAGE;spell=Attack;by=Prowler;to=Brawler;amount=3;crit=0')) 'a second enemy'
ExpectSetup 'before the test' (Verdict ($good + '10.00|combat|on=1')) 'already in combat'
ExpectSetup 'did not attack' (Verdict ($good[0..4] + '54.00|setup|the Logger did not attack' + '54.00|done|hits=0')) 'no attack'

# --- 6.13a The Servant stays at 1 health
$test = '6.13'
$mine = 'log|SWING_DAMAGE;spell=Attack;by=Shackle;to=Servant of Allistarj;amount=400;crit=0'; $his = 'log|SWING_DAMAGE;spell=Attack;by=Servant of Allistarj;to=Shackle;amount=120;crit=0'
$good = '0.00|ready|Shackle', '30.00|enemy|health=100;dead=0', "31.00|$mine", '31.00|met|fight', "62.00|$mine", '62.05|enemy|health=1;dead=0', '62.05|met|floor', "65.80|$mine", "66.00|$his", "69.60|$mine", "72.00|$his", '76.10|met|beyond', '76.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'do not kill' (Verdict ($good[0..4] + '62.05|enemy|health=0;dead=1' + '151.00|timeout|floor' + '151.00|done|hits=0')) 'dies at once'
ExpectFail 'do not kill' (Verdict ($good + '66.00|enemy|health=0;dead=1')) 'dies of a later blow'
ExpectFail 'stays at 1' (Verdict ($good + '66.00|enemy|health=100;dead=0')) 'whole again'
ExpectFail 'goes on striking' (Verdict (Without $good '*by=Servant*')) 'it stands still'
Expect 'INCONCLUSIVE' (Verdict ($good[0..4] + '151.00|timeout|floor' + '151.00|done|hits=0')) 'not low in time'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^6[59]\.\d+.log.SWING_DAMAGE', '65.00|log|SWING_MISSED')) 'no blow landed at 1 health'

# --- 6.15 A caster keeps its distance
$test = '6.15'
$bolt = 'log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Keepaway;amount=20;crit=0'; $staff = 'log|SWING_DAMAGE;spell=Attack;by=Defias Rogue Wizard;to=Keepaway;amount=9;crit=0'
$good = '0.00|ready|Keepaway', '14.00|near|ten=0', '14.00|mana|percent=100', '14.00|met|select', '18.00|met|pull', "21.00|$bolt", '21.00|mana|percent=88', "25.00|$bolt", '25.00|mana|percent=76', "29.00|$bolt", '45.00|mana|percent=4',
    '49.00|near|ten=1', "50.00|$staff", '50.00|met|drained', '60.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'keeps its distance' (Verdict ($good -replace '^49.00', '23.00')) 'it walks up at once'
ExpectFail 'shoots Frostbolts' (Verdict (Without $good '*spell=Frostbolt*')) 'it never shoots'
ExpectFail 'then walks|Then it walks' (Verdict ($good[0..10] + '218.00|timeout|drained' + '218.00|done|hits=0')) 'it stands there without mana'
ExpectFail '17 to 26' (Verdict ($good -replace 'spell=Frostbolt;by=Defias Rogue Wizard;to=Keepaway;amount=20', 'spell=Frostbolt;by=Defias Rogue Wizard;to=Keepaway;amount=52')) '6.242 as strong as from a level 20'
$late = (Without $good "2?.00|$bolt") + (21, 25, 29 | ForEach-Object { "$_.00|log|SPELL_MISSED;spell=Frostbolt;by=Defias Rogue Wizard;to=Keepaway;how=RESIST" })
Expect 'INCONCLUSIVE' (Verdict ($late + "52.00|$bolt" + "54.00|$bolt")) '6.242 two that hit are too few'
Expect 'PASS' (Verdict ($late + "52.00|$bolt" + "54.00|$bolt" + "56.00|$bolt")) '6.242 those after the first blow count too'
ExpectFail '17 to 26' (Verdict ($late + "52.00|$bolt" + "54.00|$bolt" + "56.00|$($bolt -replace 'amount=20', 'amount=52')")) '6.242 a strong one after the first blow'
ExpectFail 'cost mana' (Verdict ((Without $good '*|mana|*') + '14.00|mana|percent=100')) 'the mana stays'
$flies = '27.00|log|SPELL_MISSED;spell=Frostbolt;by=Defias Rogue Wizard;to=Keepaway;how=RESIST'
if (!@((Verdict ($good + $flies)).Checks | Where-Object { $_.Check -like '6.367*' -and $_.Result -eq 'pass' }).Count) { throw '6.15 6.367 : a resisted Frostbolt is in the log' }
Expect 'INCONCLUSIVE' (Verdict ($good[0..9] + '218.00|timeout|drained' + '218.00|done|hits=0')) 'it had mana left at the end'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^14.00.near.ten=0', '14.00|near|ten=1')) 'it stood close by'
ExpectSetup 'attacked too' (Verdict ($good + '30.00|log|SWING_DAMAGE;spell=Attack;by=Defias Bandit;to=Keepaway;amount=9;crit=0')) 'a second enemy'

# --- 6.17 The Mystic heals the Enforcer
$test = '6.17'
$good = '0.00|ready|Ogreheal', '14.00|met|select', "20.00|log|SPELL_DAMAGE;spell=Lightning Bolt;by=Mo'grosh Mystic;to=Ogreheal;amount=20;crit=0", '20.00|met|mystic', '40.00|enemy|health=100;dead=0', '45.00|enemy|health=59;dead=0', '45.00|met|wound',
    "47.50|heal|spell=Healing Wave;to=Mo'grosh Enforcer;amount=140", '47.60|enemy|health=80;dead=0', '47.60|met|heal', '53.60|met|after', '53.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
$none = $good[0..6] + '65.00|timeout|heal' + '65.00|done|hits=0'
ExpectFail 'heals the wounded' (Verdict $none) 'no heal'
ExpectFail 'heals the wounded' (Verdict ($none + "50.00|heal|spell=Healing Wave;to=Mo'grosh Mystic;amount=140")) 'it heals only itself'
ExpectFail '129 or more' (Verdict ($good -replace 'amount=140', 'amount=60')) 'a small heal'
ExpectFail 'health rises' (Verdict (Without $good '*health=80*')) 'the bar does not move'
ExpectFail 'Once' (Verdict ($good + "50.50|heal|spell=Healing Wave;to=Mo'grosh Enforcer;amount=140")) 'a second heal'
ExpectSetup 'before it could be healed' (Verdict ($none + '46.00|enemy|health=0;dead=1')) 'the Enforcer died'
ExpectSetup 'not wounded' (Verdict ($good[0..4] + '75.00|setup|the Enforcer was not wounded' + '75.00|done|hits=0')) 'the spell did nothing'

# --- 6.21 Sap and Gouge
$test = '6.21'
$dagger = 'log|SWING_DAMAGE;spell=Attack;by=Sapper;to=Defias Rogue Wizard;amount=11;crit=0'; $staff = 'log|SWING_DAMAGE;spell=Attack;by=Defias Rogue Wizard;to=Sapper;amount=9;crit=0'
$good = '0.00|ready|Sapper', '0.05|combat|on=0', '0.05|marks|names=', '16.00|met|stealth', '40.00|met|reach', '40.00|step|sap', '41.00|cast|succeeded;spell=Sap', '41.10|marks|names=Sap', '41.10|met|sap', '46.10|met|still',
    "48.00|$dagger", '48.10|marks|names=', '48.10|met|wake', '48.10|combat|on=1', "50.00|$staff", '50.00|met|fights', '50.00|step|again', '52.00|error|You must be in stealth mode', '52.00|met|again',
    '55.00|cast|succeeded;spell=Gouge', '55.10|marks|names=Gouge', '55.10|met|gouge', '57.00|met|quiet', "58.00|$dagger", '58.10|marks|names=', '58.10|met|slap', "60.00|$staff", '80.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Sap shows' (Verdict (Without $good '41.10|marks*')) 'Sap does nothing'
# Run 20261224-212655 (D-29): the client refuses Sap although the buff Stealth is on and no fight has begun.
$hidden = '0.00|ready|Sapper', '0.05|combat|on=0', '0.05|marks|names=', '0.05|buffs|names=', '12.10|buffs|names=Stealth', '12.10|met|stealth', '40.00|met|reach', '40.00|step|sap', '40.20|error|You must be in stealth mode.', '40.20|cast|failed;spell=Sap', '48.00|timeout|sap', '48.00|done|hits=0'
ExpectFail 'can be used in Stealth' (Verdict $hidden) 'the client does not know that it is in Stealth'
Expect 'INCONCLUSIVE' (Verdict (Without $hidden '12.10|buffs*')) 'refused without Stealth'
Expect 'INCONCLUSIVE' (Verdict ($hidden + '30.00|buffs|names=')) 'Stealth was over before Sap'
ExpectSetup 'saw the rogue' (Verdict ($hidden + '39.00|combat|on=1')) 'the fight had begun'
Expect 'INCONCLUSIVE' (Verdict ($hidden -replace 'You must be in stealth mode.', 'Out of range.')) 'refused for another reason'
ExpectFail 'nothing during Sap' (Verdict ($good + "44.00|$staff")) 'it strikes under Sap'
ExpectFail 'blow ends Sap' (Verdict ($good -replace '^48.10.marks', '51.00|marks')) 'Sap stays after the blow'
ExpectFail 'blow ends Sap' (Verdict ($good -replace '^48.10.marks', '45.00|marks')) 'Sap ends by itself'
ExpectFail 'fights after' (Verdict ((Without (Without $good "*$staff") '*met|fights') + '60.10|timeout|fights')) 'it stands there after the blow'
ExpectFail 'refused in the fight' (Verdict ($good + '51.50|marks|names=Sap')) 'Sap lands in the fight'
ExpectFail 'nothing during Gouge' (Verdict ($good + "56.50|$staff")) 'it strikes under Gouge'
ExpectFail 'blow ends Gouge' (Verdict ($good -replace '^58.10.marks', '59.50|marks')) 'Gouge stays after the blow'
Expect 'PASS' (Verdict ($good + '55.80|log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Sapper;amount=20;crit=0')) 'a Frostbolt was in the air'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^58.10.marks', '57.20|marks')) 'Gouge was over before the blow'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'You must be in stealth mode', 'Not enough energy')) 'refused for another reason'
ExpectSetup 'saw the rogue' (Verdict ($good + '38.00|combat|on=1')) 'the wizard attacked first'
ExpectSetup 'Sap missed' (Verdict ((Without $good '41.10|marks*') + '41.10|log|SPELL_MISSED;spell=Sap;by=Sapper;to=Defias Rogue Wizard;how=RESIST')) 'resisted'
ExpectSetup 'attacked too' (Verdict ($good + '52.00|log|SWING_DAMAGE;spell=Attack;by=Defias Bandit;to=Sapper;amount=9;crit=0')) 'a second enemy'

# --- 6.27 A defensive enemy
$test = '6.27'
$mine = 'log|SWING_DAMAGE;spell=Attack;by=Defensive;to=Winterfall Runner;amount=20;crit=0'; $his = 'log|SWING_DAMAGE;spell=Attack;by=Winterfall Runner;to=Defensive;amount=180;crit=0'
$good = '0.00|ready|Defensive', '14.00|near|ten=1', '14.00|met|select', '24.00|met|calm', "26.00|$mine", '26.00|met|strike', "28.00|$his", '28.00|met|answer', '28.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'not attack first' (Verdict ($good + "18.00|$his")) 'it attacks first'
$pain = 'log|SPELL_AURA_APPLIED;spell=Shadow Word: Pain;by=Defensive;to=Winterfall Runner'
Expect 'PASS' (Verdict ((Without $good "*$mine") + "26.00|$pain")) 'a spell is the first blow'
ExpectFail 'strikes back' (Verdict ($good[0..3] + "26.00|$pain" + '26.00|met|strike' + '38.00|timeout|answer' + '38.00|done|hits=0')) 'it lets itself be hurt by a spell'
Expect 'PASS' (Verdict ((Without $good "*$mine") + "26.00|$pain" + '16.00|log|SPELL_AURA_APPLIED;spell=Inner Fire;by=Defensive;to=Defensive')) 'a spell on oneself is no blow'
# The record of 25 December: the client writes no line for a spell that only leaves a mark.
$mark = '26.05|marks|names=Shadow Word: Pain'
Expect 'PASS' (Verdict ((Without $good "*$mine") + $mark)) 'only the mark shows the spell'
ExpectFail 'not attack first' (Verdict ((Without $good "*$mine") + $mark + "18.00|$his")) 'it attacks before the mark'
Expect 'INCONCLUSIVE' (Verdict ((Without $good "*$mine") + '24.00|step|strike')) 'attacked after the key, and nothing shows the spell'
ExpectFail 'not attack first' (Verdict ((Without $good "*$mine") + '24.00|step|strike' + "18.00|$his")) 'attacked before the key'
ExpectFail 'not attack first' (Verdict ('0.00|ready|Defensive', '14.00|met|select', "15.00|$his", '15.00|setup|the character died', '15.00|done|hits=0' | Where-Object { $_ -notlike '*setup*' })) 'it attacks and the test ends'
ExpectFail 'strikes back' (Verdict ($good[0..5] + '38.00|timeout|answer' + '38.00|done|hits=0')) 'it lets itself be struck'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'ten=1', 'ten=0')) 'the Runner was far away'
ExpectSetup 'Shaman attacked too' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Deadwood Shaman;to=Defensive;amount=20;crit=0')) 'a second enemy'

# --- 6.30 The same buff twice
$test = '6.30'
$good = '0.00|ready|Execute', '0.05|power|attack=400', '3.00|met|before', '0.05|own|health=9000', '12.40|cast|succeeded;spell=Bloodrage', '12.45|rage|now=10', '12.45|own|health=8289', '16.00|cast|succeeded;spell=Battle Shout', '16.10|power|attack=705', '16.10|met|shout', '18.10|met|once', '26.00|cast|succeeded;spell=Battle Shout', '26.00|met|again',
    '28.00|met|twice', '146.00|power|attack=400', '146.00|met|gone', '147.50|met|after', '147.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'adds nothing' (Verdict ($good + '26.10|power|attack=1010')) 'counted twice'
ExpectFail 'as before' (Verdict ($good -replace '^146.00.power.attack=400', '146.00|power|attack=95')) 'too much is taken away'
ExpectFail 'as before' (Verdict (Without $good '146.00|power*')) 'the attack power stays'
ExpectFail 'raises' (Verdict (Without $good '*|power|attack=705')) 'the buff does nothing'
ExpectFail '2 minutes' (Verdict ($good -replace '^14[67]\.\d+', '136.00')) 'the second does not start the time again'
ExpectFail '2 minutes' (Verdict ($good[0..13] + '158.00|timeout|gone' + '158.00|done|hits=0')) 'the buff stays'
ExpectSetup 'no second' (Verdict ($good[0..10] + '98.00|setup|no second Battle Shout' + '98.00|done|hits=0')) 'not enough rage'
# D-22, run 20261224-154641: the server kept the rage of Bloodrage to itself.
ExpectFail 'Bloodrage' (Verdict (Without $good '*rage|now=10')) 'no rage on the bar'
ExpectFail 'Bloodrage' (Verdict ($good -replace '^12.45', '15.00')) 'the rage comes late'
ExpectFail 'costs health' (Verdict (Without $good '*own|health=8289')) 'Bloodrage is free'
ExpectFail 'costs health' (Verdict ($good -replace 'health=8289', 'health=8960')) 'it costs far too little'
ExpectSetup 'Bloodrage was not cast' (Verdict ($good[0..2] + '40.00|setup|Bloodrage was not cast' + '40.00|done|hits=0')) 'on cooldown'

# --- 6.41 Backstab
$test = '6.41'
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Defias Highwayman;to=Backstab;amount=20;crit=0'; $stab = 'log|SPELL_DAMAGE;spell=Backstab;by=Defias Highwayman;to=Backstab;amount=40;crit=0'
$good = '0.00|ready|Backstab', '14.00|bearing|at=0.0', '14.00|met|select', "18.00|$blow", '18.00|met|fight', "20.00|$blow", "22.00|$blow", "24.00|$blow", '28.00|met|front', '29.50|bearing|at=none', "31.00|$stab", '31.00|met|back', '60.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'from the front' (Verdict ($good + "21.00|$stab")) 'Backstab from the front'
ExpectFail 'from behind' (Verdict ($good[0..9] + '43.00|timeout|back' + '43.00|done|hits=0')) 'no Backstab at all'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '29.50*') + '60.00|bearing|at=0.1')) 'the turn did not work'
Expect 'INCONCLUSIVE' (Verdict ($good + '16.00|bearing|at=none')) 'the enemy was never in front'
Expect 'PASS' (Verdict ($good -replace 'SPELL_DAMAGE;spell=Backstab;by=Defias Highwayman;to=Backstab;amount=40;crit=0', 'SPELL_MISSED;spell=Backstab;by=Defias Highwayman;to=Backstab;how=MISS')) 'a miss is a Backstab too'
# Run 20261224-153725: after half a turn the camera looks past the enemy at the character, so it is in the middle again.
$round = (Without $good '29.50*') + '28.60|bearing|at=0.1' + '28.80|bearing|at=0.3' + '29.20|bearing|at=0.2' + '29.40|bearing|at=0.0'
Expect 'PASS' (Verdict $round) 'half a turn with the enemy in view'
Expect 'INCONCLUSIVE' (Verdict (Without $round '29.[24]*')) 'only a quarter turn'
ExpectSetup 'Pathstalker attacked too' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Defias Pathstalker;to=Backstab;amount=20;crit=0')) 'a second enemy'

# --- 6.42 An interrupt that waits for a cast
$test = '6.42'
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Bloodscalp Warrior;to=Pummeled;amount=40;crit=0'; $bash = 'log|SPELL_DAMAGE;spell=Shield Bash;by=Bloodscalp Warrior;to=Pummeled;amount=9;crit=0'
$good = '0.00|ready|Pummeled', '14.00|met|select', '15.00|cast|start;spell=Fireball', '17.00|met|pull', "19.00|$blow", '19.00|met|comes', "21.00|$blow", "23.00|$blow", '29.00|met|calm', '30.00|cast|start;spell=Fireball', "30.60|$bash", '30.60|kick|casting=1',
    '30.60|cast|interrupted;spell=Fireball', '30.60|met|cast', '31.60|met|after', '50.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'does not cast' (Verdict ($good + "24.00|$bash" + '24.00|kick|casting=0')) 'Shield Bash too soon'
ExpectFail 'stops the Fireball' (Verdict (Without $good '*interrupted*')) 'the cast goes on'
$never = $good[0..9] + '32.00|cast|succeeded;spell=Fireball' + '34.00|cast|succeeded;spell=Fireball' + '36.00|cast|succeeded;spell=Fireball' + '59.00|timeout|cast' + '59.00|done|hits=0'
ExpectFail 'during the cast' (Verdict $never) 'it never uses it'
ExpectSetup 'missed' (Verdict ($never + '31.00|log|SPELL_MISSED;spell=Shield Bash;by=Bloodscalp Warrior;to=Pummeled;how=MISS')) 'it missed'
ExpectSetup 'did not come' (Verdict ($good[0..3] + '42.00|setup|the Warrior did not come' + '42.00|done|hits=0')) 'it stays away'
ExpectSetup 'attacked too' (Verdict ($good + '25.00|log|SWING_DAMAGE;spell=Attack;by=Bloodscalp Axe Thrower;to=Pummeled;amount=20;crit=0')) 'a second enemy'

# --- 6.49 The shield takes blows
$test = '6.49'
$blow = 'SWING_DAMAGE;spell=Attack;by=Venture Co. Logger;to=Mender;amount={0};crit=0'
$good = '0.00|ready|Mender', '0.05|buffs|names=', '0.05|own|health=4000', ('18.00|log|' + ($blow -f 32)), '18.00|own|health=3968', '18.00|met|fight', '20.00|buffs|names=Power Word: Shield', '20.00|met|shield',
    '22.00|log|SWING_MISSED;spell=Attack;by=Venture Co. Logger;to=Mender;how=ABSORB', ('24.00|log|' + ($blow -f 20) + ';absorbed=12'), '24.05|own|health=3948', '24.10|buffs|names=', '24.10|met|used up', '25.10|met|after', '40.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No health lost' (Verdict ((Without $good '*how=ABSORB*') + ('22.00|log|' + ($blow -f 32)) + '22.00|own|health=3936')) 'the blow goes through'
ExpectFail 'says absorbed' (Verdict ((Without $good '*how=ABSORB*') -replace ';absorbed=12', '')) 'the log says nothing'
ExpectFail 'icon goes' (Verdict ($good -replace '^24.10.buffs', '27.00|buffs')) 'the icon stays for a while'
$stays = (Without (Without $good '24.10*') '25.10*') -replace '^40.00', '55.00'
ExpectFail 'icon goes' (Verdict ($stays + ('26.00|log|' + ($blow -f 32)) + ('28.00|log|' + ($blow -f 32)) + '55.00|timeout|used up')) 'the icon stays'
ExpectSetup 'no blow landed' (Verdict ($good[0..7] + '50.00|buffs|names=' + '50.00|met|used up' + '51.00|done|hits=0')) 'the Logger only missed'
ExpectSetup 'attacked too' (Verdict ($good + '23.00|log|SWING_DAMAGE;spell=Attack;by=Prowler;to=Mender;amount=3;crit=0')) 'a second enemy'

# --- 6.53 Fire Shield
$test = '6.53'
$fire = 'log|SPELL_DAMAGE;spell=Fire Shield;by=Blazing Elemental;to=Hotplate;amount=12;crit=0'
$good = '0.00|ready|Hotplate', '40.00|enemy|health=100;dead=0', '45.00|log|SWING_DAMAGE;spell=Attack;by=Blazing Elemental;to=Hotplate;amount=80;crit=0', '45.00|met|fight', "46.00|$fire", "49.00|$fire", "52.10|$fire", "55.00|$fire", "58.00|$fire", "61.00|$fire", "64.00|$fire", '65.00|met|burns', '65.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'every 3 seconds' (Verdict (Without $good '*Fire Shield*')) 'no fire'
ExpectFail 'every 3 seconds' (Verdict (Without $good '52.10*')) 'six seconds between two'
ExpectFail 'loses no health' (Verdict ($good + '50.00|enemy|health=99;dead=0')) 'it burns itself'
ExpectFail 'A little' (Verdict ($good -replace 'amount=12', 'amount=400')) 'far too much'
Expect 'INCONCLUSIVE' (Verdict ($good[0..5] + '50.00|done|hits=0')) 'cut short'
# Run 20261224-152113: the shield went out 30 seconds after the login, and a blow of the character counted as fire on itself.
ExpectFail 'goes on burning' (Verdict (($good -replace '^[456](\d\.)', '2$1' | Where-Object { $_ -notlike '*met|burns*' -and $_ -notlike '*done|*' }) + '75.00|met|burns' + '75.00|done|hits=0')) 'it goes out'
$own = '49.90|log|SWING_DAMAGE;spell=Attack;by=Hotplate;to=Blazing Elemental;amount=54;crit=0'
Expect 'PASS' (Verdict ($good + $own + '50.00|enemy|health=98;dead=0')) 'the character struck it'
ExpectFail 'loses no health' (Verdict ($good + $own + '50.00|enemy|health=98;dead=0' + '53.00|enemy|health=97;dead=0')) 'struck, and burning itself'
ExpectSetup 'did not attack' (Verdict ($good[0..1] + '75.00|setup|the elemental did not attack' + '75.00|done|hits=0')) 'no fight'
ExpectSetup 'attacked too' (Verdict ($good + '50.00|log|SWING_DAMAGE;spell=Attack;by=Lava Crab;to=Hotplate;amount=3;crit=0')) 'a second enemy'
# --- 6.55 The same shield, but one that EventAI casts at the spawn. The fight starts when 30 seconds are long over.
$test = '6.55'
$good = @($good -replace 'Hotplate', 'Scorcher' -replace 'Blazing Elemental', 'Searing Ghoul' | ForEach-Object { $p = $_.Split('|', 2); '{0:0.00}|{1}' -f ([double]::Parse($p[0], [cultureinfo]::InvariantCulture) + $(if ($p[1] -like 'ready*') { 0 } else { 30 })), $p[1] })
$good = $good -replace '^(\d+),', '$1.'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'every 3 seconds' (Verdict (Without $good '*Fire Shield*')) 'the shield is gone before the fight'
ExpectFail 'goes on burning' (Verdict ($good | Where-Object { $_ -notmatch '^(8[2-9]|9\d).*Fire Shield' })) 'it goes out in the fight'
ExpectSetup 'attacked too' (Verdict ($good + '80.00|log|SWING_DAMAGE;spell=Attack;by=Soulless Ghoul;to=Scorcher;amount=3;crit=0')) 'a second enemy'

# --- 6.57 and 6.56 Bloodrage and Intercept
$test = '6.57'
$good = '0.00|ready|Interceptor', '0.05|own|health=5594', '0.05|rage|now=0', '3.00|met|before', '13.00|cast|succeeded;spell=Bloodrage', '13.05|own|health=4883', '13.05|rage|now=10', '13.10|met|bloodrage'
$good += 1..10 | ForEach-Object { "$(13 + $_).05|rage|now=$(10 + $_)" }
$good += '24.10|met|more', '24.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '711 health' (Verdict (Without $good '*4883*')) 'it costs nothing'
ExpectFail '10 more' (Verdict ($good | Where-Object { $_ -notmatch '^(1[4-9]|2[0-3]).*rage' })) 'only the first 10'
ExpectFail 'at once' (Verdict ($good -replace '13.05\|rage\|now=10', '13.05|rage|now=20')) 'all 20 together'
ExpectFail '10 rage at once' (Verdict (Without $good '13.05|rage*')) 'nothing at once'
ExpectSetup 'rage already' (Verdict ($good -replace '0.05\|rage\|now=0', '0.05|rage|now=12')) 'rage from before'
ExpectSetup 'not cast' (Verdict ($good[0..3] + '43.00|setup|Bloodrage was not cast' + '43.00|done|hits=0')) 'Bloodrage was not ready'

$test = '6.56'
$good = '0.00|ready|Interceptor', '0.05|position|x=500000;y=500000', '0.05|rage|now=0', '0.05|marks|names=', '14.00|met|stance', '16.00|rage|now=10', '16.00|met|rage', '18.00|rage|now=12', '18.00|met|select',
    '20.00|cast|succeeded;spell=Intercept', '20.05|rage|now=2', '20.10|log|SPELL_DAMAGE;spell=Intercept;by=Interceptor;to=Theramore Combat Dummy;amount=104;crit=0', '20.20|marks|names=Intercept Stun', '20.20|met|stun', '20.30|position|x=501500;y=500000', '23.10|marks|names=', '23.10|met|free', '24.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'moves to' (Verdict (Without $good '*501500*')) 'it stays where it is'
ExpectFail 'hurts' (Verdict (Without $good '*SPELL_DAMAGE*')) 'no damage'
ExpectFail '10 rage' (Verdict (Without $good '20.05|rage*')) 'it is free'
ExpectFail 'stun is on' (Verdict ((Without (Without $good '*Intercept Stun*') '2[34]*') + '30.00|timeout|stun' + '30.00|done|hits=0')) 'no stun'
ExpectFail 'lasts 3' (Verdict ($good -replace '^23.10\|marks', '21.50|marks')) 'a second'
ExpectFail 'lasts 3' (Verdict ((Without $good '23.10*') + '28.30|timeout|free')) 'the stun stays'
ExpectSetup 'missed' (Verdict ($good[0..9] + '20.10|log|SPELL_MISSED;spell=Intercept;by=Interceptor;to=Theramore Combat Dummy;how=MISS' + '30.00|timeout|stun' + '30.00|done|hits=0')) 'Intercept missed'
ExpectSetup 'not used' (Verdict ($good[0..8] + '20.00|error|Out of range.' + '30.00|timeout|stun' + '30.00|done|hits=0')) 'too far away'

# --- 6.58 and 6.59 Stealth and Vanish
$test = '6.58'
$bite = 'log|SWING_DAMAGE;spell=Attack;by=Plaguehound Runt;to=Vanisher;amount=95;crit=0'
$good = '0.00|ready|Vanisher', '0.05|combat|on=0', '0.05|buffs|names=', '0.05|near|ten=0', '0.05|cooldown2|tenths=0', '1.00|buffs|names=Stealth', '1.00|met|stealth', '12.00|met|long', '12.50|buffs|names=', '12.50|met|off', '12.55|cooldown2|tenths=100', '22.60|cooldown2|tenths=0', '23.00|buffs|names=Stealth', '23.00|met|again', '30.00|near|ten=1', '32.00|met|face', '32.00|step|beside', '42.00|met|beside', '42.00|step|seen',
    '43.00|buffs|names=', '43.10|combat|on=1', "44.00|$bite", '44.00|met|seen', "46.00|$bite", '47.00|met|fight', '47.50|cast|succeeded;spell=Vanish', '47.55|buffs|names=Vanish/Stealth', '47.55|combat|on=0', '47.60|met|vanish', '57.50|buffs|names=Stealth', '59.60|met|safe', '59.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '6.58 Nothing' (Verdict ($good + "36.00|$bite")) 'it sees the rogue'
ExpectFail '6.58 Nothing' (Verdict ($good + '36.00|combat|on=1')) 'a fight without a blow'
ExpectFail '6.58 It attacks' (Verdict ($good[0..19] + '62.00|timeout|seen' + '62.00|done|hits=0')) 'it never attacks'
Expect 'INCONCLUSIVE' (Verdict ($good[0..18] + '62.00|timeout|seen' + '62.00|done|hits=0')) 'Stealth did not go off'
ExpectFail '6.59 Vanish ends' (Verdict (Without $good '47.55|combat*')) 'the fight goes on'
ExpectFail '6.59 The character' (Verdict (($good -replace 'names=Vanish/Stealth', 'names=Vanish') -replace '57.50.*', '57.50|buffs|names=')) 'no Stealth after Vanish'
ExpectFail '6.59 The character' (Verdict ($good + '52.00|buffs|names=')) 'Stealth breaks'
ExpectFail '6.59 It does not' (Verdict ($good + "50.00|$bite")) 'it strikes on'
ExpectFail '6.59 It does not' (Verdict ($good + '50.00|combat|on=1')) 'the fight comes back'
ExpectSetup 'attacked too' (Verdict ($good + '45.00|log|SWING_DAMAGE;spell=Attack;by=Plaguebat;to=Vanisher;amount=3;crit=0')) 'a second enemy'
ExpectSetup 'Vanish was not' (Verdict ($good[0..24] + '62.00|setup|Vanish was not used' + '62.00|done|hits=0')) 'no Flash Powder'
ExpectFail '6.121 The cooldown' (Verdict (($good -replace '^12.55\|cool.*', '1.05|cooldown2|tenths=100') -replace '^22.60', '11.10')) 'it begins as Stealth begins'
ExpectFail '6.121 The cooldown' (Verdict (Without $good '*tenths=100')) 'there is none'
ExpectFail '6.121 After it' (Verdict ($good[0..11] + '37.50|timeout|again' + '37.50|done|hits=0')) 'the button stays dead'

# --- Ticks that the world broke off. They spoil what a test measures; a test with Ticks is about them.
. (Join-Path $PSScriptRoot 'tick-errors.ps1')
$log = '21:56:56.228 ERROR o.t.w.world.World - tick', 'java.lang.NullPointerException: x', '21:56:57.000 INFO  o.t.w.world.World - tick', '21:56:58.000 ERROR o.t.world.world.World - tick'
if ((TickErrors $log) -ne 2) { throw "tick errors: expected 2, got $(TickErrors $log)" }
if ((TickErrors @()) -ne 0) { throw 'tick errors in an empty log' }
$cases += 2
function Broken([string[]] $lines, [int] $ticks) {
    [void] (Verdict $lines)
    & (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $test -Record $file -RunId 'r1' -Packets 'CMSG_CAST_SPELL' -TickErrors $ticks
}

# --- 6.60 Blink, 6.104, and with a player that left just before 6.78 and 6.106
$test = '6.60'
$good = '0.00|ready|Blinker', '0.05|rage|now=4226', '0.05|position|x=500000;y=500000', '3.00|met|before', '13.00|cast|succeeded;spell=Blink', '13.05|rage|now=3756', '13.20|position|x=503810;y=500000', '13.05|met|blink', '14.80|met|after', '14.80|step|walk',
    '15.20|position|x=504200;y=500000', '15.80|position|x=504700;y=500000', '17.90|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '470 mana' (Verdict (Without $good '13.05|rage*')) 'Blink is free'
ExpectFail '470 mana' (Verdict ($good -replace 'now=3756', 'now=4205')) 'it costs 21'
ExpectFail '20 yards' (Verdict (Without $good '*position|x=50[34]*')) 'the mage stays, D-28'
ExpectFail '20 yards' (Verdict ($good -replace 'x=503810', 'x=506700')) '35 yards'
ExpectFail 'walks on' (Verdict ($good -replace 'x=504700', 'x=500100')) 'the server pulls it back'
Expect 'INCONCLUSIVE' (Verdict (Without $good '1[56].*position*')) 'it did not walk'
ExpectFail 'no tick' (Broken $good 2) 'the player that left breaks the world, D-27'
ExpectSetup 'not cast' (Verdict ($good[0..3] + '43.00|setup|Blink was not cast' + '43.00|done|hits=0')) 'no Blink'

# --- 6.61 The first login of a hunter
$test = '6.61'
$good = '0.00|ready|Firstbow', '0.05|ammo|item=2512;count=200', '16.00|met|select', '18.60|ammo|item=2512;count=199', '18.90|log|RANGE_DAMAGE;spell=Auto Shot;by=Firstbow;to=Young Nightsaber;amount=12;crit=0', '18.95|met|shot', '20.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'RANGE_DAMAGE(.*);amount=12;crit=0', 'RANGE_MISSED$1;how=MISS')) 'the arrow missed'
ExpectFail '200 Rough' (Verdict ($good -replace 'count=200', 'count=1')) 'one arrow, D-23'
ExpectFail '200 Rough' (Verdict ($good -replace 'item=2512;count=200', 'item=none;count=0')) 'an empty slot, D-23'
ExpectFail 'Auto Shot works' (Verdict ($good[0..2] + '20.00|error|Ammo needs to be in the paper doll ammo slot before it can be fired' + '41.00|timeout|shot' + '41.00|done|hits=0')) 'the client refuses'
ExpectFail 'takes an arrow' (Verdict (Without $good '18.60*')) 'arrows for nothing'
ExpectSetup 'could not be shot' (Verdict ($good[0..2] + '20.00|error|Target needs to be in front of you' + '41.00|timeout|shot' + '41.00|done|hits=0')) 'with its back to the enemy'

# --- 6.62 to 6.65 Spells with more than one target. Six dummies have one name, so the record tells them apart.
$dummy = 'Theramore Combat Dummy'
function Struck([string] $at, [string] $spell, [string] $by, [int[]] $units, [int] $amount = 100, [string] $kind = 'SPELL_DAMAGE') { $units | ForEach-Object { "$at|log|$kind;spell=$spell;by=$by;to=Theramore Combat Dummy;amount=$amount;crit=0;unit=0xF1$_" } }
$test = '6.62'
$good = @('0.00|ready|Frostring', '0.05|own|health=3723', '0.05|marks|names=', '0.05|position|x=500000;y=500000', '13.00|met|select', '14.00|cast|succeeded;spell=Frost Nova', '14.05|marks|names=Frost Nova', '14.10|met|nova', '14.10|step|walk', '16.00|position|x=500400;y=500000', '16.60|met|walk',
    '18.00|cast|succeeded;spell=Arcane Explosion', '18.10|met|arcane', '19.60|met|counted', '21.00|cast|succeeded;spell=Cone of Cold', '21.10|met|cone', '22.60|met|counted too', '22.60|done|hits=0') +
    (Struck '14.02' 'Frost Nova' 'Frostring' (1..6)) + (Struck '18.02' 'Arcane Explosion' 'Frostring' (1..6)) + (Struck '21.02' 'Cone of Cold' 'Frostring' (2, 3))
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'SPELL_DAMAGE(;spell=Frost Nova.*);amount=100;crit=0(;unit=0xF13)', 'SPELL_MISSED$1;how=RESIST$2')) 'one resisted it'
ExpectFail 'Frost Nova reaches' (Verdict (Without $good '*Frost Nova*unit=0xF1[2-6]')) 'only one enemy'
ExpectFail 'Arcane Explosion reaches' (Verdict (Without $good '*Arcane Explosion*unit=0xF1[2-6]')) 'only one enemy for Arcane Explosion'
ExpectFail 'Cone of Cold reaches' (Verdict ($good + (Struck '21.02' 'Cone of Cold' 'Frostring' (1, 4, 5, 6)))) 'also those behind'
ExpectFail 'touches the mage' (Verdict ($good + '18.02|log|SPELL_DAMAGE;spell=Arcane Explosion;by=Frostring;to=Frostring;amount=300;crit=0;unit=0x1')) 'the mage hurts itself'
ExpectFail 'touches the mage' (Verdict ($good + '18.10|own|health=3400')) 'health lost'
ExpectFail 'is frozen' (Verdict (Without $good '14.05*')) 'no ice'
ExpectFail 'can walk' (Verdict (Without $good '16.00*')) 'the mage is stuck too'
ExpectSetup 'Cone of Cold was not' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 20 }) + '34.60|setup|Cone of Cold was not cast' + '34.60|done|hits=0')) 'no cone'

$test = '6.63'
$good = @('0.00|ready|Whirler', '0.05|own|health=5594', '13.00|met|stance', '15.00|met|select', '16.00|own|health=4883', '25.00|met|rage', '26.00|cast|succeeded;spell=Whirlwind', '26.10|met|whirl', '27.60|met|counted', '34.00|met|rage again', '36.60|met|cleave', '37.60|done|hits=0') +
    (Struck '26.02' 'Whirlwind' 'Whirler' (1..4)) + (Struck '36.50' 'Cleave' 'Whirler' (1, 5))
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'SPELL_DAMAGE(;spell=Whirlwind.*);amount=100;crit=0(;unit=0xF13)', 'SPELL_MISSED$1;how=MISS$2')) 'one missed'
ExpectFail 'Whirlwind strikes' (Verdict (Without $good '*Whirlwind*unit=0xF1[2-4]')) 'one enemy'
ExpectFail 'Whirlwind strikes' (Verdict ($good + (Struck '26.02' 'Whirlwind' 'Whirler' (5, 6)))) 'all six'
ExpectFail 'no health' (Verdict ($good + '26.10|own|health=4500')) 'it hurts the warrior'
ExpectFail 'Cleave strikes' (Verdict (Without $good '*Cleave*unit=0xF15')) 'only the target'
ExpectSetup 'rage for Whirl' (Verdict ($good[0..4] + '75.00|setup|not enough rage for Whirlwind' + '75.00|done|hits=0')) 'no rage'

$test = '6.64'
$good = @('0.00|ready|Chainbolt', '13.00|met|select') + @(foreach ($at in 15, 23, 31) {
    "$at.00|cast|succeeded;spell=Chain Lightning"; Struck "$at.05" 'Chain Lightning' 'Chainbolt' 1 786; Struck "$at.05" 'Chain Lightning' 'Chainbolt' 2 550; Struck "$at.05" 'Chain Lightning' 'Chainbolt' 3 385 }) + '32.60|met|counted three', '32.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '^(15.05.*)amount=550;crit=0', '$1amount=825;crit=1')) 'a critical jump'
ExpectFail 'three dummies' (Verdict (Without $good '*unit=0xF13')) 'one jump'
ExpectFail 'three dummies' (Verdict ($good -replace 'unit=0xF13', 'unit=0xF11')) 'it comes back to the first'
ExpectFail 'about 70%' (Verdict ($good -replace 'amount=(550|385)', 'amount=780')) 'every jump does the same'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'crit=0', 'crit=1')) 'only critical hits'

$test = '6.65'
$good = @('0.00|ready|Massprayer', '14.00|met|summon', '19.00|cast|succeeded;spell=Prayer of Healing', '19.05|log|SPELL_HEAL;spell=Prayer of Healing;by=Massprayer;to=Massprayer;amount=1100;crit=0;unit=0x1',
    '19.05|log|SPELL_HEAL;spell=Prayer of Healing;by=Massprayer;to=Frostring;amount=1120;crit=0;unit=0x2', '19.10|met|prayer', '22.00|cast|succeeded;spell=Holy Nova', '22.05|log|SPELL_HEAL;spell=Holy Nova;by=Massprayer;to=Massprayer;amount=400;crit=0;unit=0x1',
    '22.05|log|SPELL_HEAL;spell=Holy Nova;by=Massprayer;to=Frostring;amount=390;crit=0;unit=0x2', '22.10|met|nova', '23.60|met|counted', '25.00|met|dismiss', '25.00|done|hits=0') + (Struck '22.05' 'Holy Nova' 'Massprayer' (1..6))
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Prayer of Healing heals' (Verdict (Without $good '19.05*Frostring*')) 'only the priest'
ExpectFail 'Holy Nova heals' (Verdict (Without $good '22.05*to=Frostring*')) 'the companion gets nothing'
ExpectFail 'six dummies' (Verdict (Without $good '*unit=0xF1[2-6]')) 'one enemy'
ExpectFail 'not the group' (Verdict ($good + '22.05|log|SPELL_DAMAGE;spell=Holy Nova;by=Massprayer;to=Frostring;amount=200;crit=0;unit=0x2')) 'the companion is hurt'
ExpectSetup 'not summoned' (Verdict ('0.00|ready|Massprayer', '40.00|setup|companion was not summoned', '40.00|done|hits=0')) 'no companion'

# --- 6.66 A channel
$test = '6.66'
$missile = "log|SPELL_DAMAGE;spell=Arcane Missiles;by=Stormcaller;to=$dummy;amount=260;crit=0"
$good = '0.00|ready|Stormcaller', '0.05|own|health=3723', '0.05|bars|spell=none', '13.00|met|select', '14.00|bars|spell=Arcane Missiles;channel=1;ends=1900', '14.05|met|channel', "15.00|$missile", "16.00|$missile", "17.00|$missile", "18.00|$missile", "19.10|$missile", '19.00|bars|spell=none', '19.05|met|over',
    '20.70|met|counted', '20.70|step|again', '21.50|bars|spell=Arcane Missiles;channel=1;ends=2650', '21.55|met|again', "22.60|$missile", '23.30|met|halfway', '23.30|step|step', '23.70|bars|spell=none', '23.70|met|step', "23.90|$missile", '26.80|met|nothing more', '26.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Five missiles' (Verdict (Without $good '1[67].00*')) 'three missiles'
ExpectFail 'for 5 seconds' (Verdict ($good -replace 'ends=1900', 'ends=1500')) 'a bar of a second'
ExpectFail 'as long as' (Verdict ($good -replace '^19.00', '16.50')) 'it stops early'
ExpectFail 'no health' (Verdict ($good + '16.00|own|health=3463')) 'the mage strikes itself'
$first = '0.05|position|x=500000;y=500000'
$short = @($good | Where-Object { $_ -notmatch '^(23.7|23.9|26)' })
ExpectFail 'step stops' (Verdict ($short + $first + '23.50|position|x=500300;y=500000' + '26.50|bars|spell=none' + '26.50|met|step' + '29.50|done|hits=0')) 'it goes on while walking'
# Run 20261224-215404: the key came more than a second after the step began, and the record did not say when the mage walked.
$late = $short + '24.83|bars|spell=none' + '24.83|met|step' + '27.90|done|hits=0'
Expect 'INCONCLUSIVE' (Verdict $late) 'nobody knows when the mage walked'
Expect 'PASS' (Verdict ($late + $first + '24.50|position|x=500300;y=500000')) 'a late key'
ExpectFail 'step stops' (Verdict ($late + $first + '23.32|position|x=500300;y=500000')) 'a second and a half of walking'
ExpectFail 'step stops' (Verdict ($short + $first + '23.50|position|x=500300;y=500000' + '29.30|timeout|step' + '29.30|done|hits=0')) 'it never stops'
Expect 'INCONCLUSIVE' (Verdict ($short + $first + '29.30|timeout|step' + '29.30|done|hits=0')) 'the mage never walked'
ExpectFail 'no missile comes' (Verdict ($good + "25.00|$missile")) 'the missiles go on'
ExpectSetup 'did not start' (Verdict ($good[0..3] + '33.00|setup|Arcane Missiles did not start' + '33.00|done|hits=0')) 'no channel'

# --- 6.68 A patch of ground
$test = '6.68'
$good = @('0.00|ready|Hallowed', '0.05|marks|names=', '13.00|met|select', '14.00|cast|succeeded;spell=Consecration', '14.05|marks|names=Consecration', '14.05|met|burn', '22.05|marks|names=', '25.05|met|burns', '25.05|done|hits=0') +
    @(15..22 | ForEach-Object { Struck "$_.02" 'Consecration' 'Hallowed' (1..6) 64 'SPELL_PERIODIC_DAMAGE' })
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (Without $good '22.02*')) 'seven times'
ExpectFail 'All six' (Verdict (Without $good '*unit=0xF1[2-6]')) 'one enemy'
ExpectFail 'Every second' (Verdict ($good | Where-Object { $_ -notmatch '^(16|18|20|22)\.02' })) 'every 2 seconds'
ExpectFail 'For 64' (Verdict ($good -replace 'amount=64', 'amount=512')) 'all of it each time'
# Its AttributesEx in the Spell.dbc of the client has 0x10000000, no aura icon: the client never shows this debuff (25 December).
Expect 'PASS' (Verdict (Without $good '*marks|*')) 'no debuff on the screen'
ExpectFail 'stops with the ground' (Verdict ($good + @(23..24 | ForEach-Object { Struck "$_.02" 'Consecration' 'Hallowed' (1..6) 64 'SPELL_PERIODIC_DAMAGE' }))) 'it burns on'
ExpectSetup 'not cast' (Verdict ($good[0..2] + '33.00|setup|Consecration was not cast' + '33.00|done|hits=0')) 'no cast'

# --- 6.69 Blows during a cast
$test = '6.69'
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Plaguehound Runt;to=Distracted;amount=130;crit=0'
$bolt = 'log|SPELL_DAMAGE;spell=Arcane Missiles;by=Distracted;to=Plaguehound Runt;amount=260;crit=0'
$good = '0.00|ready|Distracted', '0.05|bars|spell=none', '13.00|met|select', '14.00|bars|spell=Fireball;channel=0;ends=1700', '17.00|bars|spell=none', '18.00|bars|spell=Fireball;channel=0;ends=2100', "18.40|$blow", '18.40|bars|spell=Fireball;channel=0;ends=2140', "20.40|$blow", '20.40|bars|spell=Fireball;channel=0;ends=2220', '20.40|met|delayed',
    '22.20|bars|spell=none', '22.20|met|through', '23.00|bars|spell=Arcane Missiles;channel=1;ends=2800', '23.05|met|channel', "24.00|$bolt", "24.40|$blow", '24.40|bars|spell=Arcane Missiles;channel=1;ends=2700', "25.00|$bolt", "26.00|$bolt", "26.40|$blow", '26.40|bars|spell=none', '26.40|met|short', '28.00|met|counted', '28.00|step|home',
    '29.00|bars|spell=Hearthstone;channel=0;ends=3900', '29.00|met|home', "30.40|$blow", '30.45|bars|spell=none', '30.45|met|broken', '31.45|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'moves the bar' (Verdict ($good | Where-Object { $_ -notmatch '^(18.40|20.40)\|bars' -and $_ -notmatch 'met\|delayed' })) 'nothing delays it'
ExpectFail 'first blow costs' (Verdict ($good -replace 'ends=2140', 'ends=2200' -replace 'ends=2220', 'ends=2280')) 'a second after 0.4 seconds of casting'
ExpectFail 'second blow costs less' (Verdict ($good -replace 'ends=2220', 'ends=2240')) 'a second each time'
ExpectFail 'shortens' (Verdict (($good -replace '^24.40\|bars.*', "26.50|$bolt") -replace '^26.40\|(bars|met)', '28.00|$1')) 'the channel runs its time'
ExpectFail 'fewer than five' (Verdict ($good + "24.50|$bolt" + "25.50|$bolt")) 'five missiles all the same'
ExpectFail 'Hearthstone' (Verdict (($good[0..26]) + "30.40|$blow" + "32.40|$blow" + '39.00|bars|spell=none' + '39.00|met|broken' + '40.00|done|hits=0')) 'it goes home'
Expect 'INCONCLUSIVE' (Verdict ($good | Where-Object { $_ -notlike "30.40|*" })) 'no blow during the Hearthstone'
ExpectSetup 'attacked too' (Verdict ($good + '25.00|log|SPELL_DAMAGE;spell=Fire Blast;by=Shadowsworn Cultist;to=Distracted;amount=300;crit=0')) 'a second enemy'

# --- 6.70 No blow back
$test = '6.70'
$logger = 'log|SWING_DAMAGE;spell=Attack;by=Venture Co. Logger;to=Idler;amount=32;crit=0'
$mine = 'log|SWING_DAMAGE;spell=Attack;by=Idler;to=Venture Co. Logger;amount=5;crit=0'
$good = '0.00|ready|Idler', '0.05|combat|on=0', '13.00|met|select', '15.00|combat|on=1', "15.20|$logger", '15.20|met|fight', "17.20|$logger", "19.20|$logger", '23.20|met|idle', '26.00|log|SPELL_DAMAGE;spell=Fireball;by=Idler;to=Venture Co. Logger;amount=16;crit=0', '26.00|met|spell', "27.20|$logger", '31.00|met|idle again', '31.00|step|order', "31.50|$mine", '31.50|met|order', '31.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No blow back' (Verdict ($good + "18.00|$mine")) 'it strikes back by itself'
ExpectFail 'after a spell' (Verdict ($good + "28.00|$mine")) 'the spell starts the attack'
ExpectFail 'told to' (Verdict ($good[0..13] + '46.00|timeout|order' + '46.00|done|hits=0')) 'it never strikes'
Expect 'INCONCLUSIVE' (Verdict ($good[0..13] + '32.00|error|You are facing the wrong way!' + '44.00|error|You are facing the wrong way!' + '46.00|timeout|order' + '46.00|done|hits=0')) 'the character stands askew'
ExpectFail 'told to' (Verdict ($good[0..13] + '32.00|error|You are facing the wrong way!' + '46.00|timeout|order' + '46.00|done|hits=0')) 'it stands right in the end and never strikes'
ExpectFail 'all the same' (Verdict (Without $good '15.00*')) 'not in the fight'
ExpectSetup 'Fireball did not' (Verdict ($good[0..8] + '48.00|setup|Fireball did not land' + '48.00|done|hits=0')) 'no Fireball'
ExpectSetup 'attacked too' (Verdict ($good + '18.00|log|SWING_DAMAGE;spell=Attack;by=Venture Co. Deforester;to=Idler;amount=9;crit=0')) 'a second enemy'

# --- 6.71 and 6.74 Teleport and Shadowstep
$test = '6.71'
$good = '0.00|ready|Traveller', '0.05|inside|on=0;zone=Dustwallow Marsh', '0.05|items|used=10;made=10', '13.00|cast|start;spell=Teleport: Ironforge', '23.00|cast|succeeded;spell=Teleport: Ironforge', '23.05|items|used=9;made=10', '27.00|inside|on=0;zone=Ironforge', '27.00|met|there', '29.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'in Ironforge' (Verdict ($good[0..5] + '75.00|timeout|there' + '75.00|done|hits=0')) 'nothing happens'
ExpectFail 'One rune' (Verdict (Without $good '23.05*')) 'the rune stays'
ExpectFail '10 seconds' (Verdict ($good -replace '^13.00', '22.00')) 'a cast of a second'
ExpectSetup 'not cast: You' (Verdict ($good[0..2] + '14.00|error|You are moving' + '75.00|timeout|there' + '75.00|done|hits=0')) 'the cast did not start'

$test = '6.74'
$good = '0.00|ready|Shadowstep', '0.05|position|x=500000;y=500000', '0.05|melee|near=0', '13.00|met|select', '14.00|cast|succeeded;spell=Shadowstep', '14.10|position|x=501400;y=500000', '14.10|melee|near=1', '14.10|met|step', "15.80|log|SPELL_DAMAGE;spell=Backstab;by=Shadowstep;to=$dummy;amount=400;crit=0", '15.80|met|stab', '16.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'at the dummy at once' (Verdict (Without $good '14.10|position*')) 'the rogue stays'
ExpectFail 'Within reach' (Verdict (Without $good '14.10|melee*')) 'it lands too far away'
ExpectFail 'Behind it' (Verdict ($good[0..7] + '15.80|error|You must be behind your target.' + '22.10|timeout|stab' + '22.10|done|hits=0')) 'in front of it'
ExpectFail 'Behind it' (Verdict ($good[0..7] + '15.80|error|Target needs to be in front of you' + '22.10|timeout|stab' + '22.10|done|hits=0')) 'with its back to it'
Expect 'INCONCLUSIVE' (Verdict ($good[0..7] + '15.80|error|Not enough energy' + '22.10|timeout|stab' + '22.10|done|hits=0')) 'no energy'

# --- 6.77 The window of the target, as the player sees it. Run 20261224-150812 of 6.46 and its pictures show D-25: no target, and still a window.
$test = '6.77'
$one = 'shown=1;unit=Defias Dockworker;name=Defias Dockworker;bar=100;dead=0'; $none = 'shown=0;unit=none;name=Defias Dockworker;bar=40;dead=0'
$stays = 'shown=1;unit=none;name=Defias Dockworker;bar=40;dead=0'
$good = '0.00|ready|Targeter', '0.05|combat|on=0', '0.05|frame|shown=0;unit=none;name=nil;bar=0;dead=0', '14.00|met|summon', "30.00|frame|$one", '32.00|combat|on=1', '32.10|met|draw', '36.00|met|draw another', "36.50|frame|$none", '36.50|met|let go', '38.20|met|closed',
    "38.50|frame|$one", '38.50|met|choose', '40.20|met|shown', '46.00|death|Defias Dockworker', "46.02|frame|$none", '46.10|met|first', '48.10|met|look', "49.00|frame|$one", '54.00|death|Defias Dockworker', '54.02|combat|on=0', "54.02|frame|$none", '55.60|met|the rest', '58.10|met|look again',
    '59.00|frame|shown=1;unit=Defias Dockworker;name=Defias Dockworker;bar=0;dead=1', '59.00|met|corpse', '60.70|met|dead', "61.00|frame|$none", '61.00|met|let go again', '62.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'fights on' (Verdict ($good -replace "^(46.02)\|frame.*", "`$1|frame|$stays")) 'D-25: the window stays after a kill in the fight'
ExpectFail 'last kill' (Verdict ($good -replace '^54.02\|frame.*', "54.02|frame|$stays")) 'D-25: also after the last one'
ExpectFail 'let go in the fight' (Verdict ($good -replace '^36.50\|frame.*', "36.50|frame|$stays")) 'it cannot be let go'
ExpectFail 'chosen in the fight' (Verdict ($good -replace '^(38.50|49.00)\|frame.*', '$1|frame|shown=0;unit=Defias Dockworker;name=Defias Dockworker;bar=100;dead=0')) 'no window for a new target'
ExpectFail 'chosen in the fight' (Verdict ($good -replace '^38.50\|frame.*', '38.50|frame|shown=1;unit=Defias Dockworker;name=Defias Bodyguard;bar=100;dead=0')) 'the window of another one'
ExpectFail 'says Dead' (Verdict ($good -replace 'bar=0;dead=1', 'bar=40;dead=0')) 'the dead one has its last health'
ExpectFail 'blocks no' (Verdict ($good + '46.02|blocked|by=CompanionPartyBar;call=TargetFrame:Hide()')) 'the client refuses the add-on'
Expect 'INCONCLUSIVE' (Verdict ($good[0..23] + '67.00|timeout|corpse' + '67.00|done|hits=0')) 'the dead one could not be chosen'
ExpectSetup 'another build' (Verdict ($good -replace 'name=Defias Dockworker', 'name=nil')) 'the parts of the window have other names'
ExpectSetup 'did not come' (Verdict ($good[0..3] + '158.00|setup|the Dockworkers did not come' + '158.00|done|hits=0')) 'no enemy'
ExpectSetup 'no second' (Verdict ($good[0..6] + '92.10|setup|no second Dockworker in the fight' + '92.10|done|hits=0')) 'only one that fights'
Expect 'INCONCLUSIVE' (Verdict (($good -replace '^54.02\|combat', '46.01|combat') -replace '^49.00\|frame', '49.00|x')) 'the other one had given up'

# --- 6.98 The end of the fight, also beside an enemy that came back
$test = '6.98'
$good = '0.00|ready|Comeback', '0.05|combat|on=0', '0.05|guid|name=none;guid=nil', '12.00|guid|name=Young Wolf;guid=0xA', '12.05|met|first', '13.00|combat|on=1', '13.05|met|pain', '19.00|death|Young Wolf', '19.00|met|killed', '19.10|combat|on=0', '19.10|guid|name=none;guid=nil',
    '22.10|met|calm', '200.00|guid|name=Young Wolf;guid=0xA', '200.05|met|back', '201.00|guid|name=Mangy Wolf;guid=0xB', '201.05|met|other', '202.00|combat|on=1', '202.05|met|pain again', '213.00|death|Mangy Wolf', '213.00|met|other killed', '213.10|combat|on=0', '216.10|met|calm again',
    '218.00|met|summon', '219.00|guid|name=Young Wolf;guid=0xA', '219.05|met|together', '221.00|combat|on=1', '224.00|death|Young Wolf', '224.00|met|companion killed', '224.80|combat|on=0', '227.10|met|calm with companion', '227.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '^19\.10\|combat', '18.90|combat')) 'the state came just before the death'
ExpectFail 'came back' (Verdict (Without $good '213.10|combat*')) 'the one that came back holds the player, D-26'
ExpectFail 'came back' (Verdict ($good + '214.00|combat|on=1')) 'the fight begins again without a blow'
ExpectFail 'came back' (Verdict ($good -replace '^213\.10\|combat', '215.00|combat')) 'after two seconds'
ExpectFail 'first kill' (Verdict (Without $good '19.10|combat*')) 'the first kill does not end it'
ExpectFail 'companion' (Verdict (Without $good '224.80|combat*')) 'nor the one of the companion'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '213.10|combat*') + '212.00|log|SWING_DAMAGE;spell=Attack;by=Young Wolf;to=Comeback;amount=2;crit=0')) 'the other wolf fights along'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|combat|on=1')) 'never in the fight'
ExpectSetup 'another Young Wolf' (Verdict ($good -replace '^200\.00\|guid.*', '200.00|guid|name=Young Wolf;guid=0xC')) 'one from elsewhere'
ExpectSetup 'Kobold' (Verdict ($good + '15.00|log|SWING_DAMAGE;spell=Attack;by=Kobold Vermin;to=Comeback;amount=2;crit=0')) 'a stranger'
ExpectSetup 'did not come back' (Verdict ($good[0..11] + '252.00|setup|the wolf did not come back' + '252.00|done|hits=0')) 'it stays away'
ExpectSetup 'broke off 3 ticks' (Broken $good 3) 'a server that hangs'

# --- 6.99 Shots with the damage of the bow
$test = '6.99'
function Shot([string] $at, [string] $spell, [int] $amount, [int] $crit = 0, [string] $kind = 'RANGE', [string] $by = 'Marksman') { "$at|log|${kind}_DAMAGE;spell=$spell;by=$by;to=Theramore Combat Dummy;amount=$amount;crit=$crit" }
$good = @('0.00|ready|Marksman', '0.05|ranged|low=332;high=477', '0.05|ammo|item=28056;count=400', '13.00|met|select', '16.50|ammo|item=28056;count=399', (Shot '16.90' 'Aimed Shot' 1270), '16.95|met|aimed', '17.60|ammo|item=28056;count=398', (Shot '18.00' 'Auto Shot' 380),
    '19.50|ammo|item=28056;count=397', (Shot '19.90' 'Steady Shot' 480), '19.95|met|steady', '21.50|ammo|item=28056;count=396', (Shot '21.80' 'Arcane Shot' 320 0 'SPELL'), '21.85|met|arcane', '23.40|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '23.30|ammo|item=28056;count=395')) 'one in the air'
ExpectFail 'Aimed Shot does' (Verdict ($good -replace 'amount=1270', 'amount=870')) 'the bow does not count'
ExpectFail 'Steady Shot does' (Verdict ($good -replace 'amount=480', 'amount=150')) 'only the bonus'
ExpectFail 'Arcane Shot does' (Verdict ($good -replace 'amount=320', 'amount=640')) 'twice'
Expect 'PASS' (Verdict ($good -replace 'amount=480', 'amount=395')) 'a weak Steady Shot, 25 December'
ExpectFail 'Steady Shot does' (Verdict ($good -replace 'amount=480', 'amount=545')) 'Steady Shot counts the arrow'
Expect 'PASS' (Verdict ($good -replace 'amount=320;crit=0', 'amount=646;crit=1' -replace 'amount=480;crit=0', 'amount=798;crit=1')) 'only critical hits, 25 December'
ExpectFail 'Arcane Shot does' (Verdict ($good -replace 'amount=320;crit=0', 'amount=320;crit=1')) 'a critical hit does nothing more'
ExpectFail 'character window' (Verdict ($good -replace 'low=332;high=477', 'low=1;high=2')) 'no bow in the window'
ExpectFail 'one arrow' (Verdict (Without $good '*count=396')) 'Arcane Shot takes none'
ExpectSetup 'other arrows' (Verdict ($good -replace 'item=28056', 'item=2512' -replace 'low=332;high=477', 'low=242;high=390')) 'the arrows of its creation, 25 December'
ExpectFail 'one arrow' (Verdict ($good -replace 'count=396', 'count=390')) 'too many'
ExpectSetup 'did not land' (Verdict ($good[0..3] + '73.00|setup|Aimed Shot did not land' + '73.00|done|hits=0')) 'no shot'

# --- 6.100 Throw
$test = '6.100'
$good = @('0.00|ready|Thrower', '0.05|worn|now=75;max=75', '13.00|met|select', '14.00|worn|now=74;max=75', (Shot '14.40' 'Throw' 120 0 'RANGE' 'Thrower'), '14.45|met|throw', '17.00|worn|now=73;max=75', (Shot '17.40' 'Throw' 250 1 'RANGE' 'Thrower'), '17.45|met|second',
    '20.00|worn|now=72;max=75', (Shot '20.40' 'Throw' 140 0 'RANGE' 'Thrower'), '20.45|met|third', '22.50|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'RANGE_DAMAGE(.*);amount=250;crit=1', 'RANGE_MISSED$1;how=MISS')) 'a miss wears too'
ExpectFail 'does 107' (Verdict ($good -replace 'amount=120', 'amount=40')) 'too little'
ExpectFail 'wears one' (Verdict (Without $good '*worn|now=7[234]*')) 'it does not wear'
ExpectFail 'wears one' (Verdict ($good -replace 'now=72', 'now=60')) 'it wears too fast'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*worn|*')) 'no durability in the tooltip'
ExpectSetup 'did not reach' (Verdict ($good[0..2] + '38.00|setup|Throw did not reach the dummy' + '38.00|done|hits=0')) 'no throw'

# --- 6.101 The wand repeats
$test = '6.101'
function Bolt([string] $at, [int] $amount = 200) { Shot $at 'Shoot' $amount 0 'RANGE' 'Wandshot' }
$good = @('0.00|ready|Wandshot', '0.05|repeats|on=0', '0.05|position|x=500000;y=500000', '13.00|met|select', '13.40|repeats|on=1', (Bolt '14.40'), '14.45|met|shoot', (Bolt '16.10'), (Bolt '17.80'), (Bolt '19.50'), (Bolt '21.20'), (Bolt '22.90'), '23.50|met|goes on',
    '24.00|cast|succeeded;spell=Fire Blast', '24.05|repeats|on=0', '24.10|met|fire', '28.20|met|quiet', '28.20|step|again', '29.00|repeats|on=1', (Bolt '30.00'), '30.05|met|again', '30.05|step|step', '31.00|position|x=500100;y=500000', '31.05|repeats|on=0', '35.10|met|step', '35.10|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'every 1\.7' (Verdict ($good | Where-Object { $_ -notmatch '^(16|17|19|21|22)\..*log' })) 'one shot and no more'
ExpectFail 'every 1\.7' (Verdict ($good + (Bolt '15.20'))) 'too fast'
ExpectFail 'does 140' (Verdict ($good -replace 'amount=200', 'amount=30')) 'too little'
ExpectFail 'stops after Fire Blast' (Verdict ($good + (Bolt '25.60'))) 'it shoots on'
ExpectFail 'stops after a step' (Verdict ($good + (Bolt '33.00'))) 'it shoots while the mage has walked'
ExpectFail 'button goes out after Fire Blast' (Verdict (Without $good '24.05|*')) 'the button flashes on'
Expect 'INCONCLUSIVE' (Verdict (Without $good '31.00|position*')) 'the mage did not walk'
ExpectSetup 'did not shoot' (Verdict ($good[0..3] + '38.00|setup|the wand did not shoot' + '38.00|done|hits=0')) 'no shot'

# --- 6.102 Auto Shot and walking. The arrows tell the moment of a shot.
$test = '6.102'
function Arrow([string] $at, [int] $left) { "$at|ammo|item=28056;count=$left" }
$good = @('0.00|ready|Marksman', '0.05|repeats|on=0', (Arrow '0.05' 400), '13.00|met|select', '13.30|repeats|on=1', (Arrow '14.00' 399), (Shot '14.40' 'Auto Shot' 380), '14.45|met|shot', (Arrow '16.90' 398), (Arrow '19.80' 397), '21.50|met|speed', '21.50|step|aside',
    '22.00|position|x=500100;y=500000', '23.80|position|x=502000;y=500000', '25.70|position|x=504000;y=500000', (Arrow '26.20' 396), '29.05|met|aside', '29.05|step|return', (Arrow '29.10' 395), '29.60|position|x=503900;y=500000', '33.30|position|x=500000;y=500000', (Arrow '33.80' 394), '36.60|met|return',
    (Arrow '36.70' 393), (Shot '37.10' 'Auto Shot' 380), '37.15|met|next', '37.15|step|toggle', '37.50|repeats|on=0', '37.90|repeats|on=1', (Arrow '39.60' 392), (Arrow '42.50' 391), '43.20|met|toggle', '43.20|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'while it walks' (Verdict ($good -replace '^26\.20\|ammo', '24.00|ammo')) 'it shoots while it walks'
ExpectFail 'half a second' (Verdict ($good -replace '^26\.20\|ammo', '28.40|ammo')) 'it waits a whole turn'
ExpectFail 'half a second' (Verdict ($good -replace '^26\.20\|ammo', '25.75|ammo')) 'at once'
ExpectFail 'no early' (Verdict ($good -replace '^39\.60\|ammo', '38.40|ammo')) 'off and on is faster'
ExpectFail 'every 2\.9' (Verdict ($good -replace '^16\.90\|ammo', '15.50|ammo')) 'too fast'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*position*')) 'the hunter did not walk'
Expect 'INCONCLUSIVE' (Verdict (Without $good '37.[59]0|repeats*')) 'the key did not turn it off'
ExpectSetup 'did not begin' (Verdict ($good[0..3] + '38.00|setup|Auto Shot did not begin' + '38.00|done|hits=0')) 'no shot'

# --- 6.103 Heroic Strike of an enemy
$test = '6.103'
function Blow([string] $at, [int] $amount, [string] $kind = 'SWING_DAMAGE;spell=Attack', [string] $more = '') { "$at|log|$kind;by=Razormane Defender;to=Struck;amount=$amount;crit=0$more" }
$good = @('0.00|ready|Struck', '20.00|met|reach', (Blow '21.00' 14), '21.05|met|fight', (Blow '23.00' 12), (Blow '25.00' 10 'SWING_DAMAGE;spell=Attack' ';blocked=4'), (Blow '27.00' 43 'SPELL_DAMAGE;spell=Heroic Strike'), '27.05|met|struck', (Blow '29.00' 13), '39.10|met|more', '39.10|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'amount=43;crit=0', 'amount=38;crit=0;blocked=5')) 'partly blocked'
# 17 to 22 of the weapon, 11 of the spell and 2 for every level above 1 (EffectRealPointsPerLevel1 of 25710), less the armor.
ExpectFail 'does 38 to 50' (Verdict ($good -replace 'amount=43', 'amount=29')) 'the weapon does not count'
ExpectFail 'does 38 to 50' (Verdict ($good -replace 'amount=43', 'amount=24')) 'the level does not count'
ExpectFail 'More than' (Verdict ($good -replace 'amount=1[0234]', 'amount=43')) 'an ordinary blow does the same'
ExpectSetup 'no Heroic Strike' (Verdict ($good[0..5] + '81.00|setup|no Heroic Strike landed' + '81.00|done|hits=0')) 'it never came'
ExpectSetup 'Quilboar attacked' (Verdict ($good + '22.00|log|SWING_DAMAGE;spell=Attack;by=Quilboar;to=Struck;amount=5;crit=0')) 'a stranger'

# --- 6.107 Sinister Strike with a fast sword, 6.105 Evasion
$test = '6.107'
$good = '0.00|ready|Quickblade', '0.05|dodge|tenths=212', '0.05|buffs|names=', '13.00|met|select', '14.00|hit|health=99;rage=100;damage=262;after=60;crit=0', '16.00|hit|health=98;rage=80;damage=540;after=40;crit=1', '20.00|hit|health=97;rage=60;damage=295;after=20;crit=0', '20.05|met|strikes',
    '21.00|buffs|names=Evasion', '21.10|dodge|tenths=712', '21.15|met|evasion', '36.00|buffs|names=', '36.10|dodge|tenths=212', '36.15|met|gone', '37.70|met|after', '37.70|done|hits=3'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '238 to 300' (Verdict ($good -replace 'damage=262', 'damage=190')) 'the real speed of the sword counts'
ExpectFail '238 to 300' (Verdict ($good -replace 'damage=540', 'damage=300')) 'a critical hit that adds nothing'
ExpectFail 'adds 50' (Verdict (Without $good '*dodge|tenths=712')) 'the window does not change, D-29'
ExpectFail 'takes it off' (Verdict (Without $good '36.10|dodge*')) 'it stays'
ExpectSetup 'no Evasion' (Verdict ($good[0..7] + '35.00|setup|no Evasion' + '35.00|done|hits=3')) 'not used'

# --- 6.110 Thunderfury
$test = '6.110'
function Proc([string] $at, [int] $amount = 300) { "$at|log|SPELL_DAMAGE;spell=Thunderfury;by=Proccer;to=Theramore Combat Dummy;amount=$amount;crit=0" }
$good = @('0.00|ready|Proccer', '0.05|hand|item=19019', '13.00|met|select', '14.00|log|SWING_DAMAGE;spell=Attack;by=Proccer;to=Theramore Combat Dummy;amount=200;crit=0', '14.05|met|fight', (Proc '20.00'), '20.05|marks|names=Thunderfury', (Proc '40.00'), (Proc '61.00'), '74.10|met|minute', '74.10|done|hits=0')
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'six times' (Verdict (Without $good '*spell=Thunderfury*')) 'never'
ExpectFail 'six times' (Verdict ($good + (1..15 | ForEach-Object { Proc "$(41 + $_).50" }))) 'with every blow'
ExpectFail 'debuff' (Verdict (Without $good '*marks*')) 'no debuff'
ExpectFail 'damage of its own' (Verdict ($good -replace 'SPELL_DAMAGE(.*);amount=300;crit=0', 'SPELL_MISSED$1;how=IMMUNE')) 'the dummy is immune'
ExpectSetup 'not in the hand' (Verdict ($good -replace 'item=19019', 'item=871')) 'another weapon'
ExpectSetup 'no blow' (Verdict ($good[0..2] + '33.00|setup|no blow on the dummy' + '33.00|done|hits=0')) 'too far away'

# --- 6.111 Flurry Axe
$test = '6.111'
$swings = @(0..20 | ForEach-Object { ('{0:0.00}' -f (20 + 1.5 * $_)).Replace(',', '.') } | ForEach-Object { "$_|log|SWING_DAMAGE;spell=Attack;by=Proccer;to=Theramore Combat Dummy;amount=150;crit=0" })
$good = @('0.00|ready|Proccer', '0.05|hand|item=19019', '13.00|met|select', '14.00|hand|item=871', '16.00|met|axe') + $swings + '30.55|log|SWING_MISSED;spell=Attack;by=Proccer;to=Theramore Combat Dummy;how=DODGE' + '130.00|met|two minutes' + '130.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'INCONCLUSIVE' (Verdict (Without $good '30.55*')) 'bad luck'
ExpectFail 'second blow' (Verdict ($good + ($swings -replace '^(\d+\.\d)0', '${1}4'))) 'with every blow'
ExpectSetup 'not in the hand' (Verdict (Without $good '14.00|hand*')) 'the sword stayed in the hand'

# --- 8.1 a raid at level 8, and 8.2 heroic
$test = '8.1'
$ask = '{"packets":[{"who":"Daredevil","dir":"C2S","opcode":809,"name":"MSG_SET_DUNGEON_DIFFICULTY","len":4}]}'
$login = '{"packets":[{"who":"Daredevil","dir":"S2C","opcode":809,"name":"MSG_SET_DUNGEON_DIFFICULTY","len":12}]}'
$outside = '0.00|ready|Daredevil', '0.05|inside|on=0;zone=Silithus', '0.05|difficulty|mode=1', '18.00|met|heroic', '18.00|step|normal', '19.00|difficulty|mode=1', '21.00|met|normal'
$heroic = '13.00|difficulty|mode=2', '13.00|chat|Dungeon Difficulty set to Heroic.'
$enter = "30.00|inside|on=1;zone=Ruins of Ahn'Qiraj", '30.00|met|enter', '95.10|met|minute', '95.10|done|hits=0'
$stays = '61.00|timeout|enter', '61.00|done|hits=0'
Expect 'PASS' (Verdict ($outside + $heroic + $enter) 20 $ask) 'good record'
Expect 'PASS' (Verdict (($outside + $heroic + $enter -replace '^30.00.inside.*', '30.00|inside|on=1;zone=Silithus') + "30.25|inside|on=1;zone=Ruins of Ahn'Qiraj") 20 $ask) 'the name of the zone follows a moment later'
ExpectFail 'The raid opens' (Verdict ($outside + $heroic + $enter -replace '^30.00.inside.*', '30.00|inside|on=1;zone=Silithus') 20 $ask) 'another place'
Expect 'INCONCLUSIVE' (Verdict ($outside + $enter) 20 $login) 'the client itself refuses; the packet of the login is another one'
ExpectFail 'difficulty is heroic' (Verdict ($outside + $enter) 20 $ask) 'the server does not answer'
ExpectFail 'The raid opens' (Verdict ($outside + $heroic + '25.00|error|You must be in a raid group to enter this instance.' + $stays) 20 $ask) 'refused without a raid group'
ExpectFail 'No word' (Verdict ($outside + $heroic + $enter + '20.00|chat|You must be at least level 70 to enter.') 20 $ask) 'a word about the level'
ExpectFail 'Still inside' (Verdict ($outside + $heroic + $enter + '80.00|inside|on=0;zone=Silithus') 20 $ask) 'put out after 50 seconds'
Expect 'INCONCLUSIVE' (Verdict ($outside + $heroic + $stays) 20 $ask) 'it missed the portal'
# The record of 25 December: this client has no function of that name, and after the error the add-on wrote nothing more.
ExpectSetup 'the add-on broke: .*GetDungeonDifficulty' (Verdict ('0.00|ready|Daredevil', "0.04|lua|ClientE2E.lua:373: attempt to call global 'GetDungeonDifficulty' (a nil value)", '0.05|chat|Dungeon Difficulty set to Heroic.') 20 $ask) 'the add-on broke'

# --- 6.112 Flurry and Deep Wounds
$test = '6.112'
$swing = { param($at, $crit) "$at|log|SWING_DAMAGE;spell=Attack;by=Flurried;to=Theramore Combat Dummy;amount=$(300 + 300 * $crit);crit=$crit" }
$bleed = 'log|SPELL_PERIODIC_DAMAGE;spell=Deep Wound;by=Flurried;to=Theramore Combat Dummy;amount=40;crit=0'
$good = '0.00|ready|Flurried', '0.05|buffs|names=', '0.05|marks|names=', '13.00|met|select', (& $swing '14.00' 0), '14.00|met|blow', (& $swing '17.60' 0), (& $swing '21.20' 1), '21.25|buffs|names=Flurry', '21.25|marks|names=Deep Wound', "24.20|$bleed",
    (& $swing '24.00' 0), (& $swing '26.80' 0), "27.20|$bleed", (& $swing '29.60' 0), '29.65|buffs|names=', (& $swing '33.20' 0), (& $swing '36.80' 0), '89.00|met|fight', '89.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'comes with a critical' (Verdict ($good | Where-Object { $_ -notmatch 'names=Flurry' })) 'no Flurry'
ExpectFail 'comes with a critical' (Verdict ($good -replace '^21.25\|buffs', '18.00|buffs')) 'Flurry after an ordinary blow'
ExpectFail '2.8 seconds' (Verdict (($good -replace '^24.00', '24.80' -replace '^26.80', '28.40' -replace '^29.60', '32.00' -replace '^29.65', '32.05') -replace '^33.20', '35.60' -replace '^36.80', '39.20')) 'not faster'
ExpectFail 'three ordinary' (Verdict ($good -replace '^29.65\|buffs', '26.85|buffs')) 'gone after two'
ExpectFail 'three ordinary' (Verdict ($good -replace '^29.65\|buffs', '33.25|buffs')) 'gone after four'
ExpectFail 'Deep Wounds' (Verdict (Without $good '*PERIODIC*')) 'it does not bleed'
ExpectFail 'Deep Wounds' (Verdict (Without $good '*Deep Wound')) 'no debuff'
Expect 'INCONCLUSIVE' (Verdict ($good | Where-Object { $_ -notmatch 'crit=1|Flurry|Deep Wound' })) 'no critical blow by chance'
ExpectSetup 'no blow' (Verdict ($good[0..3] + '53.00|setup|no blow on the dummy' + '53.00|done|hits=0')) 'too far away'

# --- 6.114 Lightning Shield
$test = '6.114'
$claw = 'log|SWING_DAMAGE;spell=Attack;by=Razormane Defender;to=Stormshield;amount=22;crit=0'
$spark = 'log|SPELL_DAMAGE;spell=Lightning Shield;by=Stormshield;to=Razormane Defender;amount=29;crit=0'
$good = '0.00|ready|Stormshield', '0.05|buffs|names=', '13.00|buffs|names=Lightning Shield', '13.00|met|shield', '16.00|met|pull', "20.00|$claw", "20.05|$spark", "22.00|$claw", "24.00|$claw", "24.05|$spark", "26.00|$claw", "28.00|$claw", "28.05|$spark", '28.10|buffs|names=', '28.10|met|spent',
    "30.00|$claw", "32.00|$claw", '34.10|met|after', '34.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'three times' (Verdict ($good + "32.05|$spark")) 'a fourth time'
ExpectFail 'three times' (Verdict (($good -replace '^28.05.*', '28.06|x') -replace '^28.10', '24.10')) 'gone after the second'
ExpectFail 'Every time with' (Verdict ($good -replace '^24.05', '25.00')) 'it strikes by itself'
ExpectFail 'gone with the third' (Verdict ((Without $good '28.10*') + '76.00|timeout|spent' -replace '^34.10\|done', '76.00|done')) 'the buff stays'
ExpectSetup 'attacked too' (Verdict ($good + '25.00|log|SWING_DAMAGE;spell=Attack;by=Razormane Hunter;to=Stormshield;amount=20;crit=0')) 'a second enemy'
ExpectSetup 'did not reach' (Verdict ($good[0..3] + '53.00|setup|Lightning Bolt did not reach the Defender' + '53.00|done|hits=0')) 'too far away'

# --- 6.115 Seal of Command
$test = '6.115'
$blows = @(0..16 | ForEach-Object { "$(16 + $_ * 3.5)|log|SWING_DAMAGE;spell=Attack;by=Commander;to=Theramore Combat Dummy;amount=300;crit=0" })
$proc = 'log|SPELL_DAMAGE;spell=Seal of Command;by=Commander;to=Theramore Combat Dummy;amount=210;crit=0'
$rest = @(2, 5, 7, 9, 12 | ForEach-Object { "$(16.1 + $_ * 3.5)|$proc" })
$good = @('0.00|ready|Commander', '0.05|buffs|names=', '13.00|met|select', '14.00|buffs|names=Seal of Command', '14.00|met|seal', '16.00|met|blow', '16.00|step|minute') + $blows + $rest + '76.00|met|minute' + '76.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '2 to 13' (Verdict (Without $good '*Seal of Command;by*')) 'it never strikes'
ExpectFail '2 to 13' (Verdict ($good + @(0, 1, 3, 4, 6, 8, 10, 11, 13 | ForEach-Object { "$(16.1 + $_ * 3.5)|$proc" }))) 'with every blow'
ExpectFail 'Only with an own' (Verdict ($good + "18.00|$proc")) 'without a blow'
ExpectSetup 'seal was off' (Verdict ($good + '40.00|buffs|names=')) 'the seal ran out'
ExpectSetup 'only 5 blows' (Verdict (@($good | Where-Object { $_ -notin $blows }) + $blows[0..4])) 'the attack stopped'

# --- 6.116, 6.117 and 6.143 Bars, Presence of Mind and Clearcasting
$test = '6.116'
$again = 'cast|failed;spell=Fireball'
$good = '0.00|ready|Pyromancer', '0.05|bars|spell=none', '0.05|buffs|names=', '0.05|rage|now=6000', '0.05|cooldown3|tenths=0', '0.05|cooldown4|tenths=0', '13.00|met|select', '14.00|bars|spell=Fireball;channel=0;ends=1700', "14.60|$again", "15.20|$again", "15.80|$again", "16.40|$again",
    '17.00|cast|succeeded;spell=Fireball', '17.00|rage|now=5575', '17.05|bars|spell=none', '17.60|met|pressed', '18.00|bars|spell=Frostbolt;channel=0;ends=2100', '21.00|cast|succeeded;spell=Frostbolt', '21.00|rage|now=5245', '21.05|bars|spell=none', '21.60|met|frost',
    '22.00|cast|succeeded;spell=Fire Blast', '22.00|rage|now=4780', '22.05|cooldown3|tenths=65', '22.10|met|blast', '24.00|met|rest', '24.50|buffs|names=Presence of Mind', '24.50|met|mind', '26.00|cast|succeeded;spell=Fireball', '26.00|rage|now=4355', '26.05|buffs|names=', '26.05|cooldown4|tenths=1800', '26.10|met|instant',
    '27.60|bars|spell=Fireball;channel=0;ends=3060', '27.60|met|normal', '30.60|cast|succeeded;spell=Fireball', '30.60|rage|now=3930', '30.65|bars|spell=none', '30.70|met|its end', '31.00|bars|spell=Fireball;channel=0;ends=3250', '32.50|cast|succeeded;spell=Fireball', '32.50|rage|now=3900', '32.55|bars|spell=none',
    '33.40|buffs|names=Clearcasting', '33.40|met|clear', '34.00|bars|spell=Fireball;channel=0;ends=3700', '37.00|cast|succeeded;spell=Fireball', '37.00|rage|now=3912', '37.05|buffs|names=', '37.05|bars|spell=none', '37.10|met|free', '38.30|met|after', '38.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
# D-30: every press started the cast over.
ExpectFail '6.143' (Verdict (($good -replace '^17.00\|(cast|rage).*', '17.00|x') + '15.20|bars|spell=Fireball;channel=0;ends=1820' + '16.40|bars|spell=Fireball;channel=0;ends=1940' -replace '^17.05', '17.90')) 'the cast starts over'
Expect 'INCONCLUSIVE' (Verdict (Without $good "*$again")) 'pressed only once'
Expect 'PASS' (Verdict ($good -replace [regex]::Escape($again), 'error|Another action is in progress')) 'only the red text'
ExpectFail 'bar of Fireball' (Verdict ($good -replace 'ends=1700', 'ends=1750' -replace '^17.0(.)\|(cast|rage|bars)', '17.5$1|$2')) 'the talent does nothing for Fireball'
ExpectFail 'bar of Frostbolt' (Verdict ($good -replace 'ends=2100', 'ends=2050')) 'too short'
ExpectFail 'Fire Blast waits' (Verdict ($good -replace 'tenths=65', 'tenths=80')) 'the talent does nothing for Fire Blast'
ExpectFail 'has no bar' (Verdict (($good + '25.00|bars|spell=Fireball;channel=0;ends=2800' + '26.02|bars|spell=none'))) 'a bar with Presence of Mind'
ExpectFail 'next one takes' (Verdict (Without ($good -replace 'ends=3060', 'ends=2910') 'x')) 'the next one is short too'
ExpectFail 'cooldown begins' (Verdict ($good -replace '^26.05\|cooldown4', '24.55|cooldown4')) 'at once'
ExpectFail 'cooldown begins' (Verdict (Without $good '*tenths=1800')) 'no cooldown'
ExpectFail 'costs no mana' (Verdict ($good -replace 'now=3912', 'now=3475')) 'the full price'
ExpectFail 'takes Clearcasting away' (Verdict (Without $good '37.05|buffs*')) 'it stays'
ExpectSetup 'no Clearcasting' (Verdict ($good[0..42] + '150.00|setup|no Clearcasting in two minutes' + '150.00|done|hits=0')) 'no luck'

# --- 6.118 Improved Heroic Strike
$test = '6.118'
$good = '0.00|ready|Heroics', '13.00|met|select', '16.00|met|rage', '18.00|hit|health=99;rage=22;damage=400;after=10;crit=0', '22.00|hit|health=98;rage=15;damage=800;after=3;crit=1', '26.00|hit|health=97;rage=30;damage=410;after=18;crit=0', '26.00|met|three', '26.00|done|hits=3'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '12 rage' (Verdict ($good -replace 'rage=22', 'rage=25')) 'the full 15'
ExpectSetup 'did not land' (Verdict ($good[0..3] + '76.00|setup|Heroic Strike did not land three times' + '76.00|done|hits=1')) 'missed too often'

# --- 6.119 Shadow Word: Pain and Inner Focus
$test = '6.119'
$pain = 'cast|succeeded;spell=Shadow Word: Pain'
$good = '0.00|ready|Innerfocus', '0.05|buffs|names=', '0.05|marks|names=', '0.05|rage|now=6000', '13.00|met|select', "14.00|$pain", '14.00|rage|now=5425', '14.10|marks|names=Shadow Word: Pain', '14.10|met|pain', '38.10|marks|names=', '38.10|met|gone', '39.00|buffs|names=Inner Focus', '39.00|met|focus',
    "40.70|$pain", '40.75|buffs|names=', '40.75|met|free', '42.45|met|between', "43.00|$pain", '43.05|rage|now=4850', '43.05|met|paid', '44.25|met|after', '44.25|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'lasts 24' (Verdict ($good -replace '^38.10', '32.10')) 'only 18 seconds'
ExpectFail 'costs no mana' (Verdict ($good + '40.72|rage|now=4850' -replace '^43.05\|rage.*', '43.05|rage|now=4275')) 'the full price'
ExpectFail 'second one does' (Verdict (Without $good '43.05|rage*')) 'free for ever'
ExpectFail 'gone after the first' (Verdict (Without $good '40.75|buffs*')) 'it stays'
ExpectSetup 'no Inner Focus' (Verdict ($good[0..10] + '53.00|setup|no Inner Focus' + '53.00|done|hits=0')) 'not used'

# --- 6.120 Cold Blood
$test = '6.120'
$stab = 'log|SPELL_DAMAGE;spell=Eviscerate;by=Coldblood;to=Theramore Combat Dummy;amount=1900;crit=1'
$good = '0.00|ready|Coldblood', '0.05|buffs|names=', '13.00|met|select', '24.00|combo|count=5', '24.00|met|points', '25.00|buffs|names=Cold Blood', '25.00|met|cold', "26.20|$stab", '26.25|buffs|names=', '26.25|met|eviscerate', '27.75|met|after', '27.75|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'is critical' (Verdict ($good -replace 'crit=1', 'crit=0')) 'an ordinary one'
ExpectFail 'gone with it' (Verdict (Without $good '26.25|buffs*')) 'it stays'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'SPELL_DAMAGE(.*)amount=1900;crit=1', 'SPELL_MISSED$1amount=0;crit=0')) 'it was dodged'
ExpectSetup 'no five' (Verdict ($good[0..2] + '63.00|setup|no five combo points' + '63.00|done|hits=0')) 'out of reach'

# --- 6.148 The enemy of a companion that falls
$test = '6.148'
$bite = 'log|SWING_DAMAGE;spell=Attack;by=Starving Mountain Lion;to=Bereaved;amount=24;crit=0'
$good = '0.00|ready|Bereaved', '0.05|combat|on=0', '0.05|victim|name=none', '14.00|met|summon', '15.00|pet|name=Decoy;health=100', '15.00|enemy|health=100;dead=0', '15.00|met|select', '16.00|victim|name=Decoy', '26.00|enemy|health=90;dead=0', '26.00|met|worn down',
    '28.00|log|SPELL_DAMAGE;spell=Fireball;by=Bereaved;to=Starving Mountain Lion;amount=20;crit=0', '28.00|combat|on=1', '28.00|enemy|health=87;dead=0', '28.00|met|fireball', '40.00|pet|name=Decoy;health=0', '40.00|met|fall', '40.10|victim|name=Bereaved', "42.50|$bite", '42.50|met|mine', '45.00|met|after', '45.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
# D-32: it went home, whole again.
ExpectFail 'attacks the player' (Verdict ($good[0..15] + '40.10|victim|name=none' + '40.10|combat|on=0' + '40.10|enemy|health=100;dead=0' + '65.00|timeout|mine' + '65.00|done|hits=0')) 'it goes home'
ExpectFail 'does not end' (Verdict ($good + '40.20|combat|on=0' + '42.00|combat|on=1')) 'a new fight'
ExpectFail 'keeps its wounds' (Verdict ($good + '40.20|enemy|health=100;dead=0')) 'whole again'
ExpectSetup 'did not fall' (Verdict ($good[0..13] + '158.00|setup|the companion did not fall' + '158.00|done|hits=0')) 'the companion lives'
ExpectSetup 'left the companion' (Verdict ($good + '30.00|victim|name=Bereaved')) 'the mage drew it'
Expect 'PASS' (Verdict ($good + '30.00|victim|name=Bereaved' + '32.00|victim|name=Decoy')) 'the companion drew it back'
# The companion ran too far and all began again.
$twice = $good + '34.00|combat|on=0' + '34.00|enemy|health=100;dead=0' + '35.00|victim|name=Decoy' + '36.00|enemy|health=92;dead=0'
ExpectSetup 'had not hurt' (Verdict $twice) 'not hurt in the second fight'
Expect 'PASS' (Verdict ($twice + '37.00|log|SPELL_DAMAGE;spell=Fireball;by=Bereaved;to=Starving Mountain Lion;amount=20;crit=0' + '37.00|combat|on=1' + '37.00|enemy|health=89;dead=0')) 'hurt in the second fight'
ExpectSetup 'attacked too' (Verdict ($good + '30.00|log|SWING_DAMAGE;spell=Attack;by=Gray Bear;to=Bereaved;amount=24;crit=0')) 'a second enemy'

# --- The line of the world about its navigation library, from 32a2c66c on. Only the last start counts.
. (Join-Path $PSScriptRoot 'navigation.ps1')
$log = '10:00 Build: 4b68f28 (main)', '10:01 Navigation: NOT loaded, creatures walk in straight lines: no tbcnav', '11:00 Build: 32a2c66c (main)', '11:01 Navigation: loaded, creatures walk around obstacles (D:\mmaps)'
foreach ($case in @($log, 'loaded', 'loaded'), @($log[0..1], 'missing', 'not loaded'), @(($log + '12:00 Build: 32a2c66c (main)' + '12:01 Navigation: NOT loaded, creatures walk in straight lines: x'), 'missing', 'the last start'),
    @($log[0], 'unknown', 'a world from before the line'), @(($log + '12:00 Build: 4b68f28 (main)'), 'unknown', 'the line belongs to an earlier start')) {
    $cases++
    $got = NavigationState $case[0]
    if ($got -ne $case[1]) { throw "navigation $($case[2]) : expected $($case[1]), got $got" }
}

# --- The lines about buildings that the world could not read (D-84). Only the last start counts.
$log = '10:00 Build: 4b68f28 (main)', '10:01 Building Stormwind.wmo.vmo not loaded: enemies see and walk through its walls and floors. truncated', '10:02 gems not loaded: x', '10:03 Map tile 036_32_31.vmtile read in part: enemies see and walk through the buildings it still had. x'
foreach ($case in @($log, 2, 'a building and a tile'), @(($log + '11:00 Build: 5f8b1695 (main)'), 0, 'of an earlier start'), @($log[0], 0, 'none')) {
    $cases++
    $got = @(UnreadBuildings $case[0]).Count
    if ($got -ne $case[1]) { throw "unread buildings $($case[2]) : expected $($case[1]), got $got" }
}

# --- The line of the world about a setting that a test needs.
. (Join-Path $PSScriptRoot 'setting.ps1')
$log = '10:00 Build: b028676b (main)', '10:01 Setting: FreeEquipment.Enable is off', '11:00 Build: f31204e3 (main)', '11:01 Setting: FreeEquipment.Enable is on'
foreach ($case in @($log, 'on', 'on'), @($log[0..1], 'off', 'off'), @(($log + '12:00 Build: b028676b (main)'), 'unknown', 'the line belongs to an earlier start'), @(@($log[2], '11:01 Setting: Other.Enable is on'), 'unknown', 'another setting')) {
    $cases++
    $got = SettingState $case[0] 'FreeEquipment.Enable'
    if ($got -ne $case[1]) { throw "setting $($case[2]) : expected $($case[1]), got $got" }
}
# A build before the line of Hero.TrainerXp.Enable says nothing: then the settings file, if nobody wrote in it after the start (round 27).
$conf = '# Hero.TrainerXp.Enable = 0', 'Hero.TrainerXp.Enable = 1', 'Hero.TrainerXp.Other = 0'
$start = [datetime] '2026-12-28 21:01'
foreach ($case in @($conf, '20:00', 'on', 'on'), @(($conf + 'Hero.TrainerXp.Enable = 0'), '20:00', 'off', 'the last line counts'), @($conf, '21:30', 'unknown', 'written after the start'), @($conf[0, 2], '20:00', 'unknown', 'not in the file')) {
    $cases++
    $got = SettingInFile $case[0] ([datetime] "2026-12-28 $($case[1])") $start 'Hero.TrainerXp.Enable'
    if ($got -ne $case[2]) { throw "setting in the file, $($case[3]) : expected $($case[2]), got $got" }
}

# A login that failed says nothing about the ability.
$test = '6.4'
[IO.File]::WriteAllText($file, "ClientE2EResult = {`r`n`t[`"run`"] = `"r0`",`r`n}")
ExpectSetup 'another run' (& $evaluate -Test $test -Record $file -RunId 'r1') 'record of an earlier run'

# --- 3.8 Mr. Smite and his chest
$test = '3.8'
$phase = { param([double] $t, [int] $health, [string] $words)
    "$($t - 0.5)|enemy|health=$($health + 5);dead=0", "$t|enemy|health=$health;dead=0", "$t|said|by=Mr. Smite;text=$words", "$($t + 0.1)|debuffs|names=Smite Stomp",
    "$($t + 4)|near|ten=0", "$($t + 9.8)|debuffs|names=", "$($t + 14)|near|ten=1", "$($t + 16)|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Mr. Smite", "$($t + 16)|log|SWING_DAMAGE;spell=Attack;by=Shipmate;to=Mr. Smite;amount=350;crit=0" }
$start = '0.00|ready|Shipmate', '0.10|debuffs|names=', '20.00|enemy|health=100;dead=0', '20.00|near|ten=1', '24.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Mr. Smite', '24.50|log|SWING_DAMAGE;spell=Attack;by=Shipmate;to=Mr. Smite;amount=350;crit=0'
$end = , '100.00|done|hits=0'
$one = & $phase 30 65 'You land lubbers are tougher than I thought! I''ll have to improvise!'
$two = & $phase 60 32 'D''ah! Now you''re making me angry!'
$good = $start + $one + $two + $end
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'speaks below 66%' (Verdict ($good -replace '30\|enemy\|health=65', '30|enemy|health=72')) 'too early'
ExpectFail 'speaks below 33%' (Verdict ($start + $one + '60.00|enemy|health=20;dead=0' + $end)) 'no second phase'
ExpectFail 'stuns for 10 seconds at 66%' (Verdict ($good -replace '39.8\|debuffs', '34|debuffs')) 'a short stun'
ExpectFail 'stuns for 10 seconds at 33%' (Verdict (Without $good '60.1|debuffs*')) 'no stun the second time'
ExpectFail 'walks away meanwhile at 66%' (Verdict (Without $good '34|near*')) 'he stays'
ExpectFail 'player does not strike' (Verdict ($good + '33.00|log|SWING_DAMAGE;spell=Attack;by=Shipmate;to=Mr. Smite;amount=350;crit=0')) 'a blow of the stunned player'
ExpectFail 'companion does not strike' (Verdict ($good + '33.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Mr. Smite')) 'a blow of the stunned companion'
ExpectSetup 'in one blow' (Verdict ($good -replace '29.5\|enemy\|health=70', '29.5|enemy|health=95')) 'from 95% at once'
ExpectSetup 'not summoned' (Verdict ('0.00|ready|Shipmate', '40.00|setup|companion was not summoned', '40.00|done|hits=0')) 'no companion'

# --- 3.10 VanCleef and his Blackguards
$test = '3.10'
$good = '0.00|ready|Mutineer', '20.00|enemy|health=90;dead=0', '40.00|enemy|health=48;dead=0', '40.10|emote|by=Edwin VanCleef;text=%s calls more of his allies out of the shadows.', '42.00|foe|n=1;guid=A', '42.50|foe|n=2;guid=B', '46.50|met|stay', '46.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Two Blackguards attack' (Verdict ((Without (Without $good '*|foe|*') '46.5*') + '52.00|timeout|help' + '52.00|done|hits=0')) 'nobody comes'
ExpectFail 'No more than two' (Verdict ($good + '43.00|foe|n=3;guid=C')) 'three'
ExpectFail 'Within 8 seconds' (Verdict ($good -replace '42.50\|foe', '49.00|foe' -replace '46.50', '53.00')) 'late'
ExpectFail 'He calls' (Verdict ((Without $good '*|emote|*') -replace '46.50', '53.00')) 'without a word'
ExpectSetup 'joined before' (Verdict ($good + '30.00|foe|n=1;guid=C')) 'one of the ship'

# --- 7.11 Arugal from close by
$test = '7.11'
$good = '0.00|ready|Cursed', '0.10|debuffs|names=', '20.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Archmage Arugal', '26.00|debuffs|names=Thundershock', '26.00|met|shock', '30.90|debuffs|names=', '32.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Archmage Arugal',
    '46.00|said|by=Archmage Arugal;text=Release your rage!', '46.10|debuffs|names=Arugal''s Curse', '55.90|debuffs|names=', '61.00|debuffs|names=Thundershock', '65.90|debuffs|names=', '86.00|met|stay', '86.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (Without $good '6?.*|debuffs|*')) 'one shock in 60 seconds'
ExpectFail 'stuns for 5 seconds' (Verdict ($good -replace '30.90\|debuffs', '28.00|debuffs')) 'a short stun'
ExpectFail 'At most once' (Verdict ($good -replace '61.00\|debuffs', '55.00|debuffs')) 'after 29 seconds'
ExpectFail 'companion does not strike' (Verdict ($good + '28.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Archmage Arugal')) 'a blow of the stunned companion'
ExpectFail 'Release your rage' (Verdict (Without (Without $good '*|said|*') '*Curse')) 'no curse'
ExpectFail 'curse lasts' (Verdict ($good -replace '55.90\|debuffs', '50.00|debuffs')) 'a short curse'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*Curse')) 'the companion was the worgen'
# 6.199: he is more than 30 yards away and nobody has struck him for 15 seconds.
$far = '0.20|melee|near=1', '20.00|enemy|health=99;dead=0', '35.00|enemy|health=85;dead=0', '40.00|melee|near=0', '55.00|ally|SWING_DAMAGE;spell=Attack;by=Deckhand;to=Archmage Arugal', '78.00|log|SPELL_DAMAGE;spell=Void Bolt;by=Archmage Arugal;to=Cursed;amount=240;crit=0'
if (@((Verdict $good).Checks.Check) -match 'fights on from afar') { throw '7.11 judges a distance that was not there' }
$got = Verdict ($good + $far)
Expect 'PASS' $got 'he fights on from afar'
if (!(@($got.Checks.Check) -match 'fights on from afar')) { throw '7.11 does not judge the distance' }
ExpectFail 'fights on from afar' (Verdict ($good + $far + '71.00|enemy|health=100;dead=0')) 'whole again'
ExpectFail 'fights on from afar' (Verdict ($good + $far + '71.00|combat|on=0')) 'he gave up'
if (@((Verdict ($good + $far + '60.00|melee|near=1')).Checks.Check) -match 'fights on from afar') { throw '7.11 judges a fight from nearby' }
ExpectSetup 'no fight' (Verdict ('0.00|ready|Cursed', '50.00|setup|no fight with Arugal', '50.00|done|hits=0')) 'not noticed'

# --- 5.1 .habitat
$test = '5.1'
$good = '0.00|ready|Wolves', '14.00|chat|Wolves at the Tower of Azora: 25 of 25 alive.', '14.00|met|all', '20.00|death|Gray Forest Wolf', '20.00|met|kill', '22.00|chat|Wolves at the Tower of Azora: 24 of 25 alive, next in 10 min.', '23.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (($good -replace ' 24 of', ' 23 of') + '21.00|death|Gray Forest Wolf')) 'a second one died before the question'
ExpectFail 'one is one less|dead one' (Verdict ($good -replace ' 24 of', ' 25 of')) 'the dead one counts as alive'
ExpectFail 'All 25' (Verdict ($good -replace ' 25 of 25', ' 24 of 25')) 'one is missing from the start'
ExpectFail 'All 25' (Verdict ('0.00|ready|Wolves', '40.00|timeout|all', '40.00|done|hits=0')) 'no answer'
ExpectSetup 'no wolf died' (Verdict ($good[0..2] + '70.00|setup|no wolf died' + '70.00|done|hits=0')) 'no kill'

# --- 6.135 a locked box in the bags
$test = '6.135'
$good = '0.00|ready|Locksmith', '0.10|bag|i16884=1;i4638=1;i5060=1', '0.10|money|copper=100', '0.10|step|locked', '14.00|error|Item is locked.', '14.00|met|locked', '14.00|step|pick', '20.00|loot|n=1;count=0;item=35 Silver', '20.00|loot|n=2;count=1;item=Minor Mana Potion',
    '20.00|met|pick', '20.00|step|empty', '21.00|money|copper=3600', '21.50|bag|i16884=0;i4638=1;i5060=1', '21.60|met|empty', '21.60|step|gone', '23.30|met|gone', '23.30|step|steel', '24.00|error|Skill not high enough', '24.00|met|steel', '24.00|step|calm', '25.70|met|calm', '25.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'locked box does not open' (Verdict ($good + '13.00|loot|n=1;count=0;item=35 Silver')) 'open at once'
ExpectFail 'Pick Lock opens it' (Verdict ($good[0..6] + '40.00|timeout|pick' + '40.00|done|hits=0')) 'it stays shut'
ExpectFail 'money is in the purse' (Verdict (Without $good '21.00|money*')) 'no money'
ExpectFail 'empty box is gone' (Verdict ($good -replace 'i16884=0', 'i16884=1')) 'the box stays'
ExpectFail 'Steel Lockbox refuses' (Verdict ($good + '23.50|loot|n=1;count=1;item=Linen Cloth')) 'opens without the skill'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'Skill not high enough', 'Another action is in progress')) 'refused for another reason'
ExpectSetup 'not in the bags' (Verdict ($good -replace '0.10\|bag\|i16884=1', '0.10|bag|i16884=0')) 'second run on one world'
ExpectSetup 'Thieves. Tools' (Verdict ($good -replace 'i5060=1', 'i5060=0')) 'no tools: Pick Lock cannot work'

# --- 6.136 a clam
$test = '6.136'
$good = '0.00|ready|Locksmith', '0.10|bag|i7973=1;i7974=0', '0.10|step|clam', '13.00|loot|n=1;count=1;item=Zesty Clam Meat', '13.00|met|clam', '13.00|step|eat', '14.00|bag|i7973=0;i7974=1', '14.10|met|eat', '14.10|step|end', '15.80|met|end', '15.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'clam has' (Verdict ($good[0..2] + '30.10|timeout|clam' + '30.10|done|hits=0')) 'it stays shut'
ExpectFail 'clam has' (Verdict ($good -replace 'i7974=1', 'i7974=0')) 'no meat'
ExpectFail 'clam is gone' (Verdict ($good -replace '14.00\|bag\|i7973=0', '14.00|bag|i7973=1')) 'the clam stays'
ExpectSetup 'not in the bags' (Verdict ($good -replace 'i7973=1', 'i7973=0')) 'second run on one world'

# --- 6.140 Disenchant, 6.141 Prospecting
$test = '6.140'
$good = '0.00|ready|Artisan', '0.10|bag|i25110=1;i7005=1;i23424=12;i23425=5', '0.10|step|knife', '16.00|loot|n=1;count=2;item=Large Brilliant Shard', '16.00|met|knife', '16.00|step|dust', '17.00|bag|i25110=0;i7005=1;i23424=12;i23425=5', '17.00|met|dust', '17.00|step|knife gone', '18.70|met|knife gone',
    '18.70|step|plain knife', '19.50|error|Item cannot be disenchanted', '19.50|met|plain knife', '21.00|step|ore', '24.00|loot|n=1;count=1;item=Flame Spessarite', '24.00|met|ore', '24.00|step|gems', '25.00|bag|i25110=0;i7005=1;i23424=7;i23425=5', '25.00|met|gems', '25.00|step|five less', '26.70|met|five less',
    '26.70|step|ore again', '30.00|loot|n=1;count=2;item=Shadow Draenite', '30.00|met|ore again', '30.00|step|more gems', '31.00|bag|i25110=0;i7005=1;i23424=2;i23425=5', '31.00|met|more gems', '31.00|step|ten less', '32.70|met|ten less',
    '32.70|step|two ores', '33.50|error|Need at least 5 Fel Iron Ore', '33.50|met|two ores', '35.00|step|hard ore', '36.00|error|Skill not high enough', '36.00|met|hard ore', '37.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Disenchant opens' (Verdict ($good[0..2] + '40.00|timeout|knife' + '40.00|done|hits=0')) 'no window'
ExpectFail 'knife is gone' (Verdict ($good -replace 'i25110=0', 'i25110=1')) 'the knife stays'
ExpectFail 'plain knife cannot' (Verdict ($good + '19.20|loot|n=1;count=1;item=Strange Dust')) 'dust of a plain knife'
ExpectFail 'five ores each time' (Verdict ($good -replace 'i23424=7', 'i23424=11')) 'one ore each time'
ExpectFail 'Two ores are not enough' (Verdict ($good + '34.00|bag|i25110=0;i7005=1;i23424=0;i23425=5')) 'the last two are taken'
ExpectFail 'Adamantite asks' (Verdict ($good + '36.50|bag|i25110=0;i7005=1;i23424=2;i23425=0')) 'hard ore without the skill'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'Item cannot be disenchanted', 'Another action is in progress')) 'refused for another reason'
ExpectSetup 'not in the bags' (Verdict ($good -replace '0.10\|bag\|i25110=1', '0.10|bag|i25110=0')) 'second run on one world'

# --- 6.139 Pick Pocket
$test = '6.139'
$good = '0.00|ready|Cutpurse', '0.10|buffs|names=', '0.10|combat|on=0', '0.10|money|copper=100', '15.00|buffs|names=Stealth', '20.00|step|pick', '21.00|loot|n=1;count=0;item=1 Silver 20 Copper', '21.00|met|pick', '21.00|step|take', '22.00|money|copper=220', '22.00|met|take',
    '22.00|step|rich', '23.70|met|rich', '23.70|step|again', '24.50|error|Your target has already had its pockets picked', '24.50|met|again', '26.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'pockets open' (Verdict ($good[0..5] + '34.00|timeout|pick' + '34.00|done|hits=0')) 'no window'
ExpectFail 'pockets open' (Verdict ($good -replace 'n=1;count=0;item=.*', 'n=0')) 'an empty window'
ExpectFail 'money is in the purse' (Verdict (Without $good '22.00|money*')) 'no money'
ExpectFail 'Stealth stays' (Verdict ($good + '21.20|buffs|names=')) 'visible at once'
ExpectFail 'No fight' (Verdict ($good + '21.30|combat|on=1')) 'the enemy noticed'
ExpectFail 'second time' (Verdict ($good + '24.20|loot|n=1;count=0;item=1 Silver')) 'money again'
# Round 28: Stealth was still on from the login before, and the key switched it off.
ExpectSetup 'no Stealth' (Verdict (($good -replace '^20.00\|step\|pick', '19.00|buffs|names=') + '20.00|step|pick')) 'seen before the first try'
if ((& (Join-Path $PSScriptRoot 'tests\6.139.ps1')).Helpers.F6 -ne '/cast [nostealth] Stealth') { throw '6.139 switches Stealth off when it is on already' }
$dry = (Without (Without $good '*pockets picked') '24.50|met*') + '35.00|timeout|again'
ExpectFail 'second time' (Verdict ($dry -replace '26.00\|done', '35.10|done')) 'silence'
Expect 'INCONCLUSIVE' (Verdict (($dry -replace '26.00\|done', '35.10|done') + '30.00|error|Out of range.')) 'the enemy walked off'
ExpectSetup 'could not reach' (Verdict ($good[0..4] + '45.00|setup|could not reach the Night Blade' + '45.00|done|hits=0')) 'too far away'

# --- 6.170 bear, 6.171 cat
$test = '6.170'
$sheet = { param([double] $t, [int] $armor, [int] $health, [int] $speed) "$t|sheet|armor=$armor;health=$health;speed=$speed" }
$good = @('0.00|ready|Shifter', '0.10|powertype|kind=0', '0.10|rage|now=3815', '0.10|buffs|names=') + (& $sheet 0.1 2027 6042 360) + '14.00|step|bear' + '14.50|powertype|kind=1' + '14.50|rage|now=10' + '14.60|met|bear' + '14.60|step|sheet' + (& $sheet 15 9615 7260 250) +
    '17.10|met|sheet' + '17.10|step|cat' + '18.00|powertype|kind=3' + '18.00|rage|now=40' + '18.10|met|cat' + '18.10|step|energy' + (& $sheet 18.5 2027 6100 100) + '20.00|rage|now=60' + '22.00|rage|now=80' + '25.10|met|energy' +
    '26.00|buffs|names=Tiger''s Fury' + '26.00|met|fury' + '26.10|step|bear again' + '27.00|met|bear again' + '27.10|buffs|names=' + '28.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives a rage bar' (Verdict ($good[0..5] + '26.00|timeout|bear' + '26.00|done|hits=0')) 'no bear'
ExpectFail '10 rage' (Verdict ($good -replace '14.50\|rage\|now=10', '14.50|rage|now=0')) 'an empty bar'
ExpectFail 'four times the armor' (Verdict ($good -replace 'armor=9615', 'armor=5000')) 'less armor'
ExpectFail 'more health' (Verdict ($good -replace 'health=7260', 'health=6042')) 'the same health'
ExpectFail 'every 2.5 seconds' (Verdict ($good -replace 'speed=250', 'speed=360')) 'the speed of the staff'
ExpectFail 'energy bar' (Verdict ($good -replace 'met\|cat', 'timeout|cat')) 'no cat'
ExpectFail 'starts with 40' (Verdict ($good -replace 'now=40', 'now=0')) 'no energy'
ExpectFail 'fills by itself' (Verdict (Without (Without $good '20.00|rage*') '22.00|rage*')) 'it stays at 40'
ExpectFail 'strikes every second' (Verdict ($good -replace 'speed=100', 'speed=250')) 'a slow cat'
ExpectFail 'Another form takes' (Verdict (Without $good '27.10|buffs*')) 'the buff stays'
ExpectSetup 'in a form already' (Verdict ($good -replace '0.10\|powertype\|kind=0', '0.10|powertype|kind=3')) 'the form stays'
Expect 'PASS' (Verdict ((Without $good '0.10|powertype*') + '0.05|powertype|kind=1' + '2.60|powertype|kind=0')) 'a second run: he leaves the form first'

# --- 6.174 stances
$test = '6.174'
$sheet = { param([double] $t, [int] $low, [int] $high, [int] $crit) "$t|sheet|low=$low;high=$high;crit=$crit" }
$good = @('0.00|ready|Stances', '0.10|rage|now=0') + (& $sheet 0.1 700 900 1000) + '14.00|rage|now=10' + '17.00|rage|now=13' + '18.00|step|defensive' + '18.50|rage|now=10' + '18.60|met|defensive' + '18.60|step|sheet' + (& $sheet 19 630 810 1000) + '20.00|rage|now=11' + '21.00|rage|now=12' + '21.60|met|sheet' +
    '21.60|step|berserker' + '22.30|rage|now=10' + '22.40|met|berserker' + '22.40|step|end' + (& $sheet 23 700 900 1300) + '24.40|met|end' + '24.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Defensive Stance keeps' (Verdict ($good -replace '18.50\|rage\|now=10', '18.50|rage|now=14')) 'all rage kept'
ExpectFail 'Berserker Stance keeps' (Verdict (Without $good '22.30|rage*')) 'all rage kept the second time'
ExpectFail 'takes 10%' (Verdict ($good -replace 'low=630;high=810', 'low=700;high=900')) 'the same damage'
ExpectFail '3% critical' (Verdict ($good -replace 'crit=1300', 'crit=1000')) 'the same chance'
ExpectFail 'whole damage' (Verdict ($good -replace '23\|sheet\|low=700', '23|sheet|low=630')) 'the damage stays low'
ExpectSetup 'not more than 11' (Verdict ($good -replace 'now=13', 'now=9' -replace '14.00\|rage\|now=10', '14.00|rage|now=8')) 'too little rage'

# --- 6.186 the mount, 6.184 Stealth
$test = '6.184'
# One yard is 190.48 on this map; 7 yards a second in steps of 0.1 s.
$run = { param([double] $from, [int] $steps, [double] $yards, [double] $x) 0..$steps | ForEach-Object { [string]::Format([cultureinfo]::InvariantCulture, '{0}|position|x={1:0};y=500000', $from + $_ / 10, $x + $_ * $yards * 190.476) } }
$good = @('0.00|ready|Skulker', '0.10|buffs|names=', '0.10|combat|on=0', '14.00|step|walk') + (& $run 14.5 10 0.7 500000) + '16.50|met|walk' + '16.50|step|mount' + '17.00|cast|start;spell=Swift Palomino' + '20.00|buffs|names=Swift Palomino' + '20.00|met|mount' + '20.00|step|ride' + (& $run 20.5 6 1.4 500000) +
    '22.50|met|ride' + '22.50|step|down' + '23.00|buffs|names=' + '23.00|met|down' + '25.00|buffs|names=Stealth' + '25.10|step|sprint' + '26.00|buffs|names=Stealth/Sprint' + '26.00|met|sprint' + '26.00|step|hold' + '27.70|met|hold' +
    '35.00|log|SPELL_DAMAGE;spell=Sinister Strike;by=Skulker;to=Theramore Combat Dummy;amount=300;crit=0' + '35.10|buffs|names=Sprint' + '35.10|combat|on=1' + '36.70|step|refused' + '37.00|error|You are in combat' + '37.00|met|refused' + '41.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Palomino comes' (Verdict ($good[0..14] + '16.50|met|walk' + '16.50|step|mount' + '37.00|timeout|mount' + '37.00|done|hits=0')) 'no horse'
ExpectFail 'after 3 seconds' (Verdict ($good -replace '17.00\|cast', '19.60|cast')) 'at once'
ExpectFail 'twice as fast' (Verdict (@($good | Where-Object { $_ -notmatch '^2[01][^|]*\|position' }) + (& $run 20.5 6 0.7 500000))) 'no faster than on foot'
Expect 'PASS' (Verdict (@($good | Where-Object { $_ -notmatch '^1[45][^|]*\|position' }) + (& $run 14.5 10 0.475 500000))) 'calmly on foot'
ExpectFail 'dismount ends it' (Verdict ($good -replace 'met\|down', 'timeout|down')) 'still on the horse'
ExpectFail 'Sprint leaves Stealth' (Verdict ($good -replace 'names=Stealth/Sprint', 'names=Sprint')) 'visible by Sprint'
ExpectFail 'Sinister Strike ends it' (Verdict (Without $good '35.10|buffs*')) 'still hidden'
ExpectFail 'No mount in the fight' (Verdict ($good + '40.00|buffs|names=Swift Palomino')) 'a horse in the fight'
ExpectSetup 'could not reach' (Verdict ($good[0..3] + '55.00|setup|could not reach the dummy' + '55.00|done|hits=0')) 'too far away'

# --- 6.189 Divine Shield, 6.190 Forbearance
$test = '6.189'
$hit = 'by=Defias Rogue Wizard;to=Aegis;amount=60;crit=0'; $kept = 'by=Defias Rogue Wizard;to=Aegis;how=IMMUNE'
$good = '0.00|ready|Aegis', '0.10|buffs|names=', '0.10|debuffs|names=', "20.00|log|SPELL_DAMAGE;spell=Frostbolt;$hit", '22.00|buffs|names=Divine Shield', '22.00|debuffs|names=Forbearance', "24.00|log|SPELL_MISSED;spell=Frostbolt;$kept", '26.00|log|SPELL_HEAL;spell=Holy Light;by=Aegis;to=Aegis;amount=200;crit=0',
    "28.00|log|SPELL_MISSED;spell=Frostbolt;$kept", '32.00|buffs|names=', '32.00|step|refused', '33.00|error|You can''t do that yet', '33.00|met|refused', "35.00|log|SPELL_DAMAGE;spell=Frostbolt;$hit", '82.00|debuffs|names=', '83.00|buffs|names=Blessing of Protection',
    "85.00|log|SWING_MISSED;spell=Attack;$kept", '89.00|buffs|names=', '90.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Nothing hurts' (Verdict ($good + "27.00|log|SPELL_DAMAGE;spell=Frostbolt;$hit")) 'a Frostbolt gets through'
ExpectFail 'Holy Light heals' (Verdict ((Without $good '26.00|log*') + '31.00|timeout|heal')) 'no heal'
ExpectFail 'hurts again' (Verdict (Without $good '35.00|log*')) 'immune for ever'
ExpectFail 'lasts a minute' (Verdict ($good -replace '82.00\|debuffs', '62.00|debuffs')) 'a short Forbearance'
ExpectFail 'lasts a minute' (Verdict (Without $good '*Forbearance')) 'no Forbearance'
ExpectFail 'refuses Blessing' (Verdict ($good + '34.00|buffs|names=Blessing of Protection' + '40.00|buffs|names=')) 'a second shield at once'
ExpectFail 'After the minute' (Verdict ((Without (Without $good '83.00|buffs*') '85.00|log*') + '89.50|timeout|protect')) 'never again'
ExpectFail 'keeps off blows' (Verdict ($good + "86.00|log|SWING_DAMAGE;spell=Attack;$hit")) 'a blow gets through'
ExpectSetup 'did not attack' (Verdict ('0.00|ready|Aegis', '50.00|setup|the wizard did not attack', '50.00|done|hits=0')) 'not noticed'
ExpectSetup 'attacked too' (Verdict ($good + '40.00|log|SWING_DAMAGE;spell=Attack;by=Prowler;to=Aegis;amount=9;crit=0')) 'a wolf joins'

# --- 6.125 gems, 6.126 a meta gem, 6.128 the tooltip
$test = '6.125'
$sheet = { param([double] $t, [int] $strength, [int] $stamina, [int] $rating) "$t|sheet|strength=$strength;stamina=$stamina;rating=$rating" }
$tip = 'Gladiator''s Plate Helm/Meta Socket/Yellow Socket/Socket Bonus: +4 Resilience Rating/Gladiator''s Battlegear (5/5)'
$good = @('0.00|ready|Gladiator', '0.10|bag|i24027=2;i24048=1;i25896=1;i24033=3', "0.50|tip1|text=$tip", '0.10|step|before') + (& $sheet 0.5 288 400 50) + '14.00|met|before' + '20.00|bag|i24027=0;i24048=0;i25896=1;i24033=3' + (& $sheet 20.5 304 400 62) + '20.10|step|strong' + '22.60|met|strong' +
    (& $sheet 30 304 412 62) + '30.00|bag|i24027=0;i24048=0;i25896=0;i24033=2' + '30.10|step|one blue' + '32.60|met|one blue' + (& $sheet 40 304 454 62) + '40.10|step|end' + '42.60|met|end' + '42.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '16 strength' (Verdict ($good -replace 'strength=304', 'strength=296')) 'only one ruby counts'
ExpectFail '12 critical' (Verdict ($good -replace 'rating=62', 'rating=58')) 'no bonus of the sockets'
ExpectFail 'left the bags' (Verdict ($good -replace 'i24027=0', 'i24027=1')) 'a gem stays'
ExpectFail 'does nothing with one' (Verdict ($good -replace 'stamina=412', 'stamina=430')) 'the meta gem works too early'
ExpectFail 'with three' (Verdict ($good -replace 'stamina=454', 'stamina=436')) 'the meta gem never works'
ExpectFail 'tooltip names' (Verdict ($good -replace '\(5/5\)', '(4/5)')) 'the set is not whole'
ExpectSetup 'not all in the bags' (Verdict ($good -replace 'i24027=2', 'i24027=0')) 'second run on one world'

# --- Round 10. A step that was met, and one that ran out of time.
function Met([string] $name, [double] $from, [double] $to) { "$from|step|$name", "$to|met|$name" }
function Late([string] $name, [double] $from, [double] $to) { "$from|step|$name", "$to|timeout|$name" }

# --- 6.48 attack power and a hammer
$test = '6.48'
$good = @('0.00|ready|Bulwark', '0.50|sheet|attack=400;low=250;high=330', '0.50|hand|item=12784') + (Met 'armed' 0.1 14) + '14.50|hand|item=none' + '14.50|sheet|attack=390;low=57;high=59' + (Met 'bare' 14.1 17) +
    '17.50|hand|item=12784' + '17.50|sheet|attack=400;low=250;high=330' + (Met 'again' 17.1 20) + '20.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'far above 0' (Verdict ($good -replace 'attack=400', 'attack=0')) 'no attack power'
ExpectFail 'Less damage' (Verdict ($good -replace 'low=57;high=59', 'low=250;high=330')) 'the hammer counts for nothing'
ExpectFail 'The same damage' (Verdict ($good -replace '^17.50\|sheet.*', '17.50|sheet|attack=400;low=57;high=59')) 'the hammer does not come back'
ExpectSetup 'stayed in the hand' (Verdict (Without $good '14.50*')) 'the key did nothing'

# --- 6.91 rings with spell damage
$test = '6.91'
$good = @('0.00|ready|Spellpower', '0.50|sheet|fire=1033') + (Met 'both' 0.1 14) + '14.50|sheet|fire=33' + (Met 'one' 14.1 17) + '17.50|sheet|fire=1033' + (Met 'both again' 17.1 20) + (Met 'select' 20.1 21) + '21.00|step|blast' +
    '22.00|log|SPELL_DAMAGE;spell=Fire Blast;by=Spellpower;to=Theramore Combat Dummy;amount=1150;crit=0;school=4' + '22.00|met|blast' + (Met 'end' 22.1 24) + '24.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'amount=1150;crit=0', 'amount=1725;crit=1')) 'a critical one'
ExpectFail 'Bonus damage 1033' (Verdict ($good -replace 'fire=1033', 'fire=0')) 'the rings do not count'
ExpectFail 'Bonus damage 33: one' (Verdict (Without $good '14.50*')) 'the ring stays'
ExpectFail '1100 to 1230' (Verdict ($good -replace 'amount=1150', 'amount=710')) 'the bonus is not in the spell'
ExpectSetup 'did not hit' (Verdict (@($good -notlike '22.*' -notlike '24.*') + '40.00|setup|Fire Blast did not hit' + '40.10|done|hits=0')) 'out of range'

# --- 6.92 Crusader, 6.93 a stone
$test = '6.92'
$good = @('0.00|ready|Crusader', '0.50|tip16|text=Grand Marshal''s Longsword/Durability 90 / 90', '0.50|sheet|strength=150;low=300;high=400', '0.50|buffs|names=') + (Met 'plain' 0.1 14) + (Met 'enchant' 14.1 20) +
    '20.50|tip16|text=Grand Marshal''s Longsword/Crusader/Durability 90 / 90' + (Met 'enchanted' 20.1 22) + '26.00|sheet|strength=150;low=312;high=412' + (Met 'sharp' 22.1 28) + (Met 'select' 28.1 29) +
    '60.00|buffs|names=Holy Strength' + '60.40|sheet|strength=210;low=330;high=430' + (Met 'holy' 29.1 60.2) + '75.10|buffs|names=' + '75.30|sheet|strength=150;low=312;high=412' + (Met 'gone' 60.3 75.2) + (Met 'end' 75.3 77) + '77.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'says Crusader' (Verdict ($good -replace '/Crusader/', '/')) 'no line in the tooltip'
ExpectFail '12 damage' (Verdict ($good -replace 'low=312;high=412', 'low=300;high=400')) 'the stone does nothing'
ExpectFail '60 strength' (Verdict ($good -replace 'strength=210', 'strength=150')) 'an empty buff'
ExpectFail '60 strength' (Verdict ($good -replace 'strength=210', 'strength=250')) 'as strong as at level 60'
ExpectFail '15 seconds' (Verdict ($good -replace '^75.10', '66.00')) 'gone too early'
Expect 'PASS' (Verdict ($good -replace '^60.40', '60.00')) 'the sheet changes at the same moment, from round eleven'
ExpectFail '60 strength' (Verdict (Without $good '60.40*')) 'the sheet does not change'
ExpectSetup 'no Holy Strength' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 60 -and $_ -notlike '*met|holy' }) + '270.00|setup|no Holy Strength in four minutes' + '270.10|done|hits=0')) 'bad luck'

$test = '6.93'
$good = @('0.00|ready|Crusader', '0.10|previous|character=Crusader;minutes=2;enchanted=yes', '0.50|tip16|text=Grand Marshal''s Longsword/Crusader/Sharpened (Weapon Damage +12) (56 min)/Durability 90 / 90') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Crusader is still' (Verdict ($good -replace '/Crusader/', '/')) 'the enchant is lost'
ExpectFail 'still runs' (Verdict ($good -replace '/Sharpened[^/]*', '')) 'the stone is lost'
ExpectSetup 'run 6.92 first' (Verdict ($good -replace 'character=Crusader', 'character=Mending')) 'another login in between'
ExpectSetup '6.92 did not' (Verdict ($good -replace ';enchanted=yes', ';enchanted=nil' -replace '/Crusader/', '/')) 'nothing to keep, from round ten'

# --- 6.95 spell haste
$test = '6.95'
$good = @('0.00|ready|Spellhaste') + (Met 'select' 0.1 14) + '14.10|step|first' + '15.00|cast|start;spell=Fireball' + '15.00|bars|spell=Fireball;channel=0;ends=1820' + '18.20|cast|succeeded;spell=Fireball' + '18.20|bars|spell=none' + '18.20|met|first' +
    '18.30|step|second' + '20.00|cast|start;spell=Fireball' + '20.00|bars|spell=Fireball;channel=0;ends=2320' + '23.20|cast|succeeded;spell=Fireball' + '23.20|bars|spell=none' + '23.20|met|second' + '25.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'takes 3.2' (Verdict ($good -replace '^18.20', '18.50' -replace '^18.30', '18.60')) 'the server knows no haste'
ExpectFail 'bar says so' (Verdict ($good -replace 'ends=1820', 'ends=1850')) 'the bar is too long'
ExpectSetup 'no dummy' (Verdict @('0.00|ready|Spellhaste', '30.00|setup|no dummy in range', '30.10|done|hits=0')) 'too far'

# --- 6.96 a quiver
$test = '6.96'
$shots = { param([double] $every) 0..9 | ForEach-Object { "$([math]::Round(20 + $_ * $every, 2))|log|RANGE_DAMAGE;spell=Auto Shot;by=Longshot;to=Theramore Combat Dummy;amount=300;crit=0" } }
$frame = @('0.00|ready|Longshot', '0.50|sheet|ranged=252') + (Met 'select' 0.1 18) + (Met 'first' 18.1 20) + (Met 'shoot' 20.1 46) + '46.10|done|hits=0'
Expect 'PASS' (Verdict ($frame + (& $shots 2.6))) 'good record'
ExpectFail 'window says' (Verdict (($frame -replace 'ranged=252', 'ranged=290') + (& $shots 2.6))) 'the quiver does not count'
ExpectFail 'A shot every' (Verdict ($frame + (& $shots 2.9))) 'only the window changes'
ExpectSetup 'no Auto Shot' (Verdict @('0.00|ready|Longshot', '30.00|setup|no Auto Shot', '30.10|done|hits=0')) 'no shot'

# --- 6.97 defense
$test = '6.97'
$good = @('0.00|ready|Defender', '0.50|sheet|dodge=790;parry=740;block=1830;defense=410') + (Met 'dressed' 0.1 14) + '14.50|sheet|dodge=700;parry=655;block=1750;defense=390' + (Met 'less' 14.1 17) + '17.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '350 \+ 60' (Verdict ($good -replace 'defense=410', 'defense=350')) 'the rating does not count'
ExpectFail 'dodge is 7.9' (Verdict ($good -replace 'dodge=790', 'dodge=500')) 'no dodge from defense'
ExpectFail 'block is 18.3' (Verdict ($good -replace 'block=1830', 'block=500')) 'no block'
ExpectFail 'less defense' (Verdict (Without $good '14.50*')) 'nothing changes without the greaves'

# --- 6.113 trinkets with a chance
$test = '6.113'
$haste = { param($at) "$at|buffs|names=Haste"; "$($at + 0.5)|sheet|speed=200"; "$($at + 10)|buffs|names="; "$($at + 10.5)|sheet|speed=260" }
$frame = @('0.00|ready|Trinketeer', '0.50|sheet|speed=260', '0.50|buffs|names=') + (Met 'select' 0.1 14) + (Met 'first' 14.1 16) + (Met 'fight' 16.1 256) + '256.10|done|hits=0' + '40.00|log|SPELL_DAMAGE;spell=Romulo''s Poison;by=Trinketeer;to=Theramore Combat Dummy;amount=280;crit=0'
$good = $frame + (& $haste 50) + (& $haste 90)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Romulo' (Verdict (Without $good '*Romulo*')) 'the vial does nothing'
ExpectFail 'Haste comes' (Verdict $frame) 'the trophy does nothing'
ExpectFail 'Never twice' (Verdict ($frame + (& $haste 50) + (& $haste 62))) 'no pause'
ExpectFail 'for 10 seconds' (Verdict ($good -replace '^60\|buffs', '70|buffs')) 'too long'
ExpectFail 'strikes faster' (Verdict ($good -replace 'speed=200', 'speed=260')) 'an empty buff'
Expect 'INCONCLUSIVE' (Verdict ($frame + (& $haste 50))) 'only once: the pause was not seen'

# --- 6.122 a talent for daggers
$test = '6.122'
$good = @('0.00|ready|Weaponwise', '0.50|sheet|crit=400;expertise=8', '0.50|hand|item=28189') + (Met 'sword' 0.1 14) + '14.50|hand|item=25110' + '14.50|sheet|crit=870;expertise=0' + (Met 'dagger' 14.1 17) + '17.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'and 0 with' (Verdict ($good -replace 'expertise=0', 'expertise=8')) 'expertise for every weapon'
ExpectFail '4.7% critical' (Verdict ($good -replace 'crit=870', 'crit=400')) 'no critical strike'
ExpectSetup 'did not come' (Verdict ($good -replace 'item=25110', 'item=28189')) 'the sword stays'

# --- 6.123 and 6.124 Demonic Embrace
$test = '6.123'
$good = @('0.00|ready|Embraced', '0.50|sheet|health=4180;stamina=87', '0.50|own|health=4180') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '87 stamina' (Verdict ($good -replace 'stamina=87', 'stamina=76')) 'the talent does nothing'
ExpectFail '4180 health' (Verdict ($good -replace 'health=4180;', 'health=4070;')) 'no health for it'
ExpectFail 'All of it' (Verdict ($good -replace 'own\|health=4180', 'own|health=4070')) 'not healed up'
$test = '6.124'
$good = @('0.00|ready|Embraced', '0.05|previous|character=Embraced;minutes=1', '0.50|sheet|health=4180;stamina=87', '0.50|own|health=4180') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first moment' (Verdict (($good -replace 'own\|health=4180', 'own|health=4070') + '4.00|own|health=4180')) 'it comes a moment later'
ExpectSetup 'run 6.123 first' (Verdict ($good -replace 'character=Embraced', 'character=Gladiator')) 'another login in between'

# --- 6.127 four parts of a set
$test = '6.127'
$good = @('0.00|ready|Gladiator', '0.50|tip1|text=Gladiator''s Plate Helm/Gladiator''s Battlegear (5/5)', '0.50|cooldown3|tenths=0') + (Met 'stance' 0.1 14) + (Met 'rage' 14.1 16) + (Met 'select' 16.1 17) + '19.00|cooldown3|tenths=250' + (Met 'intercept' 17.1 19.1) + (Met 'end' 19.2 21.7) + '21.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '25 seconds' (Verdict ($good -replace 'tenths=250', 'tenths=300')) 'the set does nothing'
ExpectSetup 'less than four' (Verdict ($good -replace '\(5/5\)', '(3/5)')) 'not all worn'

# --- 6.132 a random suffix
$test = '6.132'
$good = @('0.00|ready|Prospector', '0.50|tip1|text=Helm of the Champion/+24 Strength/+37 Stamina/+24 Defense Rating', '0.50|sheet|strength=171;stamina=170') + (Met 'worn' 0.1 14) + '14.50|tip1|text=' + '14.50|sheet|strength=147;stamina=133' + (Met 'off' 14.1 17) + '17.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'tooltip says \+37' (Verdict ($good -replace '/\+37 Stamina', '')) 'a bonus is not named'
ExpectFail '24 strength less' (Verdict ($good -replace 'strength=171', 'strength=147')) 'named and not counted'
ExpectFail '37 stamina' (Verdict ($good -replace 'stamina=133', 'stamina=170')) 'stamina stays'

# --- 6.147 a pole and a lure
$test = '6.147'
$good = @('0.00|ready|Angler', '0.50|hand|item=6365', '0.50|skill|name=Fishing;rank=100;bonus=20') + (Met 'pole' 0.1 14) + '20.00|skill|name=Fishing;rank=100;bonus=45' + (Met 'lure' 14.1 22) + '22.50|hand|item=none' + '22.50|skill|name=Fishing;rank=100;bonus=0' + (Met 'bare' 22.1 25) +
    '25.10|step|refused' + '26.00|error|Must have a Fishing Pole equipped' + '26.00|met|refused' + (Met 'end' 26.1 28) + '28.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict $good 20 'CMSG_AUTOSTORE_BAG_ITEM') 'the client itself refuses Fishing, and a lure is an item'
ExpectFail 'pole gives 20' (Verdict ($good -replace 'bonus=20', 'bonus=0')) 'the pole does nothing'
ExpectFail 'With the lure 45' (Verdict ($good -replace 'bonus=45', 'bonus=20')) 'the lure does nothing'
ExpectFail 'No fishing' (Verdict ($good + '25.50|cast|start;spell=Fishing')) 'it fishes with bare hands'
ExpectSetup 'stayed in the hand' (Verdict ($good -replace 'item=none', 'item=6365')) 'the pole stays'

# --- 6.191 a fall
$test = '6.191'
$good = @('0.00|ready|Plummet', '0.50|sheet|health=3400', '0.50|own|health=3400', '0.50|position|x=100000;y=100000') + (Met 'load' 0.1 14) + '15.00|position|x=100000;y=102500' + '17.50|env|type=FALLING;amount=1710' + '17.60|own|health=1690' + '17.60|position|x=100000;y=106000' + (Met 'fall' 14.1 17.6) + (Met 'end' 17.7 20.2) + '20.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'half of the health' (Verdict ($good -replace 'amount=1710', 'amount=500')) 'too little'
ExpectFail 'health bar' (Verdict (Without $good '17.60|own*')) 'only in the log'
ExpectFail 'Once' (Verdict ($good + '18.50|env|type=FALLING;amount=300')) 'twice'
$none = @(Without (Without (Without $good '*env*') '17.60|own*') '*met|fall') + '26.00|timeout|fall' + '26.10|done|hits=0' | Where-Object { $_ -notlike '20.30*' -and $_ -notlike '*end' }
ExpectFail 'The fall hurts' (Verdict $none) 'no harm'
ExpectSetup 'over the edge' (Verdict ($none -replace 'y=106000', 'y=102600')) 'it did not run'

$test = '6.191-slow'
$good = @('0.00|ready|Drifter', '0.50|sheet|health=3400', '0.50|own|health=3400', '0.50|position|x=100000;y=100000', '14.00|buffs|names=Slow Fall') + (Met 'light' 0.1 14.1) + '17.60|position|x=100000;y=106000' + (Met 'float' 14.2 28.2) + '28.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No harm' (Verdict ($good + '24.00|env|type=FALLING;amount=1710' + '24.10|own|health=1690')) 'Slow Fall does not help'
ExpectSetup 'over the edge' (Verdict (Without $good '17.60*')) 'it did not run'
ExpectSetup 'gone on the way' (Verdict ($good + '18.00|buffs|names=')) 'the buff was lost'

# --- 6.192 lava
$test = '6.192'
$good = @('0.00|ready|Ember', '0.50|sheet|health=3400', '0.50|position|x=1;y=1', '14.00|buffs|names=Fire Ward') + (Met 'ward' 0.1 14.1) + '15.00|position|x=9;y=1' + '16.00|env|type=LAVA;amount=0;absorbed=607' + '18.00|env|type=LAVA;amount=90;absorbed=518' + '20.00|env|type=LAVA;amount=606' + '22.00|env|type=LAVA;amount=609' +
    (Met 'burn' 14.2 22) + (Met 'out' 22.1 31.1) + (Met 'dry' 31.2 36.2) + '36.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Fire Ward takes' (Verdict ($good -replace 'amount=0;absorbed=607', 'amount=607')) 'the ward does nothing'
ExpectFail 'Later about 600' (Verdict ($good -replace 'amount=609', 'amount=60')) 'too little'
ExpectFail 'Every 2 seconds' (Verdict ($good -replace '^18.00', '17.00' -replace '^20.00', '18.00' -replace '^22.00\|env', '19.00|env')) 'every second'
ExpectFail 'Lava burns' (Verdict (@(Without (Without $good '*env*') '*met|burn') + '34.20|timeout|burn')) 'cold lava'
Expect 'INCONCLUSIVE' (Verdict ($good + '33.00|env|type=LAVA;amount=606')) 'it did not come out'
ExpectSetup 'did not walk' (Verdict (@(Without (Without (Without $good '*env*') '*met|burn') '15.00*') + '34.20|timeout|burn')) 'no key arrived'

# --- 6.193 breath
$test = '6.193'
$good = @('0.00|ready|Diver', '0.50|sheet|health=5000', '1.00|timers|names=BREATH;seconds=60') + (Met 'dive' 0.1 1) + '61.00|timers|names=BREATH;seconds=0' + '61.00|env|type=DROWNING;amount=1030' + '63.00|env|type=DROWNING;amount=1015' + (Met 'drown' 1.1 63) + '70.00|timers|names=;seconds=0' + (Met 'up' 63.1 70) + (Met 'air' 70.1 73) + '73.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'The bar comes' (Verdict (@('0.00|ready|Diver', '0.50|sheet|health=5000') + (Late 'dive' 0.1 25) + '25.10|done|hits=0')) 'no bar'
ExpectFail 'empty in a minute' (Verdict ($good -replace '^1.00\|timers', '31.00|timers')) 'half a minute'
ExpectFail 'a fifth' (Verdict ($good -replace 'amount=1030', 'amount=100')) 'too little'
ExpectFail 'after 2 seconds' (Verdict ($good -replace '^63.00\|env', '62.00|env')) 'every second'
ExpectFail 'fills and goes' (Verdict (@(Without $good '*met|up') + '83.10|timeout|up')) 'the bar stays'
Expect 'INCONCLUSIVE' (Verdict (@(Without $good '*met|up') + '83.10|timeout|up' + '75.00|env|type=DROWNING;amount=1015')) 'the swimmer did not come up'

# --- 6.200 fear
$test = '6.200'
$walk = @('0.00|ready|Trembler', '0.50|control|on=1', '0.50|debuffs|names=', '0.50|enemy|health=100;dead=0') + (Met 'pull' 20 30) + '35.00|log|SWING_DAMAGE;spell=Attack;by=Trembler;to=Scorpid Terror;amount=50;crit=0'
$run = 0..6 | ForEach-Object { "$(40.5 + $_ * 0.5)|position|x=$($_ * 900);y=5" }
$good = $walk + '40.00|debuffs|names=Terrify' + '40.00|control|on=0' + (Met 'fear' 30.1 40.1) + $run + '44.00|debuffs|names=' + '44.00|control|on=1' + (Met 'free' 40.2 44.1) + '44.50|position|x=1;y=5' + '44.80|position|x=9;y=5' + (Met 'steer' 44.2 46.2) + (Met 'finish' 46.3 60) + '60.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'takes the control' (Verdict (@($walk) + '40.00|debuffs|names=Terrify' + '44.00|debuffs|names=' + (Late 'fear' 30.1 75.1) + '75.20|done|hits=0')) 'only an icon'
ExpectFail 'for 4 seconds' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 44 }) + '54.20|timeout|free' + '54.30|done|hits=0')) 'the control stays away'
ExpectFail 'runs around' (Verdict (Without $good '4[0-3]*position*')) 'it stands still'
ExpectFail 'not strike meanwhile' (Verdict ($good + '42.00|log|SWING_DAMAGE;spell=Attack;by=Trembler;to=Scorpid Terror;amount=50;crit=0')) 'a blow in fear'
ExpectFail 'keys work again' (Verdict (Without $good '44.*position*')) 'the keys do nothing afterwards'
Expect 'INCONCLUSIVE' (Verdict (Without $good '35.00|log*')) 'it never struck, so its rest proves nothing'
ExpectSetup 'did not frighten' (Verdict (@($walk) + (Late 'fear' 30.1 75.1) + '75.20|done|hits=0')) 'no Terrify'

# --- 6.201 Spell Reflection
$test = '6.201'
$good = @('0.00|ready|Mirror', '0.50|buffs|names=', '0.50|enemy|health=100;dead=0') + (Met 'rage' 20 30) + (Met 'cast' 30.1 33) + '33.50|buffs|names=Spell Reflection' + (Met 'mirror' 33.1 33.6) + '34.60|log|SPELL_MISSED;spell=Fireball;by=Bonechewer Evoker;to=Mirror;how=REFLECT' + '34.70|buffs|names=' + (Met 'back' 33.7 34.6) +
    '35.20|log|SPELL_DAMAGE;spell=Fireball;by=Mirror;to=Bonechewer Evoker;amount=400;crit=0;school=4' + '41.00|log|SPELL_DAMAGE;spell=Fireball;by=Bonechewer Evoker;to=Mirror;amount=380;crit=0;school=4' + (Met 'next' 34.7 41) + (Met 'finish' 41.1 60) + '60.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'is reflected' (Verdict ($good -replace 'SPELL_MISSED;spell=Fireball;by=Bonechewer Evoker;to=Mirror;how=REFLECT', 'SPELL_DAMAGE;spell=Fireball;by=Bonechewer Evoker;to=Mirror;amount=380;crit=0')) 'it hits the warrior'
ExpectFail 'hits the Evoker' (Verdict (Without $good '35.20*')) 'the bolt disappears'
ExpectFail 'is used up' (Verdict ($good -replace '^34.70', '38.50')) 'it reflects everything'
ExpectSetup 'over before the Fireball' (Verdict ($good -replace '^34.70', '38.55' -replace '^34.60\|log', '40.00|log' -replace '^35.20', '40.50')) 'too early'
ExpectSetup 'missed' (Verdict ($good -replace 'how=REFLECT', 'how=RESIST')) 'the bolt was resisted'
$real = (Without $good '34.60*') -replace '^35.20\|log\|SPELL_DAMAGE;spell=Fireball;by=Mirror', '34.65|log|SPELL_DAMAGE;spell=Fireball;by=Bonechewer Evoker'
Expect 'PASS' (Verdict $real) 'as the client writes it, from round eleven'
ExpectFail 'is used up' (Verdict ($real -replace '^34.70', '38.50')) 'it stays after the reflection'
ExpectFail 'is reflected' (Verdict (Without $real '34.65*')) 'it is gone and nothing came back'

# --- 6.195 fire resistance
$test = '6.195'
$bolts = { param($at, $spell, $amount, $resisted) 0..5 | ForEach-Object { "$($at + $_ * 3)|log|SPELL_DAMAGE;spell=$spell;by=Kindler;to=Heckling Fel Sprite;amount=$amount;crit=0$(if ($resisted -and $_ -lt 4) { ";resisted=$resisted" });school=4" } }
$frame = @('0.00|ready|Kindler') + (Met 'select' 0.1 14) + (Met 'fire' 14.1 56.1) + (Met 'frost' 56.2 78.2) + '80.00|done|hits=0'
Expect 'PASS' (Verdict ($frame + (& $bolts 16 'Fireball' 480 120) + (& $bolts 58 'Frostbolt' 600 0))) 'good record'
Expect 'PASS' (Verdict ($frame + (& $bolts 16 'Fireball' 432 287) + (& $bolts 58 'Frostbolt' 600 0))) 'two fifths, from round ten'
ExpectFail 'Most Fireballs' (Verdict ($frame + (& $bolts 16 'Fireball' 600 0) + (& $bolts 58 'Frostbolt' 600 0))) 'no resistance'
ExpectFail 'In fifths' (Verdict ($frame + (& $bolts 16 'Fireball' 450 150) + (& $bolts 58 'Frostbolt' 600 0))) 'an odd part'
ExpectFail 'No Frostbolt' (Verdict ($frame + (& $bolts 16 'Fireball' 480 120) + (& $bolts 58 'Frostbolt' 480 120))) 'the wrong school'
ExpectSetup 'only 0 Frostbolts' (Verdict ($frame + (& $bolts 16 'Fireball' 480 120))) 'nothing left to hit'

# D-42: the shield of a sprite caught up on all it missed while nobody was near.
$frame = @('0.00|ready|Kindler') + (Met 'select' 0.1 14) + (Met 'frost' 14.1 28) + (Met 'fire' 28.1 60) + '80.00|done|hits=0'
$both = @(& $bolts 30 'Fireball' 480 120) + @(& $bolts 15 'Frostbolt' 600 0)
$shield = { param($step, $count) 0..($count - 1) | ForEach-Object { $at = (32 + $_ * $step).ToString([cultureinfo]::InvariantCulture); "$at|log|SPELL_MISSED;spell=Fire Shield;by=Heckling Fel Sprite;to=Kindler;how=RESIST" } }
Expect 'PASS' (Verdict ($frame + $both + (& $shield 3 6))) 'a shield every 3 seconds'
Expect 'PASS' (Verdict ($frame + $both + (& $shield 1 12))) 'three sprites'
ExpectFail 'Fire Shield' (Verdict ($frame + $both + (& $shield 0.05 100))) 'a shield every tick, from round ten'

# --- 6.196 a much higher enemy, 6.197 blows of frost
$test = '6.196'
$try = { param($hits, $misses) $at = 18; foreach ($i in 1..($hits + $misses)) { if ($i -le $hits) { "$at|log|SPELL_DAMAGE;spell=Scorch;by=Stoker;to=Lesser Water Elemental;amount=200;crit=0;school=4" } else { "$at|log|SPELL_MISSED;spell=Scorch;by=Stoker;to=Lesser Water Elemental;how=RESIST" }; $at += 3 } }
$frame = @('0.00|ready|Stoker') + (Met 'ward' 0.1 14) + (Met 'select' 14.1 15) + (Met 'burn' 15.1 49.1) + '49.20|done|hits=0'
$blows = '25.00|log|SWING_MISSED;spell=Attack;by=Lesser Water Elemental;to=Stoker;how=ABSORB', '27.00|log|SWING_DAMAGE;spell=Attack;by=Lesser Water Elemental;to=Stoker;amount=60;crit=0;school=16'
Expect 'PASS' (Verdict ($frame + (& $try 4 4) + $blows)) 'good record'
ExpectFail 'part of the spells' (Verdict ($frame + (& $try 8 0) + $blows)) 'nothing is resisted'
ExpectFail 'elemental attacks' (Verdict ($frame + (& $try 4 4))) 'it stands there'
ExpectFail 'Frost Ward takes' (Verdict ($frame + (& $try 4 4) + $blows[1])) 'the ward does nothing'
ExpectFail 'blows are frost' (Verdict ($frame + (& $try 4 4) + $blows[0] + ($blows[1] -replace ';school=16', ''))) 'ordinary blows'
Expect 'INCONCLUSIVE' (Verdict ($frame + (& $try 6 0) + $blows)) 'six in a row can be luck'
ExpectSetup 'only 3' (Verdict ($frame + (& $try 2 1) + $blows)) 'too few'

# --- 6.198 agility and armor
$test = '6.198'
$good = @('0.00|ready|Shifter', '0.50|sheet|armor=5000') + (Met 'no form' 0.1 1) + (Met 'plain' 1.1 17) + '18.00|sheet|armor=5368' + (Met 'mark' 17.1 18) + (Met 'with' 18.1 20.6) + '21.00|sheet|armor=5000' + (Met 'off' 20.7 21) + (Met 'without' 21.1 23.6) + '23.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '368 armor' (Verdict ($good -replace 'armor=5368', 'armor=5340')) 'agility without armor'
ExpectFail 'as before' (Verdict ($good -replace '^21.00\|sheet\|armor=5000', '21.00|sheet|armor=5028')) 'some stays'

# --- 6.202 Leader of the Pack
$test = '6.202'
$icon = '|buffs|names=Leader of the Pack'
$good = @('0.00|ready|Shifter', '0.50|buffs|names=') + (Met 'no form' 0.1 1) + "14.00$icon" + (Met 'bear' 1.1 14) + (Met 'as bear' 14.1 17.1) + '17.50|buffs|names=' + "18.00$icon/Track" + (Met 'cat' 17.2 18) + (Met 'as cat' 18.1 21.1) + "22.00$icon" + (Met 'bear again' 21.2 22) + (Met 'as bear again' 22.1 25.1) + '26.00|buffs|names=' + (Met 'tauren' 25.2 26) + (Met 'end' 26.1 28.1) + '28.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'as cat' (Verdict (Without $good '18.00|buffs*')) 'D-40, the icon is gone'
ExpectFail 'It is gone: end' (Verdict (Without $good '26.00|buffs*')) 'it stays without a form'

# --- 6.172 Travel Form, 6.173 a login as a cat
$test = '6.172'
$stretch = { param([double] $at, [double] $speed) 0..10 | ForEach-Object { "$($at + $_ / 10)|position|x=$([math]::Round(500000 + $_ * $speed * 100000 / 5250));y=500000" } }
$frame = @('0.00|ready|Shifter', '0.50|powertype|kind=0') + (Met 'no form' 0.1 1) + (Met 'load' 1.1 15) + (Met 'walk' 15.1 17.6) + (Met 'travel' 17.7 19) + (Met 'run' 19.1 21.6) + (Met 'self' 21.7 23) + (Met 'walk again' 23.1 25.6) + '26.00|powertype|kind=3' + (Met 'cat' 25.7 26) + '28.00|done|hits=0'
$good = $frame + (& $stretch 15.5 7) + (& $stretch 19.5 9.8) + (& $stretch 23.5 7)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '40% faster' (Verdict ($frame + (& $stretch 15.5 7) + (& $stretch 19.5 7) + (& $stretch 23.5 7))) 'not faster'
ExpectFail 'own speed' (Verdict ($frame + (& $stretch 15.5 7) + (& $stretch 19.5 9.8) + (& $stretch 23.5 9.8))) 'it stays fast'
Expect 'PASS' (Verdict ($frame + (& $stretch 15.5 4.75) + (& $stretch 19.5 9.8) + (& $stretch 23.5 4.75))) 'calmly on foot'
ExpectFail '40% faster' (Verdict ($frame + (& $stretch 15.5 4.75) + (& $stretch 19.5 6.65) + (& $stretch 23.5 4.75))) 'the bonus counts from the calm pace'
$test = '6.173'
$good = @('0.00|ready|Shifter', '0.05|previous|character=Shifter;minutes=1', '0.50|powertype|kind=3', '0.50|sheet|speed=100', '0.50|rage|now=100') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'energy bar' (Verdict ($good -replace 'kind=3', 'kind=0')) 'a tauren again'
ExpectFail 'every second' (Verdict ($good -replace 'speed=100', 'speed=360')) 'a cat with the speed of a staff'
ExpectSetup 'run 6.172 first' (Verdict ($good -replace 'character=Shifter', 'character=Angler')) 'another login in between'

# --- 6.40 a general who answers
$test = '6.40'
$good = @('0.00|ready|Salute') + (Met 'select' 0.1 14) + (Met 'salute' 14.1 16.1) + '17.00|said|by=General Marcus Jonathan;text=Greetings citizen!' + (Met 'wave' 16.2 17) + (Met 'end' 17.1 19) + '19.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'answers the wave' (Verdict (@(Without (Without $good '*said*') '*met|wave') + '24.20|timeout|wave')) 'not a word'
ExpectFail 'nothing to a salute' (Verdict ($good + '15.00|said|by=General Marcus Jonathan;text=Greetings citizen!')) 'the wrong answer'

# --- 4.4 and 4.5 the threat list
$test = '4.4'
$list = { param($at) "$at|chat|Threat on Theramore Combat Dummy:"; "$at|chat|1. Heroics 900 (100%) - has aggro"; "$at|chat|2. You 300 (33%)" }
$frame = @('0.00|ready|Commander') + (Met 'summon' 0.1 14) + (Met 'ally' 14.1 25) + (Met 'list' 25.1 26.1) + (Met 'read' 26.2 28) + (Met 'companion' 28.1 29) + (Met 'list again' 29.1 30.1) + (Met 'end' 30.2 32) + '32.10|done|hits=0'
$good = $frame + (& $list 26) + (& $list 30)
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($frame + '26|chat|Threat on Theramore Combat Dummy:\n1. You 900 (100%) - has aggro\n2. Heroics 300 (33%)' + (& $list 30))) 'one message of three lines'
ExpectFail '4.4 You and the companion' (Verdict (Without $good '26|chat|2*')) 'the player is missing'
ExpectFail '4.4 One has the aggro' (Verdict ($frame + ((& $list 26) -replace ' - has aggro') + (& $list 30))) 'nobody has it'
ExpectFail '4.5 It is about the dummy' (Verdict ($frame + (& $list 26) + ((& $list 30) -replace 'on Theramore Combat Dummy', 'on Heroics'))) 'the list of the companion'
ExpectFail '4.5 The list comes' (Verdict (@(Without $frame '*met|list again') + '37.10|timeout|list again' + (& $list 26))) 'no answer with the companion selected'

# --- 6.43 a call for help
$test = '6.43'
$good = @('0.00|ready|Shrill', '0.50|enemy|health=100;dead=0') + (Met 'fight' 20 30) + '30.00|foe|n=1;guid=A' + '45.00|enemy|health=28;dead=0' + (Met 'low' 30.1 45) + '49.00|foe|n=2;guid=B' + (Met 'help' 45.1 49) + (Met 'finish' 49.1 70) + '70.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'second Screecher' (Verdict (@(Without (Without $good '49.00|foe*') '*met|help') + '60.10|timeout|help')) 'nobody comes'
ExpectSetup 'joined before' (Verdict ($good -replace '^49.00\|foe', '35.00|foe')) 'two from the start'

# --- 6.150 an enemy that comes
$test = '6.150'
$good = @('0.00|ready|Rare', '0.50|enemy|health=100;dead=0', '14.00|combat|on=1') + (Met 'select' 0.1 14) + '16.00|log|RANGE_DAMAGE;spell=Auto Shot;by=Rare;to=Blackmoss the Fetid;amount=20;crit=0' + '16.10|enemy|health=95;dead=0' + (Met 'shot' 14.1 16) + '21.00|log|SWING_DAMAGE;spell=Attack;by=Blackmoss the Fetid;to=Rare;amount=20;crit=0' + (Met 'comes' 16.1 21) + '21.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'reaches the hunter' (Verdict (@($good -notlike '21.*') + '41.10|timeout|comes' + '41.20|done|hits=0')) 'he hangs behind the root'
ExpectFail 'does not heal' (Verdict ($good + '19.00|enemy|health=100;dead=0')) 'he heals'
ExpectFail 'fight goes on' (Verdict ($good + '19.00|combat|on=0')) 'he gives up on the way'
ExpectSetup 'attacked too' (Verdict ($good + '18.00|log|SWING_DAMAGE;spell=Attack;by=Elder Timberling;to=Rare;amount=20;crit=0')) 'a second enemy'

# --- 6.185 food
$test = '6.185'
$good = @('0.00|ready|Skulker', '0.50|bag|i27854=5', '0.50|buffs|names=', '0.50|position|x=1;y=1', '14.00|buffs|names=Food', '14.10|bag|i27854=4') + (Met 'eat' 0.1 14) + (Met 'sit' 14.1 18.1) + '18.50|position|x=9;y=1' + '18.70|buffs|names=' + (Met 'up' 18.2 18.8) + (Met 'end' 18.9 21) + '21.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives the buff' (Verdict (@('0.00|ready|Skulker', '0.50|bag|i27854=5', '0.50|buffs|names=') + (Late 'eat' 0.1 35) + '35.10|done|hits=0')) 'nothing happens'
ExpectFail 'while the rogue sits' (Verdict ($good + '15.00|buffs|names=')) 'gone at once'
ExpectFail 'first step' (Verdict (@(Without (Without $good '18.70*') '*met|up') + '24.20|timeout|up')) 'eating on the run'
ExpectFail 'One piece' (Verdict ($good -replace 'i27854=4', 'i27854=5')) 'free food'

$test = '2.11'
$good = '0.00|ready|Knocked', '1.00|done|hits=0'
# --- Lua errors of the client are reported beside the verdict.
$got = Verdict ($good + '3.00|lua|Interface/FrameXML/UIParent.lua:1571: attempt to index a nil value')
if (@($got.LuaErrors) -notmatch '1571') { throw 'Lua error not reported' }
if ($got.Setup -match 'the add-on broke') { throw 'an error of the client itself takes the verdict away' }

# --- 9.3 Herod and his trainees
$test = '9.3'
$foes = 1..20 | ForEach-Object { "$(98 + $_)|foe|n=$_;guid=G$_" }
$good = @('0.00|ready|Challenger') + (Met 'select' 0.1 14) + (Met 'pull' 14.1 16) + '16.00|log|SWING_DAMAGE;spell=Attack;by=Challenger;to=Herod;amount=90;crit=0' + '16.05|said|by=Herod;text=Ah - I''ve been waiting for a real challenge!' +
    '24.00|log|SPELL_DAMAGE;spell=Cleave;by=Herod;to=Challenger;amount=200;crit=0' + '31.10|said|by=Herod;text=Blades of light!' + '32.00|log|SPELL_DAMAGE;spell=Whirlwind;by=Herod;to=Challenger;amount=150;crit=0' + (Met 'whirl' 16.1 31.2) +
    '52.00|said|by=Herod;text=Blades of light!' + '70.00|enemy|health=29;dead=0' + '70.10|emote|by=Herod;text=%s becomes enraged!' + '70.10|said|by=Herod;text=Light, give me strength!' + (Met 'enraged' 31.3 70.2) +
    '90.00|enemy|health=2;dead=0' + '92.00|death|Herod' + '92.10|said|by=Scarlet Trainee;text=The master has fallen!  Avenge him, my brethren!' + (Met 'kill' 70.3 92.1) + $foes + (Met 'trainees' 92.2 118.1) + '118.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'waited for a real challenge' (Verdict (Without $good '*real challenge!')) 'no call'
ExpectFail 'Cleave' (Verdict ($good -replace '^24.00', '18.00')) 'Cleave too early'
ExpectFail 'after 15 seconds' (Verdict ($good -replace '^31.10', '20.00')) 'Whirlwind too early'
ExpectFail 'again after' (Verdict ($good -replace '^52.00', '38.00')) 'Whirlwind too soon after the other'
ExpectFail 'enraged below 30%' (Verdict ($good -replace 'health=29', 'health=45')) 'enraged too early'
ExpectFail 'enraged below 30%' (Verdict (Without $good '*give me strength!')) 'never enraged'
ExpectFail 'only once' (Verdict ($good + '80.00|said|by=Herod;text=Light, give me strength!')) 'enraged twice'
ExpectFail 'a line says so' (Verdict (Without $good '*|emote|*')) 'no line'
ExpectFail 'calls the others' (Verdict (Without $good '*Avenge him*')) 'no trainee speaks'
ExpectFail 'Twenty trainees' (Verdict ((Without (Without $good '*n=20;*') '118.*') + (Late 'trainees' 92.2 162.2) + '162.30|done|hits=0')) 'nineteen'
ExpectFail 'Nobody before' (Verdict ($good -replace '^99\|foe', '80|foe')) 'a trainee in the fight'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*Whirlwind*')) 'every blow of the Whirlwind missed'
ExpectSetup 'no Herod' (Verdict ('0.00|ready|Challenger', '30.00|setup|no Herod with full health', '30.00|done|hits=0')) 'not there'

# --- 9.5 Arcanist Doan
$test = '9.5'
$good = @('0.00|ready|Bookworm', '0.10|debuffs|names=') + (Met 'summon' 0.1 14) + (Met 'select' 14.1 15) + '18.00|enemy|health=100;dead=0' + '18.00|log|SWING_DAMAGE;spell=Attack;by=Bookworm;to=Arcanist Doan;amount=90;crit=0' +
    '18.05|said|by=Arcanist Doan;text=You will not defile these mysteries!' + (Met 'pull' 15.1 18.1) + '26.00|log|SPELL_AURA_APPLIED;spell=Silence;by=nil;to=Bookworm' + '26.00|debuffs|names=Silence' + (Met 'silence' 18.2 26.1) +
    '30.00|ally|SWING_DAMAGE;spell=Attack;by=Arcanist Doan;to=Postulant;amount=90;crit=0' + '33.50|log|SPELL_AURA_APPLIED;spell=Polymorph;by=nil;to=Bookworm' + '33.50|debuffs|names=Polymorph/Silence' + '36.00|debuffs|names=Polymorph' + '41.50|debuffs|names=' + (Met 'sheep' 26.2 33.6) +
    '70.00|enemy|health=49;dead=0' + '71.10|enemycast|spell=Detonation;bar=1' + '71.10|said|by=Arcanist Doan;text=Burn in righteous fire!' + (Met 'fire' 33.7 71.2) +
    '76.10|log|SPELL_DAMAGE;spell=Detonation;by=Arcanist Doan;to=Bookworm;amount=450;crit=0' + (Met 'bang' 71.3 76.2) + '78.00|ally|SWING_DAMAGE;spell=Attack;by=Arcanist Doan;to=Postulant;amount=90;crit=0' + '110.00|death|Arcanist Doan' + (Met 'finish' 76.3 110.1) + '110.20|done|hits=0'
# The client does not say who an aura is from (run 20261228-120823).
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (($good -replace '^26.00\|log.*', '26.00|log|SPELL_MISSED;spell=Silence;by=Arcanist Doan;to=Bookworm;how=RESIST' -replace '^26.00\|debuffs.*', '26.00|debuffs|names=' -replace '/Silence', '') + '44.00|log|SPELL_AURA_APPLIED;spell=Silence;by=nil;to=Bookworm' + '44.00|debuffs|names=Silence' + '54.00|debuffs|names=')) 'the first Silence is resisted'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^33.50\|log.*', '33.50|log|SPELL_MISSED;spell=Polymorph;by=Arcanist Doan;to=Bookworm;how=RESIST' -replace 'names=Polymorph/Silence', 'names=Silence' -replace 'names=Polymorph', 'names=')) 'Polymorph is resisted'
ExpectFail 'defile these mysteries' (Verdict (Without $good '*mysteries!')) 'no call'
ExpectFail 'Silence after' (Verdict ($good -replace '^26.00', '20.00')) 'Silence too early'
ExpectFail 'Silence after' (Verdict (Without (Without $good '26.00|*') '*Silence')) 'no Silence'
ExpectFail 'Silence holds' (Verdict ($good -replace '^26.00\|debuffs.*', '26.00|debuffs|names=' -replace '/Silence', '')) 'Silence does nothing'
ExpectFail 'Polymorph on' (Verdict (Without ($good -replace 'names=Polymorph/Silence', 'names=Silence' -replace 'names=Polymorph', 'names=') '*spell=Polymorph*')) 'no Polymorph'
ExpectFail 'below 50%' (Verdict ($good -replace 'health=49', 'health=62')) 'too early'
ExpectFail 'below 50%' (Verdict ((Without (Without (Without $good '7?.*') '1??.*') '*fire*') + '80.00|enemy|health=30;dead=0' + '110.00|done|hits=0')) 'he never does it'
ExpectFail 'goes off after 5 seconds' (Verdict ($good -replace '^76.10', '72.50')) 'at once'
ExpectFail 'goes off after 5 seconds' (Verdict (Without $good '76.10*')) 'no Detonation'
ExpectFail 'nothing else' (Verdict ($good + '73.00|ally|SWING_DAMAGE;spell=Attack;by=Arcanist Doan;to=Postulant;amount=90;crit=0')) 'he strikes in his bubble'
ExpectFail 'does it once' (Verdict ($good + '95.00|said|by=Arcanist Doan;text=Burn in righteous fire!')) 'twice'
ExpectSetup 'no Doan' (Verdict ('0.00|ready|Bookworm', '30.00|setup|no Doan with full health', '30.00|done|hits=0')) 'not there'

# --- 9.7 Mograine and Whitemane with three companions
$test = '9.7'
$he = 'Scarlet Commander Mograine'; $she = 'High Inquisitor Whitemane'
$good = @('0.00|ready|Penitent', '0.10|debuffs|names=', '0.10|control|on=1', '0.10|combat|on=0') + (Met 'four' 0.1 6.1) + (Met 'roles' 6.2 8) + (Met 'fury' 8.1 11) + (Met 'select' 11.1 15) + '18.00|combat|on=1' + "18.00|ally|SWING_DAMAGE;spell=Attack;by=Verger;to=$he;amount=300;crit=0" + "20.50|log|SWING_DAMAGE;spell=Attack;by=Penitent;to=$he;amount=100;crit=0" +
    "18.10|said|by=$he;text=Infidels! They must be purified!" + (Met 'pull' 15.1 18.1) + (Met 'hold' 18.2 19.2) + (Met 'blow' 19.3 20.6) + '22.00|log|SWING_DAMAGE;spell=Attack;by=Scarlet Monk;to=Penitent;amount=20;crit=0' + '22.10|log|SWING_DAMAGE;spell=Attack;by=Scarlet Abbot;to=Penitent;amount=20;crit=0' + '23.00|log|SPELL_DAMAGE;spell=Fireball;by=Scarlet Wizard;to=Penitent;amount=50;crit=0' +
    "27.00|log|SPELL_DAMAGE;spell=Crusader Strike;by=$he;to=Penitent;amount=200;crit=0" + '28.50|debuffs|names=Hammer of Justice' + '33.50|debuffs|names=' + (Met 'hammer' 20.7 42.7) + "50.00|said|by=$she;text=Mograine has fallen? You shall pay for this treachery!" + (Met 'fall' 42.8 50.1) +
    '55.00|enemy|health=100;dead=0' + "56.00|log|SPELL_DAMAGE;spell=Holy Smite;by=$she;to=Penitent;amount=200;crit=0;school=2" + (Met 'smite' 50.2 56.1) + '71.00|enemy|health=46;dead=0' + '71.10|debuffs|names=Deep Sleep' +
    '75.00|enemycast|spell=Scarlet Resurrection;bar=1' + "76.90|said|by=$she;text=Arise, my champion!" + (Met 'arise' 56.2 77) + "80.10|said|by=$he;text=At your side, milady!" + (Met 'risen' 77.1 80.2) + '80.50|target|health=100' + (Met 'whole' 80.3 80.6) + '81.10|debuffs|names=' +
    "82.00|heal|spell=Lay on Hands;to=$she;amount=4000" + "84.00|log|SWING_DAMAGE;spell=Attack;by=$he;to=Penitent;amount=90;crit=0" + "85.00|log|SPELL_DAMAGE;spell=Holy Smite;by=$she;to=Penitent;amount=200;crit=0;school=2" +
    '100.00|debuffs|names=Dominate Mind' + '100.10|control|on=0' + (Met 'mind' 80.7 100.1) + (Met 'taken' 100.2 100.3) + '110.00|debuffs|names=' + '110.10|control|on=1' + (Met 'free' 100.4 110.2) + "113.00|log|SWING_DAMAGE;spell=Attack;by=Penitent;to=$she;amount=150;crit=0" +
    "125.00|death|$she" + (Met 'her end' 110.3 125.1) + "140.00|death|$he" + (Met 'his end' 125.2 140.1) + (Met 'stay' 140.2 150.3) + '150.40|done|hits=0'
$inside = 'chase step=9 at=1 me=1158.0/1400.0 who=f1=High Inquisitor Whitemane/1163.1/1398.9/0.0'
function Chapel([string[]] $lines, [string] $packets = $inside) { Verdict $lines 20 $packets }
Expect 'PASS' (Chapel $good) 'good record'
ExpectFail 'through her door' (Chapel $good ($inside -replace '1163.1', '1190.0')) 'she stays in her room'
Expect 'INCONCLUSIVE' (Chapel $good 'CMSG_CAST_SPELL') 'the world never told where she was'
Expect 'INCONCLUSIVE' (Chapel ($good -replace '^18.00\|ally', '21.00|ally')) 'the paladin strikes first'
$tank = (Without $good '*names=Hammer of Justice') -replace 'log\|(SPELL_DAMAGE;spell=Crusader Strike;by=.*);to=Penitent', 'ally|$1;to=Verger'
Expect 'INCONCLUSIVE' (Chapel ($tank + "28.50|ally|SPELL_MISSED;spell=Hammer of Justice;by=$he;to=Verger")) 'the warrior keeps him: no time for the hammer'
ExpectFail 'Hammer of Justice' (Chapel $tank) 'no hammer on anybody (D-85)'
ExpectFail 'must be purified' (Chapel (Without $good '*purified!')) 'no call'
ExpectFail 'chapel join him' (Chapel (Without (Without $good '*by=Scarlet Monk*') '*by=Scarlet Abbot*')) 'only one comes'
ExpectFail 'Crusader Strike' (Chapel (Without $good '*Crusader Strike*')) 'never'
ExpectFail 'Hammer of Justice' (Chapel ($good -replace '^33.50', '38.00')) 'too long'
ExpectFail 'nobody strikes him' (Chapel ($good + "60.00|log|SWING_DAMAGE;spell=Attack;by=Penitent;to=$he;amount=300;crit=0")) 'the player strikes the fallen man'
ExpectFail 'the fight goes on' (Chapel ($good + '51.00|combat|on=0')) 'out of combat'
ExpectFail 'below half her health' (Chapel ($good -replace 'health=46', 'health=70')) 'too early'
ExpectFail 'brings him back' (Chapel ((@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 72 }) -replace 'health=46', 'health=20') + '110.00|done|hits=0')) 'he stays down'
ExpectFail 'falls asleep' (Chapel ($good -replace 'names=Deep Sleep', 'names=')) 'nobody sleeps'
ExpectFail 'At your side' (Chapel (Without $good '*milady!')) 'he says nothing'
ExpectFail 'selected again' (Chapel ($good -replace '80.50\|target\|health=100', '80.50|target|health=10')) 'hardly any health'
ExpectFail 'both fight on' (Chapel (Without $good '85.00*')) 'she does nothing any more'
# Run 20261230-183041: she fought the warrior for a minute and a half, and never the player.
Expect 'PASS' (Chapel ((Without $good '85.00*') + "85.00|ally|SWING_DAMAGE;spell=Attack;by=$she;to=Verger;amount=34;crit=0")) 'she fights the warrior'
ExpectFail 'takes the player over' (Chapel (Without ((Without ($good -replace 'names=Dominate Mind', 'names=') '1*|control|*') -replace '^125', '165' -replace '^140', '180' -replace '^150', '190') '*mind')) 'no Dominate Mind'
ExpectFail 'keys do nothing' (Chapel (Without (Without $good '100.10*') '110.10*')) 'the player keeps the control'
ExpectFail 'control back' (Chapel ((Without $good '110.10*') -replace '^150.40', '150.50')) 'never free'
Expect 'INCONCLUSIVE' (Chapel (Without $good '*Lay on Hands*')) 'no Lay on Hands in the combat log'
# Run 20261231-170748 (D-110): after the second time the paladin only stood there. One charm later says as much as one long wait.
$idle = Without $good '113.00*'
Expect 'PASS' (Chapel $idle) 'taken once, before the paladin struck: that says nothing of D-110'
$twice = @($good -replace '^125', '165' -replace '^140', '180' -replace '^150', '190') + '114.00|debuffs|names=Dominate Mind' + '118.00|debuffs|names='
ExpectFail 'strikes again' (Chapel $twice) 'taken while striking, and 47 seconds without a blow'
Expect 'PASS' (Chapel ($twice + "121.00|log|SWING_MISSED;spell=Attack;by=Penitent;to=$she;how=DODGE")) 'taken while striking, and strikes on'
Expect 'INCONCLUSIVE' (Chapel ($good + '114.00|debuffs|names=Dominate Mind' + '118.00|debuffs|names=')) 'seven seconds are too short to tell'
ExpectSetup 'did not fall' (Chapel ('0.00|ready|Penitent', '120.00|setup|Mograine did not fall', '120.00|done|hits=0')) 'he lives on'
ExpectFail 'dies once' (Chapel ($good + "147.00|death|$he")) 'he dies twice'
ExpectFail 'second scene' (Chapel ($good + "141.00|said|by=$she;text=Mograine has fallen? You shall pay for this treachery!")) 'she begins again'
ExpectFail 'neither of them fights on' (Chapel ($good + "145.00|log|SWING_DAMAGE;spell=Attack;by=$she;to=Penitent;amount=90;crit=0")) 'a blow of a dead woman'
Expect 'INCONCLUSIVE' (Chapel ((Without (Without $good '14?.*') '15*') + '215.00|setup|Mograine lived on' + '215.00|done|hits=0')) 'he lives on to the end'

# --- 9.13 The Corrupted Ashbringer
$test = '9.13'
$words = "96.00|said|by=$he;text=I had no idea what my father's blade could do. text", '113.00|said|by=Highlord Mograine;text=Renault...', "116.00|said|by=$he;text=Father... But... How?", '121.00|said|by=Highlord Mograine;text=Did you think that your betrayal would be forgotten? I AM ASHBRINGER.', "127.00|said|by=$he;text=Forgive me, father! Please...", '139.00|said|by=Highlord Mograine;text=You are forgiven...'
$good = @('0.00|ready|Ashbearer', '0.10|combat|on=0') + "2.00|said|by=$he;text=Bow down! Kneel before the Ashbringer!" +
    (Met 'door' 0.1 2.1) + (Met 'chapel' 2.2 90) + $words + (Met 'blade' 90.1 96.1) + (Met 'father' 96.2 113.1) + (Met 'forgiven' 113.2 139.1) + (Met 'stay' 139.2 143.3) + '143.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Kneel before' (Verdict ((Without (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 1 }) + (Late 'door' 0.1 20.1)) '*Kneel*') + '20.20|done|hits=0')) 'nobody greets him'
ExpectFail 'nobody in the chapel attacks' (Verdict ($good + '75.00|log|SWING_DAMAGE;spell=Attack;by=Scarlet Monk;to=Ashbearer;amount=20;crit=0')) 'a monk strikes'
ExpectFail 'Highlord forgives' (Verdict ((Without $good '*forgiven...') -replace '^143.40', '155.00')) 'he is gone before his last words'
ExpectFail 'within 10 seconds' (Verdict ($good -replace '^96.00\|said', '108.00|said')) 'Mograine waits too long'
ExpectFail 'breaks the scene' (Verdict ($good + '118.00|combat|on=1')) 'a fight in the scene'
Expect 'INCONCLUSIVE' (Verdict ((Without (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 2.15 })) '*chapel') + (Late 'chapel' 2.2 122.2) + '122.30|done|hits=0')) 'the way was not found'
ExpectFail 'nobody in the chapel attacks' (Verdict ($good + '12.00|log|SWING_DAMAGE;spell=Attack;by=Scarlet Myrmidon;to=Ashbearer;amount=20;crit=0')) 'a Myrmidon on the way does not know the sword'

# --- The definitions themselves: the observer knows every condition and the runner every key.
$scenarios = Import-Csv -LiteralPath (Join-Path $PSScriptRoot 'scenarios.csv') -Delimiter ';'
foreach ($row in $scenarios) { if (!(Test-Path -LiteralPath (Join-Path $PSScriptRoot "tests\$($row.test).ps1"))) { throw "scenarios.csv: no test $($row.test)" } }
$observer = ('ClientE2E.lua', 'Windows.lua' | ForEach-Object { Get-Content -LiteralPath (Join-Path $PSScriptRoot "ClientE2E\$_") -Raw }) -join "`n"
$refused = ''
try { [void] (& (Join-Path $PSScriptRoot 'scenario.ps1') -Test '6.13') } catch { $refused = "$_" }
if ($refused -notmatch '6.13 may not run') { throw 'a test that failed the check before a round is not refused' }
if ((& (Join-Path $PSScriptRoot 'scenario.ps1') -Test '6.5').character -ne 'Victory') { throw 'a good test is refused' }
foreach ($path in Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests') -Filter '*.ps1') {
    # The client does nothing with a protected function from /script (0049dba0); round thirteen lost O.7 to that.
    if ((Get-Content -Raw -LiteralPath $path.FullName) -match '/script[^\n]*\b(\w*Autocast|CastSpell\w*|TargetUnit|AttackTarget|PetAttack)\(') { throw "$($path.Name) : $($Matches[1]) is protected" }
    $test = $path.BaseName
    $definition = & $path.FullName
    $plan = & (Join-Path $PSScriptRoot 'write-plan.ps1') -Test $test -RunId 'r1'
    if ($plan -notmatch 'run = "r1"' -or $plan -notmatch 'steps = \{' -or $plan -match '= *,') { throw "$test : unusable plan" }
    if (!$definition.NotProven.Count) { throw "$test : say what it does not prove" }
    # ClientScenarioTest reads that table; it must be about the same script.
    $row = @($scenarios | Where-Object test -eq $test)
    if ($row.Count -ne 1) { throw "$test : needs one row in scenarios.csv" }
    if ($row[0].character -ne $definition.Character) { throw "$test : scenarios.csv names $($row[0].character)" }
    $target = $definition.Watch.enemy
    if ($target -and $target -ne 'none' -and ($row[0].enemies -split '[/|]') -notcontains $target) { throw "$test : scenarios.csv does not name $target" }
    if ($definition.Place) {
        $x, $y = ($row[0].start -replace '^placed ' -split ' ')[1, 2]
        if ($row[0].start -ne 'any' -and ([math]::Abs([double] $x - $definition.Place.x) -gt 1 -or [math]::Abs([double] $y - $definition.Place.y) -gt 1)) { throw "$test : scenarios.csv has another start place" }
    }
    # Run 20261224-140056 of 6.46: a first step that only waits was over before the first key, and with it the walk of the second.
    $first = $definition.Steps[0].Observe; $loading = if ($definition.Loading) { $definition.Loading } else { 12 }
    if ($definition.Steps[0].Keys.Count -and $first.cond -eq 'wait' -and $first.wait -lt $loading + 4) { throw "$test : the first step ends during the loading screen, before its keys" }
    # Run 20261230-075645 of 6.488: the druid was in no form at the login, so the first step was met at once and the second was over before its keys.
    $second = $definition.Steps[1]
    if ($first.cond -eq 'power' -and $second -and @($second.Keys).Count -and $second.Observe.cond -eq 'wait' -and $second.Observe.wait -lt $loading + 4) { throw "$test : the second step can end during the loading screen, before its keys" }
    foreach ($step in $definition.Steps) {
        if ($observer -notmatch "(?m)^(    |observer\.conditions\.)$($step.Observe.cond) = function") { throw "$test : unknown condition $($step.Observe.cond)" }
        # Run 20261227-060812 of 6.222: after the turn the walk had to wait for a minute, and the shaman stood still.
        if ($step.Every * ($step.Keys.Count - 1) -ge 1000 * $step.Observe.seconds) { throw "$test : step $($step.Observe.name) is over before its last key" }
        foreach ($key in $step.Keys) {
            if ($key -notmatch '^(\d|F\d+|([WASDQEX]|SPACE):\d+|DIVIDE)$') { throw "$test : unknown key $key" }
            if ($key -match '^F([2-9]|\d\d)$' -and !$definition.Helpers.ContainsKey($key)) { throw "$test : no helper on $key" }
        }
    }
}
# --- 6.90 Prayer of Mending
$test = '6.90'
$good = @('0.00|ready|Mending') + (Met 'summon' 0.1 14) + (Met 'pray' 14.1 17) + (Met 'five' 17 17.1) + (Met 'pull' 17.2 20) + (Met 'blow' 20.1 24) +
    '24.00|log|SWING_DAMAGE;spell=Attack;by=Servant of Allistarj;to=Mending;amount=150;crit=0' + '24.05|log|SPELL_HEAL;spell=Prayer of Mending;by=Mending;to=Mending;amount=800;crit=0' +
    (Met 'jump' 24.1 25) + '25.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'amount=800;crit=0', 'amount=1200;crit=1')) 'a critical heal'
ExpectFail 'heals 800' (Verdict (Without $good '*SPELL_HEAL*')) 'struck and not healed'
ExpectFail 'heals 800' (Verdict ($good -replace 'amount=800', 'amount=1')) 'healed for nothing'
ExpectFail 'Once' (Verdict ($good + '24.50|log|SPELL_HEAL;spell=Prayer of Mending;by=Mending;to=Mending;amount=800;crit=0')) 'it stays and heals again'
ExpectFail 'five charges' (Verdict ((Without $good '*|five') + (Late 'five' 17 17.1))) 'less charges'
ExpectFail 'jumps' (Verdict ((Without $good '*|jump') + (Late 'jump' 24.1 25))) 'it does not jump'
ExpectSetup 'nobody struck' (Verdict (@('0.00|ready|Mending') + (Met 'summon' 0.1 14) + (Met 'pray' 14.1 17) + (Met 'five' 17 17.1) + (Met 'pull' 17.2 20) + (Late 'blow' 20.1 45) + '45.00|setup|nobody struck the priest' + '45.10|done|hits=0')) 'the companion killed it'

# --- 6.177 mana after a new login
$test = '6.177-preparation'
$good = @('0.00|ready|Spellpower', '0.50|sheet|health=4000;mana=5000', '0.50|rage|now=5000') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'full before' (Verdict ($good -replace 'now=5000', 'now=4100')) 'not full yet'
$test = '6.177'
$good = @('0.00|ready|Spellpower', '0.05|previous|character=Spellpower;minutes=1', '0.50|sheet|health=4000;mana=5000', '0.50|rage|now=5000') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first moment' (Verdict (($good -replace 'now=5000', 'now=3000') + '6.00|rage|now=5000')) 'it fills after the login'
ExpectSetup 'run 6.177-preparation' (Verdict ($good -replace 'character=Spellpower', 'character=Crusader')) 'another login in between'

# --- 6.151 talents after a new login
$test = '6.151-preparation'
$good = @('0.00|ready|Respec', '0.50|talents|free=61;spent=0;names=') + (Met 'before' 0.1 14) + '15.00|talents|free=58;spent=3;names=Ferocity 3' + (Met 'learn' 14.1 21) + (Met 'after' 21.1 23) + '23.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '61 points together' (Verdict ($good -replace 'free=61;', 'free=51;')) 'too few points'
ExpectFail 'Points are learned' (Verdict (Without $good '15.00*')) 'nothing is learned'
ExpectFail 'no longer free' (Verdict ($good -replace 'free=58', 'free=61')) 'a talent for nothing'
$test = '6.151'
$good = @('0.00|ready|Respec', '0.05|previous|character=Respec;minutes=1;talents=Ferocity 3', '0.50|talents|free=58;spent=3;names=Ferocity 3') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'same talents' (Verdict ($good -replace 'free=58;spent=3;names=Ferocity 3', 'free=61;spent=0;names=')) 'the talents are gone'
ExpectFail 'Free points' (Verdict ($good -replace 'free=58', 'free=61')) 'the points are free again'
ExpectSetup 'no talent' (Verdict ($good -replace 'talents=Ferocity 3', 'talents=nil')) 'nothing was learned'

# --- 6.211 Shield Block
$test = '6.211'
$good = @('0.00|ready|Revenge', '0.10|buffs|names=') + (Met 'stance' 0.1 13) + (Met 'select' 13.1 14) + (Met 'attacked' 14.1 16) + (Met 'face' 16.1 18) + '20.00|buffs|names=Shield Block' + (Met 'block' 18.1 20) +
    '22.00|log|SWING_DAMAGE;spell=Attack;by=Defias Bandit;to=Revenge;amount=5;crit=0;blocked=4' + '22.10|buffs|names=' + (Met 'more' 20.1 60) + '60.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'SWING_DAMAGE(.*)amount=5;crit=0;blocked=4', 'SWING_MISSED$1how=BLOCK')) 'blocked in full'
ExpectFail 'after the first block' (Verdict ($good -replace '^22.10\|buffs', '25.00|buffs')) 'it stays its five seconds'
Expect 'INCONCLUSIVE' (Verdict (Without $good '22.00*')) 'nothing was blocked'
ExpectSetup 'attacked too' (Verdict ($good + '23.00|log|SWING_DAMAGE;spell=Attack;by=Thuros Lightfingers;to=Revenge;amount=9;crit=0')) 'another enemy'

# --- 6.204 the imp
$test = '6.204'
$tiger = 'Young Stranglethorn Tiger'
$good = @('0.00|ready|Demonist', '0.10|petbar|level=0;names=', '0.10|petnear|ten=none', '0.10|petcast|spell=none', '0.10|pet|name=none;health=0', '0.10|position|x=300000;y=200000') +
    '23.00|petbar|level=36;names=PET_ACTION_ATTACK/Firebolt/PET_MODE_PASSIVE' + '23.00|pet|name=Zimtik;health=100' + '23.00|petnear|ten=1' + (Met 'summon' 0.1 23) + (Met 'beside' 23.1 23.2) +
    '27.00|position|x=300000;y=203700' + (Met 'walk' 23.2 31.2) + (Met 'select' 31.3 32) + "32.10|victim|name=none" + '33.00|petcast|spell=Firebolt' + "35.00|ally|SPELL_DAMAGE;spell=Firebolt;by=Zimtik;to=$tiger" + (Met 'bolt' 32.1 35) +
    '35.50|victim|name=Zimtik' + (Met 'fight' 35.1 39) + (Met 'back' 39.1 41) + '41.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'imp comes' (Verdict (@('0.00|ready|Demonist', '0.10|petbar|level=0;names=') + (Late 'summon' 0.1 45) + '45.10|done|hits=0')) 'no imp'
ExpectSetup 'mana' (Verdict (@('0.00|ready|Demonist', '0.10|petbar|level=0;names=', '13.00|error|Not enough mana') + (Late 'summon' 0.1 45) + '45.10|done|hits=0')) 'no mana'
ExpectFail 'level of the warlock' (Verdict ($good -replace 'level=36', 'level=1')) 'a wrong level'
ExpectFail 'follows' (Verdict ($good + '25.00|petnear|ten=0')) 'it stays behind'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'y=203700', 'y=200900')) 'the warlock hardly moved'
ExpectFail 'throws Firebolt' (Verdict ((Without (Without (Without (Without $good '*|bolt') '35.00*') '*|fight') '*|back') + (Late 'bolt' 32.1 41))) 'it does nothing'
ExpectFail 'with a cast' (Verdict (Without $good '33.00*')) 'no cast'
ExpectFail 'not the warlock' (Verdict ($good -replace '35.50\|victim\|name=Zimtik', '35.50|victim|name=Demonist')) 'the tiger takes the warlock'
ExpectFail 'not the warlock' (Verdict ($good + "36.00|log|SWING_DAMAGE;spell=Attack;by=$tiger;to=Demonist;amount=40;crit=0")) 'a blow on the warlock'
ExpectSetup 'no tiger' (Verdict ($good + '32.05|setup|no tiger near')) 'no tiger'

# --- 6.205 the voidwalker
$test = '6.205'
$good = @('0.00|ready|Demonist', '1.00|petbar|level=36;names=PET_ACTION_ATTACK/Firebolt', '1.00|petnear|ten=1') + (Met 'imp' 0.1 1) + '24.00|petbar|level=36;names=PET_ACTION_ATTACK/Torment/Sacrifice' + (Met 'voidwalker' 1.1 24) + (Met 'beside' 24.1 24.2) + (Met 'select' 24.3 25) +
    '26.50|petnear|ten=0' + "28.50|ally|SWING_DAMAGE;spell=Attack;by=Zulgrim;to=$tiger" + (Met 'strike' 25.1 28.5) + (Met 'fight' 28.6 31.6) + '34.00|petnear|ten=1' + (Met 'back' 31.7 34) + (Met 'end' 34.1 35.1) + '35.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'imp is gone' (Verdict ($good -replace 'ATTACK/Torment', 'ATTACK/Firebolt/Torment')) 'both spells on the bar'
ExpectFail 'imp is gone' (Verdict (@($good[0..2]) + (Met 'imp' 0.1 1) + (Late 'voidwalker' 1.1 46) + '46.10|done|hits=0')) 'the imp stays'
ExpectFail 'walks there first' (Verdict (Without (Without $good '26.50*') '34.00*')) 'it strikes from where it stands'
ExpectFail 'brings it back' (Verdict ((Without (Without (Without $good '34.00*') '*|back') '*|end') + (Late 'back' 31.7 46.7))) 'it stays there'
ExpectFail 'strikes the tiger' (Verdict (@($good | Where-Object { [double]::Parse($_.Split('|')[0], [cultureinfo]::InvariantCulture) -lt 25.05 }) + (Late 'strike' 25.1 55) + '55.10|done|hits=0')) 'no blow'
ExpectSetup 'no imp' (Verdict (@('0.00|ready|Demonist') + (Late 'imp' 0.1 45) + '45.00|setup|no imp' + '45.10|done|hits=0')) 'no imp first'
ExpectSetup 'before the order' (Verdict ((Without (Without $good '26.50*') '34.00*') + "22.00|ally|SWING_DAMAGE;spell=Attack;by=$tiger;to=Zulgrim;amount=15")) 'the tiger is there already'

# --- 6.208 a pet after a new login
$test = '6.208-preparation'
$good = @('0.00|ready|Demonist', '23.00|petbar|level=36;names=PET_ACTION_ATTACK/Torment', '23.00|petnear|ten=1') + (Met 'voidwalker' 0.1 23) + (Met 'beside' 23.1 23.2) + (Met 'end' 23.3 25.3) + '25.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'voidwalker is there' (Verdict (@('0.00|ready|Demonist', '0.10|petbar|level=0;names=') + (Late 'voidwalker' 0.1 45) + '45.10|done|hits=0')) 'it does not come'
$test = '6.208'
$good = @('0.00|ready|Demonist', '0.05|previous|character=Demonist;minutes=1', '1.00|petbar|level=36;names=PET_ACTION_ATTACK/Torment', '1.00|petnear|ten=1') + (Met 'look' 0.1 16) + '17.00|petbar|level=0;names=' + '17.00|petnear|ten=none' + (Met 'dismiss' 16.1 17) + (Met 'end' 17.1 20.1) + '20.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'is back' (Verdict (($good -replace 'level=36;names=PET_ACTION_ATTACK/Torment', 'level=0;names=') -replace 'ten=1$', 'ten=none')) 'nothing after the login'
ExpectFail 'Dismiss' (Verdict ((Without (Without $good '17.00*') '*|dismiss') + (Late 'dismiss' 16.1 17.1))) 'it stays'
ExpectSetup '6.208-preparation' (Verdict ($good -replace 'character=Demonist', 'character=Tamer')) 'another login in between'
$test = '6.208-gone'
$good = @('0.00|ready|Demonist', '0.05|previous|character=Demonist;minutes=1', '1.00|petbar|level=0;names=') + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No pet' (Verdict ($good + '4.00|petbar|level=36;names=PET_ACTION_ATTACK/Torment')) 'it is back all the same'
ExpectSetup 'run 6.208 first' (Verdict ($good -replace 'character=Demonist', 'character=Tamer')) 'another login in between'

# --- 6.206 a tamed tiger
$test = '6.206'
$good = @('0.00|ready|Tamer', '0.10|petbar|level=0;names=', '0.10|petnear|ten=none', '0.10|pet|name=none;health=0', '0.10|position|x=300000;y=200000') + (Met 'select' 0.1 13) +
    '34.00|pet|name=Cat;health=100' + '34.00|petbar|level=30;names=PET_ACTION_ATTACK/Claw' + '34.00|petnear|ten=1' + (Met 'tame' 13.1 34) + (Met 'beside' 34.1 34.2) + '38.00|position|x=300000;y=203700' + (Met 'walk' 34.3 42.3) + '42.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'becomes the pet' (Verdict (@($good[0..6]) + (Late 'tame' 13.1 83) + '83.10|done|hits=0')) 'no pet'
ExpectFail 'whole channel' (Verdict ((Without (Without $good '*|tame') '*|beside') + (Met 'tame' 25.1 34))) 'too soon'
ExpectFail 'all its health' (Verdict ($good -replace 'name=Cat;health=100', 'name=Cat;health=40')) 'a wounded pet'
ExpectFail 'its own level' (Verdict ($good -replace 'level=30', 'level=36')) 'the level of the hunter'
ExpectFail 'It follows' (Verdict ($good + '36.00|petnear|ten=0')) 'it stays behind'
ExpectSetup 'attacked too' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Shadowmaw Panther;to=Tamer;amount=40;crit=0')) 'another enemy'
ExpectSetup 'resisted' (Verdict (@($good[0..6]) + '14.00|log|SPELL_MISSED;spell=Tame Beast;by=Tamer;to=Young Stranglethorn Tiger;how=RESIST' + (Late 'tame' 13.1 83) + '83.10|done|hits=0')) 'resisted'

# --- 6.212 what may be worn
$test = '6.212'
$good = @('0.00|ready|Outfitter', '0.50|hand|item=4765', '0.50|off|item=2129', '0.50|bag|i8157=1;i5240=1;i1194=1;i2129=0') + (Met 'before' 0.1 14) + '14.50|error|You must reach level 40 to use that item.' + (Met 'plate' 14.1 17) +
    '17.50|error|You can never use that item.' + (Met 'wand' 17.1 20) + '20.50|hand|item=1194' + '20.50|off|item=none' + '20.50|bag|i8157=1;i5240=1;i1194=0;i2129=1' + (Met 'two hands' 20.1 23) + '24.00|hand|item=4765' + '26.00|off|item=2131' + (Met 'two swords' 23.1 30) + '30.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'level 40 is refused' (Verdict (Without $good '14.50*')) 'nothing is said about the level'
ExpectFail 'stays in the bag: plate' (Verdict ($good + '15.00|bag|i8157=0;i5240=1;i1194=1;i2129=0')) 'the plate is worn'
ExpectFail 'wand is refused' (Verdict (Without $good '17.50*')) 'nothing is said about the wand'
ExpectFail 'two hands is worn' (Verdict (Without $good '20.50|hand*')) 'the sword stays in the bag'
ExpectFail 'shield is in the bag' (Verdict (Without $good '20.50|off*')) 'the shield stays on the arm'
ExpectFail 'in each hand' (Verdict (Without $good '26.00*')) 'one sword'
ExpectSetup 'does not begin with' (Verdict ($good -replace '0.50\|off\|item=2129', '0.50|off|item=2131')) 'after an earlier run'

# --- 6.213 changes in a fight
$test = '6.213'
$good = @('0.00|ready|Outfitter', '0.50|hand|item=4765', '0.50|tip7|text=Rough Leather Pants/Legs', '0.50|combat|on=0') + (Met 'select' 0.1 13) + '15.00|combat|on=1' + (Met 'fight' 13.1 16) +
    '16.50|error|You can''t do that while in combat' + (Met 'trousers' 16.1 19) + '19.80|hand|item=1194' + (Met 'sword' 19.1 22) + '22.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'refused in the fight' (Verdict (Without $good '16.50*')) 'nothing is said'
ExpectFail 'they stay on' (Verdict ($good + '17.00|tip7|text=')) 'the trousers are off'
ExpectFail 'in the hand at once' (Verdict (Without $good '19.80*')) 'the old sword stays'
ExpectSetup 'fight was over' (Verdict ($good + '18.00|combat|on=0')) 'the tiger is dead'
ExpectSetup 'no trousers' (Verdict ($good -replace 'text=Rough Leather Pants/Legs', 'text=')) 'bare legs'

# --- 6.214 and 6.215 the number on the icon of a shield
$test = '6.214'
function Bolt([double] $at) { ('{0:0.00}' -f $at).Replace(',', '.') + '|log|SPELL_DAMAGE;spell=Lightning Shield;by=Stormshield;to=Razormane Defender;amount=29;crit=0;school=8' }
function Earth([double] $at) { ('{0:0.00}' -f $at).Replace(',', '.') + '|log|SPELL_HEAL;spell=Earth Shield;by=Stormshield;to=Stormshield;amount=150;crit=0' }
function Before([string[]] $lines, [double] $at) { @($lines | Where-Object { [double]::Parse($_.Split('|')[0], [cultureinfo]::InvariantCulture) -lt $at }) }
$good = @('0.00|ready|Stormshield', '0.10|charges1|now=0', '0.10|charges2|now=0', '13.00|charges1|now=3') + (Met 'shield' 0.1 13) + (Met 'pull' 13.1 16) + (Bolt 18) + '18.10|charges1|now=2' + (Bolt 21) + '21.10|charges1|now=1' + (Bolt 24) + '24.10|charges1|now=0' + (Met 'spent' 16.1 24.1) +
    '25.00|charges2|now=6' + (Met 'earth' 24.2 25) + (Earth 26) + '26.10|charges2|now=5' + (Met 'heal' 25.1 26) + (Earth 30) + '30.10|charges2|now=4' + (Earth 34) + '34.10|charges2|now=3' + (Met 'more' 26.1 38) + '38.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'begins at 3' (Verdict ($good -replace 'charges1\|now=3', 'charges1|now=1')) 'no number'
ExpectFail 'counts 3, 2, 1' (Verdict (Without $good '*charges1|now=1')) 'a number is left out'
ExpectFail 'with every bolt' (Verdict ($good -replace '^21.10', '19.50')) 'it counts by itself'
ExpectFail 'Earth Shield is on' (Verdict ((Before $good 24.15) + (Late 'earth' 24.2 39) + '39.10|done|hits=0')) 'no Earth Shield'
ExpectSetup 'mana' (Verdict ((Before $good 24.15) + '25.00|error|Not enough mana' + (Late 'earth' 24.2 39) + '39.10|done|hits=0')) 'no mana'
ExpectFail 'begins at 6' (Verdict ($good -replace 'charges2\|now=6', 'charges2|now=1')) 'no number on Earth Shield'
ExpectFail 'once in 3 seconds' (Verdict ($good + (Earth 31))) 'twice at once'
ExpectFail 'when a blow lands' (Verdict ((Without $good '*spell=Earth Shield*') + '27.00|log|SWING_DAMAGE;spell=Attack;by=Razormane Defender;to=Stormshield;amount=20;crit=0')) 'no heal'
ExpectFail 'One less' (Verdict (Without (Without $good '30.10*') '34.10*')) 'the number stands still'
ExpectSetup 'attacked too' (Verdict ($good + '20.00|log|SWING_DAMAGE;spell=Attack;by=Razormane Hunter;to=Stormshield;amount=20;crit=0')) 'another enemy'

# --- 6.44b Shadow Word: Death that kills
$test = '6.44b'
$good = @('0.00|ready|Reaper', '0.10|own|health=4000') + (Met 'select' 0.1 13) + '14.00|log|SPELL_DAMAGE;spell=Shadow Word: Death;by=Reaper;to=Defias Bandit;amount=600;crit=0;school=32' + '14.00|death|Defias Bandit' + (Met 'death' 13.1 14) + (Met 'after' 14.1 17.1) + '17.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'loses nothing' (Verdict ($good + '15.00|own|health=3400')) 'the priest is struck'
ExpectSetup 'bandit lived' (Verdict (Without $good '*death|Defias Bandit')) 'it did not die'
ExpectSetup 'somebody else' (Verdict ($good + '15.00|log|SWING_DAMAGE;spell=Attack;by=Defias Bandit;to=Reaper;amount=2;crit=0' + '15.00|own|health=3998')) 'a second bandit'

# --- 6.133 health per five seconds
$test = '6.133'
$good = @('0.00|ready|Regrown', '0.50|tip7|text=Blood Knight Greaves of Regeneration/Legs', '0.10|own|health=5000', '13.00|combat|on=1') + (Met 'select' 0.1 13) + (Met 'fight' 13.1 14) + '15.00|own|health=4289' + (Met 'wounded' 14.1 15) +
    '18.00|own|health=4296' + '20.00|own|health=4303' + '22.00|own|health=4310' + '24.00|own|health=4317' + '26.00|own|health=4325' + (Met 'rest' 15.1 47) + '47.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '18 health' (Verdict ($good | Where-Object { $_ -notmatch 'health=43' -and $_ -notmatch '4296' })) 'nothing in the fight'
ExpectFail '18 health' (Verdict ($good -replace 'health=4325', 'health=4400')) 'too much'
ExpectSetup 'greaves are not worn' (Verdict ($good -replace 'of Regeneration', '')) 'other greaves'
ExpectSetup 'fight was over' (Verdict ($good + '30.00|combat|on=0')) 'out of the fight'

# --- 6.35 a companion that heals
$test = '6.35'
$good = @('0.00|ready|Backlash', '0.10|own|health=4000', '0.10|combat|on=0') + (Met 'summon' 0.1 14) + (Met 'role' 14.1 15) + (Met 'select' 15.1 16) + '17.00|combat|on=1' + '18.00|own|health=3400' + '30.00|own|health=2800' +
    '33.00|log|SPELL_HEAL;spell=Flash Heal;by=Mender;to=Backlash;amount=1150;crit=0' + '33.00|own|health=3950' + (Met 'healed' 16.1 33) + (Met 'settle' 33.1 35.1) + '35.50|chat|Threat on Theramore Combat Dummy:' + (Met 'list' 35.2 35.5) +
    '35.50|chat|1. You 1900 (100%) - has aggro' + '35.50|chat|2. Mender 575 (30%)' + (Met 'read' 35.6 37.3) + '37.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'companion heals' (Verdict ((Before $good 32) + (Late 'healed' 16.1 86) + '86.10|done|hits=0')) 'it never heals'
ExpectFail 'on the list' (Verdict (Without $good '*Mender 575*')) 'not on the list'
ExpectFail 'half of the health' (Verdict ($good -replace 'Mender 575', 'Mender 1150')) 'the whole heal'
$staff = '33.50|ally|SWING_DAMAGE;spell=Attack;by=Mender;to=Theramore Combat Dummy;amount=60'
Expect 'PASS' (Verdict (($good -replace 'Mender 575', 'Mender 635') + $staff)) 'blows of the staff count too'
ExpectFail 'half of the health' (Verdict ($good + $staff)) 'the heal gives less than half'
ExpectSetup 'not known' (Verdict ($good + '30.00|ally|SPELL_DAMAGE;spell=Smite;by=Mender;to=Theramore Combat Dummy')) 'damage without a number'

# --- O.7 a buff of a companion
$test = 'O.7-preparation'
$good = @('0.00|ready|Shifter') + (Met 'button' 0.1 14) + '15.00|buffs|names=Mark of the Wild' + (Met 'given' 14.1 15) + (Met 'end' 15.1 16.1) + '16.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first button' (Verdict ((Before $good 14.05) + (Late 'given' 14.1 26) + '26.10|done|hits=0')) 'another spell on the button'
$test = 'O.7'
$good = @('0.00|ready|Respec') + (Met 'summon' 0.1 14) + '14.00|petauto|names=Mark of the Wild 1/Cat Form 1/Travel Form 1/Bash 1' + (Met 'given' 14.1 18) + (Met 'away' 18.1 19) + (Met 'again' 19.1 24) + '25.00|petauto|names=Mark of the Wild 1/Cat Form 0/Travel Form 1/Bash 1' + (Met 'off' 24.1 26.1) + (Met 'end' 26.2 27.2) + '27.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives Mark' (Verdict ((Before $good 14.05) + (Late 'given' 14.1 59) + '59.10|done|hits=0')) 'no buff'
ExpectFail 'gives it again' (Verdict ((Before $good 19.05) + (Late 'again' 19.1 64) + '64.10|done|hits=0')) 'only once'
ExpectSetup 'not summoned' (Verdict (@('0.00|ready|Respec') + (Late 'summon' 0.1 30) + '30.00|setup|companion was not summoned' + '30.10|done|hits=0')) 'no companion'
ExpectFail 'off autocast' (Verdict (Without $good '25.00|petauto*')) 'autocast stays on'

# --- 6.303 the changed bar of a companion
$test = '6.303-preparation'
$good = @('0.00|ready|Shifter') + (Met 'button' 0.1 14) + '15.00|buffs|names=Rejuvenation' + (Met 'given' 14.1 15) + (Met 'end' 15.1 16.1) + '16.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first button' (Verdict ((Before $good 14.05) + (Late 'given' 14.1 26) + '26.10|done|hits=0')) 'another spell on the button'
$test = '6.303'
$good = @('0.00|ready|Respec') + (Met 'summon' 0.1 14) + '14.00|petauto|names=Rejuvenation 1/Cat Form 0/Travel Form 1/Bash 1' + (Met 'bar' 14.1 14.3) + (Met 'end' 14.4 15.4) + '15.50|done|hits=0' + '45.00|petauto|names='
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first spell' (Verdict ((Before $good 13) + '14.00|met|summon' + '14.00|petauto|names=Mark of the Wild 1/Cat Form 0/Travel Form 1/Bash 1' + (Late 'bar' 14.1 22) + '22.10|done|hits=0')) 'the old bar'
ExpectFail 'still off' (Verdict ($good -replace 'Cat Form 0', 'Cat Form 1')) 'autocast is on again'
ExpectFail 'others are on' (Verdict ($good -replace 'Bash 1', 'Bash 0')) 'another one is off'

# --- 6.23b ranks in the spellbook
$test = '6.23b'
$book = 'Devotion Aura/Retribution Aura/Concentration Aura/Shadow Resistance Aura/Frost Resistance Aura/Fire Resistance Aura' + '/Holy Light' * 11
$good = @('0.00|ready|Hallowed', "0.50|known|names=$book") + (Met 'look' 0.1 16) + '16.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'aura is there once' (Verdict ($good -replace 'names=', 'names=Devotion Aura/')) 'two ranks of an aura'
ExpectFail 'Holy Light has all' (Verdict ($good -replace '/Holy Light$', '')) 'a rank is left out'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'names=.*', 'names=')) 'an empty book'

# --- 6.152 Mangle
$test = '6.152'
$good = @('0.00|ready|Mangler', '0.50|talents|free=48;spent=0;names=', '0.50|known|names=') + (Met 'before' 0.1 14) + '30.00|talents|free=4;spent=44;names=Ferocity 5/Mangle 1' + '30.00|known|names=Mangle (Bear)/Mangle (Cat)' + (Met 'learn' 14.1 30) + (Met 'after' 30.1 32.1) + '32.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Bear' (Verdict ($good -replace 'names=Mangle \(Bear\)/', 'names=')) 'only the cat'
ExpectFail 'Cat' (Verdict ($good -replace '/Mangle \(Cat\)', '')) 'only the bear'
ExpectFail 'No more points' (Verdict ($good -replace 'free=4', 'free=20')) 'points for nothing'
ExpectSetup 'was not learned' (Verdict (Without $good '30.00*')) 'no talents'
ExpectSetup 'learned before' (Verdict ($good -replace '0.50\|known\|names=', '0.50|known|names=Mangle (Bear)/Mangle (Cat)')) 'the trainer gave it'

# --- 6.1b misses of a low level
$test = '6.1b'
function Swings([int] $hit, [int] $miss, [int] $dodge) {
    $i = 0
    $kinds = @('SWING_DAMAGE;spell=Attack;by=Overpower;to=Theramore Combat Dummy;amount=9;crit=0') * $hit + @('SWING_MISSED;spell=Attack;by=Overpower;to=Theramore Combat Dummy;how=MISS') * $miss + @('SWING_MISSED;spell=Attack;by=Overpower;to=Theramore Combat Dummy;how=DODGE') * $dodge
    foreach ($kind in $kinds) { $i++; "$(20 + $i).00|log|$kind" }
}
$aim = '0.50|aim|level=8;target=10;rating=0;hand=2092', '0.50|skill|name=Daggers;rank=40;bonus=0', '0.50|talents|free=0;spent=0;names='
$frame = @('0.00|ready|Overpower') + $aim + (Met 'select' 0.1 13) + (Met 'fight' 13.1 15) + (Met 'many' 15.1 735.1) + '735.20|done|hits=0'
# The packets of the own blows are all of one length; the guards beside the dummies send others.
function Server([int] $blows, [int] $others = 0) { "{}`nserver blows=$($blows + $others) lengths=$(if ($others) { "53x$others," })55x$blows hitBonus=0 missOnVictim=0.036" }
Expect 'PASS' (Verdict ($frame + (Swings 465 18 17)) 20 (Server 498)) 'good record'
Expect 'PASS' (Verdict ($frame + (Swings 465 18 17)) 20 (Server 498 713)) 'guards strike too'
ExpectFail 'every blow' (Verdict ($frame + (Swings 465 18 17)) 20 (Server 560 713)) 'guards strike too, and blows are left out'
ExpectFail 'DODGE' (Verdict ($frame + (Swings 482 18 0)) 20 (Server 500)) 'no dodge'
ExpectFail 'MISS' (Verdict ($frame + (Swings 483 0 17)) 20 (Server 500)) 'no miss in 500 blows'
ExpectFail 'MISS' (Verdict ($frame + (Swings 380 103 17)) 20 (Server 500)) 'far too many misses'
ExpectFail 'every blow' (Verdict ($frame + (Swings 465 5 17)) 20 (Server 505)) 'the client leaves blows out'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Swings 465 18 17)) 20 '{}') 'the server was not asked'
Expect 'INCONCLUSIVE' (Verdict ((Without $frame '*|aim|*') + (Swings 465 18 17)) 20 (Server 500)) 'what decides is not known'
ExpectSetup 'only 20 blows' (Verdict ($frame + (Swings 18 1 1))) 'too few blows'
. (Join-Path $PSScriptRoot 'blows.ps1')
foreach ($case in @('a b c', 'b c d', 'd'), @('a b c', 'a b c', ''), @('a b', 'c d', 'c d'), @('', 'a b', 'a b'), @('a a a', 'a a b', 'b')) {
    $was, $is, $want = $case | ForEach-Object { , @($_ -split ' ' | Where-Object { $_ }) }
    $got = @(NewPackets $was $is) -join ' '
    if ($got -ne ($want -join ' ')) { throw "new packets of '$is' after '$was': $got" }
    $cases++
}
foreach ($case in @('a b c', 'b c d', 'd'), @('a b', 'c d', '(gap) c d'), @('', 'a b', 'a b'), @('a b', 'a b', '')) {
    $was, $is, $want = $case | ForEach-Object { , @($_ -split ' ' | Where-Object { $_ }) }
    $got = @(JoinPackets $was $is) -join ' '
    if ($got -ne ($want -join ' ')) { throw "joined packets of '$is' after '$was': $got" }
    $cases++
}

# --- 6.94 critical spells
$test = '6.94'
function Spells([int] $plain, [int] $crit, [int] $amount) {
    $i = 0
    foreach ($kind in @('amount=1000;crit=0') * $plain + @("amount=$amount;crit=1") * $crit) { $i++; "$(20 + $i).00|log|SPELL_DAMAGE;spell=Fireball;by=Spellhaste;to=Theramore Combat Dummy;$kind" }
}
$frame = @('0.00|ready|Spellhaste', '0.50|sheet|health=4000;firecrit=812') + (Met 'select' 0.1 13) + (Met 'fire' 13.1 133.1) + '133.20|done|hits=0'
Expect 'PASS' (Verdict ($frame + (Spells 22 2 1500))) 'good record'
ExpectFail '1.5 times' (Verdict ($frame + (Spells 22 2 2000))) 'double damage'
ExpectFail 'About 8%' (Verdict (($frame -replace 'firecrit=812', 'firecrit=460') + (Spells 22 2 1500))) 'the gear does not count'
ExpectFail 'now and then' (Verdict ($frame + (Spells 12 12 1500))) 'half of them'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Spells 22 0 1500))) 'none by chance'
ExpectSetup 'only 5 spells' (Verdict ($frame + (Spells 5 0 1500))) 'too few'

# --- 6.297 the portrait of a companion
$test = '6.297'
$good = @('0.00|ready|Readiness', '0.10|portrait|shown=0;name=none;drawn=0') + (Met 'summon' 0.1 14) + '14.20|portrait|shown=1;name=Execute;drawn=2' + '20.00|portrait|shown=1;name=Execute;drawn=15' + '29.00|portrait|shown=1;name=Execute;drawn=30' + (Met 'draw' 14.1 29.1) +
    (Met 'dismiss' 29.2 31) + '31.00|portrait|shown=1;name=none;drawn=32' + (Met 'none' 31.1 34.1) + (Met 'back' 34.2 36) + '36.10|portrait|shown=1;name=Execute;drawn=40' + '40.00|portrait|shown=1;name=Execute;drawn=48' + (Met 'again' 36.2 41.2) + '41.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'of the companion' (Verdict ($good -replace 'name=Execute', 'name=Unknown')) 'another name'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'drawn=\d+', 'drawn=1')) 'the macro did not run'
ExpectSetup 'not summoned' (Verdict (@('0.00|ready|Readiness') + (Late 'summon' 0.1 30) + '30.00|setup|companion was not summoned' + '30.10|done|hits=0')) 'no companion'

# --- 6.300 half an hour beside a companion
$test = '6.300'
$frame = @('0.00|ready|Readiness') + (Met 'summon' 0.1 14) + (Met 'select' 14.1 15) + (Met 'fight' 15.1 20) + (Met 'half an hour' 20.1 1820.1) + '1820.20|done|hits=0'
$log = @(for ($at = 25; $at -lt 1820; $at += 5) { "$at.00|ally|SWING_DAMAGE;spell=Attack;by=Execute;to=Theramore Combat Dummy;amount=300" })
Expect 'PASS' (Verdict ($frame + $log)) 'good record'
ExpectFail 'combat log goes on' (Verdict ($frame + (Before $log 900))) 'the log stops halfway'
Expect 'INCONCLUSIVE' (Verdict (@('0.00|ready|Readiness') + (Met 'summon' 0.1 14) + (Met 'select' 14.1 15) + (Met 'fight' 15.1 20) + (Before $log 600))) 'the record breaks off'

# --- 6.217 health of the voidwalker
$test = '6.217'
$good = @('0.00|ready|Demonist', '0.10|sheet|health=1000;stamina=44') + (Met 'load' 0.1 14.1) + (Met 'voidwalker' 14.2 25) + '25.10|pet|name=Voidwalker;health=100;max=900' + (Met 'before' 25.1 28.1) + '30.00|sheet|health=1100;stamina=55' + '30.00|pet|name=Voidwalker;health=92;max=903' + (Met 'on' 28.2 38.2) +
    '41.00|sheet|health=1000;stamina=44' + '41.00|pet|name=Voidwalker;health=100;max=900' + (Met 'off' 38.3 48.3) + (Met 'end' 48.4 50.4) + '50.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'health of the gear' (Verdict ($good -replace 'max=903', 'max=900')) 'the gear does nothing'
ExpectFail 'health of the gear' (Verdict ($good -replace 'max=903', 'max=930')) 'ten health for each stamina'
Expect 'PASS' (Verdict ($good -replace 'stamina=55', 'stamina=80' -replace 'max=903', 'max=947')) 'ten for each above twenty'
ExpectFail 'goes with the gear' (Verdict ($good -replace '^41.00\|pet.*', '41.00|pet|name=Voidwalker;health=100;max=903')) 'it keeps the health'
ExpectSetup 'did not put' (Verdict ($good -replace 'health=1100', 'health=1000')) 'nothing put on'
ExpectSetup 'did not take' (Verdict ($good -replace '^41.00\|sheet.*', '41.00|sheet|health=1100;stamina=55')) 'nothing taken off'

# --- 6.218 grimoires, and 6.219 the buffs of the imp
$test = '6.218'
$good = @('0.00|ready|Demonist', '0.10|bag|i16317=1;i16318=1', '0.10|petrank|spell=Firebolt;rank=none') + (Met 'load' 0.1 14.1) + '25.00|petrank|spell=Firebolt;rank=Rank 1' + (Met 'imp' 14.2 25) + (Met 'new' 25.1 27.1) +
    '30.00|petrank|spell=Firebolt;rank=Rank 4' + '30.00|bag|i16317=0;i16318=1' + (Met 'learn' 27.2 30) + (Met 'end' 30.1 32.1) + '32.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'learns Firebolt' (Verdict ((Before $good 27.15) + (Late 'learn' 27.2 39) + '39.10|done|hits=0')) 'nothing learned'
ExpectFail 'book is gone' (Verdict ($good -replace 'i16317=0', 'i16317=1')) 'the book stays'
ExpectSetup 'earlier run' (Verdict ($good -replace '^0.10\|bag\|i16317=1', '0.10|bag|i16317=0')) 'no book'

# --- 6.219 what the imp knows after a login, and Blood Pact and Fire Shield
$test = '6.219'
$good = @('0.00|ready|Demonist', '0.10|sheet|health=1000', '0.10|bag|i16317=0;i16318=1;i16323=1;i16326=1', '0.10|petrank|spell=Firebolt;rank=Rank 4') + (Met 'load' 0.1 14.1) + (Met 'imp' 14.2 14.3) + (Met 'new' 14.4 16.4) +
    "18.00|error|You can't use that item." + (Met 'refuse' 16.5 18) +
    '21.00|buffs|names=Blood Pact' + '21.50|sheet|health=1160' + (Met 'pact' 18.1 21) + '25.00|buffs|names=Blood Pact/Fire Shield' + (Met 'shield' 21.1 25) +
    '37.00|buffs|names=' + '37.50|sheet|health=1000' + '37.00|petrank|spell=Firebolt;rank=none' + (Met 'voidwalker' 25.1 37) + (Met 'without' 37.1 62.1) + '74.00|petrank|spell=Firebolt;rank=Rank 4' + (Met 'imp again' 62.2 74) + (Met 'end' 74.1 76.1) + '76.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'After the login' (Verdict ($good -replace '^0.10\|petrank.*', '0.10|petrank|spell=Firebolt;rank=Rank 1')) 'forgotten at the login'
ExpectFail 'refused below level 38' (Verdict ((Without (Before $good 16.45) '*|error|*') + (Late 'refuse' 16.5 26.5) + '26.60|done|hits=0')) 'no refusal'
ExpectFail 'that book stays' (Verdict ($good + '19.00|bag|i16317=0;i16318=0;i16323=1;i16326=1')) 'the book is gone'
ExpectFail 'come on the warlock' (Verdict ((Before $good 18.05) + (Late 'pact' 18.1 43) + '43.10|done|hits=0')) 'no Blood Pact'
ExpectFail 'about 160' (Verdict ($good -replace 'health=1160', 'health=1000')) 'no health'
ExpectFail 'goes with the imp' (Verdict ($good -replace '^37.00\|buffs.*', '37.00|buffs|names=Blood Pact')) 'Blood Pact stays'
ExpectFail 'comes back' (Verdict ($good -replace '^74.00\|petrank.*', '74.00|petrank|spell=Firebolt;rank=Rank 1')) 'it forgot'
ExpectSetup 'run 6.218 first' (Verdict ($good -replace 'i16317=0', 'i16317=1')) 'the first book is there'
ExpectSetup 'earlier run' (Verdict ($good -replace 'i16323=1', 'i16323=0')) 'no book of Blood Pact'

# --- 6.220 one aura and one blessing
$test = '6.220'
$good = @('0.00|ready|Zealous', '0.50|sheet|health=5000;armor=9000', '0.10|buffs|names=') + (Met 'load' 0.1 14.1) + '15.00|buffs|names=Devotion Aura' + (Met 'devotion' 14.2 15) + '15.50|sheet|health=5000;armor=9861' + (Met 'armor' 15.1 16.8) +
    '18.00|buffs|names=Retribution Aura' + (Met 'retribution' 16.9 18) + '18.50|sheet|health=5000;armor=9000' + (Met 'less' 18.1 19.8) + '21.00|buffs|names=Retribution Aura/Blessing of Might' + (Met 'might' 19.9 21) +
    '23.00|buffs|names=Retribution Aura/Blessing of Wisdom' + (Met 'wisdom' 21.1 23) + (Met 'end' 23.1 24.8) + '24.90|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'place of Devotion' (Verdict ($good -replace 'names=Retribution Aura$', 'names=Devotion Aura/Retribution Aura')) 'two auras'
ExpectFail 'armor of Devotion' (Verdict ($good -replace '^18.50\|sheet.*', '18.50|sheet|health=5000;armor=9861')) 'the armor stays'
ExpectFail 'place of Blessing of Might' (Verdict ($good -replace 'Aura/Blessing of Wisdom', 'Aura/Blessing of Might/Blessing of Wisdom')) 'two blessings'

# --- 6.231 Seal of Blood and Seal of Vengeance
$test = '6.231'
$dummy = 'by=Commander;to=Theramore Combat Dummy'
$good = @('0.00|ready|Commander', '0.10|own|health=8000', '0.10|markstacks|now=0') + (Met 'rest' 0.1 0.2) + (Met 'select' 0.3 13) + '14.00|buffs|names=Seal of Blood' + (Met 'blood' 13.1 14) + "15.00|log|SWING_DAMAGE;spell=Attack;$dummy;amount=900;crit=0" + "15.00|log|SPELL_DAMAGE;spell=Seal of Blood;$dummy;amount=300;crit=0;school=2" + (Met 'blow' 14.1 15) +
    @(foreach ($at in 18, 21, 24, 27, 30, 33, 36) { "$at.00|log|SWING_DAMAGE;spell=Attack;$dummy;amount=900;crit=0"; "$at.00|log|SPELL_DAMAGE;spell=Seal of Blood;$dummy;amount=300;crit=0;school=2" }) + '36.20|own|health=7760' + (Met 'bleed' 15.1 39.1) +
    '40.00|buffs|names=Seal of Vengeance' + (Met 'vengeance' 39.2 40) + '45.00|markstacks|now=1' + (Met 'one' 40.1 45) + "46.00|log|SPELL_DAMAGE;spell=Judgement of Vengeance;$dummy;amount=150;crit=0;school=2" + (Met 'judge one' 45.1 46) +
    '60.00|markstacks|now=3' + '80.00|markstacks|now=5' + (Met 'five' 46.1 80) + "81.00|log|SPELL_DAMAGE;spell=Judgement of Vengeance;$dummy;amount=750;crit=0;school=2" + (Met 'judge five' 80.1 81) + (Met 'end' 81.1 82.1) + '82.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'amount=750;crit=0', 'amount=1125;crit=1')) 'a critical Judgement'
ExpectFail 'every blow' (Verdict (Without $good '2*spell=Seal of Blood*')) 'now and then'
ExpectFail 'a tenth' (Verdict ($good -replace 'health=7760', 'health=8000')) 'costs nothing'
ExpectFail 'grows to five' (Verdict ((Before $good 46.05) + '60.00|markstacks|now=1' + (Late 'five' 46.1 146) + '146.10|done|hits=0')) 'it stays at one'
Expect 'PASS' (Verdict ($good -replace 'Judgement of Vengeance', 'Judgement')) 'the name of D-52'
ExpectFail 'many times more' (Verdict ($good -replace 'amount=750', 'amount=150')) 'the stack does not count'
ExpectFail 'takes the place' (Verdict ($good -replace 'names=Seal of Vengeance', 'names=Seal of Blood/Seal of Vengeance')) 'two seals'

# --- 6.234 Improved Scorch
$test = '6.234'
$blast = 'log|SPELL_DAMAGE;spell=Fire Blast;by=Igniter;to=Theramore Combat Dummy'
$good = @('0.00|ready|Igniter', '0.10|markstacks|now=0') + (Met 'select' 0.1 13) + "14.00|$blast;amount=700;crit=0;school=4" + (Met 'before 1' 13.1 14) + "22.00|$blast;amount=1080;crit=1;school=4" + (Met 'before 2' 14.1 22) +
    '24.00|markstacks|now=1' + '30.00|markstacks|now=5' + (Met 'five' 22 30) + "31.00|$blast;amount=815;crit=0;school=4" + (Met 'after 1' 30.1 31) + "39.00|$blast;amount=820;crit=0;school=4" + (Met 'after 2' 31.1 39) + (Met 'end' 39.1 40.1) + '40.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record, one critical'
ExpectFail '15% more' (Verdict ($good -replace 'amount=81\d', 'amount=710' -replace 'amount=820', 'amount=715')) 'no more damage'
ExpectFail 'Vulnerability five' (Verdict ((Before $good 29) + (Late 'five' 22.1 52) + '52.10|done|hits=0')) 'it stays at one'
ExpectSetup 'did not land' (Verdict ((Before $good 13.05) + (Late 'before 1' 13.1 27) + '27.00|setup|Fire Blast did not land' + '27.10|done|hits=0')) 'no Fire Blast'

# --- 6.240 Master of Subtlety
$test = '6.240'
$good = @('0.00|ready|Skulker', '0.10|buffs|names=', '0.10|sheet|low=200;high=300') + '13.00|buffs|names=Stealth' + (Met 'hide' 0.1 13) + '13.30|sheet|low=220;high=330' + (Met 'hidden' 13.1 21.1) + '22.00|buffs|names=' + (Met 'seen' 21.2 22) + '28.20|sheet|low=200;high=300' + (Met 'after' 22.1 31.1) + (Met 'end' 31.2 32.2) + '32.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'ten percent' (Verdict (Without $good '*sheet|low=220*')) 'no more damage'
ExpectFail 'while hidden' (Verdict ($good + '19.00|sheet|low=200;high=300')) 'it ends in Stealth'
ExpectFail 'six seconds' (Verdict ($good + '23.00|sheet|low=200;high=300')) 'gone at once'
ExpectFail 'six seconds' (Verdict (Without $good '28.20|sheet*')) 'it stays'

# --- 6.243 Shifter comes back from Moonglade
$test = '6.243-preparation'
$good = @('0.00|ready|Stances', '0.10|pet|name=none;health=0;max=0') + '13.00|pet|name=Shifter;health=100;max=8000' + (Met 'summon' 0.1 13) + (Met 'end' 13.1 18.1) + '18.20|done|hits=0' + '50.00|pet|name=none;health=0;max=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'beside the player' (Verdict ($good + '15.00|pet|name=none;health=0;max=0')) 'it is gone'
ExpectSetup 'not summoned' (Verdict (@('0.00|ready|Stances') + (Late 'summon' 0.1 30) + '30.00|setup|companion was not summoned' + '30.10|done|hits=0')) 'no companion'

# --- 6.243 Cyclone ever shorter
$test = '6.243'
$good = @('0.00|ready|Shifter', '0.10|marks|names=') + (Met 'no form' 0.1 13) + (Met 'select' 13.1 14) + '16.00|marks|names=Cyclone' + (Met 'first' 14.1 16) + '22.00|marks|names=' + (Met 'first ends' 16.1 22) +
    '24.00|marks|names=Cyclone' + (Met 'second' 22.1 24) + '27.00|marks|names=' + (Met 'second ends' 24.1 27) + '29.00|marks|names=Cyclone' + (Met 'third' 27.1 29) + '30.50|marks|names=' + (Met 'third ends' 29.1 30.5) +
    '32.50|log|SPELL_MISSED;spell=Cyclone;by=Shifter;to=Theramore Combat Dummy;how=IMMUNE' + (Met 'immune' 30.6 32.5) + (Met 'pause' 32.6 52.6) + '54.50|marks|names=Cyclone' + (Met 'anew' 52.7 54.5) + '60.50|marks|names=' + (Met 'anew ends' 54.6 60.5) + '60.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Cyclone 2 lasts' (Verdict ($good -replace '^27.00\|marks.*', '30.00|marks|names=' -replace '^29.00\|marks.*', '30.20|marks|names=Cyclone')) 'the second as long as the first'
ExpectFail 'immune' (Verdict ((Before $good 30.55) + (Late 'immune' 30.6 44.6) + '44.70|done|hits=0')) 'never immune'
ExpectFail '6 again' (Verdict ($good -replace '^60.50\|marks.*', '56.00|marks|names=')) 'still short'
ExpectSetup 'Cyclone missed' (Verdict ((Before $good 22.05) + '24.00|log|SPELL_MISSED;spell=Cyclone;by=Shifter;to=Theramore Combat Dummy;how=RESIST' + (Late 'second' 22.1 36) + '36.10|done|hits=0')) 'a resist'

# --- 6.244 Lifebloom, and 6.284 from form to form
$test = '6.244'
$self = 'by=Shifter;to=Shifter'
$good = @('0.00|ready|Shifter', '0.10|powertype|kind=0', '0.10|buffs|names=', '0.10|charges1|now=0') + (Met 'no form' 0.1 0.1) + (Met 'bare' 0.1 10) + (Met 'wounded' 10.1 13) + '14.00|charges1|now=1' + '14.00|buffs|names=Lifebloom' + (Met 'one' 13.1 14) +
    "15.00|log|SPELL_PERIODIC_HEAL;spell=Lifebloom;$self;amount=50" + (Met 'tick' 14.1 16.4) + '16.50|charges1|now=2' + '18.10|charges1|now=3' + (Met 'three' 16.5 18.1) + "20.00|log|SPELL_PERIODIC_HEAL;spell=Lifebloom;$self;amount=150" +
    '25.10|charges1|now=0' + '25.10|buffs|names=' + "25.10|log|SPELL_HEAL;spell=Lifebloom;$self;amount=800;crit=0" + (Met 'blooms' 18.2 25.1) + (Met 'after' 25.2 26.2) + '27.00|buffs|names=Lifebloom' + (Met 'last' 26.3 27) + '28.00|buffs|names=' + (Met 'away' 27.1 28) + (Met 'nothing' 28.1 30.6) +
    (Met 'select' 30.7 31) + '32.00|powertype|kind=1' + (Met 'bear' 31.1 32) + (Met 'pause' 32.1 34.1) + '34.60|powertype|kind=3' + (Met 'cat' 34.2 34.6) + (Met 'pause again' 34.7 36.7) + '37.20|powertype|kind=0' + '37.30|log|SPELL_DAMAGE;spell=Moonfire;by=Shifter;to=Theramore Combat Dummy;amount=300;crit=0' + (Met 'moonfire' 36.8 37.3) + (Met 'end' 37.4 38.4) + '38.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'three times' (Verdict ($good -replace 'amount=150', 'amount=50')) 'the stack does not heal more'
ExpectFail '600 or more' (Verdict (Without $good '*SPELL_HEAL;*')) 'no bloom'
ExpectSetup 'all its health' (Verdict ((Before $good 10.05) + (Late 'wounded' 10.1 25) + '25.10|setup|the druid has all its health' + '25.20|done|hits=0')) 'nothing to heal'
ExpectFail 'clicked away' (Verdict ($good + "28.10|log|SPELL_HEAL;spell=Lifebloom;$self;amount=800;crit=0")) 'a bloom for nothing'
ExpectFail 'grows to three' (Verdict ((Before $good 16.45) + (Late 'three' 16.5 31) + '31.10|done|hits=0')) 'it does not grow'
ExpectFail 'bear to cat' (Verdict ((Before $good 34.15) + "34.30|error|You can't do that while shapeshifted." + (Late 'cat' 34.2 40.2) + '40.30|done|hits=0')) 'refused'
ExpectFail 'Moonfire is cast' (Verdict ((Before $good 36.75) + "37.00|error|You can't do that while shapeshifted." + (Late 'moonfire' 36.8 46.8) + '46.90|done|hits=0')) 'refused in the cat'

Expect 'INCONCLUSIVE' (Verdict ((Before $good 36.75) + '37.00|error|Not enough mana' + (Late 'moonfire' 36.8 46.8) + '46.90|done|hits=0')) 'no mana left for Moonfire'

# --- 6.245 Curse of Agony
$test = '6.245'
function Agony([int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; "$(20 + 2 * $i).00|log|SPELL_PERIODIC_DAMAGE;spell=Curse of Agony;by=Demonist;to=Young Stranglethorn Tiger;amount=$amount;crit=0;school=32" } }
$frame = @('0.00|ready|Demonist') + (Met 'load' 0.1 14.1) + (Met 'alone' 14.2 15) + (Met 'select' 15.1 18) + '20.00|marks|names=Curse of Agony' + (Met 'curse' 18.1 20) + (Met 'ticks' 20.1 45.6) + '45.70|done|hits=0'
$rising = @(14) * 4 + @(27) * 4 + @(41) * 4
Expect 'PASS' (Verdict ($frame + (Agony $rising))) 'good record'
ExpectFail 'do half' (Verdict ($frame + (Agony (@(27) * 12)))) 'always the same'
ExpectFail 'one and a half' (Verdict ($frame + (Agony (@(14) * 4 + @(27) * 8)))) 'the last not more'
ExpectFail 'Twelve ticks' (Verdict ($frame + (Agony $rising[0..9]))) 'two too few'
Expect 'PASS' (Verdict ($frame + ((Agony $rising) -replace '^(24.*)amount=14;', '$1amount=10;resisted=4;'))) 'partly resisted'

# --- 6.283 turned away
$test = '6.283'
$good = @('0.00|ready|Spellhaste') + (Met 'select' 0.1 13) + '17.00|log|SPELL_DAMAGE;spell=Fireball;by=Spellhaste;to=Theramore Combat Dummy;amount=900;crit=0;school=4' + (Met 'lands' 13.1 17) + (Met 'pause' 17.1 21.1) + (Met 'again' 21.2 21.7) +
    '24.20|error|Target needs to be in front of you' + (Met 'refused' 21.8 24.2) + (Met 'end' 24.3 26.8) + '26.90|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'spell fails' (Verdict ((Before $good 21.75) + '25.00|log|SPELL_DAMAGE;spell=Fireball;by=Spellhaste;to=Theramore Combat Dummy;amount=900;crit=0;school=4' + (Late 'refused' 21.8 28.8) + (Met 'end' 28.9 31.4) + '31.50|done|hits=0')) 'it lands behind the back'
ExpectSetup 'turning itself' (Verdict ((Before $good 21.75) + '22.00|cast|interrupted;spell=Fireball' + (Late 'refused' 21.8 28.8) + '28.90|done|hits=0')) 'the cast broke off'

# --- 6.216 a second sheep
$test = '6.216'
$good = @('0.00|ready|Sheepish') + (Met 'select' 0.1 13) + '15.00|marks|names=Polymorph' + (Met 'first' 13.1 15) + '16.00|marks|names=' + (Met 'other' 15.1 16) + '18.00|marks|names=Polymorph' + (Met 'second' 16.1 18) + '18.50|marks|names=' + (Met 'back' 18.1 18.5) + (Met 'free' 18.6 18.8) +
    '22.00|log|SWING_DAMAGE;spell=Attack;by=Young Forest Bear;to=Sheepish;amount=5;crit=0' + (Met 'comes' 18.9 22) + '22.50|marks|names=Polymorph' + (Met 'look' 22.1 22.5) + (Met 'end' 22.6 23.6) + '23.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'itself again' (Verdict ((Before $good 18.45) + (Met 'back' 18.1 18.5) + (Late 'free' 18.6 21.6) + (Late 'comes' 21.7 36.7) + '36.80|done|hits=0')) 'two sheep'
ExpectFail 'comes for the mage' (Verdict ((Before $good 18.85) + (Late 'comes' 18.9 33.9) + '34.00|done|hits=0')) 'it stands still'
ExpectFail 'still a sheep' (Verdict ($good -replace '^22.50\|marks.*', '22.50|marks|names=')) 'the second is free too'
ExpectSetup 'over before' (Verdict ($good -replace '^15\|met\|first', '0.5|met|first')) 'twenty seconds between them'

# --- 6.258 the Water Elemental
$test = '6.258'
$good = @('0.00|ready|Pyromancer', '0.10|pet|name=none;health=0;max=0') + (Met 'select' 0.1 13) + '14.00|pet|name=Water Elemental;health=100;max=3000' + '14.00|petbar|level=70;names=Waterbolt/Freeze' + (Met 'summon' 13.1 14) +
    '18.00|ally|SPELL_DAMAGE;spell=Waterbolt;by=Water Elemental;to=Theramore Combat Dummy;amount=400' + (Met 'bolt' 14.1 18) + '59.00|pet|name=none;health=0;max=0' + (Met 'gone' 18.1 59) + (Met 'end' 59.1 60.1) + '60.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'on its bar' (Verdict ((Before $good 13.05) + (Late 'summon' 13.1 28.1) + '28.20|done|hits=0')) 'no elemental'
ExpectFail 'Waterbolts' (Verdict ((Before $good 14.05) + (Late 'bolt' 14.1 34.1) + '59.00|pet|name=none;health=0;max=0' + (Met 'gone' 34.2 59) + '59.10|done|hits=0')) 'it does nothing'
ExpectFail '45 seconds' (Verdict ((Before $good 18.05) + (Late 'gone' 18.1 78.1) + '78.20|done|hits=0')) 'it stays'
ExpectFail '45 seconds' (Verdict ($good + '40.00|pet|name=none;health=0;max=0')) 'gone too soon'

# --- 6.227 Combustion
$test = '6.227'
$scorch = 'SPELL_DAMAGE;spell=Scorch;by=Igniter;to=Theramore Combat Dummy'
$ignite = 'SPELL_PERIODIC_DAMAGE;spell=Ignite;by=Igniter;to=Theramore Combat Dummy;amount=44;crit=0'
$good = @('0.00|ready|Igniter', '0.10|charges1|now=0', '0.10|buffs|names=', '0.10|cooldown2|tenths=0', '0.10|rage|now=2000') + (Met 'select' 0.1 13) + '14.00|buffs|names=Combustion' + '14.00|charges1|now=1' + (Met 'combustion' 13.1 14) +
    "16.00|log|$scorch;amount=146;crit=0" + '16.00|charges1|now=2' + '16.05|rage|now=1900' + "18.00|log|$scorch;amount=219;crit=1" + '18.05|rage|now=1830' + "20.00|log|$ignite" + '20.00|charges1|now=3' + "22.00|log|$scorch;amount=219;crit=1" + '22.05|rage|now=1760' +
    "24.00|log|$ignite" + "26.00|log|$scorch;amount=219;crit=1" + '26.05|rage|now=1690' + '26.10|buffs|names=' + '26.10|charges1|now=0' + '26.10|cooldown2|tenths=1800' + (Met 'over' 14.1 26.1) + (Met 'burns' 26.2 31.2) + '31.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'grows' (Verdict (Without $good '*|charges1|now=[23]')) 'it stays at one'
ExpectFail 'three critical' (Verdict ($good -replace '^22.00(.*)crit=1', '22.00$1crit=0')) 'two are enough'
ExpectFail 'three critical' (Verdict ((Before $good 26.08) + (Late 'over' 14.1 74.1) + '74.20|done|hits=0')) 'it never ends'
ExpectFail 'cooldown begins' (Verdict ($good + '14.10|cooldown2|tenths=1800')) 'the cooldown runs from the begin'
ExpectFail 'burns on' (Verdict (Without $good '*spell=Ignite;*')) 'no Ignite'
ExpectFail 'mana back' (Verdict ($good -replace 'now=1760', 'now=1730' -replace 'now=1690', 'now=1660')) 'one gives nothing'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'rage\|now=\d+', 'rage|now=1')) 'no cost seen'

# --- 6.228 Vampiric Embrace and Vampiric Touch
$test = '6.228'
$tick = 'log|SPELL_PERIODIC_DAMAGE;spell=Shadow Word: Pain;by=Embracer;to=Young Stranglethorn Tiger;amount=120;crit=0;school=32'
$good = @('0.00|ready|Embracer', '0.10|rage|now=2000', '0.10|own|health=1500') + (Met 'load' 0.1 14.1) + (Met 'select' 14.2 15) + (Met 'pain' 15.1 16) + (Met 'touch' 16.1 18) + '24.00|own|health=1200' + (Met 'wounded' 18.1 24) + (Met 'embrace' 24.1 25) +
    "26.00|$tick" + '26.10|own|health=1218' + '26.10|rage|now=2006' + "29.00|$tick" + '29.10|own|health=1236' + '29.10|rage|now=2012' + "32.00|$tick" + '31.00|own|health=1200' + '32.10|own|health=1218' + '32.10|rage|now=2018' + (Met 'more' 25.1 33.1) + '33.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'heals the priest' (Verdict (Without $good '29.10|own*')) 'one tick heals nothing'
ExpectFail '15 percent' (Verdict ($good -replace 'health=1218', 'health=1230' -replace 'health=1236', 'health=1260')) 'a quarter'
Expect 'PASS' (Verdict (($good -replace '^29.10.own.*', '29.10|own|health=1206') + '29.05|log|SWING_DAMAGE;spell=Attack;by=Young Stranglethorn Tiger;to=Embracer;amount=30;crit=0')) 'a blow at the same time does not count'
ExpectFail 'gives mana' (Verdict (Without $good '*|rage|now=201?')) 'no mana'
Expect 'INCONCLUSIVE' (Verdict (Without $good '29.*')) 'too few ticks'

# --- 6.230 Judgement of Wisdom and of Light
$test = '6.230'
$blows = @(0..15 | ForEach-Object { "$(26 + $_ * 3.6)|log|SWING_DAMAGE;spell=Attack;by=Commander;to=Theramore Combat Dummy;amount=900;crit=0" })
$good = @('0.00|ready|Commander', '0.10|marks|names=', '0.10|rage|now=2900') + (Met 'select' 0.1 13) + '14.00|buffs|names=Seal of Wisdom' + (Met 'wisdom' 13.1 14) + '15.00|marks|names=Judgement of Wisdom' + '15.00|rage|now=2400' + (Met 'judged' 14.1 15) + $blows +
    '29.70|rage|now=2474' + '36.90|rage|now=2548' + (Met 'strike' 15.1 75.1) + (Met 'light' 75.2 77) + '80.00|marks|names=Judgement of Light' + (Met 'other' 77.1 80) + (Met 'end' 80.1 81.1) + '81.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'on the dummy' (Verdict ((Before $good 14.05) + (Late 'judged' 14.1 39.1) + '39.20|done|hits=0')) 'no Judgement'
ExpectFail 'It stays' (Verdict ($good + '35.00|marks|names=')) 'it runs out'
Expect 'PASS' (Verdict ($good + '66.00|marks|names=')) 'the dummy was beaten after ten thousand damage'
ExpectFail 'give mana' (Verdict (Without $good '*|rage|now=2[45][74]?')) 'no mana'
ExpectFail 'takes its place' (Verdict ($good -replace 'names=Judgement of Light', 'names=Judgement of Wisdom/Judgement of Light')) 'both stay'

# --- 6.239 Shadowform
$test = '6.239'
$blast = 'log|SPELL_DAMAGE;spell=Mind Blast;by=Embracer;to=Young Stranglethorn Tiger'
$good = @('0.00|ready|Embracer', '0.10|buffs|names=') + (Met 'load' 0.1 14.1) + (Met 'select' 14.2 15) + "17.00|$blast;amount=356;crit=0;school=32" + (Met 'before' 15.1 17) + '19.00|buffs|names=Shadowform' + (Met 'form' 17.1 19) + "26.00|$blast;amount=409;crit=0;school=32" + (Met 'after' 19.1 26) + (Met 'end' 26.1 27.1) + '27.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '15% more' (Verdict ($good -replace 'amount=409', 'amount=356')) 'the form does nothing'
Expect 'PASS' (Verdict ($good -replace 'amount=409;crit=0', 'amount=614;crit=1')) 'a critical one'
ExpectSetup 'no Shadowform' (Verdict ((Before $good 17.05) + (Late 'form' 17.1 29.1) + '29.20|setup|no Shadowform' + '29.20|done|hits=0')) 'the form does not come'

# --- 6.241 the damage of a spell
$test = '6.241'
function Fireballs([int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; "$(14 + 2 * $i).00|log|SPELL_DAMAGE;spell=Fireball;by=Sheepish;to=Young Forest Bear;amount=$amount;crit=0;school=4" } }
$frame = @('0.00|ready|Sheepish') + (Met 'select' 0.1 14) + (Met 'burn' 14.1 32) + (Met 'end' 32.1 33.1) + '33.20|done|hits=0'
Expect 'PASS' (Verdict ($frame + (Fireballs 16, 20, 24, 19, 21, 18))) 'good record'
ExpectFail 'They differ' (Verdict ($frame + (Fireballs 18, 18, 18, 18, 18, 18))) 'always the average'
ExpectFail 'within 16' (Verdict ($frame + (Fireballs 16, 20, 25, 19, 21, 18))) 'too much'
ExpectFail 'within 16' (Verdict ($frame + (Fireballs 16, 20, 15, 19, 21, 18))) 'the level does not count'
Expect 'PASS' (Verdict ($frame + ((Fireballs 16, 20, 24, 19, 21, 18) -replace 'amount=24;crit=0', 'amount=36;crit=1'))) 'a critical one'
ExpectSetup 'only 3' (Verdict ($frame + (Fireballs 16, 20, 24))) 'too few'

# --- 6.248 conjured water and bread
$test = '6.248'
$good = @('0.00|ready|Igniter', '0.10|bag|i8077=0;i1487=0') + (Met 'load' 0.1 14.1) + '17.00|bag|i8077=2;i1487=0' + (Met 'water' 14.2 17) + (Met 'pause' 17.1 19.1) + '22.00|bag|i8077=2;i1487=2' + (Met 'food' 19.2 22) + (Met 'end' 22.1 24.1) + '24.20|done|hits=0' + '50.00|bag|i8077=0;i1487=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Conjure Food' (Verdict (Without $good '22.00|bag*')) 'no bread'
ExpectFail 'Conjure Water' (Verdict ($good -replace 'i8077=2', 'i8077=0')) 'no water'

# --- 6.256 Shadowfiend
$test = '6.256'
$blows = @(0..6 | ForEach-Object { "$(26 + $_ * 1.5)|ally|SWING_DAMAGE;spell=Attack;by=Shadowfiend;to=Theramore Combat Dummy;amount=100"; "$(26.1 + $_ * 1.5)|rage|now=$(3250 + 250 * $_)" })
$good = @('0.00|ready|Innerfocus', '0.10|pet|name=none;health=0;max=0', '0.10|rage|now=4000') + (Met 'select' 0.1 13) + '22.00|rage|now=3000' + (Met 'spend' 13.1 22.1) + '24.00|pet|name=Shadowfiend;health=100;max=2000' + (Met 'summon' 22.2 24) + $blows + '39.00|pet|name=none;health=0;max=0' + (Met 'gone' 24.1 39) + (Met 'end' 39.1 40.1) + '40.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Shadowfiend comes' (Verdict ((Before $good 22.15) + (Late 'summon' 22.2 34.2) + '34.30|done|hits=0')) 'nobody comes'
ExpectFail 'strikes the dummy' (Verdict (Without $good '*|ally|*')) 'it does nothing'
Expect 'PASS' (Verdict ($good -replace 'rage\|now=(4000|4[0-9]+)', 'rage|now=4000')) 'the mana is full after three blows'
ExpectFail 'gives mana' (Verdict (Without $good '*|rage|now=3[57]*')) 'two blows give nothing'
ExpectFail '15 seconds' (Verdict ((Before $good 38.9) + (Late 'gone' 24.1 49.1) + '49.20|done|hits=0')) 'it stays'

# --- 6.282 the wrong stance
$test = '6.282'
$good = @('0.00|ready|Execute', '0.10|marks|names=') + (Met 'select' 0.1 12) + (Met 'away' 12.1 13) + '14.00|stance|form=2;active=Defensive Stance' + (Met 'defensive' 13.1 14) + '15.00|error|Must be in Battle Stance' + (Met 'charge' 14.1 15) + (Met 'near' 15.1 16) + (Met 'rage' 16.1 23.1) + '24.00|error|Must be in Battle Stance, Berserker Stance' + (Met 'hamstring' 23.2 24) +
    '26.00|stance|form=1;active=Battle Stance' + (Met 'battle' 24.1 26) + '30.00|cast|succeeded;spell=Hamstring' + '30.10|marks|names=Hamstring' + (Met 'works' 26.1 30.1) + (Met 'end' 30.2 31.2) + '31.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Charge is refused' (Verdict ((Before $good 14.05) + '14.50|cast|succeeded;spell=Charge' + (Late 'charge' 14.1 22.1) + '22.20|done|hits=0')) 'it charges'
ExpectFail 'Hamstring too' (Verdict ($good + '23.50|cast|succeeded;spell=Hamstring')) 'it lands in the wrong stance'
ExpectFail 'Hamstring works' (Verdict ((Before $good 26.05) + (Late 'works' 26.1 66.1) + '66.20|done|hits=0')) 'refused in the right stance'

# --- 6.235 Hunter's Mark
$test = '6.235'
$shots = @(0..15 | ForEach-Object { "$(16 + $_ * 3)|log|RANGE_DAMAGE;spell=Auto Shot;by=Marksman;to=Theramore Combat Dummy;amount=300;crit=0" }) + @(0..20 | ForEach-Object { "$(70 + $_ * 3)|log|RANGE_DAMAGE;spell=Auto Shot;by=Marksman;to=Theramore Combat Dummy;amount=335;crit=0" })
$good = @('0.00|ready|Marksman', '0.10|marks|names=') + (Met 'select' 0.1 13) + (Met 'shot' 13.1 16) + (Met 'without' 16.1 66.1) + "67.00|marks|names=Hunter's Mark" + (Met 'mark' 66.2 67) + (Met 'with' 67.1 137.1) + '137.20|done|hits=0' + $shots
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'do more' (Verdict ($good -replace 'amount=335', 'amount=301')) 'the mark does nothing'
$dead = @(($good -replace 'amount=300', 'amount=600' -replace 'amount=335', 'amount=670') + '88.00|marks|names=' + '89.00|marks|names=Hunter''s Mark' | Sort-Object { [double]::Parse(($_ -split '\|')[0], [cultureinfo]::InvariantCulture) })
Expect 'PASS' (Verdict $dead) 'the dummy was beaten and marked again'
Expect 'INCONCLUSIVE' (Verdict (Without $dead '89.00|marks*')) 'too few shots with the mark'
ExpectFail 'and stays' (Verdict ($good + '89.00|marks|names=')) 'it goes away'
ExpectFail 'on the dummy' (Verdict ((Before ($good | Sort-Object { [double] ($_ -split '\|')[0] }) 66.15) + (Late 'mark' 66.2 78.2) + '78.30|done|hits=0')) 'no mark'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*;amount=335*')) 'too few shots'

# --- 6.306 Sunder Armor can be avoided
$test = '6.306'
$sunder = 'cast|succeeded;spell=Sunder Armor'; $missed = 'log|SPELL_MISSED;spell=Sunder Armor;by=Sunderer;to=Quillfang Ravager;how=DODGE'
$good = @('0.00|ready|Sunderer', '0.10|markstacks|now=0', '0.10|rage|now=0') + (Met 'select' 0.1 13) + '16.00|log|SWING_DAMAGE;spell=Attack;by=Sunderer;to=Quillfang Ravager;amount=900;crit=0' + '16.00|rage|now=40' + (Met 'blow' 13.1 16) +
    "18.00|$sunder" + '18.10|markstacks|now=1' + '18.10|rage|now=25' + "20.00|$sunder" + "20.00|$missed" + '20.10|rage|now=22' + (Met 'avoided' 16.1 20) + (Met 'end' 20.1 21.6) + '21.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'out of range on' (Verdict ($good + '19.00|error|Out of range.')) 'too far up the slope'
ExpectSetup 'behind' (Verdict ((Before $good 16.05) + '30.00|error|Target needs to be in front of you.' + (Late 'front' 16.1 61.1) + '61.10|setup|the ravager stays behind the warrior' + '61.20|done|hits=0')) 'walked past the ravager'
ExpectFail 'No stack' (Verdict ($good + '20.20|markstacks|now=2')) 'a stack all the same'
ExpectFail 'rage comes back' (Verdict ($good -replace 'rage\|now=22', 'rage|now=10')) 'the rage is gone'
ExpectFail 'now and then' (Verdict ((Before $good 16.05) + (18..60 | ForEach-Object { "$_.00|$sunder" }) + (Late 'avoided' 16.1 146.1) + '146.20|done|hits=0')) 'it always lands'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 16.05) + (18..24 | ForEach-Object { "$_.00|$sunder" }) + (Late 'avoided' 16.1 146.1) + '146.20|done|hits=0')) 'too few casts'
Expect 'INCONCLUSIVE' (Verdict ($good + '20.10|log|SWING_DAMAGE;spell=Attack;by=Sunderer;to=Quillfang Ravager;amount=900;crit=0')) 'a blow at the same time'
$twice = $good + '20.10|log|SWING_DAMAGE;spell=Attack;by=Sunderer;to=Quillfang Ravager;amount=900;crit=0' + "25.00|$missed" + '25.10|rage|now=19'
Expect 'PASS' (Verdict $twice) 'the second time without a blow'
ExpectFail 'rage comes back' (Verdict ($twice -replace '25.10\|rage\|now=19', '25.10|rage|now=7')) 'the second time the rage is gone'

# A blow each time: the Sunder Armors that land show what the blow gives. 7 less when it lands, 12 come back.
function Blows([int] $after) {
    $blow = 'log|SWING_DAMAGE;spell=Attack;by=Sunderer;to=Quillfang Ravager;amount=250;crit=0'
    (Before $good 16.05) + "18.00|$sunder" + "18.00|$blow" + '18.05|rage|now=33' + "20.00|$sunder" + "20.00|$blow" + '20.05|rage|now=26' + "22.00|$sunder" + "22.00|$blow" + '22.05|rage|now=20' +
        "24.00|$sunder" + "24.00|$missed" + "24.00|$blow" + "24.05|rage|now=$after" + (Met 'avoided' 16.1 24) + (Met 'end' 24.1 25.6) + '25.70|done|hits=0'
}
Expect 'PASS' (Verdict (Blows 25)) 'most comes back, with a blow'
ExpectFail 'rage comes back' (Verdict (Blows 13)) 'nothing comes back, with a blow'
ExpectFail 'rage comes back' (Verdict (Blows 17)) 'a little comes back, with a blow'
Expect 'INCONCLUSIVE' (Verdict (Blows 20)) 'half of it: no answer'

# --- the wrong way: 6.306 of 27 December walked past its enemy
$away = @(150, 152, 154 | ForEach-Object { "$_.00|error|You are facing the wrong way!" })
$fails = (Before $good 16.05) + (18..60 | ForEach-Object { "$_.00|$sunder" }) + (Late 'avoided' 16.1 146.1) + '156.20|done|hits=0'
Expect 'FAIL' (Verdict $fails) 'it always lands, and it faces the right way'
ExpectSetup 'faced the wrong way: 3' (Verdict ($fails + $away)) 'lost to the end'
Expect 'FAIL' (Verdict ($fails + $away[0..1])) 'twice can be chance'
Expect 'FAIL' (Verdict ($fails + $away + '156.00|log|SWING_DAMAGE;spell=Attack;by=Sunderer;to=Quillfang Ravager;amount=900;crit=0')) 'it turned back and struck again'
ExpectSetup 'faced the wrong way' (Verdict ($fails + $away + '156.00|log|SWING_DAMAGE;spell=Attack;by=Quillfang Ravager;to=Sunderer;amount=90;crit=0')) 'only the enemy strikes'
Expect 'PASS' (Verdict ($good + $away)) 'what passed stays passed'
if ((Verdict ($good + $away)).WrongWay -ne 3) { throw 'the wrong way is not counted' }
. (Join-Path $PSScriptRoot 'facing.ps1')
$bad = 'S2C SMSG_ATTACKSWING_BADFACING 0'
if ((StepsBack 0 @('S2C SMSG_MONSTER_MOVE 40')) -ne 0 -or (StepsBack 0 @($bad)) -ne 3 -or (StepsBack 1 @()) -ne 1 -or (StepsBack 1 @($bad)) -ne 3) { throw 'steps back' }
if (!(MayTurn @{} @{ Keys = @('F6', 'S:300', 'F9') }) -or (MayTurn @{} @{ Keys = @('A:150', 'F9') }) -or (MayTurn @{ Facing = $false } @{ Keys = @('F6') }) -or (MayTurn @{} $null)) { throw 'may turn' }
$cases += 3

# --- 6.397 to 6.399: two clients, each with a record of its own
$test = '6.397-a'
$said = '96.00|talk|kind=say;from=Orcspeaker;language=Orcish;text=Lok tar. The road was long.'; $cried = '99.00|talk|kind=yell;from=Orcspeaker;language=Orcish;text=I hear you well enough!'
$start = @('0.00|ready|Commoner') + (Met 'say' 0.1 85) + (Met 'yell' 85.1 92)
$good = $start + $said + $cried + (Met 'say heard' 92.1 96) + (Met 'yell heard' 96.1 99) + (Met 'end' 99.1 105.1) + '105.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'word for word' (Verdict ($good -replace 'text=Lok tar. The road', 'text=Kek bur. Mak gosh')) 'the words of a language that is not known'
ExpectFail 'yells' (Verdict ($start + $said + (Met 'say heard' 92.1 96) + (Late 'yell heard' 96.1 126) + '126.10|done|hits=0')) 'no yell'
ExpectSetup 'own words' (Verdict (@('0.00|ready|Commoner') + (Late 'say' 0.1 200) + '200.00|setup|the own words did not come' + '200.10|done|hits=0')) 'the own words'

$test = '6.397-b'
$good = @('0.00|ready|Orcspeaker') + (Met 'ready' 0.1 17.1) + '20.00|talk|kind=say;from=Commoner;language=Common;text=Well met. The ale here is good.' + '27.00|talk|kind=yell;from=Commoner;language=Common;text=Can you hear me from over there?' +
    (Met 'say heard' 17.2 20) + (Met 'yell heard' 20.1 27) + (Met 'say' 27.1 29) + (Met 'yell' 29.1 31) + (Met 'end' 31.1 37.1) + '37.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'word for word' (Verdict ($good -replace 'The ale here', 'Ver ash hir')) 'other words'
ExpectFail 'yells' (Verdict ($good -replace 'over there', 'ver ther')) 'another yell'

$test = '6.398-a'
$good = @('0.00|ready|Commoner', '0.10|member|name=none;health=0;max=0') + (Met 'group' 0.1 90) + '90.00|member|name=Orcspeaker;health=619;max=619' + (Met 'talk' 90.1 93) + '97.00|talk|kind=party;from=Orcspeaker;language=;text=Blood and thunder, friend.' +
    (Met 'heard' 93.1 97) + (Met 'stay' 97.1 103.1) + (Met 'end' 103.2 106.2) + '106.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'group window' (Verdict (@('0.00|ready|Commoner', '0.10|member|name=none;health=0;max=0') + (Late 'group' 0.1 230) + '230.10|done|hits=0')) 'no group'
ExpectFail 'in the group$' (Verdict ($good -replace 'Blood and thunder', 'Zug zug aka magosh')) 'other words'

$test = '6.398-b'
$good = @('0.00|ready|Orcspeaker', '0.10|member|name=none;health=0;max=0') + (Met 'ready' 0.1 17.1) + '19.00|talk|kind=invite;from=Commoner' + (Met 'asked' 17.2 19) + (Met 'group' 19.1 21) + '21.00|member|name=Commoner;health=347;max=347' +
    '25.00|talk|kind=party;from=Commoner;language=;text=Glad to have you with us.' + (Met 'heard' 21.1 25) + (Met 'talk' 25.1 27) + (Met 'end' 27.1 30.1) + '30.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'invitation' (Verdict (@('0.00|ready|Orcspeaker') + (Met 'ready' 0.1 17.1) + (Late 'asked' 17.2 57.2) + '57.30|done|hits=0')) 'no invitation'
ExpectFail 'group window' (Verdict (@('0.00|ready|Orcspeaker') + (Met 'ready' 0.1 17.1) + '19.00|talk|kind=invite;from=Commoner' + (Met 'asked' 17.2 19) + (Late 'group' 19.1 39.1) + '39.20|done|hits=0')) 'the group does not come'

$test = '6.399-a'
$good = @('0.00|ready|Commoner', '0.10|member|name=none;health=0;max=0') + (Met 'group' 0.1 90) + '90.00|member|name=Orcspeaker;health=619;max=619' + '100.00|member|name=Orcspeaker;health=241;max=619' + (Met 'select' 90.1 101) +
    '103.50|log|SPELL_HEAL;spell=Flash Heal;by=Commoner;to=Orcspeaker;amount=205;crit=0' + '103.60|member|name=Orcspeaker;health=446;max=619' + (Met 'heal' 101.1 103.5) + (Met 'stay' 103.6 108.6) + (Met 'end' 108.7 111.7) + '111.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'health=446', 'health=458')) 'with a bit that comes by itself'
ExpectFail 'works on' (Verdict (Without ($good -replace '103.60\|member.*', '103.60|error|Invalid target') '*SPELL_HEAL*')) 'refused'
ExpectFail 'by that amount' (Verdict (Without $good '103.60|member*')) 'the bar stays'
ExpectFail 'by that amount' (Verdict ($good -replace 'health=446', 'health=619')) 'another amount'
ExpectSetup 'no group' (Verdict (@('0.00|ready|Commoner') + (Late 'group' 0.1 230) + '230.00|setup|no group, see 6.398' + '230.10|done|hits=0')) 'no group'

$test = '6.399-b'
$good = @('0.00|ready|Orcspeaker', '0.10|own|health=619') + (Met 'ready' 0.1 17.1) + '19.00|talk|kind=invite;from=Commoner' + (Met 'asked' 17.2 19) + (Met 'group' 19.1 21) + '21.50|own|health=485' + '23.80|own|health=363' + '26.10|own|health=241' +
    (Met 'tapped' 21.1 27.6) + '32.00|log|SPELL_HEAL;spell=Flash Heal;by=Commoner;to=Orcspeaker;amount=205;crit=0' + '32.10|own|health=446' + (Met 'healed' 27.7 32) + (Met 'end' 32.1 35.1) + '35.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'arrives' (Verdict (@($good | Where-Object { [double]::Parse($_.Split('|')[0], [cultureinfo]::InvariantCulture) -lt 27.65 }) + (Late 'healed' 27.7 72.7) + '72.80|done|hits=0')) 'no heal'
ExpectFail 'by that amount' (Verdict (Without $good '32.10|own*')) 'the health stays'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'own\|health=(485|363|241)', 'own|health=600')) 'no Life Tap'

# --- 6.402 full bags
$test = '6.402'
$good = @('0.00|ready|Fullbagger', '0.10|room|free=0', '0.10|bag|i6265=16', '0.10|xp|now=100;max=50000;level=36') + (Met 'select' 0.1 14) + (Met 'pull' 20 24) + (Met 'curse' 24.1 25) + (Met 'weaken' 25.1 40) + '40.50|bars|spell=Drain Soul;channel=1;ends=1500' +
    (Met 'die' 40.1 48) + '48.00|death|Young Stranglethorn Tiger' + '48.05|error|Inventory is full.' + '48.10|xp|now=350;max=50000;level=36' + '48.10|bars|spell=none' + (Met 'end' 48.1 50.1) + '50.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'bags are full' (Verdict (Without $good '*error*')) 'no message (D-62)'
ExpectFail 'No Soul Shard' (Verdict ($good + '48.20|bag|i6265=17')) 'a shard all the same'
ExpectFail 'experience' (Verdict (Without $good '48.10|xp*')) 'no experience'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'free=0', 'free=1')) 'a free place'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'spell=Drain Soul', 'spell=Shadow Bolt')) 'another death'

# --- 6.223 the totems of fire
$test = '6.223'
function Burn([double] $at, [string] $by, [int] $amount) { ('{0:0.00}' -f $at).Replace(',', '.') + "|ally|SPELL_DAMAGE;spell=Attack;by=$by;to=Hulking Mountain Lion;amount=$amount;crit=0" }
$frame = @('0.00|ready|Emberhorn', '0.10|xp|now=100;max=50000;level=36') + (Met 'select' 0.1 14) + (Met 'searing' 30 33) + (Met 'shoots' 33.1 45.1) + (Met 'magma' 45.2 48) + (Met 'die' 48.1 80) + '80.00|death|Hulking Mountain Lion' + '80.10|xp|now=350;max=50000;level=36' + (Met 'end' 80.1 82.1) + '82.20|done|hits=0'
$sear = @(0..5 | ForEach-Object { Burn (33 + 2.1 * $_) 'Searing Totem III' 22 }); $heat = @(0..8 | ForEach-Object { Burn (48 + 1.9 * $_) 'Magma Totem II' 37 }) + @(0..6 | ForEach-Object { Burn (68.5 + 1.9 * $_) 'Magma Totem II' 37 })
$good = $frame + $sear + $heat
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'every few seconds' (Verdict ($frame + $sear[0] + $heat)) 'one shot'
ExpectFail 'every two seconds' (Verdict ($frame + $sear + @(0..4 | ForEach-Object { Burn (48 + 4 * $_) 'Magma Totem II' 37 }) + (Burn 79.9 'Magma Totem II' 37))) 'too slow'
ExpectFail 'experience' (Verdict (Without $good '80.10|xp*')) 'no experience'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '80.10|xp*') -replace 'level=36', 'level=45')) 'the lion is gray: nobody gets experience for it'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '80.10|xp*') + '79.90|log|SWING_DAMAGE;spell=Attack;by=Emberhorn;to=Hulking Mountain Lion;amount=50;crit=0')) 'the shaman struck too'
Expect 'INCONCLUSIVE' (Verdict ($good + '50.00|log|SWING_DAMAGE;spell=Attack;by=Young Panther;to=Emberhorn;amount=50;crit=0')) 'another animal'

# --- 6.342 Eye of Gruul
$test = '6.342'
$good = @('0.00|ready|Trancer', '0.10|buffs|names=', '0.10|rage|now=4515') + (Met 'luck' 0.1 95) + '94.90|buffs|names=Renew/Healing Trance' + '95.00|rage|now=2900' + '97.50|cast|Flash Heal' + '97.55|rage|now=2880' + '97.50|buffs|names=Renew' + (Met 'spend' 95.1 97.5) + (Met 'end' 97.6 99.6) + '99.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '450 mana less' (Verdict ($good -replace 'now=2880', 'now=2430')) 'the whole price'
ExpectFail 'takes it away' (Verdict (@('0.00|ready|Trancer', '0.10|rage|now=4515') + (Met 'luck' 0.1 95) + '94.90|buffs|names=Healing Trance' + '97.50|cast|Flash Heal' + (Late 'spend' 95.1 109.1) + '109.20|done|hits=0')) 'the buff stays'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'cast\|Flash Heal', 'cast|Renew')) 'spent by Renew'
ExpectSetup 'luck' (Verdict (@('0.00|ready|Trancer') + (Late 'luck' 0.1 270) + '270.00|setup|Healing Trance did not come; it is a matter of luck' + '270.10|done|hits=0')) 'no luck'

# --- 6.420, 6.422 and 6.424: an own pet beside a companion
$test = '6.420'
$start = @('0.00|ready|Tamer', '0.10|portrait|shown=0;name=none;drawn=0;bar=0') + (Met 'summon' 0.1 14) + (Met 'calm' 14.1 16.6) + (Met 'select' 16.7 18)
$good = $start + (Met 'tame' 18.1 40) + '40.00|pet|name=Cat;health=100;max=1100' + '40.10|petbar|level=30;names=Attack/Follow/Stay' + '40.20|portrait|shown=1;name=Cat;drawn=1;bar=1' + (Met 'beside' 40.1 44.1) + (Met 'other' 44.2 45) + (Met 'end' 45.1 47.1) + '47.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'becomes the pet' (Verdict ($start + (Late 'tame' 18.1 88.1) + '88.20|done|hits=0')) 'not tamed'
ExpectFail 'becomes the pet' (Verdict ($start + (Late 'tame' 18.1 88.1) + '20.00|error|You have too many pets already.' + '88.20|done|hits=0')) 'the client refuses because of the companion (D-64)'
ExpectFail 'pet window' (Verdict ($good -replace 'shown=1;name=Cat', 'shown=0;name=Cat')) 'the window stays away'
ExpectFail 'pet bar' (Verdict ($good -replace 'drawn=1;bar=1', 'drawn=1;bar=0')) 'the bar stays away'
ExpectFail 'called Cat' (Verdict ($good -replace 'name=Cat', 'name=Young Stranglethorn Tiger')) 'the name of the wild one (D-87)'
ExpectFail 'Outfitter is still' (Verdict ((@($good | Where-Object { $_ -notmatch 'other|end$|done' })) + (Late 'other' 44.2 54.2) + '54.30|done|hits=0')) 'the companion is gone'
Expect 'INCONCLUSIVE' (Verdict ($start + (Late 'tame' 18.1 88.1) + '25.00|ally|SWING_DAMAGE;spell=Attack;by=Outfitter;to=Young Stranglethorn Tiger;amount=300;crit=0' + '88.20|done|hits=0')) 'Outfitter fought'

$test = '6.421'
$cat = '0.10|pet|name=Cat;health=100;max=1100', '0.10|petbar|level=30;names=Attack/Follow', '0.10|portrait|shown=1;name=Cat;drawn=0;bar=1'
$hits = { param($who, $from, $to = 'Young Stranglethorn Tiger') foreach ($i in 0..2) { "$($from + 2 * $i).00|ally|SWING_DAMAGE;spell=Attack;by=$who;to=$to;amount=40;crit=0" } }
$start = @('0.00|ready|Tamer') + $cat + (Met 'summon' 0.1 3) + (Met 'calm' 3.1 5.6) + (Met 'select' 5.7 6) + (Met 'stay' 6.1 8.6)
$one = (& $hits 'Cat' 10) + (Met 'tiger' 8.7 10) + (Met 'first' 10.1 16.1) + (Met 'back' 16.2 20.2)
$two = (& $hits 'Outfitter' 22) + (Met 'warrior' 20.3 22) + (Met 'second' 22.1 28.1) + (Met 'end' 28.2 30.2) + '30.30|done|hits=0'
$good = $start + $one + $two
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '17.00|ally|SWING_DAMAGE;spell=Attack;by=Cat;to=Young Stranglethorn Tiger;amount=40;crit=0')) 'a blow that was under way'
Expect 'PASS' (Verdict ($good + (& $hits 'Young Stranglethorn Tiger' 11 'Cat'))) 'the wild tiger strikes back'
ExpectFail 'the tiger attacks' (Verdict ($start + (Late 'tiger' 8.7 28.7) + '28.80|done|hits=0')) 'the pet does not listen'
if (!@((Verdict $good).Checks | Where-Object { $_.Check -match '^6\.489' -and $_.Result -eq 'pass' }).Count) { throw '6.421 says nothing about 6.489' }
ExpectSetup 'no wild tiger' (Verdict (@('0.00|ready|Tamer') + $cat + (Met 'summon' 0.1 3) + (Met 'calm' 3.1 5.6) + '65.60|setup|no wild tiger within the range of Tame Beast' + '65.60|done|hits=0')) 'the wild tiger is not back: too early or never'
ExpectFail 'on Stay' (Verdict ($good + (& $hits 'Outfitter' 11))) 'the companion goes along with the order for the pet'
ExpectFail 'bar is of the tiger' (Verdict ($start + $one[0..5] + '12.00|petbar|level=39;names=Attack/Heroic Strike' + $one[6..99] + '17.00|petbar|level=30;names=Attack/Follow' + $two)) 'the companion takes the bar'
ExpectFail 'own order' (Verdict ($start + $one + (Late 'warrior' 20.3 40.3) + '40.40|done|hits=0')) 'the companion does not listen'
ExpectFail 'called back' (Verdict ($good + (& $hits 'Cat' 23))) 'the pet goes along with the order for the companion'
ExpectFail 'still of the tiger' (Verdict ($good + '24.00|portrait|shown=1;name=Outfitter;drawn=0;bar=0')) 'the pet window is of the companion'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'name=Cat', 'name=none')) 'no pet'
Expect 'INCONCLUSIVE' (Verdict ($start + $one + '19.00|death|Young Stranglethorn Tiger' + (Late 'warrior' 20.3 40.3) + '40.40|done|hits=0')) 'the enemy died too soon'

$test = '6.422'
$good = @('0.00|ready|Demonist', '0.10|portrait|shown=0;name=none;drawn=0;bar=0') + (Met 'summon' 0.1 14) + (Met 'imp' 14.1 26) + '26.00|petbar|level=36;names=Attack/Firebolt/Passive' + '26.10|portrait|shown=1;name=Piprai;drawn=1;bar=1' + (Met 'first' 26.1 29.1) +
    (Met 'voidwalker' 29.2 41) + '41.00|petbar|level=36;names=Attack/Torment/Passive' + '41.10|portrait|shown=1;name=Zangthok;drawn=1;bar=1' + (Met 'second' 41.1 44.1) + '45.00|portrait|shown=0;name=Outfitter;drawn=1;bar=0' + (Met 'dismiss' 44.2 50.2) + (Met 'other' 50.3 51) + (Met 'end' 51.1 56.1) + '56.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'imp' (Verdict (@('0.00|ready|Demonist') + (Met 'summon' 0.1 14) + (Late 'imp' 14.1 59.1) + '59.20|done|hits=0')) 'no imp'
ExpectFail 'still there$' (Verdict ($good -replace 'name=Zangthok;drawn=1;bar=1', 'name=Zangthok;drawn=1;bar=0')) 'no bar for the second demon'
ExpectFail 'Without a demon' (Verdict (Without $good '45.00|portrait*')) 'the window stays'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '45.00|portrait*') + '44.40|blocked|by=ClientE2E;call=PetDismiss()')) 'the macro may not'

$test = '6.424'
$good = @('0.00|ready|Tamer', '0.10|pet|name=Cat;health=100;max=1100', '0.10|petbar|level=30;names=Attack/Follow', '0.10|portrait|shown=1;name=Cat;drawn=0;bar=1') + (Met 'there' 0.1 17.1) + (Met 'summon' 17.2 20) + (Met 'both' 20.1 24.1) + (Met 'alone' 24.2 29.2) + '29.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'beside Outfitter' (Verdict ($good + '21.00|portrait|shown=0;name=Cat;drawn=0;bar=0' + '25.00|portrait|shown=1;name=Cat;drawn=0;bar=1')) 'the companion takes the bar'
ExpectFail 'Outfitter is gone' (Verdict ($good + '26.00|portrait|shown=0;name=none;drawn=0;bar=0')) 'the pet goes too'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'name=Cat', 'name=none')) 'no pet'

# --- 6.430 and 6.431 the travel pony and a horse
# A way aside in steps of a tenth of a second, at so many yards a second.
function Way([double] $from, [double] $speed, [double] $seconds = 1.2) { @(0..[int]($seconds * 10) | ForEach-Object { ('{0:0.00}|position|x=424000;y={1:0}' -f ($from + $_ / 10), (656000 + $_ / 10 * $speed / 2314.58 * 1e6)).Replace(',', '.') }) }
$test = '6.430'
function Ride([double] $pony, [double] $after = 7, [double] $before = 7) {
    @('0.00|ready|Donkeyrider', '0.10|known|names=Travel Pony', '0.10|buffs|names=') + (Met 'load' 0.1 16.1) + (Way 16.4 $before) + (Met 'walk' 16.2 18.7) + '22.00|buffs|names=Travel Pony' + (Met 'mount' 18.8 22) + (Way 22.3 $pony 1.1) + (Met 'ride' 22.1 24.6) +
        '25.00|buffs|names=' + (Met 'down' 24.7 25) + (Way 25.4 $after) + (Met 'walk again' 25.1 27.6) + '27.70|done|hits=0'
}
Expect 'PASS' (Verdict (Ride 9.1)) 'good record'
ExpectFail '30 percent' (Verdict (Ride 7)) 'no faster'
ExpectFail '30 percent' (Verdict (Ride 11.2)) 'as fast as a horse'
Expect 'PASS' (Verdict (Ride 9.1 4.75 4.75)) 'calmly on foot'
ExpectFail '30 percent' (Verdict (Ride 6.2 4.75 4.75)) 'the bonus counts from the calm pace'
ExpectFail 'as before' (Verdict (Ride 9.1 9.1)) 'the speed stays'
ExpectFail 'spellbook' (Verdict ((Ride 9.1) -replace 'known\|names=Travel Pony', 'known|names=')) 'not in the book'
ExpectFail 'gives the pony' (Verdict (@('0.00|ready|Donkeyrider', '0.10|known|names=Travel Pony') + (Met 'load' 0.1 16.1) + (Met 'walk' 16.2 18.7) + (Late 'mount' 18.8 38.8) + '38.90|done|hits=0')) 'no pony'
$test = '6.431'
function Both([double] $pony, [double] $horse, [double] $foot = 7) {
    @('0.00|ready|Horserider', '0.10|buffs|names=') + (Met 'load' 0.1 16.1) + (Way 16.4 $foot) + (Met 'walk' 16.2 18.7) + '22.00|buffs|names=Travel Pony' + (Met 'mount' 18.8 22) + (Way 22.3 $pony 1.1) + (Met 'pony' 22.1 24.6) +
        '25.00|buffs|names=' + (Met 'down' 24.7 25) + '29.00|buffs|names=Brown Horse' + (Met 'saddle' 25.1 29) + (Way 29.3 $horse 0.9) + (Met 'horse' 29.1 31.6) + '32.00|buffs|names=' + (Met 'end' 31.7 32) + '32.10|done|hits=0'
}
Expect 'PASS' (Verdict (Both 9.1 11.2)) 'good record'
ExpectFail '60 percent' (Verdict (Both 9.1 9.1)) 'the horse as slow as the pony'
ExpectFail '30 percent' (Verdict (Both 11.2 11.2)) 'the pony as fast as the horse'
Expect 'PASS' (Verdict (Both 9.1 11.2 4.75)) 'calmly on foot'
ExpectFail '60 percent' (Verdict (Both 9.1 7.6 4.75)) 'the horse counts from the calm pace'

# --- two clients: the second folder and the meeting
. (Join-Path $PSScriptRoot 'two-clients.ps1')
$yard = Join-Path ([IO.Path]::GetTempPath()) "client-e2e-$PID"; $one = "$yard\client"; $two = "$yard\client-2"; $meet = "$yard\meet"
[void] (New-Item -ItemType Directory -Force -Path "$one\Data\enUS", "$one\WTF", "$one\Interface\AddOns\Own", "$one\maps", $meet)
'mpq' | Set-Content "$one\Data\enUS\patch.MPQ"; 'one' | Set-Content "$one\WTF\Config.wtf"; 'exe' | Set-Content "$one\wowme.exe"
function Refused([scriptblock] $what) { try { & $what; $false } catch { $true } }
try {
    SecondClient $one $two
    if (!(IsLink "$two\Data") -or !(Test-Path "$two\Data\enUS\patch.MPQ") -or !(Test-Path "$two\wowme.exe") -or (Test-Path "$two\maps")) { throw 'the second folder is not whole' }
    'two' | Set-Content "$two\WTF\Config.wtf"; [void] (New-Item -ItemType Directory "$two\Interface\AddOns\ClientE2E")
    if ((Get-Content "$one\WTF\Config.wtf") -ne 'one') { throw 'the settings are shared' }
    # Round 30: the next test reads what the last one wrote for the same login, and only that.
    $saved = 'WTF\Account\TESTER12\SavedVariables'
    foreach ($folder in $one, $two) { [void] (New-Item -ItemType Directory -Force "$folder\$saved"); $folder | Set-Content "$folder\$saved\ClientE2E.lua"; $folder | Set-Content "$folder\$saved\Other.lua" }
    $wrote = (Get-Item "$two\$saved\ClientE2E.lua").LastWriteTime
    SecondClient $one $two
    if ((Get-Content "$two\$saved\ClientE2E.lua") -ne $two -or (Get-Item "$two\$saved\ClientE2E.lua").LastWriteTime -ne $wrote) { throw 'the record of the last test is gone' }
    if ((Get-Content "$two\$saved\Other.lua") -ne $one -or (Get-Content "$one\$saved\ClientE2E.lua") -ne $one) { throw 'more than the record stayed' }
    if ((Get-Content "$two\WTF\Config.wtf") -ne 'one' -or (Test-Path "$two\Interface\AddOns\ClientE2E")) { throw 'something of the last time stayed' }
    if (!(Refused { SecondClient $two $one }) -or !(Refused { RemoveSecondClient $one })) { throw 'a folder of somebody else' }
    RemoveSecondClient $two
    if ((Test-Path $two) -or !(Test-Path "$one\Data\enUS\patch.MPQ")) { throw 'removing went through the link' }
    $wait = @{ WaitFor = 'say' }
    if ((Turn '' '' $wait) -ne 'go' -or (Turn $meet 'a' @{}) -ne 'go' -or (Turn $meet 'a' $wait) -ne 'wait') { throw 'whose turn it is' }
    Tell $meet 'a' 'say'; if ((Turn $meet 'a' $wait) -ne 'wait' -or (Turn $meet 'b' $wait) -ne 'go') { throw 'the own word counts' }
    Tell $meet 'b' 'end'; if ((Turn $meet 'a' $wait) -ne 'gone') { throw 'waits for somebody who left' }
    Tell $meet 'b' 'say'; if ((Turn $meet 'a' $wait) -ne 'go') { throw 'it was said before the end' }
} finally {
    if (IsLink "$two\Data") { [IO.Directory]::Delete("$two\Data", $false) }
    Remove-Item -LiteralPath $yard -Recurse -Force
}
$ok = [pscustomobject]@{ Verdict = 'PASS'; Setup = ''; Problem = '' }; $bad = [pscustomobject]@{ Verdict = 'FAIL'; Setup = ''; Problem = '' }; $open = [pscustomobject]@{ Verdict = 'INCONCLUSIVE'; Setup = 'no dummy'; Problem = '' }
$pairs = (PairVerdict $ok $ok), (PairVerdict $ok $bad), (PairVerdict $bad $open), (PairVerdict $ok $null), (PairVerdict $open $ok)
if (($pairs -join ' ') -ne 'PASS FAIL INCONCLUSIVE NO RECORD INCONCLUSIVE') { throw "pairs: $pairs" }
$cases += 6

# --- somebody else plays during the tests
. (Join-Path $PSScriptRoot 'others.ps1')
$running = [pscustomobject]@{ Id = 1; Path = 'D:\wow\client\wowme.exe' }, [pscustomobject]@{ Id = 2; Path = 'd:\WOW\client-2\wowme.exe' }, [pscustomobject]@{ Id = 3; Path = $null }
if ("$(ClientsIn $running 'D:\wow\client-2')" -ne '2' -or @(ClientsIn $running 'D:\wow\client-3').Count -or "$(ClientsIn $running 'D:\wow\client')" -ne '1') { throw 'a client of somebody else' }
$world = '{"players":[{"name":"Tester","map":0},{"name":"Owner","map":0},{"name":"Partner","map":0}]}' | ConvertFrom-Json
if ("$((Others $world.players @('Tester', 'Partner')).name)" -ne 'Owner' -or @(Others @() @('Tester')).Count) { throw 'who else is there' }
function Seen([object[]] $places) { $seen = @{}; foreach ($at in $places) { Notice $seen ([pscustomobject]@{ map = $at[0]; x = 0; y = 0 }) ([pscustomobject]@{ name = 'Owner'; map = $at[1]; x = $at[2]; y = 0 }) }; $seen }
foreach ($row in @(@(, @(0, 1, 5)), 'Owner out of sight', ''), @(@(, @(0, 0, 300)), 'Owner out of sight', ''), @(@(@(0, 0, 300), @(0, 0, 80), @(0, 0, 200)), 'Owner within sight, 80 yards', ''),
        @(@(@(0, 0, 30), @(0, 1, 0)), 'Owner within sight, 30 yards', 'another player was near: Owner (30 yards)'), @(@(, @(189, 189, 2)), 'Owner out of sight', '')) {
    $seen = Seen $row[0]
    if ((OthersText $seen) -ne $row[1] -or "$(Disturbed $seen)" -ne $row[2]) { throw "somebody else: $(OthersText $seen), $(Disturbed $seen)" }
    $cases++
}
if ("$(ForEverybody @("/say .holiday start Brewfest", '/say .holiday list', '/say .companion summon Nurse'))" -ne 'holiday start Brewfest') { throw 'what changes the world for everybody' }
# The runner looks for no other client and never at the whole world.
$runner = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'run-client-test.ps1')
if ($runner -match 'Stop-Process|"online":0' -or $runner -notmatch 'ClientsIn' -or [regex]::Matches($runner, '\.Kill\(|CloseMainWindow').Count -ne 2) { throw 'the runner touches a client of somebody else' }
$cases += 4
# What is started outside the job of the Claude app stays when that app ends; tried with a ping.
. (Join-Path $PSScriptRoot 'detached.ps1')
$ping = StartDetached 'cmd.exe /c ping -n 6 127.0.0.1 >nul' $env:SystemRoot 0
if (InJob $ping) { throw 'a detached program inside the job' }
if (!(Refused { StartDetached 'there-is-no-such-program.exe' $env:SystemRoot 0 })) { throw 'a program that does not exist' }
foreach ($name in 'start-world.ps1', 'start-auth.ps1') {
    $text = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot $name)
    if ($text -match 'Start-Process' -or $text -notmatch 'StartDetached') { throw "$name starts inside the job" }
}
$cases += 4

# --- 6.309 gas in Naxxramas
$test = '6.309'
$good = @('0.00|ready|Gassed', '0.10|own|health=8000', '0.10|combat|on=0') + @(3, 6, 9, 12 | ForEach-Object { "$_.00|log|SPELL_DAMAGE;spell=Poison;by=Toxic Tunnel;to=Gassed;amount=250;crit=0;school=8" }) + (Met 'stand' 0.1 20.1) + '20.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'again and again' (Verdict (Without $good '*|log|*')) 'nothing happens'
ExpectFail 'about 250' (Verdict ($good -replace 'amount=250', 'amount=2')) 'hardly anything'
ExpectFail 'no fight' (Verdict ($good + '5.00|combat|on=1')) 'a fight'
ExpectSetup 'was dead' (Verdict ((Without $good '*|own|*') + '0.10|own|health=1')) 'a ghost'

# --- 6.310 rage from the blows of others
$test = '6.310'
$good = @('0.00|ready|Shackle', '0.10|rage|now=0') + (Met 'load' 0.1 14.1) + (Met 'select' 14.2 15) + '20.00|log|SWING_DAMAGE;spell=Attack;by=Servant of Allistarj;to=Shackle;amount=110;crit=0' + '20.00|rage|now=1' + (Met 'struck' 15.1 20) +
    @(1..14 | ForEach-Object { "$(20 + 2 * $_).00|log|SWING_DAMAGE;spell=Attack;by=Servant of Allistarj;to=Shackle;amount=110;crit=0" }) + '34.00|rage|now=8' + '48.00|rage|now=15' + (Met 'stand' 20.1 50.1) + '50.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'give rage' (Verdict (Without $good '*rage|now=[18]*')) 'no rage'
ExpectFail 'is worth' (Verdict ($good -replace 'rage\|now=15', 'rage|now=60')) 'far too much'
ExpectSetup 'struck too' (Verdict ($good + '30.00|log|SWING_DAMAGE;spell=Attack;by=Shackle;to=Servant of Allistarj;amount=500;crit=0')) 'he fights back'

# --- 6.311 Shamanistic Rage
$test = '6.311'
$good = @('0.00|ready|Chainbolt', '0.10|rage|now=6000', '0.10|buffs|names=') + (Met 'select' 0.1 13) + '26.00|rage|now=4000' + (Met 'spend' 13.1 27.1) + (Met 'blow' 27.2 29) + '30.00|buffs|names=Shamanistic Rage' + (Met 'fury' 29.1 30) +
    @(1..7 | ForEach-Object { "$(30 + 2 * $_).00|log|SWING_DAMAGE;spell=Attack;by=Chainbolt;to=Theramore Combat Dummy;amount=60;crit=0" }) + '32.10|rage|now=4090' + '38.10|rage|now=4180' + '45.00|buffs|names=' + (Met 'strike' 30.1 45) + (Met 'end' 45.1 46.1) + '46.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'give mana back' (Verdict (Without $good '*rage|now=41*' | Where-Object { $_ -notlike '*now=4090' })) 'no mana'
ExpectFail '15 seconds' (Verdict ($good -replace '^45\|met\|strike', '38.00|met|strike')) 'gone too soon'
ExpectFail 'is there' (Verdict ((Before $good 29.05) + (Late 'fury' 29.1 41.1) + '41.20|done|hits=0')) 'refused'

# --- 6.312 the names of demons
$test = '6.312'
$good = @('0.00|ready|Demonist', '0.10|pet|name=none;health=0;max=0') + (Met 'load' 0.1 14.1) + '25.00|pet|name=Zigtik;health=900;max=900' + (Met 'imp' 14.2 25) + (Met 'first' 25.1 27.1) + '38.00|pet|name=Voidnam;health=1700;max=1700' + (Met 'voidwalker' 27.2 38) + (Met 'second' 38.1 40.1) +
    '51.00|pet|name=Zigtik;health=900;max=900' + (Met 'imp again' 40.2 51) + (Met 'third' 51.1 53.1) + '53.20|done|hits=0' + '60.00|pet|name=none;health=0;max=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'imp has a name' (Verdict ($good -replace 'name=Zigtik', 'name=Unknown')) 'no name'
ExpectFail 'imp has a name' (Verdict ($good -replace 'name=Zigtik', 'name=Imp')) 'the name of its kind'
ExpectFail 'voidwalker too' (Verdict ($good -replace 'name=Voidnam', 'name=Zigtik')) 'the name of the imp'
ExpectFail 'keeps its name' (Verdict ($good -replace '^51.00\|pet\|name=Zigtik', '51.00|pet|name=Rukjub')) 'another name'
ExpectSetup 'no voidwalker' (Verdict ((Before $good 27.15) + (Late 'voidwalker' 27.2 77.2) + '77.20|setup|no voidwalker' + '77.30|done|hits=0')) 'no mana'

$test = '6.312-relog'
$good = @('0.00|previous|character=Demonist;pet=Zigtik', '0.00|ready|Demonist', '1.00|pet|name=Zigtik;health=900;max=900') + (Met 'look' 0.1 16.1) + '16.20|done|hits=0' + '30.00|pet|name=none;health=0;max=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'same name' (Verdict ($good -replace '^1.00\|pet\|name=Zigtik', '1.00|pet|name=Rukjub')) 'another name'
ExpectSetup 'run 6.312 first' (Verdict ($good -replace 'character=Demonist;pet=Zigtik', 'character=Commander;pet=nil')) 'another character'
ExpectSetup 'did not keep the name' (Verdict ($good -replace 'character=Demonist;pet=Zigtik', 'character=Demonist;pet=Unknown')) 'the add-on kept the name too late'

# --- 6.313 one seal at a time, and 6.319 Blessing of Light
$test = '6.313'
$seals = 'Seal of Blood', 'Seal of Vengeance', 'Seal of Command', 'Seal of Light', 'vengeance', 'blood'; $worn = 'Seal of Blood', 'Seal of Vengeance', 'Seal of Command', 'Seal of Light', 'Seal of Vengeance', 'Seal of Blood'
$good = @('0.00|ready|Commander', '0.10|buffs|names=') + (Met 'select' 0.1 13) + @(0..5 | ForEach-Object { "$(15 + 2 * $_).00|buffs|names=$($worn[$_])"; Met $seals[$_] (13.1 + 2 * $_) (15 + 2 * $_) }) +
    '27.00|log|SPELL_DAMAGE;spell=Judgement of Blood;by=Commander;to=Theramore Combat Dummy;amount=400;crit=0;school=2' + (Met 'judgement' 25.1 27) + (Met 'plain' 27.1 27.2) + @(30, 33, 36 | ForEach-Object { "$_.00|log|SPELL_HEAL;spell=Flash of Light;by=Commander;to=Commander;amount=500;crit=0" }) + (Met 'heals' 27.3 41.3) +
    '43.00|buffs|names=Seal of Blood/Blessing of Light' + (Met 'blessing' 41.4 43) + '46.00|log|SPELL_HEAL;spell=Flash of Light;by=Commander;to=Commander;amount=870;crit=1' + @(49, 52 | ForEach-Object { "$_.00|log|SPELL_HEAL;spell=Flash of Light;by=Commander;to=Commander;amount=580;crit=0" }) + (Met 'more' 43.1 57.1) + '57.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record, one critical'
ExpectFail 'Only Seal of Vengeance' (Verdict ($good -replace '^17.00\|buffs.*', '17.00|buffs|names=Seal of Blood/Seal of Vengeance')) 'two seals'
ExpectFail 'that of Blood' (Verdict ($good -replace 'spell=Judgement of Blood', 'spell=Judgement of Vengeance')) 'the wrong seal'
ExpectFail 'Flash of Light stronger' (Verdict ($good -replace 'amount=870', 'amount=750' -replace 'amount=580', 'amount=500')) 'the blessing does nothing'
ExpectFail 'Flash of Light stronger' (Verdict ($good -replace 'amount=870', 'amount=1028' -replace 'amount=580', 'amount=685')) 'the whole of the blessing for a short cast'

# --- 6.322 the damage of Scorch varies
$test = '6.322'
function Scorches([int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; "$(26 + 2 * $i).00|log|SPELL_DAMAGE;spell=Scorch;by=Igniter;to=Theramore Combat Dummy;amount=$amount;crit=0;school=4" } }
$frame = @('0.00|ready|Igniter', '0.10|markstacks|now=0') + (Met 'rest' 0.1 0.2) + (Met 'select' 0.3 13) + '16.00|log|SPELL_DAMAGE;spell=Scorch;by=Igniter;to=Theramore Combat Dummy;amount=140;crit=0;school=4' + '16.00|markstacks|now=1' + '26.00|markstacks|now=5' + (Met 'five' 13.1 26) + (Met 'burn' 26.1 52.1) + (Met 'end' 52.2 53.2) + '53.30|done|hits=0'
Expect 'PASS' (Verdict ($frame + (Scorches 159, 175, 190, 168, 181, 175, 162))) 'good record'
ExpectFail 'They differ' (Verdict ($frame + (Scorches 175, 175, 175, 175, 174, 175, 175))) 'always the average'
ExpectFail 'within 159' (Verdict ($frame + (Scorches 159, 175, 200, 168, 181, 175, 162))) 'too much'
ExpectFail 'within 159' (Verdict ($frame + (Scorches 150, 175, 190, 168, 181, 175, 162))) 'too little'
Expect 'PASS' (Verdict ($frame + ((Scorches 159, 175, 190, 168, 181, 175, 162) -replace 'amount=190;crit=0', 'amount=285;crit=1'))) 'a critical one'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Scorches 159, 175, 190))) 'too few'

# --- 6.329 Devastate and Shield Slam
$test = '6.329'
$hit = 'by=Defender;to=Theramore Combat Dummy'
$good = @('0.00|ready|Defender', '0.10|markstacks|now=0') + (Met 'select' 0.1 13) + (Met 'defensive' 13.1 15) + @(1..5 | ForEach-Object { "$(15 + 3 * $_).00|log|SPELL_DAMAGE;spell=Devastate;$hit;amount=$(180 + 35 * $_);crit=0"; "$(15 + 3 * $_).10|markstacks|now=$_" }) + (Met 'five' 15.1 30.1) +
    "33.00|log|SPELL_DAMAGE;spell=Devastate;$hit;amount=720;crit=1" + (Met 'full' 30.2 33) + "36.00|log|SPELL_DAMAGE;spell=Shield Slam;$hit;amount=640;crit=0" + (Met 'slam' 33.1 36) + (Met 'end' 36.1 37.1) + '37.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record, one critical'
ExpectFail 'does more with it' (Verdict ($good -replace 'Devastate;(.*);amount=\d+;crit=\d', 'Devastate;$1;amount=200;crit=0')) 'always the same'
ExpectFail 'than the 440' (Verdict ($good -replace 'amount=640', 'amount=430')) 'without the shield'
ExpectFail 'to five' (Verdict ((Before ($good -replace 'markstacks\|now=\d', 'markstacks|now=0') 30.05) + "30.00|log|SPELL_DAMAGE;spell=Devastate;$hit;amount=200;crit=0" + (Late 'five' 15.1 105.1) + '105.20|done|hits=0')) 'no Sunder Armor'

# --- 6.331 Hemorrhage
$test = '6.331'
$good = @('0.00|ready|Shiv', '0.10|combo|count=0', '0.10|marks|names=') + (Met 'select' 0.1 13) + '14.00|log|SPELL_DAMAGE;spell=Hemorrhage;by=Shiv;to=Theramore Combat Dummy;amount=300;crit=0' + '14.10|combo|count=1' + '14.10|marks|names=Hemorrhage' + (Met 'strike' 13.1 14) + (Met 'end' 14.1 15.3) + '15.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'combo point' (Verdict (Without $good '*combo|count=1')) 'no point'
ExpectFail 'its debuff' (Verdict (Without $good '*names=Hemorrhage')) 'no debuff'
ExpectSetup 'did not land' (Verdict ((Before $good 13.05) + (Late 'strike' 13.1 38.1) + '38.10|setup|Hemorrhage did not land' + '38.20|done|hits=0')) 'only misses'

# --- 6.315 finishing moves of a rogue
$test = '6.315'
$dummy = 'to=Theramore Combat Dummy'
$good = @('0.00|ready|Shiv', '0.10|combo|count=0', '0.10|marks|names=', '0.10|button|usable=0;power=0;lit=0') + (Met 'load' 0.1 14.1) + (Met 'poison' 14.2 23) + (Met 'select' 23.1 24) + '25.00|combo|count=1' + (Met 'one' 24.1 25) +
    '26.50|marks|names=Rupture' + '26.50|combo|count=0' + (Met 'short' 25.1 26.5) + "28.50|log|SPELL_PERIODIC_DAMAGE;spell=Rupture;by=Shiv;$dummy;amount=70;crit=0" + '34.50|marks|names=' + (Met 'short over' 26.6 34.5) + '55.00|combo|count=5' + (Met 'five' 34.6 55) +
    '56.50|marks|names=Rupture' + '56.50|combo|count=0' + (Met 'long' 55.1 56.5) + "58.50|log|SPELL_PERIODIC_DAMAGE;spell=Rupture;by=Shiv;$dummy;amount=130;crit=0" + '72.50|marks|names=' + (Met 'long over' 56.6 72.5) +
    '75.00|marks|names=Deadly Poison VII' + '75.00|button|usable=1;power=0;lit=1' + '90.00|combo|count=5' + (Met 'doses' 72.6 90) + "91.00|log|SPELL_DAMAGE;spell=Envenom;by=Shiv;$dummy;amount=900;crit=0" + '91.10|marks|names=' +
    (Met 'envenom' 90.1 91) + (Met 'end' 91.1 92) + '92.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'one point lasts' (Verdict ($good -replace '^34.50\|marks', '30.50|marks')) 'only 4 seconds'
ExpectFail 'with five 16' (Verdict ($good -replace '^72.50\|marks', '64.50|marks')) 'five points last as long as one'
ExpectFail 'Each tick' (Verdict ($good -replace 'amount=130', 'amount=70')) 'five points do as much as one'
ExpectFail 'lights up' (Verdict (Without $good '*lit=1')) 'the button stays dark'
ExpectFail 'doses up' (Verdict (Without $good '91.10|marks*')) 'the poison stays'
ExpectFail 'and lands' (Verdict ((Before $good 90.05) + (Late 'envenom' 90.1 105.1) + (Met 'end' 105.2 106) + '106.10|done|hits=0')) 'Envenom does nothing'
ExpectSetup 'no Deadly Poison' (Verdict (Without $good '75.00|marks*')) 'the off hand has no poison'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^25.00\|combo\|count=1', '25.00|combo|count=2')) 'two points instead of one'

# --- 6.316 Immolate and Conflagrate
$test = '6.316'
$good = @('0.00|ready|Lifetap', '0.10|marks|names=', '0.10|button|usable=0;power=0;lit=0') + (Met 'select' 0.1 13) + (Met 'before' 13.1 15.1) + '17.20|marks|names=Immolate' + '17.20|button|usable=1;power=0;lit=1' + (Met 'immolate' 15.2 17.2) + (Met 'burns' 17.3 19.3) +
    '20.00|log|SPELL_DAMAGE;spell=Conflagrate;by=Lifetap;to=Theramore Combat Dummy;amount=640;crit=0;school=4' + '20.10|marks|names=' + '20.10|button|usable=0;power=0;lit=0' + (Met 'conflagrate' 19.4 20) + (Met 'end' 20.1 21.6) + '21.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'dark without' (Verdict ($good -replace '^0.10\|button.*', '0.10|button|usable=1;power=0;lit=1')) 'always lit'
ExpectFail 'lights up' (Verdict (Without $good '17.20|button*')) 'never lit'
ExpectFail 'takes Immolate away' (Verdict (Without $good '20.10|marks*')) 'Immolate stays'
ExpectFail 'dark again' (Verdict (Without $good '20.10|button*')) 'it stays lit'
ExpectFail 'does damage' (Verdict ((Before $good 19.5) + (Late 'conflagrate' 19.4 31.4) + (Met 'end' 31.5 33) + '33.10|done|hits=0')) 'Conflagrate does nothing'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^0.10\|marks.*', '0.10|marks|names=Immolate' -replace '^0.10\|button.*', '0.10|button|usable=1;power=0;lit=1')) 'an old Immolate'

# --- 6.317 and 6.318 Swiftmend and Ferocious Bite
$test = '6.317'
$good = @('0.00|ready|Shifter', '0.10|buffs|names=', '0.10|usable|on=0;power=0', '0.10|rage|now=5000') + (Met 'no form' 0.1 0.2) + (Met 'bare' 0.3 17.3) + (Met 'wounded' 17.4 19) + (Met 'self' 19.1 20) + (Met 'before' 20.1 21.6) + '22.00|buffs|names=Rejuvenation' + '22.00|usable|on=1;power=0' +
    (Met 'rejuvenation' 21.7 22) + (Met 'with it' 22.1 23.8) + '24.00|log|SPELL_HEAL;spell=Swiftmend;by=Shifter;to=Shifter;amount=1100;crit=0' + '24.10|buffs|names=' + '24.10|usable|on=0;power=0' + (Met 'swiftmend' 23.9 24) + (Met 'after' 24.1 25.1) + (Met 'select' 25.2 26) +
    '27.00|rage|now=0' + (Met 'cat' 26.1 27) + '45.00|rage|now=20' + (Met 'points' 27.1 45) + '53.00|rage|now=100' + (Met 'energy' 45.1 53) + '53.80|log|SPELL_DAMAGE;spell=Ferocious Bite;by=Shifter;to=Theramore Combat Dummy;amount=900;crit=0' + '53.90|rage|now=0' +
    (Met 'bite' 53.1 53.8) + (Met 'end' 53.9 54.9) + '55.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'cannot be used without' (Verdict ($good -replace '^0.10\|usable.*', '0.10|usable|on=1;power=0')) 'usable without a Rejuvenation'
ExpectFail 'can with Rejuvenation' (Verdict (Without $good '22.00|usable*')) 'never usable'
ExpectFail 'more than a thousand' (Verdict ($good -replace 'amount=1100', 'amount=1')) 'heals nothing'
ExpectFail 'Rejuvenation is gone' (Verdict (Without $good '24.10|buffs*')) 'Rejuvenation stays'
ExpectFail 'leaves no energy' (Verdict ($good -replace '^53.90\|rage\|now=0', '53.90|rage|now=65')) 'only its price'
Expect 'PASS' (Verdict ($good -replace '^53.90\|rage\|now=0', '53.90|rage|now=20')) 'a tick at the same moment'
ExpectFail 'Bite lands' (Verdict ((Before $good 53.5) + (Late 'bite' 53.1 61.1) + (Met 'end' 61.2 62.2) + '62.30|done|hits=0')) 'the bite does nothing'
ExpectSetup 'the energy' (Verdict ((Before $good 45.05) + (Late 'energy' 45.1 60.1) + '60.10|setup|the energy does not come back' + '60.20|done|hits=0')) 'no energy'

# --- 6.321 a trinket that answers a Judgement
$test = '6.321'
$cast = 'cast|succeeded;spell=Judgement'; $tick = 'log|SPELL_PERIODIC_DAMAGE;spell=Enduring Judgement;by=Commander;to=Theramore Combat Dummy;amount=120;crit=0;school=2'
$good = @('0.00|ready|Commander', '0.10|marks|names=') + (Met 'rest' 0.1 0.2) + (Met 'select' 0.3 13) + "15.00|$cast" + "25.00|$cast" + '25.10|marks|names=Enduring Judgement' + (Met 'answer' 13.1 25.1) + "27.10|$tick" + "29.10|$tick" + (Met 'end' 25.2 30.2) + '30.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'leaves Enduring' (Verdict ((Before $good 13.05) + '13.10|step|answer' + (1..9 | ForEach-Object { "$(13 + 11 * $_).00|$cast" }) + '123.10|timeout|answer' + (Met 'end' 123.2 128.2) + '128.30|done|hits=0')) 'the trinket never answers'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 13.05) + '13.10|step|answer' + (1..4 | ForEach-Object { "$(13 + 11 * $_).00|$cast" }) + '123.10|timeout|answer' + (Met 'end' 123.2 128.2) + '128.30|done|hits=0')) 'too few to tell'
ExpectFail '120 every' (Verdict (Without $good '*SPELL_PERIODIC_DAMAGE*')) 'an empty debuff'
ExpectFail '120 every' (Verdict ($good -replace 'amount=120', 'amount=1')) 'hardly anything'

# --- 6.323 and 6.324 reputation
$test = '6.323'
$list = 'factions|names=Bloodsail Buccaneers:-25/Booty Bay:505/Everlook:502/Gadgetzan:502/Ratchet:502'
$good = @('0.00|ready|Privateer', '0.10|factions|names=') + (Met 'select' 0.1 13) + '16.00|log|SWING_DAMAGE;spell=Attack;by=Privateer;to=Bloodsail Raider;amount=200;crit=0' + (Met 'fight' 13.1 16) + '40.00|death|Bloodsail Raider' +
    '40.10|reputation|Reputation with Booty Bay increased by 5.' + '40.10|reputation|Reputation with Bloodsail Buccaneers decreased by 25.' + "40.20|$list" + (Met 'dead' 16.1 40.2) + (Met 'window' 40.3 44.3) + '44.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'likes it' (Verdict (Without $good '*increased*')) 'Booty Bay does not care'
ExpectFail 'Buccaneers do not' (Verdict (Without $good '*decreased*')) 'the pirates do not care'
ExpectFail 'four goblin towns' (Verdict ($good -replace '/Everlook:502', '')) 'a town is not in the window'
ExpectSetup 'without a dead pirate' (Verdict (Without $good '*|death|*')) 'it ran away'
ExpectSetup 'did not die' (Verdict ((Before $good 16.05) + (Late 'dead' 16.1 86.1) + '86.10|setup|the pirate did not die' + '86.20|done|hits=0')) 'too strong'
$test = '6.324'
$good = @('0.00|ready|Privateer', '0.10|previous|character=Privateer;minutes=1;pet=nil;factions=Booty Bay:505/Ratchet:502', '0.10|factions|names=Booty Bay:505/Ratchet:502') + (Met 'look' 0.1 18.1) + '18.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'is the same' (Verdict ($good -replace 'names=Booty Bay:505', 'names=Booty Bay:500')) 'the kill is forgotten'
ExpectFail 'is the same' (Verdict ($good -replace 'names=Booty Bay:505/Ratchet:502', 'names=')) 'the window is empty'
ExpectSetup 'run 6.323 first' (Verdict ($good -replace 'character=Privateer', 'character=Gassed')) 'another character before'
ExpectSetup 'run 6.323 first' (Verdict ($good -replace 'factions=.*', 'factions=nil')) 'another test before'

# --- 6.327 mana potions
$test = '6.327'
function Drinks([int[]] $amounts) {
    '0.00|ready|Igniter', '0.10|bag|i6149=5', '0.10|rage|now=3500'; Met 'select' 0.1 13
    foreach ($i in 0..2) {
        $at = 13 + 150 * $i
        "$($at + 15).00|rage|now=2400"; Met "spend $($i + 1)" ($at + 0.1) ($at + 15); Met "calm $($i + 1)" ($at + 15.1) ($at + 17.1)
        "$($at + 17).50|rage|now=$(2400 + $amounts[$i])"; "$($at + 17).50|bag|i6149=$(4 - $i)"; "$($at + 18).90|rage|now=$(2415 + $amounts[$i])"; Met "drink $($i + 1)" ($at + 17.2) ($at + 19.2)
        if ($i -lt 2) { Met "cooldown $($i + 1)" ($at + 19.3) ($at + 140.3) }
    }
    '333.00|done|hits=0'
}
Expect 'PASS' (Verdict (Drinks 710, 850, 893)) 'good record'
ExpectFail 'They differ' (Verdict (Drinks 800, 800, 800)) 'always the same'
ExpectFail '700 to 900' (Verdict (Drinks 710, 400, 893)) 'too little'
Expect 'INCONCLUSIVE' (Verdict (Without (Drinks 710, 850, 893) '*i6149=2')) 'the third potion was not drunk'

# --- 6.330 Arcane Blast
$test = '6.330'
function Blasts([double[]] $times, [int[]] $costs, [int] $most = 3) {
    '0.00|ready|Blinker', '0.10|charges1|now=0', '0.10|rage|now=9000'; Met 'select' 0.1 13
    $at = 13.5; $mana = 9000; $dot = [cultureinfo]::InvariantCulture
    foreach ($i in 0..3) {
        [string]::Format($dot, '{0:0.00}|cast|start;spell=Arcane Blast', $at); $at += $times[$i]; $mana -= $costs[$i]
        [string]::Format($dot, '{0:0.00}|cast|succeeded;spell=Arcane Blast', $at); [string]::Format($dot, '{0:0.00}|cast|succeeded;spell=Arcane Blast', $at); [string]::Format($dot, '{0:0.00}|rage|now={1}', ($at + 0.05), $mana)
        if ($i -lt $most) { [string]::Format($dot, '{0:0.00}|charges1|now={1}', ($at + 0.02), ($i + 1)) }
        $at += 0.1
        if ($i -eq 2) { if ($most -ge 3) { Met 'three' 13.1 $at } else { Late 'three' 13.1 $at } }
    }
    Met 'fourth' ($at - 1.5) ($at + 0.5); Met 'end' ($at + 0.6) ($at + 1.6); [string]::Format($dot, '{0:0.00}|done|hits=0', ($at + 1.7))
}
Expect 'PASS' (Verdict (Blasts 2.5, 2.17, 1.83, 1.5 195, 341, 487, 633)) 'good record'
ExpectFail 'a second less' (Verdict (Blasts 2.5, 2.5, 2.5, 2.5 195, 341, 487, 633)) 'never faster'
ExpectFail 'three and a quarter' (Verdict (Blasts 2.5, 2.17, 1.83, 1.5 195, 195, 195, 195)) 'never dearer'
ExpectFail 'up to three' (Verdict (Blasts 2.5, 2.5, 2.5, 2.5 195, 195, 195, 195 0)) 'no debuff'

# --- 6.336 a fire without wood
$test = '6.336'
$good = @('0.00|ready|Caller', '0.10|bag|i4470=0;i4471=0') + (Met 'load' 0.1 14.1) + '15.00|cast|start;spell=Basic Campfire' + '25.00|cast|succeeded;spell=Basic Campfire' + (Met 'fire' 14.2 25) + (Met 'end' 25.1 27.1) + '27.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'without wood' (Verdict ((Before $good 14.5) + '15.00|error|Missing reagent: Flint and Tinder' + '59.20|timeout|fire' + (Met 'end' 59.3 61.3) + '61.40|done|hits=0')) 'it asks for flint'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'i4470=0', 'i4470=1')) 'wood in the bag'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 14.5) + '20.00|cast|interrupted;spell=Basic Campfire' + '59.20|timeout|fire' + (Met 'end' 59.3 61.3) + '61.40|done|hits=0')) 'disturbed all the time'

# --- 6.340 a drink at the shrine
$test = '6.340'
$good = @('0.00|ready|Caller', '0.10|bag|i6635=5', '0.10|buffs|names=') + (Met 'load' 0.1 14.1) + '15.00|buffs|names=Sapta Sight' + (Met 'sight' 14.2 15) + (Met 'end' 15.1 16.1) + '16.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gets Sapta Sight' (Verdict ((Before $good 14.5) + '15.00|error|Requires Shaman Shrine' + '30.20|timeout|sight' + (Met 'end' 30.3 31.3) + '31.40|done|hits=0')) 'the shrine is not found'
ExpectSetup 'no Earth Sapta' (Verdict ($good -replace 'i6635=5', 'i6635=0')) 'used up'

# --- 6.343 the disguise of the Dragonmaw
$test = '6.343'
$good = @('0.00|ready|Infiltrator', '0.10|buffs|names=Dragonmaw Illusion', '0.10|combat|on=0', '0.10|who|name=none') + (Met 'load' 0.1 14.1) + "15.00|who|name=Overlord Mor'ghor" + (Met 'overlord' 14.2 15) + (Met 'stand' 15.1 25.1) + '25.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'wears the' (Verdict ($good -replace 'Dragonmaw Illusion', '')) 'no disguise'
ExpectFail 'Nobody attacks' (Verdict ($good + '20.00|combat|on=1' + "20.00|log|SWING_DAMAGE;spell=Attack;by=Overlord Mor'ghor;to=Infiltrator;amount=5000;crit=0")) 'the camp attacks'
ExpectSetup 'no Overlord' (Verdict ((Before $good 14.5) + "29.20|timeout|overlord" + "29.20|setup|no Overlord Mor'ghor" + '29.30|done|hits=0')) 'another place'

# --- 6.344 the dead of Caer Darrow
$test = '6.344'
$good = @('0.00|ready|Medium', '0.10|who|name=none') + (Met 'load' 0.1 14.1) + (Met 'nobody' 14.2 18.2) + (Met 'worn' 18.3 24.3) + '25.00|who|name=Caer Darrow Citizen' + (Met 'citizen' 24.4 25) + '26.50|who|name=none' + (Met 'gone' 25.1 26.5) + (Met 'nobody again' 26.6 29.6) + '29.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'there is nobody' (Verdict ($good + '15.00|who|name=Caer Darrow Citizen')) 'always in sight'
ExpectFail 'can be selected' (Verdict ((Before $good 24.35) + (Late 'citizen' 24.4 36.4) + (Late 'gone' 36.5 48.5) + (Met 'nobody again' 48.6 51.6) + '51.70|done|hits=0')) 'never in sight'
ExpectFail 'taken off' (Verdict ((Before $good 25.05) + (Late 'gone' 25.1 37.1) + (Met 'nobody again' 37.2 40.2) + '40.30|done|hits=0')) 'he stays'

# --- 6.350 the names of the Judgements
$test = '6.350'
$judged = { param($at, $name) "$at|log|SPELL_DAMAGE;spell=$name;by=Commander;to=Theramore Combat Dummy;amount=300;crit=0;school=2" }
$good = @('0.00|ready|Commander', '0.10|buffs|names=') + (Met 'rest' 0.1 0.2) + (Met 'select' 0.3 13) + (Met 'command' 13.1 16) + (& $judged '18.00' 'Judgement of Command') + (Met 'judge command' 16.1 18) + (Met 'vengeance' 18.1 28) +
    (& $judged '30.00' 'Judgement of Vengeance') + (Met 'judge vengeance' 28.1 30) + (Met 'blood' 30.1 32) + (& $judged '41.00' 'Judgement of Blood') + (Met 'judge blood' 32.1 41) + (Met 'end' 41.1 42.1) + '42.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Judgement of Vengeance' (Verdict ($good -replace 'Judgement of (Command|Vengeance|Blood)', 'Judgement')) 'D-52'
ExpectFail 'Judgement of Blood' (Verdict ($good -replace 'Judgement of Blood', 'Judgement of Command')) 'the name of another seal'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 32.05) + (Late 'judge blood' 32.1 62.1) + (Met 'end' 62.2 63.2) + '63.30|done|hits=0')) 'the last one only missed'

# --- round sixteen: the tiger of Stranglethorn
$tiger = 'Young Stranglethorn Tiger'
# --- 6.221 four totems
$test = '6.221'
$good = @('0.00|ready|Totemic', '0.10|totems|names=none/none/none/none') + (Met 'load' 0.1 14.1) + '15.00|totems|names=none/Stoneskin Totem IV/none/none' + '17.00|totems|names=Searing Totem IV/Stoneskin Totem IV/none/none' +
    '19.00|totems|names=Searing Totem IV/Stoneskin Totem IV/Healing Stream Totem III/none' + '21.00|totems|names=Searing Totem IV/Stoneskin Totem IV/Healing Stream Totem III/Windfury Totem' + (Met 'four' 14.2 21) +
    '23.00|totems|names=Searing Totem IV/Earthbind Totem/Healing Stream Totem III/Windfury Totem' + (Met 'earth' 21.1 23) + (Met 'end' 23.1 25.1) + '25.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Four totems' (Verdict ((Before $good 20.5) + (Late 'four' 14.2 39.2) + '39.30|done|hits=0')) 'the fourth never stands'
ExpectFail 'takes the place' (Verdict ((Before $good 21.5) + (Late 'earth' 21.1 33.1) + '33.20|done|hits=0')) 'Stoneskin stays'
ExpectFail 'other three' (Verdict ($good -replace '^23.00\|totems\|names=Searing Totem IV', '23.00|totems|names=none')) 'the fire goes too'
ExpectSetup 'attacked too' (Verdict ($good + "20.00|log|SWING_DAMAGE;spell=Attack;by=$tiger;to=Totemic;amount=30;crit=0")) 'the tiger came'

# --- 6.226 spells on the hammer
$test = '6.226'
$blow = "log|SWING_DAMAGE;spell=Attack;by=Totemic;to=$tiger;amount=90;crit=0"
$extra = "log|SPELL_DAMAGE;spell=Windfury Attack;by=Totemic;to=$tiger;amount=120;crit=0"
$heat = "log|SPELL_DAMAGE;spell=Flametongue Attack;by=Totemic;to=$tiger;amount=20;crit=0;school=4"
$good = @('0.00|ready|Totemic', '0.10|sheet|attack=246;low=80;high=110') + (Met 'fire' 0.1 13) + (Met 'select' 13.1 14) + "18.00|$blow" + (Met 'fight' 14.1 18) + "18.05|$heat" + (Met 'burn' 18.1 18.2) + (Met 'wind' 18.3 20) + "26.00|$blow" + "26.05|$extra" + "26.05|$extra" + (Met 'twice' 20.1 26.1) +
    (Met 'rock' 30.2 32) + '32.20|sheet|attack=246;low=140;high=170' + (Met 'end' 32.1 34.1) + '34.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'twice more' (Verdict (@($good | Where-Object { $_ -ne "26.05|$extra" }) + "26.05|$extra")) 'only one extra blow'
Expect 'INCONCLUSIVE' (Verdict (@($good | Where-Object { $_ -ne "26.05|$extra" }) + "26.05|$extra" + "26.06|death|$tiger")) 'the tiger died of the first'
ExpectFail 'burns too' (Verdict ((Before (Without $good "18.05|$heat") 18.08) + "21.00|$blow" + "24.00|$blow" + (Late 'burn' 18.1 38.1) + '38.20|done|hits=0')) 'no fire'
ExpectFail 'raises the damage' (Verdict (Without $good '*low=140*')) 'Rockbiter does nothing'
ExpectFail 'raises the damage' (Verdict ($good -replace 'attack=246;low=140', 'attack=268;low=84')) 'only Unleashed Rage'
ExpectSetup 'no Windfury Attack' (Verdict ((Before $good 20.05) + (Late 'twice' 20.1 80.1) + '80.10|setup|no Windfury Attack in this fight' + '80.20|done|hits=0')) 'no luck'

# --- 6.232 Seed of Corruption
$test = '6.232'
$seed = 'log|SPELL_DAMAGE;spell=Seed of Corruption;by=Seeder;to=Scarlet Paladin'
$bolt = '20.00|log|SPELL_DAMAGE;spell=Shadow Bolt;by=Seeder;to=Scarlet Paladin;amount=1300;crit=0;school=32;unit=A'
$good = @('0.00|ready|Seeder', '0.10|marks|names=') + (Met 'select' 0.1 13) + '16.00|marks|names=Seed of Corruption' + (Met 'plant' 13.1 16) + $bolt + '20.05|marks|names=' +
    @('A', 'B', 'C' | ForEach-Object { "20.10|$seed;amount=1200;crit=0;school=32;unit=$_" }) + (Met 'burst' 16.1 20.1) + (Met 'end' 20.2 21.2) + '21.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Several paladins' (Verdict ($good -replace 'unit=[BC]', 'unit=A')) 'only one is hit'
ExpectFail 'about 1200' (Verdict ($good -replace 'amount=1200', 'amount=300')) 'hardly anything'
ExpectFail 'curse is gone' (Verdict (Without $good '20.05|marks*')) 'the curse stays'
$none = (Before $good 16.05) + $bolt + (Late 'burst' 16.1 41.1) + '41.20|done|hits=0'
ExpectFail 'bursts after' (Verdict $none) 'nothing happens'
Expect 'INCONCLUSIVE' (Verdict ($none -replace 'amount=1300', 'amount=700')) 'a bolt that was mostly resisted'

# --- 6.236 Reflective Shield
$test = '6.236'
$good = @('0.00|ready|Embracer', '0.10|buffs|names=') + (Met 'select' 0.1 13) + (Met 'shield' 13.1 14) + (Met 'pull' 14.1 18) + @(22, 24, 26 | ForEach-Object {
    "$_.00|log|SWING_DAMAGE;spell=Attack;by=$tiger;to=Embracer;amount=0;crit=0;absorbed=40"; "$_.05|log|SPELL_DAMAGE;spell=Reflective Shield;by=Embracer;to=$tiger;amount=20;crit=0;school=2" }) +
    (Met 'back' 18.1 22.1) + (Met 'end' 22.2 27.2) + '27.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'SWING_DAMAGE;(.*);amount=0;crit=0;absorbed=40', 'SWING_MISSED;$1;how=ABSORB;missed=40')) 'the client calls it a miss'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'SWING_DAMAGE;(.*);amount=0;crit=0;absorbed=40', 'SWING_MISSED;$1;how=ABSORB')) 'a miss without a number'
$breaks = $good -replace '^(2[24].00)\|log\|SWING_DAMAGE;(.*);amount=0;crit=0;absorbed=40', '$1|log|SWING_MISSED;$2;how=ABSORB'
Expect 'PASS' (Verdict ($breaks -replace '^26.00(.*)amount=0;crit=0;absorbed=40', '26.00$1amount=12;crit=0;absorbed=16' -replace '^26.05(.*)amount=20', '26.05$1amount=8')) 'only the last blow has a number'
ExpectFail 'half of' (Verdict ($breaks -replace '^26.00(.*)amount=0;crit=0;absorbed=40', '26.00$1amount=12;crit=0;absorbed=16')) 'more goes back than the shield took'
ExpectFail 'half of' (Verdict ($good -replace 'amount=20', 'amount=40')) 'all of it goes back'
ExpectFail 'Every blow' (Verdict (Without $good '24.05|*')) 'one blow without an answer'
ExpectFail 'Every blow' (Verdict ((@((Before $good 18.05) + @($good | Where-Object { $_ -like '2?.00|log*' })) + (Late 'back' 18.1 43.1)) + '43.20|done|hits=0')) 'nothing goes back'

# --- 6.246 Health Funnel, and 6.250 Mana Feed
$test = '6.246'
$good = @('0.00|ready|Demonist', '0.10|own|health=1200', '0.10|pet|name=none;health=0;max=0') + (Met 'demon' 0.1 23) + '23.00|pet|name=Grim;health=100;max=1500' + (Met 'select' 23.1 24) +
    '50.00|pet|name=Grim;health=74;max=1500' + (Met 'wounded' 24.1 50) + (Met 'funnel' 50.1 51) + @(1..6 | ForEach-Object { "$(51 + $_).00|own|health=$(1200 - 20 * $_)"; "$(51 + $_).00|log|SPELL_PERIODIC_HEAL;spell=Health Funnel;by=Demonist;to=Grim;amount=60" }) +
    (Met 'seconds' 51.1 57.1) + (Met 'over' 57.2 61) + '61.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'loses health' (Verdict (Without $good '5?.00|own*')) 'it costs nothing'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*PERIODIC_HEAL*')) 'no heal seen while the tiger strikes'
ExpectSetup 'was struck' (Verdict ($good + "54.00|log|SWING_DAMAGE;spell=Attack;by=$tiger;to=Demonist;amount=30;crit=0")) 'the tiger came to the warlock'
$test = '6.250'
$good = @('0.00|ready|Demonist', '0.10|rage|now=1000', '0.10|petmana|now=0') + (Met 'load' 0.1 14.1) + '24.00|petmana|now=900' + (Met 'demon' 14.2 24) + (Met 'learn' 24.1 24.5) + (Met 'select' 24.6 25) + '30.00|petmana|now=700' + '36.00|petmana|now=500' + (Met 'spend' 25.1 38.1) +
    '39.00|rage|now=1230' + '39.00|petmana|now=733' + (Met 'tap' 38.2 39) + (Met 'end' 39.1 40.1) + '40.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'as much mana' (Verdict (Without $good '*petmana|now=733')) 'nothing for the imp'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'petmana\|now=500', 'petmana|now=850' -replace 'petmana\|now=733', 'petmana|now=900')) 'the imp was nearly full'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'petmana\|now=500', 'petmana|now=890' -replace 'petmana\|now=733', 'petmana|now=890')) 'the imp was full'

# --- 6.249 Drain Soul
$test = '6.249'
$good = @('0.00|ready|Drainer', '0.10|xp|now=500;max=30000;level=36', '0.10|bag|i6265=5', '0.10|rage|now=700') + (Met 'select' 0.1 13) + (Met 'curse' 13.1 16) + '40.00|bars|spell=Drain Soul;channel=1;ends=5500' + "50.00|death|Hulking Mountain Lion" + (Met 'die' 16.1 50) +
    '50.10|bars|spell=none' + '50.10|xp|now=700;max=30000;level=36' + '50.10|rage|now=950' + '50.20|bag|i6265=6' + (Met 'end' 50.1 52.1) + '52.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'experience' (Verdict (Without $good '50.10|xp*')) 'no experience'
ExpectFail 'Soul Shard' (Verdict (Without $good '*i6265=6')) 'no shard'
ExpectFail 'and mana' (Verdict (Without $good '*now=950')) 'no mana'
Expect 'INCONCLUSIVE' (Verdict ($good + '49.00|bars|spell=none')) 'it died of the curse'
Expect 'PASS' (Verdict ($good + '0.10|room|free=0' + '1.00|room|free=1' + '50.20|room|free=0')) 'the shard takes the last place'
ExpectSetup 'no room' (Verdict ((Without $good '*i6265=6') + '0.10|room|free=0')) 'full bags'

# --- 6.253 Rampage
$test = '6.253'
$crit = "log|SWING_DAMAGE;spell=Attack;by=Outfitter;to=$tiger;amount=150;crit=1"
$good = @('0.00|ready|Outfitter', '0.10|charges1|now=0') + (Met 'select' 0.1 13) + '17.00|log|SWING_DAMAGE;spell=Attack;by=Outfitter;to=Young Stranglethorn Tiger;amount=70;crit=0' + (Met 'fight' 13.1 17) + "25.00|$crit" + '27.00|charges1|now=1' + (Met 'rampage' 17.1 27) +
    "35.00|$crit" + '35.10|charges1|now=2' + (Met 'grow' 27.1 35.1) + (Met 'end' 35.2 37.2) + '37.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'after a critical blow' (Verdict (Without $good '25.00|*')) 'without a critical blow'
ExpectFail 'grows with' (Verdict (Without $good '35.00|*')) 'it grows by itself'
ExpectFail 'above 5' (Verdict ($good + '36.00|charges1|now=6')) 'six'
ExpectSetup 'no second' (Verdict ((Before $good 27.05) + (Late 'grow' 27.1 55.1) + '55.10|setup|no second critical blow while Rampage lasted' + '55.20|done|hits=0')) 'no luck'

# --- 6.259 the elementals of the shaman
$test = '6.259'
$good = @('0.00|ready|Chainbolt', '0.10|totems|names=none/none/none/none') + (Met 'select' 0.1 13) + (Met 'stands' 13.1 16) + '20.00|helper|SWING_DAMAGE;spell=Attack;by=Greater Fire Elemental;to=Theramore Combat Dummy;amount=300' + (Met 'fight' 16.1 41.1) + '41.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Fire Elemental' (Verdict (Without $good '*Greater Fire*')) 'no fire'
ExpectSetup 'cooldown' (Verdict ((Before $good 13.05) + (Late 'stands' 13.1 28.1) + '28.10|setup|the totem does not stand: is its cooldown over?' + '28.20|done|hits=0')) 'a second time'
$test = '6.259-earth'
Expect 'PASS' (Verdict ($good -replace 'Fire Elemental', 'Earth Elemental')) 'good record'
ExpectFail 'Earth Elemental' (Verdict $good) 'only fire'

# --- 6.264 Aspect of the Viper
$test = '6.264'
$good = @('0.00|ready|Longshot', '0.10|rage|now=6000') + (Met 'select' 0.1 13) + (Met 'viper' 13.1 15) + '60.00|rage|now=4400' + (Met 'spend' 15.1 60) +
    '61.00|rage|now=4430' + '62.00|rage|now=4530' + '63.00|rage|now=4560' + '67.00|rage|now=4660' + '72.00|rage|now=4759' + '77.00|rage|now=4857' + '82.00|rage|now=4954' + (Met 'rest' 60.1 83.1) + '83.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'every 5 seconds' (Verdict (Without $good '[678]?.00|rage*')) 'no mana at all'
ExpectFail 'every 5 seconds' (Verdict ($good -replace '^72.00\|rage', '70.00|rage' -replace '^77.00\|rage', '72.00|rage')) 'another rhythm'
Expect 'INCONCLUSIVE' (Verdict (Without $good '[78]?.00|rage*')) 'too few to tell'

# --- 6.265 Touch of Weakness and Shadowguard
$test = '6.265'
$bite = "log|SWING_DAMAGE;spell=Attack;by=$tiger;to=Embracer;amount=40;crit=0"
$guard = "log|SPELL_DAMAGE;spell=Shadowguard;by=Embracer;to=$tiger;amount=60;crit=0;school=32"
$good = @('0.00|ready|Embracer', '0.10|marks|names=', '0.10|charges1|now=0', "0.10|enemy|health=100;dead=0") + (Met 'touch' 0.1 13) + '13.00|buffs|names=Touch of Weakness' + '15.00|buffs|names=Touch of Weakness/Shadowguard' + '15.00|charges1|now=3' + (Met 'guard' 13.1 15) + (Met 'select' 15.1 16) + (Met 'pull' 16.1 18) +
    "22.00|$bite" + (Met 'struck' 18.1 22) + "22.10|log|SPELL_DAMAGE;spell=Touch of Weakness;by=Embracer;to=$tiger;amount=50;crit=0;school=32" + '22.10|marks|names=Touch of Weakness' + '22.20|buffs|names=Shadowguard' +
    @(22, 26, 30 | ForEach-Object { "$_.10|$guard" }) + '22.20|charges1|now=2' + '26.20|charges1|now=1' + '30.20|charges1|now=0' + '30.20|buffs|names=' + (Met 'used' 22.1 30.2) + (Met 'end' 30.3 31.3) + '31.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'first blow brings' (Verdict (Without $good '*SPELL_DAMAGE;spell=Touch of Weakness*')) 'no answer'
ExpectFail 'its curse' (Verdict (Without $good '22.10|marks*')) 'no curse'
ExpectFail 'gone from the priest' (Verdict (Without $good '22.20|buffs*')) 'it stays'
ExpectFail 'three blows' (Verdict ($good + "33.50|$guard" + '34.00|buffs|names=')) 'four answers'
ExpectFail 'one in 3 seconds' (Verdict ($good -replace '^26.10\|', '24.10|')) 'too soon'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 26.15) + '27.00|enemy|health=0;dead=1' + (Late 'used' 22.1 52.1) + '52.20|done|hits=0')) 'the tiger died first'

# --- 6.266 the campfire
$test = '6.266'
$good = @('0.00|ready|Wardbreaker', '0.10|own|health=3000') + (Met 'load' 0.1 14.1) + @(20, 23, 26, 29 | ForEach-Object { "$_.00|env|type=FIRE;amount=14" }) + (Met 'burnt' 14.2 20) + (Met 'stand' 20.1 30.1) + (Met 'leave' 30.2 34.2) + (Met 'cool' 34.3 41.3) + '41.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'again and again' (Verdict (Without $good '2[369].00|env*')) 'only once'
ExpectFail 'every 3 seconds' (Verdict ($good -replace '^23.00\|env', '21.00|env')) 'too soon'
ExpectFail 'it stops' (Verdict ($good + '38.00|env|type=FIRE;amount=14')) 'it goes on outside'
ExpectFail 'same amount' (Verdict ($good -replace '^26.00\|env\|type=FIRE;amount=14', '26.00|env|type=FIRE;amount=21')) 'a critical one'
ExpectSetup 'not reached' (Verdict ((Before $good 14.15) + (Late 'burnt' 14.2 49.2) + '49.20|setup|the fire was not reached' + '49.30|done|hits=0')) 'walked past'

# --- 6.287 Talbuk Strike, and 6.288 Holy Shield
$test = '6.287'
$talbuk = 'Talbuk Thorngrazer'
$good = @('0.00|ready|Thornguard', '0.10|position|x=500000;y=500000') + (Met 'select' 0.1 13) + "17.00|log|SWING_DAMAGE;spell=Attack;by=Thornguard;to=$talbuk;amount=200;crit=0" + (Met 'fight' 13.1 17) + '30.00|bars|spell=Holy Light;channel=0;ends=3250' +
    "31.00|log|SPELL_DAMAGE;spell=Talbuk Strike;by=$talbuk;to=Thornguard;amount=200;crit=0" + '31.05|cast|interrupted;spell=Holy Light' + (Met 'thrown' 17.1 31) + '32.00|position|x=501500;y=500000' + (Met 'end' 31.1 33.1) + '33.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'thrown back' (Verdict (Without $good '32.00|position*')) 'he stands like a rock'
ExpectFail 'Holy Light ends' (Verdict ((Without $good '*interrupted*') + '32.50|cast|succeeded;spell=Holy Light')) 'the cast goes on'
Expect 'INCONCLUSIVE' (Verdict (Without $good '30.00|bars*')) 'no cast at that moment'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'SPELL_DAMAGE;spell=Talbuk Strike(.*);amount.*', 'SPELL_MISSED;spell=Talbuk Strike$1;how=MISS')) 'it misses: nothing is judged'
$test = '6.288'
$holy = "log|SPELL_DAMAGE;spell=Holy Shield;by=Thornguard;to=$talbuk;amount=155;crit=0;school=2"
$block = "log|SWING_DAMAGE;spell=Attack;by=$talbuk;to=Thornguard;amount=100;crit=0;blocked=120"
$good = @('0.00|ready|Thornguard') + (Met 'select' 0.1 13) + "17.00|log|SWING_DAMAGE;spell=Attack;by=Thornguard;to=$talbuk;amount=200;crit=0" + (Met 'fight' 13.1 17) + @(22, 26, 30, 34, 38 | ForEach-Object { "$_.00|$block"; "$_.05|$holy" }) + (Met 'blocks' 17.1 62.1) + '62.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'A block hurts' (Verdict (Without $good '*spell=Holy Shield*')) 'nothing happens'
ExpectFail 'only a block' (Verdict ($good + "45.00|$holy")) 'with an own blow'
Expect 'PASS' (Verdict ($good + "45.00|$holy" + '45.00|log|SPELL_MISSED;spell=Talbuk Strike;by=Talbuk Thorngrazer;to=Thornguard;how=BLOCK')) 'the shield stops a special blow'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '*spell=Holy Shield*') '3?.00|*')) 'too few blocks'

$test = '6.222'
$good = @('0.00|ready|Totemic', '0.05|buffs|names=', '0.05|totems|count=0;names=none/none/none/none') + '14.00|totems|count=1;names=none/Stoneskin Totem II/none/none' + (Met 'load' 0.1 14) + '15.00|buffs|names=Stoneskin' + (Met 'near' 14.1 15) + '15.05|position|x=359308;y=157975' +
    (Met 'turn' 15.02 15.06) + '18.90|position|x=365500;y=157975' + '19.00|buffs|names=' + (Met 'away' 15.1 19) + '29.00|buffs|names=Stoneskin' + (Met 'back' 19.1 29) + '31.00|totems|count=0;names=none/none/none/none' + '32.00|buffs|names=' + (Met 'click' 29.1 31) + (Met 'end' 31.1 34.1) + '34.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Far away' (Verdict ((Before $good 18.95) + (Late 'away' 15.1 30.1) + '30.20|done|hits=0')) 'the buff stays everywhere'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 15.08) + (Late 'away' 15.1 30.1) + '30.20|done|hits=0')) 'the shaman did not walk'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 15.08) + '18.90|position|x=362000;y=157975' + (Late 'away' 15.1 30.1) + '30.20|done|hits=0')) 'something stood in the way'
ExpectFail 'comes back' (Verdict ((Before $good 19.05) + (Late 'back' 19.1 39.1) + '39.20|done|hits=0')) 'the buff stays away'
ExpectFail 'The totem goes' (Verdict ((Before $good 29.05) + (Late 'click' 29.1 39.1) + '39.20|done|hits=0')) 'the totem stays'
ExpectFail 'and the buff' (Verdict (Without $good '32.00|*')) 'the buff outlives the totem'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 18.95) + '18.50|totems|count=0;names=none/none/none/none' + '19.00|buffs|names=' + (Met 'away' 15.1 19) + '40.00|done|hits=0')) 'somebody broke the totem'

$test = '6.224'
$blow = 'log|SWING_DAMAGE;spell=Attack;by=Chainbolt;to=Theramore Combat Dummy;amount=300;crit=0'
$burn = 'log|SPELL_DAMAGE;spell=Flametongue Attack;by=Chainbolt;to=Theramore Combat Dummy;amount=40;crit=0'
$good = @('0.00|ready|Chainbolt') + (Met 'select' 0.1 13) + (Met 'wind' 13.1 15) + (Met 'blow' 15.1 17) + @(20, 24, 28, 32 | ForEach-Object { "$_.00|$blow" }) + "28.10|$blow" + (Met 'twice' 17.1 77) + (Met 'fire' 77.1 79) + (Met 'calm' 79.1 81) + (Met 'change' 81.1 93) +
    @(95, 99, 103, 107 | ForEach-Object { "$_.00|$blow"; "$_.05|$burn" }) + (Met 'heat' 93.1 113) + '113.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'INCONCLUSIVE' (Verdict (Without $good '28.10|*')) 'four blows without luck'
ExpectFail 'strikes once more' (Verdict ((Without $good '28.10|*') + @(1..30 | ForEach-Object { "$(33 + $_).50|$blow" }))) 'thirty blows without luck'
ExpectFail 'burns' (Verdict (Without $good '*Flametongue Attack*')) 'no fire'
ExpectFail 'burns' (Verdict (Without $good '99.05|*')) 'a blow without fire'

$test = '6.320'
$scorch = 'cast|succeeded;spell=Scorch'
$good = @('0.00|ready|Igniter', '0.05|buffs|names=', '0.05|charges1|now=0') + (Met 'rest' 0.1 1) + (Met 'select' 1.1 13) + '14.00|buffs|names=Unstable Power' + '14.00|charges1|now=12' + (Met 'charm' 13.1 14) +
    "16.00|$scorch" + '16.10|charges1|now=11' + "18.00|$scorch" + '18.10|charges1|now=10' + "20.00|$scorch" + '20.10|charges1|now=9' + (Met 'burn' 14.1 23.1) + (Met 'over' 23.2 56) +
    '57.00|cast|succeeded;spell=Six Demon Bag' + (Met 'bag' 56.1 57) + '57.80|log|SPELL_DAMAGE;spell=Fireball;by=Igniter;to=Theramore Combat Dummy;amount=135;crit=0' + (Met 'end' 57.1 60.1) + '60.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ((Without $good '57.80|*') + '57.20|marks|names=Enveloping Winds')) 'the winds'
Expect 'PASS' (Verdict ((Without $good '57.80|*') + '57.20|debuffs|names=Polymorph')) 'a sheep'
ExpectFail 'twelve' (Verdict ($good -replace 'now=12', 'now=1')) 'one application'
ExpectFail 'Every Scorch' (Verdict (Without $good '20.10|*')) 'one Scorch costs nothing'
ExpectFail 'Every Scorch' (Verdict ($good -replace '20.10\|charges1\|now=9', '20.10|charges1|now=8')) 'one Scorch costs two'
Expect 'INCONCLUSIVE' (Verdict (Without $good '57.80|*')) 'nothing to be seen of the bag: it can be the felhound'

$test = '6.225'
$good = @('0.00|ready|Chilled', '0.05|debuffs|names=', '0.05|buffs|names=') + '13.00|buffs|names=Blessing of Might' + (Met 'bless' 0.1 13) + (Met 'select' 13.1 14) + (Met 'closer' 14.1 15) + (Met 'turn' 15.1 18) +
    '22.00|debuffs|names=Frostbolt' + (Met 'frost' 18.1 22) + '22.60|cast|succeeded;spell=Cleanse' + '22.70|debuffs|names=' + (Met 'cleanse' 22.1 22.7) + (Met 'after' 22.8 23.3) + '30.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'takes Frostbolt away' (Verdict ($good -replace '^22.70\|debuffs', '24.00|debuffs')) 'the slow runs out by itself'
ExpectFail 'leaves Blessing' (Verdict ($good + '22.71|buffs|names=')) 'the blessing goes too'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*spell=Cleanse*')) 'no Cleanse in time'
Expect 'INCONCLUSIVE' (Verdict (($good -replace '^22.60', '23.80') -replace '^22.70\|debuffs', '24.00|debuffs')) 'Cleanse came as late as the end of the slow'

# --- 6.351 Enslave Demon, and 6.355 Mind Control
$test = '6.351'
$guard = 'log|SWING_DAMAGE;spell=Attack;by=Lesser Felguard;to=Enslaver;amount=30;crit=0'
$good = @('0.00|ready|Enslaver', '0.10|petbar|level=0;names=', '0.10|petnear|ten=none', '0.10|position|x=500000;y=500000') + (Met 'select' 0.1 13) + '17.00|cast|succeeded;spell=Enslave Demon' + '17.10|petbar|level=23;names=PET_ACTION_ATTACK/Fire Shield/Knockdown' + '17.10|petnear|ten=1' + (Met 'enslave' 13.1 17.2) + (Met 'around' 17.3 19.3) +
    '22.00|position|x=503500;y=500000' + (Met 'walk' 19.4 28.4) + '29.00|petbar|level=0;names=' + (Met 'dismiss' 28.5 29) + "31.00|$guard" + (Met 'revenge' 29.1 31) + (Met 'end' 31.1 32.1) + '32.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'obeys' (Verdict ((Before (Without $good '17.10*') 17.05) + (Late 'enslave' 13.1 53.1) + '53.20|done|hits=0')) 'an empty bar'
Expect 'INCONCLUSIVE' (Verdict ((Before (Without $good '17.10*') 17.05) + '17.00|log|SPELL_MISSED;spell=Enslave Demon;by=Enslaver;to=Lesser Felguard;how=RESIST' + (Late 'enslave' 13.1 53.1) + '53.20|done|hits=0')) 'resisted every time'
ExpectSetup 'never went off' (Verdict ((Before $good 13.05) + (Late 'enslave' 13.1 53.1) + '53.20|done|hits=0')) 'no cast'
ExpectFail 'Fire Shield and' (Verdict ($good -replace 'Fire Shield/', '')) 'half a bar'
ExpectFail 'walks along' (Verdict ($good + '27.00|petnear|ten=0')) 'it stays behind'
ExpectFail 'does not strike' (Verdict ($good + "24.00|$guard")) 'it goes on fighting'
ExpectFail 'leaves the bar' (Verdict ((Before (Without $good '29.00|petbar*') 28.45) + (Late 'dismiss' 28.5 43.5) + '43.60|done|hits=0')) 'it cannot be sent away'
ExpectFail 'turns on' (Verdict ((Before $good 29.05) + (Late 'revenge' 29.1 49.1) + '49.20|done|hits=0')) 'it forgives'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 29.05) + '30.80|enemy|health=0;dead=1' + (Late 'revenge' 29.1 49.1) + '49.20|done|hits=0')) 'another one killed it first'
$test = '6.355'
$cold = 'log|SPELL_DAMAGE;spell=Frostbolt;by=Defias Rogue Wizard;to=Mindbender;amount=20;crit=0;school=16'
$wire = 'CMSG_SET_ACTIVE_MOVER MSG_MOVE_START_FORWARD CMSG_CAST_SPELL SMSG_CLIENT_CONTROL_UPDATE CMSG_SET_ACTIVE_MOVER MSG_MOVE_START_FORWARD'
$good = @('0.00|ready|Mindbender', '0.10|petbar|level=0;names=', '0.10|position|x=500000;y=500000') + (Met 'select' 0.1 13) + '17.00|cast|succeeded;spell=Mind Control' + '17.10|petbar|level=9;names=PET_ACTION_ATTACK/Frostbolt' + (Met 'control' 13.1 17.2) + (Met 'rest' 17.3 19.3) + (Met 'lead' 19.4 24.4) +
    '25.00|petbar|level=0;names=' + (Met 'stop' 24.5 25) + "28.00|$cold" + (Met 'revenge' 25.1 28) + '29.00|position|x=501200;y=500000' + (Met 'own' 28.1 31.1) + '31.20|done|hits=0'
Expect 'PASS' (Verdict $good -packets $wire) 'good record'
Expect 'PASS' (Verdict $good -packets 'CMSG_CAST_SPELL CMSG_FAR_SIGHT CMSG_MOVE_NOT_ACTIVE_MOVER CMSG_SET_ACTIVE_MOVER MSG_MOVE_START_FORWARD') 'the list of the server skipped its own packet'
ExpectFail 'obeys' (Verdict ((Before (Without $good '17.10*') 17.05) + (Late 'control' 13.1 53.1) + '53.20|done|hits=0') -packets $wire) 'nothing happens'
ExpectSetup 'never went off' (Verdict ((Before $good 13.05) + (Late 'control' 13.1 53.1) + '53.20|done|hits=0') -packets $wire) 'no cast'
ExpectFail 'Frostbolt on the bar' (Verdict ($good -replace 'PET_ACTION_ATTACK/', '') -packets $wire) 'no attack'
ExpectFail 'do not move the priest' (Verdict ($good + '21.00|position|x=501000;y=500000') -packets $wire) 'the priest walks'
ExpectFail 'takes over' (Verdict $good -packets 'CMSG_SET_ACTIVE_MOVER MSG_MOVE_START_FORWARD CMSG_CAST_SPELL SMSG_CLIENT_CONTROL_UPDATE') 'the client keeps the priest'
ExpectFail 'walks with it' (Verdict $good -packets 'CMSG_CAST_SPELL SMSG_CLIENT_CONTROL_UPDATE CMSG_SET_ACTIVE_MOVER') 'the wizard stands'
Expect 'INCONCLUSIVE' (Verdict $good -packets 'CMSG_CAST_SPELL (gap) SMSG_PET_SPELLS MSG_MOVE_START_FORWARD') 'packets were lost between two looks'
Expect 'INCONCLUSIVE' (Verdict $good -packets 'CMSG_CAST_SPELL CMSG_SET_ACTIVE_MOVER (gap) SMSG_PET_SPELLS') 'the steps were lost between two looks'
Expect 'PASS' (Verdict $good -packets "(gap) $wire") 'packets were lost, but not these'
ExpectFail 'control stops' (Verdict ((Before (Without $good '25.00|petbar*') 24.45) + (Late 'stop' 24.5 94.5) + '94.60|done|hits=0') -packets $wire) 'forever'
ExpectFail 'attacks the priest' (Verdict ((Before $good 25.05) + (Late 'revenge' 25.1 45.1) + '45.20|done|hits=0') -packets $wire) 'it forgives'
ExpectFail 'priest again' (Verdict (Without $good '29.00|position*') -packets $wire) 'the priest is stuck'

# --- 6.337, 6.339 and 6.347 toys and trinkets
$test = '6.337'
$good = @('0.00|ready|Tinkerer', '0.10|buffs|names=') + '13.00|buffs|names=Noggenfogger Elixir' + (Met 'drink' 0.1 13) + (Met 'more' 13.1 27.1) + '29.00|buffs|names=Noggenfogger Elixir/Flip Out' + (Met 'eat' 27.2 31.2) + '31.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'Flip Out', 'Yaaarrrr')) 'a pirate'
ExpectFail 'Noggenfogger' (Verdict ((Before $good 0.2) + (Late 'drink' 0.1 30.1) + '30.20|done|hits=0')) 'nothing happens'
ExpectFail 'Deviate Delight' (Verdict ($good -replace '/Flip Out', '')) 'only a meal'
$test = '6.339'
$axe = "16.00|log|SPELL_DAMAGE;spell=The Decapitator;by=Tinkerer;to=$tiger;amount=530;crit=0"
$good = @('0.00|ready|Tinkerer', '0.10|marks|names=', '0.10|buffs|names=', '0.10|debuffs|names=') + (Met 'select' 0.1 13) + $axe + (Met 'axe' 13.1 16) + "19.00|log|SWING_MISSED;spell=Attack;by=$tiger;to=Tinkerer;how=DODGE" + (Met 'answer' 16.1 19) +
    '21.00|cast|succeeded;spell=Shrink Ray' + '21.10|marks|names=Shrink Ray' + (Met 'ray' 19.1 21) + (Met 'end' 21.1 23.1) + '23.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '21.10\|marks', '21.10|debuffs')) 'the gnome shrinks'
ExpectFail 'The axe costs' (Verdict ($good -replace 'amount=530', 'amount=5')) 'a scratch'
$missed = (Before $good 13.05) + (Late 'axe' 13.1 38.1) + '38.20|done|hits=0'
ExpectFail 'The axe costs' (Verdict ($missed + '15.00|cast|succeeded;spell=The Decapitator')) 'the axe flies and does nothing'
ExpectSetup 'never left' (Verdict ($missed + '15.00|error|Target needs to be in front of you.')) 'the back to the tiger'
ExpectFail 'tiger attacks' (Verdict ((Before $good 16.05) + (Late 'answer' 16.1 31.1) + '31.20|done|hits=0')) 'it does not care'
ExpectFail '6.338' (Verdict (Without $good '21.10|*')) 'the ray does nothing'
$test = '6.347'
$good = @('0.00|ready|Trancer', '0.10|charges1|now=0') + (Met 'select' 0.1 13) + @(1..4 | ForEach-Object { "$(13 + 2 * $_).00|charges1|now=$_" }) + (Met 'save' 13.1 21) + '22.00|log|SPELL_HEAL;spell=Holy Energy;by=Trancer;to=Trancer;amount=400;crit=0' + '22.10|charges1|now=0' + (Met 'use' 21.1 22.1) + (Met 'end' 22.2 23.2) + '23.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'saves up' (Verdict ((Before $good 14) + (Late 'save' 13.1 43.1) + '43.20|done|hits=0')) 'nothing is saved'
ExpectFail 'lets it go' (Verdict ((Before $good 21.05) + (Late 'use' 21.1 33.1) + '33.20|done|hits=0')) 'the use does nothing'
ExpectFail '100 for each' (Verdict ($good -replace 'amount=400', 'amount=100')) 'only one of them'
ExpectFail '100 for each' (Verdict (Without $good '*SPELL_HEAL*')) 'no heal'

# --- 6.358 to 6.363 and 6.368: everyone wears everything
$test = '6.358'
$good = @('0.00|ready|Novice', '0.50|hand|item=none', '0.50|off|item=none', '0.50|bag|i2024=1;i2131=1;i2362=1', '1.00|red2024|text=Requires Level 16', '1.00|red2131|text=', '1.00|red2362|text=') + (Met 'before' 0.1 14) +
    '14.50|hand|item=2024' + '14.60|skill2|name=Two-Handed Swords;rank=1;bonus=0;max=5' + (Met 'two hands' 14.1 17) + '17.50|hand|item=2131' + '17.60|skill1|name=Swords;rank=1;bonus=0;max=5' + (Met 'sword' 17.1 20) + '20.50|off|item=2362' + (Met 'shield' 20.1 23) + '23.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Espadon is worn' (Verdict ((Without $good '14.*') + '14.50|error|You must reach level 16 to use that item.' + '14.10|step|two hands')) 'the level is asked for'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '14.50*') '14.60*')) 'nothing worn and nothing said'
ExpectFail 'kind of the Shortsword' (Verdict ($good -replace 'red2131\|text=', 'red2131|text=Sword')) 'the kind is red'
ExpectFail 'kind of the Worn Wooden Shield' (Verdict ($good -replace 'red2362\|text=', 'red2362|text=Shield')) 'the shield is red'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|red2131|*')) 'the tooltip was not read'
ExpectFail '1 of 5: Shortsword' (Verdict (Without $good '*|skill1|*')) 'no skill in the window'
ExpectFail '1 of 5: Espadon' (Verdict ($good -replace 'Two-Handed Swords;rank=1;bonus=0;max=5', 'Two-Handed Swords;rank=5;bonus=0;max=5')) 'the skill begins full'
ExpectFail '1 of 5: Shortsword' (Verdict ($good -replace '\|name=Swords;rank=1;bonus=0;max=5', '|name=Swords;rank=1;bonus=0;max=300')) 'the maximum of a trained weapon'
ExpectFail 'stays in the hand' (Verdict ($good + '20.60|hand|item=none')) 'the shield takes the sword away'
ExpectSetup 'hands are not empty' (Verdict ($good -replace '0.50\|hand\|item=none', '0.50|hand|item=2131')) 'after an earlier run'

$test = '6.360'
$swing = 'by=Dabbler;to=Theramore Combat Dummy'
function Swings([double] $from, [int] $count) { 0..($count - 1) | ForEach-Object { ('{0:0.00}' -f ($from + 2.6 * $_)).Replace(',', '.') + $(if ($_ % 5 -eq 4) { "|log|SWING_MISSED;spell=Attack;$swing;how=MISS" } else { "|log|SWING_DAMAGE;spell=Attack;$swing;amount=9;crit=0" }) } }
$good = @('0.00|ready|Dabbler', '0.50|hand|item=none', '0.50|sheet|crit=410', '0.50|known|names=Shoot') + (Met 'bare' 0.1 14) + '14.50|hand|item=2131' + '14.60|sheet|crit=0' + '14.60|skill|name=Swords;rank=1;bonus=0;max=5' + (Met 'sword' 14.1 17) + (Met 'fight' 17.1 20) + (Swings 20 24) +
    '30.00|skill|name=Swords;rank=2;bonus=0;max=5' + '45.00|skill|name=Swords;rank=3;bonus=0;max=5' + '60.00|skill|name=Swords;rank=4;bonus=0;max=5' + '80.00|skill|name=Swords;rank=5;bonus=0;max=5' + (Met 'five' 20.1 80.1) + (Swings 82.4 21) + (Met 'more' 80.2 135.2) + '136.00|known|names=Shoot/Shoot' + (Met 'bow' 135.3 139.3) + '139.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stays at 5 of 5' (Verdict ($good + '100.00|skill|name=Swords;rank=6;bonus=0;max=5')) 'it goes on'
ExpectFail 'stays at 5 of 5' (Verdict ($good -replace 'max=5', 'max=300')) 'the maximum of a trained weapon'
ExpectFail 'chance on a critical blow' (Verdict ($good -replace 'sheet\|crit=0', 'sheet|crit=410')) 'the window keeps its chance'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'sheet\|crit=410', 'sheet|crit=0')) 'no chance without the sword either'
ExpectFail 'No blow is critical' (Verdict ($good + "90.00|log|SWING_DAMAGE;spell=Attack;$swing;amount=18;crit=1")) 'a critical blow'
ExpectFail 'one more Shoot' (Verdict (Without $good '136.00*')) 'no Shoot with the bow'
$never = (Before $good 20.05) + (Swings 20 80) + (Late 'five' 20.1 240.1) + '240.20|done|hits=0'
ExpectFail 'grows to 5' (Verdict $never) 'eighty blows and nothing learned'
Expect 'INCONCLUSIVE' (Verdict ((Before $good 20.05) + (Swings 20 30) + (Late 'five' 20.1 240.1) + '240.20|done|hits=0')) 'too few blows'
ExpectSetup 'worn already' (Verdict ($good -replace '0.50\|hand\|item=none', '0.50|hand|item=2131')) 'after an earlier run'
ExpectSetup 'not worn' (Verdict (Without $good '14.50*')) 'the sword stays in the bag'

$test = '6.361'
$words = 'error|You cannot cast with a shield before you learn War Caster.'
$good = @('0.00|ready|Shieldmage', '0.50|off|item=none', '0.50|known|names=') + (Met 'bare' 0.1 16) + '16.50|off|item=2362' + (Met 'shield' 16.1 19) + "19.50|$words" + '19.55|error|Must have the proper item equipped' + "22.00|$words" + (Met 'refused' 19.1 25) +
    '25.50|off|item=none' + (Met 'off' 25.1 28) + '29.00|cast|succeeded;spell=Frost Armor' + (Met 'cast' 28.1 29) + '29.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'fails with the shield' (Verdict ((Without (Without $good '19.5*') '22.00*') + '20.00|cast|succeeded;spell=Frost Armor')) 'the shield does not matter'
ExpectFail 'says why' (Verdict (Without $good '*War Caster.')) 'other words'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '19.5*') '22.00*')) 'the key did not arrive'
ExpectSetup 'without the shield either' (Verdict ((Before $good 28.05) + (Late 'cast' 28.1 40.1) + "30.00|$words" + '40.20|done|hits=0')) 'never cast'
ExpectSetup 'not worn' (Verdict (Without $good '16.50*')) 'no shield'
ExpectSetup 'did not come off' (Verdict (Without $good '25.50*')) 'the shield stays on'
ExpectSetup 'knows War Caster already' (Verdict ($good -replace 'known\|names=', 'known|names=War Caster')) 'the feat was learned'

$test = '6.368'
$good = @('0.00|ready|Warcaster', '0.50|off|item=none', '0.50|known|names=War Caster', '12.50|off|item=2362') + (Met 'shield' 0.1 16) + '17.00|cast|succeeded;spell=Frost Armor' + (Met 'cast' 16.1 17) + (Met 'end' 17.1 18.1) + '18.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'in the book' (Verdict ($good -replace 'names=War Caster', 'names=')) 'no name: the client patch is not there'
$refused = (Before $good 16.05) + (Late 'cast' 16.1 28.1) + '28.20|done|hits=0'
ExpectFail 'works with the shield' (Verdict ($refused + "17.00|$words")) 'refused all the same'
Expect 'INCONCLUSIVE' (Verdict $refused) 'the key did not arrive'
ExpectSetup 'not worn' (Verdict (Without $good '12.50*')) 'no shield'

$test = '6.362'
function Burns([double] $from, [int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; ('{0:0.00}' -f ($from + 1.7 * $i)).Replace(',', '.') + "|log|SPELL_DAMAGE;spell=Scorch;by=Ironmage;to=Theramore Combat Dummy;amount=$amount;crit=0;school=4" } }
$frame = @('0.00|ready|Ironmage', '0.50|bag|i12422=1', '0.50|sheet|armor=80;firecrit=500') + (Met 'bare' 0.1 16) + (Met 'rest' 16.1 16.2) + (Met 'select' 16.3 18) + (Met 'light' 18.1 54.1) + (Met 'calm' 54.2 68) + '68.50|bag|i12422=0' + '68.50|sheet|armor=650;firecrit=100' + (Met 'dress' 68.1 71) +
    (Met 'again' 71.1 73) + (Met 'heavy' 73.1 119.1) + (Met 'end' 119.2 121.2) + '121.30|done|hits=0'
$light = 62, 68, 71, 65, 59, 70, 66, 63, 68, 61
$plate = 47, 51, 53, 49, 44, 52, 50, 47, 51, 46
$good = $frame + (Burns 18 $light) + (Burns 73 $plate)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'three quarters' (Verdict ($frame + (Burns 18 $light) + (Burns 73 $light))) 'plate costs no damage'
ExpectFail 'three quarters' (Verdict ($frame + (Burns 18 $light) + (Burns 73 ($plate | ForEach-Object { [int] ($_ * 0.8) })))) 'plate costs too much'
ExpectFail 'A fifth' (Verdict ($good -replace 'firecrit=100', 'firecrit=500')) 'the critical chance stays'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Burns 18 $light) + (Burns 73 $plate[0..4]))) 'too few'
Expect 'PASS' (Verdict (($good -replace 'amount=71;crit=0', 'amount=106;crit=1') -replace 'amount=44;crit=0', 'amount=30;crit=0;resisted=14')) 'a critical one, and one partly resisted'
ExpectSetup 'not in the bag' (Verdict ($good -replace 'i12422=1', 'i12422=0')) 'the plate did not come off'
ExpectSetup 'not worn' (Verdict (Without $good '68.50*')) 'the plate stays in the bag'
ExpectSetup 'fight does not end' (Verdict ((Before $good 54.15) + (Late 'calm' 54.2 94.2) + '94.20|setup|the fight does not end' + '94.30|done|hits=0')) 'a guard keeps the dummy in the fight'

$test = '6.363'
function Casts([string] $mage, [string] $spell, [double] $from, [int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; ('{0:0.00}' -f ($from + 4 * $i)).Replace(',', '.') + "|ally|SPELL_DAMAGE;spell=$spell;by=$mage;to=Theramore Combat Dummy;amount=$amount;crit=0" } }
$frame = @('0.00|ready|Ironhelper') + (Met 'plate' 0.1 13) + (Met 'cloth' 13.1 16) + (Met 'fight' 16.1 19) + (Met 'burn' 19.1 129.1) + '129.20|done|hits=0'
$cloth = (Casts 'Clothmage' 'Frostbolt' 19 460, 475, 450, 470) + (Casts 'Clothmage' 'Fire Blast' 20 500, 520, 510)
$good = $frame + $cloth + (Casts 'Platemage' 'Frostbolt' 21 340, 352, 345) + (Casts 'Platemage' 'Fire Blast' 22 380, 385, 390)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'three quarters' (Verdict ($frame + $cloth + ($cloth -replace 'Clothmage', 'Platemage'))) 'plate costs nothing'
Expect 'INCONCLUSIVE' (Verdict ($frame + $cloth + (Casts 'Platemage' 'Frostbolt' 21 340, 352, 345))) 'too few'
Expect 'INCONCLUSIVE' (Verdict ($frame + $cloth + (Casts 'Platemage' 'Scorch' 21 340, 352, 345, 350, 360))) 'other spells'
Expect 'PASS' (Verdict ($good + '50.00|ally|SPELL_DAMAGE;spell=Frostbolt;by=Platemage;to=Theramore Combat Dummy;amount=700;crit=1')) 'a critical one'
ExpectSetup 'Platemage cast nothing' (Verdict ($frame + $cloth)) 'one stands idle'

# --- 6.328 Mangle and Shred
$test = '6.328'
$frame = @('0.00|ready|Shredder', '0.50|combo|count=0', '0.50|marks|names=') + (Met 'cat' 0.1 2) + (Met 'select' 2.1 3) + (Met 'plain' 3.1 53.1) + (Met 'mangle' 53.2 55) + (Met 'stronger' 55.1 130.1) + (Met 'end' 130.2 131.2) + '131.30|done|hits=0'
function Shreds([double] $from, [int[]] $amounts) { $i = 0; foreach ($amount in $amounts) { $i++; ('{0:0.00}' -f ($from + 6 * $i)).Replace(',', '.') + "|log|SPELL_DAMAGE;spell=Shred;by=Shredder;to=Theramore Combat Dummy;amount=$amount;crit=0" } }
$mangled = '54.90|log|SPELL_DAMAGE;spell=Mangle (Cat);by=Shredder;to=Theramore Combat Dummy;amount=420;crit=0', '54.95|marks|names=Mangle (Cat)', '55.00|combo|count=1'
$weak = 600, 640, 580, 620, 610
$good = $frame + $mangled + (Shreds 4 $weak) + (Shreds 57 ($weak | ForEach-Object { [int] ($_ * 1.3) }))
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'combo point' (Verdict ($good -replace 'combo\|count=1', 'combo|count=0')) 'no combo point'
ExpectFail '30 percent' (Verdict ($frame + $mangled + (Shreds 4 $weak) + (Shreds 57 $weak))) 'Shred stays the same'
ExpectFail '30 percent' (Verdict ($frame + $mangled + (Shreds 4 $weak) + (Shreds 57 ($weak | ForEach-Object { [int] ($_ * 1.7) })))) 'far too strong'
Expect 'INCONCLUSIVE' (Verdict ($frame + $mangled + (Shreds 4 $weak[0..1]) + (Shreds 57 $weak))) 'too few'
Expect 'PASS' (Verdict ($good + '80.50|log|SPELL_DAMAGE;spell=Shred;by=Shredder;to=Theramore Combat Dummy;amount=1700;crit=1')) 'a critical one'
Expect 'PASS' (Verdict ($good -replace '(spell=Shred.*)crit=0', '$1crit=1')) 'only critical ones'
ExpectFail '30 percent' (Verdict (($frame + $mangled + (Shreds 4 $weak) + (Shreds 57 $weak)) -replace '(spell=Shred.*)crit=0', '$1crit=1')) 'a critical Shred stays the same'
Expect 'INCONCLUSIVE' (Verdict ($frame + $mangled + (Shreds 4 $weak) + ((Shreds 57 ($weak | ForEach-Object { 2 * $_ })) -replace 'crit=0', 'crit=1'))) 'plain ones against critical ones'
Expect 'PASS' (Verdict ($good + '94.00|marks|names=' + '94.10|log|SPELL_DAMAGE;spell=Shred;by=Shredder;to=Theramore Combat Dummy;amount=790;crit=0' + '95.00|marks|names=Mangle (Cat)')) 'the mark ends in the same moment'
Expect 'INCONCLUSIVE' (Verdict ($frame + ($mangled -replace 'count=1', 'count=5') + '53.00|combo|count=5' + (Shreds 4 $weak[0..1]))) 'already five points'
ExpectSetup 'behind the dummy' (Verdict ($frame + '10.00|error|You must be behind your target.')) 'not behind it'

# --- 6.280 to 6.292: what a companion does by itself. One record of a helper: summon, select, fight.
function Company([string] $owner) { @("0.00|ready|$owner") + (Met 'summon' 0.1 3) + (Met 'select' 3.1 4) + (Met 'fight' 4.1 6) }
function Ally([double] $at, [string] $by, [string] $spell, [int] $amount = 300, [string] $kind = 'SPELL_DAMAGE') { ('{0:0.00}' -f $at).Replace(',', '.') + "|ally|$kind;spell=$spell;by=$by;to=Theramore Combat Dummy;amount=$amount;crit=0" }
function Missed([double] $at, [string] $by, [string] $spell) { ('{0:0.00}' -f $at).Replace(',', '.') + "|ally|SPELL_MISSED;spell=$spell;by=$by;to=Theramore Combat Dummy" }

$test = '6.281'
$frame = (Company 'Lifetap') + (Met 'burn' 6.1 86.1) + '86.20|done|hits=0'
$strikes = @(1..5 | ForEach-Object { Ally (5 + 4 * $_) 'Shiv' 'Sinister Strike' })
$good = $frame + $strikes + (Ally 27 'Shiv' 'Eviscerate' 2100) + @(1..5 | ForEach-Object { Ally (28 + 5 * $_) 'Shiv' 'Sinister Strike' }) + (Ally 55 'Shiv' 'Eviscerate' 2200)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'five points' (Verdict ($frame + $strikes[0..2] + (Ally 27 'Shiv' 'Eviscerate' 900))) 'after three'
ExpectFail 'five points' (Verdict ($frame + $strikes[0..3] + (Missed 25 'Shiv' 'Sinister Strike') + (Ally 27 'Shiv' 'Eviscerate' 900))) 'a missed Sinister Strike gives no point'
Expect 'PASS' (Verdict ($good + (Missed 26 'Shiv' 'Eviscerate'))) 'an Eviscerate that misses keeps the points'
ExpectFail 'uses Eviscerate' (Verdict ($frame + $strikes + ($strikes -replace '\.00\|', '.50|'))) 'ten Sinister Strikes and no Eviscerate'
Expect 'INCONCLUSIVE' (Verdict ($frame + $strikes)) 'too short'
ExpectSetup 'not summoned' (Verdict ('0.00|ready|Lifetap', '0.10|step|summon', '30.20|timeout|summon', '30.20|setup|companion was not summoned', '30.30|done|hits=0')) 'no companion'

$test = '6.290'
$frame = (Company 'Shiv') + '6.00|enemy|health=95;dead=0' + '40.00|enemy|health=30;dead=0' + '50.00|enemy|health=18;dead=0' + '6.00|petmana|now=20' + '50.00|petmana|now=45'
$good = $frame + (Met 'execute' 6.1 52) + (Ally 51.9 'Execute' 'Execute' 1200) + '51.95|petmana|now=0' + '53.50|petmana|now=12' + (Met 'end' 52.1 54.1) + '54.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Not before 20' (Verdict ($good -replace 'health=18', 'health=27')) 'too early'
Expect 'PASS' (Verdict (($good -replace 'health=18', 'health=25') + '51.79|enemy|health=17;dead=0' + '51.95|enemy|health=10;dead=0')) 'a blow of a moment earlier made it weak'
ExpectFail 'Not before 20' (Verdict (($good -replace 'health=18', 'health=27') + '51.95|enemy|health=10;dead=0')) 'weak only by Execute itself'
ExpectFail 'rage is gone' (Verdict (Without $good '51.95*')) 'the rage stays'
Expect 'PASS' (Verdict ((Without $good '51.95*') + '51.70|petmana|now=0')) 'the rage goes a moment earlier'
ExpectFail 'uses Execute' (Verdict ($frame + (Late 'execute' 6.1 126.1) + '126.20|done|hits=0')) 'never, though the enemy is weak'
Expect 'INCONCLUSIVE' (Verdict ((Without $frame '50.00|enemy*') + (Late 'execute' 6.1 126.1) + '126.20|done|hits=0')) 'the enemy never got weak'

$test = '6.292'
$frame = (Company 'Execute') + '3.00|petbar|level=70;names=Life Tap/Soulshatter/Shadow Bolt' + '3.00|pet|name=Lifetap;health=100;max=4070' + '3.00|petmana|now=4400' + '10.00|petmana|now=3980' + '15.00|petmana|now=3560' + '20.00|petmana|now=3140' +
    (Met 'drain' 6.1 31.1) + (Met 'tap' 31.2 38.2) + (Met 'after' 38.3 53.3) + '53.40|done|hits=0'
$good = $frame + '33.00|petmana|now=3722' + '33.00|pet|name=Lifetap;health=86;max=4070' + '37.00|petmana|now=3302' + '45.00|petmana|now=3380'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gives it mana' (Verdict $frame) 'the click does nothing'
ExpectFail 'takes health' (Verdict ($good -replace 'health=86', 'health=100')) 'it costs nothing'
ExpectFail 'by itself' (Verdict ($good + '48.00|petmana|now=3900')) 'again without a click'
ExpectFail 'by itself' (Verdict ($good + '22.00|petmana|now=3722' + '26.00|petmana|now=3140')) 'before the click'
ExpectSetup 'not on the bar' (Verdict ($good -replace 'Life Tap/', '')) 'another bar'
ExpectSetup 'used no mana' (Verdict (Without (Without (Without $good '10.00*') '15.00*') '20.00*')) 'nothing to gain'

$test = '6.280'
$frame = (Company 'Spellhaste') + (Met 'burn' 6.1 56.1) + '56.20|done|hits=0'
$auto = @(0..15 | ForEach-Object { Ally (6 + 2.9 * $_) 'Longshot' 'Auto Shot' 700 'RANGE_DAMAGE' })
$good = $frame + $auto + @(0..7 | ForEach-Object { Ally (7 + 6.1 * $_) 'Longshot' 'Arcane Shot' 650 })
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'and Arcane Shot' (Verdict ($frame + $auto)) 'only Auto Shot'
ExpectFail 'ready again' (Verdict ($frame + $auto + @(0..15 | ForEach-Object { Ally (7 + 3 * $_) 'Longshot' 'Arcane Shot' 650 }))) 'no cooldown'
ExpectFail 'ready again' (Verdict ($frame + $auto + @(0..3 | ForEach-Object { Ally (7 + 14 * $_) 'Longshot' 'Arcane Shot' 650 }))) 'waits far too long'
ExpectFail 'shoots Auto Shot' (Verdict (Without $good '*Auto Shot*')) 'no Auto Shot'
Expect 'PASS' (Verdict ((Without $good '25.30*') + (Missed 25.3 'Longshot' 'Arcane Shot'))) 'a shot that misses is a shot too'

$test = '6.285'
$frame = (Company 'Longshot') + '3.00|petbar|level=70;names=Fireball/Fire Blast/Arcane Missiles' + (Met 'missiles' 6.1 11) + (Met 'all' 11.1 23.1) + '23.20|done|hits=0' + (Ally 5.9 'Spellhaste' 'Fireball' 700)
$five = @(0..4 | ForEach-Object { Ally (10.9 + $_) 'Spellhaste' 'Arcane Missiles' 264 })
$good = $frame + $five + (Ally 19 'Spellhaste' 'Fireball' 760)
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Five missiles' (Verdict (Without $good '14.90*')) 'four'
ExpectFail 'Five missiles' (Verdict ($good + (Ally 15.9 'Spellhaste' 'Arcane Missiles' 264))) 'six'
ExpectFail 'nothing else' (Verdict ($good + (Ally 12.5 'Spellhaste' 'Fire Blast' 700))) 'another spell in between'
Expect 'PASS' (Verdict ($good + (Ally 11.3 'Spellhaste' 'Fireball' 700))) 'a Fireball that was in the air'
ExpectFail 'with damage' (Verdict ($good -replace 'amount=264', 'amount=0')) 'no damage'
Expect 'PASS' (Verdict ((Without $good '12.90*') + (Missed 12.9 'Spellhaste' 'Arcane Missiles'))) 'one resisted'
Expect 'INCONCLUSIVE' (Verdict ((Company 'Longshot') + '3.00|petbar|level=70;names=Fireball/Fire Blast/Arcane Missiles' + (Late 'missiles' 6.1 21.1) + '21.20|done|hits=0')) 'the click did not arrive'
ExpectSetup 'not on the bar' (Verdict ($good -replace '/Arcane Missiles\b', '')) 'another bar'

$test = '6.291'
$frame = @('0.00|ready|Keepaway') + (Met 'summon' 0.1 3) + (Met 'select' 3.1 4) + '1.00|enemycast|spell=none;bar=0'
$good = $frame + (Met 'kick' 4.1 9.6) + '9.10|enemycast|spell=Frostbolt;bar=1' + ((Ally 9.55 'Kicker' 'Kick' 13) -replace 'Theramore Combat Dummy', 'Defias Rogue Wizard') + '9.60|enemycast|spell=none;bar=0' + (Met 'rest' 9.7 14) + '14.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ((Without $good '9.60|enemycast*') + '9.50|enemycast|spell=none;bar=0')) 'the bar goes a moment before the line'
ExpectFail 'Only while' (Verdict ((Without $good '9.10*') + '4.50|enemycast|spell=Frostbolt;bar=1' + '7.00|enemycast|spell=none;bar=0')) 'without a cast'
ExpectFail 'cast bar' (Verdict (Without $good '9.60|enemycast*')) 'the cast goes on'
$never = $frame + (Late 'kick' 4.1 44.1) + '44.20|done|hits=0' + '9.10|enemycast|spell=Frostbolt;bar=1' + '12.10|enemycast|spell=none;bar=0' + '13.00|enemycast|spell=Frostbolt;bar=1'
ExpectFail 'uses Kick' (Verdict $never) 'never'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Late 'kick' 4.1 44.1) + '44.20|done|hits=0')) 'the wizard cast nothing'

# --- 6.254, 6.255 and 6.341: after a death
$test = '6.254'
$frame = @('0.00|ready|Stonekeeper', '0.50|life|state=alive;health=934;mana=1798', '0.50|popup|one=none;two=none') + (Met 'stone' 0.1 4) + (Met 'stored' 4.1 8) + (Met 'fight' 8.1 14) + (Met 'dead' 14.1 32) + (Met 'window' 32.1 35.1) +
    '31.90|position|x=500000;y=400000' + '32.00|life|state=dead;health=0;mana=1300' + '32.10|popup|one=Release Spirit;two=Use Soulstone'
$good = $frame + (Met 'up' 35.2 36) + '35.95|life|state=alive;health=400;mana=700' + (Met 'end' 36.1 37.1) + '37.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'offers the Soulstone' (Verdict ($good -replace 'two=Use Soulstone', 'two=none')) 'no second button'
ExpectFail 'gets up' (Verdict ($frame + (Late 'up' 35.2 50.2) + '50.30|done|hits=0')) 'the button does nothing'
ExpectFail '400 health' (Verdict ($good -replace 'health=400;mana=700', 'health=934;mana=1798')) 'with everything'
Expect 'PASS' (Verdict ($good -replace 'health=400', 'health=130')) 'the elemental has already struck'
ExpectFail 'same place' (Verdict ($good + '35.96|position|x=540000;y=430000')) 'at the graveyard'
ExpectSetup 'did not die' (Verdict ((Before $good 14.05) + (Late 'dead' 14.1 104.1) + '104.10|setup|the warlock did not die' + '104.20|done|hits=0')) 'alive all the time'

$test = '6.255'
$frame = @('0.00|ready|Ankhbearer', '0.50|life|state=alive;health=315;mana=1090', '0.50|popup|one=none;two=none', '0.50|bag|i17030=1', '0.50|sheet|armor=80;health=740') + (Met 'dead' 0.1 8) + (Met 'window' 8.1 11.1) +
    '0.50|position|x=500000;y=400000' + '8.00|life|state=dead;health=0;mana=1090' + '8.10|popup|one=Release Spirit;two=Reincarnation'
$good = $frame + (Met 'up' 11.2 12) + '11.95|life|state=alive;health=148;mana=218' + '12.10|bag|i17030=0' + (Met 'end' 12.1 13.1) + '13.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'offers Reincarnation' (Verdict ($good -replace 'two=Reincarnation', 'two=none')) 'no second button'
ExpectFail 'gets up' (Verdict ($frame + (Late 'up' 11.2 26.2) + '26.30|done|hits=0')) 'the button does nothing'
ExpectFail 'fifth' (Verdict ($good -replace 'health=148', 'health=740')) 'with all its health'
ExpectFail 'Ankh is gone' (Verdict (Without $good '12.10|bag*')) 'the Ankh stays'
ExpectFail 'same place' (Verdict ($good + '11.96|position|x=540000;y=430000')) 'at the graveyard'
ExpectSetup 'earlier run' (Verdict ($good -replace 'i17030=1', 'i17030=0')) 'no Ankh to begin with'

$test = '6.341'
$frame = @('0.00|ready|Faller', '0.50|life|state=dead;health=0;mana=0', '0.50|falling|on=0') + (Met 'dead' 0.1 2) + (Met 'ghost' 2.1 4) + '3.95|life|state=ghost;health=1;mana=0' + (Met 'graveyard' 4.1 10.1) + (Met 'jump' 10.2 22.2) + (Met 'walk' 22.3 25.3) + '25.40|done|hits=0' +
    '4.00|position|x=500000;y=400000' + '15.00|position|x=516000;y=399000' + '24.00|position|x=519000;y=399000'
$good = $frame + '14.00|falling|on=1' + '16.60|falling|on=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'No damage' (Verdict ($good + '16.60|env|type=FALLING;amount=1')) 'the fall hurts'
ExpectFail 'keeps 1 health' (Verdict ($good + '16.60|life|state=ghost;health=0;mana=0')) 'the ghost has no health left'
ExpectFail 'walk on' (Verdict (Without $good '24.00*')) 'it stands still for ever'
Expect 'INCONCLUSIVE' (Verdict $frame) 'it did not fall'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '16\.60\|falling', '14.50|falling')) 'a small step'
ExpectSetup 'not released' (Verdict ((Before $good 2.05) + (Late 'ghost' 2.1 32.1) + '32.10|setup|the spirit was not released' + '32.20|done|hits=0')) 'the window does not answer'

# --- 6.377 the logout
$log = '11:22:19.748 WARN  o.t.w.w.TickMetrics - slow tick 176.1 ms: auctions 0.0, save.flush.one 2.0, creatures 143.8',
    '11:22:20.748 WARN  o.t.w.w.TickMetrics - slow tick 101.0 ms: auctions 0.0, save.flush.one 96.5, creatures 3.0',
    '11:22:21.000 WARN  o.t.w.p.CharacterSaveWriter - save of characters [12] lost: Deadlock found', '11:22:22.000 INFO  o.t.w.w.World - tick'
$faults = SaveFaults $log
if ($faults.Slow -ne 1 -or $faults.Lost -ne 1 -or $faults.Measured -ne 2) { throw "save faults: $faults" }
if ((SaveFaults @()).Measured -ne 0) { throw 'save faults in an empty log' }
# Since D-93 a world can go on for hours without a slow tick; the line of its start says that it measures.
$start = '07:14:11.749 INFO  o.t.world.WorldMain - Build: c8fed60 (2026-12-29 14:09)'; $on = '07:14:48.292 INFO  o.t.w.w.TickMetrics - tick metrics on: warn > 100 ms, report every 60 s'
if (!(SaveFaults @($start, $on)).Measured) { throw 'a world without slow ticks that does measure' }
if ((SaveFaults (@($start, $on) + $log + $start)).Measured) { throw 'only the start before this one measured' }
$cases += 4
$test = '6.377'
$all = '50000/25000/1000000/12584,28053x800'
$first = @('0.00|ready|Defender', "3.00|kept|all=$all") + (Met 'look' 0.1 8.1) + '8.20|done|hits=0'
$good = $first + "0.00|previous|character=Defender;active=nil;kept=$all"
$server = "{}`nserver saves slow=0 lost=0 measured=12"
Expect 'PASS' (Verdict $good 20 $server) 'good record'
Expect 'PASS' (Verdict $first 20 $server) 'the first run'
Expect 'PASS' (Verdict ($good -replace 'kept=.*', 'kept=1/2/3/4' -replace 'character=Defender', 'character=Shiv') 20 $server) 'the run before was of another character'
ExpectFail 'slow tick' (Verdict $good 20 ($server -replace 'slow=0', 'slow=1')) 'the save holds up the world'
ExpectFail 'is lost' (Verdict $good 20 ($server -replace 'lost=0', 'lost=1')) 'a lost save'
ExpectFail 'the same' (Verdict ($good -replace 'all=50000', 'all=52000') 20 $server) 'another place'
ExpectFail 'the same' (Verdict ($good -replace 'all=(.*)x800', 'all=$1x799') 20 $server) 'an item less'
Expect 'INCONCLUSIVE' (Verdict $good 20 '{}') 'the log was not read'
ExpectSetup 'does not measure' (Verdict $good 20 ($server -replace 'measured=12', 'measured=0')) 'TickMetrics is off'

# --- Round 22
$test = '6.390'
$good = @('0.00|ready|Brewscholar', '0.10|bag|i2553=1') + (Met 'load' 0.1 0.2) + '15.00|chat|You have learned how to create a new item: Elixir of Minor Agility.' + '15.10|bag|i2553=0' + (Met 'read' 0.3 15.2) + (Met 'end' 15.3 17.3) + '17.40|done|hits=0'
Expect 'PASS' (Verdict $good 20 'CMSG_USE_ITEM') 'good record'
ExpectFail 'says what' (Verdict (Without $good '*|chat|*') 20 'CMSG_USE_ITEM') 'nothing is learned'
ExpectFail 'used up' (Verdict (@('0.00|ready|Brewscholar', '0.10|bag|i2553=1') + (Met 'load' 0.1 0.2) + (Late 'read' 0.3 20.3) + '20.40|done|hits=0') 20 'CMSG_USE_ITEM') 'the recipe stays'

$test = '6.394'
$good = @('0.00|ready|Feastgoer') + (Met 'list' 0.1 13) + '13.00|chat|Running: 2 Feast of Winter Veil, 34 Brew of the Month December' + (Met 'on' 13.2 14) + (Met 'there' 14.1 15) + (Met 'off' 15.1 16) + (Met 'gone' 16.1 23.1) + (Met 'nobody' 23.2 23.3) +
    '24.00|chat|Running: 34 Brew of the Month December' + (Met 'list again' 23.4 24) + (Met 'on again' 24.1 25) + (Met 'back' 25.1 26) + '26.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'he is gone' (Verdict ((Without $good '*nobody') + (Late 'nobody' 23.2 25.2))) 'he stays'
ExpectFail 'sits in' (Verdict ((Without $good '*|there') + (Late 'there' 14.1 29.1))) 'he is not there'
ExpectFail 'comes back' (Verdict ((Without $good '*|back') + (Late 'back' 25.1 40.1))) 'he does not come back'
ExpectFail 'no longer has number 2' (Verdict ($good -replace 'Running: 34', 'Running: 2 Feast of Winter Veil, 34')) 'the list does not change'
ExpectSetup 'may not use' (Verdict (@('0.00|ready|Feastgoer', '13.00|chat|You do not have access to that command.') + (Late 'list' 0.1 40.1) + '40.20|done|hits=0')) 'no rights'

$test = '6.395'
$good = @('0.00|ready|Fairgoer') + (Met 'before' 0.1 17.1) + (Met 'nobody' 17.2 17.3) + (Met 'on' 17.4 18) + (Met 'there' 18.1 19) + (Met 'look' 19.1 23.1) + (Met 'off' 23.2 24) + (Met 'after' 24.1 31.1) + (Met 'empty' 31.2 31.3) + '31.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'comes with' (Verdict ((Without $good '*|there') + (Late 'there' 18.1 33.1))) 'no fair'
ExpectFail 'goes with' (Verdict ((Without $good '*|empty') + (Late 'empty' 31.2 33.2))) 'the fair stays'
ExpectSetup 'already there' (Verdict (@('0.00|ready|Fairgoer') + (Met 'before' 0.1 17.1) + (Late 'nobody' 17.2 19.2) + '19.20|setup|the fair was already there' + '19.30|done|hits=0')) 'the first Sunday of the month'

$test = '6.403'
$blow = { param($at, $by) "$at|log|SWING_DAMAGE;spell=Attack;by=$by;to=Packhunter;amount=40;crit=0" }
$start = @('0.00|ready|Packhunter') + (Met 'wake' 0.1 13) + (Met 'pass by' 13.1 17) + (Met 'pull' 17.1 20) + '20.50|foe|n=1;guid=0x1' + (& $blow '20.50' 'Witherbark Troll')
$more = @('23.00|foe|n=2;guid=0x2', '23.50|foe|n=3;guid=0x3', (& $blow '23.00' 'Witherbark Troll'), (& $blow '23.20' 'Witherbark Headhunter'), '24.00|log|SPELL_DAMAGE;spell=Shadow Bolt;by=Witherbark Shadowcaster;to=Packhunter;amount=60;crit=0')
$rest = (Met 'fight' 20.1 27.1) + (Met 'away' 27.2 55) + '55.10|done|hits=0'
Expect 'PASS' (Verdict ($start + $more + $rest)) 'good record'
ExpectFail 'three Witherbark' (Verdict ($start + (Without $more '*|foe|*') + $rest)) 'one troll'
ExpectFail 'Headhunter' (Verdict ($start + (Without $more '*Headhunter*') + $rest)) 'one stays behind'
ExpectFail 'within some seconds' (Verdict ($start + ($more -replace '^24\.00', '26.50') + $rest)) 'one comes late'
ExpectSetup 'before the pull' (Verdict ($start + $more + $rest + (& $blow '16.00' 'Witherbark Troll'))) 'they saw the character'

$test = '6.406'
$blow = { param($at, $extra) "$at|log|SWING_DAMAGE;spell=Attack;by=Starving Mountain Lion;to=Bolter;amount=20;crit=0$extra" }
$front = { param($count) @(0..($count - 1) | ForEach-Object { & $blow ('{0:0.00}' -f (33 + 1.3 * $_)).Replace(',', '.') }) }
$start = @('0.00|ready|Bolter', '0.10|buffs|names=Battle Shout', '15.00|buffs|names=Travel Pony') + (Met 'mount' 0.1 15) + (Met 'fight' 30 32) + (Met 'front' 32.1 62)
$good = $start + (& $front 22) + (& $blow '64.00') + (& $blow '66.00') + '66.00|log|SPELL_AURA_APPLIED;spell=Dazed;by=Starving Mountain Lion;to=Bolter' + '66.10|buffs|names=' + (Met 'back' 62.1 66.1) + (Met 'end' 66.2 68.2) + '68.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'goes on in the fight' (Verdict ($good + '33.00|buffs|names=')) 'the fight itself ends the ride'
ExpectFail 'pony is gone' (Verdict (Without $good '66.10|buffs*')) 'dazed, and still in the saddle'
ExpectFail 'from the front dazes' (Verdict ($good + '45.00|log|SPELL_AURA_APPLIED;spell=Dazed;by=Starving Mountain Lion;to=Bolter')) 'dazed from the front'
ExpectSetup 'fewer than 22' (Verdict (@('0.00|ready|Bolter', '15.00|buffs|names=Travel Pony') + (Met 'mount' 0.1 15) + (Late 'front' 32.1 92.1) + (& $front 12) + '92.10|setup|fewer than 22 blows from the front' + '92.20|done|hits=0')) 'he parries too much'
$late = $start + (& $front 22) + (Late 'back' 62.1 96.1) + '96.20|done|hits=0'
ExpectFail 'in the back dazes' (Verdict ($late + @(0..20 | ForEach-Object { & $blow "$(64 + $_).50" }))) 'never dazed in 21 blows'
Expect 'INCONCLUSIVE' (Verdict ($late + @(0..9 | ForEach-Object { & $blow "$(64 + 2 * $_).00" }))) 'too few blows'
# As in run 20261227-205426: a quarter turn, so that the lion stood beside the rider. Nobody parries or blocks a blow in the back.
ExpectSetup 'not behind' (Verdict ($late + @(0..20 | ForEach-Object { & $blow "$(64 + $_).50" }) + '71.00|log|SWING_MISSED;spell=Attack;by=Starving Mountain Lion;to=Bolter;how=PARRY')) 'a parried blow in the back'
ExpectSetup 'not behind' (Verdict ($late + @(0..20 | ForEach-Object { & $blow "$(64 + $_).50" }) + (& $blow '71.00' ';blocked=9'))) 'a blocked blow in the back'
ExpectSetup 'dazed before' (Verdict ($good + '31.00|log|SPELL_AURA_APPLIED;spell=Dazed;by=Starving Mountain Lion;to=Bolter')) 'a blow in the back before it stood face to face'

$test = '6.407'
$sharp = { param($count, $crits) @(0..($count - 1) | ForEach-Object { ('{0:0.00}' -f (21 + 1.4 * $_)).Replace(',', '.') + "|ally|SWING_DAMAGE;spell=Attack;by=Sharpeye;to=Theramore Combat Dummy;amount=300;crit=$([int] ($_ -lt $crits))" }) }
$own = { param($count, $crits) @(0..($count - 1) | ForEach-Object { ('{0:0.00}' -f (21 + 3 * $_)).Replace(',', '.') + "|log|SWING_DAMAGE;spell=Attack;by=Duellist;to=Theramore Combat Dummy;amount=60;crit=$([int] ($_ -lt $crits))" }) }
$frame = @('0.00|ready|Duellist') + (Met 'summon' 0.1 14) + (Met 'own' 14.1 17) + (Met 'fight' 17.1 20) + (Met 'blows' 20.1 160.1) + '160.20|done|hits=0'
Expect 'PASS' (Verdict ($frame + (& $sharp 100 93) + (& $own 46 33))) 'good record'
Expect 'PASS' (Verdict ($frame + (& $sharp 100 86) + (& $own 46 39) + '50.00|ally|SWING_MISSED;spell=Attack;by=Sharpeye;to=Theramore Combat Dummy;how=MISS')) 'one miss, and both at the edge of what luck does'
ExpectFail 'as its rating says' (Verdict ($frame + (& $sharp 100 75) + (& $own 46 33))) 'as often as without rating: what every companion had before'
ExpectFail 'seldom misses' (Verdict ($frame + (& $sharp 100 93) + (& $own 46 33) + @(30..44 | ForEach-Object { "$_.00|ally|SWING_MISSED;spell=Attack;by=Sharpeye;to=Theramore Combat Dummy;how=MISS" }))) 'one of seven misses'
Expect 'INCONCLUSIVE' (Verdict ($frame + (& $sharp 69 63) + (& $own 46 33))) 'too few blows'
Expect 'INCONCLUSIVE' (Verdict ($frame + (& $sharp 100 93) + (& $own 46 43))) 'everybody strikes critically here'
ExpectSetup 'not summoned' (Verdict (@('0.00|ready|Duellist') + (Late 'summon' 0.1 30.1) + '30.10|setup|companion was not summoned' + '30.20|done|hits=0')) 'no companion'

$test = '6.408-self'
$good = @('0.00|ready|Sturdy', '1.00|sheet|armor=100;health=5664;strength=150') + (Met 'look' 0.1 16.1) + '16.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'health=5664', 'health=1')) 'the window is still empty'

$test = '6.408'
$good = @('0.00|previous|character=Sturdy;health=5664;tutorials=nil', '0.00|ready|Kingmaker', '0.10|pet|name=none;health=0;max=0') + (Met 'summon' 0.1 14) + '14.10|pet|name=Sturdy;health=100;max=5664' + (Met 'look' 14.1 20.1) + (Met 'select' 20.2 21) +
    '23.00|pet|name=Sturdy;health=98;max=5804' + (Met 'kings' 21.1 23) + '27.00|pet|name=Sturdy;health=100;max=5804' + (Met 'fill' 23.1 53.1) + '53.20|done|hits=0' + '55.00|pet|name=none;health=0;max=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'same health' (Verdict ($good -replace 'max=5664', 'max=4902')) 'without his talents'
ExpectFail 'gives him more' (Verdict ($good -replace 'max=5804', 'max=5664')) 'the blessing does nothing'
ExpectFail 'fills up' (Verdict (Without $good '27.00|pet*')) 'it stays at the old maximum'
ExpectSetup 'run 6.408-self' (Verdict ($good -replace 'character=Sturdy;health=5664', 'character=Duellist;health=nil')) 'another character'
ExpectSetup 'no Blessing' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 21.05 }) + (Late 'kings' 21.1 41.1) + '41.10|setup|no Blessing of Kings on Sturdy' + '41.20|done|hits=0')) 'no blessing'

$quiet = "{}`nserver log new=0"
$test = '6.409-on'
$good = @('0.00|ready|Firstbow', '0.10|tutorials|count=0;on=0') + (Met 'load' 0.1 14.1) + (Met 'reset' 14.2 17.2) + '17.30|done|hits=0'
Expect 'PASS' (Verdict $good 20 $quiet) 'good record'
ExpectFail 'without an error' (Verdict $good 20 ($quiet -replace 'new=0', 'new=1')) 'the server could not save'
Expect 'INCONCLUSIVE' (Verdict $good 20 '{}') 'nobody read world.log'

$test = '6.409-off'
$good = @('0.00|ready|Firstbow', '0.10|tutorials|count=1;on=1', '0.10|tutorial|id=1') + (Met 'load' 0.1 14.1) + (Met 'tip' 14.2 14.3) + (Met 'off' 14.4 17.4) + '17.50|done|hits=0'
Expect 'PASS' (Verdict $good 20 $quiet) 'good record'
ExpectFail 'without an error' (Verdict $good 20 ($quiet -replace 'new=0', 'new=1')) 'the server could not save (D-67)'
ExpectSetup 'no tip' (Verdict (@('0.00|ready|Firstbow') + (Met 'load' 0.1 14.1) + (Late 'tip' 14.2 45.2) + '45.20|setup|no tip came: run 6.409-on first' + '45.30|done|hits=0') 20 $quiet) 'no tip at all'

$test = '6.409'
$good = @('0.00|previous|character=Firstbow;health=nil;tutorials=1', '0.00|ready|Firstbow', '0.10|tutorials|count=0;on=0') + (Met 'load' 0.1 14.1) + (Met 'look' 14.2 45.2) + '45.30|done|hits=0'
Expect 'PASS' (Verdict $good 20 $quiet) 'good record'
ExpectFail 'No tip' (Verdict ($good + '3.00|tutorials|count=1;on=1') 20 $quiet) 'a tip comes back (D-67)'
ExpectFail 'without an error' (Verdict $good 20 ($quiet -replace 'new=0', 'new=2')) 'the server could not save (D-67)'
Expect 'INCONCLUSIVE' (Verdict @($good | Where-Object { [double] $_.Split('|')[0] -lt 20 -and $_ -notlike '*look*' }) 20 $quiet) 'the record breaks off'
ExpectSetup 'run 6.409-off' (Verdict ($good -replace 'tutorials=1$', 'tutorials=0') 20 $quiet) 'no tip in the login before'

$test = '6.493b-before'
$good = @('0.00|ready|Bidder', '0.10|mail|waiting=1') + (Met 'look' 0.1 22.1) + '22.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'waiting=1', 'waiting=0')) 'no letter: 6.178 did not run'

$test = '6.493b'
$anew = "server up minutes=3`nserver log new=0"
$good = @('0.00|previous|character=Bidder;minutes=6;mail=1', '0.00|ready|Bidder', '0.10|mail|waiting=0') + (Met 'look' 0.1 22.1) + '22.20|done|hits=0'
Expect 'PASS' (Verdict $good 20 $anew) 'good record'
ExpectFail 'no mail' (Verdict ($good -replace 'waiting=0', 'waiting=1') 20 $anew) 'the letter of the old character (D-95)'
ExpectFail 'no mail' (Verdict ($good + '9.00|mail|waiting=1' + '9.10|mail|waiting=0') 20 $anew) 'a letter for a moment'
ExpectFail 'whole character' (Verdict $good 20 ($anew -replace 'new=0', 'new=1')) 'a part could not be read (D-94)'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|mail|*') 20 $anew) 'nobody looked at the mail'
Expect 'INCONCLUSIVE' (Verdict $good 20 'server up minutes=3') 'nobody read world.log'
ExpectSetup 'run 6.178' (Verdict ($good -replace 'mail=1', 'mail=0') 20 $anew) 'no letter before'
ExpectSetup 'run 6.178' (Verdict ($good -replace 'character=Bidder', 'character=Shipmate') 20 $anew) 'somebody else before'
ExpectSetup 'not started anew' (Verdict ($good -replace 'waiting=0', 'waiting=1') 20 ($anew -replace 'minutes=3', 'minutes=95')) 'the same world'
ExpectSetup 'since when' (Verdict $good 20 'server log new=0') 'no word about the start'

$test = '6.423'
$start = @('0.00|ready|Midcaller', '0.10|combat|on=0', '0.10|portrait|shown=0;name=none;drawn=0;bar=0') + (Met 'summon' 0.1 14) + (Met 'pull' 30 32) + '32.10|combat|on=1'
$good = $start + (Met 'imp' 32.2 44) + '46.00|petcast|spell=Firebolt' + '44.10|petbar|level=50;names=PET_ACTION_ATTACK/Firebolt' + (Met 'along' 44.1 54.1) + (Met 'over' 54.2 60) + '60.00|combat|on=0' + '60.20|portrait|shown=1;name=Pizrik;drawn=1;bar=1' + (Met 'end' 60.1 63.1) + '63.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'fights along' (Verdict (Without $good '*spell=Firebolt*')) 'it looks on'
ExpectFail 'fights along' (Verdict ((Without $good '*spell=Firebolt*') + '60.10|petcast|spell=Firebolt')) 'only after the fight'
ExpectFail 'bar and window' (Verdict ($good -replace 'drawn=1;bar=1', 'drawn=1;bar=0')) 'no bar after the fight'
ExpectFail 'blocked' (Verdict ($good + '45.00|blocked|by=CompanionPartyBar;call=PetActionBarFrame:Show()')) 'a protected call'
Expect 'INCONCLUSIVE' (Verdict ($good + '40.00|combat|on=0')) 'the fight was over before the imp came'

$test = '6.425'
$good = @('0.00|ready|Tamer', '0.10|pet|name=Cat;health=100;max=1100', '0.10|petbar|level=30;names=Attack/Follow', '0.10|portrait|shown=1;name=Cat;drawn=0;bar=1') + (Met 'there' 0.1 16.1) + (Met 'summon' 16.2 18) + (Met 'dismiss' 18.1 24) + '24.10|pet|name=none;health=0;max=0' + '24.10|portrait|shown=0;name=none;drawn=0;bar=0' +
    (Met 'away' 24.1 27.1) + '28.00|pet|name=Cat;health=100;max=1100' + '28.00|portrait|shown=1;name=Cat;drawn=0;bar=1' + (Met 'call' 27.2 28.1) + (Met 'back' 28.2 31.2) + (Met 'other' 31.3 32) + '32.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'sends it away' (Verdict (Without $good '24.10|pet|*')) 'the tiger stays'
ExpectFail 'brings it back' (Verdict (@($good | Where-Object { $_ -notmatch 'call|back|other|^28|done' }) + (Late 'call' 27.2 47.2) + '47.30|done|hits=0')) 'it does not come'
ExpectFail 'window and bar' (Verdict ($good + '30.00|portrait|shown=1;name=Cat;drawn=0;bar=0')) 'no bar'
ExpectFail 'Outfitter is still' (Verdict ((Without $good '*|other') + (Late 'other' 31.3 41.3))) 'the companion is gone'
ExpectSetup 'no tiger' (Verdict ($good -replace '^0\.10\|pet\|name=Cat', '0.10|pet|name=none')) 'no pet'

$test = '6.426'
$good = @('0.00|ready|Tamer', '0.10|pet|name=none;health=0;max=0', '0.10|rage|now=1350') + (Met 'nobody' 0.1 0.2) + (Met 'load' 0.3 14.3) + '14.80|error|You do not have a pet' + (Met 'call' 14.4 17.4) + '17.90|error|You do not have a pet' + (Met 'revive' 17.5 29.5) + '29.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Call Pet says' (Verdict (Without $good '14.80*')) 'silence'
ExpectFail 'no cast of Revive' (Verdict ($good + '18.00|cast|start;spell=Revive Pet;by=Tamer')) 'the old cast of ten seconds'
ExpectFail 'No mana' (Verdict ($good + '28.00|rage|now=270')) 'it costs mana'
ExpectSetup 'already has' (Verdict (@('0.00|ready|Tamer') + (Late 'nobody' 0.1 20.1) + '20.10|setup|the hunter already has a pet' + '20.20|done|hits=0')) 'after 6.420'

# The Hearthstone with two companions. The walk at the end is 15 yards.
$home1 = (Met 'home' 24 38) + '38.00|inside|on=0;zone=Elwynn Forest' + (Met 'arrive' 38.1 42.1) + '43.00|near|ten=1' + (Met 'porter' 42.2 43) + (Met 'pathmate' 43.1 44) + '40.00|position|x=500000;y=500000'
$walked = (Met 'walk' 47 52) + '50.00|position|x=500000;y=506500' + '53.00|near|ten=0' + (Met 'left behind' 52.1 55.1) + '55.90|near|ten=1' + (Met 'along' 55.2 56) + (Met 'end' 56.1 57.6) + '57.70|done|hits=0'
$called = (Met 'first' 0.1 14) + (Met 'second' 14.1 16) + '14.00|chat|Companion summoned: Porter' + '16.00|chat|Companion summoned: Pathmate'
foreach ($who in @(@('6.433', 'Hearther', 'told'), @('6.434', 'Voyager', 'stay'), @('6.435', 'Bailer', 'stay'))) {
    $test = $who[0]
    $good = @("0.00|ready|$($who[1])", '0.10|inside|on=0;zone=Westfall', '0.10|near|ten=0') + $called + (Met $who[2] 44.1 46.6) + $home1 + $walked
    if ($test -eq '6.435') { $good += (Met 'select' 16.1 17) + (Met 'fight' 17.1 20) + '20.00|ally|SWING_DAMAGE;spell=Attack;by=Porter;to=Theramore Combat Dummy;amount=30;crit=0' + '35.00|ally|SWING_DAMAGE;spell=Attack;by=Porter;to=Theramore Combat Dummy;amount=30;crit=0' }
    Expect 'PASS' (Verdict $good 20 'CMSG_USE_ITEM') 'good record'
    ExpectFail 'Pathmate is there' (Verdict ((Without $good '*|pathmate') + (Late 'pathmate' 43.1 53.1)) 20 'CMSG_USE_ITEM') 'one is left behind'
    ExpectFail 'called again' (Verdict ($good + '40.00|chat|Companion summoned: Porter') 20 'CMSG_USE_ITEM') 'it was called again'
    ExpectFail 'stays where' (Verdict ($good -replace '^53\.00\|near\|ten=0', '53.00|near|ten=1') 20 'CMSG_USE_ITEM') 'it does not stay'
    ExpectFail 'Pathmate follows' (Verdict ($good -replace '^55\.90\|near\|ten=1', '55.90|near|ten=0') 20 'CMSG_USE_ITEM') 'it does not follow'
    Expect 'INCONCLUSIVE' (Verdict ($good -replace 'y=506500', 'y=501000') 20 'CMSG_USE_ITEM') 'a wall in front of the character'
    ExpectSetup 'not used: No' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 24 }) + '26.00|error|No' + (Late 'home' 24 99) + '99.10|done|hits=0') 20 'CMSG_USE_ITEM') 'the stone still waits'
}
ExpectFail 'does not fight at home' (Verdict ($good + '45.00|ally|SWING_DAMAGE;spell=Attack;by=Porter;to=Theramore Combat Dummy;amount=30;crit=0') 20 'CMSG_USE_ITEM') 'it fights on'
Expect 'INCONCLUSIVE' (Verdict (Without $good '35.00*') 20 'CMSG_USE_ITEM') 'the fight was over long before'

# --- round 24
$test = '2.6d'
$good = @('0.00|ready|Shocker', '14.00|pet|name=Bruised;health=100;max=900') + (Met 'wounded' 16 30) + '30.00|pet|name=Bruised;health=60;max=900' + (Met 'companion' 30.1 31) +
    '32.00|log|SPELL_HEAL;spell=Holy Shock;by=Shocker;to=Bruised;amount=365;crit=0' + '32.10|pet|name=Bruised;health=97;max=900' + (Met 'heal' 31.1 32) + (Met 'end' 32.1 34.1) + '34.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '32\.10\|pet', '31.90|pet')) 'the bar comes before the line in the log'
ExpectFail 'heals the companion' (Verdict ($good -replace 'amount=365', 'amount=36')) 'too little'
ExpectFail 'health bar goes up' (Verdict (Without $good '32.10|pet*')) 'only a line in the log'
ExpectFail 'heals the companion' (Verdict (@('0.00|ready|Shocker', '30.00|pet|name=Bruised;health=60;max=900') + (Late 'heal' 31.1 51.1) + '51.20|done|hits=0')) 'no heal'
ExpectSetup 'companion died' (Verdict ($good + '31.50|pet|name=Bruised;health=0;max=900')) 'the lion was faster'

$test = '2.9'
$own = { param([int[]] $health) $at = 60.0; foreach ($value in $health) { $at += 2; ('{0:0.00}' -f $at).Replace(',', '.') + "|own|health=$value" } }
$frame = @('0.00|ready|Gravebite', '0.10|own|health=4000') + (Met 'wound' 40 50) + '50.00|own|health=1700' + (Met 'eat' 50.1 61) + (Met 'full' 61.1 71.1) + (Met 'end' 71.2 72.2) + '72.30|done|hits=0'
Expect 'PASS' (Verdict ($frame + (& $own 1980, 2260, 2540, 2820, 3100))) 'good record'
ExpectFail 'every 2 seconds' (Verdict ($frame + (& $own 1780, 1860, 1940, 2020, 2100))) 'only what comes back by itself'
ExpectFail 'third in all' (Verdict ($frame + (& $own 1905, 2110, 2315, 2520, 2521))) 'less than it should be'
ExpectFail 'begins' (Verdict (@('0.00|ready|Gravebite', '50.00|own|health=1700') + (Late 'eat' 50.1 62.1) + '62.20|done|hits=0')) 'the spell does nothing'
ExpectSetup 'too far away' (Verdict (@('0.00|ready|Gravebite', '50.00|own|health=1700', '51.00|error|There are no nearby corpses to eat') + (Late 'eat' 50.1 62.1) + '62.20|done|hits=0')) 'the body is out of reach'

$test = '6.187'
$good = @('0.00|ready|Lookout', '0.10|who|name=none') + (Met 'hidden' 0.1 20.1) + '31.00|who|name=Wildthorn Lurker' + (Met 'seen' 20.2 31) + '33.00|log|SWING_DAMAGE;spell=Attack;by=Wildthorn Lurker;to=Lookout;amount=40;crit=0' + (Met 'fight' 31.1 33) + (Met 'blow' 33.1 35) + (Met 'end' 35.1 37.1) + '37.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'From 35 yards' (Verdict ($good + '14.00|who|name=Wildthorn Lurker')) 'it does not hide'
ExpectFail 'when I am close' (Verdict ($good -replace '20\.2\|step', '29|step')) 'it appears at the first step'
ExpectSetup 'on the way' (Verdict (@('0.00|ready|Lookout') + (Met 'hidden' 0.1 20.1) + (Late 'seen' 20.2 65.2) + '65.20|setup|no Wildthorn Lurker on the way' + '65.30|done|hits=0')) 'walked past it'

$test = '6.233'
$good = @('0.00|ready|Rager', '20.00|log|SWING_DAMAGE;spell=Attack;by=Rager;to=Theramore Combat Dummy;amount=90;crit=0', '26.00|log|SWING_DAMAGE;spell=Attack;by=Rager;to=Theramore Combat Dummy;amount=190;crit=1', '26.10|petbuffs|names=Unleashed Rage') +
    (Met 'rage' 18 26.1) + (Met 'both' 26.2 26.3) + (Met 'over' 26.4 36.1) + '36.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (($good -replace '26\.4\|step', '26.4|step' -replace '36\.1\|met', '38.6|met' -replace '36\.20', '38.70') + '28.50|log|SWING_DAMAGE;spell=Attack;by=Rager;to=Theramore Combat Dummy;amount=190;crit=1')) 'one more critical blow makes it last longer'
ExpectFail 'also to the companion' (Verdict (@('0.00|ready|Rager', '26.00|log|SWING_DAMAGE;spell=Attack;by=Rager;to=Theramore Combat Dummy;amount=190;crit=1') + (Met 'rage' 18 26.1) + (Late 'both' 26.2 30.2) + '30.30|done|hits=0')) 'only the shaman'
ExpectFail 'ten seconds' (Verdict ($good -replace '36\.1\|met', '30.1|met')) 'gone too soon'
ExpectFail 'gives Unleashed Rage' (Verdict (@('0.00|ready|Rager', '26.00|log|SWING_DAMAGE;spell=Attack;by=Rager;to=Theramore Combat Dummy;amount=190;crit=1') + (Late 'rage' 18 108) + '108.10|done|hits=0')) 'the talent does nothing'
Expect 'INCONCLUSIVE' (Verdict (@('0.00|ready|Rager') + (Late 'rage' 18 108) + '108.10|done|hits=0')) 'no critical blow'

$test = '6.238'
$bite = { param($at, $to) "$at|$(if ($to -eq 'Linker') { 'log' } else { 'ally' })|SWING_DAMAGE;spell=Attack;by=Young Stranglethorn Tiger;to=$to;amount=32;crit=0" }
$good = @('0.00|ready|Linker') + (Met 'demon' 0.1 24) + '25.00|buffs|names=Demon Armor/Soul Link/Master Demonologist/Demonic Knowledge' + '25.00|petbuffs|names=Soul Link/Master Demonologist/Demonic Knowledge' + (Met 'link' 24.1 25) + (Met 'look' 25.1 27.1) +
    '40.00|buffs|names=Demon Armor/Master Demonologist/Demonic Knowledge' + (Met 'imp' 27.2 40) + (Met 'without' 40.1 42.1) + (Met 'back' 42.2 55) + (Met 'again' 55.1 58) + (Met 'fight' 60 70) + '58.00|pet|name=Zargak;health=100;max=1200' + (Met 'share' 70.1 90) + '89.00|pet|name=Zargak;health=92;max=1200' + (Met 'end' 90.1 90.6) + '90.70|done|hits=0' +
    @(0..11 | ForEach-Object { & $bite "$(70 + $_).50" 'Linker'; "$(70 + $_).50|ally|SPELL_DAMAGE;spell=Soul Link;by=Linker;to=Zargak;amount=8;crit=0" })
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '89.50|pet|name=Zargak;health=100;max=1200')) 'the demon heals between two blows'
Expect 'PASS' (Verdict ($good -replace 'to=Zargak;amount=8', 'to=Zargak;amount=7')) 'the server rounds down'
ExpectFail 'a fifth' (Verdict (Without $good '*Soul Link;by=Linker*')) 'the link takes nothing'
ExpectFail 'a fifth' (Verdict ($good -replace 'to=Zargak;amount=8', 'to=Zargak;amount=32')) 'the link takes everything'
ExpectFail 'a fifth' (Verdict ($good -replace 'to=Zargak;amount=8', 'to=Zargak;amount=4')) 'the link takes a tenth'
ExpectFail 'health bar' (Verdict (Without $good '89.00|pet*')) 'only lines in the log'
ExpectFail 'on the voidwalker' (Verdict ($good -replace 'petbuffs\|names=Soul Link/Master Demonologist/Demonic Knowledge', 'petbuffs|names=Soul Link')) 'the demon has nothing of the talents'
ExpectFail 'With the imp' (Verdict ($good -replace '40\.00\|buffs\|names=Demon Armor', '40.00|buffs|names=Soul Link/Demon Armor')) 'the link stays with the imp'
ExpectSetup 'struck the voidwalker' (Verdict ($good + (& $bite '75.00' 'Zargak'))) 'the voidwalker fought'

$test = '6.251'
$good = @('0.00|ready|Lastbreath', '0.10|life|state=alive;health=900;mana=1200', '0.10|popup|one=none;two=none', '0.10|position|x=1000;y=1000') + (Met 'fight' 14 25) + '40.00|log|SWING_DAMAGE;spell=Attack;by=Hulking Mountain Lion;to=Lastbreath;amount=40;crit=0' +
    '40.10|life|state=alive;health=900;mana=1200' + (Met 'spirit' 25.1 40.2) + (Met 'look' 40.3 41.3) + (Met 'heal' 41.4 44) + (Met 'walk' 44.1 46.1) + '55.20|life|state=dead;health=0;mana=0' + (Met 'dead' 46.2 55.2) + '55.30|popup|one=Release Spirit;two=none' + (Met 'end' 55.3 57.3) + '57.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'makes a spirit' (Verdict (@('0.00|ready|Lastbreath', '0.10|life|state=alive;health=900;mana=1200', '40.10|life|state=dead;health=0;mana=300') + (Late 'spirit' 25.1 115.1) + '115.20|done|hits=0')) 'simply dead'
Expect 'INCONCLUSIVE' (Verdict (@('0.00|ready|Lastbreath', '0.10|life|state=alive;health=900;mana=1200') + (Late 'spirit' 25.1 115.1) + '115.20|done|hits=0')) 'the lion was too weak'
ExpectFail 'full health and mana' (Verdict ($good -replace '40\.10\|life\|state=alive;health=900', '40.10|life|state=alive;health=1')) 'a spirit with 1 health'
ExpectFail 'leaves it alone' (Verdict ($good + '43.00|log|SWING_MISSED;spell=Attack;by=Hulking Mountain Lion;to=Lastbreath;how=IMMUNE')) 'the lion goes on'
ExpectFail 'costs no mana' (Verdict ($good + '44.10|life|state=alive;health=900;mana=1015')) 'the heal is paid for'
ExpectFail 'cannot walk' (Verdict ($good + '45.00|position|x=1000;y=3000')) 'it walks off'
ExpectFail 'after 15 seconds' (Verdict (($good | Where-Object { $_ -notmatch '\|(dead|end)$|^55|^57' }) + (Late 'dead' 46.2 66.2) + '66.30|done|hits=0')) 'a spirit for ever'
ExpectFail 'can be released' (Verdict (Without $good '55.30|popup*')) 'no window'

$test = '6.261'
$good = @('0.00|ready|Igniter', '0.10|who|name=none', '0.10|near|ten=0', '0.10|position|x=670000;y=500000') + (Met 'load' 0.1 14.1) + (Met 'call' 14.2 16) + '16.50|who|name=Bombay' + '16.50|near|ten=1' + (Met 'cat' 16.1 16.5) + '20.00|position|x=670000;y=506000' + (Met 'walk' 16.6 22.6) +
    '23.50|who|name=none' + (Met 'away' 22.7 23.5) + (Met 'none' 23.6 26.6) + '26.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'cat is there' (Verdict (@('0.00|ready|Igniter', '0.10|who|name=none') + (Met 'load' 0.1 14.1) + (Met 'call' 14.2 16) + (Late 'cat' 16.1 24.1) + '24.20|done|hits=0')) 'no cat'
ExpectFail 'follows' (Verdict ($good + '20.00|near|ten=0')) 'the cat stays behind'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'y=506000', 'y=501000')) 'the mage hardly walked'
ExpectFail 'when I call it again' (Verdict ((Without (Without $good '23.50|who*') '*|away') + (Late 'away' 22.7 30.7))) 'the cat stays'
ExpectFail 'when I call it again' (Verdict ($good + '25.00|who|name=Bombay')) 'a new cat at once'
Expect 'INCONCLUSIVE' (Verdict ($good + '5.00|who|name=Bombay')) 'somebody else has one'

$test = '6.262'
$good = @('0.00|ready|Tamer', '20.00|marks|names=') + (Met 'fight' 14 20) + (Met 'lay' 20.1 21) + '23.00|marks|names=Freezing Trap Effect' + (Met 'ice' 21.1 23) + (Met 'still' 23.1 28.1) + (Met 'second' 28.2 52) +
    '55.00|log|SPELL_PERIODIC_DAMAGE;spell=Immolation Trap Effect;by=Tamer;to=Young Stranglethorn Tiger;amount=68;crit=0' + (Met 'burn' 52.1 55) + '58.00|log|SPELL_PERIODIC_DAMAGE;spell=Immolation Trap Effect;by=Tamer;to=Young Stranglethorn Tiger;amount=68;crit=0' + (Met 'end' 55.1 59.1) + '59.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'does not strike' (Verdict ($good + '26.00|log|SWING_DAMAGE;spell=Attack;by=Young Stranglethorn Tiger;to=Tamer;amount=30;crit=0')) 'ice that holds nobody'
ExpectFail 'held in ice' (Verdict (@('0.00|ready|Tamer') + (Met 'lay' 20.1 21) + (Late 'ice' 21.1 31.1) + '31.20|done|hits=0')) 'the trap does not go off'
ExpectFail 'burns the tiger' (Verdict ((Without (Without $good '*PERIODIC*') '*|burn') + (Late 'burn' 52.1 66.1))) 'no fire'
ExpectSetup 'resisted the ice' (Verdict (@('0.00|ready|Tamer', '23.00|log|SPELL_MISSED;spell=Freezing Trap Effect;by=Tamer;to=Young Stranglethorn Tiger;how=RESIST') + (Met 'lay' 20.1 21) + (Late 'ice' 21.1 31.1) + '31.20|done|hits=0')) 'bad luck'

$test = '6.275'
$bolt = { param($at, $crit) "$at|ally|SPELL_DAMAGE;spell=Scorch;by=Pyrene;to=Theramore Combat Dummy;amount=$(200 + 100 * $crit);crit=$crit" }
$good = @('0.00|ready|Captain') + (& $bolt '20.00' 0) + (& $bolt '22.00' 1) + (Met 'fire' 18 20) + '22.10|marks|names=Ignite' + (Met 'ignite' 20.1 22.1) + '24.00|ally|SPELL_PERIODIC_DAMAGE;spell=Ignite;by=Pyrene;to=Theramore Combat Dummy;amount=60' + (Met 'ticks' 22.2 24) + (Met 'end' 24.1 25.1) + '25.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'leaves Ignite' (Verdict (@('0.00|ready|Captain') + (& $bolt '22.00' 1) + (Late 'ignite' 20.1 100.1) + '100.20|done|hits=0')) 'the talent does nothing'
Expect 'INCONCLUSIVE' (Verdict (@('0.00|ready|Captain') + (& $bolt '22.00' 0) + (Late 'ignite' 20.1 100.1) + '100.20|done|hits=0')) 'no critical spell'
ExpectFail 'takes health' (Verdict ((Without (Without $good '*PERIODIC*') '*|ticks') + (Late 'ticks' 22.2 28.2))) 'an icon without damage'
ExpectSetup 'not summoned' (Verdict (@('0.00|ready|Captain') + (Late 'summon' 0.1 30.1) + '30.10|setup|companion was not summoned' + '30.20|done|hits=0')) 'no companion'

$test = '6.277'
$good = @('0.00|ready|Captain', '0.10|buffs|names=Battle Shout', '14.00|pet|name=Umbral;health=100;max=3000', '14.00|petbuffs|names=Inner Fire') + (Met 'summon' 0.1 14) + (Met 'stand' 14.1 44.1) + (Met 'fight' 45 52) + (Met 'end' 52.1 67.1) + '67.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'on me' (Verdict ($good + '30.00|buffs|names=Vampiric Embrace')) 'the player has it'
ExpectFail 'on Umbral' (Verdict ($good + '30.00|petbuffs|names=Inner Fire/Vampiric Embrace' + '31.00|petbuffs|names=Inner Fire')) 'the priest had it for a second'
ExpectSetup 'did not fight' (Verdict (@($good | Where-Object { [double] $_.Split('|')[0] -lt 45 }) + (Late 'fight' 45 85) + '85.00|setup|the priest did not fight' + '85.10|done|hits=0')) 'the priest does nothing'
Expect 'INCONCLUSIVE' (Verdict (Without $good '14.00|pet|*')) 'the client does not show the companion'

$test = '6.278'
$cast = { param($at) "$at|caster|success;spell=Shadow Word: Pain;id=10893" }
$ticks = { param($count) @(0..($count - 1) | ForEach-Object { "$(23 + 3 * $_).00|ally|SPELL_PERIODIC_DAMAGE;spell=Shadow Word: Pain;by=Umbral;to=Theramore Combat Dummy;amount=100" }) }
$frame = @('0.00|ready|Captain', '20.10|marks|names=Shadow Word: Pain') + (Met 'pain' 18 20.1) + (Met 'minute' 20.2 65.2) + '65.30|done|hits=0' + (& $cast '20.00')
Expect 'PASS' (Verdict ($frame + (& $ticks 14) + (& $cast '39.00') + (& $cast '58.00'))) 'good record'
ExpectFail 'run out, not before' (Verdict ($frame + (& $ticks 14) + (& $cast '26.00') + (& $cast '32.00'))) 'cast again too soon'
ExpectFail 'every 3 seconds' (Verdict ($frame + (& $ticks 6) + (& $cast '58.00'))) 'a long pause'
Expect 'INCONCLUSIVE' (Verdict ($frame + (& $ticks 14))) 'the log shows one cast'
ExpectFail 'is on the enemy' (Verdict (@('0.00|ready|Captain') + (Late 'pain' 18 58) + '58.10|done|hits=0')) 'the priest does not cast it'

$test = '6.294'
$totem = { param($at, $name) "$at|caster|success;spell=$name;id=1" }
$bolts = @(0..5 | ForEach-Object { "$(30 + 3 * $_).00|helper|SPELL_DAMAGE;spell=Attack;by=Searing Totem IV;to=Hulking Mountain Lion;amount=30" })
$frame = @('0.00|ready|Redeemer', '0.10|buffs|names=Battle Shout', '24.50|buffs|names=Battle Shout/Stoneskin') + (Met 'skin' 18 24.5) + (Met 'stand' 24.6 59.6) + '59.70|done|hits=0'
$frame += '25.00|ally|SWING_DAMAGE;spell=Attack;by=Hulking Mountain Lion;to=Rager;amount=30;crit=0'
$good = $frame + $bolts + (& $totem '24.00' 'Stoneskin Totem') + (& $totem '26.00' 'Searing Totem') + (& $totem '28.00' 'Healing Stream Totem') + (& $totem '30.00' 'Windfury Totem')
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'each element' (Verdict (Without $good '*Windfury*')) 'no totem of the air'
ExpectFail 'no new ones' (Verdict ($good + (& $totem '40.00' 'Searing Totem'))) 'a second one while the first stands'
Expect 'PASS' (Verdict ($good + '40.00|caster|success;spell=Windfury Totem;id=8516')) 'the extra blow of Windfury has the name of the totem'
ExpectFail 'shoots' (Verdict (Without $good '*helper*')) 'a totem that does nothing'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '*helper*') '*|ally|*')) 'a totem leaves a neutral creature alone that fights nobody'
ExpectFail 'I get Stoneskin' (Verdict (@('0.00|ready|Redeemer', '0.10|buffs|names=Battle Shout') + (Late 'skin' 18 63) + '63.10|done|hits=0')) 'no buff'

$test = '6.301'
$good = @('0.00|ready|Bleeder', '0.10|own|health=4000', '0.10|combat|on=0') + (Met 'tap' 18 30) + '30.00|own|health=1100' + '33.00|combat|on=1' + (Met 'fight' 30.1 33) + (Met 'role' 33.1 34) + '36.00|log|SPELL_HEAL;spell=Holy Shock;by=Medic;to=Bleeder;amount=950;crit=0' + '36.10|own|health=2050' + (Met 'healed' 34.1 36) + (Met 'end' 36.1 38.1) + '38.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'when I am in danger' (Verdict ((Without (Without $good '36*') '*|healed') + (Late 'healed' 34.1 54.1))) 'no help'
ExpectFail 'with Holy Shock' (Verdict ($good -replace 'spell=Holy Shock', 'spell=Flash of Light')) 'another heal'
ExpectFail 'health bar goes up' (Verdict (Without $good '36.10|own*')) 'only a line in the log'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'health=1100', 'health=1900')) 'not in danger'
Expect 'INCONCLUSIVE' (Verdict (Without $good '33.00|combat*')) 'not in a fight'

$test = '6.348'
$good = @('0.00|ready|Medic', '0.10|combat|on=0', '18.00|combat|on=1', '18.00|petbuffs|names=', '0.10|popup|one=none;two=none') + (Met 'fight' 16 21) + (Met 'companion' 21.1 22) + '22.00|cast|succeeded;spell=Divine Intervention' + '24.00|petbuffs|names=Divine Intervention' + '24.10|popup|one=Release Spirit;two=none' + '24.50|combat|on=0' + (Met 'dead' 22.1 24) + (Met 'after' 24.1 32.1) + '32.20|done|hits=2'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'paladin dies' (Verdict (@('0.00|ready|Medic', '23.00|error|Invalid target') + (Late 'dead' 22.1 37.1) + '37.20|done|hits=2')) 'the spell does nothing'
ExpectFail 'strikes no more' (Verdict ($good + '28.00|log|SWING_DAMAGE;spell=Attack;by=Medic;to=Theramore Combat Dummy;amount=90;crit=0')) 'a dead paladin who fights'
ExpectFail 'fight is over' (Verdict (Without $good '24.50|combat*')) 'still in combat'
ExpectFail 'can be released' (Verdict (Without $good '24.10|popup*')) 'no window'

$test = '6.440'
$frame = @('0.00|ready|Scripted') + (Met 'load' 0.1 14.1) + (Met 'select' 14.2 15)
$good = $frame + '16.00|said|by=Makasgar;text=Makasgar see you, Scripted. Come closer, mon.' + (Met 'wave' 15.1 16) + (Met 'end' 16.1 18.1) + '18.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'greets me by name' (Verdict ($good -replace 'you, Scripted', 'you, <name>')) 'without the name'
ExpectFail 'greets me by name' (Verdict ($frame + (Late 'wave' 15.1 23.1) + '23.20|done|hits=0')) 'silence'
ExpectSetup 'already fought' (Verdict ($good + '15.50|combat|on=1')) 'he attacked'

$test = '6.441'
$say = { param($at, $text) "$at|said|by=Makasgar;text=$text" }
$good = @('0.00|ready|Scripted', '0.10|combat|on=0', '20.00|combat|on=1') + (& $say '20.10' 'You be sorry you came to my island!') + (Met 'fight' 15 21) + '25.00|enemycast|spell=Lightning Bolt;bar=1' + '26.50|log|SPELL_DAMAGE;spell=Lightning Bolt;by=Makasgar;to=Scripted;amount=40;crit=0' + (Met 'bolt' 21.1 26.5) + (Met 'turn' 26.6 27) +
    '40.00|enemy|health=35;dead=0' + (& $say '40.40' 'Makasgar not done with you yet!') + '48.00|enemy|health=0;dead=1' + (& $say '48.10' 'The spirits... they laughing...') + (Met 'kill' 27.1 48) + (Met 'end' 48.1 50.1) + '50.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'when the fight begins' (Verdict (Without $good '*|said|*')) 'silence'
ExpectFail 'within 7 seconds' (Verdict ($good -replace '25\.00\|enemycast', '32.00|enemycast')) 'the bolt comes late'
ExpectFail 'yells once' (Verdict ($good + (& $say '44.00' 'Makasgar not done with you yet!'))) 'he says it twice'
ExpectFail 'yells once' (Verdict ($good -replace '40\.40\|said', '30.00|said')) 'he says it too soon'
Expect 'INCONCLUSIVE' (Verdict (Without $good '40.*')) 'one blow from above 40 percent to dead'
ExpectFail 'last words' (Verdict (Without $good '*laughing*')) 'he dies in silence'
foreach ($pair in @('6.412', 'Ritualist', 'Ritual of Souls'), @('6.413', 'Tablemage', 'Ritual of Refreshment')) {
    $test = $pair[0]
    $begin = @("0.00|ready|$($pair[1])", '0.10|bars|spell=none') + '14.00|chat|Companion summoned.' + (Met 'first' 0.1 14) + '15.00|chat|Companion summoned.' + (Met 'second' 14.1 18.1)
    $bar = "19.00|bars|spell=$($pair[2]);channel=1;ends=7900"
    $good = $begin + $bar + (Met 'ritual' 18.2 19) + '22.00|bars|spell=none' + (Met 'done' 19.1 22) + (Met 'end' 22.1 28.1) + '28.20|done|hits=0'
    Expect 'PASS' (Verdict $good) 'good record'
    ExpectFail 'begins' (Verdict ($begin + '19.00|error|You are in combat' + (Late 'ritual' 18.2 30.2) + '30.30|done|hits=0')) 'refused'
    ExpectFail 'long before' (Verdict ($begin + $bar + (Met 'ritual' 18.2 19) + (Late 'done' 19.1 39.1) + '39.20|done|hits=0')) 'nobody helps'
    ExpectFail 'long before' (Verdict ($good -replace 'ends=7900', 'ends=2200')) 'the bar ran empty by itself'
    ExpectFail 'broke it off' (Verdict ($good + "21.90|cast|interrupted;spell=$($pair[2])")) 'interrupted'
    ExpectFail 'broke it off' (Verdict ($good + '21.90|error|Interrupted')) 'an error in the ritual'
    Expect 'PASS' (Verdict ($good + '0.03|error|This system is currently disabled.')) 'what the client says at every login'
    Expect 'INCONCLUSIVE' (Verdict (Without $good '15.00|chat*')) 'one companion'
    ExpectSetup 'not summoned' (Verdict (@("0.00|ready|$($pair[1])") + (Late 'first' 0.1 30.1) + '30.10|setup|Acolyte was not summoned' + '30.20|done|hits=0')) 'no companion'
}

$test = '6.414-a'
$begin = @('0.00|ready|Ritualist', '0.10|bars|spell=none') + (Met 'group' 0.1 90) + '93.00|chat|Companion summoned.' + (Met 'first' 90.1 93) + '94.00|chat|Companion summoned.' + (Met 'second' 93.1 97.1) + (Met 'select' 97.2 98.2)
$bar = '104.00|bars|spell=Ritual of Summoning;channel=1;ends=16400'
$good = $begin + $bar + (Met 'ritual' 98.3 104) + '107.00|bars|spell=none' + (Met 'done' 104.1 107) + (Met 'stay' 107.1 182.1) + (Met 'end' 182.2 185.2) + '185.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'begins' (Verdict ($begin + '99.00|error|Invalid target' + (Late 'ritual' 98.3 113.3) + '113.40|done|hits=0')) 'refused'
ExpectFail 'is over' (Verdict ($begin + $bar + (Met 'ritual' 98.3 104) + (Late 'done' 104.1 124.1) + '124.20|done|hits=0')) 'nobody helps'
Expect 'INCONCLUSIVE' (Verdict (Without $good '94.00|chat*')) 'one companion'
ExpectSetup 'no group' (Verdict (@('0.00|ready|Ritualist') + (Late 'group' 0.1 230) + '230.00|setup|no group, see 6.398' + '230.10|done|hits=0')) 'no group'

$test = '6.414-b'
$begin = @('0.00|ready|Commoner', '0.10|inside|on=0;zone=Elwynn Forest') + (Met 'ready' 0.1 17.1) + '19.00|talk|kind=invite;from=Ritualist' + (Met 'asked' 17.2 19) + (Met 'group' 19.1 21)
$asked = @('45.00|talk|kind=summon;from=Ritualist;text=Theramore Isle') + (Met 'summon' 21.1 45)
$good = $begin + $asked + '55.00|inside|on=0;zone=Dustwallow Marsh' + (Met 'there' 45.1 55) + (Met 'end' 55.1 60.1) + '60.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'is asked' (Verdict ($begin + (Late 'summon' 21.1 121.1) + '121.20|done|hits=0')) 'no question'
ExpectFail 'goes from' (Verdict ($begin + $asked + (Late 'there' 45.1 105.1) + '105.20|done|hits=0')) 'Commoner stays'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'Elwynn Forest', 'Dustwallow Marsh')) 'already there'
ExpectFail 'stays there' (Verdict ($good + '58.00|inside|on=0;zone=Elwynn Forest')) 'back again'
# --- end of round 24

# --- 6.451 to 6.453 The pony that stays, and companions that ride along
# A way in one direction from a place (yards south) at a speed, ten times a second.
function Along([double] $from, [double] $speed, [double] $seconds, [double] $start = 0) {
    @(0..[int] ($seconds * 10) | ForEach-Object { ('{0:0.00}|position|x=424000;y={1:0}' -f ($from + $_ / 10), (656000 + ($start + $_ / 10 * $speed) / 2314.58 * 1e6)).Replace(',', '.') })
}
# What the runner writes of the companions: company.ps1.
function Companions([int] $step, [int] $count, [double] $speed, [int] $mount, [string] $who) { "CMSG_CAST_SPELL`n" + (@(1..$count | ForEach-Object { "company step=$step speed=$($speed.ToString('0.00', [cultureinfo]::InvariantCulture)) mount=$mount who=$who" }) -join "`n") + "`n" }

$test = '6.451'
$start = @('0.00|ready|Donkeyrider', '0.10|buffs|names=') + (Met 'load' 0.1 14.1) + '18.00|buffs|names=Travel Pony' + (Met 'mount' 14.2 18)
$rest = (Met 'still' 18.1 138.1) + (Along 139 9.1 1.1) + (Met 'ride' 138.2 258.2)
$good = $start + $rest + '259.00|buffs|names=' + (Met 'down' 258.3 259) + (Met 'end' 259.1 260.6) + '260.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'standing still' (Verdict ((Without $good '259.00|buffs*') + '48.00|buffs|names=')) 'ends after 30 seconds, as before'
ExpectFail 'of riding' (Verdict ((Without $good '259.00|buffs*') + '170.00|buffs|names=')) 'ends during the ride'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|position|*')) 'it never moved'
ExpectFail 'ends it' (Verdict ($start + $rest + (Late 'down' 258.3 268.3) + '268.40|done|hits=0')) 'the pony cannot be left'

$test = '6.523'
$summon = '16.50|chat|Companion summoned: Outrider (level 7). It will follow and fight.'
$good = @('0.00|ready|Donkeyrider', '0.10|buffs|names=', '0.10|place|inside=0;swims=0;rides=0') + (Met 'load' 0.1 16.1) + $summon + (Met 'summon' 16.2 16.5) + '20.00|buffs|names=Travel Pony' + '20.00|place|inside=0;swims=0;rides=1' +
    (Met 'mount' 16.6 20) + (Met 'sit' 20.1 22.6) + '24.80|place|inside=1;swims=0;rides=1' + '25.20|buffs|names=' + '25.20|place|inside=1;swims=0;rides=0' + (Met 'in' 22.7 28.7) + '29.00|error|Can only use outside' + (Met 'again' 28.8 33.3) +
    '36.00|place|inside=0;swims=0;rides=0' + (Met 'out' 33.4 40.4) + '40.50|done|hits=0'
$say = { param($sit = 60002, $in = 0) (Companions 3 4 9.1 60002 "Outrider=3.0/$sit/0") + (Companions 4 9 7 0 "Outrider=3.0/$in/0") }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
$stays = (Without $good '25.20*') + '41.00|done|hits=0'
ExpectFail 'gets off the pony' (Verdict $stays -packets (& $say)) 'rides on in the inn (D-108)'
ExpectFail 'gets off the pony' (Verdict ($good -replace '^25.20', '28.00') -packets (& $say)) 'three seconds late'
ExpectFail 'nobody in the saddle' (Verdict (Without $good '25.20|place*') -packets (& $say)) 'the client still shows the pony'
ExpectFail 'companion gets off' (Verdict $good -packets (& $say 60002 60002)) 'the companion stays in the saddle'
Expect 'INCONCLUSIVE' (Verdict $good -packets (& $say 0 0)) 'the companion had no pony'
Expect 'INCONCLUSIVE' (Verdict $good) 'the world was not asked'
ExpectFail '6.524' (Verdict ((Without $good '29.00*') + '31.90|buffs|names=Travel Pony' + '34.00|buffs|names=') -packets (& $say)) 'a pony indoors'
ExpectFail '6.524' (Verdict (Without $good '29.00*') -packets (& $say)) 'nothing is said'
Expect 'PASS' (Verdict ($good -replace 'Can only use outside', "You can't mount here.") -packets (& $say)) 'the words of the client for a mount'
ExpectFail '6.524' (Verdict ($good -replace 'Can only use outside', 'Another action is in progress') -packets (& $say)) 'another refusal'
ExpectFail 'stays on foot' (Verdict ($good + '37.00|place|inside=0;swims=0;rides=1' + '37.00|buffs|names=Travel Pony') -packets (& $say)) 'on the pony again by itself'
ExpectSetup 'indoors' (Verdict ((Without $good '*inside=1*')) -packets (& $say)) 'missed the porch'
ExpectSetup 'no pony' (Verdict ('0.00|ready|Donkeyrider', '46.00|setup|no pony, see 6.430', '46.00|done|hits=0')) 'no patch'

$test = '6.525'
$road = { param([double] $from, [double] $start, [double] $speed) @(0..12 | ForEach-Object { ('{0:0.00}|position|x={1:0};y=500000' -f ($from + $_ / 10), (400000 + ($start + $_ / 10 * $speed) / 790.63 * 1e6)).Replace(',', '.') }) }
$good = @('0.00|ready|Ringrider', '0.10|buffs|names=', '0.10|place|inside=0;swims=0;rides=0') + (Met 'load' 0.1 18.1) + '22.00|buffs|names=Travel Pony' + '22.00|place|inside=0;swims=0;rides=1' + (Met 'mount' 18.2 22) +
    (& $road 22.2 0 9.1) + (Met 'street' 22.1 24.6) + (& $road 24.8 10.9 -9.1) + (Met 'back' 24.7 27.2) + '29.60|place|inside=1;swims=0;rides=1' + '30.00|buffs|names=' + '30.00|place|inside=1;swims=0;rides=0' + (Met 'bank' 27.3 33.3) + '33.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stays on the pony' (Verdict ((Without $good '30.00*') + '23.00|buffs|names=' + '23.00|place|inside=0;swims=0;rides=0')) 'the city counts as indoors'
ExpectFail 'gets off' (Verdict (Without $good '30.00*')) 'rides in the bank'
ExpectFail 'nobody in the saddle' (Verdict (Without $good '30.00|place*')) 'the client still shows the pony'
ExpectSetup 'along the street' (Verdict (Without $good '*|position|*')) 'stood still'
ExpectSetup 'indoors' (Verdict (Without $good '*inside=1*')) 'missed the bank'

$test = '6.530'
$cook = { param([double] $at, [int] $n, [double] $late = 0.1) ('{0:0.00}|cast|succeeded;spell=Charred Wolf Meat' -f $at).Replace(',', '.'); ('{0:0.00}|skill|name=Cooking;rank={1};bonus=0;max=75' -f ($at + $late), $n).Replace(',', '.'); ('{0:0.00}|gain|Your skill in Cooking has increased to {1}.' -f ($at + $late), $n).Replace(',', '.') }
$begin = @('0.00|ready|Skillet', '0.10|skill|name=Cooking;rank=1;bonus=0;max=75') + (Met 'load' 0.1 14.1) + '25.00|cast|succeeded;spell=Basic Campfire' + (Met 'fire' 14.2 25)
$steps = (Met 'dish 1' 25.1 30) + (Met 'dish 2' 30.1 35) + (Met 'dish 3' 35.1 40) + (Met 'end' 40.1 43.1) + '43.20|done|hits=0'
$good = $begin + (& $cook 30 2) + (& $cook 35 3) + (& $cook 40 4) + $steps
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace 'rank=4;', 'rank=7;' -replace 'rank=3;', 'rank=6;' -replace 'rank=2;', 'rank=5;' -replace 'rank=1;', 'rank=4;' -replace 'to 4\.', 'to 7.' -replace 'to 3\.', 'to 6.' -replace 'to 2\.', 'to 5.')) 'a second run goes on from 4'
ExpectFail 'names each point once' (Verdict (Without (Without $good '*|gain|*') '*rank=[234]*')) 'nothing happens (D-112)'
ExpectFail 'names each point once' (Verdict ($good + '35.40|gain|Your skill in Cooking has increased to 3.')) 'one point is told twice'
ExpectFail 'names each point once' (Verdict (Without $good '35.10|gain*')) 'one point is not told'
ExpectFail 'at once' (Verdict ($begin + (& $cook 30 2 4.5) + (& $cook 35 3) + (& $cook 40 4) + $steps)) 'only with the next dish'
ExpectFail 'gone up' (Verdict (Without $good '40.10|skill*')) 'the number of the client stays behind'
ExpectSetup 'orange' (Verdict ($good -replace 'rank=1;', 'rank=60;')) 'the recipe is easy by now'
ExpectSetup 'no campfire' (Verdict ('0.00|ready|Skillet', '44.00|setup|no campfire', '44.00|done|hits=0')) 'no fire'

$test = '6.531'
$good = @('0.00|ready|Bather', '0.10|place|inside=0;swims=0;rides=0', '0.10|petbuffs|names=') + (Met 'load' 0.1 16.1) + '18.50|place|inside=0;swims=1;rides=0' + (Met 'swim' 16.2 22.7) + '23.50|chat|Companion summoned: Picnicker (level 60). It will follow and fight.' +
    (Met 'summon' 22.8 23.5) + '26.00|petbuffs|names=Strength' + (Met 'float' 23.6 37.6) + '45.00|place|inside=0;swims=0;rides=0' + (Met 'back' 37.7 47.7) + '50.00|petbuffs|names=Strength/Food' + (Met 'meal' 47.8 50) + (Met 'end' 50.1 52.1) + '52.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '^50.00\|petbuffs', '46.00|petbuffs')) 'it eats as soon as it stands'
ExpectFail 'does not eat' (Verdict ($good + '27.00|petbuffs|names=Strength/Food')) 'a meal in the water (D-113)'
ExpectFail 'does not eat' (Verdict ($good + '37.00|petbuffs|names=Strength/Well Fed')) 'it has eaten in the water'
ExpectFail 'drinks its elixir' (Verdict ($good -replace 'names=Strength$', 'names=Devotion Aura')) 'it forgets the elixir too'
ExpectFail 'On land it eats' (Verdict ((Without (Without (Without $good '50.*') '5?.*') '*|meal') + (Late 'meal' 47.8 67.8) + '67.90|done|hits=0')) 'it stays hungry'
ExpectSetup 'something attacked' (Verdict ($good + '5.00|combat|on=1')) 'a fight all the time'
Expect 'PASS' (Verdict ($good + '5.00|combat|on=1' + '12.00|combat|on=0')) 'a fight that was over in time'
ExpectSetup 'did not swim' (Verdict (Without $good '*swims=1*')) 'the lake was not reached'
ExpectSetup 'stay in deep water' (Verdict ($good + '30.00|place|inside=0;swims=0;rides=0')) 'stood up halfway'
ExpectSetup 'back on land' (Verdict (Without $good '45.00*')) 'still in the lake'

$test = '6.539'
$hit = { param([double] $at) "$($at.ToString('0.00', [cultureinfo]::InvariantCulture))|log|SWING_DAMAGE;spell=Attack;by=Vile Fin Puddlejumper;to=Paddler;amount=6;crit=0" }
$blow = { param([double] $at, [string] $who = 'Vile Fin Puddlejumper') "$($at.ToString('0.00', [cultureinfo]::InvariantCulture))|ally|SWING_DAMAGE;spell=Attack;by=Lifeguard;to=$who;amount=106;crit=0" }
$begin = @('0.00|ready|Paddler', '0.10|combat|on=0', '5.20|combat|on=1') + (Met 'load' 0.1 14.1) + '15.50|place|inside=0;swims=1;rides=0' + (Met 'attacked' 19.3 19.4) + (& $hit 18) + '20.30|chat|Companion summoned.' + (Met 'summon' 19.5 20.3)
$end = (Met 'help' 20.4 60.4) + '60.50|done|hits=0'
$one = @((& $hit 21), (& $blow 22 'Vile Fin Minor Oracle'), (& $hit 23), (& $blow 25 'Vile Fin Minor Oracle'), '25.00|death|Vile Fin Minor Oracle')
$two = @((& $hit 27), (& $hit 29), (& $blow 30), (& $hit 31), (& $blow 33), '33.00|death|Vile Fin Puddlejumper')
$good = $begin + $one + $two + '33.40|combat|on=0' + $end
Expect 'PASS' (Verdict $good) 'good record'
Expect 'INCONCLUSIVE' (Verdict ($begin + $one + '25.30|combat|on=0' + $end)) 'only one murloc came'
$more = @(27..59 | Where-Object { $_ % 2 } | ForEach-Object { & $hit $_ })
ExpectFail 'the second murloc too' (Verdict ($begin + $one + $more + $end)) 'it looks on, as in round 33 (D-118)'
ExpectFail 'the second murloc too' (Verdict ($begin + (& $hit 21) + (& $hit 23) + (& $hit 25) + $more + $end)) 'it never strikes'
ExpectFail 'out of the fight' (Verdict ($begin + $one + $two + $end)) 'a dead enemy keeps the fight going'
ExpectFail 'out of the fight' (Verdict ($begin + $one + $end)) 'and so it does with one murloc'
Expect 'INCONCLUSIVE' (Verdict ($begin + $one + $two + (& $blow 45) + (& $hit 46) + (& $blow 52) + (& $hit 54) + (& $blow 55) + $end)) 'blows until the end'
ExpectSetup 'did not swim' (Verdict (Without $good '*swims=1*')) 'the lake was not reached'
ExpectSetup 'no murloc struck' (Verdict (Without $good '*to=Paddler*')) 'nobody came near'
ExpectSetup 'no murloc attacked' (Verdict ('0.00|ready|Paddler', '40.00|setup|no murloc attacked', '40.00|done|hits=0')) 'a quiet lake'

$test = '6.542'
$good = @('0.00|ready|Tollman', '0.10|bag|i752=0', '0.10|quests|log=Brotherhood of Thieves [open] Red Burlap Bandana: 0/12') + (Met 'load' 0.1 14.1) + '15.00|chat|Companion summoned.' + (Met 'summon' 14.2 15) +
    '20.00|death|Defias Thug' + '22.00|chat|Tollman loots 7 copper.' + '22.00|chat|Tollman loots Red Burlap Bandana.' + '22.10|bag|i752=1' + '22.10|quests|log=Brotherhood of Thieves [open] Red Burlap Bandana: 1/12' +
    '26.00|death|Defias Thug' + '27.00|chat|Tollman loots 5 copper.' + '30.00|death|Defias Thug' + '32.00|chat|Tollman loots 6 copper.' + '32.00|chat|Tollman loots Red Burlap Bandana.' + '32.10|bag|i752=2' +
    '32.10|quests|log=Brotherhood of Thieves [open] Red Burlap Bandana: 2/12' + '35.00|death|Defias Thug' + (Met 'kills' 15.1 35) + (Met 'looted' 35.1 41.7) + (Met 'log' 41.8 44.8) + '44.90|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'carry bandanas' (Verdict (Without (Without $good '*|bag|i752=[12]') '*Bandana: [12]/12')) 'the thugs carry none'
Expect 'INCONCLUSIVE' (Verdict (Without (Without (Without $good '*|bag|i752=[12]') '*Bandana: [12]/12') '*loots [56] copper*')) 'too few corpses to say so'
ExpectFail 'log counts them' (Verdict (Without $good '*Bandana: 2/12')) 'the quest log is behind'
ExpectFail 'without the quest' (Verdict ($good + '32.20|chat|Bagman loots Red Burlap Bandana.')) 'the companion takes one'
ExpectSetup 'fewer than four' (Verdict ('0.00|ready|Tollman', '90.00|setup|fewer than four thugs died', '90.00|done|hits=0')) 'nobody there'

$test = '6.532'
$kill = { param([int] $n, [int] $at, [string] $who = 'Gleaner', [int] $copper = 3, [int] $purse = 0)
    "$($at + 5)|death|Kobold Vermin"; "$($at + 7)|chat|$who loots $copper copper."; if ($purse) { "$($at + 7)|money|copper=$purse" } }
$begin = @('0.00|ready|Gleaner', '0.10|money|copper=100') + (Met 'load' 0.1 14.1) + '15.00|chat|Companion summoned: Hauler (level 20).' + (Met 'summon' 14.2 15)
$end = (Met 'kills' 15.1 65) + (Met 'first' 65.1 71.7) + (Met 'more' 72 85) + (Met 'looted' 85.1 91.9) + '92.00|done|hits=0'
$good = $begin + (& $kill 1 20 'Gleaner' 3 103) + '27.10|chat|Gleaner loots Red Apple.' + (& $kill 2 40 'Gleaner' 2 105) + (& $kill 3 60 'Gleaner' 1 106) + (& $kill 4 80 'Gleaner' 4 110) + $end
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict (Without (Without $good '87|chat*') '87|money*')) 'one corpse lay too far away'
ExpectFail 'companion loots nothing' (Verdict ($begin + (& $kill 1 20 'Gleaner' 3 103) + (& $kill 2 40 'Hauler' 2 105) + (& $kill 3 60 'Gleaner' 1 106) + (& $kill 4 80 'Hauler' 4 110) + $end)) 'by turns'
ExpectFail 'money of every corpse' (Verdict ($begin + (& $kill 1 20 'Gleaner' 3 103) + (& $kill 2 40 'Hauler' 2 105) + (& $kill 3 60 'Gleaner' 1 106) + (& $kill 4 80 'Hauler' 4 110) + $end)) 'the money by turns'
ExpectFail 'companion loots nothing' (Verdict ($good + '47.20|chat|Hauler loots Red Apple.')) 'an item for the companion'
ExpectFail 'in the purse' (Verdict (Without $good '87|money*')) 'told, and not there'
Expect 'INCONCLUSIVE' (Verdict (Without (Without (Without $good '*|chat|Gleaner*') '?7|money*') '??|money*')) 'every corpse too far away'
ExpectSetup 'fewer than three' (Verdict ($begin + (& $kill 1 20) + '90.00|setup|fewer than three kobolds died' + '90.00|done|hits=0')) 'no second one'

$test = '6.533'
$five = '0.10|quests|log=Kobold Candles [open] Large Candle: 5/8'; $seven = '32.00|quests|log=Kobold Candles [open] Large Candle: 7/8'; $eight = '26.50|quests|log=Kobold Candles [done] Large Candle: 8/8'
$grey = '39.10|pressed|what=QuestFrameCompleteButton;done=0;why=grey'
$one = @('0.00|ready|Chandler', $five, '0.10|bag|i772=5') + (Met 'load' 0.1 14.1) + '15.00|chat|Companion summoned: Candlemaid.' + (Met 'summon' 14.2 15) + '16.00|quests|log=Kobold Candles [open] Large Candle: 7/8' + (Met 'one' 15.1 18.1) +
    '26.00|chat|Companion summoned: Waxwright.' + (Met 'second' 18.2 26) + $eight + (Met 'group' 26.1 30.1) + (Met 'shut' 30.2 31.2) + $seven + (Met 'away' 31.3 35.3)
$two = (Met 'npc' 35.4 36) + '38.80|window|name=progress;by=William Pestle;text=Kobold Candles' + (Met 'talk' 36.1 38.9) + $grey + (Met 'refused' 39 42) + '42.50|windowgone|name=progress' + (Met 'closed' 42.1 44.1) +
    '45.00|chat|Companion summoned: Waxwright.' + (Met 'back' 44.2 45) + '46.00|quests|log=Kobold Candles [done] Large Candle: 8/8' + (Met 'again' 45.1 49.1)
$three = @('51.00|window|name=reward;by=William Pestle;text=Kobold Candles: Thanks.') + (Met 'reward' 49.2 51.1) + '51.30|pressed|what=QuestFrameCompleteQuestButton;done=1' + '52.00|windowgone|name=reward' + '52.00|quests|log=' + '52.00|bag|i772=0' +
    '52.10|chat|Candlemaid completes Kobold Candles.' + '52.10|chat|Waxwright completes Kobold Candles.' + (Met 'done' 51.2 56.2) + '56.30|done|hits=0'
$good = $one + $two + $three
$say = { param([int] $a = 9, [int] $b = 7) "CMSG_CAST_SPELL`ngoods step=12 at=5 who=Candlemaid/9,Waxwright/7`ngoods step=14 at=7 who=Candlemaid/$a,Waxwright/$b" }
$names = @((& (Join-Path $PSScriptRoot 'tests\6.533.ps1')).Steps | ForEach-Object { $_.Observe.name })
if ($names[12] -ne 'again' -or $names[14] -ne 'done') { throw "6.533: the steps are $($names -join ', ')" }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
ExpectFail '6.533' (Verdict (Without $good '26.50*') -packets (& $say)) 'the log counts only the own bags'
ExpectFail '6.533' (Verdict ($good -replace '^26.50\|quests\|log=Kobold Candles \[done\]', '26.50|quests|log=Kobold Candles [open]') -packets (& $say)) 'eight, and not complete'
ExpectFail '6.535: without' (Verdict (Without $good '32.00*') -packets (& $say)) 'the share of who left still counts'
ExpectFail '6.535: and William' (Verdict ($good -replace 'done=0;why=grey', 'done=1') -packets (& $say)) 'he takes it with one too few'
ExpectFail '6.534: together' (Verdict ($good + '50.00|window|name=progress;by=William Pestle;text=Kobold Candles') -packets (& $say)) 'first the window with a grey button'
ExpectFail '6.534: together' (Verdict ($one + $two + (Late 'reward' 49.2 69.2) + '69.30|done|hits=0') -packets (& $say)) 'no window at all'
ExpectFail 'leaves the quest log' (Verdict (Without $good '52.00|quests*') -packets (& $say)) 'the button did nothing'
ExpectFail 'no candle left' (Verdict (Without $good '52.00|bag*') -packets (& $say)) 'the candles stay'
ExpectFail 'Waxwright hands in' (Verdict (Without $good '*Waxwright completes*') -packets (& $say)) 'one gets nothing'
ExpectFail 'Candlemaid hands in' (Verdict $good -packets (& $say 10)) 'it keeps its candles beside the reward'
Expect 'INCONCLUSIVE' (Verdict $good) 'the world was not asked'
ExpectSetup 'begin at 5/8' (Verdict ($good -replace '5/8', '0/8') -packets (& $say)) 'handed in before'

$test = '6.540'
$good = @('0.00|ready|Alarmist', '0.05|combat|on=0', '0.05|portrait|shown=0;name=none;drawn=0;bar=0', '0.05|menu|closed', '1.30|combat|on=1') + (Met 'load' 0.1 14.1) + (Met 'fight' 14.2 14.3) + '14.60|chat|Companion summoned.' + '14.60|portrait|shown=0;name=Rescuer;drawn=0;bar=1' +
    (Met 'summon' 14.4 14.7) + '15.20|menu|on=Follow/Defensive/DPS' + (Met 'open' 14.8 16.8) + '17.00|menu|closed' + (Met 'stay' 16.9 18.9) + '19.20|menu|on=Stay/Defensive/DPS' + (Met 'again' 19 21) + '26.00|combat|on=0' + '26.30|portrait|shown=0;name=Rescuer;drawn=0;bar=0' + (Met 'over' 21.1 27.6) + (Met 'end' 27.7 29.7) + '29.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good + '27.60|blocked|by=ClientE2E;call=RunMacro()')) 'the client refuses another add-on'
ExpectFail 'refuses the add-on nothing' (Verdict ($good + '14.61|blocked|by=CompanionPartyBar;call=PetFrame:Hide()')) 'the message of D-119'
ExpectFail 'does not show the companion' (Verdict ($good + '14.65|portrait|shown=1;name=Rescuer;drawn=0;bar=1;alpha=100')) 'the pet frame stands beside the bar'
ExpectFail 'does not show the companion' (Verdict ($good + '14.65|portrait|shown=1;name=Rescuer;drawn=0;bar=1')) 'the same in a record without alpha'
Expect 'PASS' (Verdict ($good + '14.65|portrait|shown=1;name=Rescuer;drawn=0;bar=1;alpha=0')) 'there, but invisible until the fight is over'
ExpectFail 'on the bar at once' (Verdict (Without (Without $good '15.20*') '19.20*')) 'the place of the companion is still empty'
ExpectFail 'takes an order' (Verdict ($good -replace 'on=Stay', 'on=Follow')) 'the order is lost'
Expect 'PASS' (Verdict ($good -replace '^15.20', '16.85' -replace '^19.20', '22.50')) 'the keys come late, as in round 34'
ExpectFail 'takes an order' (Verdict (Without $good '19.20*')) 'the menu does not open again'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '26.00*') + '19.05|combat|on=0')) 'the order is only seen after the fight'
ExpectFail 'after the fight' (Verdict (Without $good '26.30*')) 'the bar of the pet stays'
ExpectSetup 'no wolf attacked' (Verdict ($good[0..3] + (Met 'load' 0.1 14.1) + '54.00|setup|no wolf attacked' + '54.00|done|hits=0')) 'no fight'
ExpectSetup 'over before' (Verdict ((Without $good '26.00*') + '14.40|combat|on=0')) 'the fight ended as the companion came'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '26.00*') + '19.05|combat|on=0' -replace '19.20\|menu\|on=Stay', '19.20|menu|on=Follow')) 'the second look came after the fight'

$test = '6.541'
$good = @('0.00|ready|Clicker', '0.05|combat|on=0', '0.05|who|name=none') + (Met 'load' 0.1 14.1) + (Met 'calm' 14.2 16) + '18.00|chat|Companion summoned.' + (Met 'summon' 16.1 18) + (Met 'drop' 18.1 20) + '21.00|who|name=Sitter' + (Met 'click' 20.1 21) + '25.50|who|name=Mangy Wolf' +
    '38.00|combat|on=1' + (Met 'fight' 21.1 38.1) + '39.00|who|name=Sitter' + (Met 'click in the fight' 38.2 39.1) + (Met 'end' 39.2 40.8) + '40.90|done|hits=0'
$late = @($good | Where-Object { $_ -notlike '39.00|who*' -and $_ -notlike '39.1|met*' -and $_ -notlike '*|end' -and $_ -notlike '*|done|*' })
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'portrait selects' (Verdict (($good -replace '^21\|met\|click$', '21|timeout|click') -replace '^21.00\|who.*', '21.00|who|name=none')) 'the list to summon opens (D-120)'
ExpectFail 'also in a fight' (Verdict ($late + '44.20|timeout|click in the fight' + '44.30|done|hits=0')) 'the client refuses it in the fight'
ExpectFail 'refuses the add-on nothing' (Verdict ($good + '38.50|blocked|by=CompanionPartyBar;call=CompanionPartyBarTarget1:Show()')) 'a protected call'
ExpectFail 'refuses the add-on nothing' (Verdict ($good + '19.58|blocked|by=CompanionPartyBar;call=RunMacroText()')) 'the window at the first click, as in round 34'
ExpectSetup 'ended during' (Verdict ($late + '39.50|combat|on=0' + '44.20|timeout|click in the fight' + '44.30|done|hits=0')) 'the wolf died at once'
ExpectSetup 'over before' (Verdict ($good + '38.15|combat|on=0')) 'no fight any more'

$test = '6.536'
$walk = foreach ($s in @('select', 14.1), @('look', 16), @('rest', 18), @('turn', 20), @('near', 22), @('face', 24)) { Met $s[0] $s[1] ($s[1] + 1.5) }
$good = @('0.00|ready|Flenser', '0.10|bag|i2318=0;i2934=0') + (Met 'load' 0.1 12) + (Met 'summon' 12.1 14) + $walk + '30.00|death|Mangy Wolf' + (Met 'kill' 26 30) + '34.00|chat|Flenser loots Tough Wolf Meat.' + (Met 'looted' 30.1 37.1)
$skin = @('40.00|loot|n=1;count=1;item=Light Leather') + (Met 'skin' 37.2 40) + '41.00|closed|' + '41.10|bag|i2318=1;i2934=0' + (Met 'taken' 40.1 41) + (Met 'end' 41.1 43.1) + '43.20|done|hits=0'
Expect 'PASS' (Verdict ($good + $skin)) 'good record'
ExpectFail 'opens the window' (Verdict ($good + '39.00|error|Creature is not skinnable' + (Late 'skin' 37.2 54.2) + '54.30|done|hits=0')) 'the corpse cannot be skinned (D-115)'
ExpectFail 'opens the window' (Verdict ($good + '39.00|error|You must loot the creature first.' + (Late 'skin' 37.2 54.2) + '54.30|done|hits=0')) 'the client says to loot first'
ExpectFail 'goes to the bags' (Verdict (Without ($good + $skin) '41.10*')) 'an empty hand'
ExpectSetup 'nothing was looted' (Verdict (Without ($good + $skin) '34.00*')) 'an empty wolf'
ExpectSetup 'asked for a target' (Verdict ($good + '37.50|choose|1' + '42.50|cast|failed;spell=Skinning' + '42.50|choose|0' + (Late 'skin' 37.2 54.2) + '54.30|done|hits=0')) 'the client had let go of the corpse'
ExpectSetup 'another wolf' (Verdict ($good + '36.00|enemy|health=100;dead=0' + $skin)) 'the companion killed another one'
ExpectSetup 'too far away to skin' (Verdict ($good + '39.00|error|Out of range.' + (Late 'skin' 37.2 54.2) + '54.30|done|hits=0')) 'the wolf fell elsewhere'

$test = '6.544'
# Start, the blow, the wolf lured 82 yards, its death, the way back and the search for it.
$walk = { param([string] $of, [double] $at) foreach ($s in 'select', 'look', 'rest', 'turn', 'near', 'face') { Met "$of$s" $at ($at + 1.5); $at += 2 } }
$begin = @('0.00|ready|Drover', '0.10|position|x=480000;y=412000') + (Met 'load' 0.1 8) + (& $walk '' 8.1) + '20.00|position|x=480000;y=416000' + '21.00|log|SWING_DAMAGE;by=Drover;to=Young Wolf;amount=7' + (Met 'blow' 20.1 21) + (Met 'stop' 21.1 22.1) +
    '40.00|position|x=480000;y=451500' + (Met 'lure' 22.2 40) + '45.00|death|Young Wolf' + (Met 'kill' 40.1 45)
$back = (Met 'away' 45.1 68) + '68.00|position|x=480000;y=393000' + (Met 'nobody' 68.1 69)
$again = (Met 'there' 226.1 234) + (& $walk 'again ' 234.1) + '248.00|log|SWING_DAMAGE;by=Drover;to=Young Wolf;amount=8' + (Met 'second blow' 246.2 248) + '256.00|death|Young Wolf' + (Met 'second death' 248.1 256) + '256.10|done|hits=0'
$good = $begin + $back + (Met 'returned' 69.1 226) + $again
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'back at its place' (Verdict ($begin + $back + (Late 'returned' 69.1 284.2) + '284.30|done|hits=0')) 'it stays away (D-123)'
ExpectFail 'back at its place' (Verdict ($begin + $back + (Met 'returned' 69.1 262) + '262.10|done|hits=0')) 'it comes too late'
ExpectFail 'not before' (Verdict ($begin + $back + (Met 'returned' 69.1 72) + '72.10|done|hits=0')) 'it is back at once'
ExpectFail 'attacked again' (Verdict ($begin + $back + (Met 'returned' 69.1 226) + (Met 'there' 226.1 234) + (& $walk 'again ' 234.1) + (Late 'second blow' 246.2 276.3) + '276.40|done|hits=0')) 'a wolf that is only a picture'
ExpectSetup 'not far enough' (Verdict ($good -replace 'y=451500', 'y=430000')) 'it died near its place'
Expect 'INCONCLUSIVE' (Verdict ($begin + (Met 'away' 45.1 68) + '68.20|done|hits=0')) 'nobody looked for it'

$test = '6.516'
$sheet = { param([double] $at, [int] $strength) ('{0}|sheet|armor=100;strength={1};stamina=100' -f $at.ToString([cultureinfo]::InvariantCulture), $strength) }
$good = @('0.00|ready|Appraiser', (& $sheet 0.5 145), '0.50|hand|item=none', '0.50|bag|i22824=2;i28773=1;i2154=1',
    '1.00|text28773|text=Gorehowl/Soulbound/Two-Hand/345 - 518 Damage/(119.9 damage per second)/+49 Strength/+43 Agility/+51 Stamina/Durability 120 / 120',
    '1.00|text30972|text=Onslaught Battle-Helm/Soulbound/Head/1483 Armor/+54 Strength/+41 Agility/+54 Stamina/Meta Socket/Red Socket/Socket Bonus: +8 Strength/Durability 100 / 100/Classes: Warrior',
    '1.00|text30350|text=Medallion of the Alliance/Soulbound/Trinket/Races: Human, Dwarf, Night Elf, Gnome, Draenei/Classes: Warrior') + (Met 'load' 0.1 14.1) +
    '15.00|hand|item=28773' + (& $sheet 15 194) + '15.00|bag|i22824=2;i28773=1;i2154=1' + (Met 'armed' 14.2 17.2) + (& $sheet 18 229) + '18.00|bag|i22824=1;i28773=1;i2154=1' + (Met 'drunk' 17.3 20.3) +
    '21.00|window|name=book;by=none;text=page 1 of The Story of Morgan Ladimore: Morgan Ladimore was a great and noble knight who fought' + (Met 'book' 20.4 21) +
    '22.00|window|name=book;by=none;text=page 2 of The Story of Morgan Ladimore: Lordaeron. Morgan was called to the side of the legendary paladin Uther the Lightbringer to fight' +
    (3..9 | ForEach-Object { "$($_ + 20).50|window|name=book;by=none;text=page $_ of The Story of Morgan Ladimore: More of it" }) + (Met 'pages' 21.1 29.5) +
    '40.00|window|name=book;by=none;text=page 1 of The Story of Morgan Ladimore: Morgan Ladimore was a great and noble knight who fought' + (Met 'back' 29.6 40) + '41.00|windowgone|name=book' + (Met 'shut' 40.1 41) + '41.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'the weapon' (Verdict ($good -replace '345 - 518', '1 - 3')) 'another damage'
ExpectFail 'the weapon' (Verdict (Without $good '*|text28773|*')) 'the client does not know the weapon'
ExpectFail 'the helmet' (Verdict ($good -replace '1483 Armor/', '')) 'no armor'
ExpectFail 'its class' (Verdict ($good -replace '100/Classes: Warrior', '100')) 'a helmet for everybody'
ExpectFail 'the races' (Verdict ($good -replace '/Races: [^/]*', '')) 'a medallion for every race'
ExpectFail 'weapon is for everybody' (Verdict ($good -replace 'Durability 120 / 120', 'Durability 120 / 120/Classes: Warrior, Paladin')) 'a class line on a weapon for everybody'
ExpectFail 'its sockets' (Verdict ($good -replace '/Meta Socket/Red Socket', '')) 'no sockets'
ExpectFail 'goes to the hand' (Verdict (Without $good '15.00|hand|*')) 'the weapon stays in the bag'
Expect 'INCONCLUSIVE' (Verdict (@((Without $good '15.00|hand|*') -replace 'strength=194', 'strength=145' -replace 'strength=229', 'strength=180') + '14.60|error|You do not have the required proficiency for that item.')) 'a weapon for somebody else'
ExpectFail '49 strength' (Verdict ($good -replace 'strength=194', 'strength=145')) 'worn and not counted'
ExpectFail '35 strength' (Verdict ($good -replace 'strength=229', 'strength=194')) 'an elixir without effect'
ExpectFail 'one of two' (Verdict (Without $good '18.00|bag|*')) 'the elixir stays'
ExpectFail 'opens on its first page' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 20.4 }) + (Late 'book' 20.4 32.5) + '32.60|done|hits=0')) 'the book stays shut'
ExpectFail 'all nine pages' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 21.1 }) + (Late 'pages' 21.1 47.2) + '47.30|done|hits=0')) 'the book has one page'
ExpectFail 'all nine pages' (Verdict ($good -replace 'page 5 of ([^:]*): More of it', 'page 5 of $1: ')) 'an empty page'
ExpectFail 'the right one' (Verdict ($good -replace 'Uther the Lightbringer', 'Somebody')) 'another page'
ExpectFail 'back to the first page' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 29.6 }) + (Late 'back' 29.6 55.7) + '55.80|done|hits=0')) 'no way back'

$test = '6.537'
$log = { param([double] $at, [int] $n) $done = if ($n -ge 4) { 'done' } else { 'open' }; ('{0:0.00}|quests|log=The Boar Hunter [{1}] Ruined Leather Scraps: 4/4, Roasted Boar Meat: {2}/4' -f $at, $done, $n).Replace(',', '.').Replace('4/4. R', '4/4, R') }
$dish = { param([int] $n) $at = 20 + 5 * $n; "$at|cast|succeeded;spell=Roasted Boar Meat"; "$at.1|news|Roasted Boar Meat: $n/4"; (& $log ($at + 0.1) $n); (Met "dish $n" ($at - 3.2) $at); (Met "seen $n" ($at + 0.1) ($at + 1.6)) }
$begin = @('0.00|ready|Roaster', (& $log 0.1 0), '0.10|bag|i2681=0;i769=5;i2934=4') + (Met 'load' 0.1 14.1) + (Met 'fire' 14.2 21.7)
$cook = (& $dish 1) + (& $dish 2) + (& $dish 3) + (& $dish 4) + '41.00|bag|i2681=4;i769=1;i2934=4'
$end = (Met 'npc' 41.7 42) + '44.00|window|name=progress;by=Talin Keeneye;text=The Boar Hunter' + (Met 'talk' 42.1 44.1) + '45.00|window|name=reward;by=Talin Keeneye;text=The Boar Hunter: Well done.' + (Met 'reward' 44.2 45.1) +
    '46.00|quests|log=' + '46.00|bag|i2681=0;i769=1;i2934=0' + (Met 'done' 45.2 49.2) + '49.30|done|hits=0'
$good = $begin + $cook + $end
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'screen counts' (Verdict ($good -replace '(news\|Roasted Boar Meat:) \d', '$1 1')) 'always 1/4 (D-116)'
ExpectFail 'screen counts' (Verdict (Without $good '*|news|*')) 'nothing on the screen'
ExpectFail 'says 4/4' (Verdict (Without $good '40.10|quests*')) 'the log stays at 3/4'
ExpectFail 'takes the quest' (Verdict ($begin + $cook + (Met 'npc' 41.7 42) + '44.00|window|name=progress;by=Talin Keeneye;text=The Boar Hunter' + (Met 'talk' 42.1 44.1) + '45.00|pressed|what=QuestFrameCompleteButton;done=0;why=grey' + (Late 'reward' 44.2 56.2) + '56.30|done|hits=0')) 'the button stays grey'
ExpectFail 'leaves the quest log' (Verdict (Without $good '46.00|quests*')) 'nothing happens after the last button'
ExpectFail 'four meals' (Verdict (Without $good '46.00|bag*')) 'he takes nothing'
ExpectSetup 'chose no reward' (Verdict ((Without $good '46.00*') + '45.30|error|You must choose a reward.')) 'two rewards'
ExpectSetup 'begin at 0/4' (Verdict ($good -replace '0/4', '2/4')) 'cooked before'

$test = '6.537-reward'
$good = @('0.00|ready|Roaster', '0.10|quests|log=The Boar Hunter [done] Roasted Boar Meat: 4/4', '0.10|bag|i2681=4;i769=1;i2934=4') + (Met 'load' 0.1 14.1) + $(foreach ($s in 'npc', 'talk', 'reward') { Met $s 15 16 }) + '17.00|quests|log=' + '17.00|bag|i2681=0;i769=1;i2934=0' + (Met 'done' 16.1 20.1) + '20.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'leaves the quest log' (Verdict (Without $good '17.00|quests*')) 'nothing happens after the last button'
ExpectFail 'four meals' (Verdict (Without $good '17.00|bag*')) 'he takes nothing'
ExpectSetup 'not complete' (Verdict ($good -replace '\[done\] Roasted Boar Meat: 4', '[open] Roasted Boar Meat: 3')) 'cooked too little'
ExpectSetup 'chose no reward' (Verdict ((Without $good '17.00*') + '16.50|error|You must choose a reward.')) 'two rewards'

$test = '6.538'
$gear = '2379x1'
$good = @('0.00|ready|Hoarder', '0.10|items|used=1;made=1', '0.10|money|copper=54321', '0.10|hand|item=1194', '0.10|buttons|who=Hoarder;names=1:Attack/2:Heroic Strike', '0.10|mail|waiting=0',
    '0.10|quests|log=Gold Dust Exchange [open] Gold Dust: 0/10 & Kobold Candles [open] Large Candle: 3/8') + (Met 'load' 0.1 14.1) + '30.00|chat|Satchel puts on Polished Scale Vest.' + '32.00|hand|item=7005' +
    '34.00|buttons|who=Hoarder;names=2:Heroic Strike/9:Attack' + '34.00|quests|log=Kobold Candles [open] Large Candle: 5/8' + '45.00|money|copper=54201' + '50.00|pressed|what=cancel Moss Agate;done=1' + '50.50|mail|waiting=1' + (Met 'end' 55 57) + '57.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'puts on the vest' (Verdict (Without $good '30.00*')) 'it keeps the vest in its bags'
ExpectFail 'knife' (Verdict (Without $good '32.00*')) 'the old weapon stays'
ExpectFail 'first button' (Verdict (Without $good '34.00|buttons*')) 'the button stays'
ExpectFail 'One quest' (Verdict (Without $good '34.00|quests*')) 'both quests stay'
ExpectFail 'deposit' (Verdict (Without $good '45.00*')) 'an auction for nothing'
ExpectFail 'in the mail' (Verdict (Without $good '50.50*')) 'no letter'
ExpectSetup 'not in the bags' (Verdict ($good -replace 'used=1;made=1', 'used=0;made=1')) 'a second time'

$test = '6.538-relog'
$was = '0.05|previous|character=Hoarder;active=nil;kept=45678/61234/54201/2153,7005,772x3;mail=1;petfrom=nil;buttons=2:Heroic Strike/9:Attack;quests=Kobold Candles [open] Large Candle: 5/8'
$good = @('0.00|ready|Hoarder', $was, '0.10|kept|all=45678/61234/54201/2153,7005,772x3', '0.10|buttons|who=Hoarder;names=2:Heroic Strike/9:Attack', '0.10|mail|waiting=1', '0.10|quests|log=Kobold Candles [open] Large Candle: 3/8') +
    (Met 'look' 0.1 15.1) + '17.00|chat|Companion summoned: Satchel.' + (Met 'summon' 15.2 17) + '18.00|quests|log=Kobold Candles [open] Large Candle: 5/8' + (Met 'again' 17.1 22.1) + '22.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'money' (Verdict ($good -replace 'all=45678/61234/54201', 'all=45678/61234/54321')) 'the deposit is back'
ExpectFail 'Gear and bags' (Verdict ($good -replace '(all=[^|]*),772x3', '$1,772x2')) 'a candle is gone'
ExpectFail 'Gear and bags' (Verdict ($good -replace '(all=[^|]*),7005,', '$1,7005x1,')) 'the knife is in the bag again'
ExpectFail 'place' (Verdict ($good -replace 'all=45678', 'all=45999')) 'somewhere else'
ExpectFail 'buttons' (Verdict ($good -replace 'who=Hoarder;names=2:Heroic Strike/9:Attack', 'who=Hoarder;names=1:Attack/2:Heroic Strike')) 'the old bar'
ExpectFail 'letter' (Verdict ($good -replace 'waiting=1', 'waiting=0')) 'the letter is lost'
ExpectFail 'quest log' (Verdict ($good -replace '^18.00\|quests\|log=', '18.00|quests|log=Gold Dust Exchange [open] Gold Dust: 0/10 & ')) 'the quest is back'
ExpectFail 'quest log' (Verdict (Without $good '18.00*')) 'the companion lost its candles'
ExpectSetup 'not a whole 6.538' (Verdict ($good -replace ';mail=1;', ';mail=nil;')) 'another test before it'
ExpectSetup 'not a whole 6.538' (Verdict (Without $good '*previous*')) 'nothing before it'

$test = '6.538-companion'
$good = @('0.00|ready|Satchel', '0.05|previous|character=Hoarder;kept=1/2/3/4', '0.10|kept|all=45670/61230/4321/2153,2379x1,772x2', '0.10|buttons|who=Satchel;names=1:Attack/2:Holy Light', '0.10|quests|log=Kobold Candles [open] Large Candle: 2/8') +
    (Met 'look' 0.1 15.1) + '15.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'wears the Polished' (Verdict ($good -replace '2153,2379x1', '2153x1,2379')) 'the vest is in the bag'
ExpectFail 'old vest' (Verdict ($good -replace '2379x1,', '')) 'the old vest is lost'
ExpectFail 'two candles' (Verdict ($good -replace '772x2', '772x5')) 'it has the candles of the player'
ExpectFail 'own money' (Verdict ($good -replace '/4321/', '/54201/')) 'it has the money of the player'
ExpectFail 'quest log is its own' (Verdict ($good -replace '2/8', '5/8')) 'the sum of the group stays in its log'
ExpectFail 'buttons' (Verdict ($good -replace '1:Attack/2:Holy Light', '2:Heroic Strike/9:Attack')) 'it has the bar of the player (D-107)'
ExpectSetup 'not of Hoarder' (Verdict ($good -replace 'character=Hoarder', 'character=Satchel')) 'a second time'

$test = '6.452'
$summon = '3.00|chat|Companion summoned: Outrider (level 10). It will follow and fight.'
$begin = @('0.00|ready|Wayfarer', '0.10|buffs|names=', $summon) + (Met 'summon' 0.1 3) + (Met 'foot' 3.1 6.1)
$good = $begin + '10.00|buffs|names=Travel Pony' + (Met 'mount' 6.2 10) + (Met 'sit' 10.1 12.6) + (Along 13 9.1 10) + (Met 'there' 12.7 24.2) + (Along 24.5 -9.1 10 91) + (Met 'back' 24.3 35.8) +
    '37.00|buffs|names=' + (Met 'down' 35.9 37) + (Met 'end' 37.1 40.1) + '40.20|done|hits=0'
$say = { param($foot = 0, $sit = 60002, $away = '4.0', $end = 0)
    (Companions 1 5 4.75 0 "Outrider=3.0/$foot/0") + (Companions 3 4 9.1 60002 "Outrider=3.0/$sit/0") + (Companions 4 20 9.1 60002 "Outrider=$away/$sit/0") + (Companions 5 20 9.1 60002 "Outrider=$away/$sit/0") + (Companions 7 5 4.75 0 "Outrider=3.0/$end/0") }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
ExpectFail 'On foot' (Verdict $good -packets (& $say 60002)) 'mounted before its owner'
ExpectFail 'same pony' (Verdict $good -packets (& $say 0 0)) 'stays on foot'
ExpectFail 'same pony' (Verdict $good -packets (& $say 0 2404)) 'another mount'
ExpectFail 'keeps up' (Verdict $good -packets (& $say 0 60002 '21.0')) 'falls behind'
ExpectFail 'and the companion' (Verdict $good -packets (& $say 0 60002 '4.0' 60002)) 'stays in the saddle'
Expect 'INCONCLUSIVE' (Verdict $good) 'the world was not asked'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|position|*') -packets (& $say)) 'nobody rode'

$test = '6.453'
$blow = '{0}|ally|SWING_DAMAGE;spell=Attack;by=Outrider;to=Defias Cutpurse;amount=40;crit=0'
$hurt = '30.00|log|SWING_DAMAGE;spell=Attack;by=Defias Cutpurse;to=Wayfarer;amount=6;crit=0'
$good = @('0.00|ready|Wayfarer', '0.10|buffs|names=', $summon) + (Met 'summon' 0.1 3) + '7.00|buffs|names=Travel Pony' + (Met 'mount' 3.1 7) + (Met 'sit' 7.1 9.6) + (Met 'select' 9.7 10.5) + $hurt + (Met 'near' 10.6 30) +
    ($blow -f '32.00') + ($blow -f '34.00') + '36.00|death|Defias Cutpurse' + (Met 'kill' 30.1 36) + (Met 'after' 36.1 45.1) + '45.20|done|hits=0'
$say = { param($fight = 0, $after = 60002, $sit = 60002)
    (Companions 2 4 9.1 60002 "Outrider=3.0/$sit/0") + (Companions 5 10 9.1 60002 "Outrider=8.0/$fight/1") + (Companions 6 16 9.1 60002 "Outrider=3.0/$after/0") }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
ExpectFail 'gets off to fight' (Verdict $good -packets (& $say 60002)) 'fights from the saddle'
ExpectFail 'strikes the enemy' (Verdict (Without $good '*by=Outrider*') -packets (& $say)) 'it only looks on'
ExpectFail 'stays on the pony' (Verdict ($good + '31.00|buffs|names=') -packets (& $say)) 'the owner is on foot too'
Expect 'INCONCLUSIVE' (Verdict ($good + '31.00|buffs|names=' + '30.90|debuffs|names=Dazed') -packets (& $say)) 'thrown off by a blow in the back'
ExpectFail 'rides again' (Verdict $good -packets (& $say 0 0)) 'stays on foot after the fight'
ExpectSetup 'did not ride' (Verdict $good -packets (& $say 0 60002 0)) 'on foot from the start'

# --- 6.468 and 6.469 A companion under blows
$test = '6.468'
$start = @('0.00|ready|Bystander') + (Met 'summon' 0.1 3) + (Met 'select' 3.1 4) + (Met 'order' 4.1 4.7) + (Met 'friend' 4.8 5.5)
$even = '6.00|targetcast|start;spell=Fireball;by=Tardy;left=3.00', '9.00|targetcast|succeeded;spell=Fireball;by=Tardy'
$bite = { param($at) "$at|ally|SWING_DAMAGE;spell=nil;by=Hulking Mountain Lion;to=Tardy;amount=60;crit=0" }
$late = '10.00|targetcast|start;spell=Fireball;by=Tardy;left=3.00', (& $bite '11.00'), '11.05|targetcast|delayed;spell=Fireball;by=Tardy;left=2.95', (& $bite '13.00'), '13.05|targetcast|delayed;spell=Fireball;by=Tardy;left=1.75', '14.80|targetcast|succeeded;spell=Fireball;by=Tardy',
    '16.00|targetcast|start;spell=Fireball;by=Tardy;left=3.00', (& $bite '17.00'), '17.05|targetcast|delayed;spell=Fireball;by=Tardy;left=2.95', (& $bite '18.00'), (& $bite '19.00')
$end = Met 'fight' 5.6 50.6
$good = $start + $even + $late + $end + '50.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
$never = @(Without $good '*|targetcast|delayed*')
ExpectFail 'sets the cast bar' (Verdict ($never -replace '^14\.80\|', '13.00|')) 'bites change nothing, as before acf62802'
$short = $start + $even + @(foreach ($i in 0, 10, 20) { "$(10 + $i).00|targetcast|start;spell=Fireball;by=Tardy;left=3.00"; (& $bite "$(11 + $i).00"); "$(11 + $i).05|targetcast|delayed;spell=Fireball;by=Tardy;left=2.95"; "$(13 + $i).00|targetcast|succeeded;spell=Fireball;by=Tardy" }) + $end + '50.70|done|hits=0'
ExpectFail 'takes longer' (Verdict $short) 'the bar goes back and the cast is done in the old time'
ExpectFail 'its own time' (Verdict ($good -replace '^9\.00\|targetcast', '7.00|targetcast')) 'an even cast is over too soon'
ExpectFail 'gets casts done' (Verdict (Without $good '14.80|*')) 'nothing gets done between the bites'
Expect 'INCONCLUSIVE' (Verdict ($start + $even + $end + '50.70|done|hits=0')) 'the lion never came'
# Run 20261228-163619: of another unit than the player the client tells the start of a cast and not the end. The damage shows it.
$struck = $good -replace '^([\d.]+)\|targetcast\|succeeded;spell=Fireball;by=Tardy', '$1|ally|SPELL_DAMAGE;spell=Fireball;by=Tardy;to=Hulking Mountain Lion;amount=24;crit=0'
Expect 'PASS' (Verdict $struck) 'the end of the cast is its damage'
ExpectFail 'gets casts done' (Verdict (Without $struck '14.80|*')) 'no damage after the bites'
ExpectFail 'its own time' (Verdict ($struck -replace '^9\.00\|ally', '7.00|ally')) 'damage before the cast can be done'
Expect 'PASS' (Verdict ($struck -replace '^6\.00\|', '4.20|' -replace '^9\.00\|ally', '8.20|ally')) 'the first cast is right after the order, and the ball flies for a second'
ExpectFail 'its own time' (Verdict ($struck -replace '^9\.00\|ally', '10.60|ally' -replace '^(10|11)\.(\d\d)\|(targetcast|ally\|SWING)', '12.$2|$3')) 'an even cast takes far too long'

# --- who follows the player, and the routes of the runner
. (Join-Path $PSScriptRoot 'route.ps1'); . (Join-Path $PSScriptRoot 'chase.ps1')
$answer = '{"now":123456,"x":10,"y":20.5,"attackers":[{"guid":"f13000a1","name":"Vile Familiar","x":13,"y":24.5,"z":5,"off":0.25},{"guid":"f13000a2","name":"Felstalker","x":1,"y":2,"z":5,"off":null}]}' | ConvertFrom-Json
$line = ChaseLine 1 $answer
if ($line -notmatch '^chase step=1 at=123456 me=10\.0/20\.5 who=f13000a1=Vile Familiar/13\.0/24\.5/0\.[23],f13000a2=Felstalker/1\.0/2\.0/$') { throw "chase line: $line" }
$answer | Add-Member companions @([pscustomobject]@{ name = 'Almoner'; x = 13; y = 24.5; health = 3000; mana = 120 }, [pscustomobject]@{ name = 'Verger'; x = $null })
if ((PartyLine 1 $answer) -ne 'party step=1 at=123456 who=Almoner=3000/120/5.0') { throw "party line: $(PartyLine 1 $answer)" }
$answer.attackers = @(); if ((ChaseLine 1 $answer) -ne 'chase step=1 at=123456 me=10.0/20.5 who=') { throw 'somebody follows, and nobody was there' }
# The log of the player has no blows between two others: a step that waits there for one never ends (6.439 in round 27). Those are 'ally'.
foreach ($path in Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests') -Filter '*.ps1') {
    $script = & $path.FullName
    foreach ($look in $script.Steps | ForEach-Object { $_.Observe } | Where-Object { $_.cond -eq 'log' -and $_.by -and $_.to }) {
        if ("$($look.by) $($look.to)" -notmatch [regex]::Escape($script.Character)) { throw "$($path.BaseName) : step $($look.name) waits for a blow that is not in the log of the player" }
    }
}
$cases++
# A walker with keys that are held up to a tenth too long or too short comes to the end of every route in the tests.
foreach ($path in Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests') -Filter '*.ps1' | Where-Object { (Get-Content -Raw -LiteralPath $_.FullName) -match 'Route = ' }) {
    $row = @($scenarios | Where-Object test -eq $path.BaseName)[0]
    $points = @((& $path.FullName).Steps | Where-Object { $_.Route } | ForEach-Object { $_.Route })
    $told = ($points | ForEach-Object { "$($_[0].ToString([cultureinfo]::InvariantCulture)) $($_[1].ToString([cultureinfo]::InvariantCulture))" }) -join '/'
    if ($row.walks -ne $told) { throw "$($path.BaseName) : scenarios.csv has another route than $told" }
    foreach ($off in 0.9, 1.0, 1.1) {
        $me = [pscustomobject]@{ x = $points[0][0] - 9; y = $points[0][1] + 7; o = 3.0 }; $at = 0; $moves = 0
        while ($at -lt $points.Count) {
            $move = RouteMove $me $points $at; $at = $move.Index
            if (!$move.Walk) { break }
            if (++$moves -gt 6 * $points.Count) { throw "$($path.BaseName) : the walk has no end" }
            if ($move.Turn) { $me.o += $(if ($move.Turn[0] -eq 'A') { 1 } else { -1 }) * [int] ($move.Turn -split ':')[1] / 1000 * [math]::PI * $off }
            $yards = [int] ($move.Walk -split ':')[1] / 1000 * 7 * $off
            $me.x += [math]::Cos($me.o) * $yards; $me.y += [math]::Sin($me.o) * $yards
        }
        if ([math]::Sqrt([math]::Pow($me.x - $points[-1][0], 2) + [math]::Pow($me.y - $points[-1][1], 2)) -gt 1.5) { throw "$($path.BaseName) : ends at $($me.x), $($me.y)" }
        $cases++
    }
}
# In round 28 the walkers of 9.13 and 6.325 stood against something that no map shows. A step aside brings them past it; a wall stops them.
foreach ($block in @(@{ Half = 0.8; Past = $true }, @{ Half = 40; Past = $false })) {
    $me = [pscustomobject]@{ x = 0.0; y = 0.0; o = 0.3 }; $way = @(, @(20, 0)); $at = 0; $try = $null; $moves = 0; $stopped = $false
    # Nobody comes through the plank at x = 10.
    $go = { param($angle, $yards) for ($i = 0; $i -lt $yards * 10; $i++) { $x = $me.x + [math]::Cos($angle) / 10; $y = $me.y + [math]::Sin($angle) / 10; if (($me.x -lt 10) -ne ($x -lt 10) -and [math]::Abs($y) -lt $block.Half) { break }; $me.x = $x; $me.y = $y } }
    while ($at -lt 1 -and !$stopped) {
        if (++$moves -gt 30) { throw 'the walk past the plank has no end' }
        $move = RouteMove $me $way $at; $at = $move.Index
        if (!$move.Walk) { break }
        $try = RouteTry $try $at $move.Far; $aside = RouteAside $try.Times
        if ($aside -eq 'blocked') { $stopped = $true; break }
        if ($move.Turn) { $me.o += $(if ($move.Turn[0] -eq 'A') { 1 } else { -1 }) * [int] ($move.Turn -split ':')[1] / 1000 * [math]::PI }
        if ($aside) { & $go ($me.o + $(if ($aside[0] -eq 'Q') { 1 } else { -1 }) * [math]::PI / 2) ([int] ($aside -split ':')[1] / 1000 * 7) }
        & $go $me.o ([int] ($move.Walk -split ':')[1] / 1000 * 7)
    }
    if ($stopped -eq $block.Past) { throw "a plank of $($block.Half * 2) yards: the walker ends at $($me.x), $($me.y)" }
    $cases++
}
$cases += 2
# $who: guid, name, x, y and yards from the floor, every half second of a step.
function Chased([int] $step, [int] $from, [int] $to, [string] $me, [string] $who) { for ($at = $from; $at -le $to; $at += 500) { "chase step=$step at=$at me=$me who=$who" } }

$test = '6.472'
$blow = { param($at, $by) "$at|log|SWING_DAMAGE;spell=Attack;by=$by;to=Stowaway;amount=40;crit=0" }
$start = @('0.00|ready|Stowaway', '0.10|combat|on=0', '0.10|life|state=alive;health=600;mana=0') + (Met 'quiet' 0.1 14.1)
$met = '36.50|combat|on=1', (& $blow '37.00' 'Defias Blackguard'), (& $blow '38.00' $enemy), (& $blow '38.00' 'Edwin VanCleef')
$good = $start + $met[0, 1, 3] + (Met 'front' 30.2 36.5) + (Met 'back' 38.1 43) + (Met 'along' 43.1 49.1) + '49.20|done|hits=0'
$one = 'f1=Edwin VanCleef'
$way = (@(Chased 0 1000 3000 '-93.0/-829.0' '') + @(Chased 1 3500 4000 '-73.5/-822.0' "$one/-75.0/-821.0/0.1") + @(Chased 2 4500 5000 '-80.0/-830.0' "$one/-75.0/-829.0/0.4") + @(Chased 3 6000 9000 '-92.0/-829.0' "$one/-89.0/-829.0/0.0")) -join "`n"
Expect 'PASS' (Verdict $good 20 $way) 'good record'
ExpectFail 'behind the cabin' (Verdict ($good + (& $blow '3.00' 'Edwin VanCleef')) 20 $way) 'he comes through the wall, as before 781e3c10'
ExpectFail 'behind the cabin' (Verdict ($good + '10.00|combat|on=1') 20 $way) 'somebody is on the way'
ExpectFail 'come along' (Verdict $good 20 ($way -replace '-89\.0/', '-75.0/')) 'he stays at the corner'
ExpectFail 'stuck' (Verdict $good 20 ($way + "`n" + (@(Chased 2 5500 10500 '-92.0/-829.0' "$one/-75.0/-829.0/0.0") -join "`n"))) 'five seconds against the wall, and then he comes'
ExpectFail 'floats or sinks' (Verdict $good 20 ($way -replace '/0\.4', '/-2.2')) 'two yards in the deck'
Expect 'INCONCLUSIVE' (Verdict ($good + '45.00|life|state=dead;health=0;mana=0') 20 ($way -replace '-89\.0/', '-75.0/')) 'dead before he came'
# Run 20261230-072008: VanCleef and his guards stood beside the player for two seconds and more, and struck the player down after the way.
Expect 'PASS' (Verdict ($good + '49.15|life|state=dead;health=0;mana=0') 20 $way) 'dead after the way'
Expect 'INCONCLUSIVE' (Verdict ($start + (Late 'front' 30.2 70.2) + '70.30|done|hits=0')) 'the walk went another way'
Expect 'INCONCLUSIVE' (Verdict $good) 'the world told nothing'
Expect 'INCONCLUSIVE' (Verdict (Without $good '38.00|log*') 20 $way) 'only his guards came'

$test = '6.473'
$sight = 'Target not in line of sight'
$behind = @('0.00|ready|Blindside', '0.10|combat|on=0', '0.10|life|state=alive;health=400;mana=600') + (Met 'select' 0.1 1) + '1.60|error|' + $sight
$good = @('0.00|ready|Blindside', '0.10|combat|on=0', '0.10|life|state=alive;health=400;mana=600') + (Met 'select' 0.1 1) + "1.60|error|$sight" + (Met 'wall' 1.1 1.7) + (Met 'rest' 1.8 4.3) +
    "4.80|error|$sight" + (Met 'wand' 4.4 4.9) + (Met 'calm' 5 8) + '14.00|cast|start;spell=Fireball' + '14.50|combat|on=1' +
    '16.00|log|SPELL_DAMAGE;spell=Fireball;by=Blindside;to=Edwin VanCleef;amount=30;crit=0' + (Met 'around' 8.1 16.1) + '18.00|log|RANGE_DAMAGE;spell=Shoot;by=Blindside;to=Edwin VanCleef;amount=30;crit=0' + (Met 'shoot' 16.2 18.1) + (Met 'end' 18.2 19.2) + '19.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
# Round 28: the pirates fill the list of packets with their steps. A Fireball that arrives is proof enough that the server heard the cast.
Expect 'PASS' (Verdict $good 20 'SMSG_MONSTER_MOVE') 'the steps of the pirates pushed the cast out of the list'
if ((Verdict $good).NoSight -ne "1 x in 'wall', 1 x in 'wand'") { throw "sight: $((Verdict $good).NoSight)" }
$through = (Without (Without $good '1.60|*') '*|wall') + (Late 'wall' 1.1 13.1)
ExpectFail 'Fireball through' (Verdict $through) 'nothing is said'
ExpectFail 'cast bar' (Verdict ($good + '1.50|cast|start;spell=Fireball')) 'the bar begins first'
ExpectFail 'notices nothing' (Verdict ($good + '3.50|log|SPELL_DAMAGE;spell=Fireball;by=Blindside;to=Edwin VanCleef;amount=30;crit=0')) 'through the wall, as before 7b4767fb'
Expect 'INCONCLUSIVE' (Verdict ($through + '2.00|error|Out of range.')) 'another reason'
$never = $good[0..13] + (Late 'around' 8.1 53.1) + '53.20|done|hits=0'
ExpectFail 'open side' (Verdict ((Without $never '*|cast|*') + "20.00|error|$sight")) 'refused in full view'
Expect 'INCONCLUSIVE' (Verdict ((Without $never '*|cast|*') + "20.00|error|$sight" + '21.00|life|state=dead;health=0;mana=0')) 'the guards were faster'

$test = '6.474'
$good = @('0.00|ready|Caver', '0.10|combat|on=0', '0.10|life|state=alive;health=90;mana=0', '9.80|combat|on=1', '10.00|log|SWING_DAMAGE;spell=Attack;by=Vile Familiar;to=Caver;amount=4;crit=0') + (Met 'attacked' 0.1 10.1) + (Met 'away' 10.2 18) + (Met 'along' 18.1 24.1) + '24.20|done|hits=0'
$one = 'f1=Vile Familiar'
$way = (@(Chased 0 1000 3000 '-93.5/-4294.8' "$one/-95.0/-4295.0/0.0") + @(Chased 1 3500 5000 '-110.0/-4287.0' "$one/-105.0/-4288.0/0.3") + @(Chased 2 6000 9000 '-132.0/-4282.4' "$one/-130.0/-4283.0/0.1")) -join "`n"
Expect 'PASS' (Verdict $good 20 $way) 'good record'
ExpectFail 'come along' (Verdict $good 20 ($way -replace 'f1=Vile Familiar/-130', 'f2=Vile Familiar/-130')) 'another familiar at the end of the way'
# Run 20261228-211826: attacked two seconds after the login, before the runner had asked the world for the first time.
$late = (Without ($way -split "`n") 'chase step=0*') -join "`n"
Expect 'PASS' (Verdict $good 20 $late) 'the first look is on the way'
ExpectFail 'come along' (Verdict $good 20 ($late -replace 'f1=Vile Familiar/-130', 'f2=Vile Familiar/-130')) 'and then nobody comes along'
# Run 20261231-104706: attacked in the last moment of the step, half a second after the last look.
$last = ($way -replace '(?m)^(chase step=0 .* who=).*$', '$1')
Expect 'PASS' (Verdict $good 20 $last) 'the first look with somebody is on the way'
ExpectFail 'come along' (Verdict $good 20 ($last -replace 'f1=Vile Familiar/-130', 'f2=Vile Familiar/-130')) 'nobody at first, and then nobody comes along'
ExpectFail 'floats or sinks' (Verdict $good 20 ($way -replace '/0\.3', '/3.1')) 'through the air down the slope'
ExpectSetup 'no familiar came' (Verdict (@($good[0..2]) + '0.10|step|attacked' + '75.10|timeout|attacked' + '75.10|setup|no familiar came' + '75.20|done|hits=0')) 'nobody attacks'

$test = '6.469'
$start = @('0.00|ready|Minder') + (Met 'summon' 0.1 3) + (Met 'select' 3.1 4) + (Met 'bitten' 4.1 8) + (Met 'friend' 8.1 8.8)
$swing = { param($at, $by, $to, $amount, $more = '') "$at.00|ally|SWING_DAMAGE;spell=nil;by=$by;to=$to;amount=$amount;crit=0$more" }
$lion = 'Hulking Mountain Lion'
$fight = { param($crush = ';crushing=1', $hard = 90, $glance = ';glancing=1', $soft = 7)
    foreach ($i in 0..5) { & $swing (10 + 4 * $i) $lion 'Punchbag' $hard $crush; & $swing (11 + 4 * $i) $lion 'Punchbag' 60; & $swing (12 + 4 * $i) 'Punchbag' $lion $soft $glance; & $swing (13 + 4 * $i) 'Punchbag' $lion 10 }
}
$end = (Met 'fight' 8.9 58.9) + '59.00|done|hits=0'
Expect 'PASS' (Verdict ($start + (& $fight) + $end)) 'good record'
ExpectFail 'are crushing' (Verdict ($start + (& $fight '' 60) + (& $fight '' 60) + $end)) 'no crushing blows, as before acf62802'
ExpectFail 'one and a half' (Verdict ($start + (& $fight ';crushing=1' 60) + $end)) 'crushing in name only'
ExpectFail 'are glancing' (Verdict ($start + (& $fight ';crushing=1' 90 '' 10) + $end)) 'no glancing blows'
ExpectFail 'less damage' (Verdict ($start + (& $fight ';crushing=1' 90 ';glancing=1' 10) + $end)) 'glancing in name only'
Expect 'INCONCLUSIVE' (Verdict ($start + @(& $fight)[0..5] + $end)) 'too few blows'
Expect 'INCONCLUSIVE' (Verdict ($start + (& $fight '' 60) + $end)) 'twelve blows without a crushing one prove nothing'

# --- 6.460 to 6.462 The pace on foot
$test = '6.460'
$by = '{0}|log|SWING_DAMAGE;spell=Attack;by={1};to={2};amount=9;crit=0'
function Stroll([double] $there = 7, [double] $fight = 7, [double] $after = 7) {
    @('0.00|ready|Stroller', '0.10|combat|on=0') + (Met 'load' 0.1 14.1) + (Along 14.5 $there 14.7) + (Met 'there' 14.2 30.2) + (Along 30.5 (-$there) 14.7 70) + (Met 'back' 30.3 46.3) + (Met 'select' 46.4 47) +
        '55.00|combat|on=1' + ($by -f '55.00', 'Defias Cutpurse', 'Stroller') + (Met 'pull' 47.1 55) + (Along 55.3 $fight 0.9) + (Met 'fight' 55.1 56.7) + '70.00|death|Defias Cutpurse' + (Met 'kill' 56.8 70) +
        '76.00|combat|on=0' + (Met 'calm' 70.1 76) + (Along 76.3 $after 1.3) + (Met 'after' 76.1 78.3) + '78.40|done|hits=0'
}
Expect 'PASS' (Verdict (Stroll)) 'good record'
ExpectFail 'way there' (Verdict (Stroll 4.75)) 'the slow run of before'
ExpectFail 'way back' (Verdict (Stroll 2.5)) 'it walks'
ExpectFail 'in a fight' (Verdict (Stroll 7 4.75)) 'slower in the fight'
ExpectFail 'and after it' (Verdict (Stroll 7 7 4.75)) 'slower after the fight'
# The server puts the character three yards back in the middle of the way.
$jump = (Stroll) -replace '^(2[0-9]\.\d+)\|position\|x=424000;', '$1|position|x=424000;'
$jump = @($jump | ForEach-Object { if ($_ -match '^2[2-8]\.\d+\|position\|x=424000;y=(\d+)$') { $_ -replace 'y=\d+', "y=$([int] $Matches[1] - 1300)" } else { $_ } })
ExpectFail 'jumps back' (Verdict $jump) 'three yards back'
ExpectSetup 'over before' (Verdict ((Stroll) + '55.50|combat|on=0')) 'the thief died too soon'
Expect 'INCONCLUSIVE' (Verdict (Without (Stroll) '*|position|*')) 'it never moved'

$test = '6.497'
function Amble([double] $walk = 4.5, [double] $fight = 7, [double] $after = 4.5) {
    @('0.00|ready|Stroller', '0.10|combat|on=0') + (Met 'load' 0.1 14.1) + (Met 'key' 14.2 15.2) + (Along 15.5 $walk 2.1) + (Met 'walk' 15.3 18.1) + (Along 18.4 (-$walk) 2.1 10) + (Met 'back' 18.2 21) + (Met 'select' 21.1 22) +
        '40.00|combat|on=1' + ($by -f '40.00', 'Defias Cutpurse', 'Stroller') + (Met 'pull' 22.1 40) + (Along 40.3 $fight 0.9) + (Met 'fight' 40.1 41.7) + '60.00|death|Defias Cutpurse' + (Met 'kill' 41.8 60) +
        '66.00|combat|on=0' + (Met 'calm' 60.1 66) + (Along 66.3 $after 2.1) + (Met 'after' 66.1 68.9) + (Met 'run' 69 70) + (Met 'away' 70.1 75.1) + '75.20|done|hits=0'
}
Expect 'PASS' (Verdict (Amble)) 'good record'
Expect 'PASS' (Verdict (Amble 2.5 7 2.5)) 'the walk of 2.4.3'
ExpectFail 'runs in the fight' (Verdict (Amble 4.5 4.5)) 'it walks on in the fight'
ExpectFail 'after it' (Verdict (Amble 4.5 7 7)) 'it runs on after the fight'
ExpectSetup 'walk key' (Verdict (Amble 7 7 7)) 'it never walked'
ExpectSetup 'over before' (Verdict ((Amble) + '40.50|combat|on=0')) 'the thief died too soon'
ExpectSetup 'before the walk' (Verdict ((Amble) + '0.40|combat|on=1')) 'the thief stood beside it at the login'
Expect 'INCONCLUSIVE' (Verdict (Without (Amble) '*|position|*')) 'it never moved'

$test = '6.498'
function Toggled([double] $off = 4.5, [string] $box = 'on=0', [string] $allowed = '1') {
    @('0.00|ready|Stroller', '0.10|combat|on=0', '0.10|checked|on=1;enabled=1') + (Met 'load' 0.1 14.1) + (Met 'key' 14.2 15.2) + "15.40|checked|$box;enabled=$allowed" + (Met 'off' 15.3 17) + (Along 17.4 4.5 2.1) + (Met 'walk' 17.1 20) +
        (Met 'select' 20.1 21) + '38.00|combat|on=1' + (Met 'pull' 21.1 38) + (Along 38.3 $off 0.9) + (Met 'fight' 38.1 39.7) + '40.00|checked|on=1;enabled=1' + (Met 'on' 39.8 41) + '60.00|death|Defias Cutpurse' + (Met 'kill' 41.1 60) + '60.10|done|hits=0'
}
Expect 'PASS' (Verdict (Toggled)) 'good record'
ExpectFail 'goes on walking' (Verdict (Toggled 7)) 'it runs with the box off'
ExpectSetup 'box did not change' (Verdict (Toggled 4.5 'on=1')) 'the click did nothing'
ExpectSetup 'grey' (Verdict (Toggled 4.5 'on=0' '0')) 'the server has it turned off'
ExpectSetup 'RunInCombat is not there' (Verdict (Without (Toggled) '*|checked|*')) 'no add-on'

$test = '6.461'
function Stride([double] $walk = 7, [double] $cheetah = 9.1, [double] $pony = 9.1) {
    @('0.00|ready|Strider', '0.10|buffs|names=') + (Met 'load' 0.1 14.1) + (Along 14.5 $walk 1.7) + (Met 'walk' 14.2 17) + '18.00|buffs|names=Aspect of the Cheetah' + (Met 'aspect' 17.1 18) + (Along 18.4 $cheetah 1.2) + (Met 'cheetah' 18.1 20.6) +
        '24.00|buffs|names=Travel Pony' + (Met 'mount' 20.7 24) + (Along 24.4 $pony 1.2) + (Met 'pony' 24.1 26.6) + '28.00|buffs|names=' + (Met 'end' 26.7 28) + '28.10|done|hits=0'
}
Expect 'PASS' (Verdict (Stride)) 'good record'
ExpectFail 'normal speed' (Verdict (Stride 4.75)) 'the slow run of before'
ExpectFail 'The cheetah' (Verdict (Stride 7 6.2)) 'the aspect counts from a slow run'
ExpectFail 'The pony' (Verdict (Stride 7 9.1 6.2)) 'the pony counts from a slow run'
ExpectFail 'The pony' (Verdict (Stride 7 9.1 11.8)) 'aspect and pony together'

$test = '6.462'
# Looks of the world every 150 ms during one way; $behind: how far the follower is, in yards, after so many seconds. Out of step with the clock by a tick now and then.
function Walked([int] $step, [scriptblock] $behind, [string] $who = 'Outrider', [double] $speed = 4.75) {
    $c = [cultureinfo]::InvariantCulture; $spot = { param($yards) '{0}/0.00' -f ([double] $yards).ToString('0.00', $c) }
    $rows = for ($ms = 0; $ms -le 16000; $ms += 150) {
        $seconds = [math]::Min($ms, 14700) / 1000 + $(if ($ms % 450) { 0 } else { 0.05 })
        $imp = [math]::Max(0.0, $seconds - 1) * $speed
        "pace step=$step at=$(1000000 * $step + $ms) who=me=$(& $spot ([math]::Floor($seconds * 2) / 2 * $speed)),$who=$(& $spot (& $behind $seconds)),pet=$(& $spot $imp)"
    }
    ($rows -join "`n") + "`n"
}
$even = { param($s) [math]::Max(0.0, $s - 0.5) * 4.75 }
$good = @('0.00|ready|Rambler', $summon) + (Met 'summon' 0.1 3) + '12.00|petnear|ten=1' + (Met 'imp' 3.1 14) + (Met 'stand' 14.1 17.1) + (Along 17.4 4.75 14.7) + (Met 'there' 17.2 33.2) + (Along 33.5 -4.75 14.7 70) + (Met 'back' 33.3 49.3) + '49.40|done|hits=0'
$say = { param($away = '3.5') (Companions 3 28 4.75 0 "Outrider=$away/0/0") + (Companions 4 28 4.75 0 "Outrider=$away/0/0") + (Walked 3 $even) + (Walked 4 $even) }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
$full = { param($s) [math]::Max(0.0, $s - 0.5) * 7 }
$fast = @('0.00|ready|Rambler', $summon) + (Met 'summon' 0.1 3) + '12.00|petnear|ten=1' + (Met 'imp' 3.1 14) + (Met 'stand' 14.1 17.1) + (Along 17.4 7 9.7) + (Met 'there' 17.2 33.2) + (Along 33.5 -7 9.7 70) + (Met 'back' 33.3 49.3) + '49.40|done|hits=0'
$quick = { param($behind) (Companions 3 28 7 0 'Outrider=3.5/0/0') + (Companions 4 28 7 0 'Outrider=3.5/0/0') + (Walked 3 $behind -Speed 7) + (Walked 4 $behind -Speed 7) }
Expect 'PASS' (Verdict $fast -packets (& $quick $full)) 'at the normal speed'
ExpectFail 'without stopping' (Verdict $fast -packets (& $quick { param($s) [math]::Floor($s) * 7 })) 'a jump each second at the normal speed'
ExpectFail 'companion stays close' (Verdict $fast -packets ((& $quick $full) -replace 'Outrider=3\.5', 'Outrider=24.0')) 'it falls behind at the normal speed'
$told = (Companions 3 28 4.75 0 'Outrider=2.4/0/0') + (Companions 4 28 4.75 0 'Outrider=2.4/0/0')
# The walk of this test played on build eb8a8af, where the companion ran and stood still by turns and the imp did not.
$played = ([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'checks\6.462-eb8a8af.txt')) -replace "`r")
$verdict = Verdict $good -packets ($told + $played)
ExpectFail 'without stopping' $verdict 'the companion of build eb8a8af'
if (($verdict -join "`n") -match '(?m)^\W*FAIL.*so does the imp') { throw '6.462 : the imp of build eb8a8af walked evenly' }
# The same walk played on the repair of D-80.
$played = ([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'checks\6.462-8cbb7c25.txt')) -replace "`r")
Expect 'PASS' (Verdict $good -packets ($told + $played)) 'the companion of build 8cbb7c25'
ExpectFail 'without stopping' (Verdict $good -packets ($told + (Walked 3 $even) + (Walked 4 { param($s) [math]::Floor($s) * 4.75 }))) 'a jump each second on the way back only'
ExpectFail 'without stopping' (Verdict $good -packets ($told + (Walked 3 { param($s) $s * 4.75 - $(if ($s -gt 6 -and $s -lt 7) { ($s - 6) * 4.75 } elseif ($s -ge 7) { 4.75 } else { 0 }) }) + (Walked 4 $even))) 'one stop of a second'
Expect 'INCONCLUSIVE' (Verdict $good -packets $told) 'the world told no places'
Expect 'INCONCLUSIVE' (Verdict $good -packets ($told + (Walked 3 $even) + (Walked 4 $even 'Somebody'))) 'the companion was not there on the way back'
ExpectFail 'companion stays close' (Verdict $good -packets (& $say '24.0')) 'the companion falls behind'
ExpectFail 'imp too' (Verdict ($good + '25.00|petnear|ten=0' + '29.00|petnear|ten=1') -packets (& $say)) 'the imp falls behind'
Expect 'INCONCLUSIVE' (Verdict $good) 'the world was not asked'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*|position|*') -packets (& $say)) 'nobody walked'

# --- 5.7 to 9.2 of round 26: orders to a companion, heals between the two, and scenes with a character of their own
function Friend([string] $owner) { @("0.00|ready|$owner") + (Met 'summon' 0.1 3) + (Met 'select' 3.1 4) }

$test = '6.279'
$frame = (Friend 'Overseer') + '3.00|petbar|level=70;names=Vampiric Embrace/Power Word: Shield/Flash Heal' + '3.00|buffs|names=Battle Shout' + (Met 'embrace' 4.1 5.5)
$good = $frame + '8.00|buffs|names=Battle Shout/Power Word: Shield' + (Met 'shield' 5.6 8) + (Met 'keep' 8.1 11.1) + '11.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'gets Vampiric Embrace' (Verdict ((Friend 'Overseer') + '3.00|petbar|level=70;names=Vampiric Embrace' + (Late 'embrace' 4.1 18.1) + '18.20|done|hits=0')) 'the first click does nothing'
ExpectFail 'I get the shield' (Verdict ($frame + (Late 'shield' 5.6 19.6) + (Met 'keep' 19.7 22.7) + '22.80|done|hits=0')) 'the second click does nothing'
ExpectFail 'it stays' (Verdict ($good + '10.00|buffs|names=Battle Shout')) 'gone at once'
Expect 'INCONCLUSIVE' (Verdict ($good -replace '^3.00\|buffs\|names=Battle Shout', '3.00|buffs|names=Power Word: Shield')) 'the shield was there before'
ExpectSetup 'not on the bar' (Verdict ($good -replace 'Vampiric Embrace/', '')) 'another bar'

$test = '6.295'
$frame = (Friend 'Overseer') + '3.00|petbar|level=46;names=PET_ACTION_ATTACK/PET_ACTION_FOLLOW/PET_ACTION_WAIT/Auto Shot/Explosive Trap' + (Met 'quiet' 4.1 10.1)
$bursts = @(1..3 | ForEach-Object { Ally 12.5 'Trapster' 'Explosive Trap Effect' 150 })
$good = $frame + $bursts + (Met 'trap' 10.2 12.5) + (Met 'burst' 12.6 14.6) + '14.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'trap goes off' (Verdict ($frame + (Late 'trap' 10.2 25.2) + '25.30|done|hits=0')) 'no trap'
ExpectFail 'with damage' (Verdict ($good -replace 'amount=150', 'amount=0')) 'it burns nobody'
Expect 'INCONCLUSIVE' (Verdict ($frame + (Missed 12.5 'Trapster' 'Explosive Trap Effect') + (Met 'trap' 10.2 12.5) + (Met 'burst' 12.6 14.6) + '14.70|done|hits=0')) 'everybody resists it'
Expect 'INCONCLUSIVE' (Verdict ($good + (Ally 6 'Trapster' 'Explosive Trap Effect'))) 'a trap before the click'
ExpectSetup 'not on the bar' (Verdict ($good -replace '/Explosive Trap', '')) 'another bar'
ExpectSetup 'not on button 5' (Verdict ($good -replace '/Auto Shot', '')) 'the button beside it'

$test = '6.296'
$frame = (Friend 'Overseer') + '3.00|petbar|level=45;names=PET_ACTION_ATTACK/PET_ACTION_FOLLOW/PET_ACTION_WAIT/Flametongue Weapon' + '3.50|caster|success;spell=Flametongue Weapon;id=16339' + (Met 'quiet' 4.1 10.1)
$blows = @(1..4 | ForEach-Object { Ally (15 + 2 * $_) 'Flamehand' 'Attack' 90 'SWING_DAMAGE' })
$good = $frame + '10.60|caster|success;spell=Flametongue Weapon;id=16339' + (Met 'click' 10.2 14.2) + $blows + (Ally 17.1 'Flamehand' 'Flametongue Attack' 20) + (Met 'burn' 14.3 17.1) + (Met 'more' 17.2 25.2) + '25.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'click makes it cast' (Verdict (Without $good '10.60*')) 'only the one at its arrival'
ExpectFail 'without an error' (Verdict ($good + '10.70|error|You have no weapon equipped')) 'an error'
ExpectFail 'blows burn' (Verdict ((Without (Without (Without $good '*Flametongue Attack*') '*burn') '*more') + (Late 'burn' 14.3 39.3))) 'no fire'
Expect 'INCONCLUSIVE' (Verdict ((Without (Without (Without (Without $good '*Flametongue Attack*') '*burn') '*more') '*SWING*') + (Late 'burn' 14.3 39.3))) 'it struck nobody'
ExpectSetup 'not on the bar' (Verdict ($good -replace '/Flametongue Weapon', '')) 'another bar'
# Run 20261228-162409: Attack takes no place on that bar, so the button beside the spell was pressed.
ExpectSetup 'not on button 4' (Verdict ((Without $good '10.60*') -replace '/Flametongue Weapon', '/Lightning Bolt/Flametongue Weapon')) 'the button of another spell'

$test = '6.298'
$frame = (Friend 'Overseer') + '3.00|petbar|level=46;names=Blizzard'
$waves = { param([int] $each) @(1..7 | ForEach-Object { $at = 5 + $_; @(1..$each | ForEach-Object { Ally $at 'Snowfall' 'Blizzard' 120 }) }) }
$end = (Met 'storm' 4.1 6) + (Met 'waves' 6.1 14.1) + '14.20|done|hits=0'
Expect 'PASS' (Verdict ($frame + (& $waves 4) + $end)) 'good record'
ExpectFail 'more than one enemy' (Verdict ($frame + (& $waves 1) + $end)) 'only the selected one'
ExpectFail 'wave after wave' (Verdict ($frame + @((& $waves 4)[0..3]) + $end)) 'one wave'
ExpectFail 'after the click' (Verdict ($frame + (Late 'storm' 4.1 19.1) + '19.20|done|hits=0')) 'nothing falls'
ExpectSetup 'not on the bar' (Verdict (($frame -replace 'names=Blizzard', 'names=Fireball') + (& $waves 4) + $end)) 'another bar'

$test = '6.299'
$both = { param([double] $at) $s = ('{0:0.00}' -f $at).Replace(',', '.'); "$s|log|SPELL_HEAL;spell=Prayer of Healing;by=Soother;to=Sufferer;amount=460;crit=0", "$s|ally|SPELL_HEAL;spell=Prayer of Healing;by=Soother;to=Soother;amount=460;crit=0" }
$first = (Friend 'Sufferer') + '3.00|petbar|level=45;names=Prayer of Healing/Smite' + '3.00|own|health=4070' + '3.00|pet|name=Soother;health=100;max=1022' + '20.00|pet|name=Soother;health=74;max=1022' + (Met 'bitten' 4.1 20) + '25.00|own|health=2370' + (Met 'tapped' 20.1 25)
$heal = (& $both 28.5) + '28.60|own|health=2830' + '28.60|pet|name=Soother;health=98;max=1022' + (Met 'prayer' 25.1 28.5) + (Met 'after' 28.6 29.6)
$later = (Met 'role' 29.7 30.2) + (Met 'again' 30.3 39.3) + (& $both 42) + (Met 'itself' 39.4 64.4) + '64.50|done|hits=0'
Expect 'PASS' (Verdict ($first + $heal + $later)) 'good record'
ExpectFail '6.299: a click' (Verdict ($first + (Late 'prayer' 25.1 39.1) + '39.20|done|hits=0')) 'the click does nothing'
ExpectFail '6.299: my health rises' (Verdict (($first + $heal + $later) -replace 'health=2830', 'health=2375')) 'my health stays'
ExpectFail '6.299: and that of the companion' (Verdict (Without ($first + $heal + $later) '28.50|ally*')) 'only me'
ExpectFail '6.302' (Verdict (Without ($first + $heal + $later) '42.00*')) 'not by itself'
ExpectFail '6.302' (Verdict (Without ($first + $heal + $later) '42.00|ally*')) 'a heal for one'
ExpectSetup 'not on the bar' (Verdict (($first -replace 'Prayer of Healing/', '') + $heal + $later)) 'another bar'

$test = '6.34'
$good = (Friend 'Votary') + '3.00|pet|name=Comforter;health=100;max=1022' + '30.00|pet|name=Comforter;health=54;max=1022' + (Met 'bitten' 4.1 30) + '30.50|chat|Threat on Hulking Mountain Lion:' + '30.50|chat|1. Comforter 160' + (Met 'before' 30.1 32.1) + (Met 'friend' 32.2 33) +
    '35.00|log|SPELL_HEAL;spell=Flash Heal;by=Votary;to=Comforter;amount=300;crit=0' + (Met 'heal' 33.1 35) + (Met 'back' 35.1 36) + '36.50|chat|Threat on Hulking Mountain Lion:' + '36.50|chat|1. Comforter 170' + '36.50|chat|2. You 150 (88%)' + (Met 'list' 36.1 36.5) + (Met 'read' 36.6 38.3) + '38.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'puts me on the list' (Verdict (Without $good '*You 150*')) 'I am not on it'
ExpectFail 'half of the health' (Verdict ($good -replace 'You 150', 'You 300')) 'all of it'
ExpectFail 'not on the list before' (Verdict ($good + '30.60|chat|2. You 40 (25%)')) 'there already'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'health=54', 'health=80')) 'a part of the heal was too much'
ExpectSetup 'did damage' (Verdict ($good + '20.00|log|SPELL_DAMAGE;spell=Smite;by=Votary;to=Hulking Mountain Lion;amount=9;crit=0')) 'a blow of the priest'
ExpectSetup 'not one' (Verdict ($good + '36.20|log|SPELL_HEAL;spell=Flash Heal;by=Votary;to=Comforter;amount=300;crit=0')) 'two heals'

$test = '6.439'
$lion = 'Hulking Mountain Lion'
$bite = { param([double] $at) ('{0:0.00}' -f $at).Replace(',', '.') + "|ally|SWING_DAMAGE;spell=Attack;by=$lion;to=Consoler;amount=30;crit=0" }
$part = { param([double] $at) ('{0:0.00}' -f $at).Replace(',', '.') + "|log|DAMAGE_SPLIT;spell=Blessing of Sacrifice;by=$lion;to=Martyr;amount=13;crit=0" }
$good = (Friend 'Martyr') + '3.00|own|health=4397' + (& $bite 8) + (Met 'bitten' 4.1 8) + (Met 'friend' 8.1 9) + (Met 'blessing' 9.1 10) + (Met 'again' 10 10.1) + (& $bite 12) + (& $part 12) + '12.10|own|health=4384' + (& $bite 14) + (& $part 14) + '14.10|own|health=4371' + (Met 'shared' 10.1 22.1) +
    (Met 'shield' 22.2 23) + (& $bite 25) + (& $bite 27) + (& $bite 29) + (Met 'safe' 23.1 31.1) + '31.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'My health falls' (Verdict (Without $good '1?.10|own*')) 'nothing happens to me'
ExpectFail 'combat log shows' (Verdict (Without $good '*SPLIT*')) 'no line'
$whole = { param([double] $at, $how = 'SPELL_DAMAGE') $t = ('{0:0.00}' -f $at).Replace(',', '.'); "$t|ally|$how;spell=Blessing of Sacrifice;by=Consoler;to=Martyr;amount=33;crit=0"; "$t|ally|SWING_MISSED;spell=Attack;by=$lion;to=Consoler" }
$taken = (Without $good '1[24].00*' | Where-Object { $_ -notmatch '^(12|14|25|27|29)(\.00)?\|(ally|log)' }) + (& $whole 12) + '12.00|log|SPELL_DAMAGE;spell=Blessing of Sacrifice;by=Consoler;to=Martyr;amount=33;crit=0' + (& $whole 14) + (& $whole 25 'DAMAGE_SHIELD_MISSED') + (& $whole 27 'DAMAGE_SHIELD_MISSED')
Expect 'PASS' (Verdict $taken) 'round 28: the paladin takes over whole blows'
Expect 'INCONCLUSIVE' (Verdict ($taken | Where-Object { $_ -notmatch 'spell=Blessing of Sacrifice;by' })) 'only dodges: nothing to share'
ExpectSetup 'did not turn' (Verdict ('0.00|ready|Martyr', '60.00|setup|the lion did not turn to the companion again', '60.00|done|hits=0')) 'the lion stays with the paladin'
ExpectFail 'Divine Shield stops' (Verdict ($good + '27.10|own|health=4350')) 'it goes on'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '25.00*') '27.00*')) 'hardly bitten under the shield'
Expect 'INCONCLUSIVE' (Verdict (Without (Without $good '14.00*') '14.10*')) 'one bite says little'

$test = '6.54'
$sentry = 'Scarshield Sentry'
$good = @('0.00|ready|Gatekeeper') + "1.00|log|SPELL_DAMAGE;spell=Shoot;by=$sentry;to=Gatekeeper;amount=90;crit=0" + (Met 'attacked' 0.1 1) + "9.00|log|SPELL_DAMAGE;spell=Multi-Shot;by=$sentry;to=Gatekeeper;amount=120;crit=0" + (Met 'fight' 1.1 26.1) + '26.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'uses Shoot' (Verdict ($good -replace 'SPELL_DAMAGE;spell=(Shoot|Multi-Shot)', 'SWING_DAMAGE;spell=Attack')) 'only plain blows'
ExpectFail 'uses Shoot' (Verdict ($good -replace 'spell=(Shoot|Multi-Shot)', 'spell=Strike')) 'the spell of another kind'
ExpectSetup 'no Sentry attacked' (Verdict ('0.00|ready|Gatekeeper', '40.00|setup|no Sentry attacked', '40.00|done|hits=0')) 'nobody comes'

$test = '9.2'
$good = @('0.00|ready|Inquest') + (Met 'select' 0.1 1) + (Met 'pull' 1.1 4) + '31.00|death|Interrogator Vishas' + (Met 'fall' 4.1 31) + '31.40|said|by=Vorrel Sengutz;text=Finally. The bastard got what he deserved.' + (Met 'words' 31.1 31.4) + (Met 'stay' 31.5 33.5) + '33.60|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Vorrel is glad' (Verdict ((Without (Without $good '*Vorrel*') '*words') + (Late 'words' 31.1 39.1))) 'not a word'
ExpectFail 'Vorrel is glad' (Verdict ($good -replace 'by=Vorrel Sengutz', 'by=Scarlet Scryer')) 'somebody else'
ExpectFail 'says it once' (Verdict ($good + '32.50|said|by=Vorrel Sengutz;text=Finally. The bastard got what he deserved.')) 'twice'
ExpectSetup 'did not die' (Verdict ('0.00|ready|Inquest', '100.00|setup|Vishas did not die', '100.00|done|hits=0')) 'he lives'

$test = '7.5'
$good = @('0.00|ready|Jailbreaker') + (Met 'select' 0.1 1) + (Met 'pull' 1.1 4) + '25.00|death|Rethilgore' + (Met 'fall' 4.1 25) + '25.20|said|by=Deathstalker Adamant;text=Lok Ogar' + '25.20|said|by=Sorcerer Ashcrombe;text=For once I agree with you... scum.' + (Met 'words' 25.1 31.1) + '31.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Adamant says' (Verdict (Without $good '*Adamant*')) 'only one speaks'
ExpectFail 'Ashcrombe says' (Verdict (Without $good '*Ashcrombe*')) 'only the other speaks'
ExpectFail 'about his death' (Verdict ($good -replace 'For once I agree with you... scum.', 'Follow me.')) 'other words'
ExpectFail 'Adamant says' (Verdict ($good -replace '^25.20\|said\|by=Deathstalker', '10.00|said|by=Deathstalker')) 'long before'

$test = '7.7'
$fen = 'Fenrus the Devourer'; $void = "Arugal's Voidwalker"
$good = @('0.00|ready|Wolfslayer') + (Met 'select' 0.1 1) + (Met 'pull' 1.1 4) + "9.00|death|$fen" + (Met 'fall' 4.1 9) + '9.20|said|by=Archmage Arugal;text=Who dares interfere with the Sons of Arugal?' + (Met 'call' 9.1 9.2) + "21.90|who|name=$void" + (Met 'walkers' 9.3 21.9) + (Met 'hit' 22 26) +
    "26.10|death|$void" + "29.00|death|$void" + "33.00|death|$void" + "37.00|death|$void" + (Met 'kill' 26.1 66.1) + '67.00|who|name=none' + (Met 'left' 66.2 70.2) + '70.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Arugal calls' (Verdict ((Without (Without $good '*Who dares*') '*call') + (Late 'call' 9.1 17.1))) 'not a word'
# Run 20261228-212927: he called in the same moment as the wolf died, the script waited for a second call and stopped there.
Expect 'INCONCLUSIVE' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 9.05 }) + '9.04|said|by=Archmage Arugal;text=Who dares interfere with the Sons of Arugal?' + (Late 'call' 9.1 17.1) + '17.20|done|hits=0')) 'the script did not get to the voidwalkers'
ExpectFail 'Voidwalkers come' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 9.3 }) + (Late 'walkers' 9.3 34.3) + '34.40|done|hits=0')) 'nobody comes'
ExpectFail 'before the flash' (Verdict ($good -replace '^21\.90?\|', '12.00|')) 'much too early'
ExpectFail 'Four of them' (Verdict (Without $good '37.00*')) 'three'
ExpectFail 'Four of them' (Verdict ($good + "41.00|death|$void")) 'five'
Expect 'INCONCLUSIVE' (Verdict ((Without $good '37.00*') -replace 'name=none', "name=$void")) 'one lives on'
# Run 20261230-072919: the last target says nothing about a voidwalker that was seen a moment before.
Expect 'INCONCLUSIVE' (Verdict ((Without $good '37.00*') + "68.00|who|name=$void" + '69.00|who|name=Shadowfang Ragetooth')) 'one behind the player, then a wolf'
# Run 20261230-182639: the last one was selected after the others fell, out of reach at the stairs, and let go before the look around.
Expect 'INCONCLUSIVE' (Verdict ((Without $good '37.00*') + "34.00|who|name=$void")) 'one that nobody could reach'
ExpectFail 'Four of them' (Verdict ((Without $good '37.00*') + "30.00|who|name=$void")) 'three, the last one selected before it died'

$test = '5.7'
$walk = (Met 'select' 1 2) + (Met 'view' 2.1 3) + (Met 'rest' 3.1 4.6) + (Met 'turn' 4.7 8) + (Met 'near' 8.1 12) + (Met 'face' 12.1 13)
$good = @('0.00|ready|Bearslayer') + '0.90|chat|Wolves: 25 of 25 alive' + (Met 'all' 0.1 0.9) + $walk + '16.00|death|Young Forest Bear' + (Met 'kill' 13.1 16) + (Met 'rest after' 16.1 18.1) + '18.40|chat|Wolves: 25 of 25 alive' + (Met 'later' 18.2 21.2) + '21.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'bear changes nothing' (Verdict ($good -replace '^18.40\|chat\|Wolves: 25', '18.40|chat|Wolves: 24')) 'one less'
Expect 'INCONCLUSIVE' (Verdict (Without $good '18.40*')) 'no second answer'
ExpectSetup 'wolf died' (Verdict ($good + '15.00|death|Gray Forest Wolf')) 'a wolf too'

# --- 6.415 to 6.418 Raids
$test = '6.415'
$one = 'Raidtank', 'Raidheal', 'Raidmage', 'Raidlock'; $two = 'Raidrogue', 'Raidshot', 'Raiddruid', 'Raidtotem', 'Raidpal'
$who = { param($names) @($names | ForEach-Object { "$_=5.0/0/0" }) -join ',' }
$formed = '10.00|chat|Raid formed: up to nine companions can come along.'
$begin = @('0.00|ready|Raidlead') + (Met 'four' 0.1 6.1) + $formed + (Met 'raid' 6.2 10) + (Met 'nine' 10.1 18.1)
$strikes = @(($one + $two) | ForEach-Object { "30.00|ally|SWING_DAMAGE;spell=Attack;by=$_;to=Theramore Combat Dummy;amount=9;crit=0" })
$fight = (Met 'select' 18.2 19) + (Met 'pull' 19.1 22) + $strikes + (Met 'fight' 22.1 47.1)
$good = $begin + $fight + '48.00|chat|The raid is over: up to four companions can stay.' + (Met 'end raid' 47.2 48) + (Met 'left' 48.1 52.1) + '52.20|done|hits=0'
$say = { param($four = $one, $nine = $one + $two, $left = $one) (Companions 1 5 7 0 (& $who $four)) + (Companions 3 8 7 0 (& $who $nine)) + (Companions 8 4 7 0 (& $who $left)) }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
ExpectFail 'Four companions' (Verdict $good -packets (& $say $one[0..2])) 'one does not come'
ExpectFail 'nine are there' (Verdict $good -packets (& $say $one $one)) 'the second party does not come'
ExpectFail 'attack the dummy' (Verdict (Without $good '*by=Raidtotem*') -packets (& $say)) 'one looks on'
ExpectFail 'raid is formed' (Verdict (@('0.00|ready|Raidlead') + (Met 'four' 0.1 6.1) + (Late 'raid' 6.2 21.2) + '21.30|done|hits=0') -packets (& $say)) 'no raid'
ExpectFail 'End raid ends' (Verdict ($begin + $fight + (Late 'end raid' 47.2 62.2) + '62.30|done|hits=0') -packets (& $say)) 'it does not end'
ExpectFail 'first four stay' (Verdict $good -packets (& $say $one ($one + $two) ($one + $two))) 'everybody stays'
ExpectFail 'first four stay' (Verdict $good -packets (& $say $one ($one + $two) $two[0..3])) 'the wrong four stay'

$test = '6.416'
$aura = { param($names) $t = 27.0; foreach ($name in $one + $two) { $t += 1.5; "$($t.ToString('0.00', [cultureinfo]::InvariantCulture))|targetbuffs|of=$name;names=$(if ($name -in $names) { 'Battle Shout/Devotion Aura' })" } }
$looks = $t = 26.5; $looks = foreach ($name in $one + $two) { Met $name ($t + 0.1) ($t + 1.5); $t += 1.5 }
$show = { param($names) $begin + '19.00|buffs|names=Devotion Aura' + (Met 'aura' 18.2 19) + (Met 'spread' 19.1 24.1) + $looks + (& $aura $names) + (Met 'end' 41 42.5) + '42.60|done|hits=0' }
$say = { param($names) Companions 5 9 7 0 (& $who $names) }
Expect 'PASS' (Verdict (& $show $one) -packets (& $say ($one + $two))) 'good record'
ExpectFail 'first party have' (Verdict (& $show $one[0..2]) -packets (& $say ($one + $two))) 'one of the own party goes without'
ExpectFail 'second party do not' (Verdict (& $show ($one + $two)) -packets (& $say ($one + $two))) 'the whole raid has it'
ExpectSetup 'fewer than nine' (Verdict (& $show $one) -packets (& $say $one)) 'only four companions'
Expect 'INCONCLUSIVE' (Verdict (Without (& $show $one) '*of=Raidpal*') -packets (& $say ($one + $two))) 'one was not seen'

$test = '6.417'
$good = $begin + '19.00|chat|Party saved.' + (Met 'save' 18.2 19) + (Met 'gone' 19.1 24.1) + (Met 'back' 24.2 34.2) + '34.30|done|hits=0'
$say = { param($gone = @(), $back = $one + $two) (Companions 3 8 7 0 (& $who ($one + $two))) + (Companions 5 5 7 0 (& $who $gone)) + (Companions 6 9 7 0 (& $who $back)) }
Expect 'PASS' (Verdict $good -packets (& $say)) 'good record'
ExpectFail 'raid is saved' (Verdict ($begin + (Late 'save' 18.2 28.2) + '28.30|done|hits=0') -packets (& $say)) 'nothing is saved'
ExpectFail 'sends everybody home' (Verdict $good -packets (& $say $two)) 'the second party stays'
ExpectFail 'brings back all nine' (Verdict $good -packets (& $say @() $one)) 'only four come back'
ExpectSetup 'fewer than nine' (Verdict $good -packets (Companions 3 8 7 0 (& $who $one))) 'only four companions'

$test = '6.418-a'
$begin = @('0.00|ready|Raidlead') + (Met 'group' 0.1 40) + '42.00|raid|names=Commoner=1/Raidlead=1' + (Met 'raid' 40.1 42)
$moved = '44.00|raid|names=Commoner=2/Raidlead=1'
$talk = @('46.00|talk|kind=raid_leader;from=Raidlead;text=All together now.') + (Met 'talk' 44.1 46) + '48.00|talk|kind=raid_warning;from=Raidlead;text=Mind the gap.' + (Met 'warn' 46.1 48)
$good = $begin + $moved + (Met 'move' 42.1 44) + $talk + '51.00|talk|kind=ready;from=Commoner;text=1' + (Met 'answer' 48.1 51) + (Met 'stay' 51.1 57.1) + (Met 'end' 57.2 60.2) + '60.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'becomes a raid' (Verdict (@('0.00|ready|Raidlead') + (Met 'group' 0.1 40) + (Late 'raid' 40.1 70.1) + '70.20|done|hits=0')) 'it stays a group'
ExpectFail 'group 2' (Verdict ($begin + (Late 'move' 42.1 67.1) + '67.20|done|hits=0')) 'Commoner stays where he is'
ExpectFail 'is ready' (Verdict ($good -replace 'from=Commoner;text=1', 'from=Commoner;text=0')) 'the answer is no'
ExpectFail 'is ready' (Verdict ($begin + $moved + (Met 'move' 42.1 44) + $talk + (Late 'answer' 48.1 93.1) + '93.20|done|hits=0')) 'no answer'
ExpectSetup 'no group' (Verdict (@('0.00|ready|Raidlead') + (Late 'group' 0.1 230) + '230.00|setup|no group, see 6.398' + '230.10|done|hits=0')) 'no group'

$test = '6.418-b'
$begin = @('0.00|ready|Commoner') + (Met 'ready' 0.1 17.1) + '19.00|talk|kind=invite;from=Raidlead' + (Met 'asked' 17.2 19) + (Met 'group' 19.1 21)
$good = $begin + '23.00|raid|names=Commoner=1/Raidlead=1' + (Met 'raid' 21.1 23) + '25.00|raid|names=Commoner=2/Raidlead=1' + (Met 'move' 23.1 25) + '27.00|talk|kind=raid_leader;from=Raidlead;text=All together now.' + (Met 'heard' 25.1 27) +
    '29.00|talk|kind=raid_warning;from=Raidlead;text=Mind the gap.' + (Met 'warned' 27.1 29) + '31.00|talk|kind=readycheck;from=Raidlead' + (Met 'check' 29.1 31) + (Met 'end' 31.1 35.1) + '35.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'in a raid' (Verdict ($begin + (Late 'raid' 21.1 51.1) + '51.20|done|hits=0')) 'he sees no raid'
ExpectFail 'in the raid chat' (Verdict ($good -replace 'kind=raid_leader;', 'kind=party;')) 'the words come in the party chat'
ExpectFail 'as a warning' (Verdict ($good -replace 'kind=raid_warning;', 'kind=raid_leader;')) 'the warning is ordinary chat'
ExpectFail 'asked if he is ready' (Verdict ((Without (Without $good '*readycheck*') '3[15]*') + '59.00|timeout|check' + '59.10|done|hits=0')) 'no question'

# --- what the runner writes of the companions
. (Join-Path $PSScriptRoot 'company.ps1')
$answer = '{"x":10,"y":20,"runSpeed":4.75,"mount":0,"companions":[{"name":"Raidtank","x":13,"y":24,"mount":60002,"inCombat":true},{"name":"Raidheal","x":null}]}' | ConvertFrom-Json
$line = CompanyLine 3 $answer
if ($line -ne 'company step=3 speed=4.75 mount=0 who=Raidtank=5.0/60002/1') { throw "company line: $line" }
$back = @(CompanyIn "x`n$line`n" @(@{ Observe = @{ name = 'a' } }, @{ Observe = @{ name = 'b' } }, @{ Observe = @{ name = 'c' } }, @{ Observe = @{ name = 'd' } }) 'd')
if ($back.Count -ne 1 -or $back[0].Who['Raidtank'].Away -ne 5 -or !$back[0].Who['Raidtank'].Fight) { throw 'company line is not read back' }
if (@((CompanyIn (CompanyLine 0 ('{"x":1,"y":1,"runSpeed":7,"mount":0,"companions":[]}' | ConvertFrom-Json)) @(@{ Observe = @{ name = 'a' } }) 'a').Who.Keys).Count) { throw 'nobody is there, and somebody was read' }
$answer = '{"now":123456,"x":10,"y":20.5,"companions":[{"name":"Raidtank","x":13,"y":24},{"name":"Raidheal","x":null}],"pet":{"name":"Imp","x":-1.25,"y":0}}' | ConvertFrom-Json
$line = PaceLine 3 $answer
if ($line -ne 'pace step=3 at=123456 who=me=10.00/20.50,Raidtank=13.00/24.00,pet=-1.25/0.00') { throw "pace line: $line" }
$cases += 4
# --- end of round 25

# --- Conversations with an NPC (talk.ps1). The first two steps of every one: the NPC is selected, and its window opens.
function Talked([string] $npc, [string] $window, [double] $at, [string] $number = '', [string] $says = 'Hello') {
    @(Met "npc$number" $at ($at + 1)) + "$($at + 1.5)|window|name=$window;by=$npc;text=$says" + @(Met "talk$number" ($at + 1.1) ($at + 2))
}
function Hand([double] $at, [string] $what, [string] $why = '') { "$at|pressed|what=$what;done=$(if ($why) { "0;why=$why" } else { 1 })" }
function Spell([double] $at, [string] $kind, [string] $name, [string] $rank = '', [int] $cost = 0, [int] $level = 0) { "$at|entry|window=trainer;kind=$kind;name=$name;rank=$rank;cost=$cost;level=$level" }
# A line of the trainer that turns from one colour into another.
function Turns([double] $at, [string] $from, [string] $to, [string] $name, [string] $rank = '', [int] $cost = 0, [int] $level = 0) {
    (Spell $at $from $name $rank $cost $level) -replace '\|entry\|', '|entrygone|'; Spell $at $to $name $rank $cost $level
}

$test = '2.10'
$option = 'window=gossip;kind=gossip;name=Can you send me to Theramore? I have an urgent message to Lady Jaina from Highlord Bolvar.'
$other = "window=gossip;kind=available;name=[5] Malin's Request"
$good = @('0.00|ready|Gossip') + (Talked 'Archmage Malin' 'gossip' 15) + "16.50|entry|$option" + "16.50|entry|$other" + (Met 'option' 17.1 17.2) + '18.00|windowgone|name=gossip' + (Met 'closed' 17.3 18.1) +
    (Hand 19 'Return to Jaina') + (Met 'abandon' 18.2 21.2) + (Talked 'Archmage Malin' 'gossip' 22 2) + "23.50|entry|$other" + (Met 'look' 24.1 26.1) + '26.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
# Round 27: the levels of the quests in the lab database are not those of its first copy.
Expect 'PASS' (Verdict ($good -replace '\[5\]', '[32]')) 'another level of the quest'
ExpectFail 'option to Theramore' (Verdict ($good + "23.50|entry|$option")) 'the option stays'
ExpectFail 'other quest of Malin' (Verdict (Without $good "23.50|entry|*")) 'the new conversation is empty'
ExpectSetup 'not given up: the button was not there' (Verdict ((Without $good '*Return to Jaina*') + (Hand 19 'Return to Jaina' 'not there'))) 'no such quest'
ExpectSetup 'not there at the start' (Verdict ('0.00|ready|Gossip', '23.00|setup|the option is not there at the start', '23.00|done|hits=0')) 'done before'
# A window that did not open, and the add-on that breaks, say nothing about the NPC.
ExpectSetup "no window 'gossip'" (Verdict ('0.00|ready|Gossip', "37.00|setup|no window 'gossip' of Archmage Malin", '37.00|done|hits=0')) 'the command did nothing'
ExpectSetup 'add-on broke' (Verdict ($good + '20.00|lua|Interface\\AddOns\\ClientE2E\\Windows.lua:12: attempt to index nil')) 'an error in the window part'

$test = '4.6'
$line = 'You have 525 XP. A spell costs 2 XP per required level, at least 10. Next: levels 10-19, 100 XP.'
$good = @('0.00|ready|Herotrain', '0.50|xp|now=525;max=2000;level=18') + (Talked 'Ilsa Corbin' 'trainer' 15 '' $line) + (Spell 16.5 'used' 'Battle Shout' 'Rank 1' 0 1) + (Spell 16.5 'used' 'Charge' 'Rank 1' 0 4) +
    (Spell 16.5 'used' 'Rend' 'Rank 1' 0 4) + (Spell 16.5 'available' 'Heroic Strike' 'Rank 2' 0 8) + (Met 'look' 17.1 20.1) + '20.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'level 10 or higher' (Verdict ($good + (Spell 16.5 'available' 'Rend' 'Rank 2' 0 10))) 'a spell of level 10'
ExpectFail 'own XP' (Verdict ($good -replace 'now=525', 'now=500')) 'the line has other XP'
ExpectFail 'own XP' (Verdict ($good -replace 'text=You have.*', 'text=Hello')) 'an ordinary greeting'
ExpectFail 'next tier' (Verdict ($good -replace 'levels 10-19, 100 XP', 'levels 10-19, 200 XP')) 'another price'
ExpectFail 'spells of a warrior' (Verdict (Without $good '*|entry|*')) 'an empty list'
ExpectSetup 'bought already' (Verdict ($good -replace 'levels 10-19, 100 XP', 'levels 20-29, 200 XP')) 'after 4.7'

$test = '4.7'
$good = @('0.00|ready|Herotrain', '0.50|xp|now=525;max=2000;level=18', '0.50|money|copper=0') + (Talked 'Ilsa Corbin' 'gossip' 15) + '16.50|entry|window=gossip;kind=trainer;name=Open training for levels 10-19 (100 XP)' + (Met 'offer' 17.1 17.2) +
    '18.00|window|name=popup;by=Ilsa Corbin;text=Open training for levels 10-19 (100 XP)?' + (Met 'question' 17.3 18.1) + (Hand 18.5 'StaticPopup1Button1') + '18.80|xp|now=425;max=2000;level=18' + '18.90|window|name=trainer;by=Ilsa Corbin;text=You have 425 XP.' +
    (Spell 18.9 'used' 'Charge' 'Rank 1' 0 4) + @(foreach ($level in 10, 12, 14, 16, 18) { Spell 18.9 'available' "Spell $level" 'Rank 2' 0 $level }) + (Met 'buy' 18.2 22.2) + '22.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'costs 100 XP' (Verdict ($good -replace 'now=425', 'now=325')) 'too dear'
ExpectFail 'costs 100 XP' (Verdict (Without $good '18.80*')) 'for nothing'
ExpectFail 'no copper' (Verdict ($good -replace '^0.50\|money\|copper=0', '0.50|money|copper=500' | ForEach-Object { $_ } | ForEach-Object { $_; if ($_ -like '18.80*') { '18.80|money|copper=0' } })) 'copper too'
ExpectFail 'level 10 to 18' (Verdict (Without $good '*|entry|*Spell 1*')) 'the list stays short'
ExpectFail 'level 20 or higher' (Verdict ($good + (Spell 18.9 'available' 'Slam' 'Rank 1' 0 30))) 'the list is too long'
ExpectFail 'asks before' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 17.25 }) + (Late 'question' 17.3 27.3) + '27.40|done|hits=0')) 'no question'
ExpectSetup 'bought already' (Verdict ('0.00|ready|Herotrain', '23.00|setup|the tier is not for sale: it was bought already', '23.00|done|hits=0')) 'done before'

$test = '4.8'
$good = @('0.00|ready|Herotrain', '0.50|xp|now=425;max=2000;level=18', '0.50|money|copper=0') + (Talked 'Ilsa Corbin' 'trainer' 15) + (Spell 16.5 'available' 'Battle Shout' 'Rank 2' 0 12) + (Spell 16.5 'used' 'Battle Shout' 'Rank 1' 0 1) + (Met 'offer' 17.1 17.2) +
    (Hand 17.5 'Battle Shout') + '17.80|xp|now=401;max=2000;level=18' + (Turns 17.9 'available' 'used' 'Battle Shout' 'Rank 2' 0 12) + (Met 'learn' 17.3 21.3) + '21.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'costs 24 XP' (Verdict ($good -replace 'now=401', 'now=415')) 'too cheap'
ExpectFail 'it is learned' (Verdict (Without $good '17.9|*')) 'nothing learned'
ExpectFail 'Train button' (Verdict ((Without $good '*|pressed|*') + (Hand 17.5 'Battle Shout' 'grey'))) 'a grey button'
ExpectSetup 'run 4.7 first' (Verdict ('0.00|ready|Herotrain', '23.00|setup|Battle Shout rank 2 cannot be learned: run 4.7 first', '23.00|done|hits=0')) 'without the tier'
$test = '4.8-relog'
$rows = @(foreach ($level in 10, 12, 14, 16, 18) { Spell 16.5 'available' "Spell $level" 'Rank 2' 0 $level })
$good = @('0.00|ready|Herotrain', '0.05|previous|character=Herotrain;learned=Battle Shout (Rank 2);xp=401', '0.50|xp|now=401;max=2000;level=18') + (Talked 'Ilsa Corbin' 'trainer' 15) + (Spell 16.5 'used' 'Battle Shout' 'Rank 2' 0 12) + $rows + (Met 'look' 17.1 20.1) + '20.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'XP is the same' (Verdict ($good -replace 'now=401', 'now=425')) 'the XP is back'
ExpectFail 'still learned' (Verdict ($good -replace 'kind=used;name=Battle', 'kind=available;name=Battle')) 'the spell is gone'
ExpectFail 'tier is still open' (Verdict (Without $good '*Spell 1*')) 'the tier is gone'
ExpectSetup 'run 4.8 first' (Verdict ($good -replace 'learned=Battle Shout \(Rank 2\)', 'learned=nil')) 'another run before'

$test = '4.9'
$good = @('0.00|ready|Heropoor', '0.50|xp|now=85;max=2000;level=18') + (Talked 'Ilsa Corbin' 'gossip' 15) + '18.00|window|name=popup;by=Ilsa Corbin;text=Open training for levels 10-19 (100 XP)?' + (Met 'question' 17.1 18.1) + (Hand 18.5 'StaticPopup1Button1') +
    '18.80|chat|Levels 10-19 cost 100 XP; you have 85.' + (Met 'buy' 18.2 22.2) + '22.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'chat says' (Verdict ($good -replace 'you have 85', 'you have 60')) 'another number than the bar'
ExpectFail 'chat says' (Verdict (Without $good '*|chat|*')) 'silence'
ExpectFail 'No XP' (Verdict ($good + '18.80|xp|now=0;max=2000;level=18')) 'it is paid all the same'
ExpectFail 'No list' (Verdict ($good + '18.90|window|name=trainer;by=Ilsa Corbin;text=You have 85 XP.')) 'the list opens'
ExpectSetup 'XP enough' (Verdict ($good -replace 'now=85', 'now=185')) 'too rich'
ExpectSetup 'not answered' (Verdict ((Without $good '*|pressed|*') + (Hand 18.5 'StaticPopup1Button1' 'not there'))) 'the question went away'

$test = '4.10'
$good = @('0.00|ready|Herocap', '0.50|money|copper=1000000') + (Talked 'Ilsa Corbin' 'gossip' 15) + (Met 'offer' 17.1 17.2) + (Met 'question' 17.3 18.1) + (Hand 18.5 'StaticPopup1Button1') + '18.80|money|copper=900000' + '18.90|window|name=trainer;by=Ilsa Corbin;text=Hello' +
    (Spell 18.9 'available' 'Battle Shout' 'Rank 2' 1000 12) + (Met 'buy' 18.2 22.2) + (Hand 23 'Battle Shout') + '23.30|money|copper=899000' + (Turns 23.4 'available' 'used' 'Battle Shout' 'Rank 2' 1000 12) + (Met 'learn' 22.3 26.3) + '26.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '10 gold' (Verdict ($good -replace 'copper=900000', 'copper=990000')) 'one gold'
ExpectFail 'what the list says' (Verdict (Without $good '23.30*')) 'the spell is free'
ExpectFail 'for copper' (Verdict ($good -replace 'cost=1000;', 'cost=0;')) 'no price in the list'
ExpectFail 'is learned' (Verdict (Without $good '23.4|*')) 'paid for nothing'

$test = '6.326'
$good = @('0.00|ready|Stranger', '0.50|money|copper=1000000', '0.50|bag|i23601=0') + (Talked 'Quartermaster Endarin' 'merchant' 15) + '17.00|chat|Talk: CMSG_LIST_INVENTORY to Quartermaster Endarin.' + (Met 'offer' 17.1 17.2) + (Hand 17.5 'Plans: Flamebane Bracers') +
    '17.80|error|You don''t have the required reputation for that item' + (Met 'buy' 17.3 22.3) + '22.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'reputation is too low' (Verdict (Without $good '*|error|*')) 'silence'
ExpectFail 'reputation is too low' (Verdict ($good -replace 'You don''t have the required reputation for that item', 'You don''t have enough money.')) 'another refusal'
ExpectFail 'money stays' (Verdict ($good + '17.80|money|copper=940000')) 'it is paid'
ExpectFail 'not in the bags' (Verdict ($good + '17.80|bag|i23601=1')) 'it is sold'
ExpectSetup 'nothing was asked' (Verdict ((Without $good '*|pressed|*') + (Hand 17.5 'Plans: Flamebane Bracers' 'not there'))) 'no such item'

$test = '6.359'
$all = 'Two-Handed Swords', 'Two-Handed Maces', 'One-Handed Axes', 'Two-Handed Axes', 'Daggers', 'Fist Weapons', 'Polearms', 'Staves', 'Bows', 'Crossbows', 'Guns', 'Thrown', 'Wands'
$learnt = 'One-Handed Swords', 'One-Handed Maces', 'Shield'
$good = @('0.00|ready|Novice', '0.50|money|copper=5000') + (Talked 'Woo Ping' 'trainer' 15) + @($all + $learnt | ForEach-Object { Spell 16.5 'available' $_ '' 950 }) + (Met 'list' 17.1 20.1) +
    (Hand 20.5 'One-Handed Swords') + '20.80|money|copper=4050' + (Turns 20.9 'available' 'used' 'One-Handed Swords' '' 950) + '20.90|skill1|name=Swords;rank=1;bonus=0;max=5' + (Met 'swords' 20.2 24.2) +
    (Hand 24.5 'One-Handed Maces') + '24.80|money|copper=3100' + (Turns 24.9 'available' 'used' 'One-Handed Maces' '' 950) + '24.90|skill2|name=Maces;rank=1;bonus=0;max=5' + (Met 'maces' 24.3 28.3) +
    (Hand 28.5 'Shield') + '28.80|money|copper=2150' + (Turns 28.9 'available' 'used' 'Shield' '' 950) + (Met 'shield' 28.4 32.4) + '32.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'All 15 kinds' (Verdict (Without $good '*name=Wands*')) 'a kind is missing'
ExpectFail 'Shield is learned' (Verdict (Without $good '28.9|*')) 'no shield'
ExpectFail 'Maces is among' (Verdict (Without $good '*|skill2|*')) 'learned without a skill'
ExpectFail 'costs 10 silver' (Verdict ($good -replace 'cost=950', 'cost=9500')) 'the price of 2.4.3 for polearms'
ExpectFail 'prices are paid' (Verdict (Without $good '28.80*')) 'the shield is free'
ExpectSetup 'learned them already' (Verdict ($good -replace '^16.5\|entry\|window=trainer;kind=available;name=Shield', '16.5|entry|window=trainer;kind=used;name=Shield')) 'done before'

$test = '6.369'
$good = @('0.00|ready|Shieldmage', '0.50|money|copper=50000', '0.50|off|item=none', '0.50|known|names=') + (Talked 'Jennea Cannon' 'trainer' 15) + (Spell 16.5 'available' 'War Caster' '' 9500 40) + (Met 'list' 17.1 20.1) +
    (Hand 20.5 'War Caster') + '20.80|money|copper=40500' + (Turns 20.9 'available' 'used' 'War Caster' '' 9500 40) + '21.00|known|names=War Caster' + (Met 'learn' 20.2 24.2) + '24.60|off|item=2362' + (Met 'shield' 24.3 28.3) +
    '29.00|cast|succeeded;spell=Frost Armor' + (Met 'cast' 28.4 29.1) + '29.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'works with the shield' (Verdict ((Without $good '29*') + (Late 'cast' 28.4 40.4) + '29.00|error|You cannot cast with a shield before you learn War Caster.' + '40.50|done|hits=0')) 'still refused'
ExpectFail 'can be learned' (Verdict (Without $good '*|entry|*War Caster*')) 'not in the list'
ExpectFail 'level 40' (Verdict ($good -replace 'level=40', 'level=1')) 'for everybody'
ExpectFail 'costs 1 gold' (Verdict (Without $good '20.80*')) 'for nothing'
ExpectFail 'in the spellbook' (Verdict (Without $good '21.00*')) 'not in the book'
ExpectSetup 'knows War Caster already' (Verdict ($good -replace '^16.5\|entry\|window=trainer;kind=available', '16.5|entry|window=trainer;kind=used')) 'done before'
ExpectSetup 'shield is not worn' (Verdict (Without $good '*item=2362*')) 'no shield'

$test = '6.389'
$recipes = @("Elixir of Lion's Strength", 'Minor Healing Potion', 'Elixir of Minor Defense' | ForEach-Object { "21.00|entry|window=trade;kind=optimal;name=$_" })
$good = @('0.00|ready|Brewnovice', '0.50|money|copper=10000') + (Talked 'Lilyssia Nightbreeze' 'trainer' 15) + (Spell 16.5 'available' 'Alchemy' 'Apprentice' 9 5) + (Met 'offer' 17.1 17.2) + (Hand 17.5 'Alchemy') + '17.80|money|copper=9991' +
    '17.90|skill|name=Alchemy;rank=1;bonus=0;max=75' + (Met 'learn' 17.3 18) + '21.00|window|name=trade;by=none;text=Alchemy' + $recipes + (Met 'open' 18.1 21.1) + (Met 'look' 21.2 23.2) + '23.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '1 of 75' (Verdict ($good -replace 'max=75', 'max=0')) 'a skill without an end'
ExpectFail '1 of 75' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 17.25 }) + (Hand 17.5 'Alchemy' 'grey') + (Late 'learn' 17.3 29.3) + '29.40|done|hits=0')) 'a grey button'
ExpectFail 'Minor Healing Potion is known' (Verdict (Without $good '*Minor Healing*')) 'a recipe is missing'
ExpectFail 'paid' (Verdict (Without $good '17.80*')) 'for nothing'
$test = '6.389-relog'
$good = @('0.00|ready|Brewnovice', '0.05|previous|character=Brewnovice;learned=Alchemy (Apprentice);xp=nil', '0.50|skill|name=Alchemy;rank=1;bonus=0;max=75', '21.00|window|name=trade;by=none;text=Alchemy') + $recipes + (Met 'open' 0.1 21.1) + (Met 'look' 21.2 23.2) + '23.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'still at 1 of 75' (Verdict (@($good | Where-Object { $_ -notlike '*|skill|*' -and [double] ($_ -split '\|')[0] -lt 0.1 }) + (Late 'open' 0.1 20.1) + '20.20|done|hits=0')) 'all is gone'
ExpectFail "Lion's Strength is still known" (Verdict (Without $good '*Lion*')) 'a recipe is gone'
ExpectSetup 'run 6.389 first' (Verdict ($good -replace 'character=Brewnovice', 'character=Clothgiver')) 'another login in between'

$test = '6.392'
$wool = 'window=gossip;kind=active;name=[9] A Donation of Wool'; $rune = 'window=gossip;kind=active;name=[9] Additional Runecloth'
function Handed([string] $name, [double] $at, [string] $bag) { @(Met "$name-items" $at ($at + 1)) + @(Met "$name-reward" ($at + 1.1) ($at + 2)) + "$($at + 2.5)|bag|$bag" + @(Met "$name-done" ($at + 2.1) ($at + 3)) }
$good = @('0.00|ready|Clothgiver', '0.50|bag|i2592=60;i14047=40') + (Talked 'Clavicus Knavingham' 'gossip' 15) + "16.50|entry|$wool" + "16.50|entry|$rune" + (Met 'offer' 17.1 17.2) + '18.00|windowgone|name=gossip' + (Handed 'wool' 17.3 'i2592=0;i14047=40') +
    (Talked 'Clavicus Knavingham' 'gossip' 21 2) + "22.50|entry|$rune" + (Met 'after' 23.1 25.1) + '25.50|windowgone|name=gossip' + (Handed 'first' 25.2 'i2592=0;i14047=20') + (Talked 'Clavicus Knavingham' 'gossip' 29 3) + "30.50|entry|$rune" + '31.50|windowgone|name=gossip' +
    (Handed 'second' 31.1 'i2592=0;i14047=0') + (Talked 'Clavicus Knavingham' 'gossip' 35 4) + "36.50|entry|$rune" + (Met 'look' 37.1 39.1) + '39.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '\[9\]', '[60]')) 'another level of the quest'
ExpectFail 'wool is gone from the list' (Verdict ($good + "22.50|entry|$wool")) 'the wool can be handed in again'
ExpectFail 'wool is gone from the list' (Verdict (($good + "22.50|entry|$wool") -replace '\[9\]', '[60]')) 'the wool can be handed in again, with another level'
ExpectFail '60 Wool Cloth' (Verdict ($good -replace 'i2592=0', 'i2592=60')) 'the wool stays'
ExpectFail 'other 20' (Verdict ($good -replace 'i14047=0', 'i14047=20')) 'the second time takes nothing'
ExpectFail 'first time takes 20' (Verdict ($good -replace 'i2592=0;i14047=20', 'i2592=0;i14047=0')) 'the first time takes all'
ExpectFail 'still in the list' (Verdict (Without $good '36.50*')) 'only once'
ExpectFail 'Every window' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 18.35 }) + (Late 'wool-reward' 18.4 28.4) + '28.50|done|hits=0')) 'no reward'
ExpectSetup 'the bags hold' (Verdict ($good -replace 'i2592=60', 'i2592=20')) 'too little wool'

$test = '6.445'
$two = '0.50|skill2|name=Blacksmithing;rank=40;bonus=0;max=75', '0.50|skill3|name=Leatherworking;rank=40;bonus=0;max=75'
$good = @('0.00|ready|Threetrades') + $two + (Talked 'Lilyssia Nightbreeze' 'trainer' 15) + (Spell 16.5 'available' 'Alchemy' 'Apprentice' 9 5) + (Met 'list' 17.1 20.1) + (Hand 20.5 'Alchemy') + '20.80|skill1|name=Alchemy;rank=1;bonus=0;max=75' + (Met 'learn' 20.2 25.2) + '25.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'not grey' (Verdict ((Without (Without $good '*|pressed|*') '*skill1*') + (Hand 20.5 'Alchemy' 'grey'))) 'a grey button'
ExpectFail 'does not ask' (Verdict ((Without $good '*skill1*') + '20.60|window|name=popup;by=none;text=You can only learn two professions')) 'a question'
# Run 20261228-214740: the runner logs out in the street after the test, and the client counts the seconds down.
Expect 'PASS' (Verdict ($good + '33.29|window|name=popup;by=Lilyssia Nightbreeze;text=20 Seconds until logout')) 'the logout after the test'
ExpectFail 'Alchemy is among' (Verdict (Without $good '*skill1*')) 'nothing learned'
ExpectSetup 'learned already' (Verdict ($good -replace 'kind=available', 'kind=used')) 'done before'
ExpectSetup 'two professions' (Verdict (Without $good '*skill3*')) 'only one at the start'

$test = '6.446'
$good = @('0.00|ready|Smithling', '0.50|skill|name=Blacksmithing;rank=230;bonus=0;max=300', '0.50|money|copper=50000') + (Talked 'Grumnus Steelshaper' 'trainer' 15) + (Spell 16.5 'available' 'Truesilver Gauntlets' '' 9500 0) + (Spell 16.5 'unavailable' 'Truesilver Breastplate' '' 9500 0) +
    (Met 'list' 17.1 20.1) + (Hand 20.5 'Truesilver Gauntlets') + '20.80|money|copper=40500' + (Turns 20.9 'available' 'used' 'Truesilver Gauntlets' '' 9500) + (Met 'learn' 20.2 25.2) + '25.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'not grey' (Verdict ((Without (Without (Without $good '*|pressed|*') '20.80*') '20.9*') + (Hand 20.5 'Truesilver Gauntlets' 'grey'))) 'a grey button'
ExpectFail 'costs what' (Verdict (Without $good '20.80*')) 'for nothing'
ExpectFail 'too hard' (Verdict ($good -replace 'kind=unavailable', 'kind=available')) 'the skill does not count'
ExpectSetup 'learned already' (Verdict ($good -replace 'kind=available', 'kind=used')) 'done before'
ExpectSetup 'begin at 230' (Verdict ($good -replace 'rank=230', 'rank=1')) 'another smith'

$test = '6.475'
$asked = { param($name, $at, $says) @(Met $name $at ($at + 1)) + "$($at + 0.9)|chat|$says" + @(Met "$name-after" ($at + 1.1) ($at + 3)) }
$good = @('0.00|ready|Shunned', '0.10|combat|on=0') + (Met 'grazlix' 12 13) + (& $asked 'far' 13.1 'No talk: too far away (8.8 yards).') + (Met 'drohn' 16.2 17) +
    '22.00|combat|on=1' + '25.00|death|Brewmaster Drohn' + (Met 'kill' 20.2 25.1) + (& $asked 'dead' 25.2 'No talk: it is dead.') + (Met 'walk' 28.3 40) +
    '41.00|window|name=merchant;by=Grazlix;text=Grazlix' + (Met 'near' 40.1 41.1) + (Met 'end' 41.2 42.2) + '42.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'eight yards' (Verdict ($good + '15.00|window|name=merchant;by=Grazlix;text=Grazlix')) 'the shop from afar'
ExpectFail 'dead NPC' (Verdict ($good + '27.00|window|name=quest;by=Brewmaster Drohn;text=x')) 'and so has a corpse'
ExpectFail 'shop does open' (Verdict ((Without (Without $good '41.00*') '*|near') + (Late 'near' 40.1 55.1))) 'nothing opens any more'
Expect 'INCONCLUSIVE' (Verdict ((Without (Without $good '*|far') '*too far*') + (Late 'far' 13.1 25.1))) 'the chat said nothing'

$test = '6.456'
$names = 'Ironforge, Dun Morogh', 'Sentinel Hill, Westfall', 'Lakeshire, Redridge', 'Darkshire, Duskwood', 'Menethil Harbor, Wetlands', 'Thelsamar, Loch Modan', 'Southshore, Hillsbrad', 'Refuge Pointe, Arathi', 'Aerie Peak, The Hinterlands', 'Nethergarde Keep, Blasted Lands',
    'Chillwind Camp, Western Plaguelands', 'Thorium Point, Searing Gorge', "Morgan's Vigil, Burning Steppes", 'Booty Bay, Stranglethorn'
$good = @('0.00|ready|Fledgling', '0.50|money|copper=100000', '0.50|control|on=1', '0.50|inside|on=0;zone=Stormwind City') + (Talked 'Dungar Longdrink' 'taxi' 15) + '16.50|entry|window=taxi;kind=current;name=Stormwind, Elwynn;cost=0' +
    @($names | ForEach-Object { "16.50|entry|window=taxi;kind=reachable;name=$_;cost=50" }) + "16.50|entry|window=taxi;kind=reachable;name=Light's Hope Chapel, Eastern Plaguelands;cost=1100" + (Met 'map' 17.1 20.1) + (Hand 20.5 "Light's Hope Chapel") +
    '20.80|money|copper=98900' + '20.90|control|on=0' + '20.90|windowgone|name=taxi' + (Met 'off' 20.2 21) + '300.00|control|on=1' + '299.00|inside|on=0;zone=Eastern Plaguelands' + (Met 'flight' 21.1 300) + (Met 'look' 300.1 303.1) + '303.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'All 16' (Verdict (Without $good '*Booty Bay*')) 'a point is missing'
ExpectFail 'No point of the Horde' (Verdict ($good + '16.50|entry|window=taxi;kind=reachable;name=Kargath, Badlands;cost=50')) 'a point of the Horde'
ExpectFail 'No point of the Horde' (Verdict ($good + '16.50|entry|window=taxi;kind=reachable;name=;cost=50')) 'a point without a name'
ExpectFail 'takes off' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 20.7 }) + (Late 'off' 20.2 35.2) + '35.30|done|hits=0')) 'it stays on the ground'
ExpectFail 'lands in the Eastern' (Verdict (Without $good '299.00*')) 'another place'
ExpectFail 'price is the one' (Verdict ($good -replace 'copper=98900', 'copper=98000')) 'another price'

$test = '6.458'
$good = @('0.00|ready|Defector') + (Met 'npc' 0.1 15) + '15.50|chat|Talk: CMSG_GOSSIP_HELLO to Doras.' + '15.60|chat|Doras only flies for the Horde.' + (Met 'talk' 15.1 21.1) + '21.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'only flies for the Horde' (Verdict (Without $good '15.60*')) 'silence'
ExpectFail 'No map' (Verdict ($good + '15.70|window|name=taxi;by=Doras;text=Doras')) 'a map all the same'
ExpectSetup 'No talk: too far away' (Verdict ((Without $good '*|chat|*') + '15.50|chat|No talk: too far away (7.3 yards).')) 'too far away'

$test = '6.459'
$good = @('0.00|ready|Goblinfare', '0.50|money|copper=100000', '0.50|control|on=1', '0.50|inside|on=0;zone=Netherstorm') + (Talked 'Krexcil' 'taxi' 15) + '16.50|entry|window=taxi;kind=current;name=Area 52, Netherstorm;cost=0' + '16.50|entry|window=taxi;kind=reachable;name=Shattrath, Terokkar Forest;cost=1200' +
    (Met 'map' 17.1 20.1) + (Hand 20.5 'Shattrath') + '20.80|money|copper=98800' + '20.90|control|on=0' + (Met 'off' 20.2 21) + '200.00|control|on=1' + '199.00|inside|on=0;zone=Shattrath City' + (Met 'flight' 21.1 200) + (Met 'look' 200.1 203.1) + '203.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'stands at Area 52' (Verdict ($good -replace 'kind=current;name=Area 52, Netherstorm', 'kind=current;name=Quest - Netherstorm - Manaforge Ultris (Start)')) 'the start of a quest flight'
ExpectFail 'can be reached' (Verdict ($good -replace 'kind=reachable;name=Shattrath', 'kind=distant;name=Shattrath')) 'no way there'
ExpectFail 'takes off' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 20.7 }) + (Late 'off' 20.2 35.2) + '35.30|done|hits=0')) 'it stays on the ground'
ExpectFail 'lands in Shattrath' (Verdict ((Without $good '20[03]*') + (Late 'flight' 21.1 381.1) + (Met 'look' 381.2 384.2) + '384.30|done|hits=0')) 'it never lands'

$test = '6.464'
$welcome = 'Welcome, Haircut! My knife is sharp and my hand is steady. Mostly.'
$good = @('0.00|ready|Haircut') + (Talked 'Shav Cutiss' 'gossip' 15 '' $welcome) + @('A trim, please.', 'What would suit me?', 'Not today.' | ForEach-Object { "16.50|entry|window=gossip;kind=gossip;name=$_" }) + "16.50|entry|window=gossip;kind=available;name=[5] The Barber's Riddle" +
    (Met 'welcome' 17.1 19.1) + '19.50|window|name=gossip;by=Shav Cutiss;text=You are young, Haircut. Let it grow until something with claws grabs it.' + (Met 'advice' 19.2 19.6) + "20.50|window|name=gossip;by=Shav Cutiss;text=$welcome" + (Met 'back' 19.7 20.6) +
    '21.00|windowgone|name=gossip' + '21.10|said|by=Shav Cutiss;text=There. You look splendid, Haircut.' + (Met 'trim' 20.7 24.7) + '24.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '\[5\]', '[7]')) 'another level of the quest'
ExpectFail 'name of the player' (Verdict ($good -replace 'Welcome, Haircut!', 'Welcome, $N!')) 'no name'
ExpectFail 'three choices' (Verdict (Without $good '*Not today*')) 'two choices'
ExpectFail 'window closes' (Verdict (Without $good '*|windowgone|*')) 'the window stays'
ExpectFail 'says how it looks' (Verdict (Without $good '*|said|*')) 'he says nothing'
ExpectFail 'young character' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 19.15 }) + (Late 'advice' 19.2 29.2) + '29.30|done|hits=0')) 'no answer'

$test = '6.465'
$ask = 'window|name=gossip;by=Shav Cutiss;text=What has many teeth, and never bites?'
$good = @('0.00|ready|Haircut', '0.50|money|copper=0') + (Talked 'Shav Cutiss' 'gossip' 15) + (Met 'quest' 17.1 18) + "18.50|$ask" + (Met 'riddle' 18.1 19) + '19.50|window|name=gossip;by=Shav Cutiss;text=No, no. That one bites. Try again when you have thought about it.' + (Met 'wrong' 19.1 20) +
    '20.50|entry|window=gossip;kind=gossip;name=About your riddle...' + (Met 'again' 20.1 21) + "21.50|$ask" + (Met 'riddle2' 21.1 22) + '22.50|said|by=Shav Cutiss;text=A comb! You have a head on those shoulders, Haircut.' + (Met 'right' 22.1 26.1) + (Talked 'Shav Cutiss' 'gossip' 26.2 2) +
    "29.50|window|name=reward;by=Shav Cutiss;text=The Barber's Riddle: A comb. So simple, and so few who find it. Here, you earned this." + (Met 'reward' 28.3 29.6) + '30.00|money|copper=500' + (Met 'paid' 29.7 33.7) + '33.80|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'asks his riddle' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 18.05 }) + (Late 'riddle' 18.1 28.1) + '28.20|done|hits=0')) 'no riddle'
ExpectFail 'saw is wrong' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 19.05 }) + (Late 'wrong' 19.1 29.1) + '29.20|done|hits=0')) 'no answer to the saw'
ExpectFail 'still open' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 20.05 }) + (Late 'again' 20.1 35.1) + '35.20|done|hits=0')) 'the quest is gone'
ExpectFail 'comb is right' (Verdict (Without $good '*|said|*')) 'silence after the comb'
ExpectFail 'with his thanks' (Verdict ($good -replace "Riddle: A comb.*", 'Riddle: ')) 'a reward without words'
ExpectFail '5 silver' (Verdict (Without $good '30.00*')) 'no money'

$test = '6.466'
$good = @('0.00|ready|Unschooled', '0.50|known|names=Seal of Righteousness') + (Talked 'Lord Grayson Shadowbreaker' 'trainer' 15) + (Spell 16.5 'available' 'Judgement' '' 95 4) + (Spell 16.5 'unavailable' 'Seal of Righteousness' 'Rank 2' 285 10) + (Spell 16.5 'unavailable' 'Seal of Righteousness' 'Rank 3' 3325 18) + (Met 'list' 17.1 20.1) +
    (Hand 20.5 'Judgement') + (Turns 20.9 'available' 'used' 'Judgement' '' 95 4) + (Turns 20.9 'unavailable' 'available' 'Seal of Righteousness' 'Rank 2' 285 10) + '21.00|known|names=Seal of Righteousness/Judgement' + (Met 'judgement' 20.2 24.2) +
    '25.00|cast|succeeded;spell=Seal of Righteousness' + (Met 'seal' 24.3 25.1) + (Hand 25.5 'Seal of Righteousness') + (Turns 25.9 'available' 'used' 'Seal of Righteousness' 'Rank 2' 285 10) + (Turns 25.9 'unavailable' 'available' 'Seal of Righteousness' 'Rank 3' 3325 18) + (Met 'rank2' 25.2 29.2) +
    (Hand 29.5 'Seal of Righteousness') + (Turns 29.9 'available' 'used' 'Seal of Righteousness' 'Rank 3' 3325 18) + (Met 'rank3' 29.3 33.3) + '33.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Judgement can be learned' (Verdict ($good -replace '^(16.5\|entry\|window=trainer;kind=)available', '$1unavailable')) 'Judgement is red'
ExpectFail 'red before' (Verdict ($good -replace '^(16.5\|entry\|window=trainer;kind=)unavailable;name=Seal of Righteousness;rank=Rank 2', '$1available;name=Seal of Righteousness;rank=Rank 2')) 'green at once'
ExpectFail 'one Seal' (Verdict ($good -replace 'names=Seal of Righteousness/Judgement', 'names=Seal of Righteousness/Seal of Righteousness/Judgement')) 'twice in the book'
ExpectFail 'one Seal' (Verdict ($good -replace 'names=Seal of Righteousness/Judgement', 'names=Judgement')) 'gone from the book'
ExpectFail 'button on the bar' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 24.25 }) + (Late 'seal' 24.3 34.3) + '34.40|done|hits=0')) 'a dead button'
ExpectFail 'level 18 is green' (Verdict (Without $good '25.9*Rank 3*')) 'the next one stays red'
ExpectFail 'level 18 is learned' (Verdict (Without $good '29.9*')) 'not learned'
ExpectSetup 'learned already' (Verdict ($good -replace '^(16.5\|entry\|window=trainer;kind=)available', '$1used')) 'done before'
$test = '6.466-relog'
$good = @('0.00|ready|Unschooled', '0.05|previous|character=Unschooled;learned=Seal of Righteousness (Rank 3);xp=nil') + (Talked 'Lord Grayson Shadowbreaker' 'trainer' 15) + (Spell 16.5 'used' 'Judgement' '' 95 4) + (Spell 16.5 'used' 'Seal of Righteousness' 'Rank 2' 285 10) + (Spell 16.5 'used' 'Seal of Righteousness' 'Rank 3' 3325 18) +
    (Met 'look' 17.1 20.1) + '20.50|cast|succeeded;spell=Seal of Righteousness' + (Met 'seal' 20.2 20.6) + '20.70|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Rank 3 is still learned' (Verdict ($good -replace 'kind=used;name=Seal of Righteousness;rank=Rank 3', 'kind=available;name=Seal of Righteousness;rank=Rank 3')) 'the last one is gone'
ExpectFail 'button on the bar' (Verdict ((Without $good '20.[567]*') + (Late 'seal' 20.2 30.2) + '30.30|done|hits=0')) 'a dead button'
ExpectSetup 'run 6.466 first' (Verdict ($good -replace 'Rank 3\);xp', 'Rank 2);xp')) 'the run before stopped halfway'

$test = '6.467'
$good = @('0.00|ready|Pitworker', '0.50|skill|name=Mining;rank=60;bonus=0;max=75') + (Talked 'Gelman Stonehand' 'trainer' 15) + (Spell 16.5 'available' 'Journeyman Miner' '' 475) + (Met 'list' 17.1 20.1) + (Hand 20.5 'Journeyman Miner') + '20.80|skill|name=Mining;rank=60;bonus=0;max=150' +
    (Turns 20.9 'available' 'used' 'Journeyman Miner' '' 475) + (Met 'learn' 20.2 25.2) + '25.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '60 of 150' (Verdict ($good -replace 'rank=60;bonus=0;max=150', 'rank=1;bonus=0;max=150')) 'the skill begins again'
ExpectFail '60 of 150' (Verdict (Without $good '20.80*')) 'nothing learned'
ExpectFail 'grey in the window' (Verdict (Without $good '20.9*')) 'still green'
ExpectSetup 'does not begin at 60 of 75' (Verdict ($good -replace 'max=75', 'max=150')) 'done before'
$test = '6.467-relog'
$good = @('0.00|ready|Pitworker', '0.05|previous|character=Pitworker;learned=Journeyman Miner;xp=nil', '0.50|skill|name=Mining;rank=60;bonus=0;max=150') + (Met 'look' 0.1 8.1) + '8.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'still at 60 of 150' (Verdict ($good -replace 'max=150', 'max=75')) 'an apprentice again'
ExpectSetup 'run 6.467 first' (Verdict ($good -replace 'learned=Journeyman Miner', 'learned=nil')) 'another run before'

# --- round twenty-eight
function Healed([double] $at, [string] $by, [string] $to, [int] $amount = 200) { "$at|log|SPELL_HEAL;spell=Flash Heal;by=$by;to=$to;amount=$amount;crit=0" }

$test = '6.476'
$good = @('0.00|ready|Cornered') + (Met 'summon' 0.1 13) + (Met 'wall' 13.1 14) + (Healed 17 'Cornered' 'Nurse' 60) + (Met 'wall heal' 14.1 17.1) + (Met 'dismiss' 17.2 19) + (Met 'summon2' 19.1 25) + (Met 'open' 25.1 28.1) + (Healed 31 'Cornered' 'Nurse' 60) + (Met 'open heal' 28.2 31.1) + '31.20|done|hits=0'
$beside = 'company step=5 speed=7.00 mount=0 who=Nurse=1.0/0/0'
Expect 'PASS' (Verdict $good 20 $beside) 'good record'
$behind = @($good | Where-Object { [double] ($_ -split '\|')[0] -lt 14.05 }) + (Late 'wall heal' 14.1 28.1) + '28.20|done|hits=0'
ExpectFail 'against the wall' (Verdict ($behind + '15.00|error|Target not in line of sight') 20 '') 'she is inside'
Expect 'INCONCLUSIVE' (Verdict ($behind + '15.00|error|Not enough mana') 20 '') 'another refusal'
ExpectFail 'not on the same spot' (Verdict $good 20 'company step=5 speed=7.00 mount=0 who=Nurse=0.0/0/0') 'on top of the character'
Expect 'INCONCLUSIVE' (Verdict $good 20 '') 'the world did not tell her place'

$test = '6.477'
$good = @('0.00|ready|Wounded', '0.50|sheet|health=599') + (Met 'nurse' 0.1 13) + (Met 'medica' 13.1 16) + (Met 'idle' 16.1 19.1) + (Met 'light' 19.2 23) + (Healed 25 'Nurse' 'Wounded') + (Met 'one' 23.1 31.1) + (Met 'idle2' 31.2 34.2) + (Met 'heavy' 34.3 46) +
    (Healed 48 'Nurse' 'Wounded') + (Healed 48.1 'Medica' 'Wounded') + (Met 'both' 46.1 54.1) + '54.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($good -replace '^25\|log\|SPELL_HEAL;spell=Flash Heal;by=Nurse', '25|log|SPELL_HEAL;spell=Flash Heal;by=Medica')) 'the other one heals'
ExpectFail 'One of the two' (Verdict ($good + (Healed 25.1 'Medica' 'Wounded'))) 'both heal the light wound'
ExpectFail 'One of the two' (Verdict (Without $good '25|*')) 'nobody heals the light wound'
ExpectFail 'Both heal' (Verdict (Without $good '48.1|*')) 'one heals the heavy wound'
ExpectSetup 'before the wound' (Verdict ($good + (Healed 21 'Medica' 'Wounded'))) 'the role dps did not hold'
ExpectSetup 'while the heavy' (Verdict ($good + (Healed 40 'Medica' 'Wounded'))) 'nor the second time'
ExpectSetup 'only 354 health' (Verdict ($good -replace 'health=599', 'health=354')) 'another level'

$test = '6.479'
$turn = { param([string[]] $names) $at = 21; foreach ($name in $names) { Healed $at $name 'Wounded'; $at += 5 } }
$begin = @('0.00|ready|Wounded', '0.50|sheet|health=599', '0.50|own|health=599') + (Met 'nurse' 0.1 13) + (Met 'medica' 13.1 16) + (Met 'roles' 16.1 19.1)
$end = (Met 'work' 19.2 64.2) + '64.30|done|hits=0'
Expect 'PASS' (Verdict ($begin + (& $turn 'Nurse', 'Medica', 'Nurse', 'Medica', 'Nurse', 'Medica', 'Nurse') + $end)) 'good record'
Expect 'PASS' (Verdict ($begin + (& $turn 'Nurse', 'Medica', 'Medica', 'Nurse', 'Nurse', 'Medica') + $end)) 'twice the same one, and even'
ExpectFail 'half of the heals' (Verdict ($begin + (& $turn 'Nurse', 'Nurse', 'Medica', 'Nurse', 'Nurse', 'Medica', 'Nurse') + $end)) 'Nurse does the most'
ExpectFail 'take turns' (Verdict ($begin + (& $turn 'Nurse', 'Nurse', 'Nurse', 'Medica', 'Medica', 'Medica') + $end)) 'first one until her mana is gone, then the other'
ExpectFail 'often enough' (Verdict ($begin + $end)) 'nobody heals'
Expect 'INCONCLUSIVE' (Verdict ($begin + (& $turn 'Nurse', 'Medica', 'Nurse') + $end)) 'too few heals to compare'
ExpectSetup 'died' (Verdict ($begin + (& $turn 'Nurse', 'Medica', 'Nurse') + '40.00|own|health=0' + $end)) 'dead by its own Life Tap'

$test = '6.487'
# The mana from a moment on, every two seconds so much more.
$flow = { param($from, $times, $start, $more) for ($i = 0; $i -lt $times; $i++) { "$($from + 2 * $i).00|rage|now=$($start + $more * ($i + 1))" } }
$drink = { param($calm = 30, $inspired = 45, $fighting = 45)
    @('0.00|ready|Wellspring', '0.10|rage|now=6000', '0.10|combat|on=0') + '13.00|log|SPELL_HEAL;spell=Flash Heal;by=Wellspring;to=Wellspring;amount=0;crit=0' + '13.00|rage|now=3000' + (Met 'spend' 0.1 13) +
    (& $flow 18 9 3000 $calm) + (Met 'rest' 13.1 21.1) + (Met 'plain' 21.2 33.2) + '35.10|rage|now=2600' + '35.20|debuffs|names=' + (Met 'spirit' 33.3 35.3) +
    (& $flow 41 8 2600 $inspired) + (Met 'rest2' 35.4 43.4) + (Met 'inspired' 43.5 55.5) + '58.00|combat|on=1' + "58.00|log|SWING_DAMAGE;spell=Attack;by=Wellspring;to=Theramore Combat Dummy;amount=5;crit=0" + (Met 'blow' 55.6 58) +
    (& $flow 59 6 4000 $fighting) + (Met 'fight' 58.1 70.1) + '70.20|done|hits=0' }
Expect 'PASS' (Verdict (& $drink)) 'good record'
Expect 'PASS' (Verdict (& $drink 30 45 44)) 'a point less by rounding'
ExpectFail 'every two seconds' (Verdict (& $drink 0 45 45)) 'no mana comes back'
ExpectFail 'With Divine Spirit' (Verdict (& $drink 30 30 30)) 'the buff does nothing (D-88)'
ExpectFail 'With Divine Spirit' (Verdict (& $drink 30 0 0)) 'nothing comes any more'
ExpectFail 'In a fight' (Verdict (& $drink 30 45 0)) 'a fight stops the mana'
ExpectFail 'In a fight' (Verdict (& $drink 30 45 20)) 'a fight slows the mana'
Expect 'INCONCLUSIVE' (Verdict ((& $drink) + '62.00|combat|on=0')) 'the fight was over'
ExpectSetup 'less than five seconds' (Verdict ((& $drink) + '18.00|log|SPELL_HEAL;spell=Flash Heal;by=Wellspring;to=Wellspring;amount=0;crit=0')) 'a late heal'
ExpectSetup 'spend 3000' (Verdict @('0.00|ready|Wellspring', '45.00|setup|the priest did not spend 3000 mana', '45.00|done|hits=0')) 'no heal at all'

$test = '6.488'
$mend = { param([double[]] $at, $rage = 10, $amount = 250)
    $health = 7000; $now = 52
    foreach ($moment in $at) { $health += $amount; $now -= $rage; "$moment|rage|now=$now"; "$moment|own|health=$health"; "$moment|log|SPELL_HEAL;spell=Frenzied Regeneration;by=Shifter;to=Shifter;amount=$amount;crit=0" } }
$bear = @('0.00|ready|Shifter', '0.10|own|health=7000', '0.10|rage|now=0', '0.10|powertype|kind=0') + (Met 'no form' 0.1 13) + (Met 'off' 13.1 18.1) + (Met 'wound' 18.2 20) + '22.00|powertype|kind=1' + (Met 'bear' 20.1 22) +
    '24.00|combat|on=1' + '24.00|log|SWING_DAMAGE;spell=Attack;by=Shifter;to=Theramore Combat Dummy;amount=100;crit=0' + (Met 'blow' 22.1 24) + '60.00|rage|now=52' + (Met 'fifty' 24.1 60)
$end = (Met 'frenzy' 60.1 61) + (Met 'ten' 61.1 72.1) + '72.20|done|hits=0'
$ticks = 62, 63, 64, 65, 66
$good = $bear + (& $mend $ticks) + $end
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($bear + (& $mend $ticks[0..3]) + '65.40|rage|now=24' + '66.00|rage|now=14' + '66.00|log|SPELL_HEAL;spell=Frenzied Regeneration;by=Shifter;to=Shifter;amount=250;crit=0' + $end)) 'a blow brings rage meanwhile'
ExpectFail 'does not come by itself' (Verdict ($good + '40.00|own|health=7300')) 'health comes back in the fight'
ExpectFail 'can be used' (Verdict ($bear + (Late 'frenzy' 60.1 70.1) + '70.20|done|hits=0')) 'the spell does not work'
ExpectFail 'heals every second' (Verdict ($bear + $end)) 'an icon and nothing else (D-89)'
ExpectFail 'heals every second' (Verdict ($bear + (& $mend 62, 65, 68, 71) + $end)) 'every three seconds'
ExpectFail 'health of the druid rises' (Verdict (Without $good '6?|own|*')) 'the log says so and the bar does not'
ExpectFail 'at most 10 rage' (Verdict ($bear + (& $mend 62, 63, 64, 65 13) + $end)) '13 rage at once'
ExpectFail 'at most 10 rage' (Verdict (Without $good '6?|rage|*')) 'no rage goes: health for nothing'
ExpectSetup 'no wound' (Verdict @('0.00|ready|Shifter', '35.00|setup|the armor made no wound of 800 health', '35.00|done|hits=0')) 'the armor stays on'

$test = '6.273'
$pet = { param($at, $name) "$at|pet|name=$name;health=$(if ($name -eq 'none') { 0 } else { 100 });max=200"; "$at|petbar|level=5;names=$(if ($name -ne 'none') { 'Attack/Growl' })" }
$good = @('0.00|ready|Wolftamer', '0.50|money|copper=100000') + (& $pet 0.5 'none') + (Met 'select' 0.1 13) + (& $pet 34 'Wolf') + (Met 'tame' 13.1 34.1) + (Met 'walk' 34.2 45) + '46.00|window|name=stable;by=Erma;text=0 places' + '46.00|entry|window=stable;kind=with me;name=Wolf;level=5' + (Met 'talk' 45.1 46.1) +
    (Hand 46.5 'PetStablePurchaseButton') + '47.00|window|name=stable;by=Erma;text=1 places' + '47.00|money|copper=99500' + (Met 'buy' 46.2 47.1) + (Met 'bought' 47.2 49.2) + (Hand 49.5 'stable') + (& $pet 50 'none') +
    '50.10|entrygone|window=stable;kind=with me;name=Wolf;level=5' + '50.10|entry|window=stable;kind=place 1;name=Wolf;level=5' + (Met 'in' 49.3 50.2) + (Met 'inside' 50.3 53.3) + (Hand 53.5 'place 1') + (& $pet 54 'Wolf') + (Met 'out' 53.4 54.1) + (Met 'outside' 54.2 57.2) +
    (Hand 57.5 'stable') + (& $pet 58 'none') + (Met 'again' 57.3 58.1) + (Met 'end' 58.2 60.2) + '60.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'shows her stable' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 45.05 }) + (Late 'talk' 45.1 60.1) + '60.20|done|hits=0')) 'no window'
ExpectFail 'can be bought' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 46.15 }) + (Hand 46.5 'PetStablePurchaseButton' 'grey') + (Late 'buy' 46.2 58.2) + '58.30|done|hits=0')) 'a grey button'
ExpectFail '5 silver' (Verdict ($good -replace 'copper=99500', 'copper=50000')) 'the price of the second place'
ExpectFail 'goes out of the world' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 49.55 }) + (Late 'in' 49.3 61.3) + '61.40|done|hits=0')) 'it stays'
ExpectFail 'first place' (Verdict (Without $good '*place 1;name*')) 'an empty place'
ExpectFail 'It comes back' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 53.45 }) + (Late 'out' 53.4 65.4) + '65.50|done|hits=0')) 'it does not come back'
ExpectFail 'same name' (Verdict ($good -replace '^54\|pet\|name=Wolf', '54|pet|name=Bear')) 'another animal comes back'
ExpectFail 'same name' (Verdict ($good -replace '^54\|petbar\|level=5;names=Attack/Growl', '54|petbar|level=5;names=Attack')) 'without its abilities'
Expect 'INCONCLUSIVE' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 13.05 }) + (Late 'tame' 13.1 83.1) + '83.20|done|hits=0')) 'the wolf resists'

$test = '6.273-relog'
$good = @('0.00|ready|Wolftamer', '0.05|previous|character=Wolftamer;pet=Wolf;learned=nil;xp=nil') + (& $pet 0.5 'none') + (Talked 'Erma' 'stable' 15 '' '1 places') + '16.50|entry|window=stable;kind=place 1;name=Wolf;level=5' + (Met 'look' 17.1 20.1) + (Hand 20.5 'place 1') + (& $pet 21 'Wolf') + (Met 'out' 20.2 21.1) +
    (Met 'end' 21.2 24.2) + '24.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'still in the first place' (Verdict (Without $good '*place 1;name*')) 'gone after the login'
ExpectFail 'not beside the hunter' (Verdict ($good -replace '^0.5\|pet\|name=none', '0.5|pet|name=Wolf')) 'on both sides'
ExpectFail 'same name' (Verdict ($good -replace '^21\|pet\|name=Wolf', '21|pet|name=Bear')) 'another animal'
ExpectSetup 'not 6.273' (Verdict ($good -replace 'character=Wolftamer;pet=Wolf', 'character=Wounded;pet=nil')) 'another login in between'

$test = '6.274'
$good = @('0.00|ready|Wolftamer') + (& $pet 0.5 'Wolf') + (Met 'pet' 0.1 13) + (Met 'before' 13.1 16.1) + (Met 'summon' 16.2 18) + (Met 'with' 18.1 23.1) + (Met 'dismiss' 23.2 25) + (Met 'after' 25.1 30.1) + '30.20|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'with the companion there' (Verdict ($good + (& $pet 17.5 'Nurse'))) 'the companion takes its place'
ExpectFail 'after it went' (Verdict ($good + (& $pet 24.5 'none'))) 'gone together with the companion'
ExpectFail 'for a moment' (Verdict ($good + (& $pet 17.5 'none') + (& $pet 18.5 'Wolf'))) 'away for a second'
ExpectSetup 'no pet of its own' (Verdict ($good -replace 'name=Wolf', 'name=Nurse')) 'only a companion'

$test = '6.24'
$good = @('0.00|ready|Recruit', '0.50|money|copper=100000', '0.50|known|names=Heroic Strike', '0.50|action|name=Heroic Strike;rank=Rank 1') + (Talked 'Lyria Du Lac' 'trainer' 15) + (Spell 16.5 'available' 'Heroic Strike' 'Rank 2' 190 8) + (Met 'list' 17.1 20.1) + (Hand 20.5 'Heroic Strike') +
    '20.80|money|copper=99810' + '20.80|action|name=Heroic Strike;rank=Rank 2' + (Turns 20.9 'available' 'used' 'Heroic Strike' 'Rank 2' 190 8) + (Met 'learn' 20.2 25.2) + '25.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'button on the bar' (Verdict (Without $good '20.80|action*')) 'the old rank stays on the bar'
ExpectFail 'button on the bar' (Verdict ($good -replace '^20.80\|action.*', '20.80|action|name=none;rank=none')) 'an empty button'
ExpectFail 'book has' (Verdict ($good + '21.00|known|names=Heroic Strike/Heroic Strike')) 'both ranks in the book'
ExpectFail 'costs what' (Verdict ($good -replace 'copper=99810', 'copper=99800')) 'another price'
ExpectFail 'Rank 2 is learned' (Verdict (Without $good '20.9|*')) 'not learned'
ExpectSetup 'learned already' (Verdict ($good -replace 'rank=Rank 1', 'rank=Rank 2')) 'done before'

$test = '6.153'
$wipe = 'window|name=popup;by=Loganaar;text=Do you want to unlearn all of your talents? cost='
$good = @('0.00|ready|Respec', '0.50|money|copper=1000000', "13.00|known|names=Nature's Grasp", "13.00|talents|free=60;spent=1;names=Nature's Grasp 1") + (Met 'talent' 0.1 13.1) + (Met 'before' 13.2 18.2) + (Talked 'Loganaar' 'gossip' 18.3) + (Hand 20.5 'I wish to unlearn') + "21.00|${wipe}10000" + (Met 'price' 20.4 21.1) +
    (Hand 21.5 'StaticPopup1Button1') + '21.60|windowgone|name=popup' + '22.00|money|copper=990000' + '22.00|known|names=' + '22.00|talents|free=61;spent=0;names=' + (Met 'after' 21.2 28.2) + (Talked 'Loganaar' 'gossip' 28.3 2) + "31.00|${wipe}50000" + (Met 'price2' 30.4 31.1) + (Met 'end' 31.2 33.2) + '33.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'names 1 gold' (Verdict ($good -replace 'cost=10000$', 'cost=20000')) 'another price'
ExpectFail 'names 1 gold' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 20.45 }) + (Hand 20.5 'I wish to unlearn' 'not there') + (Late 'price' 20.4 34.4) + '34.50|done|hits=0')) 'no question'
ExpectFail 'All points' (Verdict ($good -replace 'free=61;spent=0;names=', "free=60;spent=1;names=Nature's Grasp 1")) 'the talent stays'
ExpectFail 'gone from the book' (Verdict (Without $good '22.00|known*')) 'the spell stays'
ExpectFail 'costs 1 gold' (Verdict (Without $good '22.00|money*')) 'for nothing'
ExpectFail 'asks 5 gold' (Verdict ($good -replace 'cost=50000$', 'cost=10000')) '1 gold again'
ExpectSetup 'taken back before' (Verdict ($good -replace 'cost=10000$', 'cost=50000')) 'done before'

$test = '6.108'
$good = @('0.00|ready|Wornout', '0.50|money|copper=1000000', '0.50|sheet|armor=6289;low=74;high=76') + (Talked 'Piter Verance' 'merchant' 15) + (Met 'before' 17.1 19.1) + '20.00|money|copper=950000' + '20.00|sheet|armor=7739;low=231;high=344' + (Met 'after' 19.2 24.2) + '24.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '1450 armor more' (Verdict ($good -replace 'armor=7739', 'armor=6289')) 'the breastplate stays broken'
ExpectFail '231 to 344' (Verdict ($good -replace 'low=231;high=344', 'low=74;high=76')) 'the sword stays broken'
ExpectFail 'costs money' (Verdict (Without $good '20.00|money*')) 'for nothing'
ExpectFail 'about 6287' (Verdict ($good -replace 'armor=6289', 'armor=7739')) 'a broken breastplate counts'
ExpectSetup 'whole already' (Verdict ($good -replace 'low=74;high=76', 'low=231;high=344')) 'done before'

$test = '6.325'
$good = @('0.00|ready|Spearman', '0.50|money|copper=1000000', '0.50|bag|i15810=0') + (Met 'npc' 0.1 30) + '32.00|window|name=merchant;by=Gunther Weller;text=Gunther Weller' + '32.00|entry|window=merchant;kind=item;name=Short Spear;price=9637;count=1' + (Met 'shop' 30.1 32.1) + (Met 'list' 32.2 34.2) + (Hand 34.5 'Short Spear') +
    '35.00|money|copper=990363' + '35.00|bag|i15810=1' + (Met 'buy' 34.3 39.3) + '39.40|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail '96 silver' (Verdict ($good -replace 'price=9637', 'price=10145' -replace 'copper=990363', 'copper=989855')) 'the full price'
ExpectFail 'goes off the money' (Verdict ($good -replace 'copper=990363', 'copper=989855')) 'another price than he names'
ExpectFail 'in the bag' (Verdict (Without $good '35.00|bag*')) 'no spear'
Expect 'INCONCLUSIVE' (Verdict (@('0.00|ready|Spearman') + (Late 'npc' 0.1 60.1) + '60.20|done|hits=0')) 'he is not there'

$test = '6.471'
$dummy = 'Theramore Combat Dummy'
function Death([double] $at, [string] $to, [int] $amount) { "$at|ally|SPELL_DAMAGE;spell=Shadow Word: Death;by=Payback;to=$to;amount=$amount;crit=0" }
# The answer is an aura that ticks once, so the client writes it as periodic damage (round 28).
function Answer([double] $at, [int] $amount) { "$at|ally|SPELL_PERIODIC_DAMAGE;spell=Shadow Word: Death;by=Payback;to=Payback;amount=$amount" }
$good = @('0.00|ready|Witness', '14.00|pet|name=Payback;health=100;max=3791') + (Met 'summon' 0.1 13) + (Met 'select' 13.1 14) + (Death 18 $dummy 633) + (Met 'fight' 14.1 18.1) + (Answer 18.9 633) + '19.00|pet|name=Payback;health=83;max=3791' + (Death 30 $dummy 630) + (Answer 30.9 630) + '31.00|pet|name=Payback;health=67;max=3791' +
    (Death 42 $dummy 625) + (Answer 42.9 625) + '43.00|pet|name=Payback;health=50;max=3791' + (Met 'long' 18.2 93.2) + '93.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'strikes back' (Verdict (Without $good '30.9|*')) 'one time for nothing'
ExpectFail 'damage that the dummy got' (Verdict ($good -replace 'to=Payback;amount=630', 'to=Payback;amount=315')) 'half of it'
ExpectFail 'under half' (Verdict ($good + '53.00|pet|name=Payback;health=42;max=3791' + (Death 54 $dummy 600) + (Answer 54.9 600))) 'it goes on'
Expect 'INCONCLUSIVE' (Verdict ($good + '77.00|pet|name=Payback;health=60;max=3791' + (Death 78 $dummy 600) + (Answer 78.9 600))) 'used shortly before the end'
ExpectFail 'Payback lives' (Verdict ($good + '80.00|pet|name=Payback;health=0;max=3791')) 'it dies'
ExpectSetup 'hit Payback too' (Verdict ($good + '50.00|ally|SWING_DAMAGE;spell=Attack;by=Wolf;to=Payback;amount=50;crit=0')) 'somebody else'

$test = '6.379'
$calvin = 'Calvin Montague'; $deal = "A Rogue's Deal"
$good = @('0.00|ready|Dealbreaker', '0.50|money|copper=0', '0.50|combat|on=0') + (Talked $calvin 'gossip' 15) + (Hand 17.5 $deal) + "18.00|window|name=detail;by=$calvin;text=$deal" + (Met 'offer' 17.1 18.1) + (Hand 18.5 'QuestFrameAcceptButton') + '20.00|combat|on=1' + "20.00|log|SWING_DAMAGE;spell=Attack;by=$calvin;to=Dealbreaker;amount=3;crit=0" +
    (Met 'attacks' 18.2 20.1) + "21.00|log|SWING_DAMAGE;spell=Attack;by=Dealbreaker;to=$calvin;amount=700;crit=0" + (Met 'blow' 20.2 21.1) + '22.00|combat|on=0' + (Met 'gives up' 21.2 24.2) + (Met 'spared' 24.3 32.3) + (Met 'rest' 32.4 46.4) + (Talked $calvin 'gossip' 46.5 2) + (Hand 48.7 $deal) +
    "49.00|window|name=reward;by=$calvin;text=${deal}: Well done." + (Met 'reward' 48.6 49.1) + (Hand 49.5 'QuestFrameCompleteQuestButton') + '50.00|money|copper=27' + (Met 'done' 49.2 53.2) + '53.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'He attacks' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 18.55 }) + (Late 'attacks' 18.2 33.2) + '33.30|done|hits=0')) 'he does nothing'
ExpectFail 'does not die' (Verdict ($good + "21.10|death|$calvin")) 'one heavy blow kills him'
ExpectFail 'fight is over' (Verdict (Without $good '22.00|*')) 'he fights on'
ExpectFail 'cannot be attacked' (Verdict ($good + "28.00|log|SWING_DAMAGE;spell=Attack;by=Dealbreaker;to=$calvin;amount=700;crit=0")) 'he is still an enemy'
ExpectFail 'has the reward' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 48.8 }) + (Late 'reward' 48.6 60.6) + '60.70|done|hits=0')) 'the quest is not done'
ExpectFail '27 copper' (Verdict (Without $good '50.00|*')) 'no money'
ExpectFail '27 copper' (Verdict ($good -replace 'copper=27', 'copper=85')) 'the whole amount for the lost experience'
Expect 'INCONCLUSIVE' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 17.05 }) + (Late 'offer' 17.1 29.1) + '29.20|done|hits=0')) 'done before'

$test = '6.10'
$good = @('0.00|ready|Netherdrake', '0.50|control|on=1', '0.50|position|x=200000;y=450000', '0.50|life|state=alive;health=4397;mana=3918', '0.50|falling|on=0') + (Talked 'Protectorate Nether Drake' 'gossip' 15) + (Met 'ground' 17.1 19.1) + (Hand 19.5 "I'm ready to fly") + '20.00|control|on=0' + (Met 'off' 19.2 20.1) +
    '39.00|position|x=240000;y=510000' + (Met 'high' 20.2 40.2) + '78.00|control|on=1' + '78.00|position|x=199000;y=451000' + (Met 'flight' 40.3 78.1) + (Met 'end' 78.2 83.2) + '83.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'takes off' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 19.6 }) + (Late 'off' 19.2 34.2) + '34.30|done|hits=0')) 'it stays'
ExpectFail 'flies away' (Verdict (Without $good '39.00|*')) 'it hangs in the air'
ExpectFail 'back where it began' (Verdict (Without $good '78.00|position*')) 'put down somewhere else'
ExpectFail 'alive and on the ground' (Verdict ($good + '80.00|life|state=dead;health=0;mana=0')) 'dropped'
ExpectFail 'gets off' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 40.35 }) + (Late 'flight' 40.3 130.3) + '130.40|done|hits=0')) 'it never lands'

$test = '6.178-preparation'
$mine = { param($name, $count, $least, $buyout, $place) "window=auction;kind=owner;name=$name;place=$place;count=$count;least=$least;buyout=$buyout;bid=0" }
$good = @('0.00|ready|Haggler', '0.50|money|copper=1000000', '0.50|bag|i6529=5;i2589=20;i1206=1') + (Talked 'Auctioneer Chilton' 'auction' 15) + (Met 'start' 17.1 19.1) + (Hand 19.5 'offer Shiny Bauble') + (Met 'baubles' 19.2 21.2) + (Hand 21.5 'sell') + '22.00|money|copper=999995' + "22.00|entry|$(& $mine 'Shiny Bauble' 5 5000 10000 1)" +
    '22.00|bag|i6529=0;i2589=20;i1206=1' + (Met 'baubles sold' 21.3 22.1) + (Met 'cloth' 22.2 24.2) + '25.00|bag|i6529=0;i2589=0;i1206=1' + (Met 'cloth sold' 24.3 25.1) + (Met 'agate' 25.2 27.2) + '28.00|bag|i6529=0;i2589=0;i1206=0' + (Met 'agate sold' 27.3 28.1) + (Met 'end' 28.2 31.2) + '31.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'five Shiny Baubles leave' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 21.4 }) + (Hand 21.5 'sell' 'grey') + (Late 'baubles sold' 21.3 35.3) + '35.40|done|hits=0')) 'a grey button'
ExpectFail 'with their prices' (Verdict ($good -replace 'buyout=10000', 'buyout=0')) 'no price to buy at once'
ExpectFail 'with their prices' (Verdict (Without $good '*kind=owner*')) 'not in the list'
ExpectFail 'deposit' (Verdict (Without $good '22.00|money*')) 'for nothing'
ExpectSetup 'only a new start' (Verdict ($good -replace 'i6529=5', 'i6529=0')) 'done before'

$test = '6.181'
$lot = { param($at, $gone, $list) $n = 0; foreach ($name in $gone) { $n++; "$at|entrygone|window=auction;kind=list;name=$name;place=$n;count=1;least=1;buyout=2;bid=0" }; $n = 0; foreach ($name in $list) { $n++; "$at|entry|window=auction;kind=list;name=$name;place=$n;count=1;least=1;buyout=2;bid=0" } }
$mixed = 'Shiny Bauble', 'Linen Cloth', 'Moss Agate'; $up = 'Linen Cloth', 'Shiny Bauble', 'Moss Agate'; $down = 'Moss Agate', 'Shiny Bauble', 'Linen Cloth'
$start = @('0.00|ready|Bidder') + (Talked 'Auctioneer Chilton' 'auction' 15) + (& $lot 17.5 @() $mixed) + (Met 'all' 17.1 17.6) + (Met 'all of it' 17.7 21.7)
$steps = (Met 'goods' 21.8 27.8) + (Met 'again' 27.9 33.9) + (Met 'sorted' 34 40) + (Met 'turned' 40.1 46.1) + '46.20|done|hits=0'
$good = $start + (& $lot 22.5 $mixed @('Linen Cloth')) + (& $lot 28.5 @('Linen Cloth') $mixed) + (& $lot 34.5 $mixed $up) + (& $lot 40.5 $up $down) + $steps
Expect 'PASS' (Verdict $good) 'good record'
Expect 'PASS' (Verdict ($start + (& $lot 22.5 $mixed @('Linen Cloth')) + (& $lot 28.5 @('Linen Cloth') $mixed) + (& $lot 34.5 $mixed $down) + (& $lot 40.5 $down $up) + $steps)) 'the dear one first'
ExpectFail 'only Linen Cloth' (Verdict ($start + (& $lot 34.5 $mixed $up) + (& $lot 40.5 $up $down) + $steps)) 'the filter does nothing'
ExpectFail 'only Linen Cloth' (Verdict ($start + (& $lot 22.5 $mixed @()) + (& $lot 28.5 @() $mixed) + (& $lot 34.5 $mixed $up) + (& $lot 40.5 $up $down) + $steps)) 'the filter finds nothing'
ExpectFail 'turns the order' (Verdict ($start + (& $lot 22.5 $mixed @('Linen Cloth')) + (& $lot 28.5 @('Linen Cloth') $mixed) + (& $lot 34.5 $mixed $up) + $steps)) 'the same order twice'
ExpectFail 'sorts by price' (Verdict ($start + (& $lot 22.5 $mixed @('Linen Cloth')) + (& $lot 28.5 @('Linen Cloth') $mixed) + (& $lot 40.5 $mixed $down) + $steps)) 'the first click does nothing'
ExpectSetup 'not all three' (Verdict (Without $good '*name=Moss Agate;place=3*')) 'one is missing'

$test = '6.178'
$bauble = 'window=auction;kind=list;name=Shiny Bauble;place=1;count=5;least=5000;buyout=10000;bid=0'
$good = @('0.00|ready|Bidder', '0.50|money|copper=1000000', '0.50|mail|waiting=0') + (Talked 'Auctioneer Chilton' 'auction' 15) + "17.50|entry|$bauble" + (Met 'found' 17.1 17.6) + (Met 'before' 17.7 21.7) + (Hand 22 'Shiny Bauble') + '22.50|money|copper=990000' + '22.50|mail|waiting=1' + (Met 'after' 21.8 27.8) +
    "28.50|entrygone|$bauble" + (Met 'look' 27.9 33.9) + '34.00|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'costs 1 gold' (Verdict (Without $good '22.50|money*')) 'nothing happens'
ExpectFail 'for sale any more' (Verdict (Without $good '28.50|*')) 'still for sale'
# Run 20261230-190124: a lot of an earlier round stood there too.
$other = $bauble -replace 'place=1', 'place=2'
Expect 'PASS' (Verdict ((Without $good '28.50|*') + "17.50|entry|$other" + "28.50|entrygone|$other")) 'one of two is sold'
ExpectFail 'for sale any more' (Verdict ((Without $good '28.50|*') + "17.50|entry|$other")) 'two, and both stay'
ExpectFail 'for sale any more' (Verdict ($good + "17.50|entry|$other" + "28.50|entrygone|$other")) 'two for the price of one'
ExpectFail 'Mail is waiting' (Verdict (Without $good '22.50|mail*')) 'no mail'
ExpectFail 'sends the purchase' (Verdict ((Without $good '22|pressed*') + (Hand 22 'Shiny Bauble' 'not there'))) 'no line to buy'
Expect 'INCONCLUSIVE' (Verdict (@($good | Where-Object { [double] ($_ -split '\|')[0] -lt 17.05 }) + (Late 'found' 17.1 32.1) + '32.20|done|hits=0')) 'nothing for sale'

$test = '6.478'
$is = { param($at, $name) "$at|pet|name=$name;health=$(if ($name -eq 'none') { 0 } else { 100 });max=900"; "$at|portrait|shown=1;name=$name;drawn=1;bar=1" }
$good = @('0.00|ready|Tamer') + (& $is 0.5 'Cat') + (Met 'load' 0.1 12.9) + (Met 'pet' 13 13.1) + (Met 'before' 13.2 16.1) + (Hand 16.5 'rename') + (& $is 17 'Mimi') + (Met 'named' 16.2 19.2) + (Hand 19.5 'rename' 'grey') + (Met 'twice' 19.3 22.3) + (& $is 28 'none') + (Met 'dismissed' 22.4 28.1) +
    (& $is 30 'Mimi') + (Met 'called' 28.2 30.1) + (Hand 30.5 'rename' 'grey') + (Met 'later' 30.2 33.2) + '33.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'offers to rename' (Verdict ($good -replace '^16.5\|pressed\|what=rename;done=1', '16.5|pressed|what=rename;done=0;why=grey')) 'no chance to name it'
ExpectFail 'Mimi at once' (Verdict (Without $good '17|*')) 'the name does not change'
ExpectFail 'not be renamed again' (Verdict ($good -replace '^19.5\|pressed\|what=rename;done=0;why=grey', '19.5|pressed|what=rename;done=1')) 'a second time'
ExpectFail 'still Mimi' (Verdict ($good -replace '^30\|pet\|name=Mimi', '30|pet|name=Cat')) 'the name is lost'
ExpectFail 'still not be renamed' (Verdict ($good -replace '^30.5\|pressed\|what=rename;done=0;why=grey', '30.5|pressed|what=rename;done=1')) 'a second time after Call Pet'
# Round 28: three steps went by behind the loading screen, before the runner pressed its first key.
if (@((& (Join-Path $PSScriptRoot 'tests\6.478.ps1')).Steps)[0].Observe.wait -lt 14) { throw '6.478 begins behind the loading screen' }
ExpectSetup 'called Young Strang' (Verdict ($good -replace 'name=Cat', 'name=Young Stranglethorn Tiger')) 'a tiger from before the repair'

# --- 6.491 The world goes on while it reads files (D-93)
$start = '10:00:00.000 INFO  o.t.world.WorldMain - Build: 4547e41 (2026-12-30 10:14)'; $on = '10:00:30.000 INFO  o.t.w.w.TickMetrics - tick metrics on: warn > 100 ms, report every 60 s'
$log = '10:01:00.000 INFO  o.t.w.m.SurroundingTiles - Building files: map 1, 4 tiles up to 43,39 where someone waits, read in 812 ms by building-files',
    '10:01:00.010 INFO  o.t.w.w.Arrivals - Building files: a login waited 850 ms on map 1',
    '10:01:01.000 INFO  o.t.w.m.SurroundingTiles - Building files: map 1, 5 tiles up to 44,40 ahead, read in 620 ms by building-files',
    '10:01:02.000 INFO  o.t.w.w.Arrivals - Building files: Tamer waited 9000 ms on map 0',
    '10:01:03.000 WARN  o.t.w.w.TickMetrics - slow tick 149.0 ms: auctions 0.0, save.flush.all 120.0, sessions 20.0, creatures 9.0'
. (Join-Path $PSScriptRoot 'building-files.ps1')
$told = BuildingFiles $log 'Horizon' $true
if ($told -ne 'server files reads=1 ahead=1 waited=850 itself=0 slow=0 worst=0 measured=1') { throw "building files: $told" }
$bad = '10:01:04.000 WARN  o.t.w.w.TickMetrics - slow tick 1288.9 ms: auctions 0.0, sessions.companionAi 0.1, sessions 189.5, taxi 0.0, creatures 1090.1',
    '10:01:05.000 WARN  o.t.w.w.TickMetrics - slow tick 162.2 ms: auctions 0.0, sessions.companionAi 162.0, sessions 162.0, creatures 0.1',
    '10:01:06.000 WARN  o.t.w.v.StaticMapTree - Building files: world itself had to wait 46 ms for map 1 tile 41,38', '10:01:07.000 INFO  o.t.w.w.Arrivals - Building files: Horizon waited 900 ms on map 1'
$told = BuildingFiles ($log + $bad) 'Horizon' $false
if ($told -ne 'server files reads=1 ahead=1 waited=900 itself=1 slow=2 worst=1289 measured=0') { throw "building files: $told" }
if ((BuildingFiles @() 'Horizon' $true) -notmatch 'waited=-1 ') { throw 'building files in an empty log' }
if (!(TicksMeasured @($start, $on)) -or (TicksMeasured @($start, $on, $start))) { throw 'measured ticks' }
$cases += 5
$fine = "{}`nserver files reads=1 ahead=2 waited=850 itself=0 slow=0 worst=0 measured=1"
$slow = $fine -replace 'slow=0 worst=0', 'slow=1 worst=1289'; $waits = $fine -replace 'itself=0', 'itself=1'

$test = '6.491-a'
$blow = { param($at) '{0}|log|SWING_DAMAGE;spell=none;by=Defender;to=Theramore Combat Dummy;amount=210;crit=0' -f ([double] $at).ToString('0.00', [cultureinfo]::InvariantCulture) }
$frame = @('0.00|ready|Defender') + (Met 'select' 0.1 1) + (Met 'strike' 1.1 2) + (Met 'on' 2.1 120) + '120.10|done|hits=0'
$good = $frame + (0..44 | ForEach-Object { & $blow (2 + 2.6 * $_) })
$hole = $frame + (0..20 + 22..44 | ForEach-Object { & $blow (2 + 2.6 * $_) })
Expect 'PASS' (Verdict $good 20 $fine) 'good record'
ExpectFail 'without a pause' (Verdict $hole 20 $slow) 'the world stood still, and he with it'
Expect 'INCONCLUSIVE' (Verdict $hole 20 $fine) 'only the client stood still'
ExpectFail 'No slow tick' (Verdict $good 20 $slow) 'a slow tick between two blows'
ExpectFail 'never waits for a file' (Verdict $good 20 $waits) 'the world read a file itself'
Expect 'INCONCLUSIVE' (Verdict ($frame + (0..9 | ForEach-Object { & $blow (2 + 2.6 * $_) })) 20 $fine) 'hardly a blow'
Expect 'INCONCLUSIVE' (Verdict $good 20 '{}') 'nobody read world.log'
ExpectSetup 'does not measure' (Verdict $good 20 ($fine -replace 'measured=1', 'measured=0')) 'TickMetrics is off'
ExpectSetup 'did not end the ride' (Verdict (@('0.00|ready|Defender') + (Met 'select' 0.1 1) + (Met 'strike' 1.1 2) + (Late 'on' 2.1 332.1) + '332.10|setup|Horizon did not end the ride' + '332.20|done|hits=0') 20 $fine) 'the other one is gone'

$test = '6.491-b'
$at = { param($second, $yards) '{0}|position|x=700000;y={1:0}' -f ([double] $second).ToString('0.00', [cultureinfo]::InvariantCulture), (600000 - $yards / 2933.33 * 1e6) }
$frame = @('0.00|ready|Horizon', '0.10|combat|on=0') + (Met 'load' 0.1 14.1) + (Met 'saddle' 14.2 18) + (Met 'ride' 18.1 98.1) + (Met 'end' 98.2 99) + '99.10|done|hits=0'
$good = $frame + (0..159 | ForEach-Object { & $at (18.2 + $_ / 2) (5 * $_) })
Expect 'PASS' (Verdict $good 20 $fine) 'good record'
ExpectFail 'at most five seconds' (Verdict $good 20 ($fine -replace 'waited=850', 'waited=9100')) 'a long wait'
ExpectFail 'No slow tick' (Verdict $good 20 $slow) 'the world stands still at the login'
ExpectFail 'never waits for a file' (Verdict $good 20 $waits) 'the world read a file itself'
ExpectFail 'stands still nowhere' (Verdict ($frame + (0..60 + 70..159 | ForEach-Object { & $at (18.2 + $_ / 2) (5 * $_) })) 20 $slow) 'the ride stops with the world'
Expect 'INCONCLUSIVE' (Verdict ($frame + (0..60 + 70..159 | ForEach-Object { & $at (18.2 + $_ / 2) (5 * $_) })) 20 $fine) 'the ride stops, the world does not'
Expect 'INCONCLUSIVE' (Verdict ($frame + (0..159 | ForEach-Object { & $at (18.2 + $_ / 2) (2 * $_) })) 20 $fine) 'a rock in the way'
Expect 'INCONCLUSIVE' (Verdict $good 20 ($fine -replace 'ahead=2', 'ahead=0')) 'nothing to read on the way'
ExpectSetup 'somebody was here' (Verdict $good 20 ($fine -replace 'waited=850', 'waited=-1')) 'not the first one'
ExpectSetup 'does not measure' (Verdict $good 20 ($fine -replace 'measured=1', 'measured=0')) 'TickMetrics is off'

# --- the client of the player after a round
. (Join-Path $PSScriptRoot 'player-watch.ps1')
$then = { [pscustomobject]@{ Clients = @([pscustomobject]@{ Id = 7; Started = '2026-12-30T10:00:00'; Answers = $true; Window = '0,0,800,600' }); Online = @('Hero')
    Files = @([pscustomobject]@{ Path = 'WTF\Config.wtf'; Written = 'a' }, [pscustomobject]@{ Path = 'Interface\AddOns\X\X.lua'; Written = 'b' }) } }
$told = { param($change) $now = & $then; . $change; @(PlayerDifferences (& $then) $now) -join '; ' }
foreach ($row in @('', { }), @('client 7 is gone', { $now.Clients = @() }), @('client 7 is gone', { $now.Clients[0].Started = '2026-12-30T11:00:00' }), @('client 7 does not answer', { $now.Clients[0].Answers = $false }),
    @('the window of client 7 went from 0,0,800,600 to 5,0,805,600', { $now.Clients[0].Window = '5,0,805,600' }), @('Hero is not in the world any more', { $now.Online = @('Execute') }),
    @('WTF\Config.wtf was written', { $now.Files[0].Written = 'c' }), @('WTF\Config.wtf is gone; ClientE2E.lua is new', { $now.Files[0].Path = 'ClientE2E.lua' })) {
    $seen = & $told $row[1]
    if ($seen -ne $row[0]) { throw "the client of the player: '$seen', not '$($row[0])'" }
    $cases++
}

# The plan writes the windows down by itself, with the chat that tells why there is none.
$plan = & (Join-Path $PSScriptRoot 'write-plan.ps1') -Test '6.445' -RunId 'r1'
if ($plan -notmatch '(?m)^    watch = .*windows = true' -or $plan -notmatch '(?m)^    watch = .*chat = true') { throw 'a conversation without its windows in the plan' }
# --- end of the conversations

# The same distance at another pace.
. (Join-Path $PSScriptRoot 'pace.ps1')
foreach ($row in @('W:1400', 7, 1400), @('W:1400', $null, 1400), @('W:1400', 9.1, 1400), @('W:1900', 4.75, 2800), @('E:950', 4.75, 1400), @('W:950', 2.4, 1400), @('S:950', 4.75, 950), @('A:250', 4.75, 250), @('SPACE:500', 4.75, 500)) {
    $held = HoldFor $row[0] ([int] ($row[0] -split ':')[1]) $row[1]
    if ($held -ne $row[2]) { throw "$($row[0]) at $($row[1]) yards a second is held for $held ms, not $($row[2])" }
    $cases++
}

# --- 6.494 a healer with an enemy after it, and 6.495 the tank that comes to help
$test = '6.494'
$good = @('0.00|ready|Penitent', '0.10|own|health=9000') + (Met 'load' 0.1 14) + (Met 'four' 14.1 20) + (Met 'roles' 20.1 21) + (Met 'select' 21.1 22) + (Met 'pull' 22.1 25) + '30.00|ally|SWING_DAMAGE;spell=Attack;by=Scarlet Monk;to=Deacon;amount=80;crit=0' +
    '30.40|uses|SPELL_CAST_SUCCESS;spell=Fade;by=Deacon;to=nil' + '31.00|ally|SWING_DAMAGE;spell=Attack;by=Scarlet Monk;to=Deacon;amount=80;crit=0' + '32.00|uses|SPELL_CAST_SUCCESS;spell=Taunt;by=Beadle;to=Scarlet Monk' +
    '33.50|ally|SWING_DAMAGE;spell=Attack;by=Scarlet Monk;to=Beadle;amount=60;crit=0' + (Met 'fight' 25.1 95) + '95.10|done|hits=0'
$way = (@(0, 0, 3, 7, 11, 11, 11, 11, 11, 11, 11 | ForEach-Object { $i = 0 } { $i++; "spots step=5 at=$($i * 500) who=me/0.0/0.0,Beadle/2.0/0.0,Deacon/$(30 - $_ * 1.5)/0.0" }) -join "`n") -replace ',(\d)', '.$1'
Expect 'PASS' (Verdict $good 20 $way) 'good record'
ExpectFail 'Fade' (Verdict (Without $good '*spell=Fade*') 20 $way) 'no Fade'
Expect 'INCONCLUSIVE' (Verdict $good 20 ($way -replace 'Deacon/[\d.]+', 'Deacon/30.0')) 'it stays far away: there may be no safe place'
Expect 'INCONCLUSIVE' (Verdict (Without $good '*spell=Taunt*') 20 $way) 'no enemy near enough for Taunt'
ExpectFail 'strikes Beadle' (Verdict (Without $good '*to=Beadle*') 20 $way) 'Taunt does nothing'
ExpectSetup 'no enemy went for' (Verdict (Without (Without $good '*to=Deacon*') '*spell=Fade*') 20 $way) 'nobody bothers the healer'
$place = [pscustomobject]@{ now = 5; x = 1; y = 2; companions = @([pscustomobject]@{ name = 'Beadle'; x = 3.25; y = -4 }, [pscustomobject]@{ name = 'Gone'; x = $null }) }
. (Join-Path $PSScriptRoot 'chase.ps1')
if ((SpotsLine 5 $place) -ne 'spots step=5 at=5 who=me/1.0/2.0,Beadle/3.3/-4.0') { throw "the places of the companions: $(SpotsLine 5 $place)" }
$cases++

# --- 6.496 threat after Fade
$test = '6.496'
# Runs 20261231-113404 and 114642: ten seconds after the last blow or debuff a dummy goes back to rest, so Shadow Word: Pain runs on during the test.
$tick = { param($at) "$at|log|SPELL_PERIODIC_DAMAGE;spell=Shadow Word: Pain;by=Fadeaway;to=Theramore Combat Dummy;amount=206;crit=0" }
$good = @('0.00|ready|Fadeaway') + (Met 'select' 0.1 14) + (& $tick '17.00') + (Met 'pain' 14.1 17) + '17.40|chat|1. You 206 (100%) - has aggro' + (Met 'before' 17.1 17.5) +
    '18.00|cast|succeeded;spell=Fade' + (Met 'fade' 17.6 18) + '18.40|chat|1. You 0 (0%) - has aggro' + (Met 'after' 18.1 18.5) + (& $tick '20.00') + (& $tick '23.00') + (& $tick '26.00') + (Met 'over' 18.6 28.9) +
    '29.00|chat|1. You 824 (100%) - has aggro' + (& $tick '29.10') + (Met 'later' 28.9 29.2) + '29.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
$more = $good -replace 'You 206 ', 'You 2060 ' -replace 'You 0 ', 'You 560 ' -replace 'You 824 ', 'You 8240 '
Expect 'PASS' (Verdict $more) 'more threat than Fade takes'
ExpectFail 'Fade takes 1500' (Verdict ($more -replace 'You 560 ', 'You 0 ')) 'it takes all of it'
ExpectFail 'Fade takes 1500' (Verdict ($good -replace 'You 0 ', 'You 206 ')) 'Fade does nothing'
ExpectFail 'comes back' (Verdict ($good -replace 'You 824 ', 'You 618 ')) 'the threat stays away, as before D-96'
# Run 20261231-115716: the pain struck between Fade and the answer. HostileReference::addThreat takes no more than there is, so that blow counts from nothing.
$struck = ($good -replace 'You 0 ', 'You 206 ' -replace 'You 824 ', 'You 1030 ') + (& $tick '18.20')
Expect 'PASS' (Verdict $struck) 'a blow after Fade'
ExpectFail 'Fade takes 1500' (Verdict ($struck -replace '^(18.40.*)You 206 ', '$1You 412 ')) 'a blow after Fade, and Fade did nothing'
ExpectFail 'comes back' (Verdict ($good -replace 'You 824 ', 'You 2324 ')) 'it comes back twice'

# --- 6.509 items dropped on a companion
$test = '6.509'
$good = @('0.00|ready|Almsgiver', '0.10|items|used=15;made=5', '0.10|cursor|on=0') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 16) + (Met 'here' 16.1 21) +
    '21.10|cursor|on=1' + '22.00|pressed|what=give 22829 portrait1;done=1' + '22.10|cursor|on=0' + '22.40|items|used=15;made=3' + '22.45|traded|link=1;text=Traded [Super Healing Potion]x2 with Haversack.' + (Met 'part' 21.1 26) + (Met 'friend' 26.1 27) +
    '27.10|cursor|on=1' + '28.00|pressed|what=give 8952 target;done=1' + '28.10|cursor|on=0' + '28.40|items|used=0;made=3' + '28.45|traded|link=1;text=Traded [Roasted Quail]x15 with Haversack.' + (Met 'whole' 27.1 32) + '32.10|done|hits=0'
$goods = "goods step=2 at=1 who=Haversack/9`ngoods step=3 at=2 who=Haversack/10`ngoods step=5 at=3 who=Haversack/11"
Expect 'PASS' (Verdict $good 20 $goods) 'good record'
ExpectFail 'two of the five' (Verdict ($good -replace 'made=3', 'made=0') 20 $goods) 'the whole stack went'
# Run 20261231-112314: 6.511 had given five of the twenty, and the other fifteen joined them in one stack. The world counts stacks.
Expect 'INCONCLUSIVE' (Verdict $good 20 ($goods -replace '/11', '/10')) 'the rest of a stack of which five went before'
ExpectFail 'and Haversack has it' (Verdict ($good -replace 'used=15', 'used=20') 20 ($goods -replace '/11', '/10')) 'a whole stack that comes nowhere'
ExpectFail 'target frame' (Verdict ($good -replace 'used=0;', 'used=15;') 20 ($goods -replace '/11', '/10')) 'the food stays'
ExpectFail 'has them' (Verdict $good 20 ($goods -replace '/1[01]', '/9')) 'gone here and not there'
ExpectFail 'two potions' (Verdict (Without $good '22.45*') 20 $goods) 'the chat is silent, as in 0229c982'
ExpectFail 'two potions' (Verdict ($good -replace 'x2 with', ' with') 20 $goods) 'without the number'
ExpectFail 'two potions' (Verdict ($good -replace '22.45\|traded\|link=1', '22.45|traded|link=0') 20 $goods) 'a name that cannot be clicked'
ExpectFail 'all the food' (Verdict ($good + '29.00|traded|link=1;text=Traded [Roasted Quail]x15 with Haversack.') 20 $goods) 'twice in the chat'
ExpectFail 'cursor' (Verdict ($good -replace '28.10\|cursor\|on=0', '28.10|cursor|on=1') 20 $goods) 'it hangs on the cursor'
ExpectSetup 'add-on' (Verdict ($good -replace 'what=give 22829 portrait1;done=1', 'what=give 22829 portrait1;done=0;why=not there') 20 $goods) 'no party bar'

# --- 6.510 a companion with full bags
$test = '6.510'
$good = @('0.00|ready|Almsgiver', '0.10|items|used=20;made=5', '0.10|cursor|on=0') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 16) + (Met 'here' 16.1 21) +
    '22.00|pressed|what=give 8952 portrait1;done=1' + '22.30|talk|kind=party;from=Packmule;language=;text=No room in my bags for that.' + (Met 'portrait' 21.1 26) + (Met 'friend' 26.1 27) +
    '28.00|pressed|what=give 8952 target;done=1' + '28.30|talk|kind=party;from=Packmule;language=;text=No room in my bags for that.' + (Met 'body' 27.1 32) + '32.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'says' (Verdict (Without $good '28.30|talk*')) 'silent the second time'
ExpectFail 'keep' (Verdict ($good + '23.00|items|used=0;made=5')) 'the food is gone'

# --- 6.511 the trade window
$test = '6.511'
$good = @('0.00|ready|Almsgiver', '0.10|items|used=20;made=1') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 16) + (Met 'here' 16.1 21) + (Met 'open' 21.1 24) +
    '25.00|pressed|what=give 8952 trade;done=1' + (Met 'offer' 24.1 28) + '28.50|pressed|what=CompanionPartyBarTradeAccept;done=1' + '28.90|talk|kind=party;from=Packmule;language=;text=No room in my bags for that.' + (Met 'refused' 28.1 32) +
    (Met 'bag' 32.1 35) + '36.00|pressed|what=pack 8952;done=1' + (Met 'packed' 35.1 39) + (Met 'other' 39.1 41) + (Met 'there' 41.1 46) + (Met 'again' 46.1 49) +
    '50.00|pressed|what=give 8952 trade;done=1' + '51.00|offered|name=Roasted Quail;count=5' + (Met 'second' 49.1 53) + '53.50|pressed|what=CompanionPartyBarTradeAccept;done=1' + '54.00|items|used=15;made=1' + (Met 'given' 53.1 57) + '57.10|done|hits=0'
$goods = "goods step=11 at=1 who=Packmule/20,Haversack/9`ngoods step=12 at=2 who=Packmule/20,Haversack/10"
Expect 'PASS' (Verdict $good 20 $goods) 'good record'
ExpectFail 'Packmule says' (Verdict (Without $good '*|talk|*') 20 $goods) 'nothing happens, as before'
ExpectFail 'not the bag' (Verdict ($good -replace 'name=Roasted Quail', 'name=Runecloth Bag') 20 $goods) 'the bag is in the window'
ExpectFail 'Haversack has' (Verdict ($good -replace 'used=15', 'used=20') 20 ($goods -replace '/10', '/9')) 'the trade fails'
ExpectFail 'still wear' (Verdict ($good -replace 'items\|used=15;made=1', 'items|used=15;made=0') 20 $goods) 'the bag went along'
. (Join-Path $PSScriptRoot 'chase.ps1')
if ((GoodsLine 2 ([pscustomobject]@{ now = 7; companions = @([pscustomobject]@{ name = 'Packmule'; items = 20 }, [pscustomobject]@{ name = 'Haversack'; items = 9 }) })) -ne 'goods step=2 at=7 who=Packmule/20,Haversack/9') { throw 'the line of what the companions carry' }
$cases++

# --- 6.501 a potion in need
$test = '6.501'
# Run 20261231-111202: one companion is the pet of the client and no member of a party, so its health is on the line 'pet', in percent.
$good = @('0.00|ready|Barkeep', '0.10|pet|name=none;health=0;max=0') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 16) + '16.50|pet|name=Swiller;health=100;max=2203' + (Met 'select' 16.1 17) +
    '22.00|ally|SWING_DAMAGE;spell=nil;by=Hulking Mountain Lion;to=Swiller;amount=48;crit=0' + (Met 'bitten' 17.1 22) + '200.00|pet|name=Swiller;health=36;max=2203' + '210.00|pet|name=Swiller;health=34;max=2203' +
    '210.20|ally|SPELL_HEAL;spell=Healing Potion;by=Swiller;to=Swiller;amount=320;crit=0' + '210.40|pet|name=Swiller;health=48;max=2203' + (Met 'drink' 22.1 210.3) + (Met 'after' 210.4 213.4) + '213.50|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'drinks a Healing Potion' (Verdict (Without ($good -replace '^210.3\|met\|', '262.1|timeout|' -replace 'health=48', 'health=20') '210.20*')) 'it never drinks'
ExpectFail 'only in need' (Verdict ($good -replace 'health=(36|34)', 'health=68')) 'a potion at two thirds of its health'

# --- 6.502 an elixir and food before the fight
$test = '6.502'
$good = @('0.00|ready|Provider') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 15) + (Met 'friend' 15.1 15.5) + '15.60|targetbuffs|of=Rucksack;names=Strength' + '19.80|targetbuffs|of=Rucksack;names=Strength/Food' +
    '29.90|targetbuffs|of=Rucksack;names=Strength/Food/Well Fed' + '30.20|targetbuffs|of=Rucksack;names=Strength/Well Fed' + (Met 'meal' 15.6 38) + '38.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'elixir' (Verdict ($good -replace 'names=Strength/', 'names=' -replace 'names=Strength$', 'names=')) 'no elixir'
ExpectFail 'Well Fed' (Verdict (Without (Without $good '29.90*') '30.20*')) 'it eats and nothing comes of it'
ExpectFail 'eats' (Verdict (Without (Without (Without $good '19.80*') '29.90*') '30.20*')) 'it does not eat'
ExpectFail 'ten seconds' (Verdict ($good + '21.00|targetbuffs|of=Rucksack;names=Strength/Food/Well Fed')) 'fed at the first bite'

# --- 6.503 and 6.504 better gear
$test = '6.503'
$good = @('0.00|ready|Provider', '0.10|items|used=1;made=1') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 15) + (Met 'here' 15.1 20) + (Met 'open' 20.1 23) + '23.50|pressed|what=give 2153 trade;done=1' + (Met 'vest' 23.1 27) +
    '27.50|pressed|what=CompanionPartyBarTradeAccept;done=1' + '27.90|items|used=0;made=1' + '28.00|chat|Rucksack puts on Polished Scale Vest.' + (Met 'worn' 27.1 32) + (Met 'again' 32.1 35) + '35.50|pressed|what=give 2870 trade;done=1' + (Met 'plate' 35.1 39) +
    '39.50|pressed|what=CompanionPartyBarTradeAccept;done=1' + '39.90|items|used=0;made=0' + '40.00|chat|Rucksack could use Shining Silver Breastplate, but it becomes soulbound. Choose Wear upgrades to allow it.' + (Met 'waits' 39.1 44) +
    '44.60|chat|Rucksack puts on Shining Silver Breastplate.' + (Met 'allowed' 44.1 48) + '48.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Polished Scale Vest' (Verdict (Without $good '28.00*')) 'the vest stays in the bag'
ExpectFail 'soulbound' (Verdict (Without $good '40.00*')) 'it says nothing'
ExpectFail 'without my leave' (Verdict ($good + '41.00|chat|Rucksack puts on Shining Silver Breastplate.')) 'it does not wait'
# Run 20261231-110622: the breastplate went on a third of a second after the leave.
$soon = (Without $good '44.60*') + '44.40|chat|Rucksack puts on Shining Silver Breastplate.'
Expect 'PASS' (Verdict $soon) 'on at once after the leave'
ExpectFail 'without my leave' (Verdict ($soon -replace '^44\.40', '43.90')) 'on just before the leave'
ExpectFail 'After my leave' (Verdict (Without $good '44.60*')) 'my leave does nothing'
ExpectSetup 'did not get' (Verdict ($good -replace 'used=0;made=1', 'used=1;made=1')) 'the trade failed'

# --- 6.505 the junk of a companion
$test = '6.505'
$good = @('0.00|ready|Provider', '0.10|money|copper=0') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 15) + (Met 'here' 15.1 18) + (Met 'npc' 18.1 19) + '20.00|window|name=merchant;by=Brother Danil;text=Brother Danil' + (Met 'talk' 19.1 20.1) +
    '20.10|chat|Rucksack sells 12 gray items for 26 silver 47 copper.' + (Met 'sold' 20.2 23.2) + '23.30|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'sells' (Verdict (Without $good '20.10*')) 'nothing is sold'
ExpectFail '26 silver' (Verdict ($good -replace '26 silver 47 copper', '1 silver')) 'too little'
ExpectFail 'My own money' (Verdict ($good + '21.00|money|copper=2647')) 'the money comes to me'

# --- 6.514 a companion after a new login
$test = '6.514'
$good = @('0.00|ready|Provider', '0.05|previous|character=Provider;pet=Rucksack;xp=nil;petfrom=812', '0.10|pet|name=none;health=0;max=0') + (Met 'load' 0.1 14) + (Met 'summon' 14.1 15) + '15.20|pet|name=Rucksack;health=100;max=872' +
    (Met 'here' 15.1 20) + '20.50|pocket|copper=2647;free=9' + (Met 'open' 20.1 24) + '24.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'breastplate' (Verdict ($good -replace 'max=872', 'max=812')) 'the breastplate is gone'
Expect 'INCONCLUSIVE' (Verdict ($good -replace 'max=872', 'max=1012')) 'health that has another cause'
ExpectFail '26 silver' (Verdict ($good -replace 'copper=2647', 'copper=0')) 'the money is gone'
ExpectSetup 'run 6.505 and 6.503' (Verdict ($good -replace 'character=Provider', 'character=Barkeep')) 'after another test'
ExpectSetup 'run 6.505 and 6.503' (Verdict ($good -replace 'petfrom=812', 'petfrom=nil')) 'after 6.505 only'
ExpectSetup 'did not open' (Verdict (Without $good '20.50*')) 'no window'

# --- 6.522 the action bars after Play
$test = '6.522'
# Run 20261231-173314: the watch had the name of another one, and the client keeps the name of the login.
if ("$observer" -notmatch 'fact\("buttons"' -or "$observer" -notmatch 'playing = function\(s\) return PlayerName') { throw 'the observer does not see who plays, or what stands on the bars' }
$cases++
$main = 'who=Playactor;names=1:Shadow Bolt/2:Demon Skin/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap'
$mage = 'who=Understudy;names=1:Fireball/2:Frostbolt'
$placed = "$mage/5:Arcane Intellect/9:Arcane Intellect"
$good = @('0.00|ready|Playactor', "0.10|buttons|$main") + (Met 'load' 0.1 14) + (Met 'summon' 14.1 15) + (Met 'here' 15.1 20) + "26.00|buttons|$mage" + (Met 'play' 20.1 26) + (Met 'mage' 26.1 31) +
    "31.50|buttons|$placed" + (Met 'place' 31.1 33) + "39.00|buttons|$main" + (Met 'return' 33.1 39) + (Met 'main' 39.1 44) + "50.00|buttons|$placed" + (Met 'again' 44.1 50) + (Met 'kept' 50.1 55) + "61.00|buttons|$main" + (Met 'end' 55.1 61) + (Met 'last' 61.1 66) + '66.10|done|hits=0'
Expect 'PASS' (Verdict $good 20 'SMSG_ACTION_BUTTONS') 'good record'
ExpectFail 'only the spells of the companion' (Verdict ($good -replace '^26.00.*', "26.00|buttons|$mage/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap") 20 'SMSG_ACTION_BUTTONS') 'D-107: the bars keep those of the main'
ExpectFail 'only the spells of the companion' (Verdict ($good -replace '^26.00.*', "26.00|buttons|$mage/3:?") 20 'SMSG_ACTION_BUTTONS') 'an empty button that counts as filled'
ExpectFail 'only my own spells' (Verdict ($good -replace '^39.00.*', "39.00|buttons|$main/9:Arcane Intellect") 20 'SMSG_ACTION_BUTTONS') 'D-107: the way back'
ExpectFail 'are still there' (Verdict ($good -replace '^50.00.*', "50.00|buttons|$mage") 20 'SMSG_ACTION_BUTTONS') 'what was placed is gone'
ExpectFail 'saves nothing' (Verdict $good 20 "SMSG_ACTION_BUTTONS`nCMSG_SET_ACTION_BUTTON") 'the client sends an empty button back'
Expect 'INCONCLUSIVE' (Verdict $good 20 '') 'without packets'
ExpectSetup 'was not placed' (Verdict (Without $good '31.50*') 20 'SMSG_ACTION_BUTTONS') 'the spell stays in the book'
ExpectSetup 'start bar' (Verdict ($good -replace '^0.10.*', '0.10|buttons|who=Playactor;names=1:Shadow Bolt') 20 'SMSG_ACTION_BUTTONS') 'another bar from the start'

# --- 6.526 the action bar after a journey to another continent
$test = '6.526'
$old = 'who=Rearranger;names=1:Shadow Bolt/2:Demon Skin/3:Immolate/4:Corruption/5:Curse of Weakness/6:Life Tap'
$new = 'who=Rearranger;names=1:Shadow Bolt/4:Corruption/5:Curse of Weakness/6:Life Tap/8:Demon Skin'
$good = @('0.00|ready|Rearranger', "0.10|buttons|$old") + (Met 'load' 0.1 14) + "14.50|buttons|$new" + (Met 'move' 14.1 16) + (Met 'home' 16.1 32) + (Met 'arrive' 32.1 37) + '37.10|done|hits=0'
Expect 'PASS' (Verdict $good 20 'CMSG_SET_ACTION_BUTTON') 'good record'
ExpectFail 'in its new place' (Verdict ($good + "33.00|buttons|$old/8:Demon Skin") 20 'CMSG_SET_ACTION_BUTTON') 'D-109: the bar of the login is back'
ExpectFail 'stays away' (Verdict ($good + "33.00|buttons|$old/8:Demon Skin") 20 'CMSG_SET_ACTION_BUTTON') 'D-109: and so is the one taken off'
ExpectFail 'where they were' (Verdict ($good + '33.00|buttons|who=Rearranger;names=1:Shadow Bolt/8:Demon Skin') 20 'CMSG_SET_ACTION_BUTTON') 'others are lost'
ExpectSetup 'were not moved' (Verdict (Without $good '14.50*') 20 'SMSG_ACTION_BUTTONS') 'nothing was moved'
$stuck = @('0.00|ready|Rearranger', "0.10|buttons|$old") + (Met 'load' 0.1 14) + "14.50|buttons|$new" + (Met 'move' 14.1 16) + (Late 'home' 16.1 91) + '91.10|setup|the stone did not bring me home' + '91.20|done|hits=0'
ExpectSetup 'did not bring me home' (Verdict $stuck 20 'CMSG_SET_ACTION_BUTTON') 'the stone does not work'

# --- 6.507 Well Fed for the player
$test = '6.507'
$good = @('0.00|ready|Provider', '0.10|stats|stamina=113;spirit=50', '0.10|buffs|names=') + (Met 'load' 0.1 14) + '15.00|buffs|names=Food' + '25.10|buffs|names=Food/Well Fed' + '25.10|stats|stamina=143;spirit=72' + (Met 'meal' 14.1 30) + '30.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'Well Fed' (Verdict (Without $good '25.10*')) 'nothing after the meal'
ExpectFail '22 spirit' (Verdict ($good -replace 'spirit=72', 'spirit=70')) 'without the tenth more that a human has'
ExpectFail '22 spirit' (Verdict ($good -replace 'spirit=72', 'spirit=50')) 'only the first half of the buff, as in fd09b169'
ExpectFail 'ten seconds' (Verdict ($good + '17.00|buffs|names=Food/Well Fed')) 'too early'
ExpectSetup 'did not eat' (Verdict (Without (Without $good '15.00*') '25.10*')) 'no food'
# Run 20261231-111012: the test asked for 'buffs', which the observer does not know, and so no meal was seen.
$known = @([regex]::Matches("$observer", '\bwatch\.(\w+)') | ForEach-Object { $_.Groups[1].Value })
foreach ($path in Get-ChildItem (Join-Path $PSScriptRoot 'tests\*.ps1')) {
    $plan = & $path.FullName
    # Run 20261231-112507: 6.496 waited for periodic damage, which the observer only writes when it is asked to.
    foreach ($step in $plan.Steps) {
        if ("$($step.Observe.kind)" -notmatch '^SPELL_PERIODIC_DAMAGE') { continue }
        if (!$plan.Watch[$(if ($step.Observe.cond -eq 'ally') { 'allyPeriodic' } else { 'periodic' })]) { throw "$($path.BaseName) waits for periodic damage and does not ask for it" }
    }
    foreach ($key in $plan.Watch.Keys) { if ($known -notcontains $key) { throw "$($path.BaseName) watches '$key', which the observer does not know" } }
    $cases++
}

# --- 6.512b blows through a floor
$test = '6.512b'
$good = @('0.00|ready|Bilgerat', '0.10|combat|on=1', '0.10|own|health=9000') + (Met 'load' 0.1 6) + '9.00|combat|on=0' + (Met 'stay' 6.1 40) + '40.10|done|hits=0'
$up = "above step=0 at=1000 who=Mr. Smite/8.4,Defias Squallshaper/8.3`nabove step=1 at=9000 who=Mr. Smite/8.4`nabove step=1 at=39000 who="
Expect 'PASS' (Verdict $good 20 $up) 'good record'
$blow = '20.00|log|SWING_DAMAGE;spell=Attack;by=Mr. Smite;to=Bilgerat;amount=140;crit=0'
ExpectFail 'through the floor' (Verdict ($good + $blow) 20 $up) 'a blow from eight yards higher'
Expect 'INCONCLUSIVE' (Verdict ($good + $blow) 20 ($up -replace 'at=9000 who=Mr. Smite/8.4', 'at=9000 who=Mr. Smite/0.3')) 'a blow of somebody who came down'
ExpectFail 'give up' (Verdict $good 20 ($up -replace 'at=39000 who=', 'at=39000 who=Mr. Smite/8.4')) 'he stands above for ever'
Expect 'PASS' (Verdict $good 20 ($up -replace 'at=39000 who=', 'at=39000 who=Mr. Smite/0.4')) 'he came down and misses'
ExpectSetup 'nobody above' (Verdict ($good -replace 'combat\|on=1', 'combat|on=0') 20 '') 'nobody saw the player'
. (Join-Path $PSScriptRoot 'chase.ps1')
$place = [pscustomobject]@{ now = 5; z = 11.9; attackers = @([pscustomobject]@{ name = 'Mr. Smite'; z = 20.3 }, [pscustomobject]@{ name = 'Defias Pirate'; z = 11.2 }) }
if ((AboveLine 1 $place) -ne 'above step=1 at=5 who=Mr. Smite/8.4,Defias Pirate/-0.7') { throw "the line of who is above: $(AboveLine 1 $place)" }
$cases++

# --- 6.500 the imp of a trainer
$test = '6.500'
$good = @('0.00|ready|Newling', '0.10|own|health=70', '0.10|combat|on=0', '0.10|regard|name=none;level=0;side=0;prey=0') + (Met 'load' 0.1 14) + (Met 'imp' 14.1 15) +
    '15.00|regard|name=Imp Minion;level=8;side=5;prey=0' + (Met 'beside' 15.1 50) + '50.10|done|hits=0'
Expect 'PASS' (Verdict $good) 'good record'
ExpectFail 'friend' (Verdict ($good -replace 'side=5;prey=0', 'side=2;prey=1')) 'the imp of D-97'
ExpectFail 'level' (Verdict ($good -replace 'level=8', 'level=46')) 'the level of its template'
ExpectFail 'leaves me alone' (Verdict ($good + '30.00|log|SPELL_DAMAGE;spell=Firebolt;by=Imp Minion;to=Newling;amount=70;crit=0')) 'it attacks'
ExpectFail 'leaves me alone' (Verdict ($good + '30.00|combat|on=1')) 'a fight'
ExpectSetup 'no Imp Minion' (Verdict (@('0.00|ready|Newling', '0.10|own|health=70') + (Met 'load' 0.1 14) + (Late 'imp' 14.1 60) + '60.00|setup|no Imp Minion near the trainer')) 'no imp'
if (!("$observer" -match 'fact\("regard"')) { throw 'the observer does not look at the side of a target' }
$cases++

# A step with Toward goes after an enemy that walks, or after the companion that strikes it (9.10 and 7.7, 30 December).
$place = [pscustomobject]@{ x = 10; y = 10; o = 0
    attackers = @([pscustomobject]@{ name = 'Scarlet Monk'; x = 12; y = 10 }, [pscustomobject]@{ name = 'She'; x = 40; y = 10 }, [pscustomobject]@{ name = 'She'; x = 10; y = 25 })
    companions = @([pscustomobject]@{ name = 'Verger'; x = 10; y = 30 }, [pscustomobject]@{ name = 'Asleep'; x = $null }) }
$go = TowardMove $place @('She', 'Verger')
if ($go.Turn -ne 'A:500' -or $go.Walk -ne 'W:1714' -or $go.Far -ne 15) { throw "not to the nearest one: $($go.Turn) $($go.Walk) $($go.Far)" }
$place.attackers = @($place.attackers[0])
if ((TowardMove $place @('She', 'Verger')).Far -ne 20) { throw 'not after the companion that strikes her' }
$place.companions[0].x = 13; $place.companions[0].y = 10.5
$go = TowardMove $place @('She', 'Verger')
if ($go.Turn -or $go.Walk) { throw "it walks through the one it already stands beside: $($go.Turn) $($go.Walk)" }
$place.o = 3.1
if (!(TowardMove $place @('She', 'Verger')).Turn) { throw 'it stands with its back to her' }
if (TowardMove $place @('Nobody', 'Asleep')) { throw 'a way to nobody' }
# In round 31 the altar stood between the paladin and Whitemane: ninety seconds against it, and not one blow on her (run 20261231-105231).
foreach ($half in 0.0, 2.5, 4.0) {
    $me = [pscustomobject]@{ x = 0.0; y = 0.0; o = 0.0; attackers = @([pscustomobject]@{ name = 'She'; x = 8.0; y = 0.5 }) }; $try = $null; $moves = 0
    $go = { param($angle, $yards) for ($i = 0; $i -lt $yards * 10; $i++) { $x = $me.x + [math]::Cos($angle) / 10; $y = $me.y + [math]::Sin($angle) / 10; if (($me.x -lt 3) -ne ($x -lt 3) -and [math]::Abs($y) -lt $half) { break }; $me.x = $x; $me.y = $y } }
    while (($move = TowardMove $me @('She')).Walk) {
        if (++$moves -gt 20) { throw "an altar of $($half * 2) yards keeps it from her: at $($me.x), $($me.y)" }
        $try = RouteTry $try 0 $move.Far; $aside = TowardAside $try
        if ($move.Turn) { $me.o += $(if ($move.Turn[0] -eq 'A') { 1 } else { -1 }) * [int] ($move.Turn -split ':')[1] / 1000 * [math]::PI }
        if ($aside) { & $go ($me.o + $(if ($aside[0] -eq 'Q') { 1 } else { -1 }) * [math]::PI / 2) ([int] ($aside -split ':')[1] / 1000 * 7) }
        & $go $me.o ([int] ($move.Walk -split ':')[1] / 1000 * 7)
    }
    if (!$half -and $moves -ne 1) { throw 'nothing in the way, and still a detour' }
    $cases++
}
if ("$runner" -notmatch 'TowardAside') { throw 'the runner walks against an altar without end' }
# In round 32 a step with "moving" kept the picture back for which the runner waits before it presses the key (6.462, 31 December).
$way = @(@{ Observe = @{ name = 'load' } }, @{ Observe = @{ name = 'there'; moving = 4 } }, @{ Observe = @{ name = 'back'; moving = $true } }, @{ Observe = @{ name = 'end' } })
$seen = (0..7 | ForEach-Object { StepsOver $_ $way }) -join ' '
if ($seen -ne '0 1 1 2 2 3 4 4') { throw "steps over after 0 to 7 pictures: $seen" }
if ("$runner" -notmatch 'StepsOver') { throw 'the runner takes the picture of the walk for the end of a step' }
if ("$observer" -match 'not early' -or "$observer" -notmatch 'not shown and 2 or 1') { throw 'the observer keeps a picture back until the character walks' }
$cases += 3
if (TowardMove ([pscustomobject]@{ x = 1; y = 1; o = 0 }) @('She')) { throw 'a world that names no attackers' }
$cases += 6

# The runner loads these into one scope: of two functions with one name the last one wins (6.409, 27 December).
$loaded = 'run-client-test.ps1', 'two-clients.ps1', 'navigation.ps1', 'tick-errors.ps1', 'blows.ps1', 'facing.ps1', 'pace.ps1', 'company.ps1', 'route.ps1', 'chase.ps1', 'talk.ps1', 'others.ps1', 'building-files.ps1'
$twice = @($loaded | ForEach-Object { Select-String -LiteralPath (Join-Path $PSScriptRoot $_) -Pattern '^function ([\w-]+)' } | ForEach-Object { $_.Matches[0].Groups[1].Value } | Group-Object | Where-Object Count -gt 1)
if ($twice.Count) { throw "two functions of the runner have one name: $($twice.Name -join ', ')" }

Remove-Item -LiteralPath $file
"ok, $cases cases"
