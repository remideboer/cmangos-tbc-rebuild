# Steps and checks of a test in which two companions, Porter and Pathmate, travel along with the Hearthstone to Northshire Abbey.
# Helpers: F2 and F3 summon them, F4 and F5 select them, F6 is the stone, F7 tells Porter to stay.
param([switch] $Checks)
if ($Checks) {
    return {
        param([bool] $stays)
        $home1 = Step 'home'; $porter = Step 'porter'; $mate = Step 'pathmate'; $left = Step 'left behind'; $along = Step 'along'
        if (!$home1) { return }
        Check 'The stone brings the character home' $home1.Met "$((Held 'inside' $home1.To).F.zone)"
        if (!$home1.Met) { return }
        foreach ($part in @(@('Porter', $porter), @('Pathmate', $mate))) {
            if ($part[1]) { Check "$($part[0]) is there too" ($part[1].Met -and (Held 'near' $part[1].To).F.ten -eq 1) $(if ($part[1].Met) { "within ten yards: $((Held 'near' $part[1].To).F.ten)" } else { 'cannot be selected' }) }
        }
        Check 'without being called again' (!@(Lines 'chat' 'Companion summoned' | Where-Object { $_.At -gt $home1.From }).Count) 'no new summons'
        $walk = Step 'walk'
        if (!$walk -or !$left -or !$along) { return }
        $a = Held 'position' $walk.From; $b = Held 'position' $walk.To
        $yards = [math]::Sqrt([math]::Pow(($b.F.x - $a.F.x) / 1e6 * 3470.83, 2) + [math]::Pow(($b.F.y - $a.F.y) / 1e6 * 2314.58, 2)) # Elwynn, WorldMapArea.dbc
        $told = '{0:0} yards further on' -f $yards
        # Within twelve yards somebody who stays still counts as near.
        Check 'Porter stays where it was told to' $(if ($yards -ge 12) { (Held 'near' $left.To).F.ten -ne 1 }) $told
        Check 'and Pathmate follows' $(if ($yards -ge 12) { $along.Met -and (Held 'near' $along.To).F.ten -eq 1 }) $told
    }
}
@{ Keys = @('F6'); Every = 16000; Observe = @{ name = 'home'; cond = 'zone'; zone = 'Elwynn Forest'; seconds = 75 } }
@{ Keys = @(); Observe = @{ name = 'arrive'; cond = 'wait'; wait = 4; seconds = 6 } }
@{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'porter'; cond = 'target'; unit = 'Porter'; full = 0; seconds = 10 } }
@{ Keys = @('F5'); Every = 1000; Observe = @{ name = 'pathmate'; cond = 'target'; unit = 'Pathmate'; full = 0; seconds = 10 } }
@{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'stay'; cond = 'wait'; wait = 2.5; seconds = 4 } }
@{ Keys = @('W:2400'); Every = 600000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 5; seconds = 7 } }
@{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'left behind'; cond = 'wait'; wait = 3; seconds = 5 } }
@{ Keys = @('F5'); Every = 1000; Observe = @{ name = 'along'; cond = 'target'; unit = 'Pathmate'; full = 0; seconds = 10 } }
@{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 3 } }
