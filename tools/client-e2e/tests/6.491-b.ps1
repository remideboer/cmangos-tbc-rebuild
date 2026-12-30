# 6.491 The world does not stand still when somebody comes where nobody was since its start (D-93). This is the part of Horizon, who logs in on the
# Shimmering Flats and rides 700 yards to the north. Once per start of the world, and before anybody else comes there.
@{
    Account = 'tester23'; Character = 'Horizon'; NeedsCommit = '5e480f15'
    Place = @{ map = 1; x = -6640; y = -3760; radius = 6; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 190
    Patience = 30
    Casts = $false
    Files = $true
    Helpers = @{ F2 = '/use Brown Horse Bridle'; F5 = '/dismount' }
    Watch = @{ auras = $true; position = $true; combat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 8000; Observe = @{ name = 'saddle'; cond = 'buff'; who = 'player'; spell = 'Brown Horse'; seconds = 25; setup = 'no horse' } }
        # Every counts from the moment that the key goes up.
        @{ Keys = @('W:5000'); Every = 50; Observe = @{ name = 'ride'; cond = 'wait'; wait = 80; seconds = 83 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'end'; cond = 'faded'; who = 'player'; spell = 'Brown Horse'; seconds = 10 } }
    )
    NotProven = 'What the loading screen looks like', 'Enemies behind a wall: see 6.472 and 6.473', 'A longer pause of which world.log knows nothing: the client itself stood still then, and that is INCONCLUSIVE'
    Problem = {
        if ($Packets -match 'measured=0\b') { 'the world does not measure its ticks (TickMetrics)' }
        elseif ($Packets -match 'waited=-1\b') { 'somebody was here since the start of the world: nothing had to be read' }
    }
    Judge = {
        $f = FilesTold; $ride = Step 'ride'
        Check 'Horizon waits at most five seconds for the files' $(if ($f) { $f.waited -le 5000 }) "$($f.waited) ms"
        CheckWorldGoesOn
        if (!$ride) { return }
        # Thousand Needles is 2933 yards high on its map (WorldMapArea.dbc); north is up.
        $way = @(Lines 'position' | Where-Object { $_.At -ge $ride.From -and $_.At -le $ride.To })
        $yards = if ($way.Count) { ((First $way).F.y - (Last $way).F.y) * 2933.33 / 1e6 } else { 0 }
        # Less is a rock or a script that went wrong, unless the world stood still.
        Check 'The ride goes on for 700 yards or more' $(if ($yards -ge 700) { $true }) ('{0:0} yards' -f $yards)
        Check 'and the world reads the files ahead of it' $(if ($f -and $f.ahead) { $true }) "$($f.ahead) groups"
        $still = 0.0
        for ($i = 1; $i -lt $way.Count; $i++) { $still = [math]::Max($still, $way[$i].At - $way[$i - 1].At) }
        CheckNoPause 'Horizon stands still nowhere' $(if ($yards -ge 700) { $still }) 2 ('at most {0:0.0} s' -f $still)
    }
}
