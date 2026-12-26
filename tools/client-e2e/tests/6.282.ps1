# 6.282 An ability in the wrong stance is refused: Charge and Hamstring in Defensive Stance. In Battle Stance Hamstring works.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = '0cd5583a'
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/cast Defensive Stance'; F3 = '/cast Battle Stance'; F4 = '/cast Charge'; F5 = '/cast Hamstring'; F6 = '/cast Bloodrage'; F7 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; stance = $true; marks = $true; rage = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in reach' } }
        # Charge needs 8 yards.
        @{ Keys = @('S:700'); Every = 1100; Observe = @{ name = 'away'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 20; setup = 'no room for a charge' } }
        @{ Keys = @('F2'); Every = 1700; Observe = @{ name = 'defensive'; cond = 'stance'; form = 2; seconds = 15; setup = 'no Defensive Stance' } }
        @{ Keys = @('F4'); Every = 1700; Observe = @{ name = 'charge'; cond = 'error'; text = 'Must be in'; seconds = 8 } }
        # Hamstring needs the dummy in reach.
        @{ Keys = @('W:300'); Every = 700; Observe = @{ name = 'near'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; setup = 'not back at the dummy' } }
        # Rage first, or the client refuses for that reason.
        @{ Keys = @('F6', 'F7'); Every = 1700; Observe = @{ name = 'rage'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F5'); Every = 1700; Observe = @{ name = 'hamstring'; cond = 'error'; text = 'Must be in'; seconds = 8 } }
        @{ Keys = @('F3'); Every = 1700; Observe = @{ name = 'battle'; cond = 'stance'; form = 1; seconds = 10; setup = 'no Battle Stance' } }
        # A change of stance takes the rage away, and the blows bring it back. One in ten is dodged or parried.
        @{ Keys = @('F5', 'F7'); Every = 1700; Observe = @{ name = 'works'; cond = 'debuff'; who = 'target'; spell = 'Hamstring'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'What the server does with a cast that the client lets through'
    Judge = {
        $charge = Step 'charge'; $hamstring = Step 'hamstring'; $works = Step 'works'
        if (!$charge) { return }
        # The words of the last refusal, as the client shows them.
        $refused = @(Lines 'error' | Where-Object { $_.Text -match 'Must be in' })
        $early = @(Lines 'cast' 'succeeded;spell=Charge').Count
        Check 'Charge is refused in Defensive Stance' ($charge.Met -and !$early) "$((First $refused).Text)"
        if (!$hamstring) { return }
        $early = @(Lines 'cast' 'succeeded;spell=Hamstring' | Where-Object At -le $hamstring.To).Count
        Check 'and Hamstring too' ($hamstring.Met -and !$early) "$((Last $refused).Text)"
        Check 'In Battle Stance Hamstring works' $(if ($works) { $works.Met }) $(if ($works) { "$((Held 'marks' $works.To).F.names)" })
    }
}
