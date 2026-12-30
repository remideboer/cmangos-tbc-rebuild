# Compares one record of the observer with the expectation of a test definition. No game or window needed.
param(
    [string] $Test = '2.1',
    [Parameter(Mandatory)] [string] $Record,
    [Parameter(Mandatory)] [string] $RunId,
    [int] $UsableBelow = 20, # test 2.1; another value proves that the evaluation can fail
    [string] $Packets = '',
    [string] $Setup = '', # reason from the runner why the test could not be done
    [int] $TickErrors = 0 # ticks that the world broke off during the run
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'facing.ps1')
. (Join-Path $PSScriptRoot 'company.ps1')
. (Join-Path $PSScriptRoot 'talk.ps1')
. (Join-Path $PSScriptRoot 'chase.ps1')
. (Join-Path $PSScriptRoot 'building-files.ps1')
$definition = & (Join-Path $PSScriptRoot "tests\$Test.ps1")
$text = Get-Content -LiteralPath $Record -Raw
$checks = New-Object System.Collections.ArrayList
# $ok: true, false, or null when the record cannot tell.
function Check([string] $name, $ok, [string] $seen) {
    $result = if ($null -eq $ok) { 'inconclusive' } elseif ($ok) { 'pass' } else { 'fail' }
    [void] $checks.Add([pscustomobject]@{ Check = $name; Result = $result; Seen = $seen })
}
# Lines of one kind that contain all texts, oldest first.
function Lines([string] $kind, [string[]] $with = @()) {
    @($lines | Where-Object { $line = $_; $line.Kind -eq $kind -and !@($with | Where-Object { !$line.Text.Contains($_) }).Count })
}
function First([object[]] $found) { if ($found.Count) { $found[0] } }
function Last([object[]] $found) { if ($found.Count) { $found[-1] } }

# The aura or stance buttons above the action bar: the stock client has ten, and one more gives a Lua error.
function CheckForms {
    $forms = Last (Lines 'forms')
    $names = @(if ($forms) { $forms.F.names -split '/' })
    $twice = @($names | Group-Object | Where-Object Count -gt 1 | ForEach-Object { "$($_.Count) x $($_.Name)" })
    Check 'Every aura is only once on the bar' $(if ($forms) { !$twice.Count }) ($twice -join ', ')
    Check 'At most 10 auras' $(if ($forms) { $forms.F.count -le 10 }) "$($forms.F.count)"
}

