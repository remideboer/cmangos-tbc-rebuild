# 3.10 Edwin VanCleef below half his health calls two Defias Blackguards, who attack at once.
$enemy = 'Edwin VanCleef'
@{
    Account = 'tester13'; Character = 'Mutineer'; NeedsCommit = '260a714d'
    Place = @{ map = 36; x = -80; y = -819.9; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 5 # three enemies: no logout, the client is closed
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; emote = $true; enemy = $enemy; foes = 'Defias Blackguard' }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; clear = 'F9'; setup = 'no VanCleef with full health' } }
        @{ Keys = @('W:200', 'F7'); Every = 1200; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on VanCleef' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'half'; cond = 'low'; at = 50; seconds = 80; setup = 'he kept more than half his health' } }
        @{ Keys = @(); Observe = @{ name = 'help'; cond = 'foes'; count = 2; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The place where they appear', 'His words at 75%, 35% and 10%, and that he strikes twice'
    Problem = {
        $foe = First (Lines 'foe'); $half = First @(Lines 'enemy' | Where-Object { $_.F.health -le 51 })
        if ($foe -and (!$half -or $foe.At -lt $half.At - 0.5)) { 'a Blackguard of the ship joined before half his health' }
    }
    Judge = {
        $half = First @(Lines 'enemy' | Where-Object { $_.F.health -le 50 })
        $foes = @(Lines 'foe')
        $waited = $half -and $finished.At - $half.At -gt 10
        Check 'Two Blackguards attack' $(if ($foes.Count -ge 2) { $true } elseif ($waited) { $false }) "$($foes.Count)"
        Check 'No more than two' $(if ($foes.Count -gt 2) { $false } elseif ($foes.Count) { $true }) "$($foes.Count)"
        Check 'Within 8 seconds after half his health' $(if ($foes.Count -ge 2) { $foes[1].At - $half.At -le 8 }) $(if ($foes.Count -ge 2) { '{0:0.0} s' -f ($foes[1].At - $half.At) } else { 'not seen' })
        $call = First @(@(Lines 'emote') + @(Lines 'said' 'by=Edwin VanCleef') | Where-Object { $half -and [math]::Abs($_.At - $half.At) -le 3 })
        Check 'He calls for them' $(if ($call) { $true } elseif ($waited) { $false }) $(if ($call) { $call.Text } else { 'not a word' })
    }
}
