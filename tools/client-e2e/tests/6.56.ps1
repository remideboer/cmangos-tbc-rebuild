# 6.56 Intercept runs to the target, hurts it, and a second spell stuns it for 3 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Interceptor'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ position = $true; log = $true; cast = $true; marks = $true; rage = $true; near = $true; enemy = $enemy }
    Steps = @(
        # Another stance takes the rage away, so the stance comes first.
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'stance'; cond = 'stance'; form = 3; seconds = 30; setup = 'no Berserker Stance' } }
        # After 6.57 Bloodrage waits for a minute.
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'rage'; cond = 'cast'; spell = 'Bloodrage'; seconds = 75; setup = 'Bloodrage was not cast' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy at 8 to 25 yards' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'stun'; cond = 'debuff'; who = 'target'; spell = 'Intercept Stun'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'free'; cond = 'clean'; who = 'target'; spell = 'Intercept Stun'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That the dummy does nothing while it is stunned: a dummy never does', 'The stars above its head; see the pictures', 'The look of the run'
    Problem = {
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Intercept', 'by=Interceptor')
        if ($missed) { "Intercept missed ($($missed.F.how))" }
        elseif (!@(Lines 'cast' 'succeeded;spell=Intercept').Count -and @(Lines 'error').Count) { 'Intercept was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
    }
    Judge = {
        $wide = 5250; $high = 3500 # yards, WorldMapArea.dbc Dustwallow
        $cast = First (Lines 'cast' 'succeeded;spell=Intercept')
        Check 'Intercept is cast' $(if ($cast) { $true } elseif ($timeouts -contains 'stun') { $false }) $(if ($cast) { "at $($cast.At) s" })
        if (!$cast) { return }
        $path = @(Lines 'position')
        $from = Last @($path | Where-Object At -le ($cast.At - 0.3)); $to = Last @($path | Where-Object At -le ($cast.At + 2))
        $moved = if ($from -and $to) { [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * $wide / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * $high / 1e6, 2)) } else { 0 }
        Check 'The player moves to the dummy' $(if ($path.Count) { $moved -ge 4 }) ('{0:0.0} yards' -f $moved)
        $hit = First @(Lines 'log' 'SPELL_DAMAGE;spell=Intercept', 'by=Interceptor' | Where-Object { $_.F.amount -gt 0 })
        Check 'Intercept hurts it' ([bool] $hit) $(if ($hit) { "$($hit.F.amount)" } else { 'no damage' })
        $rage = @(Lines 'rage'); $had = Last @($rage | Where-Object At -lt ($cast.At - 0.2))
        $left = (@($rage | Where-Object { $_.At -ge $cast.At - 0.2 -and $_.At -le $cast.At + 0.6 } | ForEach-Object { $_.F.now }) | Measure-Object -Minimum).Minimum
        if ($null -eq $left -and $had) { $left = $had.F.now }
        Check 'It costs 10 rage' $(if ($had -and $null -ne $left) { $had.F.now - $left -ge 8 -and $had.F.now - $left -le 11 }) "$($had.F.now) -> $left"
        $stun = Carried 'marks' 'Intercept Stun'
        $time = if ($stun.To) { $stun.To - $stun.From }
        Check 'The stun is on the target at once' $(if ($stun) { $stun.From - $cast.At -le 1.5 } else { $false }) $(if ($stun) { '{0:0.0} s after the cast' -f ($stun.From - $cast.At) } else { 'never' })
        Check 'The stun lasts 3 seconds' $(if ($time) { $time -ge 2.5 -and $time -le 3.5 } elseif ($stun) { $false }) $(if ($time) { '{0:0.0} s' -f $time } elseif ($stun) { 'it stays' })
    }
}
