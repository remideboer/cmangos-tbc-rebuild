# 6.407 The critical strike rating on the gear of a companion counts: nearly every blow of Sharpeye is critical.
# The dummy is of level 1, so without any rating a character of level 70 strikes it critically in some three of four blows.
# With the 402 rating of Sharpeye it is always. The warrior, who has no rating, shows the difference.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester24'; Character = 'Duellist'; NeedsCommit = 'c879cf3b'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Sharpeye'; F7 = '/petattack'; F8 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = 'Sharpeye'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9', 'F8'); Every = 1500; Observe = @{ name = 'own'; cond = 'log'; kind = 'SWING_'; by = 'by=Duellist'; seconds = 40; setup = 'no blow on a dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; kind = 'SWING_'; by = 'by=Sharpeye'; seconds = 30; setup = 'the companion did not strike' } }
        @{ Keys = @('F7', 'F8'); Every = 5000; Observe = @{ name = 'blows'; cond = 'wait'; wait = 90; seconds = 92 } }
    )
    NotProven = 'The exact critical chance', 'The same against an enemy of the own level'
    Judge = {
        if (!(Step 'blows')) { return }
        $blows = @(Lines 'ally' 'SWING_DAMAGE', 'by=Sharpeye'); $misses = @(Lines 'ally' 'SWING_MISSED', 'by=Sharpeye').Count
        $crits = @($blows | Where-Object { $_.F.crit -eq 1 }).Count
        $enough = $blows.Count -ge 40
        Check 'Nearly every blow of the companion is critical' $(if ($enough) { $crits -ge 0.95 * $blows.Count }) "$crits of $($blows.Count) blows"
        Check 'It seldom misses' $(if ($enough) { $misses -le 0.1 * ($blows.Count + $misses) }) "$misses misses"
        # If this one always strikes critically too, the test tells nothing.
        $own = @(Lines 'log' 'SWING_DAMAGE', 'by=Duellist'); $ownCrits = @($own | Where-Object { $_.F.crit -eq 1 }).Count
        Check 'The warrior without rating does it less often' $(if ($own.Count -ge 20 -and $ownCrits -lt 0.95 * $own.Count) { $true }) "$ownCrits of $($own.Count) blows"
    }
}
