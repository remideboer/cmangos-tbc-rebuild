# 2.4 Charge on a practice dummy: run, stop in front, swing by itself. The dummy recovers and never dies.
$dummy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = '6409fd70'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'Run place-execute.ps1.' }
    # S, backwards. The front dummies stand at x = -3685.1 (creature 30532), so this leaves 12 yards; the rear ones at -3693.9 are too close.
    Walk = @{ key = 0x53; x = -3697.0; hold = 400 }
    Seconds = 420
    Patience = 40 # until the dummy is whole again and the client may log out
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F8 = '/stopattack' }
    # Button 4 (Execute) has melee range; the add-on only asks for its range, nobody presses it.
    Watch = @{ position = $true; melee = 4; enemy = $dummy; log = $true; cast = $true }
    Steps = @(
        # Charge itself has the range 8 to 25 yards, so button 2 tells whether the distance is right.
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $dummy; full = 100; range = 2; seconds = 45; clear = 'F9'; setup = 'no whole dummy at charge distance' } }
        # Nothing but button 2: the swing has to come by itself.
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'charge'; cond = 'log'; kind = 'SWING_'; by = 'by=Execute'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'lethal'; cond = 'full'; low = 15; seconds = 240 } }
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'hurt'; cond = 'damaged'; seconds = 20; setup = 'the second fight did not start' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'quiet'; cond = 'full'; low = 98; seconds = 25 } }
    )
    NotProven = 'Look of the running animation; the first two pictures only show before and after',
        'That the dummy stays on its spot: an add-on cannot read the place of a creature. Compare the pictures',
        'That it cannot be looted, other than that it never dies'
    Problem = {
        $positions = @(Lines 'position')
        if ($positions.Count -and !@($positions | Where-Object { $_.F.x -or $_.F.y }).Count) { 'no map position from the client' }
        # The practicing guards hit dummies too. Such a dummy resets on its own clock.
        $charged = First (Lines 'cast' 'succeeded;spell=Charge')
        $state = Last @(Lines 'enemy' | Where-Object { $charged -and $_.At -lt $charged.At })
        if ($state -and $state.F.health -lt 100) { "the dummy was already in a fight, at $($state.F.health)%" }
    }
    Judge = {
        $wide = 5250; $high = 3500 # yards, WorldMapArea.dbc Dustwallow
        $speed = 27 # yards per second, ChargeMove.java:22
        $charge = First (Lines 'cast' 'succeeded;spell=Charge')
        Check 'Charge is cast' ([bool] $charge) $(if ($charge) { "at $($charge.At) s" } else { 'errors: ' + (((Lines 'error') | ForEach-Object Text | Select-Object -Unique) -join ', ') })
        if (!$charge) { return }

        $path = @(Lines 'position')
        $from = Last @($path | Where-Object { $_.At -le $charge.At - 0.3 })
        $during = @($path | Where-Object { $_.At -gt $charge.At - 0.3 -and $_.At -le $charge.At + 2 })
        $to = Last $during
        $yards = { param($a, $b) [math]::Sqrt([math]::Pow(($a.F.x - $b.F.x) * $wide / 1e6, 2) + [math]::Pow(($a.F.y - $b.F.y) * $high / 1e6, 2)) }
        $moved = if ($from -and $to) { & $yards $from $to } else { 0 }
        Check 'The player moves to the dummy' $(if ($path.Count) { $moved -ge 5 }) ('{0:0.0} yards' -f $moved)
        $between = @($during | Where-Object { $from -and (& $yards $from $_) -gt 1 -and (& $yards $_ $to) -gt 1 })
        $took = if ($to) { $to.At - $charge.At } else { 0 }
        Check 'The player runs, no jump' $(if ($moved -ge 5) { $between.Count -ge 2 -and $took -le $moved / $speed + 0.8 }) ('{0} places on the way, {1:0.00} s' -f $between.Count, $took)
        $near = Last @(Lines 'melee' | Where-Object { $_.At -le $charge.At + 2.5 })
        Check 'Stops within melee range' ([bool] ($near -and $near.F.near -eq 1)) $(if ($near) { $near.Text })
        $swing = First @(Lines 'log' 'SWING_', 'by=Execute' | Where-Object At -ge $charge.At)
        # The first swing falls on arrival; an axe swings every 3.8 seconds.
        Check 'Starts to swing without another key' ([bool] ($swing -and $swing.At - $charge.At -le 5)) $(if ($swing) { '{0:0.0} s after the cast' -f ($swing.At - $charge.At) } else { 'no swing' })

        $enemy = @(Lines 'enemy')
        $hits = @(Lines 'log' 'SWING_DAMAGE', 'by=Execute')
        $full = $null; $low = $null
        foreach ($e in $enemy) {
            if ($e.F.health -le 15) { $low = $e }
            elseif ($low -and $e.F.health -ge 99) { $full = $e; break }
        }
        $blow = if ($full) { Last @($hits | Where-Object At -le $full.At) }
        # TrainingDummies.java:20: the next tick after the lethal hit.
        Check 'Full again at once after the lethal blow' $(if ($full) { $blow -and $full.At - $blow.At -le 2 } elseif ($low) { $false }) $(if ($full -and $blow) { '{0:0.0} s after the last hit' -f ($full.At - $blow.At) } else { 'not seen' })
        Check 'The dummy never dies' $(if ($low) { !@($enemy | Where-Object { $_.F.dead -eq 1 }).Count }) "lowest $((($enemy | ForEach-Object { $_.F.health }) | Measure-Object -Minimum).Minimum)%"

        # EventAI action 20 of the dummy switches its melee off at spawn. A miss is a swing too.
        $back = @(Lines 'log' 'SWING_', 'by=Theramore Combat Dummy', 'to=Execute')
        Check 'The dummy never hits back' $(if ($back.Count) { $false } elseif ($hits.Count) { $true }) "$($back.Count) swings"

        $stopped = First (Lines 'step' 'quiet')
        if ($stopped) {
            $last = Last $hits
            $recovered = First @($enemy | Where-Object { $_.At -ge $last.At -and $_.F.health -ge 99 })
            $struck = @(Lines 'log' 'SWING_DAMAGE', 'to=Execute' | Where-Object At -ge $last.At | Measure-Object).Count
            $gap = if ($recovered) { $recovered.At - $last.At }
            # TrainingDummies.java:9 QUIET_MS = 10 s.
            Check 'Full again after 10 seconds without hits' ([bool] ($recovered -and $gap -ge 9 -and $gap -le 13)) $(if ($recovered) { '{0:0.0} s after the last hit' -f $gap } else { "not within 25 s; the dummy hit the player $struck times" })
        } else { Check 'Full again after 10 seconds without hits' $null 'not reached' }
    }
}
