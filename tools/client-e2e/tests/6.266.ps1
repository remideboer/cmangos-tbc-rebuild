# 6.266 A campfire burns who stands in it, every 3 seconds, and stops when he leaves. Row 6.365: always as much, never critical.
@{
    Account = 'tester15'; Character = 'Wardbreaker'; NeedsCommit = '6f19d4cb'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = '/stopattack' }
    Watch = @{ log = $true; own = $true; position = $true; combat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 16 } }
        @{ Keys = @('W:150'); Every = 1300; Observe = @{ name = 'burnt'; cond = 'env'; type = 'FIRE'; seconds = 35; setup = 'the fire was not reached' } }
        @{ Keys = @(); Observe = @{ name = 'stand'; cond = 'wait'; wait = 10; seconds = 12 } }
        @{ Keys = @('S:1500'); Every = 60000; Observe = @{ name = 'leave'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'cool'; cond = 'wait'; wait = 7; seconds = 9 } }
    )
    NotProven = 'The sound'
    Judge = {
        $stand = Step 'stand'; $cool = Step 'cool'
        if (!$stand) { return }
        $burns = @(Lines 'env' 'type=FIRE')
        $in = @($burns | Where-Object At -le $stand.To)
        $gaps = @(for ($i = 1; $i -lt $in.Count; $i++) { [math]::Round($in[$i].At - $in[$i - 1].At, 1) })
        Check 'It burns again and again' ($in.Count -ge 3) "$($in.Count) times: $(($in | ForEach-Object { $_.F.amount }) -join ', ')"
        if ($gaps.Count) { Check 'every 3 seconds' (!@($gaps | Where-Object { $_ -lt 2.6 -or $_ -gt 3.6 }).Count) "$($gaps -join ', ') s apart" }
        if ($in.Count -ge 2) { Check '6.365 Every time the same amount' (@($in | ForEach-Object { $_.F.amount } | Select-Object -Unique).Count -eq 1) "$(($in | ForEach-Object { $_.F.amount }) -join ', ')" }
        if ($cool) { $late = @($burns | Where-Object At -gt $cool.From).Count; Check 'Outside the fire it stops' (!$late) "$late times" }
    }
}
