# 6.2 Shiv always applies the poison of the off hand: Crippling Poison shows on the target at once.
# 6.76 The worn weapon is soulbound, so the client does not ask whether the poison may bind it.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Shiv'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 130
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    # Setup only. Slot 17 is the off hand; the poison takes 3 seconds. The weapon has a key of its own, because in one macro /use 17 came
    # too early. The click answers a question of the client: that the weapon will be bound (D-24, run 20261224-150108), or that it has
    # poison already. Without a question it does nothing.
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F6 = '/use Crippling Poison II'; F5 = "/use 17`n/click StaticPopup1Button1" }
    Watch = @{ log = $true; cast = $true; marks = $true; bound = 17; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F6', 'F5'); Every = 5000; Observe = @{ name = 'poison'; cond = 'poisoned'; seconds = 40; setup = 'no poison on the off hand' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # A swing can apply the poison as well (3 in 10), so there may be none.
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'quiet'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('2'); Every = 1200; Observe = @{ name = 'shiv'; cond = 'debuff'; who = 'target'; spell = 'Crippling Poison'; seconds = 8 } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = '6.76: putting the weapon on by hand; the lab gives it as a worn one', 'That the target walks slower: a dummy does not walk', 'Other poisons', 'The green cloud on the target'
    Problem = {
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Crippling Poison')
        if (!(Carried 'marks' 'Crippling Poison')) {
            if ($missed) { "Crippling Poison missed ($($missed.F.how))" }
            elseif (!@(Lines 'cast' 'succeeded;spell=Shiv').Count) { 'Shiv was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
        }
    }
    Judge = {
        $bound = Last (Lines 'bound')
        Check '6.76 The weapon in the off hand is soulbound' $(if ($bound -and $bound.F.lines -gt 0) { $bound.F.soulbound -eq 1 }) $(if ($bound) { $bound.Text })
        $asked = First (Lines 'asked' 'BIND_ENCHANT')
        Check '6.76 The client does not ask whether to bind it' $(if ($asked) { $false } elseif (@(Lines 'met' 'poison').Count) { $true }) $(if ($asked) { "asked at $($asked.At) s" } else { 'no question' })
        $cripple = Carried 'marks' 'Crippling Poison'
        $shiv = First (Lines 'cast' 'succeeded;spell=Shiv')
        # The log keeps the order: the poison that a swing applies comes after that swing.
        $order = { param($line) [array]::IndexOf($lines, $line) }
        $poison = First @(Lines 'cast' 'succeeded;spell=Crippling Poison' | Where-Object { $shiv -and (& $order $_) -gt (& $order $shiv) })
        $swing = Last @(Lines 'log' 'SWING_DAMAGE', 'by=Shiv' | Where-Object { $cripple -and $_.At -le $cripple.From + 0.1 -and $_.At -ge $cripple.From - 0.7 -and (!$poison -or (& $order $_) -lt (& $order $poison)) })
        $early = $cripple -and (!$shiv -or $cripple.From -lt $shiv.At - 0.3)
        Check 'Shiv applies the poison at once' $(if ($swing -or $early) { $null } elseif ($cripple) { $cripple.From - $shiv.At -le 0.7 } else { $false }) $(if ($swing) { 'a swing landed at the same time' } elseif ($early) { 'the poison was there before Shiv' } elseif ($cripple) { '{0:0.0} s after Shiv' -f ($cripple.From - $shiv.At) } else { 'no poison on the target' })
    }
}
