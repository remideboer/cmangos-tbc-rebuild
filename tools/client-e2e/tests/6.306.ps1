# 6.306 Sunder Armor can miss or be dodged or parried: no stack then, and most of the rage comes back.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = 'a4fecdb1'
    Seconds = 230
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast Sunder Armor' }
    Watch = @{ log = $true; cast = $true; rage = $true; markStacks = 'Sunder Armor'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in reach' } }
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Execute'; seconds = 40; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7', 'F6'); Every = 800; Observe = @{ name = 'avoided'; cond = 'log'; kind = 'SPELL_MISSED'; spell = 'spell=Sunder Armor'; by = 'by=Execute'; seconds = 130 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'How often it happens'
    Judge = {
        $try = Step 'avoided'
        $miss = First (Lines 'log' 'SPELL_MISSED;spell=Sunder Armor', 'by=Execute')
        $casts = @(Lines 'cast' 'succeeded;spell=Sunder Armor').Count
        # One in ten is avoided: 30 without one happen in 4 of a hundred tests.
        Check 'Sunder Armor is avoided now and then' $(if ($miss) { $true } elseif ($try -and !$try.Met -and $casts -ge 30) { $false }) $(if ($miss) { "$($miss.F.how) after $casts casts" } else { "never in $casts casts" })
        if ($miss) {
            $before = Held 'markstacks' ($miss.At - 0.4); $after = Held 'markstacks' ($miss.At + 0.6)
            # The dummy cannot have more than five anyway.
            if ($before.F.now -lt 5) { Check 'No stack comes with it' ($after.F.now -le $before.F.now) "$($before.F.now) to $($after.F.now)" }
            # It costs 15, less with talents; four fifths come back.
            $had = Held 'rage' ($miss.At - 0.5); $left = Held 'rage' ($miss.At + 0.6)
            $swing = @(Lines 'log' 'SWING_', 'by=Execute' | Where-Object { [math]::Abs($_.At - $miss.At) -le 0.8 }).Count
            Check 'Most of the rage comes back' $(if ($had -and $left -and !$swing) { $had.F.now - $left.F.now -le 5 }) "$($had.F.now) to $($left.F.now)$(if ($swing) { ', and a blow came between' })"
        }
    }
}
