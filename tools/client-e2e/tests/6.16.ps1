# 6.16 Silence: the wizard stops its cast, casts nothing for 5 seconds and walks up to the priest.
$enemy = 'Defias Rogue Wizard'
@{
    Account = 'tester4'; Character = 'Hush'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -9185.3; y = -1108.2; radius = 5; fix = 'The start place in content/testers must be the one 18 yards from wizard 81299.' }
    Seconds = 200
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast [target=player] Lesser Heal'; F5 = '/cast Smite' }
    Watch = @{ log = $true; cast = $true; marks = $true; near = $true; enemyCast = $true; position = $true; own = $true; enemy = $enemy }
    Steps = @(
        # Silence, button 1, reaches 20 yards; the wizard wanders up to 7.
        @{ Keys = @('F9', 'W:200'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 40; clear = 'F9'; setup = 'no wizard within 20 yards' } }
        @{ Keys = @('F5'); Every = 2700; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; by = 'by=Hush'; spell = 'spell=Smite'; seconds = 20; setup = 'Smite did not reach the wizard' } }
        # The wizard walked while Smite was cast; from here on it stands and casts (run 20261224-103745).
        @{ Keys = @('W:200'); Every = 700; Observe = @{ name = 'reach'; cond = 'reach'; range = 1; seconds = 20; setup = 'the wizard was not within the range of Silence' } }
        @{ Keys = @(); Observe = @{ name = 'casts'; cond = 'casting'; spell = 'Frostbolt'; left = 1.4; seconds = 25; setup = 'the wizard cast no Frostbolt' } }
        @{ Keys = @('1'); Every = 400; Observe = @{ name = 'silence'; cond = 'debuff'; who = 'target'; spell = 'Silence'; seconds = 5 } }
        @{ Keys = @(); Observe = @{ name = 'speaks'; cond = 'clean'; who = 'target'; spell = 'Silence'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        # Not judged: a dead wizard lets the character log out.
        @{ Keys = @('F5', 'F6'); Every = 2700; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The exact place of the wizard: only whether it is within 10 yards', 'That it casts again afterwards: next to the priest it may fight on with its staff'
    Problem = {
        $other = OtherAttacker 'Defias Rogue Wizard'
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Silence')
        if ($other) { $other }
        elseif ($missed) { "Silence missed ($($missed.F.how))" }
        elseif (!(Carried 'marks' 'Silence') -and !@(Lines 'cast' 'succeeded;spell=Silence').Count) { 'Silence was not cast: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
    }
    Judge = {
        $mute = Carried 'marks' 'Silence'
        Check 'Silence shows on the wizard' ([bool] $mute) $(if ($mute) { "at $($mute.From) s" } else { 'never' })
        if (!$mute) { return }
        $long = if ($mute.To) { $mute.To - $mute.From }
        # DurationIndex 28 is 5 seconds.
        Check 'It lasts 5 seconds' $(if ($long) { $long -ge 4.3 -and $long -le 5.7 } elseif ($timeouts -contains 'speaks') { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'did not end' })
        $end = if ($mute.To) { $mute.To } else { $mute.From + 5 }
        $bars = @(Lines 'enemycast')
        $running = Last @($bars | Where-Object At -lt ($mute.From - 0.05))
        $gone = First @($bars | Where-Object { $_.At -ge $mute.From - 0.05 -and $_.F.spell -eq 'none' })
        Check 'It stops the cast' $(if (!$running -or $running.F.spell -eq 'none') { $null } else { [bool] ($gone -and $gone.At - $mute.From -le 0.6) }) $(if (!$running -or $running.F.spell -eq 'none') { 'there was no cast' } elseif ($gone) { '{0:0.0} s after Silence' -f ($gone.At - $mute.From) } else { 'the bar went on' })
        $cast = First @($bars | Where-Object { $_.At -gt $mute.From + 0.1 -and $_.At -lt $end - 0.2 -and $_.F.spell -ne 'none' })
        Check 'It casts nothing meanwhile' (!$cast) $(if ($cast) { "$($cast.F.spell) after $('{0:0.0}' -f ($cast.At - $mute.From)) s" })
        $far = Last @(Lines 'near' | Where-Object At -le $mute.From)
        $near = First @(Lines 'near' 'ten=1' | Where-Object { $_.At -gt $mute.From -and $_.At -le $end + 1 })
        Check 'It walks up' $(if (!$far -or $far.F.ten -eq 1) { $null } else { [bool] $near }) $(if (!$far -or $far.F.ten -eq 1) { 'it already stood within 10 yards' } elseif ($near) { 'within 10 yards after {0:0.0} s' -f ($near.At - $mute.From) } else { 'never within 10 yards' })
    }
}
