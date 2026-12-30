# 3.8 Mr. Smite below 66% and below 33%: he stuns everybody, walks to his chest and comes back with another weapon. 3.9: a companion too.
$enemy = 'Mr. Smite'; $friend = 'Deckhand'
@{
    Account = 'tester13'; Character = 'Shipmate'; NeedsCommit = '260a714d'
    Place = @{ map = 36; x = -29; y = -798; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 240
    Patience = 5 # his crew can still fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = "/say .companion $friend"; F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; said = $true; auras = $true; near = $true; deaths = $true; ally = $friend; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 20; clear = 'F9'; setup = 'no Mr. Smite with full health' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'axes'; cond = 'said'; text = 'improvise'; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'to the chest'; cond = 'apart'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'back'; cond = 'near'; seconds = 25 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'hammer'; cond = 'said'; text = 'angry'; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'to the chest again'; cond = 'apart'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'back again'; cond = 'near'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'companion'; cond = 'ally'; kind = '_DAMAGE'; by = "by=$friend"; seconds = 20 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'death'; unit = $enemy; spare = $true; seconds = 60 } }
    )
    NotProven = 'That he kneels at the chest, and the axes and the hammer in his hands; see the pictures', 'Smite Slam, every 11 seconds with the hammer'
    Problem = {
        $words = @(Lines 'said' 'by=Mr. Smite')
        $before = if ($words.Count) { Last @(Lines 'enemy' | Where-Object { $_.F.dead -eq 0 -and $_.At -lt $words[0].At - 0.1 }) }
        if ($before -and $before.F.health -gt 80) { 'he lost a third of his health in one blow' }
    }
    Judge = {
        $calls = @(First (Lines 'said' 'improvise')) + @(First (Lines 'said' 'angry'))
        $stuns = @(Spans 'debuffs' 'Smite Stomp')
        foreach ($phase in @{ At = $calls[0]; Below = 66; Name = '66%' }, @{ At = $calls[1]; Below = 33; Name = '33%' }) {
            $call = $phase.At
            # The health bar can follow a moment after the words.
            $health = if ($call) { Held 'enemy' ($call.At + 0.4) }
            $low = @(Lines 'enemy' | Where-Object { $_.F.health -lt $phase.Below - 5 -and $_.F.dead -eq 0 }).Count
            Check "He speaks below $($phase.Name)" $(if ($call) { $health.F.health -le $phase.Below } elseif ($low) { $false }) $(if ($call) { "at $($health.F.health)%" } else { 'not a word' })
            $stun = if ($call) { First @($stuns | Where-Object { [math]::Abs($_.From - $call.At) -le 1.5 }) }
            $long = if ($stun -and $stun.To) { $stun.To - $stun.From }
            Check "Smite Stomp stuns for 10 seconds at $($phase.Name)" $(if ($long) { $long -ge 8.5 -and $long -le 11 } elseif ($call -and !$stun -and $finished.At - $call.At -gt 3) { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'no stun seen' })
            if (!$stun) { continue }
            $away = First @(Lines 'near' 'ten=0' | Where-Object { $_.At -gt $stun.From -and $_.At -lt $stun.From + 9 })
            Check "He walks away meanwhile at $($phase.Name)" $(if ($away) { $true } elseif ($finished.At - $stun.From -gt 9) { $false }) $(if ($away) { 'after {0:0.0} s' -f ($away.At - $stun.From) } else { 'he stayed' })
        }
        $first = First $stuns
        $end = if ($first -and $first.To) { $first.To } elseif ($first) { $finished.At }
        # Both are within the 45 yards of the stomp.
        $own = @(Lines 'log' 'SWING_', 'by=Shipmate' | Where-Object { $first -and $_.At -gt $first.From + 0.5 -and $_.At -lt $end - 0.3 })
        Check 'The stunned player does not strike' $(if ($first) { !$own.Count }) "$($own.Count) blows"
        $blows = @(Lines 'ally' 'by=Deckhand')
        $during = @($blows | Where-Object { $first -and $_.At -gt $first.From + 0.5 -and $_.At -lt $end - 0.5 })
        Check 'The companion does not strike either' $(if ($during.Count) { $false } elseif ($first -and @($blows | Where-Object At -lt $first.From).Count) { $true }) "$($during.Count) blows"
        $after = First @($blows | Where-Object { $first -and $_.At -gt $end })
        Check 'and goes on afterwards' $(if ($after) { $true } elseif ($first -and $finished.At - $end -gt 30) { $false }) $(if ($after) { '{0:0.0} s after the stun' -f ($after.At - $end) } else { 'not seen' })
    }
}
