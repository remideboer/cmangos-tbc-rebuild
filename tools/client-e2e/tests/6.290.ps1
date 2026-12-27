# 6.290 A warrior as companion uses Execute on an enemy below 20 percent, and that takes all its rage.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Shiv'; NeedsCommit = '8900e962'
    Seconds = 220
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Execute'; F7 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = 'Execute'; petMana = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Execute'; seconds = 40; setup = 'the companion did not strike' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'execute'; cond = 'ally'; kind = 'SPELL_DAMAGE;spell=Execute'; by = 'by=Execute'; seconds = 120 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'An enemy that dies of it: the dummy does not die'
    Judge = {
        $low = First @(Lines 'enemy' | Where-Object { $_.F.health -gt 0 -and $_.F.health -lt 20 })
        $blow = First (Lines 'ally' 'SPELL_DAMAGE;spell=Execute', 'by=Execute')
        Check 'It uses Execute on a weak enemy' $(if ($blow) { $blow.F.amount -gt 0 } elseif ($low -and $finished.At - $low.At -gt 15) { $false }) "$($blow.F.amount)"
        if (!$blow) { return }
        # Execute can come a tenth of a second after the blow that made the enemy weak; its own damage shows only later.
        $health = (Held 'enemy' ($blow.At - 0.03)).F.health
        Check 'Not before 20 percent' $(if ($null -ne $health) { $health -le 20 }) "$health%"
        $had = (Held 'petmana' ($blow.At - 0.3)).F.now
        $left = @(Lines 'petmana' | Where-Object { $_.At -ge $blow.At - 0.3 -and $_.At -le $blow.At + 0.7 } | ForEach-Object { $_.F.now }) | Measure-Object -Minimum
        Check 'Its rage is gone' $(if ($had -ge 10) { [bool] $left.Count -and $left.Minimum -le 5 }) "$had to $($left.Minimum)"
    }
}
