# 6.46 The Defias Dockmaster calls three bodyguards 1.5 seconds after the pull; they attack at once.
$enemy = 'Defias Dockmaster'; $worker = 'Defias Dockworker'
@{
    Account = 'tester6'; Character = 'Bodyguard'; NeedsCommit = 'f4f31ab3'
    Place = @{ map = 0; x = -9908; y = -129; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 410
    Patience = 5 # four enemies: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/target Defias Bodyguard'; F7 = '/startattack'
        # Only the living: a dead one gives way to the nearest enemy in front.
        F6 = "/target $worker`n/targetenemy [dead]`n/startattack [nodead]" }
    Watch = @{ log = $true; deaths = $true; combat = $true; who = $true; own = $true; position = $true; foes = 'Defias Bodyguard'; enemy = $enemy }
    Steps = @(
        # Bodyguards of an earlier fight stay for two minutes. The runner presses its first key 12 seconds after the login.
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'alone'; cond = 'wait'; wait = 18; seconds = 22 } }
        # 17 yards straight on: beside the route of the three Dockworkers, who pass in front at least once a minute.
        @{ Keys = @('W:2450'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 5.5; seconds = 7.5 } }
        @{ Keys = @('F6'); Every = 900; Observe = @{ name = 'workers'; cond = 'death'; unit = $worker; count = 3; seconds = 140; setup = 'the three Dockworkers did not come or did not die' } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'healthy'; who = 'player'; full = 85; seconds = 90 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; clear = 'F9'; setup = 'no Dockmaster' } }
        # He stands in a tent with the opening on the other side.
        @{ Route = @(@(-9940, -138), @(-9946, -144), @(-9953.9, -143.5), @(-9959, -139.5), @(-9960.5, -136.5), @(-9956.5, -134.3))
            Keys = @('W:300', 'F7'); Every = 600; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = $enemy; seconds = 60; setup = 'no fight with the Dockmaster' } }
        @{ Keys = @(); Observe = @{ name = 'come'; cond = 'foes'; count = 3; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The places where they appear, 1.5 seconds after the pull: the record only has their first blow', 'That they leave two minutes after a fight', 'What the Dockmaster says'
    Problem = {
        $met = First @(Lines 'log' | Where-Object { $_.F.by -eq 'Defias Dockmaster' -or $_.F.to -eq 'Defias Dockmaster' })
        # Before the pull there was a rest, so the combat of the character starts with it.
        $pull = Last @(Lines 'combat' 'on=1' | Where-Object { $met -and $_.At -le $met.At + 0.3 })
        $first = First @(Lines 'foe')
        $dead = First (Lines 'death' 'Defias Dockmaster')
        $early = First @(Lines 'log' 'to=Bodyguard' | Where-Object { $pull -and $_.At -gt $pull.At -and $_.F.by -notin 'Defias Dockmaster', 'Defias Bodyguard' -and (!$first -or $_.At -lt $first.At) })
        if (@(Lines 'who' 'name=Defias Bodyguard' | Where-Object { !$pull -or $_.At -lt $pull.At }).Count) { 'bodyguards of an earlier fight were still there' }
        elseif (!$met) { 'the Dockmaster did not fight' }
        elseif ($pull -and @(Lines 'death' 'Defias Dockworker' | Where-Object At -ge $pull.At).Count) { 'still in the fight with the Dockworkers when the Dockmaster came' }
        elseif ($early) { "$($early.F.by) attacked before the bodyguards" }
        elseif ($pull -and $dead -and !$first -and $dead.At - $pull.At -lt 2) { 'the Dockmaster died before he could call' }
    }
    Judge = {
        $met = First @(Lines 'log' | Where-Object { $_.F.by -eq 'Defias Dockmaster' -or $_.F.to -eq 'Defias Dockmaster' })
        $pull = Last @(Lines 'combat' 'on=1' | Where-Object { $met -and $_.At -le $met.At + 0.3 })
        $foes = @(Lines 'foe' | Sort-Object At)
        $waited = $timeouts -contains 'come'
        Check 'Three bodyguards attack' $(if ($foes.Count -ge 3) { $true } elseif ($waited) { $false }) "$($foes.Count)"
        Check 'No more than three' $(if ($foes.Count -gt 3) { $false } elseif ($foes.Count -eq 3) { $true }) "$($foes.Count)"
        $times = @($foes | Where-Object { $pull } | ForEach-Object { $_.At - $pull.At })
        # Called after 1.5 seconds; then they run at most 30 yards.
        Check 'They come after the pull, not before 1.5 s and within 10 s' $(if ($times.Count) { $times[0] -ge 1.3 -and $times[-1] -le 10 }) (($times | ForEach-Object { '{0:0.0} s' -f $_ }) -join ', ')
    }
}
