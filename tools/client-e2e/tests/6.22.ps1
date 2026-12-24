# 6.22 A Harvest Golem is immune to stuns: Hammer of Justice shows "Immune" and the golem strikes on.
@{
    Account = 'tester4'; Character = 'Golemite'; NeedsCommit = 'f9c317ed'
    Place = @{ map = 0; x = -11009.9; y = 1397.4; radius = 6; fix = 'The start place in content/testers must be the one 10 yards from golem 90153.' }
    Loading = 6 # the golem comes by itself
    Seconds = 160
    Patience = 30
    Helpers = @{ F9 = '/target Harvest Golem'; F7 = '/startattack'; F6 = '/cast [target=player] Holy Light'; F5 = '/cast Seal of Righteousness'; F4 = '/cast Judgement' }
    Watch = @{ log = $true; cast = $true; marks = $true; own = $true; enemy = 'Harvest Golem' }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Harvest Golem'; full = 0; seconds = 30; clear = 'F9'; setup = 'no golem' } }
        @{ Keys = @('W:300', 'F7'); Every = 700; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Harvest Golem'; seconds = 40; setup = 'the golem did not attack' } }
        # Button 2. Once: it waits a minute.
        @{ Keys = @('2'); Every = 1200; Observe = @{ name = 'immune'; cond = 'log'; kind = 'SPELL_MISSED'; spell = 'spell=Hammer of Justice'; how = 'how=IMMUNE'; seconds = 10 } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'after'; cond = 'wait'; wait = 4.5; seconds = 7 } }
        # Not judged: a dead golem lets the character log out.
        @{ Keys = @('F5', 'F7', 'F4', 'F6'); Every = 1600; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 70 } }
    )
    NotProven = 'The word "Immune" above the golem: it is read from the combat log; see the picture of "immune"', 'Other kinds of immunity'
    Problem = {
        $other = OtherAttacker 'Harvest Golem'
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Hammer of Justice')
        if ($other) { $other }
        elseif ($missed -and $missed.F.how -ne 'IMMUNE') { "Hammer of Justice missed ($($missed.F.how))" }
        elseif (!$missed -and !@(Lines 'cast' 'succeeded;spell=Hammer of Justice').Count) { 'Hammer of Justice was not cast: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
    }
    Judge = {
        $immune = First (Lines 'log' 'SPELL_MISSED;spell=Hammer of Justice', 'how=IMMUNE')
        $stun = Carried 'marks' 'Hammer of Justice'
        Check 'The golem shows as immune' ([bool] $immune -and !$stun) $(if ($stun) { 'it is stunned' } elseif ($immune) { "at $($immune.At) s" } else { 'no word of it' })
        if (!$immune) { return }
        # Twice as long as one swing. A miss is a blow as well.
        $next = First @(Lines 'log' 'SWING_', 'by=Harvest Golem' | Where-Object At -gt $immune.At)
        $seen = $finished -and $finished.At - $immune.At -ge 4
        Check 'It strikes on' $(if ($next -and $next.At - $immune.At -le 2.9) { $true } elseif ($seen) { $false }) $(if ($next) { '{0:0.0} s later' -f ($next.At - $immune.At) } else { 'no blow' })
    }
}
