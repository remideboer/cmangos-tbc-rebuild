# 6.69 Blows move the cast bar back, shorten a channel, and end the cast of a Hearthstone.
$enemy = 'Plaguehound Runt'
@{
    Account = 'tester7'; Character = 'Distracted'; NeedsCommit = 'aec49411'
    Seconds = 560
    Patience = 5 # the Runt fights on: no logout, the client is closed
    # A weak rank, because the good one on the bar kills the Runt in two or three casts.
    Helpers = @{ F9 = "/target $enemy"; F5 = '/cast Fireball(Rank 5)'; F6 = '/use Hearthstone' }
    Watch = @{ log = $true; cast = $true; bars = $true; own = $true; inside = $true; enemy = $enemy }
    Steps = @(
        # Done again without a new start of the world, the mage still has the wounds of the last time.
        @{ Keys = @(); Observe = @{ name = 'rested'; cond = 'whole'; at = 95; seconds = 380; setup = 'the mage did not recover' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; range = 1; seconds = 30; clear = 'F9'; setup = 'no whole Runt in range' } }
        # The first cast begins the fight; it goes on until two blows have landed in one cast.
        # Not during the cast of 3.5 seconds: the server then starts it again (D-30).
        @{ Keys = @('F5'); Every = 6500; Observe = @{ name = 'delayed'; cond = 'delayed'; count = 2; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'through'; cond = 'still'; seconds = 8 } }
        @{ Keys = @('2'); Every = 8000; Observe = @{ name = 'channel'; cond = 'channeling'; seconds = 20; setup = 'Arcane Missiles did not start' } }
        @{ Keys = @(); Observe = @{ name = 'short'; cond = 'still'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.6; seconds = 4 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'home'; cond = 'started'; spell = 'Hearthstone'; seconds = 12; setup = 'the Hearthstone did not start' } }
        @{ Keys = @(); Observe = @{ name = 'broken'; cond = 'still'; seconds = 13 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Talents and auras that prevent it, such as Concentration Aura', 'Damage over time, which delays nothing'
    Problem = { OtherAttacker 'Plaguehound Runt' }
    Judge = {
        # The runs of the bar: one spell, and how its end moves.
        $runs = @(); $run = $null
        foreach ($line in Lines 'bars') {
            if ($line.F.spell -eq 'none') { if ($run) { $run.To = $line.At; $run = $null }; continue }
            $end = $line.F.ends / 100.0
            if (!$run -or $run.Spell -ne $line.F.spell -or $end -gt $run.End + 1.5) {
                if ($run) { $run.To = $line.At }
                $run = [pscustomobject]@{ Spell = $line.F.spell; From = $line.At; To = $null; End = $end; Moves = @() }
                $runs += $run
            } elseif ([math]::Abs($end - $run.End) -gt 0.1) {
                $run.Moves += [pscustomobject]@{ At = $line.At; By = $end - $run.End }; $run.End = $end
            }
        }
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Plaguehound Runt', 'to=Distracted' | Where-Object { $_.F.amount -gt 0 })
        $in = { param($run) @($blows | Where-Object { $run -and $_.At -gt $run.From + 0.1 -and (!$run.To -or $_.At -le $run.To + 0.1) }) }
        $fire = @($runs | Where-Object Spell -eq 'Fireball')
        $moved = @($fire | Where-Object { $_.Moves.Count })
        $struck = @($fire | ForEach-Object { & $in $_ }).Count
        Check 'A blow moves the bar of Fireball back' $(if ($moved.Count) { !@($moved | ForEach-Object { $_.Moves } | Where-Object By -le 0).Count } elseif ($struck -ge 2) { $false }) "$struck blows, $(@($moved | ForEach-Object { $_.Moves }).Count) moves"
        # Not further back than the start of the bar.
        $first = @($moved | ForEach-Object { [pscustomobject]@{ By = $_.Moves[0].By; Most = [math]::Min(1.0, $_.Moves[0].At - $_.From) } })
        Check 'The first blow costs a second, or all that was done' $(if ($first.Count) { !@($first | Where-Object { [math]::Abs($_.By - $_.Most) -gt 0.2 }).Count }) (($first | ForEach-Object { '{0:0.0} of {1:0.0} s' -f $_.By, $_.Most }) -join ', ')
        $second = @($moved | Where-Object { $_.Moves.Count -ge 2 } | ForEach-Object { $_.Moves[1].By })
        Check 'The second blow costs less' $(if ($second.Count) { !@($second | Where-Object { $_ -gt 0.92 -or $_ -lt 0.6 }).Count }) (($second | ForEach-Object { '{0:0.0} s' -f $_ }) -join ', ')
        $channel = First @($runs | Where-Object Spell -eq 'Arcane Missiles')
        if ($channel) {
            $n = (& $in $channel).Count
            $shorter = @($channel.Moves | Where-Object By -lt 0).Count
            $took = if ($channel.To) { $channel.To - $channel.From }
            Check 'A blow shortens Arcane Missiles' $(if (!$n -and !$shorter) { $null } elseif ($took) { $shorter -ge 1 -and $took -lt 4.7 }) "$n blows, $shorter times shorter$(if ($took) { ', {0:0.0} s' -f $took })"
            $home1 = First (Lines 'step' 'home')
            $missiles = @(Lines 'log' 'spell=Arcane Missiles;by=Distracted' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' }).Count
            Check 'And then there are fewer than five missiles' $(if ($shorter -and $home1) { $missiles -lt 5 }) "$missiles"
        }
        $stone = First @($runs | Where-Object Spell -eq 'Hearthstone')
        if ($stone) {
            $hit = First @(& $in $stone)
            $broken = $stone.To -and $stone.To - $stone.From -lt 9
            Check 'The first blow ends the cast of the Hearthstone' $(if (!$hit) { $null } else { [bool] ($broken -and [math]::Abs($stone.To - $hit.At) -le 0.7) }) $(if ($broken) { 'after {0:0.0} s' -f ($stone.To - $stone.From) } else { 'it goes on' })
        }
    }
}
