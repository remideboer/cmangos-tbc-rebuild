# 6.256 Shadowfiend strikes the dummy, gives the priest mana with every blow, and is gone after 15 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Innerfocus'; NeedsCommit = '2d89c2a4'
    Seconds = 130
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/petattack' }
    Watch = @{ log = $true; ally = 'pet'; pet = $true; rage = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Uses mana, so that some can come back.
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'spend'; cond = 'wait'; wait = 9; seconds = 11 } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'summon'; cond = 'pet'; on = $true; seconds = 12 } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'gone'; cond = 'pet'; on = $false; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The look of the fiend; see the pictures'
    Judge = {
        $summon = Step 'summon'; $gone = Step 'gone'
        if (!$summon) { return }
        Check 'Shadowfiend comes' $summon.Met "$((Held 'pet' $summon.To).F.name)"
        if (!$summon.Met -or !$gone) { return }
        $blows = @(Lines 'ally' 'SWING_DAMAGE', "to=$enemy")
        Check 'It strikes the dummy' ($blows.Count -ge 3) "$($blows.Count) times"
        # Two and a half times the damage; what comes back by itself is less.
        $mana = @(Lines 'rage'); $given = 0
        # Full mana hides the rest.
        $most = ($mana | ForEach-Object { $_.F.now } | Measure-Object -Maximum).Maximum
        $room = @($blows | Where-Object { (Held 'rage' ($_.At - 0.2)).F.now + 2.5 * $_.F.amount -le $most })
        foreach ($blow in $room) {
            for ($i = 1; $i -lt $mana.Count; $i++) { if ([math]::Abs($mana[$i].At - $blow.At) -le 0.5 -and $mana[$i].F.now -ge $mana[$i - 1].F.now + 2 * $blow.F.amount) { $given++; break } }
        }
        Check 'and every blow gives mana' $(if ($room.Count -ge 3) { $given -ge $room.Count - 1 }) "$given of $($room.Count)"
        $long = $gone.To - $summon.To
        Check 'It is gone after 15 seconds' ($gone.Met -and [math]::Abs($long - 15) -le 1.5) $(if ($gone.Met) { '{0:0.0} s' -f $long } else { 'it stays' })
    }
}
