# 6.275 The talents of a companion work too: a critical fire spell of the mage leaves Ignite.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Captain'; NeedsCommit = '3cd9f971'
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Pyrene'; F8 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; marks = $true; ally = 'Pyrene'; allyPeriodic = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'fire'; cond = 'ally'; kind = 'SPELL_DAMAGE'; by = 'by=Pyrene'; seconds = 25; setup = 'the companion did not cast' } }
        @{ Keys = @(); Observe = @{ name = 'ignite'; cond = 'debuff'; who = 'target'; spell = 'Ignite'; seconds = 80 } }
        @{ Keys = @(); Observe = @{ name = 'ticks'; cond = 'ally'; kind = 'SPELL_PERIODIC_DAMAGE;spell=Ignite'; by = 'by=Pyrene'; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'XP and loot when an enemy dies of it: a dummy does not die'
    Judge = {
        $ignite = Step 'ignite'; $ticks = Step 'ticks'
        if (!$ignite) { return }
        $crit = First @(Lines 'ally' 'SPELL_DAMAGE', 'by=Pyrene', 'crit=1')
        $casts = @(Lines 'ally' 'SPELL_DAMAGE', 'by=Pyrene').Count
        Check 'A critical fire spell leaves Ignite' $(if ($ignite.Met) { [bool] $crit } elseif ($crit -and $crit.At -lt $ignite.To - 2) { $false }) "$casts spells, critical: $($crit.Text)"
        if (!$ticks) { return }
        $tick = First @(Lines 'ally' 'SPELL_PERIODIC_DAMAGE;spell=Ignite', 'by=Pyrene')
        Check 'which takes health' $(if ($tick) { [int] $tick.F.amount -gt 0 } else { $false }) $(if ($tick) { "$($tick.F.amount)" } else { 'nothing' })
    }
}
