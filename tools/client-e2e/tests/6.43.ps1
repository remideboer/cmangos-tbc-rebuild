# 6.43 A Sunscale Screecher below 30% health calls the other one.
$enemy = 'Sunscale Screecher'
@{
    Account = 'tester14'; Character = 'Shrill'; NeedsCommit = '676370af'
    Seconds = 330
    Patience = 30
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; plates = $true; near = $true; own = $true; combat = $true; emote = $true; foes = $enemy; enemy = $enemy }
    Steps = @(
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Star -Far
        @{ Keys = @('W:200', 'F7'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Screecher did not strike back' } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'low'; cond = 'low'; at = 30; seconds = 60; setup = 'it did not come below 30%' } }
        @{ Keys = @(); Observe = @{ name = 'help'; cond = 'foes'; count = 2; seconds = 15 } }
        # Not judged: dead Screechers let the character log out.
        @{ Keys = @('F9', 'F7'); Every = 1200; Observe = @{ name = 'finish'; cond = 'quiet'; spare = $true; seconds = 50 } }
    )
    NotProven = 'The sound of the call'
    Problem = {
        $foes = @(Lines 'foe'); $low = First @(Lines 'enemy' | Where-Object { $_.F.health -le 31 })
        $other = OtherAttacker 'Sunscale Screecher'
        if ($other) { $other }
        elseif ($foes.Count -ge 2 -and (!$low -or $foes[1].At -lt $low.At)) { 'the second one joined before 30%' }
    }
    Judge = {
        $foes = @(Lines 'foe'); $low = First @(Lines 'enemy' | Where-Object { $_.F.health -le 30 }); $help = Step 'help'
        Check 'The second Screecher attacks' $(if ($foes.Count -ge 2) { $true } elseif ($help) { $false }) $(if ($foes.Count -ge 2) { '{0:0.0} s after 30%' -f ($foes[1].At - $low.At) } else { 'it stayed away' })
    }
}
