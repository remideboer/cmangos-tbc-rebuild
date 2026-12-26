# 6.200 Terrify of a Scorpid Terror: for 4 seconds the character runs by itself and does not strike; after that the player steers again.
$enemy = 'Scorpid Terror'
@{
    Account = 'tester14'; Character = 'Trembler'; NeedsCommit = '676370af'
    Seconds = 472
    Patience = 30
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; marks = $true; auras = $true; control = $true; position = $true; plates = $true; near = $true; own = $true; combat = $true; enemy = $enemy }
    Steps = @(
        # It walks a route of some 60 yards.
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'comes'; cond = 'target'; unit = $enemy; full = 0; seconds = 150; clear = 'F9'; setup = 'the scorpid did not pass' } }
        # After a new start of the world the warrior looks at its route, 45 yards away.
        @{ Keys = @('W:3500'); Every = 60000; Observe = @{ name = 'ahead'; cond = 'wait'; wait = 4.5; seconds = 7 } }
        # It attacks by itself, and frightens 9 seconds later: no time to turn to it first, which failed in round eleven.
        @{ Keys = @('A:250', 'W:1400'); Every = 1600; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 100; setup = 'the scorpid did not attack' } }
        # All the way round in six seconds, so that one blow lands: without any the check on blows says nothing.
        @{ Keys = @('A:250', 'F7'); Every = 700; Observe = @{ name = 'fear'; cond = 'control'; on = $false; seconds = 45 } }
        # Keys that must do nothing.
        @{ Keys = @('W:300', 'F7'); Every = 700; Observe = @{ name = 'free'; cond = 'control'; on = $true; seconds = 14 } }
        @{ Keys = @('S:800'); Every = 60000; Observe = @{ name = 'steer'; cond = 'wait'; wait = 2; seconds = 4 } }
        # Not judged: a dead scorpid lets the character log out.
        @{ Keys = @('F9', 'F7', 'A:200'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 40 } }
    )
    NotProven = 'The way it runs; see the pictures', 'Fear on more than one player'
    Problem = {
        $other = OtherAttacker 'Scorpid Terror'; $fear = Step 'fear'
        if ($other) { $other }
        elseif ($fear -and !$fear.Met -and !(Carried 'debuffs' 'Terrify')) { 'the scorpid did not frighten the warrior' }
    }
    Judge = {
        $debuff = First @(Spans 'debuffs' 'Terrify'); $fear = Step 'fear'; $free = Step 'free'; $steer = Step 'steer'
        Check 'Terrify takes the control away' $(if ($fear) { $fear.Met }) $(if ($fear.Met) { "at $($fear.To) s" } else { 'the player kept it' })
        if (!$fear -or !$fear.Met) { return }
        $lost = First @(Lines 'control' 'on=0'); $back = First @(Lines 'control' 'on=1' | Where-Object At -gt $lost.At)
        $long = if ($back) { $back.At - $lost.At }
        Check 'for 4 seconds' $(if ($long) { [math]::Abs($long - 4) -le 0.8 } elseif ($free) { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'it did not come back' })
        $end = if ($back) { $back.At } else { $finished.At }
        Check 'The debuff goes at the same time' $(if ($debuff -and $debuff.To -and $back) { [math]::Abs($debuff.To - $back.At) -le 0.8 }) $(if ($debuff.To) { '{0:0.0} s' -f ($debuff.To - $debuff.From) })
        $path = @(Lines 'position' | Where-Object { $_.At -gt $lost.At + 0.3 -and $_.At -lt $end })
        Check 'The character runs around' $(if ($path.Count -ge 3) { $true } elseif ($long -ge 3) { $false }) "$($path.Count) places"
        $blows = @(Lines 'log' 'SWING_', 'by=Trembler' | Where-Object { $_.At -gt $lost.At + 0.3 -and $_.At -lt $end - 0.1 })
        Check 'It does not strike meanwhile' $(if ($blows.Count) { $false } elseif ($long -ge 3 -and @(Lines 'log' 'SWING_', 'by=Trembler').Count) { $true }) "$($blows.Count) blows"
        $own = @(Lines 'position' | Where-Object { $steer -and $_.At -gt $steer.From + 0.1 -and $_.At -le $steer.To })
        Check 'After it the keys work again' $(if ($steer -and $free.Met) { $own.Count -ge 2 }) "$($own.Count) places"
    }
}
