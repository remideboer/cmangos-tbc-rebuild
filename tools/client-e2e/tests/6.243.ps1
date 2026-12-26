# 6.243 Cyclone holds an enemy for 6, 3 and 1.5 seconds, then not at all, and after a while for 6 again.
$enemy = 'Theramore Combat Dummy'
# A cast of 1.5 seconds. The next press comes only after the debuff would be there.
$cast = @{ Keys = @('0'); Every = 2800 }; $on = @{ cond = 'debuff'; who = 'target'; spell = 'Cyclone'; seconds = 14 }
$rest = @{ Keys = @() }; $off = @{ cond = 'clean'; who = 'target'; spell = 'Cyclone'; seconds = 10 }
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '0cd5583a'
    Seconds = 160
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F5 = '/cancelform' }
    Watch = @{ log = $true; marks = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 10; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        $cast + @{ Observe = $on + @{ name = 'first'; setup = 'Cyclone did not land' } }
        $rest + @{ Observe = $off + @{ name = 'first ends' } }
        $cast + @{ Observe = $on + @{ name = 'second' } }
        $rest + @{ Observe = $off + @{ name = 'second ends' } }
        $cast + @{ Observe = $on + @{ name = 'third' } }
        $rest + @{ Observe = $off + @{ name = 'third ends' } }
        $cast + @{ Observe = @{ name = 'immune'; cond = 'log'; kind = 'SPELL_MISSED;spell=Cyclone'; how = 'how=IMMUNE'; seconds = 14 } }
        # Fifteen seconds after the last one ended it begins again.
        @{ Keys = @(); Observe = @{ name = 'pause'; cond = 'wait'; wait = 20; seconds = 22 } }
        $cast + @{ Observe = $on + @{ name = 'anew' } }
        $rest + @{ Observe = $off + @{ name = 'anew ends' } }
    )
    NotProven = 'That nothing harms or heals the dummy meanwhile', 'Another druid'
    Problem = {
        $lost = First @(Lines 'log' 'SPELL_MISSED;spell=Cyclone' | Where-Object { $_.F.how -ne 'IMMUNE' })
        if ($lost -and $timeouts.Count) { "Cyclone missed ($($lost.F.how))" }
    }
    Judge = {
        $times = @(Spans 'marks' 'Cyclone' | ForEach-Object { if ($_.To) { $_.To - $_.From } })
        $want = 6, 3, 1.5
        for ($i = 0; $i -lt 3; $i++) {
            Check "Cyclone $($i + 1) lasts $($want[$i]) seconds" $(if ($times.Count -gt $i) { [math]::Abs($times[$i] - $want[$i]) -le 0.6 } elseif ($timeouts.Count) { $false }) $(if ($times.Count -gt $i) { '{0:0.0} s' -f $times[$i] } else { 'not seen' })
        }
        $immune = Step 'immune'
        Check 'The fourth finds the dummy immune' $(if ($immune) { $immune.Met }) "$((Last (Lines 'log' 'SPELL_MISSED;spell=Cyclone')).Text)"
        Check 'After 20 seconds it lasts 6 again' $(if ($immune.Met -and $times.Count -ge 4) { [math]::Abs($times[3] - 6) -le 0.6 } elseif ($timeouts -contains 'anew') { $false }) $(if ($times.Count -ge 4) { '{0:0.0} s' -f $times[3] })
    }
}
