# 6.191 A fall of 41 yards from a rock in Thousand Needles takes half of the health. 6.191-slow does the same with Slow Fall.
@{
    Account = 'tester14'; Character = 'Plummet'; NeedsCommit = '676370af'
    Place = @{ map = 1; x = -6118; y = -3248; radius = 3; fix = 'Only a new start of the world puts the character back on the rock.' }
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ own = $true; sheet = $true; position = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        # Eight yards to the edge; the character runs on after the fall.
        @{ Keys = @('W:3000'); Every = 60000; Observe = @{ name = 'fall'; cond = 'env'; type = 'FALLING'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'A deadly fall', 'The cry and the number above the character; see the picture'
    Problem = {
        $fall = Step 'fall'; $from = if ($fall) { Held 'position' $fall.From }
        $to = Last (Lines 'position')
        if ($from -and $to -and [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * 4400 / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * 2933.3 / 1e6, 2)) -lt 14) { 'the character did not run over the edge' }
    }
    Judge = {
        $step = Step 'fall'; $falls = @(Lines 'env' 'type=FALLING'); $fall = First $falls
        $most = if ($step) { (Held 'sheet' $step.From).F.health }
        Check 'The fall hurts' $(if ($fall) { $true } elseif ($step -and !$step.Met) { $false }) "$($falls.Count) times"
        if (!$fall -or !$most) { return }
        $part = 100.0 * $fall.F.amount / $most
        Check 'It takes half of the health' ($part -ge 44 -and $part -le 57) ('{0} of {1}, {2:0}%' -f $fall.F.amount, $most, $part)
        # The health comes back by itself, a little at a time.
        $own = First @(Lines 'own' | Where-Object { $_.At -ge $fall.At - 0.2 -and $_.F.health -lt $most })
        Check 'The health bar shows it' $(if ($own) { [math]::Abs($most - $fall.F.amount - $own.F.health) -le 120 } else { $false }) "$($own.F.health) left"
        Check 'Once' ($falls.Count -eq 1) "$($falls.Count)"
    }
}
