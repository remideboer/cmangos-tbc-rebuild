# 6.431 An ordinary horse is still faster than the donkey: 60 percent against 30.
@{
    Account = 'tester23'; Character = 'Horserider'; NeedsCommit = 'fb9d4d9b'
    Seconds = 120
    Patience = 30
    Helpers = @{ F5 = '/dismount'; F2 = '/use Brown Horse Bridle'; F6 = '/run MoveViewRightStart(1)'; F7 = '/run MoveViewRightStop()' }
    Watch = @{ auras = $true; position = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 16; seconds = 19 } }
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 20; setup = 'no donkey, see 6.430' } }
        @{ Keys = @('E:1100'); Every = 60000; Observe = @{ name = 'donkey'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # The camera goes round, so that the pictures show the rider from the side and from the front.
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'round 1'; cond = 'wait'; wait = 0.9; seconds = 3 } }
        @{ Keys = @(); Observe = @{ name = 'round 2'; cond = 'wait'; wait = 0.5; seconds = 3 } }
        @{ Keys = @(); Observe = @{ name = 'round 3'; cond = 'wait'; wait = 0.5; seconds = 3 } }
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'round 4'; cond = 'wait'; wait = 1.2; seconds = 3 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'down'; cond = 'faded'; who = 'player'; spell = 'Travel Donkey'; seconds = 10; setup = 'the donkey did not go' } }
        @{ Keys = @('F2'); Every = 8000; Observe = @{ name = 'saddle'; cond = 'buff'; who = 'player'; spell = 'Brown Horse'; seconds = 20 } }
        @{ Keys = @('Q:900'); Every = 60000; Observe = @{ name = 'horse'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'end'; cond = 'faded'; who = 'player'; spell = 'Brown Horse'; seconds = 10 } }
    )
    NotProven = 'The look of the donkey and the horse; see the pictures'
    Judge = {
        $speed = @{}
        foreach ($name in @('walk', 'donkey', 'horse')) { $step = Step $name; $speed[$name] = if ($step) { PeakSpeed ($step.From - 0.2) ($step.To + 0.2) 3470.83 2314.58 } else { 0 } } # yards, WorldMapArea.dbc Elwynn
        $told = '{0:0.0} on foot, {1:0.0} on the donkey and {2:0.0} on the horse, yards a second' -f $speed['walk'], $speed['donkey'], $speed['horse']
        $saddle = Step 'saddle'
        if (!$saddle) { return }
        # A bonus counts from running, 7 yards a second. On foot the character goes 7 or calmly 4.75.
        Check 'The donkey is 30 percent faster than running' $(if ($speed['walk'] -gt 4 -and $speed['donkey'] -gt 4) { $speed['donkey'] / 7 -ge 1.22 -and $speed['donkey'] / 7 -le 1.38 }) $told
        Check 'The bridle gives the horse' $saddle.Met $(if ($saddle.Met) { "$((Held 'buffs' $saddle.To).F.names)" } else { (Lines 'error' | ForEach-Object Text) -join ', ' })
        if ($saddle.Met) { Check 'and that is 60 percent faster' $(if ($speed['walk'] -gt 4 -and $speed['horse'] -gt 4) { $speed['horse'] / 7 -ge 1.52 -and $speed['horse'] / 7 -le 1.68 }) $told }
    }
}
