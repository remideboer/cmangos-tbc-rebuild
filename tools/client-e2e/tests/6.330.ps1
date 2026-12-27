# 6.330 Every Arcane Blast makes the next one a third of a second faster and three quarters of the first price dearer, three times.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Blinker'; NeedsCommit = '046f4d30'
    Seconds = 80
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F6 = '/cast Arcane Blast' }
    Watch = @{ log = $true; cast = $true; rage = $true; charges = @('Arcane Blast'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F6'); Every = 400; Observe = @{ name = 'three'; cond = 'stacks'; spell = 'Arcane Blast'; count = 3; seconds = 25 } }
        # The third one says that it was done just after the debuff.
        @{ Keys = @('F6'); Every = 400; Observe = @{ name = 'fourth'; cond = 'wait'; wait = 2.2; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That it all ends after 8 seconds without one'
    Judge = {
        $three = Step 'three'
        $most = [int] (Lines 'charges1' | ForEach-Object { $_.F.now } | Measure-Object -Maximum).Maximum
        # The debuff is a spell of the same name: a cast says twice that it succeeded.
        $casts = @(foreach ($begin in Lines 'cast' 'start;spell=Arcane Blast') {
            $done = First @(Lines 'cast' 'succeeded;spell=Arcane Blast' | Where-Object At -gt $begin.At)
            if ($done) { [pscustomobject]@{ Long = $done.At - $begin.At; Cost = ManaSpent $done.At } }
        })
        Check 'The mage gets a debuff up to three' $(if ($three) { if ($three.Met) { $true } elseif ($casts.Count -ge 4) { $false } }) "$most after $($casts.Count) times"
        if ($casts.Count -ge 4 -and $three.Met) {
            $times = @($casts[0..3] | ForEach-Object Long); $costs = @($casts[0..3] | ForEach-Object Cost)
            $told = ($times | ForEach-Object { '{0:0.00}' -f $_ }) -join ', '
            Check 'The fourth takes a second less than the first' ([math]::Abs($times[0] - $times[3] - 1) -le 0.25) $told
            Check 'and every one is faster than the one before' (!@(1..3 | Where-Object { $times[$_] -ge $times[$_ - 1] }).Count) $told
            Check 'The fourth costs three and a quarter times as much' $(if ($costs[0] -gt 0) { [math]::Abs($costs[3] / $costs[0] - 3.25) -le 0.25 }) ($costs -join ', ')
        }
    }
}
