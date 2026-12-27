# 7.1 Shadowfang Keep: at the entrance Arugal appears, speaks four lines and is gone. Once per dungeon; see 7.1-again.
@{
    Account = 'tester5'; Character = 'Shadowfang'; NeedsCommit = '10280c0c'
    Place = @{ map = 0; x = -233.0; y = 1567.5; radius = 4; fix = 'Only a new start of the world puts the character back in front of the portal.' }
    Seconds = 170
    Patience = 50
    Casts = $false
    Helpers = @{ F9 = '/target Deathstalker Vincent'; F8 = '/target Arugal' }
    Watch = @{ inside = $true; who = $true; said = 'Arugal' }
    Steps = @(
        # The portal is 3 yards ahead.
        @{ Keys = @('W:600'); Every = 1200; Observe = @{ name = 'enter'; cond = 'inside'; seconds = 40; setup = 'the portal did not work' } }
        # Speech is heard within 25 yards, and he stands 43 yards from the entrance: one walk of 23 yards, straight on.
        @{ Keys = @('W:3300'); Every = 60000; Observe = @{ name = 'closer'; cond = 'wait'; wait = 6.5; seconds = 9 } }
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'vincent'; cond = 'target'; unit = 'Deathstalker Vincent'; full = 0; seconds = 15; clear = 'F9'; setup = 'not close enough to the scene' } }
        @{ Keys = @('F8'); Every = 500; Observe = @{ name = 'appears'; cond = 'unit'; who = 'target'; unit = 'Arugal'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'speech'; cond = 'said'; text = 'Your moldering remains'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'leaves'; cond = 'gone'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That Vincent falls down and lies there; see the pictures', 'The gestures of Arugal and how he appears and disappears', 'The time from the entrance to the first line: the loading screen hides its start'
    Problem = {
        $met = @(Lines 'met' | ForEach-Object Text)
        if ($met -contains 'appears' -and !@(Lines 'said' 'by=Arugal').Count) { 'Arugal is there, but no line was heard: perhaps the character stood too far away' }
    }
    Judge = {
        $openings = 'I have changed my mind loyal servants', 'Vincent!  You and your pathetic ilk', 'If you will not serve my Master', 'Your moldering remains will serve ME'
        $said = @(Lines 'said' 'by=Arugal')
        $order = @($said | ForEach-Object { $text = $_.Text -replace '^by=Arugal;text=', ''; $n = 0; for ($i = 0; $i -lt 4; $i++) { if ($text.StartsWith($openings[$i])) { $n = $i + 1 } }; $n }) -join ' '
        $seen = Last @(Lines 'who' 'name=Arugal' | Select-Object -First 1)
        $searched = $seen -or $timeouts -contains 'appears'
        Check 'Arugal says his four lines, once and in order' $(if ($said.Count) { $order -eq '1 2 3 4' }) "lines $order"
        # ShadowfangKeepInstance: 11.4, 16.9, 21.4 and 26.9 seconds after Vincent falls.
        $gaps = @(for ($i = 1; $i -lt $said.Count; $i++) { $said[$i].At - $said[$i - 1].At })
        $right = $gaps.Count -eq 3 -and [math]::Abs($gaps[0] - 5.5) -le 0.8 -and [math]::Abs($gaps[1] - 4.5) -le 0.8 -and [math]::Abs($gaps[2] - 5.5) -le 0.8
        Check 'The time between the lines is 5.5, 4.5 and 5.5 s' $(if ($gaps.Count -eq 3) { $right }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        Check 'He appears before he speaks' $(if ($seen -and $said.Count) { $seen.At -le $said[0].At + 0.1 } elseif ($searched -and !$seen) { $false }) $(if ($seen) { "at $($seen.At) s" } else { 'never seen' })
        $last = Last $said
        $gone = First @(Lines 'who' | Where-Object { $seen -and $_.At -gt $seen.At -and $_.F.name -ne 'Arugal' })
        # ARUGAL_TELEPORT_OUT: 2.5 s after the last line the spell takes him to the top of the keep, out of sight.
        # Two seconds later the scene ends and he despawns there.
        Check 'He leaves 2.5 s after the last line' $(if ($gone -and $last) { [math]::Abs($gone.At - $last.At - 2.5) -le 1 } elseif ($timeouts -contains 'leaves') { $false }) $(if ($gone -and $last) { '{0:0.0} s' -f ($gone.At - $last.At) } else { 'still there' })
    }
}
