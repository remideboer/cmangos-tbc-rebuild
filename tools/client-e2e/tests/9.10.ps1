# 9.10 Both leaders of the chapel die for good: she first, or she heals him again and again. Alone, at level 70 with the best gear, because
# more than forty Scarlets join. 9.7 judges the scene itself.
$enemy = 'Scarlet Commander Mograine'; $she = 'High Inquisitor Whitemane'
@{
    Account = 'tester27'; Character = 'Avenger'; NeedsCommit = '70b7608b'
    Place = @{ map = 189; x = 1168; y = 1412; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 270
    Patience = 5 # the Scarlets are left: no logout, the client is closed
    Casts = $false
    Helpers = @{ F4 = "/target $she"; F5 = "/target $she`n/startattack"; F6 = "/target $enemy`n/startattack"; F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; auras = $true; deaths = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'no Mograine with full health' } }
        @{ Keys = @('W:200', 'F7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 40; setup = 'no blow on Mograine' } }
        @{ Keys = @('F6', '2'); Every = 1500; Observe = @{ name = 'fall'; cond = 'said'; text = 'Mograine has fallen'; seconds = 60; setup = 'Mograine did not fall' } }
        @{ Keys = @('F5', 'W:250'); Every = 700; Observe = @{ name = 'reach'; cond = 'log'; kind = 'SWING_'; to = "to=$she"; seconds = 45; setup = 'no blow on Whitemane' } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'risen'; cond = 'said'; text = 'At your side, milady!'; seconds = 60; setup = 'Mograine did not come back' } }
        # Lay on Hands: about a third of the health is left.
        @{ Keys = @('F5', '7', 'W:150'); Every = 700; Observe = @{ name = 'her end'; cond = 'death'; unit = $she; seconds = 60; setup = 'Whitemane lived on' } }
        @{ Keys = @('F6', 'W:150', '2'); Every = 900; Observe = @{ name = 'his end'; cond = 'death'; unit = $enemy; seconds = 60; setup = 'Mograine lived on' } }
        # Divine Shield.
        @{ Keys = @('6'); Every = 1000; Observe = @{ name = 'stay'; cond = 'wait'; wait = 10; seconds = 12 } }
    )
    NotProven = 'What the two carry, and that the door stays open; see the pictures', 'That both stay away on a second visit'
    Judge = {
        $he = 'Scarlet Commander Mograine'; $she = 'High Inquisitor Whitemane'
        $side = First (Lines 'said' @("by=$he", 'At your side, milady!'))
        if (!$side) { return }
        $dead = @{ $he = @(Lines 'death' $he | Where-Object At -gt $side.At); $she = @(Lines 'death' $she) }
        foreach ($who in $he, $she) { Check "$who dies once" $(if ($dead[$who].Count) { $dead[$who].Count -eq 1 }) "$($dead[$who].Count) times" }
        if (!$dead[$he].Count -or !$dead[$she].Count) { return }
        $over = [math]::Max($dead[$he][0].At, $dead[$she][0].At)
        $calls = @(Lines 'said' 'Mograine has fallen').Count + @(Lines 'said' 'Arise, my champion!').Count + @(Lines 'said' 'At your side, milady!').Count
        Check 'There is no second scene' $(if ($calls -gt 3) { $false } elseif ($finished.At - $over -ge 8) { $true }) "$calls calls"
        $blow = First @(Lines 'log' 'to=Avenger' | Where-Object { $_.F.by -in $he, $she -and $_.At -gt $dead[$_.F.by][0].At + 0.5 })
        Check 'and neither of them fights on' $(if ($blow) { $false } elseif ($finished.At - $over -ge 8) { $true }) $(if ($blow) { $blow.Text } else { 'no blow' })
    }
}
