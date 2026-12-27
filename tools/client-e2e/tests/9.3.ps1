# 9.3 Herod: his call, Cleave, Whirlwind with "Blades of light!", and enraged once below 30%. 9.4: twenty trainees avenge him.
$enemy = 'Herod'
@{
    Account = 'tester27'; Character = 'Challenger'; NeedsCommit = '70b7608b'
    Place = @{ map = 189; x = 1953; y = -431.6; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 290
    Patience = 5 # twenty trainees: no logout, the client is closed
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; emote = $true; auras = $true; deaths = $true; enemy = $enemy; foes = 'Scarlet Trainee' }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; clear = 'F9'; setup = 'no Herod with full health' } }
        @{ Keys = @('W:200', 'F7'); Every = 1200; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on Herod' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'whirl'; cond = 'said'; text = 'Blades of light!'; seconds = 40 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'enraged'; cond = 'said'; text = 'give me strength'; seconds = 120 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 60; setup = 'Herod lived on' } }
        @{ Keys = @(); Observe = @{ name = 'trainees'; cond = 'foes'; count = 20; spare = $true; seconds = 70 } }
    )
    NotProven = 'The sound of his voice', 'The orange colour of the line, and how he turns around; see the pictures', 'That the trainees leave after five minutes'
    Judge = {
        $call = First (Lines 'said' @('by=Herod', 'waiting for a real challenge'))
        $pull = First (Lines 'log' 'to=Herod')
        $long = if ($pull) { $finished.At - $pull.At } else { 0 }
        Check 'He says that he waited for a real challenge' $(if ($call) { $true } elseif ($long -gt 3) { $false }) $(if ($call) { 'at the pull' } else { 'not a word' })
        $from = if ($call) { $call.At } elseif ($pull) { $pull.At }
        $cleave = First (Lines 'log' @('spell=Cleave', 'by=Herod'))
        Check 'Cleave, not before 7 seconds' $(if ($cleave) { $cleave.At - $from -ge 6.5 } elseif ($long -gt 25) { $false }) $(if ($cleave) { 'after {0:0.0} s' -f ($cleave.At - $from) } else { 'not seen' })
        $blades = @(Lines 'said' @('by=Herod', 'Blades of light!'))
        Check '"Blades of light!" after 15 seconds' $(if ($blades.Count) { $blades[0].At - $from -ge 13.5 -and $blades[0].At - $from -le 19 } elseif ($long -gt 25) { $false }) $(if ($blades.Count) { 'after {0:0.0} s' -f ($blades[0].At - $from) } else { 'not a word' })
        $gaps = @(for ($i = 1; $i -lt $blades.Count; $i++) { $blades[$i].At - $blades[$i - 1].At })
        Check 'and again after 15 to 25 seconds' $(if ($gaps.Count) { !@($gaps | Where-Object { $_ -lt 14.5 -or $_ -gt 30 }).Count }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        $turns = @(Lines 'log' @('spell=Whirlwind', 'by=Herod') | Where-Object { $blades.Count -and $_.At -ge $blades[0].At - 0.5 })
        Check 'Whirlwind strikes the player' $(if ($turns.Count) { $true }) "$($turns.Count) times"
        $rage = @(Lines 'said' @('by=Herod', 'give me strength'))
        $low = @(Lines 'enemy' | Where-Object { $_.F.dead -eq 0 -and $_.F.health -lt 25 }).Count
        $health = if ($rage.Count) { Held 'enemy' ($rage[0].At + 0.4) }
        Check 'He becomes enraged below 30%' $(if ($rage.Count) { $health.F.health -le 30 } elseif ($low) { $false }) $(if ($rage.Count) { "at $($health.F.health)%" } else { 'not a word' })
        Check 'only once' $(if ($rage.Count) { $rage.Count -eq 1 }) "$($rage.Count) times"
        Check 'and a line says so' $(if (@(Lines 'emote' 'becomes enraged').Count) { $true } elseif ($rage.Count) { $false }) "$(@(Lines 'emote' 'becomes enraged').Count) lines"
        # 9.4
        $dead = First (Lines 'death' 'Herod')
        if (!$dead) { return }
        $words = First (Lines 'said' @('by=Scarlet Trainee', 'Avenge him'))
        $after = $finished.At - $dead.At
        Check 'A trainee calls the others to avenge him' $(if ($words) { [math]::Abs($words.At - $dead.At) -le 2 } elseif ($after -gt 3) { $false }) $(if ($words) { '{0:0.0} s after his death' -f ($words.At - $dead.At) } else { 'not a word' })
        $foes = @(Lines 'foe')
        Check 'Twenty trainees attack' $(if ($foes.Count -eq 20) { $true } elseif ($foes.Count -gt 20 -or $after -gt 60) { $false }) "$($foes.Count)"
        Check 'Nobody before his death' $(if ($foes.Count) { $foes[0].At -gt $dead.At }) $(if ($foes.Count) { 'the first after {0:0.0} s' -f ($foes[0].At - $dead.At) })
    }
}
