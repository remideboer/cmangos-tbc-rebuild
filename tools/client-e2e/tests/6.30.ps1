# 6.30 The same buff twice counts once, and afterwards the attack power is what it was.
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = 'cac24cb8'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 320
    Patience = 30
    # Bloodrage gives 10 rage and 10 more over 10 seconds, but rage leaks away without a fight. So the rage for the shouts comes
    # from blows on a dummy as well. The 10 rage over time belong to 6.57.
    Walk = @{ key = 0x57; x = -3688.0; hold = 80 }
    Helpers = @{ F5 = '/cast Battle Shout'; F9 = '/targetenemy'; F7 = '/startattack'; F8 = '/stopattack' }
    Watch = @{ rage = $true; own = $true; power = $true; auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 6 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'bloodrage'; cond = 'cast'; spell = 'Bloodrage'; seconds = 40; setup = 'Bloodrage was not cast' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Theramore Combat Dummy'; full = 0; range = 4; seconds = 45; clear = 'F9'; setup = 'no dummy in melee range' } }
        @{ Keys = @('F7', 'F5'); Every = 1700; Observe = @{ name = 'shout'; cond = 'buff'; who = 'player'; spell = 'Battle Shout'; seconds = 90; setup = 'no Battle Shout' } }
        @{ Keys = @(); Observe = @{ name = 'once'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @('F5', 'F7'); Every = 1700; Observe = @{ name = 'again'; cond = 'cast'; spell = 'Battle Shout'; seconds = 80; setup = 'no second Battle Shout' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'twice'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'faded'; who = 'player'; spell = 'Battle Shout'; seconds = 130 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'Frost Armor and other buffs', 'The same buff from two players'
    Judge = {
        $blood = First (Lines 'cast' 'succeeded;spell=Bloodrage')
        if ($blood) {
            $rage = @(Lines 'rage'); $was = Last @($rage | Where-Object At -lt ($blood.At - 0.3))
            $now = First @($rage | Where-Object { $_.At -ge $blood.At - 0.3 -and $_.At -le $blood.At + 1 -and $_.F.now -ge 10 })
            Check 'Bloodrage puts 10 rage on the bar' $(if ($was -and $was.F.now -ge 10) { $null } else { [bool] $now }) $(if ($now) { '{0} rage {1:0.0} s after it' -f $now.F.now, ($now.At - $blood.At) } else { 'no rage within a second' })
        }
        if ($blood) {
            # 16% of the base health, 711 at level 70 (TC-6.57). Nobody strikes yet.
            $own = @(Lines 'own'); $had = Last @($own | Where-Object At -lt ($blood.At - 0.3))
            $left = (@($own | Where-Object { $_.At -ge $blood.At - 0.3 -and $_.At -le $blood.At + 1 } | ForEach-Object { $_.F.health }) | Measure-Object -Minimum).Minimum
            $cost = if ($had -and $null -ne $left) { $had.F.health - $left } else { 0 }
            Check 'Bloodrage costs health, about 711' $(if ($had) { $cost -ge 600 -and $cost -le 800 }) "$cost"
        }
        $casts = @(Lines 'cast' 'succeeded;spell=Battle Shout')
        $power = { param($at) (Last @(Lines 'power' | Where-Object At -le $at)).F.attack }
        if ($casts.Count -lt 2) { return }
        $none = & $power ($casts[0].At - 0.5)
        $one = & $power ($casts[1].At - 0.5)
        $two = & $power ($casts[1].At + 1.5)
        Check 'Battle Shout raises the attack power' ($one -gt $none) "$none -> $one"
        Check 'A second one adds nothing' ($two -eq $one) "$one -> $two"
        $gone = First (Lines 'met' 'gone')
        Check 'It ends 2 minutes after the second' $(if ($gone) { [math]::Abs($gone.At - $casts[-1].At - 120) -le 3 } elseif ($timeouts -contains 'gone') { $false }) $(if ($gone) { '{0:0} s' -f ($gone.At - $casts[-1].At) } else { 'it stays' })
        $end = if ($gone) { & $power $finished.At }
        Check 'Afterwards the attack power is as before' $(if ($gone) { $end -eq $none }) "$none before, $end after"
    }
}
