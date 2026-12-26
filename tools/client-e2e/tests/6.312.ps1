# 6.312 Every demon has a name of its own, and the imp keeps it after a voidwalker.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '09029298'
    Seconds = 210
    Patience = 40
    Helpers = @{ F2 = '/cast Life Tap' }
    Watch = @{ cast = $true; petbar = $true; pet = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        # A summons takes ten seconds. Without the mana for it Life Tap comes in between.
        @{ Keys = @('1', 'F2', 'F2', 'F2'); Every = 3500; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 50; setup = 'no imp' } }
        @{ Keys = @(); Observe = @{ name = 'first'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('2', 'F2', 'F2', 'F2'); Every = 3500; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 50; setup = 'no voidwalker' } }
        @{ Keys = @(); Observe = @{ name = 'second'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('1', 'F2', 'F2', 'F2'); Every = 3500; Observe = @{ name = 'imp again'; cond = 'petspell'; spell = 'Firebolt'; seconds = 50; setup = 'no second imp' } }
        @{ Keys = @(); Observe = @{ name = 'third'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The name after a new login: 6.312-relog'
    Judge = {
        $names = @('first', 'second', 'third' | ForEach-Object { $step = Step $_; if ($step) { "$((Held 'pet' $step.To).F.name)" } })
        $told = $names -join ', '
        Check 'The imp has a name of its own' $(if ($names.Count) { $names[0] -notin '', 'none', 'Unknown', 'Imp' }) $told
        Check 'The voidwalker too' $(if ($names.Count -ge 2) { $names[1] -notin '', 'none', 'Unknown', 'Voidwalker', $names[0] }) $told
        Check 'The imp keeps its name' $(if ($names.Count -eq 3) { $names[2] -eq $names[0] }) $told
    }
}
