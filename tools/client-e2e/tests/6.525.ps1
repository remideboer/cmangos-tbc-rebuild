# 6.525 Under the roof of Ironforge one stays on the pony; in the bank one stands on the ground.
@{
    Account = 'tester23'; Character = 'Ringrider'; NeedsCommit = 'c79f2f57'
    Place = @{ map = 0; x = -4910.5; y = -969; radius = 1.5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 110
    Patience = 30
    Watch = @{ auras = $true; position = $true; cast = $true; place = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 18; seconds = 21 } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Pony'; seconds = 30; setup = 'no pony, see 6.430' } }
        # Eleven yards along the street and back.
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'street'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('E:1200'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # The bank begins after twenty yards, up a few steps.
        @{ Keys = @('W:3000'); Every = 60000; Observe = @{ name = 'bank'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'Other cities under a roof, such as the Undercity', 'A longer ride than eleven yards there and back'
    Problem = {
        $street = Step 'street'; $bank = Step 'bank'
        if ($street -and (PeakSpeed $street.From $street.To 790.63 527.60) -lt 4) { 'the character did not ride along the street' } # yards, WorldMapArea.dbc Ironforge
        elseif ($bank -and !(Lines 'place' 'inside=1')) { 'the client never had the character indoors' }
    }
    Judge = {
        $street = Step 'street'; $back = Step 'back'; $bank = Step 'bank'
        if (!$back) { return }
        $pony = First @(Spans 'buffs' 'Travel Pony')
        $speed = PeakSpeed $street.From $street.To 790.63 527.60
        $kept = $pony -and (!$pony.To -or $pony.To -gt $back.To)
        Check 'In the street the player stays on the pony' ([bool] $kept) $(if ($kept) { '{0:0.0} yards a second' -f $speed } else { '{0:0.0} s after it came' -f ($pony.To - $pony.From) })
        if (!$bank -or !$kept) { return }
        $door = First @(Lines 'place' 'inside=1' | Where-Object At -gt $bank.From)
        if (!$door) { return }
        $late = if ($pony.To) { $pony.To - $door.At }
        Check 'In the bank the player gets off' $(if ($null -eq $late) { $false } else { $late -ge -0.6 -and $late -le 2 }) $(if ($null -ne $late) { '{0:0.0} s after the door' -f $late } else { 'still on it' })
        Check 'and the client shows nobody in the saddle' ((Held 'place' $bank.To).F.rides -eq 0) (Held 'place' $bank.To).Text
    }
}
