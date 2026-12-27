# 6.224 Windfury Totem now and then gives a second blow, and with Flametongue Totem every blow burns.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Chainbolt'; NeedsCommit = '6f19d4cb'
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false # the totems come from helpers, before the record of the packets
    Helpers = @{ F9 = '/targetenemy'; F8 = '/startattack'; F7 = '/cast Windfury Totem'; F6 = '/cast Flametongue Totem'; F5 = '/run DestroyTotem(4)' }
    Watch = @{ log = $true; cast = $true; totems = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 1700; Observe = @{ name = 'wind'; cond = 'totem'; slot = 4; starts = 'Windfury Totem'; seconds = 15; setup = 'no Windfury Totem' } }
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Chainbolt'; seconds = 20; setup = 'no blow on the dummy' } }
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'twice'; cond = 'wait'; wait = 60; seconds = 63 } }
        @{ Keys = @('F6'); Every = 1700; Observe = @{ name = 'fire'; cond = 'totem'; slot = 1; starts = 'Flametongue Totem'; seconds = 15; setup = 'no Flametongue Totem' } }
        @{ Keys = @('F5'); Every = 1000; Observe = @{ name = 'calm'; cond = 'totem'; slot = 4; starts = 'none'; seconds = 10; setup = 'Windfury Totem stayed' } }
        # The wind stays on the weapon for ten seconds.
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'change'; cond = 'wait'; wait = 12; seconds = 14 } }
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'heat'; cond = 'wait'; wait = 20; seconds = 22 } }
    )
    NotProven = 'The exact chance and the attack power of the extra blow (6.252)'
    Judge = {
        $blow = Step 'blow'; $twice = Step 'twice'; $heat = Step 'heat'
        if ($twice) {
            $swings = @(Lines 'log' 'SWING_', 'by=Chainbolt' | Where-Object { $_.At -ge $blow.From -and $_.At -le $twice.To })
            $landed = @($swings | Where-Object { $_.Text -match '^SWING_DAMAGE' }).Count
            $extra = 0
            for ($i = 1; $i -lt $swings.Count; $i++) { if ($swings[$i].At - $swings[$i - 1].At -le 0.6) { $extra++ } }
            # One in five: thirty blows without it happen once in 800 times.
            Check 'With Windfury Totem a blow now and then strikes once more' $(if ($extra) { $true } elseif ($landed -ge 30) { $false }) "$extra extra with $landed blows"
        }
        if ($heat) {
            $landed = @(Lines 'log' 'SWING_DAMAGE', 'by=Chainbolt' | Where-Object { $_.At -gt $heat.From -and $_.At -le $heat.To - 0.6 })
            $cold = @($landed | Where-Object { $at = $_.At; !@(Lines 'log' 'spell=Flametongue Attack', 'by=Chainbolt' | Where-Object { [math]::Abs($_.At - $at) -le 0.6 }).Count })
            Check 'With Flametongue Totem every blow burns' $(if ($landed.Count -ge 3) { !$cold.Count }) "$($landed.Count) blows, $($cold.Count) without fire"
        }
    }
}
