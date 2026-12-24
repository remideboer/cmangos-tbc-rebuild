# 6.5 and 6.50 Victory Rush: the button lights up after a kill, goes out after use, and by itself after 20 seconds.
# Two enemies that stand together: the second one is there to use it on, and its death lights the button again.
$one = 'Garrick Padfoot'; $two = 'Defias Thug'
@{
    Account = 'tester3'; Character = 'Victory'; NeedsCommit = '6409fd70'
    Place = @{ map = 0; x = -9058.8; y = -449.1; radius = 6; fix = 'The start place in content/testers must be the one 12 yards from Garrick Padfoot.' }
    Loading = 6 # both come by themselves
    Seconds = 180
    Patience = 30
    Helpers = @{ F9 = "/target $one`n/startattack [nodead]"; F8 = "/target $two"; F7 = '/startattack'; F6 = '/stopattack' }
    Watch = @{ plates = $true; button = 2; deaths = $true; log = $true; cast = $true; own = $true; combat = $true; xp = $true }
    Steps = @(
        # Both attack during the loading screen, and a counterblow can kill him before the first key. Then [nodead] keeps the axe off the second one.
        @{ Keys = @('F9'); Every = 1500; Observe = @{ name = 'kill'; cond = 'death'; unit = $one; seconds = 75; setup = 'Garrick Padfoot did not die' } }
        @{ Keys = @('F8', 'F6'); Every = 300; Observe = @{ name = 'next'; cond = 'target'; unit = $two; full = 0; seconds = 20; setup = 'the second enemy was not there' } }
        @{ Keys = @('A:120', 'F6'); Every = 250; After = 800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 14; setup = 'could not turn to the second enemy' } }
        # Again after a dodge or a miss: that does not use it up.
        @{ Keys = @('2', 'F6'); Every = 400; Observe = @{ name = 'use'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Victory Rush'; by = 'by=Victory'; seconds = 15 } }
        # Row 6.50: the second one keeps striking, and nobody strikes back.
        @{ Keys = @('F6'); Every = 700; Observe = @{ name = 'stay'; cond = 'wait'; wait = 7; seconds = 10 } }
        # It may have walked on, or be another one of that name further away.
        @{ Keys = @('F8', 'A:120'); Every = 250; After = 800; Observe = @{ name = 'face again'; cond = 'ahead'; seconds = 20; setup = 'could not turn to the second enemy again' } }
        @{ Keys = @('W:200', 'F7'); Every = 400; Observe = @{ name = 'reach'; cond = 'reach'; range = 2; seconds = 20; setup = 'the second enemy stayed too far away' } }
        @{ Keys = @('F8', 'F7'); Every = 700; Observe = @{ name = 'kill again'; cond = 'death'; unit = $two; seconds = 40; setup = 'the second enemy did not die' } }
        @{ Keys = @(); Observe = @{ name = 'expire'; cond = 'wait'; wait = 24; seconds = 27 } }
    )
    NotProven = 'The glow of the button; only its colour', 'The amount of damage'
    Problem = {
        $me = 'Victory'
        $first = First (Lines 'death' 'Garrick Padfoot')
        $second = First (Lines 'death' 'Defias Thug')
        $rush = First (Lines 'log' 'spell=Victory Rush', "by=$me")
        $other = First @(Lines 'log' "to=$me" | Where-Object { $_.F.by -notin $me, 'Garrick Padfoot', 'Defias Thug' -and $_.Text -match '^(SWING|SPELL)_(DAMAGE|MISSED)' })
        if ($other) { "$($other.F.by) attacked too" }
        elseif (!$first) { 'Garrick Padfoot did not die' }
        elseif ($second -and !$rush -and !($timeouts -contains 'use')) { 'the second enemy died before Victory Rush' }
        elseif ($rush -and !@(Lines 'log' 'SPELL_DAMAGE;spell=Victory Rush', "by=$me").Count) { "Victory Rush missed ($($rush.F.how))" }
        elseif ($second -and @(Lines 'xp').Count) {
            # A kill without experience lights nothing, and that is right.
            $had = Last @(Lines 'xp' | Where-Object At -lt ($second.At - 0.5))
            $got = First @(Lines 'xp' | Where-Object { $_.At -ge $second.At - 0.5 -and $_.At -le $second.At + 1.5 })
            $again = @(Lines 'button' 'lit=1' | Where-Object { $_.At -ge $second.At - 0.3 -and $_.At -le $second.At + 1.5 }).Count
            if ($had -and !$got -and !$again -and $finished.At -ge $second.At + 1.5) { 'the second kill gave no experience, so it cannot light the button' }
        }
    }
    Judge = {
        $states = @(Lines 'button')
        $first = First (Lines 'death' 'Garrick Padfoot')
        $second = First (Lines 'death' 'Defias Thug')
        if (!$first) { return }
        $before = @($states | Where-Object At -lt ($first.At - 0.3))
        Check 'Button dark before' $(if ($before.Count) { !@($before | Where-Object { $_.F.usable -eq 1 -or $_.F.lit -eq 1 }).Count }) (($before | ForEach-Object Text | Select-Object -Unique) -join ' -> ')
        $lit = First @($states | Where-Object { $_.At -ge $first.At - 0.3 -and $_.F.lit -eq 1 })
        Check 'Button lights up after the kill' ([bool] ($lit -and $lit.At - $first.At -le 1)) $(if ($lit) { '{0:0.0} s after the kill' -f ($lit.At - $first.At) } else { 'never' })
        $rush = First (Lines 'log' 'SPELL_DAMAGE;spell=Victory Rush', 'by=Victory')
        Check 'Victory Rush hits' $(if ($rush) { $true } elseif ($timeouts -contains 'use') { $false }) $(if ($rush) { $rush.Text })
        $killed = $rush -and $second -and $second.At - $rush.At -lt 1
        $dark = First @($states | Where-Object { $rush -and $_.At -ge $rush.At - 0.3 -and $_.F.lit -eq 0 })
        Check 'Button goes out after use' $(if ($killed -or !$rush) { $null } else { [bool] ($dark -and $dark.At - $rush.At -le 1) }) $(if ($killed) { 'it killed the enemy, and that lights it again' } elseif ($dark) { '{0:0.0} s after use' -f ($dark.At - $rush.At) } else { 'still lit' })
        # DurationIndex 18 is 20 seconds.
        $out = First @($states | Where-Object { $second -and $_.At -gt $second.At + 1 -and $_.F.lit -eq 0 })
        $seen = $second -and $finished -and $finished.At - $second.At -ge 22
        Check 'Button goes out by itself after 20 s' $(if ($killed) { $null } elseif ($out) { $out.At - $second.At -ge 19 -and $out.At - $second.At -le 21.5 } elseif ($seen) { $false }) $(if ($out) { '{0:0.0} s after the second kill' -f ($out.At - $second.At) } elseif (@($states | Where-Object { $second -and $_.At -ge $second.At - 0.3 -and $_.F.lit -eq 1 }).Count) { 'still lit' } else { 'not lit again' })

        # Row 6.50. The first kill may not end the fight with the other one.
        $end = if ($second) { $second.At } elseif ($finished) { $finished.At } else { $first.At }
        $blows = @(Lines 'log' 'SWING_', 'by=Defias Thug', 'to=Victory' | Where-Object { $_.At -gt $first.At -and $_.At -lt $end })
        $combat = @(Lines 'combat'); $own = @(Lines 'own' | Sort-Object At)
        $left = First @($combat | Where-Object { $_.At -gt $first.At -and $_.At -lt $end -and $_.F.on -eq 0 })
        Check '6.50 Stays in the fight with the second enemy' $(if ($blows.Count -and $combat.Count) { !$left }) $(if ($left) { 'out of it {0:0.0} s after the first kill' -f ($left.At - $first.At) } else { "$($blows.Count) blows of the second enemy" })
        $rise = $null
        for ($i = 1; $i -lt $own.Count; $i++) {
            if ($own[$i].At -gt $first.At + 0.5 -and $own[$i].At -lt $end -and [int] $own[$i].F.health -gt [int] $own[$i - 1].F.health) { $rise = "$($own[$i - 1].F.health) -> $($own[$i].F.health) at $($own[$i].At) s"; break }
        }
        Check '6.50 No health back in that fight' $(if ($blows.Count -and $own.Count) { !$rise }) $(if ($rise) { $rise } else { 'none' })
        if ($second) {
            $free = First @($combat | Where-Object { $_.At -ge $second.At -and $_.F.on -eq 0 })
            $long = $finished -and $finished.At - $second.At -ge 6
            Check '6.50 Out of the fight after the second kill' $(if ($free) { $free.At - $second.At -le 6 } elseif ($long) { $false }) $(if ($free) { '{0:0.0} s later' -f ($free.At - $second.At) } else { 'still in it' })
            $low = Last @($own | Where-Object At -le $second.At)
            $more = First @($own | Where-Object { $low -and $_.At -gt $second.At -and [int] $_.F.health -gt [int] $low.F.health })
            $whole = $low -and !@($own | Where-Object { [int] $_.F.health -gt [int] $low.F.health }).Count
            Check '6.50 Health comes back afterwards' $(if ($more) { $true } elseif ($low -and !$whole -and $long) { $false }) $(if ($more) { "$($low.F.health) -> $($more.F.health)" } else { 'no more health' })
        }
    }
}
