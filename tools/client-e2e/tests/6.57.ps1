# 6.57 Bloodrage costs 16% of the base health at once, gives 10 rage at once and 10 more over 10 seconds.
@{
    Account = 'tester7'; Character = 'Interceptor'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 100
    Patience = 40
    Helpers = @{}
    Watch = @{ rage = $true; own = $true; combat = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 6 } }
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'bloodrage'; cond = 'cast'; spell = 'Bloodrage'; seconds = 40; setup = 'Bloodrage was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'more'; cond = 'wait'; wait = 11; seconds = 14 } }
    )
    NotProven = 'That Bloodrage puts the warrior in a fight', 'Talents that change the amounts'
    Problem = {
        $blood = First (Lines 'cast' 'succeeded;spell=Bloodrage')
        $rage = if ($blood) { Last @(Lines 'rage' | Where-Object At -lt ($blood.At - 0.3)) }
        if ($rage -and $rage.F.now -gt 0) { "there was $($rage.F.now) rage already" }
    }
    Judge = {
        $blood = First (Lines 'cast' 'succeeded;spell=Bloodrage')
        if (!$blood) { return }
        $own = @(Lines 'own'); $had = Last @($own | Where-Object At -lt ($blood.At - 0.3))
        $left = (@($own | Where-Object { $_.At -ge $blood.At - 0.3 -and $_.At -le $blood.At + 1 } | ForEach-Object { $_.F.health }) | Measure-Object -Minimum).Minimum
        $cost = if ($had -and $null -ne $left) { $had.F.health - $left } else { 0 }
        Check 'It costs about 711 health at once' $(if ($had) { $cost -ge 640 -and $cost -le 780 }) "$cost"
        $rage = @(Lines 'rage' | Where-Object { $_.At -ge $blood.At - 0.3 })
        $first = (@($rage | Where-Object At -le ($blood.At + 0.7) | ForEach-Object { $_.F.now }) | Measure-Object -Maximum).Maximum
        Check 'It gives 10 rage at once' ($first -ge 10 -and $first -le 12) "$first"
        $top = (@($rage | Where-Object At -le ($blood.At + 11) | ForEach-Object { $_.F.now }) | Measure-Object -Maximum).Maximum
        $long = $finished -and $finished.At -ge $blood.At + 10
        # The rage for the seconds after the last tick runs away again out of a fight, so 1 less is right too.
        Check 'And 10 more in the next 10 seconds' $(if ($long) { $top -ge 18 -and $top -le 21 }) "$first -> $top"
        $half = (@($rage | Where-Object At -le ($blood.At + 4) | ForEach-Object { $_.F.now }) | Measure-Object -Maximum).Maximum
        Check 'Not all of it at once' $(if ($long) { $half -lt 17 }) "$half after 4 seconds"
    }
}
