# 6.20 Polymorph: a sheep does not strike, and damage ends it.
$enemy = 'Young Forest Bear'
@{
    Account = 'tester4'; Character = 'Sheepish'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -9862.2; y = 703.2; radius = 6; fix = 'The start place in content/testers must be the one 20 yards from bear 80487.' }
    Seconds = 220
    Patience = 30
    # Setup only. F8: the mage strikes back by itself, and that would end the Polymorph.
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; marks = $true; near = $true; melee = 3; position = $true; own = $true; enemy = $enemy }
    Steps = @(
        # Fireball, button 2, reaches 35 yards.
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no bear within the range of Fireball' } }
        @{ Keys = @('2'); Every = 2200; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fireball'; by = 'by=Sheepish'; seconds = 25; setup = 'no Fireball landed' } }
        @{ Keys = @('F8'); Every = 500; Observe = @{ name = 'struck'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 20; setup = 'the bear did not come' } }
        @{ Keys = @('F8', '1'); Every = 600; Observe = @{ name = 'sheep'; cond = 'debuff'; who = 'target'; spell = 'Polymorph'; seconds = 20 } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'graze'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('2'); Every = 2200; Observe = @{ name = 'broken'; cond = 'clean'; who = 'target'; spell = 'Polymorph'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'fights on'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 15 } }
        # Not judged: a dead bear lets the character log out.
        @{ Keys = @('2'); Every = 1800; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The look of a sheep and its wandering; see the picture of "graze"', 'That it heals quickly', 'The 20 seconds that it lasts without damage'
    Problem = {
        $other = OtherAttacker 'Young Forest Bear'
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Polymorph')
        if ($other) { $other }
        elseif (!(Carried 'marks' 'Polymorph')) {
            if ($missed) { "Polymorph missed ($($missed.F.how))" }
            elseif (!@(Lines 'cast' 'succeeded;spell=Polymorph').Count) { 'Polymorph was not finished: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
        }
    }
    Judge = {
        $sheep = Carried 'marks' 'Polymorph'
        Check 'Polymorph shows on the bear' ([bool] $sheep) $(if ($sheep) { "at $($sheep.From) s" } else { 'never' })
        if (!$sheep) { return }
        $end = if ($sheep.To) { $sheep.To } elseif ($finished) { $finished.At } else { $sheep.From }
        $blows = @(Lines 'log' 'SWING_', 'by=Young Forest Bear')
        $during = @($blows | Where-Object { $_.At -gt $sheep.From + 0.15 -and $_.At -lt $end - 0.1 })
        # The bear strikes every 2.5 seconds.
        Check 'No blow as a sheep' $(if ($during.Count) { $false } elseif ($end - $sheep.From -ge 2.8 -or $sheep.To) { $true }) ('{0} blows in {1:0.0} s' -f $during.Count, ($end - $sheep.From))
        $hurt = First @(Lines 'log' '_DAMAGE', 'by=Sheepish' | Where-Object At -gt ($sheep.From + 0.1))
        Check 'It does not end without damage' $(if ($sheep.To -and (!$hurt -or $hurt.At -gt $sheep.To + 0.4)) { $sheep.To - $sheep.From -ge 19 } else { $true }) $(if ($sheep.To) { '{0:0.0} s' -f ($sheep.To - $sheep.From) })
        Check 'Damage ends it at once' $(if ($hurt -and $sheep.To -and $sheep.To -lt $hurt.At - 0.4) { $null } elseif ($hurt) { [bool] ($sheep.To -and $sheep.To - $hurt.At -le 0.7) }) $(if ($hurt -and $sheep.To) { '{0:0.0} s after "{1}"' -f ($sheep.To - $hurt.At), $hurt.Text } elseif ($hurt) { 'it stays a sheep' } else { 'no damage' })
        $next = First @($blows | Where-Object { $sheep.To -and $_.At -ge $sheep.To })
        Check 'The bear fights on' $(if ($next) { $true } elseif ($timeouts -contains 'fights on') { $false }) $(if ($next) { '{0:0.0} s later' -f ($next.At - $sheep.To) } else { 'no blow' })
    }
}
