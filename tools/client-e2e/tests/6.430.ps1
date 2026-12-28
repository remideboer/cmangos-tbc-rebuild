# 6.430 At level 1 Travel Donkey gives a donkey that is 30 percent faster than walking, without training.
@{
    Account = 'tester23'; Character = 'Donkeyrider'; NeedsCommit = 'fb9d4d9b'
    Seconds = 120
    Patience = 30
    Helpers = @{ F5 = '/dismount'; F6 = '/run MoveViewRightStart(1)'; F7 = '/run MoveViewRightStop()' }
    Watch = @{ auras = $true; position = $true; cast = $true; known = @('Travel Donkey') }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 16; seconds = 19 } }
        # Aside and back, so that it stays on the square.
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # The spell takes three seconds on one place.
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 20 } }
        @{ Keys = @('E:1100'); Every = 60000; Observe = @{ name = 'ride'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # The camera goes round, so that the pictures show the rider from the side and from the front.
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'round 1'; cond = 'wait'; wait = 0.9; seconds = 3 } }
        @{ Keys = @(); Observe = @{ name = 'round 2'; cond = 'wait'; wait = 0.5; seconds = 3 } }
        @{ Keys = @(); Observe = @{ name = 'round 3'; cond = 'wait'; wait = 0.5; seconds = 3 } }
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'round 4'; cond = 'wait'; wait = 1.2; seconds = 3 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'down'; cond = 'faded'; who = 'player'; spell = 'Travel Donkey'; seconds = 10 } }
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk again'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'The look of the donkey; see the pictures', 'That it goes away when a fight begins'
    Judge = {
        $speed = @{}
        foreach ($name in @('walk', 'ride', 'walk again')) { $step = Step $name; $speed[$name] = if ($step) { PeakSpeed ($step.From - 0.2) ($step.To + 0.2) 3470.83 2314.58 } else { 0 } } # yards, WorldMapArea.dbc Elwynn
        $told = '{0:0.0}, {1:0.0} and {2:0.0} yards a second' -f $speed['walk'], $speed['ride'], $speed['walk again']
        $mount = Step 'mount'; $down = Step 'down'
        if (!$mount) { return }
        $book = Last @(Lines 'known')
        Check 'Travel Donkey is in the spellbook' ([bool] ($book -and $book.Text -match 'Travel Donkey')) "$($book.Text)"
        Check 'The button gives the donkey, with its name on the buff' $mount.Met $(if ($mount.Met) { "$((Held 'buffs' $mount.To).F.names)" } else { (Lines 'error' | ForEach-Object Text) -join ', ' })
        if (!$mount.Met) { return }
        # A bonus counts from running, 7 yards a second. On foot the character goes 7 or calmly 4.75.
        Check 'It is 30 percent faster than running' $(if ($speed['walk'] -gt 4 -and $speed['ride'] -gt 4) { $speed['ride'] / 7 -ge 1.22 -and $speed['ride'] / 7 -le 1.38 }) $told
        if (!$down) { return }
        Check '/dismount ends it' $down.Met "$((Held 'buffs' $down.To).F.names)"
        Check 'and the speed is as before' $(if ($speed['walk'] -gt 4 -and $speed['walk again'] -gt 4) { [math]::Abs($speed['walk again'] / $speed['walk'] - 1) -le 0.08 }) $told
    }
}
