# 6.193 Under water a bar for the breath runs empty in a minute; then it hurts every 2 seconds. At the surface it fills and goes.
@{
    Account = 'tester14'; Character = 'Diver'; NeedsCommit = '676370af'
    Seconds = 125
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ own = $true; sheet = $true; timers = $true }
    Steps = @(
        # The character starts six yards under the surface.
        @{ Keys = @(); Observe = @{ name = 'dive'; cond = 'timer'; timer = 'BREATH'; on = $true; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'drown'; cond = 'env'; type = 'DROWNING'; count = 2; seconds = 75 } }
        @{ Keys = @('SPACE:3000'); Every = 3300; Observe = @{ name = 'up'; cond = 'timer'; timer = 'BREATH'; on = $false; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'air'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Water Breathing (6.186)', 'The bar for fatigue far from the coast (6.194)', 'Swimming down by hand'
    Judge = {
        $dive = Step 'dive'; $up = Step 'up'; $air = Step 'air'
        Check 'The bar comes' $(if ($dive) { $dive.Met }) $(if ($dive -and $dive.Met) { "at $($dive.To) s" } else { 'no bar' })
        if (!$dive -or !$dive.Met) { return }
        $shown = First (Lines 'timers' 'names=BREATH'); $hurt = @(Lines 'env' 'type=DROWNING'); $first = First $hurt
        Check 'It runs empty in a minute' $(if ($first) { [math]::Abs($first.At - $shown.At - 60) -le 3 } elseif ($finished.At - $shown.At -gt 65) { $false }) $(if ($first) { '{0:0.0} s' -f ($first.At - $shown.At) } else { 'no harm' })
        $most = (First (Lines 'sheet')).F.health
        Check 'Then a fifth of the health' $(if ($first) { $first.F.amount -ge [math]::Floor($most / 5) - 1 -and $first.F.amount -le $most / 5 + 70 }) "$($first.F.amount) of $most"
        Check 'and again after 2 seconds' $(if ($hurt.Count -ge 2) { [math]::Abs($hurt[1].At - $hurt[0].At - 2) -le 0.4 }) $(if ($hurt.Count -ge 2) { '{0:0.0} s' -f ($hurt[1].At - $hurt[0].At) })
        # A swimmer that did not reach the surface goes on drowning.
        $late = @($hurt | Where-Object { $up -and $_.At -gt $up.From + 5 }).Count
        Check 'In the air the bar fills and goes' $(if ($up -and $up.Met) { $true } elseif ($up -and !$late) { $false }) $(if ($up -and $up.Met) { '{0:0.0} s' -f ($up.To - $up.From) } else { 'it stayed' })
        Check 'and nothing hurts any more' $(if ($up -and $up.Met -and $air) { !@($hurt | Where-Object At -gt $up.To).Count })
    }
}
