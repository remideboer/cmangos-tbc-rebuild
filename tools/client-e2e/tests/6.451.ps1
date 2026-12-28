# 6.451 The travel donkey stays until the player gets off: it used to end after 30 seconds (D-71).
@{
    Account = 'tester23'; Character = 'Donkeyrider'; NeedsCommit = '95622bc9'
    Seconds = 310
    Patience = 30
    Helpers = @{ F5 = '/dismount' }
    Watch = @{ auras = $true; position = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 30; setup = 'no donkey, see 6.430' } }
        @{ Keys = @(); Observe = @{ name = 'still'; cond = 'wait'; wait = 120; seconds = 123 } }
        # Aside and back, so that it stays on the square.
        @{ Keys = @('Q:1100', 'E:1100'); Every = 1500; Observe = @{ name = 'ride'; cond = 'wait'; wait = 120; seconds = 123 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'down'; cond = 'faded'; who = 'player'; spell = 'Travel Donkey'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'The donkey itself: see the pictures', 'That it stays for longer than four minutes'
    Judge = {
        $mount = Step 'mount'; $still = Step 'still'; $ride = Step 'ride'; $down = Step 'down'
        if (!$mount -or !$mount.Met) { return }
        $span = First @(Spans 'buffs' 'Travel Donkey')
        if (!$span) { return }
        $told = '{0:0} s on the donkey' -f ($(if ($span.To) { $span.To } else { $finished.At }) - $span.From)
        if ($still) { Check 'The donkey stays for two minutes of standing still' $(if ($span.To -and $span.To -lt $still.To) { $false } elseif ($still.Met) { $true }) $told }
        if ($ride) {
            $speed = PeakSpeed $ride.From $ride.To 3470.83 2314.58 # yards, WorldMapArea.dbc Elwynn
            Check 'and for two minutes of riding' $(if ($span.To -and $span.To -lt $ride.To) { $false } elseif ($ride.Met -and $speed -gt 7.5) { $true }) ('{0}, {1:0.0} yards a second' -f $told, $speed)
        }
        if ($down) { Check '/dismount ends it' $down.Met "$((Held 'buffs' $down.To).F.names)" }
    }
}
