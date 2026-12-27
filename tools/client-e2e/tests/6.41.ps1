# 6.41 The Highwayman uses Backstab only on the back of the character.
$enemy = 'Defias Highwayman'
@{
    Account = 'tester6'; Character = 'Backstab'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -11151.2; y = 1202.2; radius = 5; fix = 'The start place in content/testers must be the one 12 yards from Highwayman 54441.' }
    Seconds = 200
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ log = $true; own = $true; plates = $true; bearing = $true; enemy = $enemy }
    Facing = $false # it turns away on purpose
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Highwayman' } }
        @{ Keys = @('W:200', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 30; setup = 'the Highwayman did not attack' } }
        # It tries every 1.2 to 3.6 seconds.
        @{ Keys = @(); Observe = @{ name = 'front'; cond = 'wait'; wait = 10; seconds = 13 } }
        # Half a turn; the enemy stays where it is.
        @{ Keys = @('A:1000'); Every = 60000; Observe = @{ name = 'back'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Backstab'; by = "by=$enemy"; seconds = 15 } }
        @{ Keys = @('A:1000'); Every = 60000; Observe = @{ name = 'turn back'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 90 } }
    )
    NotProven = 'The angle at which it counts as the back: only straight in front and straight behind'
    Problem = { OtherAttacker 'Defias Highwayman' }
    Judge = {
        $fight = First (Lines 'met' 'fight'); $turn = First (Lines 'met' 'front')
        if (!$turn) { return }
        $view = { param($at) $line = Last @(Lines 'bearing' | Where-Object At -le $at); $line -and $line.F.at -ne 'none' }
        $stabs = @(Lines 'log' 'SPELL_', 'spell=Backstab', 'by=Defias Highwayman')
        $blows = @(Lines 'log' 'SWING_', 'by=Defias Highwayman' | Where-Object { $_.At -ge $fight.At - 0.1 -and $_.At -le $turn.At -and (& $view $_.At) })
        $front = First @($stabs | Where-Object At -le $turn.At)
        Check 'No Backstab from the front' $(if ($front) { if (& $view $front.At) { $false } } elseif ($blows.Count -ge 3) { $true }) "$($blows.Count) blows, $(@($stabs | Where-Object At -le $turn.At).Count) Backstabs"
        $behind = First @($stabs | Where-Object At -gt ($turn.At + 0.3))
        $end = if ($behind) { $behind.At } else { $turn.At + 3 }
        # Half a turn: out of view, or to the side and back to the middle, because the camera then looks past the enemy at the character.
        $path = @(Lines 'bearing' | Where-Object { $_.At -gt $turn.At -and $_.At -le $end } | ForEach-Object { $_.F.at })
        $side = @($path | Where-Object { $_ -eq 'none' -or [math]::Abs([double]::Parse($_, [cultureinfo]::InvariantCulture)) -ge 0.3 }).Count
        $middle = $path.Count -and $path[-1] -ne 'none' -and [math]::Abs([double]::Parse($path[-1], [cultureinfo]::InvariantCulture)) -le 0.15
        $hidden = !(& $view $end) -or ($side -and $middle)
        Check 'Backstab from behind' $(if (!$hidden) { $null } elseif ($behind) { $true } elseif ($timeouts -contains 'back') { $false }) $(if (!$hidden) { 'the enemy was still in front' } elseif ($behind) { '{0:0.0} s after the turn' -f ($behind.At - $turn.At) } else { 'none' })
    }
}
