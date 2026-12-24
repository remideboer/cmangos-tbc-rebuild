# 6.7 An enemy runs away at 15% health, strikes nobody meanwhile and comes back after about 10 seconds.
$enemy = 'Razormane Water Seeker'
@{
    Account = 'tester3'; Character = 'Runaway'; NeedsCommit = '6409fd70'
    Place = @{ map = 1; x = -88.0; y = -2758.5; radius = 6; fix = 'The start place in content/testers must be the one 10 yards from Water Seeker 20378.' }
    Loading = 6 # it comes by itself
    Seconds = 240
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ near = $true; deaths = $true; previous = $true; auras = $true; log = $true; own = $true; enemy = $enemy }
    Steps = @(
        # Up to 5 minutes after it died the enemy is not there yet.
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 60; clear = 'F9'; setup = 'no Water Seeker' } }
        @{ Keys = @('F7', 'W:200'); Every = 800; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Water Seeker did not attack' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'low'; cond = 'low'; at = 15; seconds = 120; setup = 'the Water Seeker did not get to 15% alive' } }
        # From here nobody strikes it. The character does not walk.
        @{ Keys = @('F8'); Every = 400; Observe = @{ name = 'runs'; cond = 'apart'; seconds = 12 } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'returns'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 30 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 40 } }
        # For 6.14, which starts with the health of this moment.
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'healthy'; who = 'player'; full = 90; spare = $true; seconds = 60 } }
    )
    NotProven = 'The words "attempts to run away in fear"', 'The way that it runs: only whether it is within 10 yards'
    Problem = {
        $other = OtherAttacker $definition.Watch.enemy
        $away = First @(Lines 'near' 'ten=0' | Where-Object { $low = First (Lines 'met' 'low'); $low -and $_.At -ge $low.At - 0.5 })
        $dead = First (Lines 'enemy' 'dead=1')
        if ($other) { $other } elseif ($dead -and (!$away -or $dead.At -lt $away.At)) { "$($definition.Watch.enemy) died before it could run" }
    }
    Judge = {
        $low = First (Lines 'met' 'low')
        if (!$low) { return }
        # A dead character is taken to the graveyard, and that is far away too. The run itself takes the enemy 10 yards off within a few seconds.
        $died = First @(Lines 'death' $definition.Character | Where-Object At -ge $low.At)
        $away = First @(Lines 'near' 'ten=0' | Where-Object { $_.At -ge $low.At - 0.5 -and (!$died -or $_.At -lt $died.At) })
        # It can also run to places within 10 yards. Then it says so and strikes nobody, and only the pictures show the run.
        $says = First @(Lines 'emote' 'run away')
        $from = if ($says) { $says.At } else { $low.At }
        $struck = @(Lines 'log' "by=$($definition.Watch.enemy)" | Where-Object { $_.Text -match '_(DAMAGE|MISSED)' -and $_.At -gt $from + 0.3 -and $_.At -lt $from + 7 })
        $calm = !$away -and !$died -and !$struck.Count -and @(Lines 'log' "by=$($definition.Watch.enemy)" | Where-Object At -ge ($from + 7)).Count
        Check 'It runs away at 15% health' $(if ($away) { $true } elseif ($calm) { $null } elseif (!$died -or $died.At - $low.At -ge 10) { $false }) $(if ($away) { 'more than 10 yards away after {0:0.0} s' -f ($away.At - $low.At) }
            elseif ($calm) { 'it strikes nobody for 7 s, but stays within 10 yards' } elseif ($died) { 'it stays, and kills the character {0:0.0} s later' -f ($died.At - $low.At) } else { 'it stays' })
        if (!$away) { return }
        # The Logger also throws; that is a blow too.
        $blows = @(Lines 'log' "by=$($definition.Watch.enemy)" | Where-Object { $_.Text -match '_(DAMAGE|MISSED)' })
        $next = First @($blows | Where-Object At -gt $away.At)
        # EventAI action 25 lasts 10 seconds, and it was already under way before it was 10 yards off.
        $seen = $finished -and $finished.At - $away.At -ge 7
        Check 'No blow while it runs' $(if ($next) { $next.At - $away.At -ge 6 } elseif ($seen) { $true }) $(if ($next) { 'next blow {0:0.0} s later' -f ($next.At - $away.At) } else { 'none' })
        Check 'It comes back to the fight' $(if ($next) { $true } elseif ($timeouts -contains 'returns') { $false }) $(if ($next) { '{0:0.0} s after the start of the run' -f ($next.At - $low.At) } else { 'not within 30 s' })
    }
}
