# 6.28 Frostbolt of the wizard: a debuff, no buff; the paladin walks at half speed and at full speed when it ends.
@{
    Account = 'tester5'; Character = 'Chilled'; NeedsCommit = '3ae64f82'
    Place = @{ map = 0; x = -9026.8; y = -1072.4; radius = 5; fix = 'The start place in content/testers must be the one 24 yards from wizard 81161.' }
    Seconds = 260
    Casts = $false
    Patience = 5 # the wizard may be far away: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast [target=player] Holy Light' }
    Watch = @{ log = $true; auras = $true; position = $true; plates = $true; enemyCast = $true; own = $true; enemy = 'Defias Rogue Wizard' }
    Steps = @(
        # Beyond 41 yards nothing is selected; A turns to the left until an enemy of that name is in front.
        @{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Rogue Wizard'; full = 0; seconds = 50; clear = 'F9'; setup = 'no wizard' } }
        @{ Keys = @('W:600'); Every = 900; Observe = @{ name = 'closer'; cond = 'view'; seconds = 40; setup = 'the wizard did not come into view' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the wizard' } }
        # Past the wizard, who sees a level 20 only from nearby. Always on the move: the slow lasts 2 seconds.
        @{ Keys = @('W:1500'); Every = 1500; Observe = @{ name = 'frost'; cond = 'debuff'; who = 'player'; spell = 'Frostbolt'; seconds = 40; setup = 'no Frostbolt hit the paladin' } }
        @{ Keys = @('W:1500'); Every = 1500; Observe = @{ name = 'thaw'; cond = 'clean'; who = 'player'; spell = 'Frostbolt'; seconds = 12 } }
        @{ Keys = @('W:1500'); Every = 1500; Observe = @{ name = 'full speed'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # Not judged: heal, and end the fight when the wizard comes over without mana.
        @{ Keys = @('F6', 'F7', 'F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 45 } }
    )
    NotProven = 'The blue colour of the character and the red border of the icon; see the picture of "frost"', 'The slow of other ranks'
    Problem = {
        $other = OtherAttacker 'Defias Rogue Wizard'
        $cold = Carried 'debuffs' 'Frostbolt'
        if ($other) { $other }
        elseif ($cold -and (PeakSpeed ($cold.From - 4) $cold.From 3470.83 2314.58) -lt 4.2) { 'the paladin did not run before the Frostbolt' }
    }
    Judge = {
        $wide = 3470.83; $high = 2314.58 # yards, WorldMapArea.dbc Elwynn Forest
        $cold = Carried 'debuffs' 'Frostbolt'
        # Without the debuff the observer reports a setup problem, unless the Frostbolt did hit.
        Check 'Frostbolt is among the debuffs' ([bool] $cold) $(if ($cold) { "at $($cold.From) s" } else { 'never' })
        Check 'Frostbolt is not among the buffs' $(if (@(Lines 'buffs' 'Frostbolt').Count) { $false } elseif (@(Lines 'buffs').Count) { $true }) ((Lines 'buffs' | ForEach-Object { $_.F.names } | Select-Object -Unique) -join ' -> ')
        if (!$cold) { return }
        $long = if ($cold.To) { $cold.To - $cold.From }
        # DurationIndex 39 is 2 seconds; a second Frostbolt can come only 3 seconds after the first.
        Check 'It lasts 2 seconds' $(if ($long) { $long -ge 1.5 -and $long -le 2.7 } elseif ($timeouts -contains 'thaw') { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'did not end' })
        $before = PeakSpeed ($cold.From - 4) $cold.From $wide $high
        $end = if ($cold.To) { $cold.To } else { $cold.From + 2 }
        $slow = PeakSpeed ($cold.From + 0.3) ($end - 0.05) $wide $high
        # The Frostbolt begins the fight, and there running is 7 yards a second; before it the paladin goes calmly.
        $share = $slow / 7
        $said = '{0:0.0} yards per second, {1:0.0} before' -f $slow, $before
        # Below a quarter the paladin stood against something.
        Check 'Slower with the debuff' $(if ($share -ge 0.25) { $share -le 0.7 }) $said
        $next = First @(Lines 'debuffs' 'Frostbolt' | Where-Object At -gt $end)
        $until = if ($next) { [math]::Min($next.At, $end + 3) } else { $end + 3 }
        $after = PeakSpeed ($end + 0.3) $until $wide $high
        $share = $after / 7
        Check 'Full speed afterwards' $(if ($share -ge 0.85) { $true } elseif ($share -ge 0.25) { $false }) ('{0:0.0} yards per second' -f $after)
    }
}
