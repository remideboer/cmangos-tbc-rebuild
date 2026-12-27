# 6.280 A hunter as companion uses Arcane Shot besides Auto Shot, every time that it is ready.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Spellhaste'; NeedsCommit = '8900e962'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Longshot'; F7 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = 'Longshot'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Longshot'; seconds = 40; setup = 'the companion did not shoot' } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'burn'; cond = 'wait'; wait = 50; seconds = 52 } }
    )
    NotProven = 'The other shots of a hunter'
    Judge = {
        $burn = Step 'burn'
        if (!$burn -or !$burn.Met) { return }
        $auto = @(Lines 'ally' 'spell=Auto Shot', 'by=Longshot').Count
        Check 'It shoots Auto Shot' ($auto -ge 8) "$auto times"
        $shots = @(Lines 'ally' 'spell=Arcane Shot', 'by=Longshot')
        Check 'and Arcane Shot' ($shots.Count -ge 4) "$($shots.Count) times"
        # The cooldown is six seconds. The global cooldown and the way of the arrow can add something.
        $gaps = @(for ($i = 1; $i -lt $shots.Count; $i++) { [math]::Round($shots[$i].At - $shots[$i - 1].At, 1) })
        Check 'each time that it is ready again' $(if ($gaps.Count -ge 3) { !@($gaps | Where-Object { $_ -lt 5.5 -or $_ -gt 9 }).Count }) "seconds between them: $($gaps -join ', ')"
    }
}
