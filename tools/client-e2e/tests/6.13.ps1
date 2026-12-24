# 6.13a The Servant of Allistarj does not die of blows: it stays at 1 health and goes on fighting.
$enemy = 'Servant of Allistarj'
@{
    Account = 'tester3'; Character = 'Shackle'; NeedsCommit = 'f9afd9f6'
    Seconds = 330
    Patience = 5 # the enemy cannot die: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F7 = '/startattack' }
    Watch = @{ log = $true; plates = $true; enemy = $enemy }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy) + @(
        @{ Keys = @('F7', 'W:200'); Every = 700; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Shackle'; seconds = 30; setup = 'no fight with the Servant' } }
        # No reason for the setup: when it dies, that is what the test is about.
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'floor'; cond = 'low'; at = 1; seconds = 120 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'beyond'; cond = 'wait'; wait = 14; seconds = 18 } }
    )
    NotProven = 'The quest with the shackle (6.13b)', 'The exact health: the client shows whole percents'
    Judge = {
        $floor = First (Lines 'enemy' 'health=1;dead=0')
        $dead = First (Lines 'enemy' 'dead=1')
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Shackle' | Where-Object { $floor -and $_.At -gt $floor.At + 0.1 })
        Check 'Blows at 1 health do not kill it' $(if ($dead) { $false } elseif ($blows.Count -ge 2) { $true }) $(if ($dead) { "dead at $($dead.At) s" } elseif ($floor) { "$($blows.Count) blows" } else { 'it never got to 1%' })
        if (!$floor) { return }
        $more = First @(Lines 'enemy' | Where-Object { $_.At -gt $floor.At -and $_.F.health -gt 1 })
        Check 'Its health stays at 1' $(if ($more) { $false } elseif ($blows.Count -ge 2) { $true }) $(if ($more) { "$($more.F.health)% after $('{0:0.0}' -f ($more.At - $floor.At)) s" })
        $back = @(Lines 'log' 'SWING_', 'by=Servant of Allistarj' | Where-Object At -gt ($floor.At + 0.1))
        Check 'It goes on striking' $(if ($back.Count -ge 2) { $true } elseif ($finished -and $finished.At - $floor.At -ge 10) { $false }) "$($back.Count) blows"
    }
}
