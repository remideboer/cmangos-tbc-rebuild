# 6.60 Blink has a price in percent of the base mana, about 470 at level 70, and moves the mage 20 yards (6.104).
# Right after 6.56 it also tells whether the world goes on without its last player (6.78 and 6.106).
@{
    Account = 'tester7'; Character = 'Blinker'; NeedsCommit = '08a87d5c'
    Ticks = $true
    Seconds = 90
    Patience = 40
    Helpers = @{}
    Watch = @{ rage = $true; cast = $true; position = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 6 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'blink'; cond = 'cast'; spell = 'Blink'; seconds = 40; setup = 'Blink was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('W:700'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That Blink frees from a stun or a root', 'Other spells with a price in percent', 'Blink against a wall'
    Judge = {
        $blink = First (Lines 'cast' 'succeeded;spell=Blink')
        if (!$blink) { return }
        # The record calls it rage; for a mage the client gives mana there.
        $mana = @(Lines 'rage'); $had = Last @($mana | Where-Object At -lt ($blink.At - 0.3))
        $left = (@($mana | Where-Object { $_.At -ge $blink.At - 0.3 -and $_.At -le $blink.At + 1 } | ForEach-Object { $_.F.now }) | Measure-Object -Minimum).Minimum
        if ($null -eq $left -and $had) { $left = $had.F.now }
        $cost = if ($had) { $had.F.now - $left }
        Check 'Blink costs about 470 mana at once' $(if ($had) { $cost -ge 440 -and $cost -le 500 }) $(if ($had) { "$($had.F.now) -> $left" })
        $path = @(Lines 'position'); $from = Last @($path | Where-Object At -le ($blink.At - 0.3)); $to = Last @($path | Where-Object At -le ($blink.At + 1.5))
        $moved = if ($from -and $to) { [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * 5250 / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * 3500 / 1e6, 2)) } else { 0 }
        Check 'The mage is 20 yards further' $(if ($path.Count) { $moved -ge 17 -and $moved -le 23 }) ('{0:0.0} yards' -f $moved)
        # A server that thinks the mage still stands at the start pulls it back.
        $walk = First (Lines 'step' 'walk'); if (!$walk) { return }
        $stood = Last @($path | Where-Object At -le $walk.At); $end = Last $path
        $walked = if ($stood) { [math]::Sqrt([math]::Pow(($end.F.x - $stood.F.x) * 5250 / 1e6, 2) + [math]::Pow(($end.F.y - $stood.F.y) * 3500 / 1e6, 2)) } else { 0 }
        Check 'And walks on from there' $(if ($walked -gt 10) { $false } elseif ($walked -ge 2) { $true }) ('{0:0.0} yards' -f $walked)
    }
}
