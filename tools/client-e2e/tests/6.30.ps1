# 6.30 The same buff twice counts once, and afterwards the attack power is what it was.
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 320
    Patience = 30
    # Button 3, Bloodrage, gives 20 rage in 10 seconds; one Battle Shout costs 10.
    Helpers = @{ F5 = '/cast Battle Shout' }
    Watch = @{ power = $true; auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 6 } }
        @{ Keys = @('3', 'F5'); Every = 1700; Observe = @{ name = 'shout'; cond = 'buff'; who = 'player'; spell = 'Battle Shout'; seconds = 90; setup = 'no Battle Shout' } }
        @{ Keys = @(); Observe = @{ name = 'once'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @('F5', '3'); Every = 1700; Observe = @{ name = 'again'; cond = 'cast'; spell = 'Battle Shout'; seconds = 80; setup = 'no second Battle Shout' } }
        @{ Keys = @(); Observe = @{ name = 'twice'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'faded'; who = 'player'; spell = 'Battle Shout'; seconds = 130 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'Frost Armor and other buffs', 'The same buff from two players'
    Judge = {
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