# The first moment that a list of auras holds the name, and the first later one without it.
function Carried([string] $kind, [string] $aura) {
    $states = @(Lines $kind)
    $on = First @($states | Where-Object { ($_.F.names -split '/') -contains $aura })
    if ($on) {
        $off = First @($states | Where-Object { $_.At -gt $on.At -and ($_.F.names -split '/') -notcontains $aura })
        [pscustomobject]@{ From = $on.At; To = $(if ($off) { $off.At }) }
    }
}
# The runs of the own cast bar: one spell, and how its end moves.
function BarRuns {
    $run = $null
    foreach ($line in Lines 'bars') {
        if ($line.F.spell -eq 'none') { if ($run) { $run.To = $line.At; $run; $run = $null }; continue }
        $end = $line.F.ends / 100.0
        if (!$run -or $run.Spell -ne $line.F.spell -or $end -gt $run.End + 1.5) {
            if ($run) { $run.To = $line.At; $run }
            $run = [pscustomobject]@{ Spell = $line.F.spell; From = $line.At; To = $null; Start = $end; End = $end; Moves = @() }
        } elseif ([math]::Abs($end - $run.End) -gt 0.1) {
            $run.Moves += [pscustomobject]@{ At = $line.At; By = $end - $run.End }; $run.End = $end
        }
    }
    if ($run) { $run }
}
# The mana on the own bar just before a cast was done, less that just after it.
function ManaSpent([double] $at) {
    $before = Last @(Lines 'rage' | Where-Object At -le ($at - 0.25)); $after = Last @(Lines 'rage' | Where-Object At -le ($at + 0.6))
    if ($before -and $after) { $before.F.now - $after.F.now }
}
# What .threat said about the player, oldest first.
function Threats {
    @(foreach ($line in Lines 'chat' '. You ') { if ($line.Text -match '^\d+\. You (\d+) ') { [pscustomobject]@{ At = $line.At; Value = [int] $Matches[1] } } })
}
# When a step of the script began and ended, and whether what it waited for came.
function Step([string] $name) {
    $begin = First @(Lines 'step' | Where-Object Text -eq $name)
    $end = First @($lines | Where-Object { $_.Kind -in 'met', 'timeout' -and $_.Text -eq $name })
    if ($begin -and $end) { [pscustomobject]@{ From = $begin.At; To = $end.At; Met = $end.Kind -eq 'met' } }
}
# What a fact was at a moment: the last line of its kind until then.
function Held([string] $kind, [double] $at) { Last @(Lines $kind | Where-Object At -le $at) }
# Every time that a list of auras holds the name; To is empty when it lasts to the end.
function Spans([string] $kind, [string] $aura) {
    $run = $null
    foreach ($line in Lines $kind) {
        $on = ($line.F.names -split '/') -contains $aura
        if ($on -and !$run) { $run = [pscustomobject]@{ From = $line.At; To = $null } }
        elseif (!$on -and $run) { $run.To = $line.At; $run; $run = $null }
    }
    if ($run) { $run }
}
# Damage of the character on others between two moments; only of one spell when given.
function Dealt([double] $from, [double] $to, [string] $spell = '') {
    $me = $definition.Character
    [int] (@(Lines 'log' "by=$me", "spell=$spell" | Where-Object { $_.Text -match '^(SWING|SPELL)_DAMAGE' -and $_.F.to -ne $me -and $_.At -gt $from -and $_.At -le $to } | ForEach-Object { $_.F.amount }) | Measure-Object -Sum).Sum
}
# Whether those who fought at the end of step $from are beside the player during $to, by what the world says; dead players prove nothing.
function CheckFollowed([string] $from, [string] $to) {
    $all = @(Followed $Packets $definition.Steps $from $to)
    $told = ($all | ForEach-Object { '{0}: {1}, still {2:0.0} s, {3:0.0} from the floor' -f $_.Name, $(if ($null -ne $_.Least) { '{0:0.0} yards' -f $_.Least } else { 'gone' }), $_.Still, $_.Off }) -join '; '
    $over = (Step $to).To # what happens after the way says nothing about it
    $dead = @(Lines 'life' 'state=dead' | Where-Object { !$over -or $_.At -le $over }).Count -gt 0
    $here = @($all | Where-Object { $null -ne $_.Least -and $_.Least -le 6 })
    Check 'They come along to the end of the way' $(if ($here.Count) { $true } elseif ($all.Count -and !$dead) { $false }) $(if ($told) { $told } else { 'nobody was after the player' })
    if (!$all.Count) { return }
    Check 'and none is stuck on the way' $(if ($dead) { $null } elseif (@($all | Where-Object Still -ge 4).Count) { $false } elseif ($here.Count) { $true }) $told
    Check 'and none floats or sinks, as the world has it' $(if (@($all | Where-Object { [math]::Abs($_.Off) -gt 1.5 }).Count) { $false } elseif ($here.Count) { $true }) $told
}
# Another attacker spoils what is measured on the one enemy.
function OtherAttacker([string] $enemy) {
    $me = $definition.Character
    $other = First @(Lines 'log' | Where-Object { $_.F.to -eq $me -and $_.F.by -ne $me -and $_.F.by -ne $enemy -and $_.Text -match '^(SWING|SPELL)_(DAMAGE|MISSED)' })
    if ($other) { "$($other.F.by) attacked too" }
}
# A button that lights up after a dodge (causes), goes out by itself, and goes out after use.
function CheckReactive([object[]] $causes, [string] $spell, [switch] $Stays) {
    $states = @(Lines 'button')
    $cause = First $causes
    $before = @($states | Where-Object { !$cause -or $_.At -lt $cause.At - 0.2 })
    # Without rage a button is dark as well, and that proves nothing.
    $grey = @($before | Where-Object { $_.F.lit -eq 0 -and $_.F.power -eq 0 })
    Check 'Button dark before' $(if (@($before | Where-Object { $_.F.lit -eq 1 }).Count) { $false } elseif ($grey.Count) { $true }) (($before | ForEach-Object Text | Select-Object -Unique) -join ' -> ')
    $lit = First @($states | Where-Object { $cause -and $_.F.lit -eq 1 -and $_.At -ge $cause.At - 0.2 })
    $poor = $cause -and @($states | Where-Object { $_.F.power -eq 1 -and $_.At -ge $cause.At - 0.2 -and (!$lit -or $_.At -lt $lit.At) }).Count
    Check 'Button lights up' $(if ($lit -and $lit.At - $cause.At -le 1) { $true } elseif ($cause -and !$poor) { $false }) $(if ($poor) { 'not enough rage' } elseif ($lit) { '{0:0.0} s after "{1}"' -f ($lit.At - $cause.At), $cause.Text } else { 'never' })
    $used = First (Lines 'log' 'SPELL_', "spell=$spell", "by=$($definition.Character)")
    # Reactives.java WINDOW_MS = 4 s, like CMaNGOS; each new dodge starts it again.
    $out = @(foreach ($state in $states) {
        $last = Last @($causes | Where-Object At -le $state.At)
        if ($state.F.lit -eq 0 -and $state.F.power -eq 0 -and $last -and $lit -and $state.At -gt $lit.At -and (!$used -or $state.At -lt $used.At - 0.3)) { $state.At - $last.At }
    })
    # Lit for more than 6 seconds without a new dodge.
    $moments = @(@($causes | Where-Object { !$used -or $_.At -le $used.At } | ForEach-Object At) + $(if ($used) { $used.At } elseif ($finished) { $finished.At }))
    $stuck = $lit -and !$out.Count -and @(for ($i = 1; $i -lt $moments.Count; $i++) { if ($moments[$i] - $moments[$i - 1] -gt 6) { 1 } }).Count
    Check 'Button goes out by itself after 4 to 5 s' $(if ($out.Count) { $out[0] -ge 3.3 -and $out[0] -le 5.6 } elseif ($stuck) { $false }) $(if ($out.Count) { '{0:0.0} s after the last one' -f $out[0] } else { 'not seen' })
    $hit = $used -and $used.Text -like 'SPELL_DAMAGE*'
    Check "$spell hits" $(if ($hit) { $true } elseif (!$used -and $timeouts -contains 'use') { $false }) $(if ($used) { $used.Text } else { 'not used' })
    $last = Last @($causes | Where-Object { $used -and $_.At -le $used.At })
    $dark = First @($states | Where-Object { $hit -and $_.At -ge $used.At - 0.3 -and $_.F.lit -eq 0 -and $_.F.power -eq 0 })
    # CMaNGOS: only the 4 seconds end the state of Revenge, using it does not.
    if ($Stays) {
        $off = First @($states | Where-Object { $hit -and $_.At -gt $used.At - 0.3 -and $_.F.lit -eq 0 -and $_.F.power -eq 0 })
        $end = if ($off) { $off.At } elseif ($finished) { $finished.At }
        $last = Last @($causes | Where-Object { $hit -and $_.At -le $end })
        $time = if ($last) { $end - $last.At }
        Check 'Button stays lit after use, until its 4 seconds are over' $(if (!$hit -or !$last) { $null } elseif ($off) { $time -ge 3.3 -and $time -le 5.6 } elseif ($time -gt 5.6) { $false }) $(if ($off) { '{0:0.0} s after use, {1:0.0} s after the last one' -f ($off.At - $used.At), $time } elseif ($hit) { 'still lit' })
        return
    }
    $again = @($causes | Where-Object { $hit -and $_.At -gt $used.At -and (!$dark -or $_.At -le $dark.At) }).Count
    # Only when it is dark before the time that would have put it out anyway.
    Check 'Button goes out after use' $(if ($again -or !$hit -or !$last) { $null } elseif ($dark) { $dark.At - $used.At -le 1 -and $dark.At - $last.At -lt 3.8 } else { $false }) $(if ($dark) { '{0:0.0} s after use' -f ($dark.At - $used.At) } elseif ($hit) { 'still lit' })
}
# What the world said of the companions during a step; see company.ps1.
function Company([string] $name) { CompanyIn $Packets $definition.Steps $name }
# Whether somebody follows without stopping and shooting forward, on a way there and a way back.
function KeepsPace([string] $label, [string] $who, [string[]] $names) {
    $ways = @($names | ForEach-Object { Evenly $Packets $definition.Steps $_ $who } | Where-Object { $_ })
    $bad = @($ways | Where-Object { $_.Still -ge 0.5 -or $_.Odd -gt 0.1 })
    $enough = $ways.Count -eq $names.Count -and @($ways | Where-Object { $_.Pieces -lt 20 }).Count -eq 0
    $text = ($ways | ForEach-Object { '{0:0.0} yards a second, another speed in {1:0}% of {2} looks, still for {3:0.0} s at most' -f $_.Speed, (100 * $_.Odd), $_.Pieces, $_.Still }) -join '; '
    Check $label $(if ($enough) { !$bad.Count }) $(if ($text) { $text } else { 'the world told no places' })
}
# How many yards the character went back at most on a way in one direction. A server that corrects it makes it jump back.
function FellBack([double] $from, [double] $to, [double] $wide, [double] $high) {
    $path = @(Lines 'position' | Where-Object { $_.At -ge $from -and $_.At -le $to })
    if ($path.Count -lt 2) { return 0 }
    $x = ($path[-1].F.x - $path[0].F.x) * $wide / 1e6; $y = ($path[-1].F.y - $path[0].F.y) * $high / 1e6; $long = [math]::Sqrt($x * $x + $y * $y)
    if (!$long) { return 0 }
    $most = 0.0; $back = 0.0
    foreach ($p in $path) {
        $at = (($p.F.x - $path[0].F.x) * $wide / 1e6 * $x + ($p.F.y - $path[0].F.y) * $high / 1e6 * $y) / $long
        $most = [math]::Max($most, $at); $back = [math]::Max($back, $most - $at)
    }
    $back
}
# Highest speed in yards per second between two moments; stops between two key presses do not count.
function PeakSpeed([double] $from, [double] $to, [double] $wide, [double] $high) {
    $path = @(Lines 'position' | Where-Object { $_.At -ge $from -and $_.At -le $to })
    $peak = 0.0; $j = 0
    for ($i = 0; $i -lt $path.Count; $i++) {
        while ($j -lt $path.Count -and $path[$j].At - $path[$i].At -lt 0.35) { $j++ }
        if ($j -ge $path.Count) { break }
        $yards = [math]::Sqrt([math]::Pow(($path[$j].F.x - $path[$i].F.x) * $wide / 1e6, 2) + [math]::Pow(($path[$j].F.y - $path[$i].F.y) * $high / 1e6, 2))
        $peak = [math]::Max($peak, $yards / ($path[$j].At - $path[$i].At))
    }
    $peak
}

