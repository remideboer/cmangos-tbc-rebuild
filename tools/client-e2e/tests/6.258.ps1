# 6.258 The Water Elemental has its own bar, throws Waterbolts at the dummy, and is gone after 45 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Pyromancer'; NeedsCommit = '2d89c2a4'
    Seconds = 140
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/petattack' }
    Watch = @{ log = $true; ally = 'pet'; pet = $true; petbar = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('6'); Every = 3000; Observe = @{ name = 'summon'; cond = 'petspell'; spell = 'Waterbolt'; seconds = 15 } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'bolt'; cond = 'ally'; kind = 'SPELL_DAMAGE;spell=Waterbolt'; to = "to=$enemy"; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'pet'; on = $false; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The look of the elemental; see the pictures', 'Freeze, which needs a click on the ground'
    Judge = {
        $summon = Step 'summon'; $bolt = Step 'bolt'; $gone = Step 'gone'
        if (!$summon) { return }
        Check 'The elemental comes with Waterbolt on its bar' $summon.Met "$((Held 'petbar' $summon.To).F.names)"
        if (!$summon.Met) { return }
        Check 'It throws Waterbolts at the dummy' $(if ($bolt) { $bolt.Met }) "$(@(Lines 'ally' 'spell=Waterbolt').Count) times"
        $there = First @(Lines 'pet' | Where-Object { $_.F.name -ne 'none' })
        $left = First @(Lines 'pet' 'name=none' | Where-Object At -gt $there.At)
        Check 'It is gone after 45 seconds' $(if ($left) { [math]::Abs($left.At - $there.At - 45) -le 2 } elseif ($gone) { $false }) $(if ($left) { '{0:0.0} s' -f ($left.At - $there.At) } else { 'it stays' })
    }
}
