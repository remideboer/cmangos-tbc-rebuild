# 6.18 Hammer of Justice: 3 seconds long the bear neither strikes nor follows, and then it fights on.
@{
    Account = 'tester4'; Character = 'Hammer'; NeedsCommit = 'f9c317ed'
    Place = @{ map = 0; x = -9688.7; y = -565.9; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 260
    Patience = 30
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast [target=player] Holy Light' }
    Watch = @{ log = $true; cast = $true; marks = $true; near = $true; position = $true; plates = $true; own = $true; enemy = 'Young Forest Bear' }
    Steps = @(
        # Beyond 41 yards nothing is selected; A turns to the left until an enemy of that name is in front.
        @{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = 'Young Forest Bear'; full = 0; seconds = 50; clear = 'F9'; setup = 'no bear' } }
        @{ Keys = @('W:600'); Every = 900; Observe = @{ name = 'closer'; cond = 'view'; seconds = 30; setup = 'the bear did not come into view' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the bear' } }
        @{ Keys = @('W:300', 'F7'); Every = 500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Young Forest Bear'; seconds = 40; setup = 'the bear did not strike back' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the bear in the fight' } }
        @{ Keys = @('2'); Every = 1000; Observe = @{ name = 'stun'; cond = 'debuff'; who = 'target'; spell = 'Hammer of Justice'; seconds = 8 } }
        # Backwards, once: 9 yards in 2 seconds. A bear that is not stunned stays at the heels.
        @{ Keys = @('S:2000'); Every = 9000; Observe = @{ name = 'away'; cond = 'clean'; who = 'target'; spell = 'Hammer of Justice'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'fights on'; cond = 'log'; kind = 'SWING_'; by = 'by=Young Forest Bear'; seconds = 15 } }
        # Not judged: a dead bear lets the character log out.
        @{ Keys = @('F7', 'F6', 'F7', 'F7', 'F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The stars above the head and the stunned pose of the bear; see the picture of "stun"',
        'The exact place of the bear: only whether it is within 10 yards'
    Problem = {
        $other = OtherAttacker 'Young Forest Bear'
        if ($other) { $other }
        elseif (!(Carried 'marks' 'Hammer of Justice')) {
            $missed = First (Lines 'log' 'SPELL_MISSED', 'spell=Hammer of Justice')
            if ($missed) { "Hammer of Justice missed ($($missed.F.how))" }
            elseif (!@(Lines 'cast' 'succeeded;spell=Hammer of Justice').Count) { 'Hammer of Justice was not cast: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
        }
    }
    Judge = {
        $stun = Carried 'marks' 'Hammer of Justice'
        Check 'Hammer of Justice shows on the bear' ([bool] $stun) $(if ($stun) { "at $($stun.From) s" } else { 'never' })
        if (!$stun) { return }
        $long = if ($stun.To) { $stun.To - $stun.From }
        Check 'It lasts 3 seconds' $(if ($long) { $long -ge 2.5 -and $long -le 3.7 } elseif ($timeouts -contains 'away') { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'did not end within 8 s' })
        $end = if ($stun.To) { $stun.To } else { $stun.From + 3 }
        $swings = @(Lines 'log' 'SWING_', 'by=Young Forest Bear')
        # A blow and the stun can come in the same tick.
        $during = @($swings | Where-Object { $_.At -gt $stun.From + 0.15 -and $_.At -lt $end - 0.1 })
        Check 'No blow during the stun' $(if ($during.Count) { $false } elseif ($long -ge 2.5) { $true }) "$($during.Count) blows"
        # A position is only written down when it changes.
        $path = @(@(Last @(Lines 'position' | Where-Object At -le $stun.From)) + @(Lines 'position' | Where-Object { $_.At -gt $stun.From -and $_.At -le $end }))
        $yards = if ($path.Count -gt 1) { [math]::Sqrt([math]::Pow(($path[-1].F.x - $path[0].F.x) * 3470.83 / 1e6, 2) + [math]::Pow(($path[-1].F.y - $path[0].F.y) * 2314.58 / 1e6, 2)) } else { 0 }
        $near = Last @(Lines 'near' | Where-Object At -le $end)
        # Less than 8 yards back says nothing: the bear may stand within 10 yards without having moved.
        Check 'The bear does not follow' $(if ($near -and $near.F.ten -eq 0) { $true } elseif ($yards -ge 8) { $false }) ('{0:0.0} yards back, bear within 10 yards: {1}' -f $yards, $(if ($near) { $near.F.ten }))
        $next = First @($swings | Where-Object At -ge $end)
        Check 'The bear fights on' $(if ($next) { $true } elseif ($timeouts -contains 'fights on') { $false }) $(if ($next) { '{0:0.0} s after the stun' -f ($next.At - $end) } else { 'no blow within 15 s' })
    }
}
