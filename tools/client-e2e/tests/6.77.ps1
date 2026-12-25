# 6.77 The window of the target closes after a kill and opens for a new target, also in a fight (D-25). What counts is the window on the
# screen, not what the client knows of its target. Needs the add-on CompanionPartyBar, as the owner plays.
$worker = 'Defias Dockworker'
@{
    Account = 'tester8'; Character = 'Targeter'; NeedsCommit = 'aec49411'
    Place = @{ map = 0; x = -9920; y = -130; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 420
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Tagalong'; F4 = '/targetlasttarget'; F5 = '/cleartarget'
        # Only the living: a dead one gives way to the nearest enemy in front.
        F6 = "/target $worker`n/targetenemy [dead]"; F9 = '/targetenemy'
        # The weakest one draws an enemy and does not kill it.
        F7 = '/cast Shadow Word: Pain(Rank 1)'; F8 = '/cast Mind Blast' }
    Watch = @{ frame = $true; deaths = $true; combat = $true; log = $true; chat = $true; foes = $worker }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'companion was not summoned' } }
        # Beside the route of three Dockworkers, who pass in front at least once a minute.
        @{ Keys = @('F6', 'F7'); Every = 900; Observe = @{ name = 'draw'; cond = 'foes'; count = 1; seconds = 140; setup = 'the Dockworkers did not come' } }
        # Another one as well, so that one still fights when the other dies.
        @{ Keys = @('F9', 'F7'); Every = 900; Observe = @{ name = 'draw another'; cond = 'foes'; count = 2; seconds = 60; setup = 'no second Dockworker in the fight' } }
        # A target that is let go in the fight, and one that is chosen.
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'let go'; cond = 'gone'; seconds = 6; setup = 'the target could not be let go' } }
        @{ Keys = @(); Observe = @{ name = 'closed'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'choose'; cond = 'unit'; who = 'target'; unit = $worker; seconds = 15; setup = 'no Dockworker to choose' } }
        @{ Keys = @(); Observe = @{ name = 'shown'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F8'); Every = 1700; Observe = @{ name = 'first'; cond = 'death'; unit = $worker; seconds = 40; setup = 'the first Dockworker did not die' } }
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F6', 'F8'); Every = 900; Observe = @{ name = 'the rest'; cond = 'quiet'; seconds = 70; setup = 'the fight did not end' } }
        @{ Keys = @(); Observe = @{ name = 'look again'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # The dead one, chosen again. /target of the fight can have chosen it already; /targetlasttarget lets it go then.
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'drop'; cond = 'gone'; seconds = 6 } }
        @{ Keys = @('F4'); Every = 1500; Observe = @{ name = 'corpse'; cond = 'unit'; who = 'target'; unit = $worker; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'dead'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'let go again'; cond = 'gone'; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'The key Escape: the test uses /cleartarget, which does the same', 'The portrait in the window; see the pictures', 'The windows of the group and of the target of the target'
    Problem = {
        if (@(Lines 'frame' | Where-Object { $_.F.shown -eq 1 -and $_.F.name -in '', 'nil' }).Count) { 'the window of this client has another build than the observer expects' }
    }
    Judge = {
        # Every state of the window that lasted half a second, and whether the character was in the fight as it began.
        $all = @(Lines 'frame'); $combat = @(Lines 'combat')
        $states = @(for ($i = 0; $i -lt $all.Count; $i++) {
            $to = if ($i + 1 -lt $all.Count) { $all[$i + 1].At } else { $finished.At }
            $on = Last @($combat | Where-Object At -le ($all[$i].At + 0.02))
            if ($to - $all[$i].At -ge 0.5) { [pscustomobject]@{ At = $all[$i].At; To = $to; F = $all[$i].F; Fight = $on -and $on.F.on -eq 1 } }
        })
        $text = { param($s) "shown=$($s.F.shown);unit=$($s.F.unit);name=$($s.F.name);bar=$($s.F.bar) at $($s.At) s" }
        $check = { param([string] $name, $of, $good)
            $bad = First @($of | Where-Object { !(& $good $_) })
            Check $name $(if ($bad) { $false } elseif (@($of).Count) { $true }) $(if ($bad) { & $text $bad } elseif (@($of).Count) { "$(@($of).Count) times" } else { 'not seen' }) }
        $closed = { param($s) $s.F.shown -eq 0 }
        $empty = @($states | Where-Object { $_.F.unit -eq 'none' })
        $kills = @(Lines 'death' 'Defias Dockworker')
        $after = @($empty | Where-Object { $s = $_; @($kills | Where-Object { $s.At -ge $_.At - 0.3 -and $s.At -le $_.At + 1 }).Count })
        $still = @($after | Where-Object { $s = $_; $k = Last @($kills | Where-Object At -le ($s.At + 0.3)); $c = Last @($combat | Where-Object At -le ($k.At + 0.4)); $c -and $c.F.on -eq 1 })
        & $check 'It closes after a kill while another enemy fights on' $still $closed
        & $check 'It closes after the last kill' @($after | Where-Object { $_ -notin $still }) $closed
        $go = First (Lines 'met' 'let go' | Where-Object Text -eq 'let go')
        & $check 'It closes when the target is let go in the fight' @($empty | Where-Object { $go -and $_.At -ge $go.At - 0.5 -and $_.At -le $go.At + 0.5 }) $closed
        $open = { param($s) $s.F.shown -eq 1 -and $s.F.name -eq $s.F.unit }
        & $check 'It opens for a target that is chosen in the fight' @($states | Where-Object { $_.F.unit -ne 'none' -and $_.Fight }) $open
        $corpse = First (Lines 'met' 'corpse')
        & $check 'It says Dead with an empty bar for a dead target' @($states | Where-Object { $corpse -and $_.F.unit -ne 'none' -and $_.To -gt $corpse.At + 0.5 }) { param($s) $s.F.shown -eq 1 -and $s.F.dead -eq 1 -and $s.F.bar -eq 0 }
        $blocked = @(Lines 'blocked')
        Check 'The client blocks no add-on' $(if ($blocked.Count) { $false } elseif ($still.Count) { $true }) $(if ($blocked.Count) { $blocked[0].Text } else { 'none' })
    }
}