$lines = @()
if ($text -notmatch [regex]::Escape("`"$RunId`"")) {
    # The client stopped too early or another character entered: nothing is known about the ability.
    if (!$Setup) { $Setup = 'the record belongs to another run' }
} else {
    $lines = @([regex]::Matches($text, '"(-?[\d.]+)\|([\w-]+)\|([^"]*)"') | ForEach-Object {
        $f = @{}
        foreach ($m in [regex]::Matches($_.Groups[3].Value, '(\w+)=([^;]*)')) {
            $value = $m.Groups[2].Value
            $f[$m.Groups[1].Value] = if ($value -match '^-?\d{1,9}$') { [int] $value } else { $value }
        }
        [pscustomobject]@{ At = [double]::Parse($_.Groups[1].Value, [cultureinfo]::InvariantCulture)
            Kind = $_.Groups[2].Value; Text = $_.Groups[3].Value; F = $f }
    })
    $finished = First (Lines 'done')
    $timeouts = @(Lines 'timeout' | ForEach-Object Text)
    # First whether the test could be done at all; that is no verdict about the ability.
    $said = First (Lines 'setup')
    # Only an error of the add-on itself: after it the record has holes. Those of the client are reported beside the verdict.
    $broken = First @($lines | Where-Object { $_.Kind -eq 'lua' -and $_.Text -match '(ClientE2E|Windows)\.lua' })
    if (!$Setup -and $broken) { $Setup = "the add-on broke: $($broken.Text)" }
    if (!$Setup -and $said) { $Setup = $said.Text }
    if (!$Setup -and $definition.Problem) { $Setup = [string] (. $definition.Problem) }
    # A test with Ticks is about that itself.
    if (!$Setup -and $TickErrors -and !$definition.Ticks) { $Setup = "the server broke off $TickErrors ticks" }
    . $definition.Judge
    # Run 20261227-062818 of 6.287: the strike missed, nothing was judged, and only the packet of the cast was left to pass.
    if (!$checks.Count) { Check 'Something was judged' $null 'what the test is about did not happen' }
    # Run 20261228-212927 of 7.7 passed on its first check: the script had stopped before the rest.
    $halt = Last @($lines | Where-Object Kind -eq 'timeout')
    if ($halt -and $checks.Result -notcontains 'fail' -and $definition.Steps.Count -and "$($halt.Text)" -ne $definition.Steps[-1].Observe.name) { Check 'The script came to its end' $null "it stopped at '$($halt.Text)'" }
    if ($definition.Ticks) { Check 'The server breaks off no tick' ($TickErrors -eq 0) "$TickErrors in world.log" }
    # A test about the spell of an enemy casts nothing itself.
    if ($Packets -and $definition.Casts -ne $false) { Check 'Server received the cast' ($Packets -match 'CMSG_CAST_SPELL') 'recent_packets' }
}
# Blows that were lost because the player looked the other way to the end say nothing about the ability. One or two can be chance.
$away = if ($lines.Count) { WrongWay $lines $definition.Character }
if ($away -and !$Setup -and $definition.Facing -ne $false -and $away.Since -ge 3 -and $checks.Result -contains 'fail') {
    $Setup = "the player faced the wrong way: $($away.Since) blows or spells were lost and none arrived after that"
}
$verdict = if ($Setup) { 'INCONCLUSIVE' } elseif ($checks.Result -contains 'fail') { 'FAIL' } elseif ($checks.Result -contains 'inconclusive') { 'INCONCLUSIVE' } else { 'PASS' }
[pscustomobject]@{ Verdict = $verdict; Setup = $Setup; Checks = $checks; NotProven = $definition.NotProven; WrongWay = $(if ($away) { $away.All } else { 0 }); NoSight = [string] (NoSight $lines)
    LuaErrors = @($lines | Where-Object Kind -eq 'lua' | ForEach-Object Text) }
